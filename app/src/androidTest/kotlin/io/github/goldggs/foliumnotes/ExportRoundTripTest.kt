package io.github.goldggs.foliumnotes

import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.EntryPointAccessors
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.storage.RestoreResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * Exports a PDF note to a PDF file and a whole-library backup, deletes the note, restores the backup, and checks
 * that the restored PDF is the same file as the original, byte for byte. The export runs through the app's own
 * repository.
 */
class ExportRoundTripTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository: LibraryRepository =
        EntryPointAccessors
            .fromApplication(context.applicationContext, LibraryTestAccess::class.java)
            .libraryRepository()
    private val workDir = File(context.cacheDir, "export-${UUID.randomUUID().toString().take(8)}")

    @After
    fun tearDown() {
        workDir.deleteRecursively()
    }

    @Test
    fun aPdfNoteExportsAndABackupRestoresItsPdfByteForByte() =
        runBlocking {
            workDir.mkdirs()
            val fixture = copyFixture("pages200.pdf", File(workDir, "input"))
            val imported = (repository.importPdf(null, Uri.fromFile(fixture)) as Outcome.Success).value
            val originalPdf = libraryFile("notes/${imported.id.value}/pdf/source.pdf").readBytes()
            assertThat(originalPdf).isEqualTo(fixture.readBytes())

            val pdfOut = File(workDir, "exported.pdf")
            val exported = repository.exportPdf(imported.id, Uri.fromFile(pdfOut))
            assertThat(exported).isInstanceOf(Outcome.Success::class.java)
            assertThat(pdfOut.readBytes().copyOf(5).decodeToString()).isEqualTo("%PDF-")
            assertThat(pageCount(pdfOut)).isEqualTo(PAGE_COUNT)

            val backup = File(workDir, "library.fnbackup")
            assertThat(repository.exportBackup(null, Uri.fromFile(backup), "test"))
                .isInstanceOf(Outcome.Success::class.java)
            assertThat(repository.deleteNote(imported.id)).isInstanceOf(Outcome.Success::class.java)

            val restored = repository.restoreBackup(Uri.fromFile(backup), null)
            assertThat(restored).isInstanceOf(RestoreResult.Restored::class.java)
            val folder = (restored as RestoreResult.Restored).folder
            val contents = (repository.contents(folder) as Outcome.Success).value
            val copy = contents.notes.single { it.title == imported.title }
            assertThat(copy.id).isNotEqualTo(imported.id)

            val restoredPdf = libraryFile("notes/${copy.id.value}/pdf/source.pdf").readBytes()
            assertThat(restoredPdf).isEqualTo(originalPdf)
        }

    private fun libraryFile(path: String): File = File(context.filesDir, "library/$path")

    private fun pageCount(file: File): Int =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { it.pageCount }
        }

    private companion object {
        const val PAGE_COUNT = 200
    }
}
