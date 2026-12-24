package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import java.security.MessageDigest
import java.util.Base64

/** What the person has to do or decide before the app can connect. */
@Immutable
sealed interface ConnectionBlocker {
    /** First contact: compare [fingerprint] with what [checkCommand] prints on the computer. [offered] is that key. */
    data class VerifyIdentity(val offered: HostKey, val fingerprint: String, val checkCommand: String) :
        ConnectionBlocker

    /**
     * Another key than the [pinned] one: a hard stop. Only the person replaces the saved key, after comparing
     * [offeredFingerprint] with what [checkCommand] prints on the computer (US-006.5).
     */
    data class IdentityChanged(val pinned: HostKey, val offered: HostKey) : ConnectionBlocker {
        val pinnedFingerprint: String get() = fingerprintOf(pinned)
        val offeredFingerprint: String get() = fingerprintOf(offered)
        val checkCommand: String get() = checkCommandFor(offered)
    }

    /** The computer does not know this phone's key. */
    data object AllowPhone : ConnectionBlocker

    /** The server offers only unsafe algorithms. */
    data class OutdatedServer(val offered: String) : ConnectionBlocker

    data object NoPhoneKey : ConnectionBlocker
}

/** What [error] asks of the person, or `null` when the app goes on by itself. */
internal fun blockerOf(error: ConnectError?): ConnectionBlocker? = when (error) {
    is ConnectError.UnverifiedIdentity -> ConnectionBlocker.VerifyIdentity(
        offered = error.offered,
        fingerprint = fingerprintOf(error.offered),
        checkCommand = checkCommandFor(error.offered),
    )

    is ConnectError.IdentityChanged -> ConnectionBlocker.IdentityChanged(error.pinned, error.offered)

    ConnectError.SignInRefused -> ConnectionBlocker.AllowPhone

    is ConnectError.NoSafeAlgorithm -> ConnectionBlocker.OutdatedServer(error.detail)

    ConnectError.PhoneKeyUnavailable -> ConnectionBlocker.NoPhoneKey

    null, ConnectError.Interrupted, ConnectError.NoRoute, ConnectError.NotSsh, ConnectError.Refused,
    ConnectError.TimedOut, ConnectError.UnknownName,
    -> null
}

/** As `ssh-keygen -lf` prints it: `SHA256:` and the unpadded base64 of the digest of the wire-format key (US-004.2). */
internal fun fingerprintOf(key: HostKey): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(key.blob)
    return "SHA256:${Base64.getEncoder().withoutPadding().encodeToString(digest)}"
}

/** The command that prints the fingerprint of the same key on the computer; the file is named after the key type. */
private fun checkCommandFor(key: HostKey): String {
    val file = when {
        key.type.startsWith("ecdsa") -> "ecdsa"
        key.type == "ssh-rsa" -> "rsa"
        else -> "ed25519"
    }
    return "ssh-keygen -lf /etc/ssh/ssh_host_${file}_key.pub"
}
