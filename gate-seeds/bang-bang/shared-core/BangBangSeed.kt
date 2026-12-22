package com.vibeskoding.familiar.core.seed

/** Seeded violation: `!!` must fail the static analysis gate (TE-119). */
public fun seededBangBang(text: String?): Int = text!!.length
