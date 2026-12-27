package io.github.goldggs.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.ink.InkPoint
import io.github.goldggs.foliumnotes.core.ink.InkStroke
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

    private fun readyEditor(): EditorViewModel {
        val repository = mockk<LibraryRepository>()
        coEvery { repository.note(any()) } returns Outcome.Success(note)
        return EditorViewModel(repository).also { it.load(note.id) }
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
}
