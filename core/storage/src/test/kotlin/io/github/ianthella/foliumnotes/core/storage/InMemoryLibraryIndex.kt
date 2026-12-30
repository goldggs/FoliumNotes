package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderTree
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note

/** Map-backed [LibraryIndex] for JVM tests. Same contract as the Room index, without a database. */
internal class InMemoryLibraryIndex : LibraryIndex {
    private val folderRows = LinkedHashMap<NodeId, Folder>()
    private val noteRows = LinkedHashMap<NodeId, Note>()
    private val pageCounts = HashMap<NodeId, Int>()
    private var stale = true

    override fun isStale(): Boolean = stale

    override fun markStale() {
        stale = true
    }

    override fun markFresh() {
        stale = false
    }

    override fun replaceAll(
        folders: List<Folder>,
        notes: List<Note>,
    ) {
        folderRows.clear()
        noteRows.clear()
        pageCounts.keys.retainAll(notes.map { it.id }.toSet())
        folders.forEach { folderRows[it.id] = it }
        notes.forEach { noteRows[it.id] = it }
        stale = false
    }

    override fun indexedFolderIds(): Set<NodeId> = folderRows.keys.toSet()

    override fun indexedNoteIds(): Set<NodeId> = noteRows.keys.toSet()

    override fun putFolder(folder: Folder) {
        folderRows[folder.id] = folder
    }

    override fun putNote(note: Note) {
        noteRows[note.id] = note
    }

    override fun removeFolder(id: NodeId) {
        folderRows.remove(id)
    }

    override fun removeNote(id: NodeId) {
        noteRows.remove(id)
        pageCounts.remove(id)
    }

    override fun setPageCount(
        id: NodeId,
        count: Int,
    ) {
        pageCounts[id] = count
    }

    /** Test hook: the page count stored for [id], or 0. */
    fun pageCountOf(id: NodeId): Int = pageCounts[id] ?: 0

    override fun folder(id: NodeId): Folder? = folderRows[id]

    override fun note(id: NodeId): Note? = noteRows[id]

    override fun allFolders(): List<Folder> = folderRows.values.sortedBy { it.name.lowercase() }

    override fun childFolders(parentId: NodeId?): List<Folder> = folderRows.values.filter { it.parentId == parentId }

    override fun notesIn(folderId: NodeId?): List<Note> = noteRows.values.filter { it.folderId == folderId }

    override fun searchFolders(
        needle: String,
        within: NodeId?,
    ): List<Folder> {
        val key = needle.lowercase()
        val scope = within?.let { FolderTree.subtreeIds(folderRows.values, it) - it }
        return folderRows.values.filter { folder ->
            folder.name.lowercase().contains(key) && (scope == null || folder.id in scope)
        }
    }

    override fun searchNotes(
        needle: String,
        within: NodeId?,
    ): List<Note> {
        val key = needle.lowercase()
        val scope = within?.let { FolderTree.subtreeIds(folderRows.values, it) }
        return noteRows.values.filter { note ->
            val parent = note.folderId
            note.title.lowercase().contains(key) && (scope == null || (parent != null && parent in scope))
        }
    }
}
