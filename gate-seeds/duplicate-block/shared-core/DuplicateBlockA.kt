package com.vibeskoding.familiar.core.seed

/** Seeded violation: a block of more than 50 tokens repeated in two files must fail the duplicate gate (TE-119). */
public fun seededDuplicateOne(): String {
    val first = listOf(1, 2, 3, 4, 5).map { it * 2 }.filter { it > 2 }
    val second = first.zip(first.reversed()).map { (a, b) -> a + b }
    val third = second.groupBy { it % 3 }.mapValues { (_, v) -> v.sum() }
    val fourth = third.entries.sortedBy { it.key }.map { "${it.key}=${it.value}" }
    return fourth.joinToString(separator = ";") + first.size + second.size
}
