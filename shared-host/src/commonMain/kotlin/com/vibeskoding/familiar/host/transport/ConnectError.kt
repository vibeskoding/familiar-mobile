package com.vibeskoding.familiar.host.transport

/** Why there is no connection to a computer. Raw library text never appears here (US-007.5). */
public sealed interface ConnectError {
    /** The name does not resolve to an address. */
    public data object UnknownName : ConnectError

    /** The computer answered that nothing listens on the port. */
    public data object Refused : ConnectError

    /** Nothing answered in time. */
    public data object TimedOut : ConnectError

    /** The network has no route to the computer, or the phone has no network. */
    public data object NoRoute : ConnectError

    /** Something answered, but it does not speak SSH. */
    public data object NotSsh : ConnectError

    /** The server and the app share no safe algorithm (US-004.5); [detail] names what the server offered. */
    public data class NoSafeAlgorithm(val detail: String) : ConnectError

    /** First contact: no key is pinned yet, so nothing was sent. The user compares [offered] and decides. */
    public data class UnverifiedIdentity(val offered: HostKey) : ConnectError

    /** The computer presented another key than the pinned one; the connection was ended before any sign-in. */
    public data class IdentityChanged(val pinned: HostKey, val offered: HostKey) : ConnectError

    /** The computer does not accept this phone's key for this user. */
    public data object SignInRefused : ConnectError

    /** This phone's key could not be created or used. */
    public data object PhoneKeyUnavailable : ConnectError

    /** The connection broke while it was being set up. */
    public data object Interrupted : ConnectError
}
