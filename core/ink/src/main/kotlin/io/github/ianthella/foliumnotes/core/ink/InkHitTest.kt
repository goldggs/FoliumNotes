package io.github.ianthella.foliumnotes.core.ink

import kotlin.math.sqrt

/** Geometry for erasers and the lasso. Pure functions, no I/O. */
public object InkHitTest {
    /** Indexes of the strokes that pass within [radius] of the point ([x], [y]). */
    public fun strokesNear(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radius: Float,
    ): List<Int> =
        strokes.indices.filter { index ->
            distanceToStroke(strokes[index], x, y) <= radius
        }

    /** Indexes of the strokes with at least one point inside [polygon] (the lasso). */
    public fun strokesInPolygon(
        strokes: List<InkStroke>,
        polygon: List<Pair<Float, Float>>,
    ): Set<Int> {
        if (polygon.size < MIN_POLYGON_POINTS) return emptySet()
        return strokes.indices
            .filter { index -> strokes[index].points.any { contains(polygon, it.x, it.y) } }
            .toSet()
    }

    /** Ray casting test: true when (x, y) is inside [polygon]. The polygon closes itself. */
    public fun contains(
        polygon: List<Pair<Float, Float>>,
        x: Float,
        y: Float,
    ): Boolean {
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val (xi, yi) = polygon[i]
            val (xj, yj) = polygon[j]
            val crosses = (yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi
            if (crosses) inside = !inside
            j = i
        }
        return inside
    }

    /** Distance from the point to the nearest segment of [stroke]. Infinite for an empty stroke. */
    public fun distanceToStroke(
        stroke: InkStroke,
        x: Float,
        y: Float,
    ): Float {
        val points = stroke.points
        if (points.isEmpty()) return Float.POSITIVE_INFINITY
        if (points.size == 1) return distance(points[0].x - x, points[0].y - y)
        var best = Float.POSITIVE_INFINITY
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            best = minOf(best, distanceToSegment(x, y, a.x, a.y, b.x, b.y))
        }
        return best
    }

    /** Distance from (px, py) to the segment (ax, ay) to (bx, by). */
    public fun distanceToSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return distance(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        return distance(px - (ax + t * dx), py - (ay + t * dy))
    }

    private const val MIN_POLYGON_POINTS: Int = 3

    private fun distance(
        dx: Float,
        dy: Float,
    ): Float = sqrt(dx * dx + dy * dy)
}
