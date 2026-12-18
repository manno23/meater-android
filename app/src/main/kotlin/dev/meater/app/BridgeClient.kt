package dev.meater.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger

sealed interface BridgeState {
    data object Idle : BridgeState
    data class Connecting(val address: String) : BridgeState
    data class Connected(
        val address: String,
        val probeConnected: Boolean = false,
        val probeRssiDbm: Int? = null,
        val reading: Reading? = null,
    ) : BridgeState

    data class Error(val message: String) : BridgeState
}

/**
 * TCP client for the ESP32 bridge (port 9000). The bridge scans for and holds
 * the BLE link to the probe while this client is connected, forwarding raw
 * payloads that are decoded here with [MeaterProtocol.parseTemperature].
 */
class BridgeClient {
    private val _state = MutableStateFlow<BridgeState>(BridgeState.Idle)
    val state: StateFlow<BridgeState> = _state.asStateFlow()

    private val session = AtomicInteger(0)
    private val lock = Any()
    private var socket: Socket? = null

    fun connect(rawAddress: String) {
        val address = BridgeAddress.parse(rawAddress)
        if (address == null) {
            _state.value = BridgeState.Error("Invalid bridge address: \"$rawAddress\"")
            return
        }

        val mySession = session.incrementAndGet()
        synchronized(lock) {
            closeSocketLocked()
            _state.value = BridgeState.Connecting(address.display)
        }

        Thread({ runSession(mySession, address) }, "meater-bridge").apply {
            isDaemon = true
            start()
        }
    }

    fun disconnect() {
        synchronized(lock) {
            session.incrementAndGet()
            closeSocketLocked()
            _state.value = BridgeState.Idle
        }
    }

    private fun closeSocketLocked() {
        runCatching { socket?.close() }
        socket = null
    }

    private fun runSession(mySession: Int, address: BridgeAddress) {
        var sock: Socket? = null
        try {
            val newSocket = Socket()
            sock = newSocket
            newSocket.tcpNoDelay = true
            newSocket.connect(InetSocketAddress(address.host, address.port), CONNECT_TIMEOUT_MS)
            newSocket.soTimeout = READ_TIMEOUT_MS

            synchronized(lock) {
                if (session.get() != mySession) {
                    runCatching { newSocket.close() }
                    return
                }
                socket = newSocket
                _state.value = BridgeState.Connected(address.display)
            }

            BufferedReader(InputStreamReader(newSocket.getInputStream(), Charsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (session.get() != mySession) return
                    handleLine(mySession, line)
                }
            }

            if (session.get() == mySession) {
                _state.value = BridgeState.Error("Bridge closed the connection")
            }
        } catch (e: Exception) {
            if (session.get() == mySession) {
                _state.value = BridgeState.Error(describe(e, address))
            }
        } finally {
            synchronized(lock) {
                if (socket === sock) {
                    socket = null
                }
            }
            runCatching { sock?.close() }
        }
    }

    private fun handleLine(mySession: Int, line: String) {
        val event = BridgeProtocol.parseLine(line) ?: return
        _state.update { current ->
            if (session.get() != mySession || current !is BridgeState.Connected) {
                return@update current
            }
            when (event) {
                is BridgeEvent.ProbeConnected -> {
                    if (event.connected) {
                        current.copy(probeConnected = true)
                    } else {
                        current.copy(probeConnected = false, probeRssiDbm = null, reading = null)
                    }
                }
                is BridgeEvent.ProbeRssi -> current.copy(probeRssiDbm = event.dbm)
                is BridgeEvent.Temperature ->
                    current.copy(probeConnected = true, reading = event.reading)
            }
        }
    }

    private fun describe(e: Exception, address: BridgeAddress): String = when (e) {
        is SocketTimeoutException -> "Bridge silent for ${READ_TIMEOUT_MS / 1000}s"
        is ConnectException -> "Could not reach ${address.display}: ${e.message ?: "connection refused"}"
        is UnknownHostException -> "Unknown host: ${address.host}"
        else -> e.message ?: e.javaClass.simpleName
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        // The bridge guarantees a line at least every ~10s, even while scanning.
        const val READ_TIMEOUT_MS = 35_000
    }
}
