package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.host.transport.HostKey
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import java.security.PublicKey

/**
 * Accepts exactly one host key, the [pinned] one, byte for byte; with `null` it accepts none. This is the only verifier
 * in the app: there is no way to connect without a verified key (US-004, US-006). [offered] is the key of the server.
 */
internal class PinnedHostKeyVerifier(private val pinned: HostKey?) : HostKeyVerifier {
    /** The last key the server presented; written by the library's reader thread. */
    @Volatile
    var offered: HostKey? = null
        private set

    override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
        val presented = hostKeyOf(key)
        offered = presented
        return presented == pinned
    }

    /** Asks the server for the pinned key type first, so a second key type of the same server is no alarm (US-006.1). */
    override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = listOfNotNull(pinned?.type)

    private fun hostKeyOf(key: PublicKey): HostKey =
        HostKey(KeyType.fromKey(key).toString(), Buffer.PlainBuffer().putPublicKey(key).compactData)
}
