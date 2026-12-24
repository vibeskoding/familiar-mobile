package com.vibeskoding.familiar.core.computer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** US-003.3: the networks a key line accepts. */
class KeyLineTest {
    private fun address(vararg parts: Int) = ByteArray(parts.size) { parts[it].toByte() }

    @Test
    fun theNetworkOfAnAddressHasTheHostBitsCleared() {
        assertEquals("192.168.1.0/24", ipv4Network(address(192, 168, 1, 37), 24))
        assertEquals("10.4.16.0/20", ipv4Network(address(10, 4, 23, 200), 20))
        assertEquals("172.31.36.81/32", ipv4Network(address(172, 31, 36, 81), 32))
        assertEquals("128.0.0.0/1", ipv4Network(address(255, 255, 255, 255), 1))
    }

    @Test
    fun whatWouldLetEveryoneInIsNoNetwork() {
        assertNull(ipv4Network(address(192, 168, 1, 37), 0))
        assertNull(ipv4Network(address(192, 168, 1, 37), 33))
        assertNull(ipv4Network(ByteArray(16), 64))
    }

    @Test
    fun theLimitedLineNamesTailscaleAndEachNetworkOnce() {
        val line = "restrict,pty ecdsa AAAA familiar@phone 2026-12-24"
        val limited = limitedKeyLine(line, listOf("192.168.1.0/24", "192.168.1.0/24"))
        val expected = """restrict,pty,from="100.64.0.0/10,192.168.1.0/24" ecdsa AAAA familiar@phone 2026-12-24"""
        assertEquals(expected, limited)
        val tailscaleOnly = limitedKeyLine("restrict,pty ecdsa AAAA", emptyList())
        assertEquals("""restrict,pty,from="100.64.0.0/10" ecdsa AAAA""", tailscaleOnly)
    }
}
