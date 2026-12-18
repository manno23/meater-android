package dev.meater.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var client: MeaterBleClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        client = MeaterBleClient(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { Screen(client) }
            }
        }
    }

    override fun onDestroy() {
        client.stop()
        super.onDestroy()
    }
}

private val permissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

@Composable
private fun Screen(client: MeaterBleClient) {
    val state by client.state.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.all { granted -> granted }) client.start()
    }

    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Meater Monitor", style = MaterialTheme.typography.headlineMedium)
        when (val s = state) {
            ProbeState.Idle -> Text("Not connected")
            ProbeState.Scanning -> Text("Scanning for probe…")
            ProbeState.Connecting -> Text("Connecting…")
            is ProbeState.Error -> Text("Error: ${s.message}")
            is ProbeState.Connected -> {
                val r = s.reading
                if (r == null) {
                    Text("Waiting for data…")
                } else {
                    Text("Tip: ${fmt(r.tipCelsius)} °C / ${fmt(r.tipFahrenheit)} °F", style = MaterialTheme.typography.headlineSmall)
                    Text("Ambient: ${fmt(r.ambientCelsius)} °C / ${fmt(r.ambientFahrenheit)} °F")
                }
            }
        }
        if (state is ProbeState.Idle || state is ProbeState.Error) {
            Button(onClick = { launcher.launch(permissions) }) { Text("Scan") }
        } else {
            Button(onClick = { client.stop() }) { Text("Disconnect") }
        }
    }
}

private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
