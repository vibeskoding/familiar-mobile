package com.vibeskoding.familiar.core.seed

public sealed interface SeedLight {
    public data object Red : SeedLight

    public data object Green : SeedLight
}

/** Seeded violation: a `when` statement over a sealed type that misses a case must not compile (TE-121). */
public fun seededDescribe(light: SeedLight): String {
    var text = ""
    when (light) {
        SeedLight.Red -> text = "stop"
    }
    return text
}
