package io.github.goldggs.foliumnotes.core.storage

import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.common.TimeSource
import io.github.goldggs.foliumnotes.core.model.ConflictNames
import io.github.goldggs.foliumnotes.core.model.DeleteSummary
import io.github.goldggs.foliumnotes.core.model.Folder
import io.github.goldggs.foliumnotes.core.model.FolderContents
import io.github.goldggs.foliumnotes.core.model.FolderTree
import io.github.goldggs.foliumnotes.core.model.NameRules
import io.github.goldggs.foliumnotes.core.model.NodeId
import io.github.goldggs.foliumnotes.core.model.Note
import io.github.goldggs.foliumnotes.core.model.NoteKind
import io.github.goldggs.foliumnotes.core.model.SearchResults
import io.github.goldggs.foliumnotes.core.model.SearchScope
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * File-backed library (spec 7.1). The files are the source of truth. This class keeps an in-memory copy
 * of the tree and drops it after every write. It never deletes a file it does not own, and a file it cannot
 * read is skipped, not removed.
 */
@Suppress("TooManyFunctions") // One class owns every library write so the rules stay in one place (see DECISIONS).
public class LibraryStore(
    private val root: File,
    private val time: TimeSource,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private var snapshot: Snapshot? = null

    /** Contents of [folderId], or of the library root when it is null. */
    @Synchronized
    public fun contents(folderId: NodeId?): Outcome<FolderContents> =
        reading { snap ->
            val folder = folderId?.let { snap.folders[it] ?: throw LibraryFailure(FailureReason.NOT_FOUND) }
            FolderContents(
                folder = folder,
                path = FolderTree.path(snap.folders.values, folderId),
                folders = snap.folders.values.filter { it.parentId == folderId },
                notes = snap.notes.values.filter { it.folderId == folderId },
            )
        }

    /** Folders and notes whose titles contain [query], ignoring case. A blank query returns nothing. */
    @Synchronized
    public fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults> =
        reading { snap ->
            val needle = query.trim()
            if (needle.isEmpty()) return@reading SearchResults(emptyList(), emptyList())
            val excluded = (scope as? SearchScope.WithinFolder)?.folderId
            val scopeIds: Set<NodeId>? =
                excluded?.let { id ->
                    if (!snap.folders.containsKey(id)) throw LibraryFailure(FailureReason.NOT_FOUND)
                    FolderTree.subtreeIds(snap.folders.values, id)
                }
            val folderHits =
                snap.folders.values.filter { folder ->
                    folder.name.contains(needle, ignoreCase = true) &&
                        (scopeIds == null || (folder.id in scopeIds && folder.id != excluded))
                }
            val noteHits =
                snap.notes.values.filter { note ->
                    val parent = note.folderId
                    note.title.contains(needle, ignoreCase = true) &&
                        (scopeIds == null || (parent != null && parent in scopeIds))
                }
            SearchResults(folderHits, noteHits)
        }

    /** Every folder in the library, used to pick a move destination. */
    @Synchronized
    public fun allFolders(): Outcome<List<Folder>> = reading { it.folders.values.toList() }

    /** Creates a folder. A name already used in [parentId] gets a number appended. */
    @Synchronized
    public fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder> =
        writing { snap ->
            val clean = validName(name)
            requireFolder(snap, parentId)
            val siblings =
                snap.folders.values
                    .filter { it.parentId == parentId }
                    .map { it.name }
            val now = time.nowMillis()
            val folder = Folder(NodeId(newId()), parentId, ConflictNames.resolve(clean, siblings), now, now)
            persistFolder(folder)
            folder
        }

    /** Renames a folder. A name already used by a sibling is refused, not changed. */
    @Synchronized
    public fun renameFolder(
        id: NodeId,
        name: String,
    ): Outcome<Folder> =
        writing { snap ->
            val clean = validName(name)
            val folder = snap.folders[id] ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val taken =
                snap.folders.values.any {
                    it.parentId == folder.parentId && it.id != id && it.name.equals(clean, ignoreCase = true)
                }
            if (taken) throw LibraryFailure(FailureReason.NAME_TAKEN)
            val updated = folder.copy(name = clean, modified = time.nowMillis())
            persistFolder(updated)
            updated
        }

    /** Moves a folder under [parentId] (null for the library root). Moving a folder into itself is refused. */
    @Synchronized
    public fun moveFolder(
        id: NodeId,
        parentId: NodeId?,
    ): Outcome<Folder> =
        writing { snap ->
            val folder = snap.folders[id] ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            requireFolder(snap, parentId)
            if (FolderTree.isInvalidMove(snap.folders.values, id, parentId)) {
                throw LibraryFailure(FailureReason.INVALID_MOVE)
            }
            val siblings =
                snap.folders.values
                    .filter { it.parentId == parentId && it.id != id }
                    .map { it.name }
            val updated =
                folder.copy(
                    parentId = parentId,
                    name = ConflictNames.resolve(folder.name, siblings),
                    modified = time.nowMillis(),
                )
            persistFolder(updated)
            updated
        }

    /** Counts what [id] would remove. Used by the confirmation dialog before anything is deleted. */
    @Synchronized
    public fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary> = reading { summarize(it, id) }

    /** Deletes a folder, every folder inside it, and every note inside those. */
    @Synchronized
    public fun deleteFolder(id: NodeId): Outcome<DeleteSummary> =
        writing { snap ->
            val summary = summarize(snap, id)
            val ids = FolderTree.subtreeIds(snap.folders.values, id)
            snap.notes.values
                .filter { note -> note.folderId != null && note.folderId in ids }
                .forEach { deleteDirectory(noteDirectory(it.id)) }
            ids.forEach { deleteDirectory(folderDirectory(it)) }
            summary
        }

    /** Creates a handwritten note. A title already used in [folderId] gets a number appended. */
    @Synchronized
    public fun createNote(
        folderId: NodeId?,
        title: String,
    ): Outcome<Note> =
        writing { snap ->
            val clean = validName(title)
            requireFolder(snap, folderId)
            val siblings =
                snap.notes.values
                    .filter { it.folderId == folderId }
                    .map { it.title }
            val now = time.nowMillis()
            val note =
                Note(
                    id = NodeId(newId()),
                    folderId = folderId,
                    title = ConflictNames.resolve(clean, siblings),
                    kind = NoteKind.HANDWRITTEN,
                    created = now,
                    modified = now,
                )
            persistNote(note)
            note
        }

    /** Renames a note. A title already used in the same folder is refused, not changed. */
    @Synchronized
    public fun renameNote(
        id: NodeId,
        title: String,
    ): Outcome<Note> =
        writing { snap ->
            val clean = validName(title)
            val note = snap.notes[id] ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val taken =
                snap.notes.values.any {
                    it.folderId == note.folderId && it.id != id && it.title.equals(clean, ignoreCase = true)
                }
            if (taken) throw LibraryFailure(FailureReason.NAME_TAKEN)
            val updated = note.copy(title = clean, modified = time.nowMillis())
            persistNote(updated)
            updated
        }

    /** Moves a note into [folderId] (null for the library root). */
    @Synchronized
    public fun moveNote(
        id: NodeId,
        folderId: NodeId?,
    ): Outcome<Note> =
        writing { snap ->
            val note = snap.notes[id] ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            requireFolder(snap, folderId)
            val siblings =
                snap.notes.values
                    .filter { it.folderId == folderId && it.id != id }
                    .map { it.title }
            val updated =
                note.copy(
                    folderId = folderId,
                    title = ConflictNames.resolve(note.title, siblings),
                    modified = time.nowMillis(),
                )
            persistNote(updated)
            updated
        }

    /** Copies a note and its files into a new note next to the original. */
    @Synchronized
    public fun duplicateNote(id: NodeId): Outcome<Note> =
        writing { snap ->
            val source = snap.notes[id] ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val copyId = NodeId(newId())
            noteDirectory(id).copyRecursively(noteDirectory(copyId), overwrite = false)
            val base = source.title.take(NameRules.MAX_LENGTH - COPY_SUFFIX.length)
            val siblings =
                snap.notes.values
                    .filter { it.folderId == source.folderId }
                    .map { it.title }
            val now = time.nowMillis()
            val copy =
                source.copy(
                    id = copyId,
                    title = ConflictNames.resolve(base + COPY_SUFFIX, siblings),
                    created = now,
                    modified = now,
                )
            persistNote(copy)
            copy
        }

    /** Deletes a note and its files. */
    @Synchronized
    public fun deleteNote(id: NodeId): Outcome<Unit> =
        writing { snap ->
            if (!snap.notes.containsKey(id)) throw LibraryFailure(FailureReason.NOT_FOUND)
            deleteDirectory(noteDirectory(id))
        }

    private fun summarize(
        snap: Snapshot,
        id: NodeId,
    ): DeleteSummary {
        if (!snap.folders.containsKey(id)) throw LibraryFailure(FailureReason.NOT_FOUND)
        val ids = FolderTree.subtreeIds(snap.folders.values, id)
        val notes = snap.notes.values.count { note -> note.folderId != null && note.folderId in ids }
        return DeleteSummary(subfolderCount = ids.size - 1, noteCount = notes)
    }

    private fun <T> reading(block: (Snapshot) -> T): Outcome<T> = guarded { block(load()) }

    private fun <T> writing(block: (Snapshot) -> T): Outcome<T> =
        try {
            guarded { block(load()) }
        } finally {
            snapshot = null
        }

    private fun load(): Snapshot {
        snapshot?.let { return it }
        openFormat()
        val folders = readItems(File(root, FOLDERS_DIR), FOLDER_FILE, ::decodeFolder).associateBy { it.id }
        val notes = readItems(File(root, NOTES_DIR), NOTE_FILE, ::decodeNote).associateBy { it.id }
        return Snapshot(folders, notes).also { snapshot = it }
    }

    private fun openFormat() {
        val formatFile = File(root, FORMAT_FILE)
        if (!formatFile.isFile) {
            File(root, FOLDERS_DIR).mkdirs()
            File(root, NOTES_DIR).mkdirs()
            writeAtomically(formatFile, encodeFormat())
            return
        }
        val version = decodeFormatVersion(formatFile.readText(Charsets.UTF_8))
        if (version > LIBRARY_FORMAT_VERSION) throw LibraryFailure(FailureReason.UNSUPPORTED_VERSION)
    }

    private fun <T> readItems(
        dir: File,
        fileName: String,
        decode: (String) -> T,
    ): List<T> =
        dir
            .listFiles()
            .orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { child ->
                val file = File(child, fileName)
                if (file.isFile) runCatching { decode(file.readText(Charsets.UTF_8)) }.getOrNull() else null
            }

    private fun persistFolder(folder: Folder) =
        writeAtomically(File(folderDirectory(folder.id), FOLDER_FILE), encodeFolder(folder))

    private fun persistNote(note: Note) = writeAtomically(File(noteDirectory(note.id), NOTE_FILE), encodeNote(note))

    private fun folderDirectory(id: NodeId): File = File(root, "$FOLDERS_DIR/${id.value}")

    private fun noteDirectory(id: NodeId): File = File(root, "$NOTES_DIR/${id.value}")

    private fun deleteDirectory(dir: File) {
        if (dir.exists() && !dir.deleteRecursively()) throw IOException("Could not delete directory")
    }

    private fun requireFolder(
        snap: Snapshot,
        id: NodeId?,
    ) {
        if (id != null && !snap.folders.containsKey(id)) throw LibraryFailure(FailureReason.NOT_FOUND)
    }

    private fun validName(name: String): String {
        if (NameRules.problemWith(name) != null) throw LibraryFailure(FailureReason.INVALID_NAME)
        return NameRules.normalize(name)
    }

    private companion object {
        const val FORMAT_FILE = "format.json"
        const val FOLDERS_DIR = "folders"
        const val NOTES_DIR = "notes"
        const val FOLDER_FILE = "folder.json"
        const val NOTE_FILE = "note.json"
        const val COPY_SUFFIX = " (copy)"
    }
}

/** In-memory copy of the library tree. */
private class Snapshot(
    val folders: Map<NodeId, Folder>,
    val notes: Map<NodeId, Note>,
)

/** Raised inside the store to stop an operation with a known reason. Converted to Outcome.Failure. */
private class LibraryFailure(
    val reason: FailureReason,
) : RuntimeException(reason.name)

@Suppress("SwallowedException") // Raw exception text is never shown to users (spec 11); only the category is kept.
private inline fun <T> guarded(block: () -> T): Outcome<T> =
    try {
        Outcome.Success(block())
    } catch (failure: LibraryFailure) {
        Outcome.Failure(failure.reason)
    } catch (error: IOException) {
        Outcome.Failure(if (isOutOfSpace(error)) FailureReason.NO_SPACE else FailureReason.UNKNOWN)
    } catch (error: SecurityException) {
        Outcome.Failure(FailureReason.DENIED)
    } catch (error: IllegalArgumentException) {
        Outcome.Failure(FailureReason.UNREADABLE)
    }

private fun isOutOfSpace(error: IOException): Boolean =
    error.message?.contains("No space left", ignoreCase = true) == true
