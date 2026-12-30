package io.github.ianthella.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Rule
import org.junit.Test
import java.io.File
import io.github.ianthella.foliumnotes.feature.editor.R as EditorR

/**
 * A PDF note on the device: open it, draw with each pen, erase with both erasers, select with the lasso, jump to a
 * page, restart, and check that the ink is still there and the PDF file is unchanged.
 */
class PdfNoteTest {
    @get:Rule(order = 0)
    val pdf = ImportedPdfRule("pages200.pdf")

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    @Test
    fun pdfPagesTakeAllToolsAndTheInkSurvivesARestart() {
        val note = pdf.note
        compose.openLibraryNote(note.title)

        assertPageLabel(1, 200)
        compose.onAllNodesWithContentDescription(text(EditorR.string.action_add_page)).assertCountEquals(0)

        compose.onNodeWithContentDescription(text(EditorR.string.action_next_page)).performClick()
        assertPageLabel(2, 200)
        compose.onNodeWithContentDescription(text(EditorR.string.action_previous_page)).performClick()
        assertPageLabel(1, 200)
        panWithFinger()

        val pens =
            listOf(
                EditorR.string.pen_ballpoint,
                EditorR.string.pen_fountain,
                EditorR.string.pen_pencil,
                EditorR.string.pen_marker,
                EditorR.string.pen_highlighter,
                EditorR.string.pen_brush,
            )
        pens.forEachIndexed { index, pen ->
            compose.onNodeWithText(text(pen)).performScrollTo().performClick()
            val y = 60f + index * 40f
            compose.mouseStroke(from = Offset(100f, y), to = Offset(300f, y))
        }
        compose.assertInkCount(6)

        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).performScrollTo().performClick()
        // The eraser reacts to the points it reports, so the path has a sample on the stroke at y=100.
        compose.mousePath(listOf(Offset(200f, 80f), Offset(200f, 100f), Offset(200f, 120f)))
        compose.assertInkCount(5)

        compose.onNodeWithText(text(EditorR.string.tool_pixel_eraser)).performScrollTo().performClick()
        val beforePixel = inkCountText()
        compose.mousePath(listOf(Offset(200f, 120f), Offset(200f, 140f), Offset(200f, 160f)))
        assertThat(inkCountText()).isNotEqualTo(beforePixel)
        val beforeLasso = inkCountText()

        compose.onNodeWithText(text(EditorR.string.tool_lasso)).performScrollTo().performClick()
        compose.mousePath(
            listOf(Offset(80f, 190f), Offset(320f, 190f), Offset(320f, 250f), Offset(80f, 250f), Offset(80f, 190f)),
        )
        assertThat(compose.canvasState()).contains("selection")
        compose.onNodeWithText(text(EditorR.string.action_delete)).performClick()
        assertThat(inkCountText()).isNotEqualTo(beforeLasso)

        drawWithRuler()
        val inkBeforeRestart = inkCountText()

        compose.onNodeWithContentDescription(text(EditorR.string.action_more)).performClick()
        compose.onNodeWithText(text(EditorR.string.action_pages)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("150")
        compose.onNodeWithText(text(EditorR.string.action_go)).performClick()
        assertPageLabel(150, 200)

        compose.onNodeWithContentDescription(text(EditorR.string.action_back)).performClick()
        compose.waitUntilExactlyOneExists(hasText(note.title), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
        compose.activityRule.scenario.recreate()
        compose.openLibraryNote(note.title)
        assertThat(inkCountText()).isEqualTo(inkBeforeRestart)

        val copy = File(context.filesDir, "library/notes/${note.id.value}/pdf/source.pdf")
        assertThat(copy.readBytes()).isEqualTo(fixtureBytes("pages200.pdf"))
    }

    /** A finger pans the PDF page. The view state changes and no ink is added. */
    private fun panWithFinger() {
        val before = compose.canvasState()
        val ink = inkCountText()
        compose.onNodeWithTag(INK_CANVAS_TAG).performTouchInput { swipe(center, center + Offset(200f, 0f)) }
        assertThat(compose.canvasState()).isNotEqualTo(before)
        assertThat(inkCountText()).isEqualTo(ink)
    }

    /** Shows the ruler on the PDF page and draws a stroke with the ballpoint, which must add ink. */
    /** Page changes run asynchronously, so wait for the page label before asserting on it. */
    private fun assertPageLabel(
        page: Int,
        total: Int,
    ) {
        val label = context.getString(EditorR.string.page_label, page, total)
        compose.waitUntilExactlyOneExists(hasText(label), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
        compose.onNodeWithText(label).assertIsDisplayed()
    }

    private fun drawWithRuler() {
        compose.onNodeWithText(text(EditorR.string.tool_ruler)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.ruler_show)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.ruler_hide)).assertIsDisplayed()
        compose.onNodeWithText(text(EditorR.string.tool_pen)).performScrollTo().performClick()
        compose.onNodeWithText(text(EditorR.string.pen_ballpoint)).performScrollTo().performClick()
        val before = inkCountText()
        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        assertThat(inkCountText()).isNotEqualTo(before)
    }

    private fun inkCountText(): String =
        compose
            .onNodeWithTag(INK_CANVAS_TAG)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()
            .joinToString()
}

/** Scrolls the library list to [title] and opens it. Waits for the editor canvas. */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.openLibraryNote(title: String) {
    waitUntil(timeoutMillis = PAGE_LOAD_TIMEOUT_MS) { onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(title))
    onAllNodesWithText(title).onFirst().performClick()
    waitUntilExactlyOneExists(hasTestTag(INK_CANVAS_TAG), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
}
