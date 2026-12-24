package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome

/** Why the password did not put this phone's key on the computer. */
public sealed interface KeyInstallError {
    /** The computer refused the password. */
    public data object WrongPassword : KeyInstallError

    /** The computer does not sign anybody in with a password (US-005.6). */
    public data object PasswordOff : KeyInstallError

    /** There was no connection to type the password into. */
    public data class NotReached(val cause: ConnectError) : KeyInstallError

    /** Signed in, but the line could not be added. */
    public data object NotWritten : KeyInstallError
}

/** Puts this phone's key on a computer with the password of the person, once (US-005). */
public fun interface KeyInstaller {
    /**
     * Signs in with [password] to the computer at [address], only if it proves the [pinned] identity, adds [line] and
     * ends the connection. The password is used once: the array is overwritten before this returns.
     */
    public suspend fun install(
        address: SshAddress,
        pinned: HostKey,
        password: CharArray,
        line: String,
    ): Outcome<Unit, KeyInstallError>
}

/**
 * Adds [line] to the keys that may sign in, unless one with the same limits and key is there already, whatever its
 * comment (US-005.3). Missing folder and file are made for the owner only; every other line stays byte for byte.
 * [line] holds no single quote ([PhoneKeys] builds it from a fixed alphabet).
 */
public fun appendKeyScript(line: String): String {
    val withoutComment = line.split(' ').take(PARTS_BEFORE_COMMENT).joinToString(" ")
    return """
        umask 077
        mkdir -p ~/.ssh || exit 1
        awk -v want='$withoutComment' 'index($0, want) == 1 { found = 1 } END { exit !found }' \
            ~/.ssh/authorized_keys 2>/dev/null && exit 0
        printf '\n%s\n' '$line' >> ~/.ssh/authorized_keys
    """.trimIndent()
}

/** `options type key`; the comment with the name of the phone and the day follows. */
private const val PARTS_BEFORE_COMMENT = 3
