package com.vibeskoding.familiar.app.data.store

import java.security.MessageDigest
import java.util.Base64

/**
 * The fingerprint a person compares with `ssh-keygen -lf` (US-004.2): `SHA256:` and the unpadded base64 of the SHA-256
 * of the SSH wire-format public key blob. It is computed, never stored, so it cannot disagree with the pinned key.
 * O(n) in the size of the blob.
 */
internal object HostKeyFingerprint {
    private const val PREFIX = "SHA256:"

    fun of(publicKeyBlob: ByteArray): String = PREFIX + Base64.getEncoder().withoutPadding().encodeToString(
        MessageDigest.getInstance("SHA-256").digest(publicKeyBlob),
    )
}
