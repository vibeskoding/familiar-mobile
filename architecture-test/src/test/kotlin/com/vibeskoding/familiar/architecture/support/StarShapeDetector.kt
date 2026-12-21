package com.vibeskoding.familiar.architecture.support

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds star and spark shapes in vector path data (trademark rule: no spark or asterisk shapes). It reads the straight-line
 * sub-paths (`M m L l H h V v Z z`), which is how Material icons draw their stars, and reports a sub-path as a star when it
 * has 8, 10, 12 or 16 vertices whose distances from the centre alternate between an outer and an inner radius.
 * O(n) time and space for n path characters.
 */
internal object StarShapeDetector {
    private val tokens = Regex("""([A-Za-z])|(-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?)""")
    private val vertexCounts = setOf(8, 10, 12, 16)
    private const val RADIUS_SPREAD = 0.2
    private const val MIN_RATIO = 0.25
    private const val MAX_RATIO = 0.65
    private const val EPSILON = 1e-6

    private data class Point(val x: Double, val y: Double)

    /** True when any sub-path of [pathData] is a star. */
    fun containsStar(pathData: String): Boolean = subPaths(pathData).any(::isStar)

    private fun subPaths(pathData: String): List<List<Point>> {
        val result = mutableListOf<List<Point>>()
        var current = mutableListOf<Point>()
        var curved = false
        var x = 0.0
        var y = 0.0
        var command = ' '
        val numbers = ArrayDeque<Double>()

        fun finish() {
            if (current.isNotEmpty() && !curved) result += current
            current = mutableListOf()
            curved = false
        }

        fun add(px: Double, py: Double) {
            x = px
            y = py
            current += Point(x, y)
        }

        fun consume() {
            when (command) {
                'M', 'L' -> while (numbers.size >= 2) add(numbers.removeFirst(), numbers.removeFirst())
                'm', 'l' -> while (numbers.size >= 2) add(x + numbers.removeFirst(), y + numbers.removeFirst())
                'H' -> while (numbers.isNotEmpty()) add(numbers.removeFirst(), y)
                'h' -> while (numbers.isNotEmpty()) add(x + numbers.removeFirst(), y)
                'V' -> while (numbers.isNotEmpty()) add(x, numbers.removeFirst())
                'v' -> while (numbers.isNotEmpty()) add(x, y + numbers.removeFirst())
                'Z', 'z', ' ' -> numbers.clear()
                else -> {
                    curved = true
                    numbers.clear()
                }
            }
        }

        for (match in tokens.findAll(pathData)) {
            val letter = match.groupValues[1]
            if (letter.isEmpty()) {
                numbers.addLast(match.groupValues[2].toDouble())
                continue
            }
            consume()
            command = letter[0]
            if (command == 'M' || command == 'm') finish()
            if (command == 'Z' || command == 'z') {
                current.firstOrNull()?.let { x = it.x; y = it.y }
            }
        }
        consume()
        finish()
        return result
    }

    private fun isStar(points: List<Point>): Boolean {
        val vertices = if (points.size > 1 && distance(points.first(), points.last()) < EPSILON) points.dropLast(1) else points
        if (vertices.size !in vertexCounts) return false
        val cx = vertices.sumOf { it.x } / vertices.size
        val cy = vertices.sumOf { it.y } / vertices.size
        val radii = vertices.map { hypot(it.x - cx, it.y - cy) }
        val even = radii.filterIndexed { index, _ -> index % 2 == 0 }
        val odd = radii.filterIndexed { index, _ -> index % 2 == 1 }
        val (outer, inner) = if (even.average() >= odd.average()) even to odd else odd to even
        val tight = spread(outer) <= RADIUS_SPREAD && spread(inner) <= RADIUS_SPREAD
        return tight && inner.average() / outer.average() in MIN_RATIO..MAX_RATIO
    }

    private fun spread(values: List<Double>): Double = (values.max() - values.min()) / values.average()

    private fun distance(a: Point, b: Point): Double = abs(a.x - b.x) + abs(a.y - b.y)
}
