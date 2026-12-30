package io.github.ianthella.foliumnotes

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Window
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertWithMessage
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections
import java.util.UUID

/**
 * Frame timing for pan and zoom (spec 10). The frames are the window's own frame durations (FrameMetrics), recorded
 * while a scripted gesture run pans and pinches the canvas. These are the same frame durations Macrobenchmark's
 * FrameTimingMetric reads. A Macrobenchmark cannot open a seeded note on its own, so the measurement runs in this
 * instrumented test (D144).
 *
 * The build is debug and the device is the CI emulator. These numbers are not the reference-device numbers.
 * Every figure is printed under the PERF_FRAMES tag and in the assertion message.
 */
@RunWith(AndroidJUnit4::class)
class CanvasFrameTimingTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** The note this test adds to the shared library is removed afterwards, as the other library tests do. */
    @After
    fun removeTheNote() = removeAppLibraryNotes(context, TITLE_PREFIX)

    @Test
    fun canvasWithManyStrokesPansAndZoomsAtSixtyFrames() {
        compose.createNoteAndOpen(context, "$TITLE_PREFIX${UUID.randomUUID()}")
        repeat(MANY_STROKES) { index ->
            val y = 150f + (index % 40) * 9f
            compose.mouseStroke(from = Offset(60f, y), to = Offset(340f, y + 4f))
        }
        compose.waitForIdle()
        val stats = measurePanAndZoom(compose, compose.activity.window)
        assertFrameGate("canvas", stats)
    }

    private companion object {
        const val MANY_STROKES = 200
        const val TITLE_PREFIX = "Frames "
    }
}

@RunWith(AndroidJUnit4::class)
class PdfFrameTimingTest {
    @get:Rule(order = 0)
    val pdf = ImportedPdfRule("pages200.pdf")

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** The imported PDF is removed from the shared library afterwards. */
    @After
    fun removeTheNote() {
        runCatching { pdf.note.id }.getOrNull()?.let {
            removeAppLibraryNote(InstrumentationRegistry.getInstrumentation().targetContext, it)
        }
    }

    @Test
    fun twoHundredPagePdfPansAndZoomsAtSixtyFrames() {
        compose.openLibraryNote(pdf.note.title)
        val stats = measurePanAndZoom(compose, compose.activity.window)
        assertFrameGate("pdf200", stats)
    }
}

/** Frame statistics in milliseconds. A frame is janky when it takes longer than [JANK_THRESHOLD_MS]. */
internal data class FrameStats(
    val count: Int,
    val medianMs: Double,
    val p95Ms: Double,
    val maxMs: Double,
    val jankPercent: Double,
)

internal fun frameStats(nanos: List<Long>): FrameStats {
    require(nanos.isNotEmpty()) { "no frames" }
    val ms = nanos.map { it / NANOS_PER_MILLI }.sorted()
    val janky = ms.count { it > JANK_THRESHOLD_MS }
    return FrameStats(
        count = ms.size,
        medianMs = ms[ms.size / 2],
        p95Ms = ms[(ms.size * 95) / 100],
        maxMs = ms.last(),
        jankPercent = 100.0 * janky / ms.size,
    )
}

private fun measurePanAndZoom(
    compose: ComposeTestRule,
    window: Window,
): FrameStats {
    val recorder = FrameRecorder(window)
    recorder.start()
    try {
        compose.panAndZoom()
    } finally {
        compose.waitForIdle()
    }
    val frames = recorder.stop()
    val stats = frameStats(frames)
    Log.i(
        TAG,
        "frames=${stats.count} median_ms=${fmt(stats.medianMs)} p95_ms=${fmt(stats.p95Ms)} " +
            "max_ms=${fmt(stats.maxMs)} janky_pct=${fmt(stats.jankPercent)} budget_ms=${fmt(FRAME_BUDGET_MS)} " +
            "jank_threshold_ms=${fmt(JANK_THRESHOLD_MS)} janky_gate_pct=${fmt(JANKY_GATE_PERCENT)} " +
            "device=emulator-debug",
    )
    return stats
}

private fun assertFrameGate(
    scenario: String,
    stats: FrameStats,
) {
    val numbers =
        "$scenario frames=${stats.count} median_ms=${fmt(stats.medianMs)} p95_ms=${fmt(stats.p95Ms)} " +
            "max_ms=${fmt(stats.maxMs)} janky_pct=${fmt(stats.jankPercent)}"
    assertWithMessage("$numbers: too few frames to judge (need $MIN_FRAMES)")
        .that(stats.count)
        .isAtLeast(MIN_FRAMES)
    // The janky share is asserted only on the reference device (frameGate=true, D151). On the shared emulator it
    // varied between runs (4.0 and 8.8 percent for the same scenario), so it is logged as trend data there.
    if (InstrumentationRegistry.getArguments().getString("frameGate") == "true") {
        assertWithMessage("$numbers: janky frames over ${fmt(JANKY_GATE_PERCENT)} percent")
            .that(stats.jankPercent)
            .isAtMost(JANKY_GATE_PERCENT)
    }
}

/**
 * Pans the canvas with one finger and pinch-zooms it in and out. The touches are injected in real time (about 60
 * events a second), so the window draws real frames while they happen. The Compose test input delivers its events
 * without real-time frames, so it cannot be used for this measurement.
 */
private fun ComposeTestRule.panAndZoom() {
    val centre = onNodeWithTag(INK_CANVAS_TAG).fetchSemanticsNode().boundsInWindow.center
    repeat(PAN_ROUNDS) {
        realTouch(listOf(centre to centre + Offset(-PAN_PX, 0f)), GESTURE_MS)
        realTouch(listOf(centre to centre + Offset(0f, -PAN_PX)), GESTURE_MS)
    }
    repeat(ZOOM_ROUNDS) {
        realTouch(
            listOf(
                centre + Offset(-40f, 0f) to centre + Offset(-150f, 0f),
                centre + Offset(40f, 0f) to centre + Offset(150f, 0f),
            ),
            GESTURE_MS,
        )
        realTouch(
            listOf(
                centre + Offset(-150f, 0f) to centre + Offset(-40f, 0f),
                centre + Offset(150f, 0f) to centre + Offset(40f, 0f),
            ),
            GESTURE_MS,
        )
    }
}

/**
 * Injects one gesture with one or two fingers. Each path is a finger from its start point to its end point. Fingers go
 * down one after another, move together in real time, and lift in reverse order.
 */
private fun realTouch(
    paths: List<Pair<Offset, Offset>>,
    durationMs: Long,
) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val downTime = SystemClock.uptimeMillis()

    fun send(
        action: Int,
        count: Int,
        fraction: Float,
    ) {
        val properties =
            Array(count) { index ->
                MotionEvent.PointerProperties().apply {
                    id = index
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
        val coords =
            Array(count) { index ->
                val (from, to) = paths[index]
                MotionEvent.PointerCoords().apply {
                    x = from.x + (to.x - from.x) * fraction
                    y = from.y + (to.y - from.y) * fraction
                    pressure = 1f
                    size = 1f
                }
            }
        val event =
            MotionEvent.obtain(
                downTime,
                SystemClock.uptimeMillis(),
                action,
                count,
                properties,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0,
            )
        instrumentation.sendPointerSync(event)
        event.recycle()
    }

    paths.indices.forEach { index ->
        send(pointerAction(index, down = true), index + 1, 0f)
    }
    val steps = (durationMs / STEP_MS).toInt().coerceAtLeast(1)
    repeat(steps) { step ->
        SystemClock.sleep(STEP_MS)
        send(MotionEvent.ACTION_MOVE, paths.size, (step + 1).toFloat() / steps)
    }
    paths.indices.reversed().forEach { index ->
        send(pointerAction(index, down = false), index + 1, 1f)
    }
}

/** The MotionEvent action for the finger at [index]: the first finger uses plain DOWN and UP. */
private fun pointerAction(
    index: Int,
    down: Boolean,
): Int =
    when {
        index == 0 && down -> MotionEvent.ACTION_DOWN
        index == 0 -> MotionEvent.ACTION_UP
        down -> MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        else -> MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    }

/** Collects the window's frame durations on the main thread. */
private class FrameRecorder(
    private val window: Window,
) {
    private val durations: MutableList<Long> = Collections.synchronizedList(mutableListOf())
    private val listener =
        Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            durations += metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        }

    fun start() = onMain { window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper())) }

    fun stop(): List<Long> {
        onMain { window.removeOnFrameMetricsAvailableListener(listener) }
        return synchronized(durations) { durations.toList() }
    }

    private fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
}

private fun fmt(value: Double): String = "%.2f".format(value)

private const val TAG = "PERF_FRAMES"
private const val NANOS_PER_MILLI = 1_000_000.0
private const val PAN_PX = 300f
private const val PAN_ROUNDS = 12
private const val GESTURE_MS = 300L
private const val STEP_MS = 16L
private const val ZOOM_ROUNDS = 6

/**
 * 60 fps is one frame every 16.67 ms. Reported as the budget for every frame; not a pass line on its own, because the
 * emulator paces frames at about 16.8 ms (see D146).
 */
internal const val FRAME_BUDGET_MS = 1000.0 / 60.0

/**
 * A frame is janky when it takes longer than 1.5 vsync periods, which is a frame that missed a vsync (D146).
 */
internal const val JANK_THRESHOLD_MS = 25.0

/** Gate on the share of janky frames. */
internal const val JANKY_GATE_PERCENT = 5.0

/** Fewer frames than this means the gesture run did not produce enough data to judge. */
internal const val MIN_FRAMES = 60
