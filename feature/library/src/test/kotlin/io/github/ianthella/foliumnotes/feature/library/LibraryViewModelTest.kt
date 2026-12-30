package io.github.ianthella.foliumnotes.feature.library

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repository: FakeLibraryRepository
    private lateinit var preferences: FakeLibraryPreferences

    @Before
    fun setUp() {
        repository = FakeLibraryRepository()
        preferences = FakeLibraryPreferences()
    }

    private fun viewModel() = LibraryViewModel(repository, preferences)

    private suspend fun ReceiveTurbine<LibraryUiState>.untilState(
        predicate: (LibraryUiState) -> Boolean,
    ): LibraryUiState {
        var item = awaitItem()
        while (!predicate(item)) item = awaitItem()
        return item
    }

    @Test
    fun emptyLibraryShowsEmptyStateAtRoot() =
        runTest {
            val vm = viewModel()
            vm.ui.test {
                val state = untilState { it.screen is LibraryState.Empty }
                assertThat(state.screen).isEqualTo(LibraryState.Empty(folderName = null))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun createdFolderAppearsInList() =
        runTest {
            val vm = viewModel()
            vm.showNewFolder()
            vm.confirmName("Biology")
            vm.ui.test {
                val state = untilState { it.screen is LibraryState.Content }
                val content = state.screen as LibraryState.Content
                assertThat(content.folders.map { it.name }).containsExactly("Biology")
                assertThat(state.dialog).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun refusedNameKeepsDialogOpenWithReason() =
        runTest {
            repository.createFolder(null, "Biology")
            repository.createFolder(null, "Chemistry")
            val chemistry = repository.folders.values.first { it.name == "Chemistry" }
            val vm = viewModel()
            vm.showRename(LibraryTarget(chemistry.id, isFolder = true, name = "Chemistry", parentId = null))
            vm.confirmName("biology")
            val dialog = vm.ui.value.dialog as LibraryDialog.NameInput
            assertThat(dialog.error).isEqualTo(FailureReason.NAME_TAKEN)
        }

    @Test
    fun openingFolderShowsItsPathAndGoUpReturns() =
        runTest {
            repository.createFolder(null, "Outer")
            val outer = repository.folders.values.first()
            repository.createFolder(outer.id, "Inner")
            val vm = viewModel()
            vm.openFolder(outer)
            vm.ui.test {
                val state = untilState { it.path.size == 1 }
                assertThat(state.path.map { it.name }).containsExactly("Outer")
                cancelAndIgnoreRemainingEvents()
            }
            vm.goUp()
            assertThat(vm.ui.value.path).isEmpty()
            assertThat(vm.ui.value.folderId).isNull()
        }

    @Test
    fun deletingFolderAsksWithCounts() =
        runTest {
            repository.createFolder(null, "Outer")
            val outer = repository.folders.values.first()
            repository.createFolder(outer.id, "Inner")
            repository.createNote(outer.id, "Lecture")
            val vm = viewModel()
            vm.showDelete(LibraryTarget(outer.id, isFolder = true, name = "Outer", parentId = null))
            val dialog = vm.ui.value.dialog as LibraryDialog.ConfirmDelete
            assertThat(dialog.summary.subfolderCount).isEqualTo(1)
            assertThat(dialog.summary.noteCount).isEqualTo(1)
        }

    @Test
    fun confirmedDeleteRemovesItemAndCloses() =
        runTest {
            repository.createNote(null, "Draft")
            val note = repository.notes.values.first()
            val vm = viewModel()
            vm.confirmDelete(LibraryTarget(note.id, isFolder = false, name = "Draft", parentId = null))
            assertThat(repository.notes).isEmpty()
            assertThat(vm.ui.value.dialog).isNull()
        }

    @Test
    fun moveDialogExcludesFolderItselfAndItsSubtree() =
        runTest {
            repository.createFolder(null, "A")
            val a = repository.folders.values.first()
            repository.createFolder(a.id, "B")
            repository.createFolder(null, "C")
            val vm = viewModel()
            vm.showMove(LibraryTarget(a.id, isFolder = true, name = "A", parentId = null))
            val dialog = vm.ui.value.dialog as LibraryDialog.Move
            assertThat(dialog.destinations.map { it.name }).containsExactly("C")
        }

    @Test
    fun searchFiltersTitlesAcrossLibrary() =
        runTest {
            repository.createNote(null, "Acids")
            repository.createNote(null, "Bases")
            val vm = viewModel()
            vm.setSearchOpen(true)
            vm.setSearchArea(SearchArea.WHOLE_LIBRARY)
            vm.setQuery("acid")
            vm.ui.test {
                val state =
                    untilState { s ->
                        (s.screen as? LibraryState.Content)?.notes?.map { it.title } == listOf("Acids")
                    }
                val content = state.screen as LibraryState.Content
                assertThat(content.notes.map { it.title }).containsExactly("Acids")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun sortChoiceIsRememberedAndAppliedToList() =
        runTest {
            repository.createNote(null, "Banana")
            repository.createNote(null, "Apple")
            val vm = viewModel()
            vm.setSort(SortOrder.DATE_MODIFIED)
            assertThat(preferences.sortOrder()).isEqualTo(SortOrder.DATE_MODIFIED)
            assertThat(vm.ui.value.sort).isEqualTo(SortOrder.DATE_MODIFIED)
        }

    @Test
    fun viewModeChoiceIsRemembered() =
        runTest {
            val vm = viewModel()
            vm.setViewMode(ViewMode.GRID)
            assertThat(preferences.viewMode()).isEqualTo(ViewMode.GRID)
            assertThat(viewModel().ui.value.viewMode).isEqualTo(ViewMode.GRID)
        }

    @Test
    fun unreadableLibraryShowsErrorState() =
        runTest {
            repository.failReads = FailureReason.UNREADABLE
            val vm = viewModel()
            assertThat(vm.ui.value.screen).isEqualTo(LibraryState.Error(FailureReason.UNREADABLE))
        }

    @Test
    fun openingNoteRequestsItsOpenUntilTheHostTakesIt() =
        runTest {
            val vm = viewModel()
            val note = Note(NodeId("note-x"), null, "Cells", NoteKind.HANDWRITTEN, 0L, 0L)
            vm.openNote(note)
            assertThat(vm.ui.value.openedNote).isEqualTo(NodeId("note-x"))
            vm.noteOpened()
            assertThat(vm.ui.value.openedNote).isNull()
        }

    @Test
    fun missingFolderFallsBackToRoot() =
        runTest {
            val vm = viewModel()
            vm.openFolder(Folder(NodeId("gone"), null, "Gone", 0L, 0L))
            assertThat(vm.ui.value.folderId).isNull()
            assertThat(vm.ui.value.screen).isInstanceOf(LibraryState.Empty::class.java)
        }
}
