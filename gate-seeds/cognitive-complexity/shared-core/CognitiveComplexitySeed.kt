package com.vibeskoding.familiar.core.seed

/** Seeded violation: nested decisions above the cognitive limit of 15 (CognitiveComplexMethod). */
public fun seededNesting(a: Boolean, b: Boolean, c: Boolean): Int {
    var total = 0
    if (a) {
        if (b) {
            if (c) {
                total += 1
            }
        }
    }
    if (a) {
        if (b) {
            if (c) {
                total += 1
            }
        }
    }
    if (a) {
        if (b) {
            if (c) {
                total += 1
            }
        }
    }
    return total
}
