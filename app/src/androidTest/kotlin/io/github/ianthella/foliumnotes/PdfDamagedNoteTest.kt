package io.github.ianthella.foliumnotes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.io.File
import io.github.ianthella.foliumnotes.feature.editor.R as EditorR

/**
 * A PDF note whose stored copy has become unreadable. The editor shows a plain notice and keeps running.
 */
class PdfDamagedNoteTest {
    @get:Rule(order = 0)
    val pdf = ImportedPdfRule("pages200.pdf")

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun anUnreadableStoredPdfShowsAPlainNoticeAndTheEditorStillOpens() {
        val note = pdf.note
        File(context.filesDir, "library/notes/${note.id.value}/pdf/source.pdf").writeBytes(fixtureBytes("corrupt.pdf"))
        compose.openLibraryNote(note.title)
        compose.onNodeWithText(context.getString(EditorR.string.pdf_page_unreadable)).assertIsDisplayed()
    }
}
