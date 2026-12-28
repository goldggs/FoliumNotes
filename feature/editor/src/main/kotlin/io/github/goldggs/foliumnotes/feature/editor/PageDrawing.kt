@file:Suppress("MagicNumber") // Colours and template sizes are fixed drawing constants, not logic.

package io.github.goldggs.foliumnotes.feature.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PageGeometry
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import io.github.goldggs.foliumnotes.core.ink.PenGeometry
import io.github.goldggs.foliumnotes.core.ink.PenType
import io.github.goldggs.foliumnotes.core.ink.Ruler
import io.github.goldggs.foliumnotes.core.ink.StrokeEdits
import kotlin.math.cos
import kotlin.math.sin

private const val TEMPLATE_STEP_MM: Float = 5f
private const val TEMPLATE_LINE_UNITS: Float = 0.6f
private const val TEMPLATE_DOT_UNITS: Float = 1.6f
private const val RULER_WIDTH_UNITS: Float = 1.6f
private const val RULER_TICK_UNITS: Float = 0.8f
private const val SELECTION_PAD_UNITS: Float = 3f
private const val MIN_PRESSURE: Float = 0.1f
private val TEMPLATE_COLOR = Color(0x33000000)
private val RULER_COLOR = Color(0xFF4A4A4A)
private val SELECTION_COLOR = Color(0xFF1E5BD8)
private val LASSO_COLOR = Color(0xFF1E5BD8)

/** Draws paper, template, and ink in page units. The caller sets the transform. */
internal fun DrawScope.drawPageContent(
    strokes: List<InkStroke>,
    template: PageTemplate,
    pressureEnabled: Boolean,
) {
    drawRect(Color.White, size = Size(PageGeometry.WIDTH, PageGeometry.HEIGHT))
    drawTemplate(template)
    val (beneath, above) = strokes.partition { PenType.fromId(it.penId).finish.beneathInk }
    beneath.forEach { drawInkStroke(it, pressureEnabled) }
    above.forEach { drawInkStroke(it, pressureEnabled) }
}

private fun DrawScope.drawTemplate(template: PageTemplate) {
    val step = TEMPLATE_STEP_MM * PageGeometry.UNITS_PER_MM
    if (template == PageTemplate.BLANK) return
    if (template != PageTemplate.DOTTED) {
        var y = step
        while (y < PageGeometry.HEIGHT) {
            drawLine(TEMPLATE_COLOR, Offset(0f, y), Offset(PageGeometry.WIDTH, y), strokeWidth = TEMPLATE_LINE_UNITS)
            y += step
        }
    }
    if (template == PageTemplate.GRID) {
        var x = step
        while (x < PageGeometry.WIDTH) {
            drawLine(TEMPLATE_COLOR, Offset(x, 0f), Offset(x, PageGeometry.HEIGHT), strokeWidth = TEMPLATE_LINE_UNITS)
            x += step
        }
    }
    if (template == PageTemplate.DOTTED) {
        var y = step
        while (y < PageGeometry.HEIGHT) {
            var x = step
            while (x < PageGeometry.WIDTH) {
                drawCircle(TEMPLATE_COLOR, TEMPLATE_DOT_UNITS, Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

/**
 * Draws one stroke. Constant-width pens and translucent pens are drawn as one path, so overlapping segments do
 * not darken the joints. Other pens are drawn segment by segment with the width from [PenGeometry].
 */
internal fun DrawScope.drawInkStroke(
    stroke: InkStroke,
    pressureEnabled: Boolean,
) {
    val points = stroke.points
    if (points.isEmpty()) return
    val pen = PenType.fromId(stroke.penId)
    val color = Color(stroke.colorArgb).copy(alpha = pen.finish.opacity)
    val blend = if (pen.finish.multiply) BlendMode.Multiply else BlendMode.SrcOver
    val cap = if (pen.finish.squareTip) StrokeCap.Square else StrokeCap.Round
    val widths = PenGeometry.pointWidths(stroke, pressureEnabled)
    if (points.size == 1) {
        drawCircle(color, widths[0] / 2f, Offset(points[0].x, points[0].y), blendMode = blend)
        return
    }
    val constantWidth = pen.dynamics.pressureLow == pen.dynamics.pressureHigh && !pen.dynamics.taper
    if (constantWidth || pen.finish.opacity < 1f) {
        val path =
            Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = widths.average().toFloat(), cap = cap, join = StrokeJoin.Round),
            blendMode = blend,
        )
        return
    }
    for (i in 0 until points.size - 1) {
        drawLine(
            color = color,
            start = Offset(points[i].x, points[i].y),
            end = Offset(points[i + 1].x, points[i + 1].y),
            strokeWidth = PenGeometry.segmentWidth(widths, i),
            cap = cap,
            blendMode = blend,
        )
    }
}

/** The ruler: a line with ticks every millimetre, or every centimetre when the setting asks for it. */
internal fun DrawScope.drawRuler(ruler: Ruler) {
    val dx = cos(ruler.angleRad)
    val dy = sin(ruler.angleRad)
    val half = ruler.lengthUnits / 2f
    val startX = ruler.centerX - dx * half
    val startY = ruler.centerY - dy * half
    val endX = ruler.centerX + dx * half
    val endY = ruler.centerY + dy * half
    drawLine(RULER_COLOR, Offset(startX, startY), Offset(endX, endY), strokeWidth = RULER_WIDTH_UNITS)
    val mm = PageGeometry.UNITS_PER_MM
    ruler.ticks().forEachIndexed { index, along ->
        val px = startX + dx * along
        val py = startY + dy * along
        val long = ruler.useCentimetres || index % 10 == 0
        val length = if (long) 3f * mm else 1.5f * mm
        drawLine(
            RULER_COLOR,
            Offset(px, py),
            Offset(px - dy * length, py + dx * length),
            strokeWidth = RULER_TICK_UNITS,
        )
    }
}

/** Dashed box around the selected strokes. Does nothing when nothing is selected. */
internal fun DrawScope.drawSelectionBox(
    strokes: List<InkStroke>,
    selection: Set<Int>,
) {
    val bounds = StrokeEdits.bounds(strokes, selection) ?: return
    drawRect(
        color = SELECTION_COLOR,
        topLeft = Offset(bounds.left - SELECTION_PAD_UNITS, bounds.top - SELECTION_PAD_UNITS),
        size =
            Size(
                bounds.right - bounds.left + 2 * SELECTION_PAD_UNITS,
                bounds.bottom - bounds.top + 2 * SELECTION_PAD_UNITS,
            ),
        style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
    )
}

/** The lasso line while the finger or pen is still moving. [points] are in page units. */
internal fun DrawScope.drawLasso(points: List<Pair<Float, Float>>) {
    if (points.size < 2) return
    val path =
        Path().apply {
            moveTo(points[0].first, points[0].second)
            for (i in 1 until points.size) lineTo(points[i].first, points[i].second)
        }
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
    drawPath(path, LASSO_COLOR, style = Stroke(width = 1.5f, pathEffect = dash))
}

/** Pressure used for drawing. Hardware that reports zero still draws a visible line. */
internal fun drawingPressure(raw: Float): Float = raw.coerceIn(MIN_PRESSURE, 1f)
