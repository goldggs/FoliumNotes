@file:Suppress("MagicNumber") // Pen tables are data: widths, pressure ranges, and finishes (spec 6.1).

package io.github.ianthella.foliumnotes.core.ink

/**
 * One sampled point of a stroke, in page units (see [PageGeometry]).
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
 * trips with its data (FORMAT.md). It is drawn as a ballpoint. [width] is the base width in page units.
 */
public data class InkStroke(
    val penId: Int,
    val colorArgb: Int,
    val width: Float,
    val points: List<InkPoint>,
)

/** How a pen's width responds to pressure and whether it tapers or smooths. */
public data class PenDynamics(
    val widthSteps: List<Float>,
    val pressureLow: Float,
    val pressureHigh: Float,
    val taper: Boolean = false,
    val smooth: Boolean = false,
)

/** How a pen is drawn: opacity, blend mode, tip shape, texture, and whether it sits under the ink. */
public data class PenFinish(
    val opacity: Float = 1f,
    val multiply: Boolean = false,
    val beneathInk: Boolean = false,
    val squareTip: Boolean = false,
    val grain: Boolean = false,
)

/**
 * The six pens. The ids are part of the ink file format and must never change. Width steps are in page
 * units, five per pen, from the finest (index 0) to the broadest (index 4).
 */
public enum class PenType(
    public val id: Int,
    public val dynamics: PenDynamics,
    public val finish: PenFinish,
) {
    BALLPOINT(1, PenDynamics(listOf(2f, 3f, 4f, 6f, 8f), pressureLow = 0.9f, pressureHigh = 1.1f), PenFinish()),
    FOUNTAIN(
        2,
        PenDynamics(listOf(3f, 5f, 7f, 9f, 12f), pressureLow = 0.35f, pressureHigh = 1.35f, taper = true),
        PenFinish(),
    ),
    PENCIL(
        3,
        PenDynamics(listOf(2f, 3f, 4f, 6f, 8f), pressureLow = 0.8f, pressureHigh = 1.2f),
        PenFinish(opacity = 0.55f, grain = true),
    ),
    MARKER(
        4,
        PenDynamics(listOf(8f, 12f, 16f, 20f, 26f), pressureLow = 1f, pressureHigh = 1f),
        PenFinish(squareTip = true),
    ),
    HIGHLIGHTER(
        5,
        PenDynamics(listOf(14f, 18f, 24f, 30f, 38f), pressureLow = 1f, pressureHigh = 1f),
        PenFinish(opacity = 0.35f, multiply = true, beneathInk = true),
    ),
    BRUSH(
        6,
        PenDynamics(listOf(4f, 7f, 10f, 14f, 18f), pressureLow = 0.2f, pressureHigh = 1.6f, smooth = true),
        PenFinish(),
    ),
    ;

    /** Number of width steps every pen offers. */
    public val stepCount: Int get() = dynamics.widthSteps.size

    /** Lookup helpers for stored pen ids. */
    public companion object {
        /** Maps a stored id to a pen. Unknown ids are drawn as a ballpoint. */
        public fun fromId(id: Int): PenType = entries.firstOrNull { it.id == id } ?: BALLPOINT
    }
}
