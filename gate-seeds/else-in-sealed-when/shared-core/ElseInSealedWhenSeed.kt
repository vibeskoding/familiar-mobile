package com.vibeskoding.familiar.core.seed

public sealed interface SeedShape {
    public data object Circle : SeedShape

    public data object Square : SeedShape
}

/** Seeded violation: `else` over a sealed type hides new cases and must fail the gate (TE-119). */
public fun seededElse(shape: SeedShape): String = when (shape) {
    SeedShape.Circle -> "round"
    else -> "other"
}
