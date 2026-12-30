package io.github.ianthella.foliumnotes.core.ink

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The straightedge. It is a view element, not a stroke: it is not saved with the page and is not exported
 * unless the user chooses. Its centre, angle, and length are in page units. [useCentimetres] sets the ticks.
 */
public data class Ruler(
    val centerX: Float,
    val centerY: Float,
    val angleRad: Float = 0f,
    val lengthUnits: Float = DEFAULT_LENGTH_MM * PageGeometry.UNITS_PER_MM,
    val visible: Boolean = false,
    val useCentimetres: Boolean = false,
) {
    private val dirX: Float get() = cos(angleRad)
    private val dirY: Float get() = sin(angleRad)
    private val startX: Float get() = centerX - dirX * lengthUnits / 2f
    private val startY: Float get() = centerY - dirY * lengthUnits / 2f

    /** Distance from (x, y) to the infinite line through the ruler. */
    public fun distanceToLine(
        x: Float,
        y: Float,
    ): Float = abs((x - startX) * -dirY + (y - startY) * dirX)

    /** Position along the ruler of (x, y), measured from its start. Not clamped. */
    public fun alongAt(
        x: Float,
        y: Float,
    ): Float = (x - startX) * dirX + (y - startY) * dirY

    /** True when (x, y) is on the ruler body, widened by [slop]. */
    public fun contains(
        x: Float,
        y: Float,
        slop: Float,
    ): Boolean {
        val along = alongAt(x, y)
        return distanceToLine(x, y) <= slop && along >= -slop && along <= lengthUnits + slop
    }

    /** The point of the ruler's edge nearest to (x, y), when it is within [threshold]. Otherwise (x, y). */
    public fun snap(
        x: Float,
        y: Float,
        threshold: Float,
    ): Pair<Float, Float> {
        if (!visible || distanceToLine(x, y) > threshold) return x to y
        val along = alongAt(x, y).coerceIn(0f, lengthUnits)
        return (startX + dirX * along) to (startY + dirY * along)
    }

    /** Tick positions along the ruler, in page units from its start. Every 1 mm, or every 1 cm. */
    public fun ticks(): List<Float> {
        val step = if (useCentimetres) CM_IN_MM * PageGeometry.UNITS_PER_MM else PageGeometry.UNITS_PER_MM
        val count = floor(lengthUnits / step + TICK_EPSILON).toInt()
        return (0..count).map { it * step }
    }

    /** A copy moved by ([dx], [dy]) in page units. */
    public fun moved(
        dx: Float,
        dy: Float,
    ): Ruler = copy(centerX = centerX + dx, centerY = centerY + dy)

    /** A copy turned by [deltaRad] radians around its centre. */
    public fun rotated(deltaRad: Float): Ruler = copy(angleRad = angleRad + deltaRad)

    /** Named constants for the ruler. */
    public companion object {
        /** Default length: 150 mm. */
        public const val DEFAULT_LENGTH_MM: Float = 150f
        private const val CM_IN_MM: Float = 10f
        private const val TICK_EPSILON: Float = 1e-3f
    }
}
