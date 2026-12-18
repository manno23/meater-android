package dev.meater.app

import java.util.UUID

/**
 * MEATER BLE protocol constants and decoder, ported from
 * https://github.com/awlx/meater-golang (internal/meater/meater.go).
 * The protocol is unofficial and based on community reverse-engineering.
 */
object MeaterProtocol {
    const val NAME_PREFIX = "MEATER"

    val SERVICE_UUID: UUID = UUID.fromString("c9e2746c-59f1-4e54-a0dd-e1e54555cf8b")
    val TEMPERATURE_CHAR_UUID: UUID = UUID.fromString("7edda774-045e-4bbf-909b-45d1991a2876")
    val BATTERY_CHAR_UUID: UUID = UUID.fromString("2adb4877-68d8-4884-bd3c-d83853bf27b8")
    val CCC_DESCRIPTOR_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    fun isProbeName(name: String?): Boolean = name?.startsWith(NAME_PREFIX) == true

    /** Decodes a temperature payload; throws [IllegalArgumentException] if too short. */
    fun parseTemperature(data: ByteArray): Reading {
        require(data.size >= 4) { "temperature payload too short: ${data.size} bytes" }
        val tip = toCelsius(readInt16LE(data, 0))
        // The ambient sensor is at byte offset 10 on the 12-byte firmware.
        val ambient = if (data.size >= 12) toCelsius(readInt16LE(data, 10)) else 0.0
        return Reading(tip, ambient)
    }

    private fun toCelsius(raw: Int): Double = (raw + 8.0) / 32.0

    private fun readInt16LE(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0xFF) or ((b[offset + 1].toInt() and 0xFF) shl 8)).toShort().toInt()
}

data class Reading(val tipCelsius: Double, val ambientCelsius: Double) {
    val tipFahrenheit get() = tipCelsius * 9.0 / 5.0 + 32.0
    val ambientFahrenheit get() = ambientCelsius * 9.0 / 5.0 + 32.0
}
