package com.vibeskoding.familiar.app.adapter.ssh

import com.hierynomus.sshj.key.KeyAlgorithm
import com.hierynomus.sshj.key.KeyAlgorithms
import net.schmizz.sshj.signature.Signature
import java.security.PrivateKey
import java.security.Signature as JcaSignature

private const val ECDSA_P256 = "SHA256withECDSA"

/**
 * ECDSA P-256 that can sign with a key that never leaves the secure hardware. The library asks one fixed provider for
 * every signature, and a key of the Android Keystore works only with the Keystore's own. Without a named provider the
 * platform picks the one that accepts the key. Checking a server's signature stays with the library.
 */
private class HardwareKeySignature(private val library: Signature) : Signature by library {
    private var signer: JcaSignature? = null

    override fun initSign(prvkey: PrivateKey) {
        signer = JcaSignature.getInstance(ECDSA_P256).apply { initSign(prvkey) }
    }

    override fun update(H: ByteArray) = update(H, 0, H.size)

    override fun update(H: ByteArray, off: Int, len: Int) {
        signer?.update(H, off, len) ?: library.update(H, off, len)
    }

    override fun sign(): ByteArray = signer?.sign() ?: library.sign()
}

/** `ecdsa-sha2-nistp256` with [HardwareKeySignature]; everything else is the library's own algorithm. */
internal class HardwareKeyAlgorithm private constructor(private val library: KeyAlgorithm) : KeyAlgorithm by library {
    override fun newSignature(): Signature = HardwareKeySignature(library.newSignature())

    /** Registers the algorithm with a connection. */
    object Factory : net.schmizz.sshj.common.Factory.Named<KeyAlgorithm> {
        private val library = KeyAlgorithms.ECDSASHANistp256()

        override fun getName(): String = library.name

        override fun create(): KeyAlgorithm = HardwareKeyAlgorithm(library.create())
    }
}
