package com.vibeskoding.familiar.core.seed

/** Seeded violation: an unchecked cast must fail the build (TE-119). */
public fun seededUncheckedCast(value: Any): List<String> = value as List<String>
