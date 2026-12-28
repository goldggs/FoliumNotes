package io.github.goldggs.foliumnotes.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import io.github.goldggs.foliumnotes.core.ink.InkPoint
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PenType

/** Test tag on the drawing surface. UI tests find the canvas by it. */
const val INK_CANVAS_TAG: String = "ink_canvas"

private const val INK_COLOR_ARGB: Int = 0xFF1B1B1B.toInt()
private const val PEN_WIDTH_PX: Float = 4f
private const val FULL_PRESSURE: Float = 1f

/**
 * The drawing surface for one page. The pen adds a stroke on finger up. The eraser removes strokes under
 * the finger and reports the end of the gesture so the whole erase is one undo step.
 */
@Suppress("LongParameterList") // The canvas takes its drawing state, its tool, and three gesture callbacks.
@Composable
fun InkCanvas(
    strokes: List<InkStroke>,
    tool: InkTool,
    pen: PenType,
    onStroke: (InkStroke) -> Unit,
    onEraseAt: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var live by remember { mutableStateOf<List<InkPoint>>(emptyList()) }
    val currentStroke by rememberUpdatedState(onStroke)
    val currentErase by rememberUpdatedState(onEraseAt)
    val currentEraseEnd by rememberUpdatedState(onEraseEnd)

    Canvas(
        modifier =
            modifier
                .testTag(INK_CANVAS_TAG)
                .pointerInput(tool, pen) {
                    var firstUptime: Long? = null
                    detectDragGestures(
                        onDragStart = { offset ->
                            firstUptime = null
                            when (tool) {
                                InkTool.PEN -> {
                                    live = listOf(InkPoint(offset.x, offset.y, FULL_PRESSURE, 0L))
                                }
                                InkTool.ERASER -> currentErase(offset.x, offset.y)
                            }
                        },
                        onDrag = { change, _ ->
                            val position = change.position
                            when (tool) {
                                InkTool.PEN -> {
                                    val origin = firstUptime ?: change.uptimeMillis.also { firstUptime = it }
                                    live =
                                        live +
                                        InkPoint(
                                            position.x,
                                            position.y,
                                            change.pressure,
                                            change.uptimeMillis - origin,
                                        )
                                }
                                InkTool.ERASER -> currentErase(position.x, position.y)
                            }
                        },
                        onDragEnd = {
                            finishGesture(tool, pen, live, currentStroke, currentEraseEnd)
                            live = emptyList()
                        },
                        onDragCancel = {
                            finishGesture(tool, pen, live, currentStroke, currentEraseEnd)
                            live = emptyList()
                        },
                    )
                },
    ) {
        drawRect(Color.White)
        strokes.forEach { drawInk(it) }
        if (live.isNotEmpty()) {
            drawInk(InkStroke(pen.id, INK_COLOR_ARGB, PEN_WIDTH_PX, live))
        }
    }
}

private fun finishGesture(
    tool: InkTool,
    pen: PenType,
    points: List<InkPoint>,
    onStroke: (InkStroke) -> Unit,
    onEraseEnd: () -> Unit,
) {
    when (tool) {
        InkTool.PEN ->
            if (points.isNotEmpty()) {
                onStroke(InkStroke(pen.id, INK_COLOR_ARGB, PEN_WIDTH_PX, points))
            }
        InkTool.ERASER -> onEraseEnd()
    }
}

private fun DrawScope.drawInk(stroke: InkStroke) {
    val points = stroke.points
    if (points.isEmpty()) return
    val color = Color(stroke.colorArgb)
    if (points.size == 1) {
        drawCircle(color = color, radius = stroke.width / 2f, center = Offset(points[0].x, points[0].y))
        return
    }
    val path =
        Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
