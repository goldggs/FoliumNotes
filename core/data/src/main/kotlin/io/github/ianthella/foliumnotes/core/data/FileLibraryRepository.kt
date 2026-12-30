package io.github.ianthella.foliumnotes.core.data
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.ianthella.foliumnotes.core.backup.BackupReader
import io.github.ianthella.foliumnotes.core.backup.BackupResult
import io.github.ianthella.foliumnotes.core.backup.BackupWriter
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.common.SystemTimeSource
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderContents
import io.github.ianthella.foliumnotes.core.model.NameRules
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import io.github.ianthella.foliumnotes.core.model.SearchResults
import io.github.ianthella.foliumnotes.core.model.SearchScope
import io.github.ianthella.foliumnotes.core.pdf.PdfCopyResult
import io.github.ianthella.foliumnotes.core.pdf.PdfPageRenderer
import io.github.ianthella.foliumnotes.core.pdf.PdfProbeResult
import io.github.ianthella.foliumnotes.core.pdf.copyPdfAtomically
import io.github.ianthella.foliumnotes.core.pdf.probePdf
import io.github.ianthella.foliumnotes.core.storage.LibraryStore
import io.github.ianthella.foliumnotes.core.storage.RestoreResult
import io.github.ianthella.foliumnotes.core.storage.PageStore
import io.github.ianthella.foliumnotes.core.storage.RoomLibraryIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Library backed by the app's private files directory, with a Room index beside it (spec 7.4). All file and
 * index work runs on the IO dispatcher.
 *
 * Production code gets one shared instance from Hilt, so the index database is opened once per process.
 */
@Suppress("TooManyFunctions") // One pass-through per repository method (D41).
@Singleton
public class FileLibraryRepository private constructor(
    private val store: LibraryStore,
    private val pages: PageStore,
    private val pdfRenderer: PdfPageRenderer,
    private val resolver: ContentResolver,
) : LibraryRepository,
    PageRepository {
    /** Production constructor: the library under the app's files folder, indexed in the app's databases folder. */
    @Inject
    public constructor(
        @ApplicationContext context: Context,
    ) : this(productionParts(context), context.contentResolver)

    private constructor(
        parts: Parts,
        resolver: ContentResolver,
    ) : this(parts.store, parts.pages, PdfPageRenderer(), resolver)

    /**
     * Test seam: a repository over an explicit library folder and index database. Tests use this so that each
     * test owns its data. Production code uses the Hilt constructor.
     */
    public constructor(
        context: Context,
        root: File,
        indexDatabaseName: String,
    ) : this(partsFor(root, RoomLibraryIndex(context, indexDatabaseName)), context.contentResolver)

    override suspend fun importPdf(
        folderId: NodeId?,
        source: Uri,
    ): Outcome<Note> = withContext(Dispatchers.IO) { importPdfNow(folderId, source) }

    override suspend fun renderPdfPage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Bitmap> =
        withContext(Dispatchers.IO) {
            when (val file = store.pdfFile(noteId)) {
                is Outcome.Success ->
                    pdfRenderer.render(file.value, number)?.let { Outcome.Success(it) }
                        ?: Outcome.Failure(FailureReason.UNREADABLE)
                is Outcome.Failure -> Outcome.Failure(file.reason)
                Outcome.Loading -> Outcome.Failure(FailureReason.UNKNOWN)
            }
        }

    override suspend fun releasePdf(noteId: NodeId) {
        withContext(Dispatchers.IO) {
            val file = store.pdfFile(noteId)
            if (file is Outcome.Success) pdfRenderer.release(file.value)
        }
    }

    /**
     * Creates the note, copies the PDF into it, checks it, and writes one blank page file per PDF page. A failure
     * at any step deletes the note, so no half-made note is left in the library.
     */
    private fun importPdfNow(
        folderId: NodeId?,
        source: Uri,
    ): Outcome<Note> {
        val created = store.createNote(folderId, titleOf(source), NoteKind.PDF)
        val note = (created as? Outcome.Success)?.value ?: return failureOf(created)
        val paged =
            when (val count = copyAndCount(note.id, source)) {
                is Outcome.Success -> pages.createPdfPages(note.id, count.value)
                else -> count
            }
        if (paged is Outcome.Success) return Outcome.Success(note)
        store.deleteNote(note.id)
        return failureOf(paged)
    }

    private fun copyAndCount(
        id: NodeId,
        source: Uri,
    ): Outcome<Int> {
        val found = store.pdfFile(id)
        if (found !is Outcome.Success) return failureOf(found)
        val copied = openSource(source)?.let { copyPdfAtomically(it, found.value) }
        if (copied !is PdfCopyResult.Copied) return Outcome.Failure(FailureReason.UNREADABLE)
        return when (val probe = probePdf(found.value)) {
            is PdfProbeResult.Ready -> Outcome.Success(probe.pageCount)
            is PdfProbeResult.PasswordProtected -> Outcome.Failure(FailureReason.PDF_PASSWORD)
            is PdfProbeResult.Unreadable -> Outcome.Failure(FailureReason.PDF_UNREADABLE)
        }
    }

    @Suppress("SwallowedException") // The provider's message is never shown; the caller reports UNREADABLE (spec 11).
    private fun openSource(source: Uri): InputStream? =
        try {
            resolver.openInputStream(source)
        } catch (error: IOException) {
            null
        } catch (error: SecurityException) {
            null
        }

    /** The file name without ".pdf", or a plain default when the name cannot be used as a note title. */
    @Suppress("SwallowedException") // A provider that refuses the name query leaves the default title (spec 11).
    /** The display name the provider gives [source], or null when it gives none (a `file://` URI, for example). */
    private fun displayNameOf(source: Uri): String? =
        try {
            resolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (error: SecurityException) {
            null
        }

    private fun titleOf(source: Uri): String {
        val name = displayNameOf(source)
        val base =
            name
                .orEmpty()
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
                .trim()
        return if (base.isEmpty() || NameRules.problemWith(base) != null) DEFAULT_PDF_TITLE else base
    }

    private fun <T> failureOf(outcome: Outcome<*>): Outcome<T> =
        Outcome.Failure(if (outcome is Outcome.Failure) outcome.reason else FailureReason.UNKNOWN)

    override suspend fun pageCount(noteId: NodeId): Outcome<Int> = onIo { pages.pageCount(noteId) }

    override suspend fun loadPage(
        noteId: NodeId,
        number: Int,
    ): Outcome<InkPage> = onIo { pages.loadPage(noteId, number) }

    override suspend fun deletePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int> = onIo { pages.deletePage(noteId, number) }

    override suspend fun duplicatePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int> = onIo { pages.duplicatePage(noteId, number) }

    override suspend fun movePage(
        noteId: NodeId,
        from: Int,
        to: Int,
    ): Outcome<Unit> = onIo { pages.movePage(noteId, from, to) }

    override suspend fun addPage(
        noteId: NodeId,
        template: PageTemplate,
    ): Outcome<Int> = onIo { pages.addPage(noteId, template) }

    override suspend fun saveInk(
        noteId: NodeId,
        number: Int,
        strokes: List<InkStroke>,
    ): Outcome<Unit> = onIo { pages.saveInk(noteId, number, strokes) }

    override suspend fun contents(folderId: NodeId?): Outcome<FolderContents> = onIo { store.contents(folderId) }

    override suspend fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults> = onIo { store.search(query, scope) }

    override suspend fun allFolders(): Outcome<List<Folder>> = onIo { store.allFolders() }

    override suspend fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder> = onIo { store.createFolder(parentId, name) }

    override suspend fun renameFolder(
        id: NodeId,
        name: String,
    ): Outcome<Folder> = onIo { store.renameFolder(id, name) }

    override suspend fun moveFolder(
        id: NodeId,
        parentId: NodeId?,
    ): Outcome<Folder> = onIo { store.moveFolder(id, parentId) }

    override suspend fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary> =
        onIo { store.describeFolderDeletion(id) }

    override suspend fun deleteFolder(id: NodeId): Outcome<DeleteSummary> = onIo { store.deleteFolder(id) }

    override suspend fun createNote(
        folderId: NodeId?,
        title: String,
    ): Outcome<Note> = onIo { store.createNote(folderId, title) }

    override suspend fun renameNote(
        id: NodeId,
        title: String,
    ): Outcome<Note> = onIo { store.renameNote(id, title) }

    override suspend fun moveNote(
        id: NodeId,
        folderId: NodeId?,
    ): Outcome<Note> = onIo { store.moveNote(id, folderId) }

    override suspend fun duplicateNote(id: NodeId): Outcome<Note> = onIo { store.duplicateNote(id) }

    override suspend fun deleteNote(id: NodeId): Outcome<Unit> = onIo { store.deleteNote(id) }

    override suspend fun exportBackup(
        folderId: NodeId?,
        destination: Uri,
        appVersion: String,
    ): Outcome<Unit> = withContext(Dispatchers.IO) { exportBackupNow(folderId, destination, appVersion) }

    override suspend fun restoreBackup(
        source: Uri,
        parentId: NodeId?,
    ): RestoreResult = withContext(Dispatchers.IO) { restoreBackupNow(source, parentId) }

    private fun exportBackupNow(
        folderId: NodeId?,
        destination: Uri,
        appVersion: String,
    ): Outcome<Unit> =
        when (val files = store.exportFiles(folderId)) {
            is Outcome.Success -> writeArchive(files.value, destination, appVersion)
            is Outcome.Failure -> Outcome.Failure(files.reason)
            Outcome.Loading -> Outcome.Failure(FailureReason.UNKNOWN)
        }

    /** Writes the archive. Raw exception text is never shown to users (spec 11); only the category is kept. */
    @Suppress("SwallowedException") // The category below is the only detail the app keeps.
    private fun writeArchive(
        files: Map<String, ByteArray>,
        destination: Uri,
        appVersion: String,
    ): Outcome<Unit> =
        try {
            val out = resolver.openOutputStream(destination, "wt")
            if (out == null) {
                Outcome.Failure(FailureReason.DENIED)
            } else {
                out.use { BackupWriter.write(files, appVersion, Instant.now().toString(), it) }
                Outcome.Success(Unit)
            }
        } catch (error: IOException) {
            Outcome.Failure(FailureReason.UNKNOWN)
        }

    private fun restoreBackupNow(
        source: Uri,
        parentId: NodeId?,
    ): RestoreResult {
        val input = resolver.openInputStream(source) ?: return RestoreResult.Failed(FailureReason.DENIED)
        return input.use { stream ->
            when (val result = BackupReader.read(stream)) {
                is BackupResult.Invalid -> RestoreResult.Refused(result.problem)
                is BackupResult.Valid -> store.restoreBackup(result.files, backupName(source), parentId)
            }
        }
    }

    override suspend fun exportPdf(
        noteId: NodeId,
        destination: Uri,
    ): Outcome<Unit> =
        exporting {
            val builder = PdfBuilder()
            forEachExportPage(noteId) { builder.add(it) }
            val out = resolver.openOutputStream(destination, "wt") ?: throw ExportFailure(FailureReason.DENIED)
            out.use { builder.writeTo(it) }
        }

    override suspend fun exportPng(
        noteId: NodeId,
        folder: Uri,
    ): Outcome<Int> =
        exporting {
            val title = fileSafeTitle(store.note(noteId).orThrow().title)
            val treeId = DocumentsContract.getTreeDocumentId(folder)
            val parent = DocumentsContract.buildDocumentUriUsingTree(folder, treeId)
            var written = 0
            forEachExportPage(noteId) { page ->
                writePngPage(page, pngFileName(title, written + 1)) { name -> createPngFile(parent, name) }
                written++
            }
            written
        }

    /** Creates a PNG file named [name] in the folder [parent] and opens it for writing. */
    private fun createPngFile(
        parent: Uri,
        name: String,
    ): OutputStream {
        val target =
            DocumentsContract.createDocument(resolver, parent, "image/png", name)
                ?: throw ExportFailure(FailureReason.UNKNOWN)
        return resolver.openOutputStream(target) ?: throw ExportFailure(FailureReason.DENIED)
    }

    /** Visits every page of [noteId] in order. Throws [ExportFailure] on the first page that cannot be read. */
    private suspend fun forEachExportPage(
        noteId: NodeId,
        action: (ExportedPage) -> Unit,
    ) {
        val count = pageCount(noteId).orThrow()
        val isPdf = store.note(noteId).orThrow().kind == NoteKind.PDF
        for (number in 1..count) {
            val ink = loadPage(noteId, number).orThrow()
            val background = if (isPdf) renderPdfPage(noteId, number).orThrow() else null
            action(ExportedPage(background, ink))
        }
    }

    /** Runs an export. A page or file failure becomes the matching [Outcome.Failure]; nothing else is caught. */
    private suspend fun <T> exporting(block: suspend () -> T): Outcome<T> =
        try {
            withContext(Dispatchers.IO) { Outcome.Success(block()) }
        } catch (failure: ExportFailure) {
            Outcome.Failure(failure.reason)
        } catch (error: IOException) {
            Outcome.Failure(if (isNoSpace(error)) FailureReason.NO_SPACE else FailureReason.UNKNOWN)
        }

    /**
     * The name of the folder a backup is restored into: its file name without `.fnbackup`. A file with no usable name
     * is called "Restored backup".
     */
    private fun backupName(source: Uri): String {
        val fileName = displayNameOf(source) ?: source.lastPathSegment.orEmpty().substringAfterLast('/')
        val name = fileName.removeSuffix(".fnbackup").trim()
        return if (name.isEmpty() || NameRules.problemWith(name) != null) "Restored backup" else name
    }

    override suspend fun note(id: NodeId): Outcome<Note> = onIo { store.note(id) }

    private suspend fun <T> onIo(block: () -> Outcome<T>): Outcome<T> = withContext(Dispatchers.IO) { block() }

    private companion object {
        const val LIBRARY_DIR = "library"
        const val DEFAULT_PDF_TITLE = "Imported PDF"

        /** One index shared by the library and the pages, so the index database is opened once. */
        fun productionParts(context: Context): Parts =
            partsFor(File(context.filesDir, LIBRARY_DIR), RoomLibraryIndex(context))

        fun partsFor(
            root: File,
            index: RoomLibraryIndex,
        ): Parts =
            Parts(
                store = LibraryStore(root = root, time = SystemTimeSource, index = index),
                pages = PageStore(root, index),
            )
    }
}

/** The store and page store of one library, built over one shared index. */
private class Parts(
    val store: LibraryStore,
    val pages: PageStore,
)

/** A failure inside an export, carried up to [FileLibraryRepository.exporting] and turned into an outcome. */
private class ExportFailure(
    val reason: FailureReason,
) : RuntimeException(reason.name)

private fun <T> Outcome<T>.orThrow(): T =
    when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> throw ExportFailure(reason)
        Outcome.Loading -> throw ExportFailure(FailureReason.UNKNOWN)
    }

/** A note title that is safe as a file name. */
private fun fileSafeTitle(title: String): String =
    title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(MAX_TITLE_CHARS).ifEmpty { "note" }

private fun isNoSpace(error: IOException): Boolean =
    error.message?.contains("No space left", ignoreCase = true) == true

private const val MAX_TITLE_CHARS = 60
