package com.vibeskoding.familiar.adapter.cli

/** Why an argument list could not be built. */
public sealed interface ArgvError {
    /** The session id is not a canonical UUID. */
    public data object InvalidSessionId : ArgvError

    /** A rename name that is empty once cleaned: `/rename ` with nothing after it is not sent. */
    public data object EmptyName : ArgvError
}
