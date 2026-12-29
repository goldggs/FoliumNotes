package io.github.goldggs.foliumnotes

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.FileLibraryRepository
import io.github.goldggs.foliumnotes.core.ink.InkPoint
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.model.NoteKind
import io.github.goldggs.foliumnotes.core.pdf.PdfPageRenderer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * PDF import through the repository, on the device. Each test has its own library folder and index database.
 */
class PdfImportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testId = UUID.randomUUID().toString().take(8)
    private val root = File(context.cacheDir, "pdf-import-$testId")
    private val dbName = "pdf-import-$testId.db"
    private val repository = FileLibraryRepository(context, root, dbName)
    private val notesFolder = File(root, "notes")

    @After
    fun tearDown() {
        root.deleteRecursively()
        context.deleteDatabase(dbName)
    }

    private fun uriOf(name: String): Uri =
        Uri.fromFile(copyFixture(context, name, File(context.cacheDir, "src-$testId")))

    private fun noteFolderCount(): Int = notesFolder.list().orEmpty().size

    @Test
    fun aCorruptFileIsRefusedAndLeavesNoNoteBehind() =
        runBlocking {
            val result = repository.importPdf(null, uriOf("corrupt.pdf"))
            assertThat(result).isInstanceOf(Outcome.Failure::class.java)
            assertThat((result as Outcome.Failure).reason).isEqualTo(FailureReason.PDF_UNREADABLE)
            assertThat(noteFolderCount()).isEqualTo(0)
        }

    @Test
    fun aPasswordProtectedFileIsRefusedAndLeavesNoNoteBehind() =
        runBlocking {
            val result = repository.importPdf(null, uriOf("password.pdf"))
            assertThat((result as Outcome.Failure).reason).isEqualTo(FailureReason.PDF_PASSWORD)
            assertThat(noteFolderCount()).isEqualTo(0)
        }

    @Test
    fun aValidPdfBecomesAPdfNoteWithOnePagePerPdfPageAndTheOriginalCopyIsExact() =
        runBlocking {
            val note = (repository.importPdf(null, uriOf("pages200.pdf")) as Outcome.Success).value
            assertThat(note.kind).isEqualTo(NoteKind.PDF)
            assertThat((repository.pageCount(note.id) as Outcome.Success).value).isEqualTo(200)
            val copy = File(notesFolder, "${note.id.value}/pdf/source.pdf")
            assertThat(copy.readBytes()).isEqualTo(fixtureBytes(context, "pages200.pdf"))
        }

    @Test
    fun aPdfPageRendersAtTheBoxSize() =
        runBlocking {
            val note = (repository.importPdf(null, uriOf("pages200.pdf")) as Outcome.Success).value
            val bitmap = (repository.renderPdfPage(note.id, 200) as Outcome.Success).value
            assertThat(bitmap.width).isEqualTo(PdfPageRenderer.BOX_WIDTH_PX)
            assertThat(bitmap.height).isEqualTo(PdfPageRenderer.BOX_HEIGHT_PX)
            repository.releasePdf(note.id)
        }

    @Test
    fun inkOnAPdfPageSurvivesARestartAndTheOriginalPdfIsNotChanged() =
        runBlocking {
            val note = (repository.importPdf(null, uriOf("pages200.pdf")) as Outcome.Success).value
            val stroke =
                InkStroke(
                    penId = 1,
                    colorArgb = 0xFF1B1B1B.toInt(),
                    width = 3f,
                    points = listOf(InkPoint(100f, 200f, 0.5f, 0L), InkPoint(300f, 220f, 0.5f, 40L)),
                )
            assertThat(repository.saveInk(note.id, 3, listOf(stroke))).isEqualTo(Outcome.Success(Unit))

            // A second repository over the same files and index stands in for a restarted process.
            val restarted = FileLibraryRepository(context, root, dbName)
            val page = (restarted.loadPage(note.id, 3) as Outcome.Success).value
            assertThat(page.strokes).containsExactly(stroke)
            val copy = File(notesFolder, "${note.id.value}/pdf/source.pdf")
            assertThat(copy.readBytes()).isEqualTo(fixtureBytes(context, "pages200.pdf"))
        }
}
