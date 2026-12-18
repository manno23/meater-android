package dev.meater.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeaterProtocolTest {
    @Test
    fun decodesValidatedPayload() {
        // tip raw 2121, ambient raw 2813 (from meater-golang's tests)
        val data = byteArrayOf(
            0x49, 0x08, 0x5d, 0x08, 0x65, 0x08, 0x74, 0x08, 0x77, 0x08, 0xfd.toByte(), 0x0a,
        )
        val r = MeaterProtocol.parseTemperature(data)
        assertEquals((2121 + 8) / 32.0, r.tipCelsius, 1e-9)
        assertEquals((2813 + 8) / 32.0, r.ambientCelsius, 1e-9)
    }

    @Test
    fun fullCookingRangeDoesNotSaturate() {
        val r = MeaterProtocol.parseTemperature(byteArrayOf(0xd8.toByte(), 0x0b, 0, 0))
        assertEquals((3032 + 8) / 32.0, r.tipCelsius, 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsShortPayload() {
        MeaterProtocol.parseTemperature(byteArrayOf(1, 2))
    }

    @Test
    fun matchesProbeNames() {
        assertTrue(MeaterProtocol.isProbeName("MEATER+"))
        assertTrue(!MeaterProtocol.isProbeName("Other"))
    }
}
