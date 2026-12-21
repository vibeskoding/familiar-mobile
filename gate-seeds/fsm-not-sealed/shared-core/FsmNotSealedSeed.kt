package com.vibeskoding.familiar.core.seed

import com.vibeskoding.familiar.core.fsm.FsmState

/** Seeded violation: a state hierarchy root that is not sealed (TE-121). */
public data class SeededOpenState(val attempts: Int) : FsmState
