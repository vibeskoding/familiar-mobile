package com.vibeskoding.familiar.adapter.cli

/** Why an argument list could not be built. */
public sealed interface ArgvError {
    /** The session id is not a canonical UUID. */
    public data object InvalidSessionId : ArgvError
}
