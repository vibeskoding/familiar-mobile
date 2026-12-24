package com.vibeskoding.familiar.host.security

import com.vibeskoding.familiar.core.result.Outcome

/** Why the person was not confirmed. */
public sealed interface PersonCheckError {
    public data object Cancelled : PersonCheckError

    /** The phone has no fingerprint, face or screen lock set up. */
    public data object NotSetUp : PersonCheckError

    public data object LockedOut : PersonCheckError
}

/** Asks for the fingerprint, face or screen lock before something that is not an approval. */
public fun interface PersonCheck {
    /** Shows the system prompt with [reason]; it succeeds only for this one call. */
    public suspend fun confirm(reason: String): Outcome<Unit, PersonCheckError>
}
