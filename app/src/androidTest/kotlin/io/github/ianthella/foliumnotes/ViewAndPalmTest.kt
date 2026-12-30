package io.github.ianthella.foliumnotes

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import io.github.ianthella.foliumnotes.feature.editor.R as EditorR

/** Fit actions, finger panning, and palm rejection, on the device. */
class ViewAndPalmTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    private fun newNote() {
        compose.createNoteAndOpen(context, "View ${UUID.randomUUID().toString().take(8)}")
    }

    @Test
    fun fitPageAndFitWidthSetTheZoomFromTheMenu() {
        newNote()
        val size = compose.canvasSize()
        val fitWidth = size.width / PAGE_WIDTH
        val fitPage = min(size.width / PAGE_WIDTH, size.height / PAGE_HEIGHT)

        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_fit_page)).performClick()
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            abs(numberAfter(compose.canvasState(), "scale") - milli(fitPage)) <= SCALE_TOLERANCE_MILLI
        }

        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_fit_width)).performClick()
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            abs(numberAfter(compose.canvasState(), "scale") - milli(fitWidth)) <= SCALE_TOLERANCE_MILLI
        }
    }

    @Test
    fun aFingerPansButAPalmTouchRightAfterThePenDoesNot() {
        newNote()
        check(numberAfter(compose.canvasState(), "offset") == 0)

        // A finger on its own pans the canvas.
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(PAN_PX, 0f)) }
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            numberAfter(compose.canvasState(), "offset") != 0
        }

        // A pen stroke, then a touch straight after it, is a palm: the canvas does not pan and nothing is drawn.
        val beforePalm = numberAfter(compose.canvasState(), "offset")
        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        compose.assertInkCount(1)
        val penReal = SystemClock.uptimeMillis()
        val penMain = compose.mainClock.currentTime
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(PAN_PX, 0f)) }
        check(numberAfter(compose.canvasState(), "offset") == beforePalm) { "A palm panned the canvas" }
        compose.assertInkCount(1)

        // Once the hold-off has passed, a finger pans again. Advance both clocks, so the test does not depend on
        // which one the injected touch timestamps follow.
        Thread.sleep(PALM_HOLD_OFF_MS + SETTLE_MS)
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(PALM_HOLD_OFF_MS + SETTLE_MS)
        val touchReal = SystemClock.uptimeMillis()
        val touchMain = compose.mainClock.currentTime
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(PAN_PX, 0f)) }
        val after = numberAfter(compose.canvasState(), "offset")
        check(after != beforePalm) {
            "Finger still blocked after the hold-off: pen real $penReal main $penMain, " +
                "touch real $touchReal main $touchMain, offset $beforePalm -> $after"
        }
        compose.assertInkCount(1)
    }

    private fun milli(scale: Float): Int = (scale * SCALE_MILLI).toInt()

    private companion object {
        const val PAGE_WIDTH = 1000f
        const val PAGE_HEIGHT = 1414f
        const val SCALE_MILLI = 1000f
        const val SCALE_TOLERANCE_MILLI = 2
        const val PAN_PX = 200f

        /** Longer than the editor hold-off (PalmRejection.HOLD_OFF_MS, 1 s), so a finger counts as a finger again. */
        const val PALM_HOLD_OFF_MS = 1_500L
        const val SETTLE_MS = 300L
    }
}
