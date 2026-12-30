package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.backup.ImportPlan
import io.github.ianthella.foliumnotes.core.backup.LibraryExport
import io.github.ianthella.foliumnotes.core.backup.LibraryImport
import io.github.ianthella.foliumnotes.core.common.TimeSource
import io.github.ianthella.foliumnotes.core.model.ConflictNames
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderContents
import io.github.ianthella.foliumnotes.core.model.FolderTree
import io.github.ianthella.foliumnotes.core.model.NameRules
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import io.github.ianthella.foliumnotes.core.model.SearchResults
import io.github.ianthella.foliumnotes.core.model.SearchScope
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * File-backed library (spec 7.1). The files are the source of truth. Reads and validation go through
 * [index] (spec 7.4), which is checked against the folders on disk before first use and rebuilt from the
 * files whenever it is stale or does not match. A file this class cannot read is skipped, never removed.
 */
@Suppress("TooManyFunctions") // One class owns every library write so the rules stay in one place (see DECISIONS).
public class LibraryStore(
    private val root: File,
    private val time: TimeSource,
    private val index: LibraryIndex,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** True once this instance has checked the index against the folders on disk. */
    private var verified = false

    /** True once this operation has marked the index stale. Avoids one database write per file. */
    private var stalePending = false

    /** Contents of [folderId], or of the library root when it is null. */
    @Synchronized
    public fun contents(folderId: NodeId?): Outcome<FolderContents> =
        reading {
            val folder = folderId?.let { index.folder(it) ?: throw LibraryFailure(FailureReason.NOT_FOUND) }
            FolderContents(
                folder = folder,
                path = FolderTree.path(index.allFolders(), folderId),
                folders = index.childFolders(folderId),
                notes = index.notesIn(folderId),
            )
        }

    /** One note, for opening it. */
    @Synchronized
    public fun note(id: NodeId): Outcome<Note> =
        reading { index.note(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND) }

    /** Folders and notes whose titles contain [query], ignoring case. A blank query returns nothing. */
    @Synchronized
    public fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults> =
        reading {
            val needle = query.trim()
            if (needle.isEmpty()) return@reading SearchResults(emptyList(), emptyList())
            val within = (scope as? SearchScope.WithinFolder)?.folderId
            if (within != null && index.folder(within) == null) throw LibraryFailure(FailureReason.NOT_FOUND)
            SearchResults(index.searchFolders(needle, within), index.searchNotes(needle, within))
        }

    /** Every folder in the library, used to pick a move destination. */
    @Synchronized
    public fun allFolders(): Outcome<List<Folder>> = reading { index.allFolders() }

    /** Creates a folder. A name already used in [parentId] gets a number appended. */
    @Synchronized
    public fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder> =
        writing {
            val clean = validName(name)
            requireFolder(parentId)
            val siblings = index.childFolders(parentId).map { it.name }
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
        writing {
            val clean = validName(name)
            val folder = index.folder(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val taken =
                index.childFolders(folder.parentId).any {
                    it.id != id && it.name.equals(clean, ignoreCase = true)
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
        writing {
            val folder = index.folder(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            requireFolder(parentId)
            if (FolderTree.isInvalidMove(index.allFolders(), id, parentId)) {
                throw LibraryFailure(FailureReason.INVALID_MOVE)
            }
            val siblings = index.childFolders(parentId).filter { it.id != id }.map { it.name }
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
    public fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary> = reading { summarize(id) }

    /** Deletes a folder, every folder inside it, and every note inside those. */
    @Synchronized
    public fun deleteFolder(id: NodeId): Outcome<DeleteSummary> =
        writing {
            val summary = summarize(id)
            val ids = FolderTree.subtreeIds(index.allFolders(), id)
            val notes = ids.flatMap { index.notesIn(it) }
            notes.forEach { note ->
                deleteDirectory(noteDirectory(note.id))
                index.removeNote(note.id)
            }
            ids.forEach { folderId ->
                deleteDirectory(folderDirectory(folderId))
                index.removeFolder(folderId)
            }
            summary
        }

    /** Creates a note. A title already used in [folderId] gets a number appended. */
    @Synchronized
    public fun createNote(
        folderId: NodeId?,
        title: String,
        kind: NoteKind = NoteKind.HANDWRITTEN,
    ): Outcome<Note> =
        writing {
            val clean = validName(title)
            requireFolder(folderId)
            val siblings = index.notesIn(folderId).map { it.title }
            val now = time.nowMillis()
            val note =
                Note(
                    id = NodeId(newId()),
                    folderId = folderId,
                    title = ConflictNames.resolve(clean, siblings),
                    kind = kind,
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
        writing {
            val clean = validName(title)
            val note = index.note(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val taken =
                index.notesIn(note.folderId).any {
                    it.id != id && it.title.equals(clean, ignoreCase = true)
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
        writing {
            val note = index.note(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            requireFolder(folderId)
            val siblings = index.notesIn(folderId).filter { it.id != id }.map { it.title }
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
        writing {
            val source = index.note(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            val copyId = NodeId(newId())
            markBeforeChange()
            noteDirectory(id).copyRecursively(noteDirectory(copyId), overwrite = false)
            val base = source.title.take(NameRules.MAX_LENGTH - COPY_SUFFIX.length)
            val siblings = index.notesIn(source.folderId).map { it.title }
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

    /**
     * The file that holds the PDF of a PDF note, in the note's own folder. The folder is created if it is missing.
     * The file may not exist yet. Fails with NOT_FOUND for a note that is not a PDF note.
     */
    @Synchronized
    public fun pdfFile(id: NodeId): Outcome<File> =
        reading {
            val note = index.note(id) ?: throw LibraryFailure(FailureReason.NOT_FOUND)
            if (note.kind != NoteKind.PDF) throw LibraryFailure(FailureReason.NOT_FOUND)
            File(noteDirectory(id), PDF_FILE).also { it.parentFile?.mkdirs() }
        }

    /** Deletes a note and its files. */
    @Synchronized
    public fun deleteNote(id: NodeId): Outcome<Unit> =
        writing {
            if (index.note(id) == null) throw LibraryFailure(FailureReason.NOT_FOUND)
            deleteDirectory(noteDirectory(id))
            index.removeNote(id)
        }

    /** Collects the files of the subtree below [folderId] (null for the whole library), keyed by archive path. */
    public fun exportFiles(folderId: NodeId?): Outcome<Map<String, ByteArray>> =
        reading { LibraryExport.collect(root, folderId?.value) }

    /**
     * Restores a validated backup as a new folder inside [parentId]. Every item gets a new ID, and the folder name is
     * made unique with [ConflictNames]. The library changes only when the whole restore succeeds.
     */
    public fun restoreBackup(
        files: Map<String, ByteArray>,
        wrapperName: String,
        parentId: NodeId?,
    ): RestoreResult {
        val outcome =
            writing {
                requireFolder(parentId)
                val name = ConflictNames.resolve(validName(wrapperName), index.childFolders(parentId).map { it.name })
                when (val plan = LibraryImport.planImport(files, name, parentId?.value, time.nowMillis(), newId)) {
                    is ImportPlan.Refused -> RestoreResult.Refused(plan.problem)
                    is ImportPlan.Ready -> {
                        LibraryPublish.publish(root, plan.files)
                        verified = false
                        RestoreResult.Restored(NodeId(plan.wrapperId))
                    }
                }
            }
        return when (outcome) {
            is Outcome.Success -> outcome.value
            is Outcome.Failure -> RestoreResult.Failed(outcome.reason)
            Outcome.Loading -> RestoreResult.Failed(FailureReason.UNKNOWN)
        }
    }

    private fun summarize(id: NodeId): DeleteSummary {
        val folders = index.allFolders()
        if (folders.none { it.id == id }) throw LibraryFailure(FailureReason.NOT_FOUND)
        val ids = FolderTree.subtreeIds(folders, id)
        val notes = ids.sumOf { index.notesIn(it).size }
        return DeleteSummary(subfolderCount = ids.size - 1, noteCount = notes)
    }

    private fun <T> reading(block: () -> T): Outcome<T> =
        guarded {
            ensureIndexed()
            block()
        }

    /** Runs a change. The index is marked fresh only when the whole change succeeded. */
    private fun <T> writing(block: () -> T): Outcome<T> =
        guarded {
            ensureIndexed()
            stalePending = false
            block().also { index.markFresh() }
        }

    /**
     * Makes the index usable. Checks it against the folders on disk once per store instance, and rebuilds it
     * from the files when it is stale or its folder ids do not match the directories.
     */
    private fun ensureIndexed() {
        if (verified && !index.isStale()) return
        openFormat()
        if (index.isStale() || !matchesDirectories()) rebuild()
        verified = true
    }

    private fun matchesDirectories(): Boolean =
        directoryNames(File(root, FOLDERS_DIR)) == index.indexedFolderIds().mapTo(HashSet()) { it.value } &&
            directoryNames(File(root, NOTES_DIR)) == index.indexedNoteIds().mapTo(HashSet()) { it.value }

    private fun directoryNames(dir: File): Set<String> = dir.list().orEmpty().toSet()

    private fun rebuild() {
        val folders = readItems(File(root, FOLDERS_DIR), FOLDER_FILE, ::decodeFolder)
        val notes = readItems(File(root, NOTES_DIR), NOTE_FILE, ::decodeNote)
        index.replaceAll(folders, notes)
        stalePending = false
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

    /** Marks the index stale before the first file change of an operation. Later changes reuse the mark. */
    private fun markBeforeChange() {
        if (!stalePending) {
            index.markStale()
            stalePending = true
        }
    }

    private fun persistFolder(folder: Folder) {
        markBeforeChange()
        writeAtomically(File(folderDirectory(folder.id), FOLDER_FILE), encodeFolder(folder))
        index.putFolder(folder)
    }

    private fun persistNote(note: Note) {
        markBeforeChange()
        writeAtomically(File(noteDirectory(note.id), NOTE_FILE), encodeNote(note))
        index.putNote(note)
    }

    private fun folderDirectory(id: NodeId): File = File(root, "$FOLDERS_DIR/${id.value}")

    private fun noteDirectory(id: NodeId): File = File(root, "$NOTES_DIR/${id.value}")

    private fun deleteDirectory(dir: File) {
        markBeforeChange()
        if (dir.exists() && !dir.deleteRecursively()) throw IOException("Could not delete directory")
    }

    private fun requireFolder(id: NodeId?) {
        if (id != null && index.folder(id) == null) throw LibraryFailure(FailureReason.NOT_FOUND)
    }

    private fun validName(name: String): String {
        if (NameRules.problemWith(name) != null) throw LibraryFailure(FailureReason.INVALID_NAME)
        return NameRules.normalize(name)
    }

    internal companion object {
        const val FORMAT_FILE = "format.json"
        const val FOLDERS_DIR = "folders"
        const val NOTES_DIR = "notes"
        const val FOLDER_FILE = "folder.json"
        const val NOTE_FILE = "note.json"
        const val COPY_SUFFIX = " (copy)"
        const val PDF_FILE = "pdf/source.pdf"
    }
}

/** Raised inside the store to stop an operation with a known reason. Converted to Outcome.Failure. */
internal class LibraryFailure(
    val reason: FailureReason,
) : RuntimeException(reason.name)

@Suppress("SwallowedException") // Raw exception text is never shown to users (spec 11); only the category is kept.
internal inline fun <T> guarded(block: () -> T): Outcome<T> =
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
