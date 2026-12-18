package dev.meater.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class BridgeClientTest {
    @Test
    fun connectsAndStreamsBridgeEvents() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(name = "test-bridge", isDaemon = true) {
            server.accept().use { s ->
                val w = PrintWriter(s.getOutputStream(), true)
                w.println("# meater-bridge on 127.0.0.1")
                w.println("S disconnected")
                w.println("T zz") // malformed line must not break the stream
                w.println("S connected")
                w.println("R -62")
                w.println("T 49085d08650874087708fd0a")
                // Keep the socket open until the client disconnects.
                s.getInputStream().read()
            }
        }
        val client = BridgeClient()
        try {
            client.connect("127.0.0.1:${server.localPort}")
            val state = awaitState(client) { it is BridgeState.Connected && it.reading != null }
            state as BridgeState.Connected
            assertTrue(state.probeConnected)
            assertEquals(-62, state.probeRssiDbm)
            val r = state.reading!!
            assertEquals((2121 + 8) / 32.0, r.tipCelsius, 1e-9)
            assertEquals((2813 + 8) / 32.0, r.ambientCelsius, 1e-9)
        } finally {
            client.disconnect()
            server.close()
            serverThread.join(2000)
        }
    }

    @Test
    fun rejectsInvalidAddress() {
        val client = BridgeClient()
        client.connect("not a host:9000")
        assertTrue(client.state.value is BridgeState.Error)
    }

    @Test
    fun reportsConnectionRefused() {
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val client = BridgeClient()
        try {
            client.connect("127.0.0.1:$port")
            val state = awaitState(client) { it is BridgeState.Error }
            assertTrue(state is BridgeState.Error)
        } finally {
            client.disconnect()
        }
    }

    private fun awaitState(
        client: BridgeClient,
        timeoutMs: Long = 3000,
        predicate: (BridgeState) -> Boolean,
    ): BridgeState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val state = client.state.value
            if (predicate(state)) return state
            Thread.sleep(10)
        }
        fail("timed out waiting for state; last state: ${client.state.value}")
        error("unreachable")
    }
}
