package io.github.ianthella.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import io.github.ianthella.foliumnotes.feature.editor.R as EditorR

/** Pens, width steps, pressure, erasers, and the ruler, as the editor offers them on the device. */
class PensAndToolsTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    private fun newNote() {
        compose.createNoteAndOpen(context, "Tools ${UUID.randomUUID().toString().take(8)}")
    }

    @Test
    fun eachPenWidthStepAndThePressureToggleCanBeChosen() {
        newNote()
        listOf(
            EditorR.string.pen_ballpoint,
            EditorR.string.pen_fountain,
            EditorR.string.pen_pencil,
            EditorR.string.pen_marker,
            EditorR.string.pen_highlighter,
            EditorR.string.pen_brush,
        ).forEach { id ->
            compose
                .onNodeWithText(text(id))
                .performScrollTo()
                .performClick()
                .assertIsSelected()
        }
        (1..PEN_WIDTH_STEPS).forEach { step ->
            val label = context.getString(EditorR.string.width_step, step)
            compose
                .onNodeWithText(label)
                .performScrollTo()
                .performClick()
                .assertIsSelected()
        }
        compose.onNodeWithText(text(EditorR.string.pressure_response)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.pressure_response)).assertIsNotSelected()
        compose.onNodeWithText(text(EditorR.string.pressure_response)).performClick()
        compose.onNodeWithText(text(EditorR.string.pressure_response)).assertIsSelected()
    }

    @Test
    fun theStrokeAndPixelErasersOfferThreeSizes() {
        newNote()
        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).assertIsSelected()
        listOf(EditorR.string.eraser_small, EditorR.string.eraser_medium, EditorR.string.eraser_large).forEach { id ->
            compose
                .onNodeWithText(text(id))
                .performScrollTo()
                .performClick()
                .assertIsSelected()
        }
        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).assertIsSelected()
    }

    @Test
    fun thePixelEraserCutsAStrokeIntoTwoAndUndoRestoresIt() {
        newNote()
        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        compose.assertInkCount(1)
        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).performScrollTo().performClick()
        // The eraser reacts to the points it reports, so the path steps across the stroke.
        compose.mousePath(
            listOf(
                Offset(200f, 280f),
                Offset(200f, 290f),
                Offset(200f, 300f),
                Offset(200f, 310f),
                Offset(200f, 320f),
            ),
        )
        compose.assertInkCount(2)
        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).performClick()
        compose.assertInkCount(1)
    }

    @Test
    fun theRulerShowsHidesSwitchesUnitsAndRotatesWithTwoFingers() {
        newNote()
        compose.onNodeWithText(text(EditorR.string.tool_ruler)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_ruler)).assertIsSelected()
        compose.onNodeWithText(text(EditorR.string.ruler_show)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.ruler_hide)).assertIsDisplayed()
        compose
            .onNodeWithText(text(EditorR.string.ruler_cm))
            .performScrollTo()
            .performClick()
            .assertIsSelected()

        val before = compose.canvasState()
        assertAngle(before, expected = 0, tolerance = 0)
        val centre = rulerCentre(before)
        val size = compose.canvasSize()
        val scale = size.width / PAGE_WIDTH
        // The page starts at the top of the canvas at fit width, so page units times scale give screen pixels.
        val c = Offset(centre.first * scale, centre.second * scale)
        val a = Offset(c.x - FINGER_SPREAD_PX, c.y)
        val b = Offset(c.x + FINGER_SPREAD_PX, c.y)

        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput {
            down(0, a)
            down(1, b)
            advanceEventTime()
            for (step in 1..ROTATE_STEPS) {
                val degrees = ROTATE_DEGREES * step / ROTATE_STEPS
                moveTo(0, rotateAround(c, a, degrees))
                moveTo(1, rotateAround(c, b, degrees))
                advanceEventTime()
            }
            up(0)
            up(1)
        }

        val after = compose.canvasState()
        assertAngle(after, expected = ROTATE_DEGREES.toInt(), tolerance = ANGLE_TOLERANCE)
        check(kotlin.math.abs(rulerCentre(after).first - centre.first) <= CENTRE_TOLERANCE) { "Ruler moved in $after" }
        check(
            kotlin.math.abs(rulerCentre(after).second - centre.second) <= CENTRE_TOLERANCE,
        ) { "Ruler moved in $after" }
    }

    private fun assertAngle(
        state: String,
        expected: Int,
        tolerance: Int,
    ) {
        val angle = numberAfter(state, "angle")
        check(kotlin.math.abs(angle - expected) <= tolerance) { "Expected angle $expected, was $angle in \"$state\"" }
    }

    private fun rulerCentre(state: String): Pair<Float, Float> {
        val match = checkNotNull(Regex("ruler (-?\\d+) (-?\\d+)").find(state)) { "No ruler in \"$state\"" }
        return match.groupValues[1].toFloat() to match.groupValues[2].toFloat()
    }

    private fun rotateAround(
        centre: Offset,
        point: Offset,
        degrees: Float,
    ): Offset {
        val r = degrees * PI.toFloat() / DEGREES_HALF_TURN
        val dx = point.x - centre.x
        val dy = point.y - centre.y
        return Offset(centre.x + dx * cos(r) - dy * sin(r), centre.y + dx * sin(r) + dy * cos(r))
    }

    private companion object {
        const val PEN_WIDTH_STEPS = 5
        const val PAGE_WIDTH = 1000f
        const val FINGER_SPREAD_PX = 120f
        const val ROTATE_DEGREES = 30f
        const val ROTATE_STEPS = 10
        const val ANGLE_TOLERANCE = 4
        const val CENTRE_TOLERANCE = 2f
        const val DEGREES_HALF_TURN = 180f
    }
}
