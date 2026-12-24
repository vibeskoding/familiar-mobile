package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.core.signing.P256PublicKey
import com.vibeskoding.familiar.core.signing.Sha256
import java.security.MessageDigest
import java.security.PublicKey
import java.security.interfaces.ECPublicKey

/** SHA-256 of the platform. */
internal val JvmSha256 = Sha256 { bytes -> MessageDigest.getInstance("SHA-256").digest(bytes) }

/** [key] as a P-256 key, or null when it is of another kind. */
internal fun p256Of(key: PublicKey): P256PublicKey? = (key as? ECPublicKey)?.w?.let {
    P256PublicKey.of(it.affineX.toByteArray(), it.affineY.toByteArray())
}
