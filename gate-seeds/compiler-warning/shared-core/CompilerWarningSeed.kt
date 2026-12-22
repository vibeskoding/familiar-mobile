package com.vibeskoding.familiar.core.seed

@Deprecated("Seeded: calling a deprecated function is a compiler warning")
public fun seededOldFunction(): Int = 1

/** Seeded violation: any compiler warning is an error (TE-119, allWarningsAsErrors). */
public fun seededCallsDeprecated(): Int = seededOldFunction()
