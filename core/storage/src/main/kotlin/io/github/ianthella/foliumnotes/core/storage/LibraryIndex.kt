package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note

/**
 * Query index over the library files (spec 7.4). The files are the source of truth. The index is only a
 * cache for listing and search, and it can always be rebuilt from the files. It never owns data that is not
 * also in a file.
 *
 * [LibraryStore] is the only caller. It calls [markStale] before it changes any file and [markFresh] after
 * a whole operation succeeds. A stale index is rebuilt before it is read again.
 */
@Suppress("TooManyFunctions") // One method per index query; the contract is clearer whole (D41, D48).
public interface LibraryIndex {
    /** True when the index may not match the files and must be rebuilt before it is read. A missing index is stale. */
    public fun isStale(): Boolean

    /** Records that the index may not match the files. Called before any file changes. */
    public fun markStale()

    /** Records that the index matches the files. Called only after a whole operation succeeded. */
    public fun markFresh()

    /** Replaces every row with [folders] and [notes] and marks the index fresh, in one transaction. */
    public fun replaceAll(
        folders: List<Folder>,
        notes: List<Note>,
    )

    /** Ids of every indexed folder. Compared with the folder directories on disk at startup. */
    public fun indexedFolderIds(): Set<NodeId>

    /** Ids of every indexed note. Compared with the note directories on disk at startup. */
    public fun indexedNoteIds(): Set<NodeId>

    /** Inserts or replaces one folder row. */
    public fun putFolder(folder: Folder)

    /** Inserts or replaces one note row. Keeps the stored page count. */
    public fun putNote(note: Note)

    /** Sets the page count of one indexed note. Called after its page index is written (spec 7.4). */
    public fun setPageCount(
        id: NodeId,
        count: Int,
    )

    /** Removes one folder row. Does not touch files. */
    public fun removeFolder(id: NodeId)

    /** Removes one note row. Does not touch files. */
    public fun removeNote(id: NodeId)

    /** The folder with [id], or null when it is not indexed. */
    public fun folder(id: NodeId): Folder?

    /** The note with [id], or null when it is not indexed. */
    public fun note(id: NodeId): Note?

    /** Every folder, ordered by name. */
    public fun allFolders(): List<Folder>

    /** Folders directly inside [parentId], or at the root when it is null. */
    public fun childFolders(parentId: NodeId?): List<Folder>

    /** Notes directly inside [folderId], or at the root when it is null. */
    public fun notesIn(folderId: NodeId?): List<Note>

    /** Folders whose name contains [needle], ignoring case. When [within] is set, only folders below it. */
    public fun searchFolders(
        needle: String,
        within: NodeId?,
    ): List<Folder>

    /** Notes whose title contains [needle], ignoring case. When [within] is set, only notes at or below it. */
    public fun searchNotes(
        needle: String,
        within: NodeId?,
    ): List<Note>
}
