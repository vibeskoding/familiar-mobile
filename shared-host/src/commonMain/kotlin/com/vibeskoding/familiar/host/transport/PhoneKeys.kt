package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.Outcome

/** Why this phone has no usable key. */
public sealed interface PhoneKeyError {
    /** The key store of the phone refused; [reason] is safe to log. */
    public data class KeyStoreFailed(val reason: String) : PhoneKeyError
}

/**
 * The public half of this phone's SSH key. [authorizedKeysLine] is the line that allows this phone on a computer,
 * limited to what the app needs. There is no way to read the private half (SR-02).
 */
public data class PhonePublicKey(val authorizedKeysLine: String)

/** Gives this phone's SSH key, made on the phone at the first call. */
public fun interface PhoneKeys {
    public suspend fun publicKey(): Outcome<PhonePublicKey, PhoneKeyError>
}
