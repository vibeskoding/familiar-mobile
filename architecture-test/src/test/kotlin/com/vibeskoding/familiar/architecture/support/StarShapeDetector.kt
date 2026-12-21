package com.vibeskoding.familiar.architecture.support

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds star, spark and asterisk shapes in vector path data (trademark rule: no spark or asterisk shapes).
 *
 * Each sub-path becomes a ring of points (straight corners as they are, curves sampled, see [PathGeometry]). The
 * ring's distance from its area centre is read as a radial profile: a star is a profile whose peaks and valleys
 * alternate, with 4 to 32 peaks (8 to 64 corners), nearly equal peak heights, similar valley depths, and a
 * valley-to-peak ratio from 0.05 (a thin spark) to 0.65. A circle has no peaks, a rounded square has a ratio of
 * about 0.7, a rectangle has unequal valleys, and a plus or a cross has flat-ended arms (more than two vertices per
 * peak), so none of them match. O(n) time and space for n points of the sub-path.
 */
internal object StarShapeDetector {
    private const val MIN_PEAKS = 4
    private const val MAX_PEAKS = 32
    private const val MIN_RATIO = 0.05
    private const val MAX_RATIO = 0.65

    /** A curved four-lobed outline (a rounded rectangle, a folder) is a star only when it is as thin as a spark. */
    private const val MAX_CURVED_FOUR_RATIO = 0.4
    private const val PEAK_SPREAD = 0.25
    private const val VALLEY_SPREAD = 0.5
    private const val PROMINENCE = 0.1
    private const val MIN_POINTS = 8
    private const val EPSILON = 1e-6

    /** True when any sub-path of [pathData] is a star. */
    fun containsStar(pathData: String): Boolean = PathGeometry.rings(pathData).any(::isStar)

    private fun isStar(ring: Ring): Boolean {
        val points = distinct(ring.points)
        if (points.size < MIN_POINTS) return false
        val centre = centroid(points)
        val (peaks, valleys) = extremes(points.map { hypot(it.x - centre.x, it.y - centre.y) })
        return peaks.size == valleys.size && hasStarProfile(ring, points.size, peaks, valleys)
    }

    private fun hasStarProfile(ring: Ring, vertexCount: Int, peaks: List<Double>, valleys: List<Double>): Boolean {
        val count = valleys.size
        // Every corner of a straight star is one vertex, so there are exactly two per peak; a plus or a cross has
        // flat-ended arms with more.
        val cornersFit = ring.curved || vertexCount == 2 * count
        val maxRatio = if (ring.curved && count == MIN_PEAKS) MAX_CURVED_FOUR_RATIO else MAX_RATIO
        val ratio = valleys.average() / peaks.average()
        return count in MIN_PEAKS..MAX_PEAKS && cornersFit && spread(peaks) <= PEAK_SPREAD &&
            spread(valleys) <= VALLEY_SPREAD && ratio in MIN_RATIO..maxRatio
    }

    /** Drops repeated neighbours, including a closing point that equals the first. */
    private fun distinct(ring: List<Point>): List<Point> {
        val kept = ring.filterIndexed { index, p -> index == 0 || distance(p, ring[index - 1]) > EPSILON }
        return if (kept.size > 1 && distance(kept.first(), kept.last()) <= EPSILON) kept.dropLast(1) else kept
    }

    private fun distance(a: Point, b: Point): Double = abs(a.x - b.x) + abs(a.y - b.y)

    /** Area centroid (shoelace); the mean of the points for a degenerate ring. */
    private fun centroid(points: List<Point>): Point {
        var area = 0.0
        var cx = 0.0
        var cy = 0.0
        for (index in points.indices) {
            val a = points[index]
            val b = points[(index + 1) % points.size]
            val cross = a.x * b.y - b.x * a.y
            area += cross
            cx += (a.x + b.x) * cross
            cy += (a.y + b.y) * cross
        }
        if (abs(area) < EPSILON) return Point(points.sumOf { it.x } / points.size, points.sumOf { it.y } / points.size)
        return Point(cx / (3 * area), cy / (3 * area))
    }

    /**
     * Zig-zag extremes of a cyclic radial profile, starting at the global maximum: a peak and a valley count only
     * when the profile moves by more than [PROMINENCE] of the largest radius, which ignores the ripple of a curve.
     */
    private fun extremes(radii: List<Double>): Pair<List<Double>, List<Double>> {
        val threshold = PROMINENCE * radii.max()
        val from = radii.indexOf(radii.max())
        val walk = radii.indices.map { radii[(from + it) % radii.size] } + radii[from]
        val peaks = mutableListOf(walk.first())
        val valleys = mutableListOf<Double>()
        var seekingValley = true
        var candidate = walk.first()
        for (value in walk.drop(1)) {
            val beyond = if (seekingValley) value < candidate else value > candidate
            val reversed = if (seekingValley) value - candidate > threshold else candidate - value > threshold
            when {
                beyond -> candidate = value

                reversed -> {
                    (if (seekingValley) valleys else peaks) += candidate
                    seekingValley = !seekingValley
                    candidate = value
                }
            }
        }
        return peaks to valleys
    }

    private fun spread(values: List<Double>): Double = (values.max() - values.min()) / values.average()
}
