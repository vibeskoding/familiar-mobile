package com.vibeskoding.familiar.core.connection

import com.vibeskoding.familiar.core.fsm.FsmState

/** Why a computer cannot be reached without the person doing something. */
public enum class OfflineReason {
    /** The phone has no network; the connection comes back with it. */
    NoNetwork,

    /** The network or the computer does not answer. */
    Unreachable,

    /** The computer refused this phone's key. */
    SignInRefused,

    /** The computer's identity was never confirmed, or it changed. Never connected past this. */
    IdentityNotTrusted,

    /** The computer has no usable algorithm or is not an SSH server. */
    Incompatible,
}

/** State of the one connection to a computer. */
public sealed interface ConnectionState : FsmState {
    /** Not asked for yet, or closed by the person. */
    public data object Idle : ConnectionState

    /** The first attempt runs. */
    public data object Connecting : ConnectionState

    /** Live since [sinceMillis] (epoch). */
    public data class Online(val sinceMillis: Long) : ConnectionState

    /** It was live and is being restored; cached content stays readable. The next try is at [retryAtMillis] (epoch). */
    public data class Reconnecting(val attempt: Int, val retryAtMillis: Long) : ConnectionState

    /** Automatic tries stopped. */
    public data class Offline(val reason: OfflineReason) : ConnectionState

    /** Released to save battery; it returns when a screen or a watched session needs it. */
    public data object Suspended : ConnectionState
}
