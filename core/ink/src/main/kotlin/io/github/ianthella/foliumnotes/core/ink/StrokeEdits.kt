package io.github.ianthella.foliumnotes.core.ink

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pixel eraser: removes the ink inside a circle and splits strokes where they are cut. Pure, no I/O.
 * Each call returns the same list instance when nothing changed, so the caller can tell.
 */
public object PixelEraser {
    /** Removes ink within [radius] of ([x], [y]). Untouched strokes are kept as they are. */
    public fun erase(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radius: Float,
    ): List<InkStroke> {
        var changed = false
        val out = ArrayList<InkStroke>(strokes.size)
        for (stroke in strokes) {
            val pieces = cut(stroke, x, y, radius)
            if (pieces == null) {
                out += stroke
            } else {
                changed = true
                out += pieces
            }
        }
        return if (changed) out else strokes
    }

    /**
     * Pieces that remain after the cut, or null when the stroke is untouched. Each segment is cut where it enters
     * and leaves the circle, so a piece ends on the circle's edge. Segments that pass through the circle are
     * cut even when both of their points are outside it.
     */
    private fun cut(
        stroke: InkStroke,
        x: Float,
        y: Float,
        radius: Float,
    ): List<InkStroke>? {
        val points = stroke.points
        if (points.size == 1) {
            return if (distanceSquared(points[0], x, y) <= radius * radius) emptyList() else null
        }
        val pieces = Pieces()
        var touched = false
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val span = insideSpan(a, b, x, y, radius)
            if (span == null) {
                pieces.add(a)
                pieces.add(b)
                continue
            }
            touched = true
            val (enter, leave) = span
            if (enter > 0f) {
                pieces.add(a)
                pieces.add(between(a, b, enter))
                pieces.breakRun()
            }
            if (leave < 1f) {
                pieces.breakRun()
                pieces.add(between(a, b, leave))
                pieces.add(b)
            }
        }
        if (!touched) return null
        return pieces.runs.filter { it.size >= MIN_PIECE_POINTS }.map { stroke.copy(points = it) }
    }

    /** The part of segment a to b inside the circle, as fractions 0..1 of the segment, or null when there is none. */
    private fun insideSpan(
        a: InkPoint,
        b: InkPoint,
        x: Float,
        y: Float,
        radius: Float,
    ): Pair<Float, Float>? {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val fx = a.x - x
        val fy = a.y - y
        val qa = dx * dx + dy * dy
        val qc = fx * fx + fy * fy - radius * radius
        if (qa == 0f) return if (qc <= 0f) 0f to 1f else null
        val qb = 2f * (fx * dx + fy * dy)
        val disc = qb * qb - QUADRATIC_FOUR * qa * qc
        if (disc < 0f) return null
        val root = sqrt(disc)
        val enter = max((-qb - root) / (2f * qa), 0f)
        val leave = min((-qb + root) / (2f * qa), 1f)
        return if (enter < leave) enter to leave else null
    }

    private fun between(
        a: InkPoint,
        b: InkPoint,
        t: Float,
    ): InkPoint =
        InkPoint(
            x = a.x + (b.x - a.x) * t,
            y = a.y + (b.y - a.y) * t,
            pressure = a.pressure + (b.pressure - a.pressure) * t,
            timestampMs = a.timestampMs + ((b.timestampMs - a.timestampMs) * t).toLong(),
        )

    private fun distanceSquared(
        p: InkPoint,
        x: Float,
        y: Float,
    ): Float {
        val dx = p.x - x
        val dy = p.y - y
        return dx * dx + dy * dy
    }

    private const val MIN_PIECE_POINTS: Int = 2
    private const val QUADRATIC_FOUR: Float = 4f
}

/** Pieces of a stroke being cut. A run is a continuous part outside the eraser. */
private class Pieces {
    val runs = ArrayList<MutableList<InkPoint>>()
    private var current: MutableList<InkPoint>? = null

    fun add(point: InkPoint) {
        val run =
            current ?: mutableListOf<InkPoint>().also {
                current = it
                runs += it
            }
        if (run.lastOrNull() !== point) run += point
    }

    fun breakRun() {
        current = null
    }
}

/** Stroke eraser and the edits behind the lasso. Each function returns a new list and leaves the input alone. */
public object StrokeEdits {
    /** Removes every stroke with a point within [radius] of ([x], [y]). Returns the same list if none was hit. */
    public fun eraseWholeStrokes(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radius: Float,
    ): List<InkStroke> {
        val hits = InkHitTest.strokesNear(strokes, x, y, radius).toSet()
        if (hits.isEmpty()) return strokes
        return strokes.filterIndexed { index, _ -> index !in hits }
    }

    /** Moves the strokes at [indexes] by ([dx], [dy]) in page units. */
    public fun translate(
        strokes: List<InkStroke>,
        indexes: Set<Int>,
        dx: Float,
        dy: Float,
    ): List<InkStroke> =
        strokes.mapIndexed { index, stroke ->
            if (index !in indexes) {
                stroke
            } else {
                stroke.copy(points = stroke.points.map { it.copy(x = it.x + dx, y = it.y + dy) })
            }
        }

    /** Adds a copy of each stroke at [indexes], moved by ([dx], [dy]). Returns the new list and the new indexes. */
    public fun duplicate(
        strokes: List<InkStroke>,
        indexes: Set<Int>,
        dx: Float,
        dy: Float,
    ): Pair<List<InkStroke>, Set<Int>> {
        val copies =
            strokes.filterIndexed { index, _ -> index in indexes }.map { stroke ->
                stroke.copy(points = stroke.points.map { it.copy(x = it.x + dx, y = it.y + dy) })
            }
        val newIndexes = copies.indices.map { strokes.size + it }.toSet()
        return (strokes + copies) to newIndexes
    }

    /** Removes the strokes at [indexes]. */
    public fun delete(
        strokes: List<InkStroke>,
        indexes: Set<Int>,
    ): List<InkStroke> = strokes.filterIndexed { index, _ -> index !in indexes }

    /** Sets the colour of the strokes at [indexes]. */
    public fun recolor(
        strokes: List<InkStroke>,
        indexes: Set<Int>,
        colorArgb: Int,
    ): List<InkStroke> =
        strokes.mapIndexed { index, stroke -> if (index in indexes) stroke.copy(colorArgb = colorArgb) else stroke }

    /** Bounding box of the strokes at [indexes], or null when there are no points. */
    public fun bounds(
        strokes: List<InkStroke>,
        indexes: Set<Int>,
    ): Bounds? {
        val points = strokes.filterIndexed { index, _ -> index in indexes }.flatMap { it.points }
        if (points.isEmpty()) return null
        return Bounds(
            left = points.minOf { it.x },
            top = points.minOf { it.y },
            right = points.maxOf { it.x },
            bottom = points.maxOf { it.y },
        )
    }

    /** Axis-aligned box in page units. */
    public data class Bounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    ) {
        /** True when (x, y) is inside the box, widened by [slop]. */
        public fun contains(
            x: Float,
            y: Float,
            slop: Float,
        ): Boolean = x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
    }
}
