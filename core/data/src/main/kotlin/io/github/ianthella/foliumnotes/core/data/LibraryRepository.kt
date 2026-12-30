package io.github.ianthella.foliumnotes.core.data
import android.net.Uri
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderContents
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.SearchResults
import io.github.ianthella.foliumnotes.core.model.SearchScope
import io.github.ianthella.foliumnotes.core.storage.RestoreResult

/**
 * The library as the UI sees it. Files are the source of truth; implementations must never
 * delete a file they do not own. Every call returns an [Outcome]; no exception leaves this layer.
 */
@Suppress("TooManyFunctions") // One method per library operation (spec 7.1); splitting would hide the contract (D41).
public interface LibraryRepository {
    /** Contents of [folderId], or of the library root when it is null. */
    public suspend fun contents(folderId: NodeId?): Outcome<FolderContents>

    /** Folders and notes whose titles contain [query], limited to [scope]. */
    public suspend fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults>

    /** Every folder in the library, for choosing a move destination. */
    public suspend fun allFolders(): Outcome<List<Folder>>

    /** Creates a folder. A name already used by a sibling gets a number appended. */
    public suspend fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder>

    /** Renames a folder. A name used by a sibling is refused. */
    public suspend fun renameFolder(
        id: NodeId,
        name: String,
    ): Outcome<Folder>

    /** Moves a folder under [parentId], or to the root when it is null. */
    public suspend fun moveFolder(
        id: NodeId,
        parentId: NodeId?,
    ): Outcome<Folder>

    /** Counts what deleting the folder would remove, for the confirmation dialog. */
    public suspend fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary>

    /** Deletes a folder with everything inside it. */
    public suspend fun deleteFolder(id: NodeId): Outcome<DeleteSummary>

    /**
     * Imports the PDF at [source] as a new PDF note in [folderId], or at the root when it is null. The file is copied
     * into the app's storage; the original is not read again. Fails with PDF_PASSWORD or PDF_UNREADABLE when the
     * file cannot be used. Nothing is left behind after a failure.
     */
    public suspend fun importPdf(
        folderId: NodeId?,
        source: Uri,
    ): Outcome<Note>

    /** Creates a handwritten note in [folderId], or at the root when it is null. */
    public suspend fun createNote(
        folderId: NodeId?,
        title: String,
    ): Outcome<Note>

    /** Renames a note. A title used in the same folder is refused. */
    public suspend fun renameNote(
        id: NodeId,
        title: String,
    ): Outcome<Note>

    /** Moves a note into [folderId], or to the root when it is null. */
    public suspend fun moveNote(
        id: NodeId,
        folderId: NodeId?,
    ): Outcome<Note>

    /** Copies a note and its files next to the original. */
    public suspend fun duplicateNote(id: NodeId): Outcome<Note>

    /** Deletes a note and its files. */
    public suspend fun deleteNote(id: NodeId): Outcome<Unit>

    /** One note, for opening it. */
    public suspend fun note(id: NodeId): Outcome<Note>

    /** Writes the subtree below [folderId] (null for the whole library) as a `.fnbackup` to [destination]. */
    public suspend fun exportBackup(
        folderId: NodeId?,
        destination: Uri,
        appVersion: String,
    ): Outcome<Unit>

    /** Writes note [noteId] to [destination] as a PDF: its pages with the ink on top. */
    public suspend fun exportPdf(
        noteId: NodeId,
        destination: Uri,
    ): Outcome<Unit>

    /** Writes one PNG per page of note [noteId] into the folder [folder] (a tree URI). Returns the file count. */
    public suspend fun exportPng(
        noteId: NodeId,
        folder: Uri,
    ): Outcome<Int>

    /** Checks the `.fnbackup` at [source] and restores it as a new folder inside [parentId]. */
    public suspend fun restoreBackup(
        source: Uri,
        parentId: NodeId?,
    ): RestoreResult
}
