package com.vibeskoding.familiar.adapter.cli

/** Why an argument list could not be built. */
public sealed interface ArgvError {
    /** The cleaned session name starts with `-`: the CLI could read it as a flag. */
    public data object NameStartsWithDash : ArgvError

    /** The session id is not a canonical UUID. */
    public data object InvalidSessionId : ArgvError
}
