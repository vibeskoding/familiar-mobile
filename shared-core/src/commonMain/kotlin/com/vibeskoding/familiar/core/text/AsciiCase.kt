package com.vibeskoding.familiar.core.text

/** A to Z in lower case, every other character as it is: a Unicode fold would take the long s for an s. */
public fun Char.asciiLower(): Char = if (this in 'A'..'Z') lowercaseChar() else this
