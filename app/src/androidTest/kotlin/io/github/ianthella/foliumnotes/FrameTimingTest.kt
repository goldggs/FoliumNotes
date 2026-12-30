package io.github.ianthella.foliumnotes

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertWithMessage
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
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

    @Test
    fun canvasWithManyStrokesPansAndZoomsAtSixtyFrames() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.createNoteAndOpen(context, "Frames ${UUID.randomUUID()}")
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
    }
}

@RunWith(AndroidJUnit4::class)
class PdfFrameTimingTest {
    @get:Rule(order = 0)
    val pdf = ImportedPdfRule("pages200.pdf")

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun twoHundredPagePdfPansAndZoomsAtSixtyFrames() {
        compose.openLibraryNote(pdf.note.title)
        val stats = measurePanAndZoom(compose, compose.activity.window)
        assertFrameGate("pdf200", stats)
    }
}

/** Frame statistics in milliseconds. A frame is janky when it takes longer than [FRAME_BUDGET_MS]. */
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
    val janky = ms.count { it > FRAME_BUDGET_MS }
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
            "p95_gate_ms=${fmt(P95_GATE_MS)} janky_gate_pct=${fmt(JANKY_GATE_PERCENT)} device=emulator-debug",
    )
    return stats
}

private fun assertFrameGate(
    scenario: String,
    stats: FrameStats,
) {
    assertWithMessage("$scenario: too few frames to judge (${stats.count}, need $MIN_FRAMES)")
        .that(stats.count)
        .isAtLeast(MIN_FRAMES)
    assertWithMessage(
        "$scenario p95 frame ${fmt(stats.p95Ms)} ms, gate ${fmt(P95_GATE_MS)} ms (median ${fmt(stats.medianMs)} ms)",
    ).that(stats.p95Ms).isAtMost(P95_GATE_MS)
    assertWithMessage(
        "$scenario janky frames ${fmt(stats.jankPercent)} percent, gate ${fmt(JANKY_GATE_PERCENT)} percent",
    ).that(stats.jankPercent).isAtMost(JANKY_GATE_PERCENT)
}

/** Pans the canvas with one finger and pinch-zooms it in and out. Each gesture is followed by an idle wait. */
private fun ComposeTestRule.panAndZoom() {
    val size = canvasSize()
    val centre = Offset(size.width / 2f, size.height / 2f)
    repeat(PAN_ROUNDS) {
        onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(centre, centre + Offset(-PAN_PX, 0f), 300L) }
        waitForIdle()
        onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(centre, centre + Offset(0f, -PAN_PX), 300L) }
        waitForIdle()
    }
    repeat(ZOOM_ROUNDS) {
        onNodeWithTag(INK_CANVAS_TAG).performTouchInput {
            pinch(
                start0 = centre + Offset(-40f, 0f),
                end0 = centre + Offset(-150f, 0f),
                start1 = centre + Offset(40f, 0f),
                end1 = centre + Offset(150f, 0f),
                durationMillis = 400L,
            )
        }
        waitForIdle()
        onNodeWithTag(INK_CANVAS_TAG).performTouchInput {
            pinch(
                start0 = centre + Offset(-150f, 0f),
                end0 = centre + Offset(-40f, 0f),
                start1 = centre + Offset(150f, 0f),
                end1 = centre + Offset(40f, 0f),
                durationMillis = 400L,
            )
        }
        waitForIdle()
    }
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
private const val ZOOM_ROUNDS = 6

/** 60 fps is one frame every 16.67 ms. A frame over that budget is janky. */
internal const val FRAME_BUDGET_MS = 1000.0 / 60.0

/**
 * Gate on the 95th percentile frame. Set to the 60 fps budget. docs/PERFORMANCE.md records the measured values
 * and any change to this gate.
 */
internal const val P95_GATE_MS = FRAME_BUDGET_MS

/** Gate on the share of janky frames. */
internal const val JANKY_GATE_PERCENT = 5.0

/** Fewer frames than this means the gesture run did not produce enough data to judge. */
internal const val MIN_FRAMES = 60
