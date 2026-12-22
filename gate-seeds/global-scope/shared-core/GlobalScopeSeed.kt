package com.vibeskoding.familiar.core.seed

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/** Seeded violation: GlobalScope must fail the static analysis gate (TE-119); the opt-in keeps the compiler quiet. */
@OptIn(DelicateCoroutinesApi::class)
public fun seededGlobalLaunch() {
    GlobalScope.launch { }
}
