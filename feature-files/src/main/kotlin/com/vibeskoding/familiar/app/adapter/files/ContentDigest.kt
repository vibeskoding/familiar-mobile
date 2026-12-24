package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import java.security.MessageDigest

private val SHA_256 = Sha256 { MessageDigest.getInstance("SHA-256").digest(it) }

/** The SHA-256 digest of [bytes] in lower-case hex. */
internal fun sha256Of(bytes: ByteArray): String = SHA_256.hex(bytes)
