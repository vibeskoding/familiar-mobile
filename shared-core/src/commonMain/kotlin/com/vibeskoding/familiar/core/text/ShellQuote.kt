package com.vibeskoding.familiar.core.text

import com.vibeskoding.familiar.core.result.Outcome

/** Why a text cannot be passed to a shell as one argument. */
public sealed interface ShellQuoteError {
    /** The text holds NUL, which no command line can carry. */
    public data object HoldsNul : ShellQuoteError
}

/**
 * [argument] as exactly one word of a POSIX shell: wrapped in single quotes, with every single quote inside closed,
 * escaped and reopened. Nothing in the text is expanded or interpreted, whatever it holds (SR-21). This is the only
 * place that quotes for a shell. O(n) time and space in the length of the text.
 */
public fun shellQuote(argument: String): Outcome<String, ShellQuoteError> = if ('\u0000' in argument) {
    Outcome.Failure(ShellQuoteError.HoldsNul)
} else {
    Outcome.Success("'" + argument.replace("'", "'\\''") + "'")
}
