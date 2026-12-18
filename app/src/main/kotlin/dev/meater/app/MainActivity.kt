package dev.meater.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var client: BridgeClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        client = BridgeClient()
        val prefs = getSharedPreferences("bridge", MODE_PRIVATE)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Screen(
                        client = client,
                        initialAddress = prefs.getString("address", "").orEmpty(),
                        onSaveAddress = { address ->
                            prefs.edit().putString("address", address).apply()
                        },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        client.disconnect()
        super.onDestroy()
    }
}

@Composable
private fun Screen(
    client: BridgeClient,
    initialAddress: String,
    onSaveAddress: (String) -> Unit,
) {
    val state by client.state.collectAsState()
    var address by rememberSaveable { mutableStateOf(initialAddress) }
    val editable = state is BridgeState.Idle || state is BridgeState.Error

    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Meater Monitor", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Bridge address") },
            placeholder = { Text("192.168.1.42:9000") },
            supportingText = { Text("IP shown on the bridge OLED (NET line); port defaults to 9000") },
            singleLine = true,
            enabled = editable,
            modifier = Modifier.fillMaxWidth(),
        )
        when (val s = state) {
            BridgeState.Idle -> Text("Not connected")
            is BridgeState.Connecting -> Text("Connecting to ${s.address}…")
            is BridgeState.Error -> Text("Error: ${s.message}")
            is BridgeState.Connected -> {
                Text("Bridge: connected (${s.address})")
                Text(if (s.probeConnected) "Probe: connected" else "Probe: searching…")
                s.probeRssiDbm?.let { Text("Probe signal: $it dBm") }
                val r = s.reading
                if (r != null) {
                    Text(
                        "Tip: ${fmt(r.tipCelsius)} °C / ${fmt(r.tipFahrenheit)} °F",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text("Ambient: ${fmt(r.ambientCelsius)} °C / ${fmt(r.ambientFahrenheit)} °F")
                } else if (s.probeConnected) {
                    Text("Waiting for data…")
                }
            }
        }
        if (editable) {
            Button(
                onClick = {
                    onSaveAddress(address)
                    client.connect(address)
                },
                enabled = address.isNotBlank(),
            ) { Text("Connect") }
        } else {
            Button(onClick = { client.disconnect() }) { Text("Disconnect") }
        }
    }
}

private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
