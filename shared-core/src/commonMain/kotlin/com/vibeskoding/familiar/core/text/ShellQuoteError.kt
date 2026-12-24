package com.vibeskoding.familiar.core.text

/** Why a text cannot be passed to a shell as one argument. */
public sealed interface ShellQuoteError {
    /** The text holds NUL, which no command line can carry. */
    public data object HoldsNul : ShellQuoteError
}
