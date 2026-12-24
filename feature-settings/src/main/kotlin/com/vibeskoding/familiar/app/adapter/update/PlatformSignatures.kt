package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.update.SignatureCheck
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

private const val ALGORITHM = "Ed25519"
private const val RAW_KEY_BYTES = 32

/** The fixed bytes before a raw Ed25519 key in its X.509 form (RFC 8410 section 4). */
private val KEY_PREFIX = "302a300506032b6570032100".hexToByteArray()

/** Ed25519 of the platform (Android 13 and later; Java 15 and later in tests). */
class PlatformSignatures : SignatureCheck {
    // reason: any failure to read an untrusted signature means "not valid"; there is no cause to keep
    @Suppress("SwallowedException")
    override fun isValid(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != RAW_KEY_BYTES) return false
        return try {
            val key = KeyFactory.getInstance(ALGORITHM).generatePublic(X509EncodedKeySpec(KEY_PREFIX + publicKey))
            with(Signature.getInstance(ALGORITHM)) {
                initVerify(key)
                update(message)
                verify(signature)
            }
        } catch (_: GeneralSecurityException) {
            false
        }
    }
}
