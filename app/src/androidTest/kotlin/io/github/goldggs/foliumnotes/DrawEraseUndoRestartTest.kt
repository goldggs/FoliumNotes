package io.github.goldggs.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import io.github.goldggs.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import io.github.goldggs.foliumnotes.feature.editor.R as EditorR

/**
 * On the device: draw a stroke, erase it with the stroke eraser, undo the erase, leave the editor, restart the
 * activity, and check the ink is still on the page. A restart clears the view model, so the strokes come back
 * from the file.
 */
class DrawEraseUndoRestartTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun drawEraseUndoAndRestartKeepTheInk() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        fun text(id: Int) = context.getString(id)
        val title = "Restart ${UUID.randomUUID().toString().take(8)}"

        compose.createNoteAndOpen(context, title)
        compose.assertInkCount(0)

        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        compose.assertInkCount(1)

        // The tool row scrolls sideways, so bring the chip on screen and check it took the tap.
        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).assertIsSelected()
        compose.mouseStroke(from = Offset(150f, 300f), to = Offset(250f, 300f))
        val afterDrag = compose.inkDescription()
        // Diagnostic: a single press on the stroke, then the same drag with the pixel eraser.
        compose.onNodeWithTag(INK_CANVAS_TAG).performMouseInput {
            moveTo(Offset(200f, 300f))
            press()
            release()
        }
        val afterClick = compose.inkDescription()
        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).assertIsSelected()
        compose.mouseStroke(from = Offset(150f, 300f), to = Offset(250f, 300f))
        val afterPixel = compose.inkDescription()
        // Diagnostic: switch back to the pen and draw on a clear part of the page.
        compose
            .onAllNodesWithText(text(EditorR.string.tool_pen))
            .onFirst()
            .performScrollTo()
            .performClick()
        compose.mouseStroke(from = Offset(100f, 500f), to = Offset(300f, 500f))
        val afterPen = compose.inkDescription()
        check(afterDrag == "ink strokes 0" && afterClick == "ink strokes 0") {
            "drag=$afterDrag click=$afterClick pixel=$afterPixel pen=$afterPen"
        }
        compose.assertInkCount(0)

        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).performClick()
        compose.assertInkCount(1)

        compose.onNodeWithContentDescription(text(EditorR.string.action_back)).performClick()
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }

        compose.activityRule.scenario.recreate()
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) { compose.libraryOrEditorShown(title) }
        if (compose.onAllNodesWithTag(INK_CANVAS_TAG).fetchSemanticsNodes().isEmpty()) {
            compose.onAllNodesWithText(title).onFirst().performClick()
            compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
                compose.onAllNodesWithTag(INK_CANVAS_TAG).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.assertInkCount(1)
    }
}
