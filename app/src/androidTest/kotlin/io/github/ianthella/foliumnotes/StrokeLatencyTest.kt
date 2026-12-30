package io.github.ianthella.foliumnotes

import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Stroke latency harness (spec 10). Injects strokes and measures how long the app takes to handle each one, from the
 * injected input until the canvas is idle again. This is a software proxy. It does not include the digitizer or the
 * panel, so it cannot show the 16 ms pen-tip target by itself.
 *
 * The 16 ms gate applies only when the instrumentation argument strokeGate=true is passed, which the reference device
 * profile does (docs/PERFORMANCE.md). On an emulator the numbers are logged under STROKE_LATENCY and are not gated.
 */
@RunWith(AndroidJUnit4::class)
class StrokeLatencyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun strokesAreHandledWithinOneFrame() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val gated = InstrumentationRegistry.getArguments().getString("strokeGate") == "true"
        compose.createNoteAndOpen(context, "Latency ${UUID.randomUUID()}")

        val micros =
            MutableList(STROKES) { index ->
                val y = 200f + index * 4f
                val start = System.nanoTime()
                compose.mouseStroke(from = Offset(100f, y), to = Offset(400f, y))
                compose.waitForIdle()
                (System.nanoTime() - start) / 1_000L
            }
        micros.sort()
        val medianMs = micros[micros.size / 2] / 1_000.0
        val p95Ms = micros[(micros.size * 95) / 100] / 1_000.0
        Log.i(TAG, "stroke-to-idle median ${"%.2f".format(medianMs)} ms, p95 ${"%.2f".format(p95Ms)} ms, gated=$gated")

        if (gated) assertThat(medianMs).isLessThan(FRAME_BUDGET_MS)
    }

    private companion object {
        const val TAG = "STROKE_LATENCY"
        const val STROKES = 30
        const val FRAME_BUDGET_MS = 16.0
    }
}
