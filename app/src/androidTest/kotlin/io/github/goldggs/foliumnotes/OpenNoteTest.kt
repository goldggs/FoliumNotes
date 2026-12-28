package io.github.goldggs.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import io.github.goldggs.foliumnotes.feature.editor.INK_CANVAS_TAG
import io.github.goldggs.foliumnotes.feature.library.R
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import io.github.goldggs.foliumnotes.feature.editor.R as EditorR

/**
 * End to end on the device: create a note from the library, open it, draw a stroke, and see Undo enable.
 * Back returns to the library. The note title is unique so the test does not depend on earlier data.
 */
class OpenNoteTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun openingANoteFromTheLibraryShowsItsEditorAndBackReturns() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        fun text(id: Int) = context.getString(id)
        val title = "Open test ${UUID.randomUUID().toString().take(8)}"

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.action_new_note)))
        compose.onAllNodesWithText(text(R.string.action_new_note)).onFirst().performClick()
        compose.onNode(hasSetTextAction()).performTextInput(title)
        compose.onAllNodesWithText(text(R.string.action_save)).onFirst().performClick()

        compose.waitUntilAtLeastOneExists(hasText(title))
        compose.onAllNodesWithText(title).onFirst().performClick()

        // Opening creates or reads the first page on disk. Allow longer than the 1 s default on a slow emulator.
        compose.waitUntilExactlyOneExists(hasTestTag(INK_CANVAS_TAG), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(200f, 0f)) }
        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).assertIsEnabled()
        compose.onNodeWithContentDescription(text(EditorR.string.action_back)).performClick()

        compose.waitUntilAtLeastOneExists(hasText(title))
        compose.onAllNodesWithText(title).onFirst().assertIsDisplayed()
    }
}

private const val PAGE_LOAD_TIMEOUT_MS: Long = 10_000L
