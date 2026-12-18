package dev.meater.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeProtocolTest {
    @Test
    fun decodesTemperatureLine() {
        val event = BridgeProtocol.parseLine("T 49085d08650874087708fd0a")
        assertTrue(event is BridgeEvent.Temperature)
        val r = (event as BridgeEvent.Temperature).reading
        assertEquals((2121 + 8) / 32.0, r.tipCelsius, 1e-9)
        assertEquals((2813 + 8) / 32.0, r.ambientCelsius, 1e-9)
    }

    @Test
    fun acceptsUppercaseHex() {
        val event = BridgeProtocol.parseLine("T 49085D08650874087708FD0A")
        assertTrue(event is BridgeEvent.Temperature)
    }

    @Test
    fun parsesStatusAndRssi() {
        assertEquals(BridgeEvent.ProbeConnected(true), BridgeProtocol.parseLine("S connected"))
        assertEquals(BridgeEvent.ProbeConnected(false), BridgeProtocol.parseLine("S disconnected"))
        assertEquals(BridgeEvent.ProbeRssi(-62), BridgeProtocol.parseLine("R -62"))
    }

    @Test
    fun ignoresBannersAndMalformedLines() {
        assertNull(BridgeProtocol.parseLine(""))
        assertNull(BridgeProtocol.parseLine("# scanning for a MEATER probe"))
        assertNull(BridgeProtocol.parseLine("# meater-bridge on 192.168.1.42"))
        assertNull(BridgeProtocol.parseLine("T zz"))
        assertNull(BridgeProtocol.parseLine("T 4"))
        assertNull(BridgeProtocol.parseLine("T 0102")) // valid hex, too short for a payload
        assertNull(BridgeProtocol.parseLine("R ??"))
        assertNull(BridgeProtocol.parseLine("S unknown"))
        assertNull(BridgeProtocol.parseLine("nonsense"))
    }

    @Test
    fun parsesBridgeAddresses() {
        assertEquals(BridgeAddress("192.168.1.42", 9000), BridgeAddress.parse("192.168.1.42"))
        assertEquals(BridgeAddress("192.168.1.42", 9001), BridgeAddress.parse(" 192.168.1.42:9001 "))
        assertEquals(BridgeAddress("meater-bridge.local", 9000), BridgeAddress.parse("meater-bridge.local"))
        assertEquals(BridgeAddress("::1", 9000), BridgeAddress.parse("[::1]"))
        assertEquals(BridgeAddress("fe80::1", 9000), BridgeAddress.parse("[fe80::1]:9000"))

        assertNull(BridgeAddress.parse(""))
        assertNull(BridgeAddress.parse("host with space"))
        assertNull(BridgeAddress.parse("host:abc"))
        assertNull(BridgeAddress.parse("host:0"))
        assertNull(BridgeAddress.parse("host:99999"))
        assertNull(BridgeAddress.parse("2001:db8::1"))
        assertNull(BridgeAddress.parse("[::1"))
    }
}
