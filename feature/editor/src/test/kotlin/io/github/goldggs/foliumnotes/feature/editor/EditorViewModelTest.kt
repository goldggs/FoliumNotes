package io.github.goldggs.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.data.PageRepository
import io.github.goldggs.foliumnotes.core.ink.InkPage
import io.github.goldggs.foliumnotes.core.ink.InkPoint
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import io.github.goldggs.foliumnotes.core.model.NodeId
import io.github.goldggs.foliumnotes.core.model.Note
import io.github.goldggs.foliumnotes.core.model.NoteKind
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val note =
        Note(
            id = NodeId("note-1"),
            folderId = null,
            title = "Lab",
            kind = NoteKind.HANDWRITTEN,
            created = 0L,
            modified = 0L,
        )

    private fun line(
        x1: Float,
        x2: Float,
        y: Float = 0f,
    ) = InkStroke(
        penId = 1,
        colorArgb = 0xFF000000.toInt(),
        width = 2f,
        points = listOf(InkPoint(x1, y, 1f, 0L), InkPoint(x2, y, 1f, 1L)),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** In-memory pages, so tests can reopen a view model over the same "disk". */
    private class FakePages : PageRepository {
        val counts = HashMap<NodeId, Int>()
        val ink = HashMap<Pair<NodeId, Int>, List<InkStroke>>()
        val templates = HashMap<Pair<NodeId, Int>, PageTemplate>()
        var failSaves = false

        override suspend fun pageCount(noteId: NodeId): Outcome<Int> = Outcome.Success(counts[noteId] ?: 0)

        override suspend fun loadPage(
            noteId: NodeId,
            number: Int,
        ): Outcome<InkPage> =
            Outcome.Success(
                InkPage(
                    number.toString(),
                    templates[noteId to number] ?: PageTemplate.BLANK,
                    ink[noteId to number].orEmpty(),
                ),
            )

        override suspend fun addPage(
            noteId: NodeId,
            template: PageTemplate,
        ): Outcome<Int> {
            val number = (counts[noteId] ?: 0) + 1
            counts[noteId] = number
            templates[noteId to number] = template
            return Outcome.Success(number)
        }

        override suspend fun saveInk(
            noteId: NodeId,
            number: Int,
            strokes: List<InkStroke>,
        ): Outcome<Unit> {
            if (failSaves) return Outcome.Failure(io.github.goldggs.foliumnotes.core.common.FailureReason.NO_SPACE)
            ink[noteId to number] = strokes
            return Outcome.Success(Unit)
        }
    }

    private val pages = FakePages()

    private fun readyEditor(): EditorViewModel = openEditor(pages)

    private fun openEditor(store: FakePages): EditorViewModel {
        val repository = mockk<LibraryRepository>()
        coEvery { repository.note(any()) } returns Outcome.Success(note)
        return EditorViewModel(repository, store).also { it.load(note.id) }
    }

    private fun EditorViewModel.ready(): EditorUiState.Ready = ui.value as EditorUiState.Ready

    @Test
    fun opensTheNoteWithAnEmptyCanvas() {
        val vm = readyEditor()
        assertThat(vm.ready().title).isEqualTo("Lab")
        assertThat(vm.ready().strokes).isEmpty()
        assertThat(vm.ready().canUndo).isFalse()
    }

    @Test
    fun eachPenStrokeIsOneUndoStep() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addStroke(line(0f, 20f, y = 5f))
        assertThat(vm.ready().strokes).hasSize(2)

        vm.undo()
        assertThat(vm.ready().strokes).hasSize(1)
        vm.redo()
        assertThat(vm.ready().strokes).hasSize(2)
    }

    @Test
    fun anEraseGestureIsOneUndoStep() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.addStroke(line(0f, 100f, y = 500f))

        vm.eraseAt(50f, 0f)
        vm.eraseAt(60f, 1f)
        assertThat(vm.ready().strokes).hasSize(1)
        assertThat(vm.ready().canUndo).isFalse()

        vm.endErase()
        assertThat(vm.ready().canUndo).isTrue()

        vm.undo()
        assertThat(vm.ready().strokes).hasSize(2)
    }

    @Test
    fun eraseAwayFromInkChangesNothing() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.eraseAt(900f, 900f)
        vm.endErase()

        vm.undo()
        assertThat(vm.ready().strokes).isEmpty()
        assertThat(vm.ready().canRedo).isTrue()
    }

    @Test
    fun undoIsBlockedWhileAnEraseGestureRuns() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.eraseAt(5f, 0f)

        vm.undo()
        assertThat(vm.ready().strokes).isEmpty()
        vm.endErase()
        assertThat(vm.ready().strokes).isEmpty()
    }

    @Test
    fun inkSurvivesARestartOfTheEditor() {
        val first = readyEditor()
        first.addStroke(line(0f, 10f))
        first.addStroke(line(0f, 20f, y = 5f))

        // A new editor over the same pages: the ink comes back from the saved page, not from memory.
        val second = openEditor(pages)
        assertThat(second.ready().strokes).hasSize(2)
        assertThat(second.ready().page).isEqualTo(1)
    }

    @Test
    fun aNewNoteGetsOneBlankPage() {
        val vm = readyEditor()
        assertThat(vm.ready().page).isEqualTo(1)
        assertThat(vm.ready().pageCount).isEqualTo(1)
        assertThat(pages.counts[note.id]).isEqualTo(1)
    }

    @Test
    fun addingAndTurningPagesKeepsEachPagesInk() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addPage(PageTemplate.BLANK)
        assertThat(vm.ready().page).isEqualTo(2)
        assertThat(vm.ready().strokes).isEmpty()
        assertThat(vm.ready().canUndo).isFalse()

        vm.addStroke(line(0f, 5f, y = 9f))
        vm.previousPage()
        assertThat(vm.ready().page).isEqualTo(1)
        assertThat(vm.ready().strokes).hasSize(1)
        vm.nextPage()
        assertThat(vm.ready().strokes).hasSize(1)
    }

    @Test
    fun theChosenTemplateBelongsToTheNewPage() {
        val vm = readyEditor()
        vm.addPage(PageTemplate.GRID)
        assertThat(vm.ready().template).isEqualTo(PageTemplate.GRID)
        vm.previousPage()
        assertThat(vm.ready().template).isEqualTo(PageTemplate.BLANK)
    }

    @Test
    fun pageNavigationStopsAtTheEnds() {
        val vm = readyEditor()
        vm.previousPage()
        assertThat(vm.ready().page).isEqualTo(1)
        vm.nextPage()
        assertThat(vm.ready().page).isEqualTo(1)
    }

    @Test
    fun aFailedSaveIsReportedAndClearsWhenItWorksAgain() {
        val vm = readyEditor()
        pages.failSaves = true
        vm.addStroke(line(0f, 10f))
        assertThat(vm.ready().saveFailed).isTrue()
        assertThat(vm.ready().strokes).hasSize(1)

        pages.failSaves = false
        vm.addStroke(line(0f, 20f, y = 3f))
        assertThat(vm.ready().saveFailed).isFalse()
    }
}
