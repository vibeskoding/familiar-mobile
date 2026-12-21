package com.vibeskoding.familiar.core.seed

/** Seeded violation: more decision points than the cyclomatic limit of 14 (CyclomaticComplexMethod). */
public fun seededBranches(text: String): Int {
    var total = 0
    if (text.startsWith("a")) total += 1
    if (text.startsWith("b")) total += 1
    if (text.startsWith("c")) total += 1
    if (text.startsWith("d")) total += 1
    if (text.startsWith("e")) total += 1
    if (text.startsWith("f")) total += 1
    if (text.startsWith("g")) total += 1
    if (text.startsWith("h")) total += 1
    if (text.startsWith("i")) total += 1
    if (text.startsWith("j")) total += 1
    if (text.startsWith("k")) total += 1
    if (text.startsWith("l")) total += 1
    if (text.startsWith("m")) total += 1
    if (text.startsWith("n")) total += 1
    if (text.startsWith("o")) total += 1
    return total
}
