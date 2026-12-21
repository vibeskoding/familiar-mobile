package com.vibeskoding.familiar.architecture.support

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds star and spark shapes in vector path data (trademark rule: no spark or asterisk shapes). It reads the
 * straight-line sub-paths (`M m L l H h V v Z z`), which is how Material icons draw stars, and reports a sub-path as
 * a star when it has 8, 10, 12 or 16 vertices whose distances from the centre alternate between an outer and an inner
 * radius. O(n) time and space for n path characters.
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
    fun containsStar(pathData: String): Boolean = SubPathReader().read(pathData).any(::isStar)

    /** Reads the straight-line sub-paths of path data; a sub-path with a curve or arc is dropped. */
    private class SubPathReader {
        private val result = mutableListOf<List<Point>>()
        private val current = mutableListOf<Point>()
        private val numbers = ArrayDeque<Double>()
        private var curved = false
        private var x = 0.0
        private var y = 0.0
        private var command = ' '

        fun read(pathData: String): List<List<Point>> {
            for (match in tokens.findAll(pathData)) {
                val letter = match.groupValues[1]
                if (letter.isEmpty()) numbers.addLast(match.groupValues[2].toDouble()) else begin(letter[0])
            }
            applyNumbers()
            endSubPath()
            return result
        }

        private fun begin(next: Char) {
            applyNumbers()
            command = next
            if (next == 'M' || next == 'm') endSubPath()
            if (next == 'Z' || next == 'z') current.firstOrNull()?.let { moveTo(it.x, it.y, record = false) }
        }

        private fun endSubPath() {
            if (current.isNotEmpty() && !curved) result += current.toList()
            current.clear()
            curved = false
        }

        private fun moveTo(px: Double, py: Double, record: Boolean = true) {
            x = px
            y = py
            if (record) current += Point(x, y)
        }

        private fun applyNumbers() {
            when (command) {
                'M', 'L' -> pairs { dx, dy -> moveTo(dx, dy) }

                'm', 'l' -> pairs { dx, dy -> moveTo(x + dx, y + dy) }

                'H' -> singles { moveTo(it, y) }

                'h' -> singles { moveTo(x + it, y) }

                'V' -> singles { moveTo(x, it) }

                'v' -> singles { moveTo(x, y + it) }

                'Z', 'z', ' ' -> numbers.clear()

                else -> {
                    curved = true
                    numbers.clear()
                }
            }
        }

        private fun pairs(action: (Double, Double) -> Unit) {
            while (numbers.size >= 2) action(numbers.removeFirst(), numbers.removeFirst())
        }

        private fun singles(action: (Double) -> Unit) {
            while (numbers.isNotEmpty()) action(numbers.removeFirst())
        }
    }

    private fun isStar(points: List<Point>): Boolean {
        val vertices = if (points.size > 1 &&
            distance(points.first(), points.last()) < EPSILON
        ) {
            points.dropLast(1)
        } else {
            points
        }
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
