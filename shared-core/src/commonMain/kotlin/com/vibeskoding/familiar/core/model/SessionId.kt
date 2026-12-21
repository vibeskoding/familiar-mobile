package com.vibeskoding.familiar.core.model

import com.vibeskoding.familiar.core.result.Outcome
import kotlin.jvm.JvmInline

/** Why a raw identifier from the host was rejected. */
public sealed interface IdError {
    /** The identifier is empty. */
    public data object Blank : IdError

    /** The identifier is longer than [max] characters. */
    public data class TooLong(val max: Int) : IdError

    /** The identifier has a character outside `A-Z a-z 0-9 - _`. */
    public data class IllegalCharacter(val index: Int) : IdError
}

/**
 * Identifier of an agent session. The value comes from the host and is untrusted: it is size-capped and limited to a
 * path-safe alphabet, so it can later name a file without allowing `..` or `/`.
 */
@JvmInline
public value class SessionId private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        /** Longest accepted identifier, in characters. */
        public const val MAX_LENGTH: Int = 128

        /** Validates [raw]; O(n) time, O(1) space for n = at most [MAX_LENGTH] + 1 inspected characters. */
        public fun parse(raw: String): Outcome<SessionId, IdError> = when {
            raw.isEmpty() -> Outcome.Failure(IdError.Blank)
            raw.length > MAX_LENGTH -> Outcome.Failure(IdError.TooLong(MAX_LENGTH))
            else -> parseAlphabet(raw)
        }

        private fun parseAlphabet(raw: String): Outcome<SessionId, IdError> {
            val illegal = raw.indexOfFirst { !it.isAllowed() }
            return if (illegal < 0) {
                Outcome.Success(SessionId(raw))
            } else {
                Outcome.Failure(IdError.IllegalCharacter(illegal))
            }
        }

        private fun Char.isAllowed(): Boolean =
            this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '-' || this == '_'
    }
}
