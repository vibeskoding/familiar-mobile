package com.vibeskoding.familiar.core.seed

/** Seeded violation: an unnamed number must fail the static analysis gate (TE-119). */
public fun seededMagicNumber(seconds: Int): Int = seconds * 86400 + 7
