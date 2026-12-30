@file:Suppress("TooManyFunctions") // One ViewModel owns every library action; split with the editor (D40).

package io.github.ianthella.foliumnotes.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.LibraryPreferences
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderTree
import io.github.ianthella.foliumnotes.core.model.LibrarySort
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.SearchScope
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode
import io.github.ianthella.foliumnotes.core.storage.RestoreResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Drives the library screen. Every change goes to the repository, then the list is re-read.
 * Reads are serialized, so a slow earlier read can never overwrite a newer one.
 */
@HiltViewModel
public class LibraryViewModel
    @Inject
    constructor(
        private val repository: LibraryRepository,
        private val preferences: LibraryPreferences,
    ) : ViewModel() {
        private val mutable =
            MutableStateFlow(
                LibraryUiState(sort = preferences.sortOrder(), viewMode = preferences.viewMode()),
            )

        public val ui: StateFlow<LibraryUiState> = mutable.asStateFlow()

        private val readLock = Mutex()

        init {
            refresh()
        }

        /** Re-reads the current folder, or the search results while a query is set. */
        public fun refresh() {
            viewModelScope.launch {
                readLock.withLock {
                    val snapshot = mutable.value
                    if (snapshot.query.isBlank()) loadContents(snapshot) else loadSearch(snapshot)
                }
            }
        }

        /** Opens [folder] and clears any search. */
        public fun openFolder(folder: Folder) {
            mutable.update { it.copy(folderId = folder.id, searchOpen = false, query = "") }
            refresh()
        }

        /** Moves to the parent folder. Does nothing at the root. */
        public fun goUp() {
            val parent =
                mutable.value.path
                    .dropLast(1)
                    .lastOrNull()
                    ?.id
            mutable.update { it.copy(folderId = parent, searchOpen = false, query = "") }
            refresh()
        }

        /** Opens or closes the search field. Closing clears the query. */
        public fun setSearchOpen(open: Boolean) {
            mutable.update { it.copy(searchOpen = open, query = if (open) it.query else "") }
            refresh()
        }

        /** Sets the title query and re-runs the search. */
        public fun setQuery(query: String) {
            mutable.update { it.copy(query = query) }
            refresh()
        }

        /** Limits search to this folder or the whole library. */
        public fun setSearchArea(area: SearchArea) {
            mutable.update { it.copy(searchArea = area) }
            refresh()
        }

        /** Changes the sort order and remembers it. */
        public fun setSort(order: SortOrder) {
            preferences.setSortOrder(order)
            mutable.update { it.copy(sort = order) }
            refresh()
        }

        /** Changes between list and grid and remembers it. */
        public fun setViewMode(mode: ViewMode) {
            preferences.setViewMode(mode)
            mutable.update { it.copy(viewMode = mode) }
        }

        /** Opens the dialog that names a new folder. */
        public fun showNewFolder() = showDialog(LibraryDialog.NameInput(NameKind.NEW_FOLDER, null, "", null))

        /** Opens the dialog that names a new note. */
        public fun showNewNote() = showDialog(LibraryDialog.NameInput(NameKind.NEW_NOTE, null, "", null))

        /** Opens the rename dialog for [target]. */
        public fun showRename(target: LibraryTarget) {
            val kind = if (target.isFolder) NameKind.RENAME_FOLDER else NameKind.RENAME_NOTE
            showDialog(LibraryDialog.NameInput(kind, target.id, target.name, null))
        }

        /** Opens the delete confirmation for [target], with counts for folders. */
        public fun showDelete(target: LibraryTarget) {
            if (!target.isFolder) {
                showDialog(LibraryDialog.ConfirmDelete(target, DeleteSummary(subfolderCount = 0, noteCount = 0)))
                return
            }
            viewModelScope.launch {
                when (val outcome = repository.describeFolderDeletion(target.id)) {
                    is Outcome.Success ->
                        mutable.update {
                            it.copy(dialog = LibraryDialog.ConfirmDelete(target, outcome.value))
                        }
                    is Outcome.Failure -> fail(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Opens the move dialog for [target] with the folders it may go into. */
        public fun showMove(target: LibraryTarget) {
            viewModelScope.launch {
                when (val outcome = repository.allFolders()) {
                    is Outcome.Success -> {
                        val moving = if (target.isFolder) target.id else null
                        val destinations = FolderTree.validDestinations(outcome.value, moving)
                        mutable.update {
                            it.copy(
                                dialog = LibraryDialog.Move(target, LibrarySort.folders(destinations, SortOrder.NAME)),
                            )
                        }
                    }
                    is Outcome.Failure -> fail(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Closes any open dialog. */
        public fun dismissDialog() {
            mutable.update { it.copy(dialog = null) }
        }

        /** Confirms the name dialog. The dialog stays open with the reason when the name is refused. */
        public fun confirmName(name: String) {
            val dialog = mutable.value.dialog as? LibraryDialog.NameInput ?: return
            val folderId = mutable.value.folderId
            when (dialog.kind) {
                NameKind.NEW_FOLDER -> mutate { repository.createFolder(folderId, name) }
                NameKind.NEW_NOTE -> mutate { repository.createNote(folderId, name) }
                NameKind.RENAME_FOLDER -> {
                    val id = dialog.targetId ?: return
                    mutate { repository.renameFolder(id, name) }
                }
                NameKind.RENAME_NOTE -> {
                    val id = dialog.targetId ?: return
                    mutate { repository.renameNote(id, name) }
                }
            }
        }

        /** Moves [target] into [destination], or to the root when it is null. */
        public fun confirmMove(
            target: LibraryTarget,
            destination: NodeId?,
        ) {
            mutate {
                if (target.isFolder) {
                    repository.moveFolder(target.id, destination)
                } else {
                    repository.moveNote(target.id, destination)
                }
            }
        }

        /** Deletes [target] after the user confirmed. */
        public fun confirmDelete(target: LibraryTarget) {
            mutate {
                if (target.isFolder) repository.deleteFolder(target.id).asUnit() else repository.deleteNote(target.id)
            }
        }

        /** Copies [note] next to the original. */
        public fun duplicate(note: Note) {
            mutate { repository.duplicateNote(note.id) }
        }

        /** Asks the host to open [note]. The request stays until the host calls [noteOpened]. */
        public fun openNote(note: Note) {
            mutable.update { it.copy(openedNote = note.id) }
        }

        /** Clears the open request after the host has handled it. */
        public fun noteOpened() {
            mutable.update { it.copy(openedNote = null) }
        }

        /**
         * Imports the PDF at [source] into the open folder. A successful import opens the new note. A refused file
         * shows the reason as a message and leaves the library as it was.
         */
        public fun importPdf(source: Uri) {
            val folderId = mutable.value.folderId
            viewModelScope.launch {
                when (val outcome = repository.importPdf(folderId, source)) {
                    is Outcome.Success -> {
                        openNote(outcome.value)
                        refresh()
                    }
                    is Outcome.Failure -> mutable.update { it.copy(message = LibraryMessage.Failed(outcome.reason)) }
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Asks the screen where to save the backup of [folder]. The save picker opens while this is set. */
        public fun requestBackupExport(folder: Folder) {
            mutable.update { it.copy(backupExport = BackupExport(folder.id, "${folder.name}.fnbackup")) }
        }

        /** Saves the pending backup to [destination]. A null destination (the picker was cancelled) only clears it. */
        public fun saveBackup(
            destination: Uri?,
            appVersion: String,
        ) {
            val request = mutable.value.backupExport ?: return
            mutable.update { it.copy(backupExport = null) }
            if (destination == null) return
            viewModelScope.launch {
                val message =
                    when (val outcome = repository.exportBackup(request.folderId, destination, appVersion)) {
                        is Outcome.Success -> LibraryMessage.Saved(request.suggestedName, destination)
                        is Outcome.Failure -> LibraryMessage.Failed(outcome.reason)
                        Outcome.Loading -> null
                    }
                mutable.update { it.copy(message = message) }
            }
        }

        /** Asks the screen where to save [note] as a PDF ([asPdf]) or as PNG files, one per page. */
        public fun requestNoteExport(
            note: Note,
            asPdf: Boolean,
        ) {
            val name = if (asPdf) "${note.title}.pdf" else note.title
            mutable.update { it.copy(noteExport = NoteExportRequest(note.id, name, asPdf)) }
        }

        /** Writes the pending note to the PDF at [destination]. A null destination only clears the request. */
        public fun savePdf(destination: Uri?) {
            val request = mutable.value.noteExport ?: return
            mutable.update { it.copy(noteExport = null) }
            if (destination == null) return
            viewModelScope.launch {
                val message =
                    when (val outcome = repository.exportPdf(request.noteId, destination)) {
                        is Outcome.Success -> LibraryMessage.Saved(request.suggestedName, destination)
                        is Outcome.Failure -> LibraryMessage.Failed(outcome.reason)
                        Outcome.Loading -> null
                    }
                mutable.update { it.copy(message = message) }
            }
        }

        /** Writes the pending note as one PNG per page into [folder]. A null folder only clears the request. */
        public fun savePngs(folder: Uri?) {
            val request = mutable.value.noteExport ?: return
            mutable.update { it.copy(noteExport = null) }
            if (folder == null) return
            viewModelScope.launch {
                val message =
                    when (val outcome = repository.exportPng(request.noteId, folder)) {
                        is Outcome.Success -> LibraryMessage.PngSaved(outcome.value)
                        is Outcome.Failure -> LibraryMessage.Failed(outcome.reason)
                        Outcome.Loading -> null
                    }
                mutable.update { it.copy(message = message) }
            }
        }

        /** Restores the backup at [source] as a new folder in the open folder. Nothing changes unless it is valid. */
        public fun restoreBackup(source: Uri) {
            val parent = mutable.value.folderId
            viewModelScope.launch {
                val message =
                    when (val result = repository.restoreBackup(source, parent)) {
                        is RestoreResult.Restored -> {
                            refresh()
                            LibraryMessage.Restored
                        }
                        is RestoreResult.Refused -> LibraryMessage.Refused(result.problem)
                        is RestoreResult.Failed -> LibraryMessage.Failed(result.reason)
                    }
                mutable.update { it.copy(message = message) }
            }
        }

        /** Clears the message after it has been displayed. */
        public fun messageShown() {
            mutable.update { it.copy(message = null) }
        }

        private fun showDialog(dialog: LibraryDialog) {
            mutable.update { it.copy(dialog = dialog) }
        }

        /** Runs a change, then re-reads on success. A refused name keeps the dialog open with the reason. */
        private fun <T> mutate(block: suspend () -> Outcome<T>) {
            viewModelScope.launch {
                when (val outcome = block()) {
                    is Outcome.Success -> {
                        mutable.update { it.copy(dialog = null) }
                        refresh()
                    }
                    is Outcome.Failure -> {
                        mutable.update { state ->
                            val open = state.dialog
                            val keep = open as? LibraryDialog.NameInput
                            state.copy(
                                dialog = keep?.copy(error = outcome.reason),
                                message = LibraryMessage.Failed(outcome.reason),
                            )
                        }
                        if (mutable.value.dialog !is LibraryDialog.NameInput) refresh()
                    }
                    Outcome.Loading -> Unit
                }
            }
        }

        private fun <T> Outcome<T>.asUnit(): Outcome<Unit> =
            when (this) {
                is Outcome.Success -> Outcome.Success(Unit)
                is Outcome.Failure -> this
                Outcome.Loading -> Outcome.Loading
            }

        private fun fail(reason: FailureReason) {
            mutable.update { it.copy(message = LibraryMessage.Failed(reason)) }
        }

        private suspend fun loadContents(snapshot: LibraryUiState) {
            when (val outcome = repository.contents(snapshot.folderId)) {
                is Outcome.Success -> {
                    val value = outcome.value
                    val folders = LibrarySort.folders(value.folders, snapshot.sort)
                    val notes = LibrarySort.notes(value.notes, snapshot.sort)
                    val screen =
                        if (folders.isEmpty() && notes.isEmpty()) {
                            LibraryState.Empty(folderName = value.folder?.name)
                        } else {
                            LibraryState.Content(folders, notes)
                        }
                    mutable.update { it.copy(screen = screen, path = value.path) }
                }
                is Outcome.Failure -> {
                    if (outcome.reason == FailureReason.NOT_FOUND && snapshot.folderId != null) {
                        // The folder was removed outside the app. Fall back to the root.
                        mutable.update { it.copy(folderId = null, path = emptyList()) }
                        loadContents(mutable.value)
                    } else {
                        mutable.update { it.copy(screen = LibraryState.Error(outcome.reason)) }
                    }
                }
                Outcome.Loading -> Unit
            }
        }

        private suspend fun loadSearch(snapshot: LibraryUiState) {
            val scope =
                when {
                    snapshot.searchArea == SearchArea.CURRENT_FOLDER && snapshot.folderId != null ->
                        SearchScope.WithinFolder(snapshot.folderId)
                    else -> SearchScope.WholeLibrary
                }
            when (val outcome = repository.search(snapshot.query, scope)) {
                is Outcome.Success -> {
                    val folders = LibrarySort.folders(outcome.value.folders, snapshot.sort)
                    val notes = LibrarySort.notes(outcome.value.notes, snapshot.sort)
                    mutable.update { it.copy(screen = LibraryState.Content(folders, notes)) }
                }
                is Outcome.Failure -> mutable.update { it.copy(screen = LibraryState.Error(outcome.reason)) }
                Outcome.Loading -> Unit
            }
        }
    }
