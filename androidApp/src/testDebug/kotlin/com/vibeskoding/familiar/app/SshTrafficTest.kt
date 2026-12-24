package com.vibeskoding.familiar.app

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bytes per line of a dump, and the IP and TCP headers without options and with timestamps over IPv6. */
private const val LINE = 16
private const val PLAIN_HEADER = 40
private const val LONG_HEADER = 72

class SshTrafficTest {
    /** The dump format of the platform, with [payload] after [headerBytes] bytes of IP and TCP header. */
    private fun report(payload: String, headerBytes: Int = PLAIN_HEADER): Throwable {
        val packet = ByteArray(headerBytes) { 0x45 } + payload.encodeToByteArray()
        val dump = packet.toList().chunked(LINE).withIndex().joinToString("\n") { (line, bytes) ->
            val hex = bytes.joinToString(" ") { "%02X".format(it) }
            "0x%08X %s ".format(line * LINE, hex) + bytes.joinToString("") { "." }
        }
        return IllegalStateException("Detected cleartext network traffic from UID 10216 to /10.0.2.2$dump")
    }

    @Test
    fun anSshConnectionIsRecognisedWhereverTheLineBreaks() {
        for (header in PLAIN_HEADER..LONG_HEADER) {
            assertTrue(SshTraffic.isBehind(report("SSH-2.0-SSHJ_0.50.0\r\n", header)), "$header")
        }
    }

    @Test
    fun otherTrafficWithoutTlsStaysAViolation() {
        assertFalse(SshTraffic.isBehind(report("GET / HTTP/1.1")))
        assertFalse(SshTraffic.isBehind(report("SSH-1.5-old\r\n")))
        assertFalse(SshTraffic.isBehind(report("")))
    }

    @Test
    fun otherViolationsAreNeverSsh() {
        assertFalse(SshTraffic.isBehind(IllegalStateException("A resource was acquired and never released")))
        assertFalse(SshTraffic.isBehind(IllegalStateException("SSH-2.0- in a text is no packet")))
        assertFalse(SshTraffic.isBehind(IllegalStateException(null as String?)))
    }
}
