package io.github.goldggs.foliumnotes

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.IntSize
import io.github.goldggs.foliumnotes.feature.editor.INK_CANVAS_TAG
import io.github.goldggs.foliumnotes.feature.editor.inkCountDescription
import io.github.goldggs.foliumnotes.feature.library.R

/** How long the editor may take to read its first page on a slow emulator. */
const val PAGE_LOAD_TIMEOUT_MS: Long = 10_000L

/** Creates a note called [title] from the library, then opens it. Ends with the canvas on screen. */
fun ComposeTestRule.createNoteAndOpen(
    context: Context,
    title: String,
) {
    waitUntilAtLeastOneExists(hasText(context.getString(R.string.action_new_note)))
    onAllNodesWithText(context.getString(R.string.action_new_note)).onFirst().performClick()
    onNode(hasSetTextAction()).performTextInput(title)
    onAllNodesWithText(context.getString(R.string.action_save)).onFirst().performClick()
    // The name dialog is its own window. Wait until it is gone, or the row tap below lands on the dialog.
    waitUntilDoesNotExist(hasSetTextAction(), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
    // The library is a lazy list, so a new note may be below the fold. Scroll the list to it first.
    waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) { onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(title))
    onAllNodesWithText(title).onFirst().performClick()
    try {
        waitUntilExactlyOneExists(hasTestTag(INK_CANVAS_TAG), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
    } catch (timeout: ComposeTimeoutException) {
        // Show what the editor displayed instead, so the failure says why the canvas never came up.
        throw AssertionError("The editor canvas never appeared. Screen was:\n" + onRoot().printToString(), timeout)
    }
}

/** Draws one pen stroke with the mouse, which the canvas treats as a pen. Positions are relative to the canvas. */
fun ComposeTestRule.mouseStroke(
    from: Offset,
    to: Offset,
) {
    onNodeWithTag(INK_CANVAS_TAG).performMouseInput {
        moveTo(from)
        press()
        moveTo(to)
        release()
    }
}

/** Checks how many strokes the canvas reports. */
fun ComposeTestRule.assertInkCount(count: Int) {
    onNodeWithTag(INK_CANVAS_TAG).assert(hasContentDescription(inkCountDescription(count)))
}

/** True when the library list or the editor canvas is on screen. */
fun ComposeTestRule.libraryOrEditorShown(title: String): Boolean =
    onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() ||
        onAllNodesWithTag(INK_CANVAS_TAG).fetchSemanticsNodes().isNotEmpty()

/** Draws a multi-segment mouse path on the canvas, for example a lasso. Positions are relative to the canvas. */
fun ComposeTestRule.mousePath(points: List<Offset>) {
    onNodeWithTag(INK_CANVAS_TAG).performMouseInput {
        moveTo(points.first())
        press()
        points.drop(1).forEach { moveTo(it) }
        release()
    }
}

/** The canvas view state text: scale, offset, ruler centre and angle. See canvasStateDescription. */
fun ComposeTestRule.canvasState(): String =
    checkNotNull(
        onNodeWithTag(INK_CANVAS_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription),
    ) { "The canvas has no view state text" }

/** The canvas size in pixels. */
fun ComposeTestRule.canvasSize(): IntSize = onNodeWithTag(INK_CANVAS_TAG).fetchSemanticsNode().size

/** Reads one number that follows [label] in the canvas view state, such as "scale" or "angle". */
fun numberAfter(
    state: String,
    label: String,
): Int {
    val match = Regex("$label (-?\\d+)").find(state)
    return checkNotNull(match) { "No \"$label\" in \"$state\"" }.groupValues[1].toInt()
}
