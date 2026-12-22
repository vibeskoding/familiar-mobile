package com.vibeskoding.familiar.core.seed

import java.util.UUID

/** Seeded violation: a JVM-only import in commonMain must fail the build (TE-01). */
public fun seededRandomId(): String = UUID.randomUUID().toString()
