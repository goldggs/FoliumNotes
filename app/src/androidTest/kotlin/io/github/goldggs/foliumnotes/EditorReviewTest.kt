package io.github.goldggs.foliumnotes

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.FileLibraryRepository
import io.github.goldggs.foliumnotes.feature.editor.INK_CANVAS_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID
import io.github.goldggs.foliumnotes.feature.editor.R as EditorR

/**
 * Two checks on the editor and one review aid.
 *
 * The accessibility check is automated: every clickable control on the editor screen must have a label (text or
 * content description) and a touch target of at least 48 dp. It does not replace a spoken TalkBack pass.
 *
 * The review aid saves PNG files of the six pens on a handwritten page and on a PDF page, so that pen rendering can
 * be compared with a reference. The files are published as a CI artifact.
 */
class EditorReviewTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyClickableControlOnTheEditorHasALabelAndA48dpTarget() {
        compose.createNoteAndOpen(context, "A11y-${UUID.randomUUID().toString().take(8)}")
        val minimumPx = MIN_TARGET_DP * context.resources.displayMetrics.density
        val problems = compose.clickableProblems(minimumPx)
        saveScreenshot("editor-handwritten-screen", compose.onNodeWithTag(INK_CANVAS_TAG).captureToImage())
        assertThat(problems).isEmpty()
    }

    @Test
    fun pensOnAHandwrittenPageAreSavedForReview() {
        compose.createNoteAndOpen(context, "Pens-${UUID.randomUUID().toString().take(8)}")
        drawSixPens()
        saveScreenshot("pens-handwritten", compose.onNodeWithTag(INK_CANVAS_TAG).captureToImage())
    }

    @Test
    fun pensOnAPdfPageAreSavedForReview() {
        val fixture = copyFixture(context, "pages200.pdf", File(context.cacheDir, "review-${UUID.randomUUID()}"))
        val imported = runBlocking { FileLibraryRepository(context).importPdf(null, Uri.fromFile(fixture)) }
        val note = (imported as Outcome.Success).value
        compose.activityRule.scenario.recreate()
        compose.openLibraryNote(note.title)
        drawSixPens()
        saveScreenshot("pens-pdf", compose.onNodeWithTag(INK_CANVAS_TAG).captureToImage())
    }

    private fun drawSixPens() {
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
            compose.onNodeWithText(context.getString(pen)).performScrollTo().performClick()
            val y = 100f + index * 50f
            compose.mouseStroke(from = Offset(60f, y), to = Offset(300f, y + 20f))
        }
    }

    private fun saveScreenshot(
        name: String,
        image: ImageBitmap,
    ) {
        val directory = File(requireNotNull(context.getExternalFilesDir(null)), "screenshots")
        directory.mkdirs()
        File(directory, "$name.png").outputStream().use { stream ->
            image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)
        }
    }

    private companion object {
        const val MIN_TARGET_DP = 48f
        const val PNG_QUALITY = 100
    }
}

/** One line per clickable node that has no label or is smaller than [minimumPx] in either direction. */
private fun ComposeTestRule.clickableProblems(minimumPx: Float): List<String> =
    onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
        val label =
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                ?: node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
        when {
            label.isNullOrBlank() -> "Unlabelled control at ${node.boundsInRoot}"
            node.size.width < minimumPx || node.size.height < minimumPx -> "\"$label\" is ${node.size} px"
            else -> null
        }
    }
