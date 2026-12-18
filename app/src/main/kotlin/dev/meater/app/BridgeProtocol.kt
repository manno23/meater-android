package dev.meater.app

/**
 * Wire protocol spoken by the ESP32 WiFi/Ethernet bridge (firmware/README.md),
 * ASCII, one newline-terminated line per message:
 *
 *   T <hex>          raw temperature characteristic payload, hex encoded
 *   S connected      bridge's GATT link to the probe is live
 *   S disconnected   probe not connected; bridge keeps rescanning
 *   R <dBm>          probe BLE RSSI
 *   # <text>         banner / scan keepalive, ignored
 */
sealed interface BridgeEvent {
    data class Temperature(val reading: Reading) : BridgeEvent
    data class ProbeConnected(val connected: Boolean) : BridgeEvent
    data class ProbeRssi(val dbm: Int) : BridgeEvent
}

object BridgeProtocol {
    /** Parses one protocol line; returns null for banners, blank or malformed lines. */
    fun parseLine(line: String): BridgeEvent? {
        val text = line.trim()
        return when {
            text.isEmpty() || text.startsWith("#") -> null
            text == "S connected" -> BridgeEvent.ProbeConnected(true)
            text == "S disconnected" -> BridgeEvent.ProbeConnected(false)
            text.startsWith("R ") ->
                text.removePrefix("R ").trim().toIntOrNull()?.let { BridgeEvent.ProbeRssi(it) }
            text.startsWith("T ") -> {
                val payload = decodeHex(text.removePrefix("T ").trim()) ?: return null
                runCatching { MeaterProtocol.parseTemperature(payload) }
                    .getOrNull()
                    ?.let { BridgeEvent.Temperature(it) }
            }
            else -> null
        }
    }

    /** Decodes an even-length hex string; returns null when malformed. */
    internal fun decodeHex(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hexDigit(hex[i * 2]) ?: return null
            val lo = hexDigit(hex[i * 2 + 1]) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun hexDigit(c: Char): Int? = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> null
    }
}

/** Bridge target parsed from user input: host or host:port, default port 9000. */
data class BridgeAddress(val host: String, val port: Int) {
    val display: String
        get() = if (port == DEFAULT_PORT) host else "$host:$port"

    companion object {
        const val DEFAULT_PORT = 9000

        fun parse(input: String): BridgeAddress? {
            val raw = input.trim()
            if (raw.isEmpty() || raw.any { it.isWhitespace() }) return null

            val host: String
            val port: Int

            if (raw.startsWith("[")) {
                val end = raw.indexOf(']')
                if (end <= 1) return null
                host = raw.substring(1, end)
                val rest = raw.substring(end + 1)
                port = when {
                    rest.isEmpty() -> DEFAULT_PORT
                    rest.startsWith(":") -> rest.substring(1).toIntOrNull() ?: return null
                    else -> return null
                }
            } else {
                val firstColon = raw.indexOf(':')
                if (firstColon == -1) {
                    host = raw
                    port = DEFAULT_PORT
                } else {
                    // Unbracketed IPv6 is ambiguous; require [addr]:port for IPv6.
                    if (raw.indexOf(':', firstColon + 1) != -1) return null
                    host = raw.substring(0, firstColon)
                    port = raw.substring(firstColon + 1).toIntOrNull() ?: return null
                }
            }

            if (host.isBlank() || port !in 1..65535) return null
            return BridgeAddress(host, port)
        }
    }
}
