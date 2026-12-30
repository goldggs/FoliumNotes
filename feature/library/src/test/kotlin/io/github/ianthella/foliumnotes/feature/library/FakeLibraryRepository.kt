package io.github.ianthella.foliumnotes.feature.library

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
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
import io.github.ianthella.foliumnotes.core.storage.RestoreResult

/** In-memory repository for ViewModel tests. Mirrors the rules of the real store that the UI depends on. */
internal class FakeLibraryRepository : LibraryRepository {
    override suspend fun importPdf(
        folderId: NodeId?,
        source: android.net.Uri,
    ): Outcome<Note> = Outcome.Failure(FailureReason.UNKNOWN)

    val folders = linkedMapOf<NodeId, Folder>()
    val notes = linkedMapOf<NodeId, Note>()
    var failReads: FailureReason? = null
    private var counter = 0

    private fun nextId(prefix: String) = NodeId("$prefix-${++counter}")

    private fun readFailure(): FailureReason? = failReads

    override suspend fun contents(folderId: NodeId?): Outcome<FolderContents> {
        readFailure()?.let { return Outcome.Failure(it) }
        if (folderId != null && folderId !in folders) return Outcome.Failure(FailureReason.NOT_FOUND)
        return Outcome.Success(
            FolderContents(
                folder = folderId?.let { folders[it] },
                path = FolderTree.path(folders.values, folderId),
                folders = folders.values.filter { it.parentId == folderId },
                notes = notes.values.filter { it.folderId == folderId },
            ),
        )
    }

    override suspend fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults> {
        readFailure()?.let { return Outcome.Failure(it) }
        val area = (scope as? SearchScope.WithinFolder)?.let { FolderTree.subtreeIds(folders.values, it.folderId) }
        val excluded = (scope as? SearchScope.WithinFolder)?.folderId
        val folderHits =
            folders.values.filter {
                it.name.contains(query, ignoreCase = true) && (area == null || (it.id in area && it.id != excluded))
            }
        val noteHits =
            notes.values.filter {
                it.title.contains(query, ignoreCase = true) && (area == null || it.folderId in area)
            }
        return Outcome.Success(SearchResults(folderHits, noteHits))
    }

    override suspend fun allFolders(): Outcome<List<Folder>> = Outcome.Success(folders.values.toList())

    override suspend fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder> {
        if (NameRules.problemWith(name) != null) return Outcome.Failure(FailureReason.INVALID_NAME)
        if (parentId != null && parentId !in folders) return Outcome.Failure(FailureReason.NOT_FOUND)
        val siblings = folders.values.filter { it.parentId == parentId }.map { it.name }
        val folder = Folder(nextId("folder"), parentId, ConflictNames.resolve(name.trim(), siblings), 0L, 0L)
        folders[folder.id] = folder
        return Outcome.Success(folder)
    }

    override suspend fun renameFolder(
        id: NodeId,
        name: String,
    ): Outcome<Folder> {
        val current = folders[id]
        val taken =
            current != null &&
                folders.values.any {
                    it.parentId == current.parentId && it.id != id && it.name.equals(name.trim(), ignoreCase = true)
                }
        return when {
            NameRules.problemWith(name) != null -> Outcome.Failure(FailureReason.INVALID_NAME)
            current == null -> Outcome.Failure(FailureReason.NOT_FOUND)
            taken -> Outcome.Failure(FailureReason.NAME_TAKEN)
            else -> Outcome.Success(current.copy(name = name.trim()).also { folders[id] = it })
        }
    }

    override suspend fun moveFolder(
        id: NodeId,
        parentId: NodeId?,
    ): Outcome<Folder> {
        val current = folders[id] ?: return Outcome.Failure(FailureReason.NOT_FOUND)
        if (FolderTree.isInvalidMove(folders.values, id, parentId)) return Outcome.Failure(FailureReason.INVALID_MOVE)
        val updated = current.copy(parentId = parentId)
        folders[id] = updated
        return Outcome.Success(updated)
    }

    override suspend fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary> {
        if (id !in folders) return Outcome.Failure(FailureReason.NOT_FOUND)
        val subtree = FolderTree.subtreeIds(folders.values, id)
        return Outcome.Success(
            DeleteSummary(
                subfolderCount = subtree.size - 1,
                noteCount = notes.values.count { it.folderId in subtree },
            ),
        )
    }

    override suspend fun deleteFolder(id: NodeId): Outcome<DeleteSummary> {
        val summary = describeFolderDeletion(id)
        if (summary is Outcome.Success) {
            val subtree = FolderTree.subtreeIds(folders.values, id)
            notes.values.removeAll { it.folderId in subtree }
            subtree.forEach { folders.remove(it) }
        }
        return summary
    }

    override suspend fun createNote(
        folderId: NodeId?,
        title: String,
    ): Outcome<Note> {
        if (NameRules.problemWith(title) != null) return Outcome.Failure(FailureReason.INVALID_NAME)
        val siblings = notes.values.filter { it.folderId == folderId }.map { it.title }
        val note =
            Note(nextId("note"), folderId, ConflictNames.resolve(title.trim(), siblings), NoteKind.HANDWRITTEN, 0L, 0L)
        notes[note.id] = note
        return Outcome.Success(note)
    }

    override suspend fun renameNote(
        id: NodeId,
        title: String,
    ): Outcome<Note> {
        val current = notes[id]
        val taken =
            current != null &&
                notes.values.any {
                    it.folderId == current.folderId && it.id != id && it.title.equals(title.trim(), ignoreCase = true)
                }
        return when {
            NameRules.problemWith(title) != null -> Outcome.Failure(FailureReason.INVALID_NAME)
            current == null -> Outcome.Failure(FailureReason.NOT_FOUND)
            taken -> Outcome.Failure(FailureReason.NAME_TAKEN)
            else -> Outcome.Success(current.copy(title = title.trim()).also { notes[id] = it })
        }
    }

    override suspend fun moveNote(
        id: NodeId,
        folderId: NodeId?,
    ): Outcome<Note> {
        val current = notes[id] ?: return Outcome.Failure(FailureReason.NOT_FOUND)
        val updated = current.copy(folderId = folderId)
        notes[id] = updated
        return Outcome.Success(updated)
    }

    override suspend fun duplicateNote(id: NodeId): Outcome<Note> {
        val source = notes[id] ?: return Outcome.Failure(FailureReason.NOT_FOUND)
        val siblings = notes.values.filter { it.folderId == source.folderId }.map { it.title }
        val copy = source.copy(id = nextId("note"), title = ConflictNames.resolve("${source.title} (copy)", siblings))
        notes[copy.id] = copy
        return Outcome.Success(copy)
    }

    override suspend fun deleteNote(id: NodeId): Outcome<Unit> {
        if (notes.remove(id) == null) return Outcome.Failure(FailureReason.NOT_FOUND)
        return Outcome.Success(Unit)
    }

    override suspend fun exportBackup(
        folderId: NodeId?,
        destination: android.net.Uri,
        appVersion: String,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun exportPdf(
        noteId: NodeId,
        destination: android.net.Uri,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun exportPng(
        noteId: NodeId,
        folder: android.net.Uri,
    ): Outcome<Int> = Outcome.Success(0)

    override suspend fun restoreBackup(
        source: android.net.Uri,
        parentId: NodeId?,
    ): RestoreResult = RestoreResult.Failed(FailureReason.UNKNOWN)

    override suspend fun note(id: NodeId): Outcome<Note> {
        val found = notes[id] ?: return Outcome.Failure(FailureReason.NOT_FOUND)
        return Outcome.Success(found)
    }
}
