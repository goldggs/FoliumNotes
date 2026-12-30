@file:Suppress("MagicNumber") // Width and taper constants are documented beside the pen tables (spec 6.1).

package io.github.ianthella.foliumnotes.core.ink

import kotlin.math.max
import kotlin.math.min

/**
 * Turns a stroke into the width at each of its points. Pure functions, no drawing. The drawing code uses
 * these widths to draw each segment.
 */
public object PenGeometry {
    /** Pressure used when the global pressure setting is off. It gives the pen's middle width. */
    public const val NEUTRAL_PRESSURE: Float = 0.5f

    private const val MIN_WIDTH: Float = 0.5f
    private const val TAPER_POINTS: Int = 6
    private const val TAPER_START: Float = 0.4f
    private const val SMOOTH_RADIUS: Int = 1

    /** Width of each point of [stroke] in page units. With [pressureEnabled] false, pressure is ignored. */
    public fun pointWidths(
        stroke: InkStroke,
        pressureEnabled: Boolean,
    ): FloatArray {
        val pen = PenType.fromId(stroke.penId)
        val dynamics = pen.dynamics
        val count = stroke.points.size
        val raw = FloatArray(count) { i -> if (pressureEnabled) stroke.points[i].pressure else NEUTRAL_PRESSURE }
        val pressure = if (dynamics.smooth) smoothed(raw) else raw
        return FloatArray(count) { i ->
            val span = dynamics.pressureHigh - dynamics.pressureLow
            val factor = dynamics.pressureLow + span * pressure[i].coerceIn(0f, 1f)
            val taper = if (dynamics.taper) taperFactor(i, count) else 1f
            max(MIN_WIDTH, stroke.width * factor * taper)
        }
    }

    /** Width at the segment from point [index] to point [index] + 1. Uses the average of both ends. */
    public fun segmentWidth(
        widths: FloatArray,
        index: Int,
    ): Float = (widths[index] + widths[min(index + 1, widths.size - 1)]) / 2f

    /** Taper multiplier. Points near either end are thinner, rising to full width after [TAPER_POINTS]. */
    internal fun taperFactor(
        index: Int,
        count: Int,
    ): Float {
        val nearest = min(index, count - 1 - index)
        if (nearest >= TAPER_POINTS) return 1f
        return TAPER_START + (1f - TAPER_START) * nearest / TAPER_POINTS
    }

    internal fun smoothed(values: FloatArray): FloatArray =
        FloatArray(values.size) { i ->
            val from = max(0, i - SMOOTH_RADIUS)
            val to = min(values.size - 1, i + SMOOTH_RADIUS)
            var sum = 0f
            for (j in from..to) sum += values[j]
            sum / (to - from + 1)
        }
}
