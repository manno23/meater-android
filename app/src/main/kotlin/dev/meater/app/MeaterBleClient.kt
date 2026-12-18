package dev.meater.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ProbeState {
    data object Idle : ProbeState
    data object Scanning : ProbeState
    data object Connecting : ProbeState
    data class Connected(val reading: Reading?) : ProbeState
    data class Error(val message: String) : ProbeState
}

/** Scans for a MEATER probe, connects over GATT and streams decoded readings. Caller must hold BLE permissions. */
@SuppressLint("MissingPermission")
class MeaterBleClient(context: Context) {
    private val appContext = context.applicationContext
    private val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private val _state = MutableStateFlow<ProbeState>(ProbeState.Idle)
    val state: StateFlow<ProbeState> = _state.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var lastReading: Reading? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.scanRecord?.deviceName ?: result.device.name
            if (MeaterProtocol.isProbeName(name)) {
                adapter.bluetoothLeScanner?.stopScan(this)
                connect(result.device)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.value = ProbeState.Error("Scan failed ($errorCode)")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    g.close()
                    gatt = null
                    _state.value = ProbeState.Idle
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(MeaterProtocol.SERVICE_UUID)
            val temp = service?.getCharacteristic(MeaterProtocol.TEMPERATURE_CHAR_UUID)
            if (temp == null) {
                _state.value = ProbeState.Error("MEATER service not found")
                return
            }
            g.setCharacteristicNotification(temp, true)
            temp.getDescriptor(MeaterProtocol.CCC_DESCRIPTOR_UUID)?.let {
                g.writeDescriptor(it, android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            }
            _state.value = ProbeState.Connected(null)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) = handle(characteristic, value)

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) handle(characteristic, value)
        }
    }

    private fun handle(c: BluetoothGattCharacteristic, value: ByteArray) {
        when (c.uuid) {
            MeaterProtocol.TEMPERATURE_CHAR_UUID ->
                runCatching { MeaterProtocol.parseTemperature(value) }.onSuccess { lastReading = it }
        }
        _state.value = ProbeState.Connected(lastReading)
    }

    fun start() {
        if (adapter?.isEnabled != true) {
            _state.value = ProbeState.Error("Bluetooth is off")
            return
        }
        _state.value = ProbeState.Scanning
        adapter.bluetoothLeScanner.startScan(scanCallback)
    }

    private fun connect(device: BluetoothDevice) {
        _state.value = ProbeState.Connecting
        gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun stop() {
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        gatt?.disconnect()
        if (gatt == null) _state.value = ProbeState.Idle
    }
}
