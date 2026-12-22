package com.vibeskoding.familiar.core.seed

import org.koin.core.Koin

/** Seeded violation: a DI framework instead of constructor injection (TE-121). */
public fun seededContainer(koin: Koin): Koin = koin
