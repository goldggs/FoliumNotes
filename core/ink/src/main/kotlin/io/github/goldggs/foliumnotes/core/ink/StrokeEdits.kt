package io.github.goldggs.foliumnotes.core.ink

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

    /** Pieces that remain after the cut, or null when the stroke is untouched. */
    private fun cut(
        stroke: InkStroke,
        x: Float,
        y: Float,
        radius: Float,
    ): List<InkStroke>? {
        val points = stroke.points
        val inside = points.map { InkHitTest.distanceToSegment(x, y, it.x, it.y, it.x, it.y) <= radius }
        val touchesSegment =
            (0 until points.size - 1).any { i ->
                InkHitTest.distanceToSegment(x, y, points[i].x, points[i].y, points[i + 1].x, points[i + 1].y) <= radius
            }
        if (inside.none { it } && !touchesSegment) return null

        val runs = ArrayList<MutableList<InkPoint>>()
        var run: MutableList<InkPoint>? = null
        for (i in points.indices) {
            val point = points[i]
            if (inside[i]) {
                run = null
                continue
            }
            if (i > 0 && run != null) {
                val previous = points[i - 1]
                if (InkHitTest.distanceToSegment(x, y, previous.x, previous.y, point.x, point.y) <= radius) {
                    run = null
                }
            }
            if (run == null) {
                run = mutableListOf()
                runs += run
            }
            run += point
        }
        return runs.filter { it.size >= MIN_PIECE_POINTS }.map { stroke.copy(points = it) }
    }

    private const val MIN_PIECE_POINTS: Int = 2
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
        val copies = strokes.filterIndexed { index, _ -> index in indexes }.map { stroke ->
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
