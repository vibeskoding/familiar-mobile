package com.vibeskoding.familiar.architecture.support

internal data class Point(val x: Double, val y: Double)

/** One sub-path: its points, and whether any segment of it was a curve or an arc. */
internal data class Ring(val points: List<Point>, val curved: Boolean)

/**
 * Turns vector path data into rings of points: every sub-path becomes a list of vertices, and every curve is flattened
 * to [CURVE_STEPS] points per segment (arcs contribute their end point). Supports `M L H V C S Q T A Z` in absolute and
 * relative form. O(n) time and space for n path characters.
 */
internal object PathGeometry {
    const val CURVE_STEPS = 8
    private val paramCounts = mapOf(
        'm' to 2, 'l' to 2, 'h' to 1, 'v' to 1, 'c' to 6, 's' to 4, 'q' to 4, 't' to 2,
        'a' to 7,
    )

    fun rings(pathData: String): List<Ring> = Walker(pathData).run()

    private class Walker(private val s: String) {
        private val rings = mutableListOf<Ring>()
        private val ring = mutableListOf<Point>()
        private var curved = false
        private var i = 0
        private var cur = Point(0.0, 0.0)
        private var start = Point(0.0, 0.0)
        private var control: Point? = null

        fun run(): List<Ring> {
            var command = ' '
            while (skipSeparators()) {
                if (s[i].isLetter()) {
                    command = s[i++]
                    if (command == 'Z' || command == 'z') close()
                } else if (command.lowercaseChar() in paramCounts) {
                    command = execute(command)
                } else {
                    i++
                }
            }
            flush()
            return rings
        }

        private fun skipSeparators(): Boolean {
            while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
            return i < s.length
        }

        private fun number(): Double {
            skipSeparators()
            val begin = i
            skipSign()
            skipDigits()
            if (i < s.length && s[i] == '.') {
                i++
                skipDigits()
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                i++
                skipSign()
                skipDigits()
            }
            return s.substring(begin, i).toDoubleOrNull() ?: Double.NaN.also { i = maxOf(i, begin + 1) }
        }

        private fun skipSign() {
            if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
        }

        private fun skipDigits() {
            while (i < s.length && s[i].isDigit()) i++
        }

        private fun flag(): Double {
            skipSeparators()
            return if (i < s.length && (s[i] == '0' || s[i] == '1')) (s[i++] - '0').toDouble() else Double.NaN
        }

        private fun target(relative: Boolean, x: Double, y: Double) =
            if (relative) Point(cur.x + x, cur.y + y) else Point(x, y)

        /** Runs one parameter group of [command]; returns the command that an implicit repeat uses. */
        private fun execute(command: Char): Char {
            val relative = command.isLowerCase()
            when (command.lowercaseChar()) {
                'm' -> {
                    flush()
                    moveTo(target(relative, number(), number()))
                    return if (relative) 'l' else 'L'
                }

                'l' -> lineTo(target(relative, number(), number()))

                'h' -> lineTo(Point(number() + if (relative) cur.x else 0.0, cur.y))

                'v' -> lineTo(Point(cur.x, number() + if (relative) cur.y else 0.0))

                'c' -> cubic(relative)

                's' -> smoothCubic(relative)

                'q' -> quadratic(relative)

                't' -> smoothQuadratic(relative)

                else -> arc(relative)
            }
            return command
        }

        private fun moveTo(p: Point) {
            cur = p
            start = p
            control = null
            ring += p
        }

        private fun lineTo(p: Point) {
            cur = p
            control = null
            ring += p
        }

        private fun close() {
            cur = start
            control = null
        }

        private fun flush() {
            if (ring.isNotEmpty()) rings += Ring(ring.toList(), curved)
            ring.clear()
            curved = false
        }

        private fun cubic(relative: Boolean) {
            val c1 = target(relative, number(), number())
            val c2 = target(relative, number(), number())
            cubicTo(c1, c2, target(relative, number(), number()))
        }

        private fun smoothCubic(relative: Boolean) {
            val c2 = target(relative, number(), number())
            cubicTo(reflected(), c2, target(relative, number(), number()))
        }

        private fun cubicTo(c1: Point, c2: Point, end: Point) {
            val from = cur
            curved = true
            for (step in 1..CURVE_STEPS) {
                val t = step.toDouble() / CURVE_STEPS
                val u = 1 - t
                ring += Point(
                    u * u * u * from.x + 3 * u * u * t * c1.x + 3 * u * t * t * c2.x + t * t * t * end.x,
                    u * u * u * from.y + 3 * u * u * t * c1.y + 3 * u * t * t * c2.y + t * t * t * end.y,
                )
            }
            cur = end
            control = c2
        }

        private fun quadratic(relative: Boolean) {
            val c = target(relative, number(), number())
            quadraticTo(c, target(relative, number(), number()))
        }

        private fun smoothQuadratic(relative: Boolean) = quadraticTo(reflected(), target(relative, number(), number()))

        private fun quadraticTo(c: Point, end: Point) {
            val from = cur
            curved = true
            for (step in 1..CURVE_STEPS) {
                val t = step.toDouble() / CURVE_STEPS
                val u = 1 - t
                ring += Point(
                    u * u * from.x + 2 * u * t * c.x + t * t * end.x,
                    u * u * from.y + 2 * u * t * c.y + t * t * end.y,
                )
            }
            cur = end
            control = c
        }

        private fun reflected(): Point = control?.let { Point(2 * cur.x - it.x, 2 * cur.y - it.y) } ?: cur

        private fun arc(relative: Boolean) {
            repeat(3) { number() }
            flag()
            flag()
            curved = true
            lineTo(target(relative, number(), number()))
        }
    }
}
