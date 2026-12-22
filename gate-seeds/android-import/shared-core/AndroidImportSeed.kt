package com.vibeskoding.familiar.core.seed

import android.util.Log

/** Seeded violation: an Android import in commonMain must fail the build (TE-01). */
public fun seededLog(message: String): Int = Log.d("seed", message)
