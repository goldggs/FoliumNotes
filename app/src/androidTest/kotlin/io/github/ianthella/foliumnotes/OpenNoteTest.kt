package io.github.ianthella.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import io.github.ianthella.foliumnotes.feature.editor.R as EditorR

/**
 * End to end on the device: create a note from the library, open it, draw a stroke with the pen, and see Undo
 * enable. Back returns to the library. The note title is unique so the test does not depend on earlier data.
 */
class OpenNoteTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun openingANoteFromTheLibraryShowsItsEditorAndBackReturns() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        fun text(id: Int) = context.getString(id)
        val title = "Open test ${UUID.randomUUID().toString().take(8)}"

        compose.createNoteAndOpen(context, title)
        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).assertIsEnabled()
        compose.onNodeWithContentDescription(text(EditorR.string.action_back)).performClick()

        compose.waitUntilAtLeastOneExists(hasText(title))
        compose.onAllNodesWithText(title).onFirst().assertIsDisplayed()
    }

    /** A finger pans the page. It never draws, so the stroke count stays at zero. */
    @Test
    fun aFingerPansTheCanvasAndDoesNotDraw() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = "Finger test ${UUID.randomUUID().toString().take(8)}"

        compose.createNoteAndOpen(context, title)
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(200f, 0f)) }
        compose.assertInkCount(0)
    }
}
