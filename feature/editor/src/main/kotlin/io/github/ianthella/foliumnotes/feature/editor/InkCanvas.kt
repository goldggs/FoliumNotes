package io.github.ianthella.foliumnotes.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import io.github.ianthella.foliumnotes.core.ink.InkPoint
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.ink.Ruler
import io.github.ianthella.foliumnotes.core.ink.StrokeEdits
import kotlin.math.PI
import kotlin.math.roundToInt

/** Test tag on the drawing surface. UI tests find the canvas by it. */
const val INK_CANVAS_TAG: String = "ink_canvas"

/** Semantics text for the stroke count on the page. UI tests read the count from it. */
fun inkCountDescription(count: Int): String = "ink strokes $count"

private val SURROUND_COLOR = Color(0xFFE4E4E4)
private const val SNAP_PAGE_MM: Float = 3f
private const val RULER_GRAB_MM: Float = 6f
private const val SELECTION_SLOP_UNITS: Float = 4f
private const val RADIANS_PER_DEGREE: Float = (PI / 180.0).toFloat()

/**
 * Semantics text for the view: page scale in thousandths, screen offset in pixels, the ruler centre (page units)
 * and angle (degrees), and the left edge of the selection (page units) when there is one. UI tests read zoom,
 * pan, the ruler and the selection from it, since the drawing has no text.
 */
internal fun canvasStateDescription(
    view: CanvasTransform?,
    ruler: Ruler,
    selectionLeft: Float?,
): String {
    val v = view ?: CanvasTransform(scale = 0f, offsetX = 0f, offsetY = 0f)
    val scaleMilli = (v.scale * SCALE_MILLI).roundToInt()
    val degrees = Math.toDegrees(ruler.angleRad.toDouble()).roundToInt()
    val selection = selectionLeft?.let { " selection ${it.roundToInt()}" }.orEmpty()
    return "page scale $scaleMilli offset ${v.offsetX.roundToInt()} ${v.offsetY.roundToInt()} " +
        "ruler ${ruler.centerX.roundToInt()} ${ruler.centerY.roundToInt()} angle $degrees$selection"
}

private const val SCALE_MILLI: Float = 1000f

/** A request to fit the page. [nonce] makes repeated requests distinct. */
internal data class ZoomRequest(
    val fitPage: Boolean,
    val nonce: Long = System.nanoTime(),
)

/** Everything the canvas draws and how it treats input. Strokes and ruler are in page units. */
internal data class InkCanvasInput(
    val strokes: List<InkStroke>,
    val template: PageTemplate,
    val selection: Set<Int>,
    val tool: InkTool,
    val pen: PenType,
    val strokeWidth: Float,
    val colorArgb: Int,
    val pressureEnabled: Boolean,
    val ruler: Ruler,
    /** The PDF page drawn under the ink, or null for a handwritten page. */
    val background: ImageBitmap? = null,
    /** True when a finger draws with the current tool instead of panning. */
    val fingerDraws: Boolean = false,
)

/** Calls the canvas makes when input ends. Each one is a single step for the view model. */
internal data class InkCanvasActions(
    val onStroke: (InkStroke) -> Unit,
    val onErase: (Float, Float) -> Unit,
    val onGestureEnd: () -> Unit,
    val onLasso: (List<Pair<Float, Float>>) -> Unit,
    val onMoveSelection: (Float, Float) -> Unit,
    val onRuler: (Ruler) -> Unit,
)

/**
 * The drawing surface for one page. A stylus, eraser tip, or mouse does the work of the current tool. A finger
 * pans and pinches, unless finger drawing is on in Settings; then one finger draws with the current tool. Touch
 * that starts while a pen gesture is running waits until the pen lifts, so it is ignored (palm rejection).
 */
@Composable
internal fun InkCanvas(
    input: InkCanvasInput,
    actions: InkCanvasActions,
    zoomRequest: ZoomRequest?,
    modifier: Modifier = Modifier,
) {
    val view: MutableState<CanvasTransform?> = remember { mutableStateOf(null) }
    val viewSize: MutableState<IntSize> = remember { mutableStateOf(IntSize.Zero) }
    val live: MutableState<List<InkPoint>> = remember { mutableStateOf(emptyList()) }
    val lasso: MutableState<List<Pair<Float, Float>>> = remember { mutableStateOf(emptyList()) }
    val currentInput: State<InkCanvasInput> = rememberUpdatedState(input)
    val currentActions: State<InkCanvasActions> = rememberUpdatedState(actions)
    val gestures = remember { CanvasGestures(view, viewSize, live, lasso, currentInput, currentActions) }

    LaunchedEffect(zoomRequest) {
        val request = zoomRequest ?: return@LaunchedEffect
        val width = viewSize.value.width.toFloat()
        val height = viewSize.value.height.toFloat()
        if (width <= 0f) return@LaunchedEffect
        view.value = if (request.fitPage) CanvasTransform.fitPage(width, height) else CanvasTransform.fitWidth(width)
    }

    Canvas(
        modifier =
            modifier
                .onSizeChanged { size ->
                    viewSize.value = size
                    if (view.value == null && size.width > 0) {
                        view.value = CanvasTransform.fitWidth(size.width.toFloat())
                    }
                }.testTag(INK_CANVAS_TAG)
                .semantics {
                    contentDescription = inkCountDescription(input.strokes.size)
                    stateDescription =
                        canvasStateDescription(
                            view.value,
                            input.ruler,
                            StrokeEdits.bounds(input.strokes, input.selection)?.left,
                        )
                }.pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { gestures.fitWidth() })
                }.pointerInput(Unit) {
                    awaitEachGesture { with(gestures) { onGesture() } }
                },
    ) {
        drawRect(SURROUND_COLOR)
        val v = view.value ?: return@Canvas
        val current = currentInput.value
        withTransform({
            translate(v.offsetX, v.offsetY)
            scale(v.scale, v.scale, Offset.Zero)
        }) {
            drawPageContent(current.strokes, current.template, current.pressureEnabled, current.background)
            drawSelectionBox(current.strokes, current.selection)
            if (live.value.isNotEmpty()) {
                drawInkStroke(
                    InkStroke(current.pen.id, current.colorArgb, current.strokeWidth, live.value),
                    current.pressureEnabled,
                )
            }
            drawLasso(lasso.value)
            if (current.ruler.visible) drawRuler(current.ruler)
        }
    }
}

/** Gesture handling. Lives outside the composable so the pointer coroutine always reads the latest state. */
@Suppress("TooManyFunctions") // Each function is one gesture kind; they share the same state.
private class CanvasGestures(
    private val view: MutableState<CanvasTransform?>,
    private val viewSize: MutableState<IntSize>,
    private val live: MutableState<List<InkPoint>>,
    private val lasso: MutableState<List<Pair<Float, Float>>>,
    private val input: State<InkCanvasInput>,
    private val actions: State<InkCanvasActions>,
) {
    fun fitWidth() {
        val width = viewSize.value.width.toFloat()
        if (width > 0f) view.value = CanvasTransform.fitWidth(width)
    }

    /** Time of the last pen or mouse event, used to tell a resting palm from a finger. */
    private var lastPenMillis: Long? = null

    suspend fun AwaitPointerEventScope.onGesture() {
        val down = awaitFirstDown(requireUnconsumed = false)
        val v = view.value ?: return
        if (down.type == PointerType.Touch) {
            val isPalm = PalmRejection.isPalm(down.uptimeMillis, lastPenMillis)
            // A pen that goes down during the touch starts its own stroke; the touch itself never draws.
            when {
                isPalm -> ignoreTouch()?.let { draw(it, v) }
                input.value.fingerDraws -> draw(down, v)
                else -> moveView(down, v)?.let { draw(it, v) }
            }
        } else {
            notePen(listOf(down))
            draw(down, v)
        }
    }

    private fun notePen(changes: List<PointerInputChange>) {
        changes.forEach { if (it.type != PointerType.Touch) lastPenMillis = it.uptimeMillis }
    }

    private fun notePens(event: PointerEvent) = notePen(event.changes)

    /** Eats a palm contact until it lifts. Returns a pen that goes down meanwhile, so it still draws. */
    private suspend fun AwaitPointerEventScope.ignoreTouch(): PointerInputChange? {
        while (true) {
            val event = awaitPointerEvent()
            notePens(event)
            firstNewPen(event)?.let { return it }
            event.changes.forEach { it.consume() }
            if (event.changes.none { it.pressed }) return null
        }
    }

    private suspend fun AwaitPointerEventScope.draw(
        down: PointerInputChange,
        v: CanvasTransform,
    ) {
        when (input.value.tool) {
            InkTool.PEN -> penStroke(down, v)
            InkTool.STROKE_ERASER, InkTool.PIXEL_ERASER -> erase(down, v)
            InkTool.LASSO -> lassoOrMove(down, v)
            InkTool.RULER -> moveRuler(down, v)
        }
    }

    private suspend fun AwaitPointerEventScope.penStroke(
        down: PointerInputChange,
        v: CanvasTransform,
    ) {
        val origin = down.uptimeMillis
        val points = mutableListOf<InkPoint>()

        fun add(change: PointerInputChange) {
            val p = snapped(v, change.position)
            points += InkPoint(p.x, p.y, drawingPressure(change.pressure), change.uptimeMillis - origin)
            live.value = points.toList()
        }
        add(down)
        trackPointer(down) { add(it) }
        live.value = emptyList()
        val i = input.value
        if (points.isNotEmpty()) {
            actions.value.onStroke(InkStroke(i.pen.id, i.colorArgb, i.strokeWidth, points.toList()))
        }
    }

    private suspend fun AwaitPointerEventScope.erase(
        down: PointerInputChange,
        v: CanvasTransform,
    ) {
        fun eraseAt(change: PointerInputChange) {
            actions.value.onErase(v.pageX(change.position.x), v.pageY(change.position.y))
        }
        eraseAt(down)
        trackPointer(down) { eraseAt(it) }
        actions.value.onGestureEnd()
    }

    private suspend fun AwaitPointerEventScope.lassoOrMove(
        down: PointerInputChange,
        v: CanvasTransform,
    ) {
        val i = input.value
        val start = pageOf(v, down.position)
        val bounds = StrokeEdits.bounds(i.strokes, i.selection)
        if (bounds != null && bounds.contains(start.x, start.y, SELECTION_SLOP_UNITS)) {
            moveSelection(down, v, start)
            return
        }
        val points = mutableListOf(start.x to start.y)
        lasso.value = points.toList()
        trackPointer(down) { change ->
            val p = pageOf(v, change.position)
            points += p.x to p.y
            lasso.value = points.toList()
        }
        lasso.value = emptyList()
        actions.value.onLasso(points.toList())
    }

    private suspend fun AwaitPointerEventScope.moveSelection(
        down: PointerInputChange,
        v: CanvasTransform,
        start: Offset,
    ) {
        trackPointer(down) { change ->
            val p = pageOf(v, change.position)
            actions.value.onMoveSelection(p.x - start.x, p.y - start.y)
        }
        actions.value.onGestureEnd()
    }

    private suspend fun AwaitPointerEventScope.moveRuler(
        down: PointerInputChange,
        v: CanvasTransform,
    ) {
        val ruler = input.value.ruler
        val start = pageOf(v, down.position)
        val grab = RULER_GRAB_MM * PageGeometry.UNITS_PER_MM
        if (!ruler.visible || !ruler.contains(start.x, start.y, grab)) return
        trackPointer(down) { change ->
            val p = pageOf(v, change.position)
            actions.value.onRuler(ruler.moved(p.x - start.x, p.y - start.y))
        }
    }

    /** Finger input: one finger pans, two pinch and pan. Turns the ruler instead when the ruler is grabbed. */
    private suspend fun AwaitPointerEventScope.moveView(
        down: PointerInputChange,
        start: CanvasTransform,
    ): PointerInputChange? {
        val grabsRuler = grabsRuler(down.position, start)
        var v = start
        var r = input.value.ruler
        val width = viewSize.value.width.toFloat()
        val height = viewSize.value.height.toFloat()
        val (minScale, maxScale) = v.limitsFor(width, height)
        while (true) {
            val event = awaitPointerEvent()
            notePens(event)
            firstNewPen(event)?.let { return it }
            if (event.changes.none { it.pressed }) return null
            val centroid = event.calculateCentroid()
            if (grabsRuler) {
                val pan = event.calculatePan()
                r = r.moved(pan.x / v.scale, pan.y / v.scale).rotated(event.calculateRotation() * RADIANS_PER_DEGREE)
                actions.value.onRuler(r)
            } else if (centroid.isSpecified) {
                val pan = event.calculatePan()
                v = v.zoomAt(event.calculateZoom(), centroid.x, centroid.y, minScale, maxScale).panBy(pan.x, pan.y)
                view.value = v
            }
            event.changes.forEach { it.consume() }
        }
    }

    /** True when a touch at [position] lands on the visible ruler while the ruler tool is active. */
    private fun grabsRuler(
        position: Offset,
        v: CanvasTransform,
    ): Boolean {
        val ruler = input.value.ruler
        return input.value.tool == InkTool.RULER &&
            ruler.visible &&
            ruler.contains(v.pageX(position.x), v.pageY(position.y), RULER_GRAB_MM * PageGeometry.UNITS_PER_MM)
    }

    /** A pen or mouse pointer that went down in [event], if any. Touches never count. */
    private fun firstNewPen(event: PointerEvent): PointerInputChange? =
        event.changes.firstOrNull { it.pressed && !it.previousPressed && it.type != PointerType.Touch }

    /** Follows one pointer until it lifts. Other pointers are ignored, which is how a resting palm is rejected. */
    private suspend fun AwaitPointerEventScope.trackPointer(
        down: PointerInputChange,
        onMove: (PointerInputChange) -> Unit,
    ) {
        while (true) {
            val event = awaitPointerEvent()
            notePens(event)
            val change = event.changes.firstOrNull { it.id == down.id } ?: return
            // Read the move before consuming: consuming clears the change's position delta.
            val moved = change.positionChanged()
            change.consume()
            if (!change.pressed) return
            if (moved) onMove(change)
        }
    }

    private fun pageOf(
        v: CanvasTransform,
        position: Offset,
    ): Offset = Offset(v.pageX(position.x), v.pageY(position.y))

    /** The page point, pulled onto the ruler edge when the ruler is shown and the point is close to it. */
    private fun snapped(
        v: CanvasTransform,
        position: Offset,
    ): Offset {
        val p = pageOf(v, position)
        val ruler = input.value.ruler
        if (!ruler.visible) return p
        val (x, y) = ruler.snap(p.x, p.y, SNAP_PAGE_MM * PageGeometry.UNITS_PER_MM)
        return Offset(x, y)
    }
}
