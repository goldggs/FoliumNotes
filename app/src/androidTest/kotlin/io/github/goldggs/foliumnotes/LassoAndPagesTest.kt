package io.github.goldggs.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import kotlin.math.abs
import io.github.goldggs.foliumnotes.feature.editor.R as EditorR

/** Lasso selection and its actions, and page add, copy, reorder, and delete with confirmation. */
class LassoAndPagesTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    private fun newNote() {
        compose.createNoteAndOpen(context, "Lasso ${UUID.randomUUID().toString().take(8)}")
    }

    /** A lasso loop around the stroke drawn from (100, 300) to (300, 300). */
    private fun lassoAroundTheStroke() {
        compose.mousePath(
            listOf(
                Offset(40f, 250f),
                Offset(360f, 250f),
                Offset(360f, 350f),
                Offset(40f, 350f),
                Offset(40f, 250f),
            ),
        )
    }

    private companion object {
        const val PAGE_WIDTH = 1000f
        const val MOVE_PX = 60f
        const val MOVE_TOLERANCE = 3
    }

    private fun oneSelected() = context.resources.getQuantityString(EditorR.plurals.selection_count, 1, 1)

    @Test
    fun aLassoSelectsDuplicatesDeletesUndoesAndRecolours() {
        newNote()
        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        compose.assertInkCount(1)

        compose.onNodeWithText(text(EditorR.string.tool_lasso)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.tool_lasso)).assertIsSelected()
        lassoAroundTheStroke()
        compose.onNodeWithText(oneSelected()).assertIsDisplayed()

        // Dragging inside the selection moves it: its left edge moves by the drag, in page units.
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) { compose.canvasState().contains("selection") }
        val left = numberAfter(compose.canvasState(), "selection")
        compose.mouseStroke(from = Offset(200f, 300f), to = Offset(260f, 300f))
        compose.assertInkCount(1)
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            numberAfter(compose.canvasState(), "selection") != left
        }
        val movedBy = numberAfter(compose.canvasState(), "selection") - left
        val expected = MOVE_PX * PAGE_WIDTH / compose.canvasSize().width
        check(abs(movedBy - expected) <= MOVE_TOLERANCE) { "Expected a move of $expected, was $movedBy" }

        compose.onNodeWithText(text(EditorR.string.action_duplicate)).performClick()
        compose.assertInkCount(2)
        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).performClick()
        compose.assertInkCount(1)

        lassoAroundTheStroke()
        compose.onNodeWithText(oneSelected()).assertIsDisplayed()
        // Recolour: the colour row appears while a selection exists.
        compose
            .onNodeWithContentDescription(
                context.getString(EditorR.string.color_swatch, "#D0312D"),
            ).performClick()
        compose.onNodeWithText(text(EditorR.string.action_delete)).performClick()
        compose.assertInkCount(0)
        compose.onNodeWithContentDescription(text(EditorR.string.action_undo)).performClick()
        compose.assertInkCount(1)
    }

    @Test
    fun pagesCanBeAddedCopiedReorderedAndDeletedWithConfirmation() {
        newNote()
        compose.onNodeWithText(context.getString(EditorR.string.page_label, 1, 1)).assertIsDisplayed()

        compose.onNodeWithContentDescription(text(EditorR.string.action_add_page)).performClick()
        compose.onNodeWithText(text(EditorR.string.template_lined)).performClick()
        compose.onNodeWithText(context.getString(EditorR.string.page_label, 2, 2)).assertIsDisplayed()

        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_duplicate_page)).performClick()
        openPageList()
        compose.onAllNodesWithText(text(EditorR.string.action_copy)).assertCountEquals(3)
        // The page list shows a thumbnail row per page with its own actions.
        compose
            .onAllNodesWithText(text(EditorR.string.action_move_later))
            .onFirst()
            .performScrollTo()
            .performClick()

        // Delete from the list: cancel keeps the page, confirm removes it. The list closes before the dialog.
        compose
            .onAllNodesWithText(text(EditorR.string.action_delete_page))
            .onFirst()
            .performScrollTo()
            .performClick()
        // The list's window goes away after its hide animation. Wait for that, then the dialog must be visible.
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            compose.onAllNodesWithText(text(EditorR.string.action_copy)).fetchSemanticsNodes().isEmpty()
        }
        val dialogShown = compose.onAllNodesWithText(text(EditorR.string.page_delete_title)).fetchSemanticsNodes()
        check(dialogShown.isNotEmpty()) { "The delete dialog never opened:\n" + compose.onRoot().printToString() }
        compose.onNodeWithText(text(EditorR.string.page_delete_title)).assertIsDisplayed()
        compose.onNodeWithText(text(EditorR.string.action_cancel)).performClick()
        openPageList()
        compose.onAllNodesWithText(text(EditorR.string.action_copy)).assertCountEquals(3)
        dismissPageList()

        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_delete_page)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_confirm_delete)).performClick()
        openPageList()
        compose.onAllNodesWithText(text(EditorR.string.action_copy)).assertCountEquals(2)
    }

    // The page list is a bottom sheet with no back button. A tap on the scrim above it dismisses it.
    private fun dismissPageList() {
        // The sheet is its own window, so there are two roots with the same bounds. Touches go to the top window.
        compose.onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(width / 2f, 5f)) }
        compose.waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) {
            compose.onAllNodesWithText(text(EditorR.string.action_copy)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun openPageList() {
        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_pages)).performClick()
    }
}
