package io.github.goldggs.foliumnotes.core.ink

/**
 * One sampled point of a stroke, in page coordinates.
 * [pressure] is 0 to 1. [timestampMs] is milliseconds since the stroke began.
 */
public data class InkPoint(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val timestampMs: Long,
)

/**
 * A stroke as stored. [penId] is kept exactly as read, so a pen this build does not know still round
 * trips with its data (FORMAT.md, ink format version 1). It is shown as a ballpoint.
 */
public data class InkStroke(
    val penId: Int,
    val colorArgb: Int,
    val width: Float,
    val points: List<InkPoint>,
)

/** Pens this build can draw. The ids are part of the ink file format and must never change. */
public enum class PenType(
    public val id: Int,
) {
    BALLPOINT(1),
    ;

    /** Lookups from stored ids to pens. */
    public companion object {
        /** Maps a stored id to a pen. Unknown ids are shown as a ballpoint. */
        public fun fromId(id: Int): PenType = entries.firstOrNull { it.id == id } ?: BALLPOINT
    }
}
