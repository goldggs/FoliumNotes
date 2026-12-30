package io.github.ianthella.foliumnotes.feature.editor

import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import kotlin.math.min

/**
 * Maps page units to screen pixels: screen = page * [scale] + offset. Pure, no Compose, so it is tested on the
 * JVM. Strokes are stored in page units, so zoom and pan never change the data.
 */
internal data class CanvasTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
) {
    fun pageX(screenX: Float): Float = (screenX - offsetX) / scale

    fun pageY(screenY: Float): Float = (screenY - offsetY) / scale

    /** Zooms by [factor] around the screen point (cx, cy), which stays where it is. Scale is kept in [min, max]. */
    fun zoomAt(
        factor: Float,
        cx: Float,
        cy: Float,
        minScale: Float,
        maxScale: Float,
    ): CanvasTransform {
        val next = (scale * factor).coerceIn(minScale, maxScale)
        val k = next / scale
        return CanvasTransform(next, cx - (cx - offsetX) * k, cy - (cy - offsetY) * k)
    }

    fun panBy(
        dx: Float,
        dy: Float,
    ): CanvasTransform = copy(offsetX = offsetX + dx, offsetY = offsetY + dy)

    /** Scale limits for pinch zoom: from the whole page on screen up to six times the fit-width size. */
    fun limitsFor(
        viewWidth: Float,
        viewHeight: Float,
    ): Pair<Float, Float> = minScale(viewWidth, viewHeight) to fitWidthScale(viewWidth) * MAX_WIDTH_MULTIPLE

    companion object {
        private const val MAX_WIDTH_MULTIPLE: Float = 6f

        fun fitWidthScale(viewWidth: Float): Float = viewWidth / PageGeometry.WIDTH

        /** Page at the full view width, starting at the top. */
        fun fitWidth(viewWidth: Float): CanvasTransform = CanvasTransform(fitWidthScale(viewWidth), 0f, 0f)

        /** Whole page on screen, centred. */
        fun fitPage(
            viewWidth: Float,
            viewHeight: Float,
        ): CanvasTransform {
            val s = minScale(viewWidth, viewHeight)
            val offsetX = (viewWidth - PageGeometry.WIDTH * s) / 2f
            val offsetY = (viewHeight - PageGeometry.HEIGHT * s) / 2f
            return CanvasTransform(s, offsetX, offsetY)
        }

        private fun minScale(
            viewWidth: Float,
            viewHeight: Float,
        ): Float = min(viewWidth / PageGeometry.WIDTH, viewHeight / PageGeometry.HEIGHT)
    }
}
