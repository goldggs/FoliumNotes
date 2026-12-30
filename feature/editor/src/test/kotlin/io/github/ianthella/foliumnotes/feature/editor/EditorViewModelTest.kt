package io.github.ianthella.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.core.data.PageRepository
import io.github.ianthella.foliumnotes.core.ink.InkColors
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkPoint
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.ink.Ruler
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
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

    private val dispatcher = UnconfinedTestDispatcher()

    private fun line(
        x1: Float,
        x2: Float,
        y: Float = 0f,
    ) = polyline(listOf(x1, x2), y)

    private fun polyline(
        xs: List<Float>,
        y: Float = 0f,
    ) = InkStroke(
        penId = 1,
        colorArgb = 0xFF000000.toInt(),
        width = 2f,
        points = xs.mapIndexed { i, x -> InkPoint(x, y, 1f, i.toLong()) },
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** In-memory pages in order, so tests can reopen a view model over the same "disk". */
    private class FakePages : PageRepository {
        override suspend fun renderPdfPage(
            noteId: io.github.ianthella.foliumnotes.core.model.NodeId,
            number: Int,
        ): io.github.ianthella.foliumnotes.core.common.Outcome<android.graphics.Bitmap> =
            io.github.ianthella.foliumnotes.core.common.Outcome.Failure(
                io.github.ianthella.foliumnotes.core.common.FailureReason.UNREADABLE,
            )

        override suspend fun releasePdf(noteId: io.github.ianthella.foliumnotes.core.model.NodeId) = Unit

        class FakePage(
            var template: PageTemplate,
            var ink: List<InkStroke> = emptyList(),
        )

        private val notes = HashMap<NodeId, MutableList<FakePage>>()
        var failSaves = false

        fun count(noteId: NodeId): Int = notes[noteId]?.size ?: 0

        fun inkOf(
            noteId: NodeId,
            number: Int,
        ): List<InkStroke> = notes[noteId].orEmpty()[number - 1].ink

        private fun pagesOf(noteId: NodeId): MutableList<FakePage> = notes.getOrPut(noteId) { mutableListOf() }

        override suspend fun pageCount(noteId: NodeId): Outcome<Int> = Outcome.Success(count(noteId))

        override suspend fun loadPage(
            noteId: NodeId,
            number: Int,
        ): Outcome<InkPage> {
            val page = pagesOf(noteId).getOrNull(number - 1) ?: return Outcome.Failure(FailureReason.NOT_FOUND)
            return Outcome.Success(InkPage(number.toString(), page.template, page.ink))
        }

        override suspend fun addPage(
            noteId: NodeId,
            template: PageTemplate,
        ): Outcome<Int> {
            val pages = pagesOf(noteId)
            pages += FakePage(template)
            return Outcome.Success(pages.size)
        }

        override suspend fun saveInk(
            noteId: NodeId,
            number: Int,
            strokes: List<InkStroke>,
        ): Outcome<Unit> {
            if (failSaves) return Outcome.Failure(FailureReason.NO_SPACE)
            pagesOf(noteId)[number - 1].ink = strokes
            return Outcome.Success(Unit)
        }

        override suspend fun deletePage(
            noteId: NodeId,
            number: Int,
        ): Outcome<Int> {
            val pages = pagesOf(noteId)
            if (pages.size < 2 || number !in 1..pages.size) return Outcome.Failure(FailureReason.INVALID_MOVE)
            pages.removeAt(number - 1)
            return Outcome.Success(pages.size)
        }

        override suspend fun duplicatePage(
            noteId: NodeId,
            number: Int,
        ): Outcome<Int> {
            val pages = pagesOf(noteId)
            val source = pages[number - 1]
            pages.add(number, FakePage(source.template, source.ink))
            return Outcome.Success(pages.size)
        }

        override suspend fun movePage(
            noteId: NodeId,
            from: Int,
            to: Int,
        ): Outcome<Unit> {
            val pages = pagesOf(noteId)
            pages.add(to - 1, pages.removeAt(from - 1))
            return Outcome.Success(Unit)
        }
    }

    private val pages = FakePages()

    private fun readyEditor(): EditorViewModel = openEditor(pages)

    private fun openEditor(store: FakePages): EditorViewModel {
        val repository = mockk<LibraryRepository>()
        coEvery { repository.note(any()) } returns Outcome.Success(note)
        return EditorViewModel(repository, store, FakeAppSettingsStore()).also { it.load(note.id) }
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
        vm.undo()
        vm.redo()
        vm.eraseAt(900f, 900f)
        vm.endErase()

        assertThat(vm.ready().strokes).hasSize(1)
        assertThat(vm.ready().canUndo).isTrue()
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
        first.flush()

        // A new editor over the same pages: the ink comes back from the saved page, not from memory.
        val second = openEditor(pages)
        assertThat(second.ready().strokes).hasSize(2)
        assertThat(second.ready().page).isEqualTo(1)
        assertThat(second.ready().canUndo).isFalse()
    }

    @Test
    fun aChangeIsSavedAfterThePause() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        assertThat(pages.inkOf(note.id, 1)).isEmpty()

        dispatcher.scheduler.advanceTimeBy(SAVE_PAUSE_TEST_MS)
        assertThat(pages.inkOf(note.id, 1)).hasSize(1)
    }

    @Test
    fun flushSavesAtOnceForTheBackgroundWithoutWaitingForThePause() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.flush()
        dispatcher.scheduler.runCurrent()
        assertThat(pages.inkOf(note.id, 1)).hasSize(1)
    }

    @Test
    fun eachChangeRestartsThePauseBeforeASave() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        dispatcher.scheduler.advanceTimeBy(SAVE_PAUSE_TEST_MS - 200L)
        vm.addStroke(line(0f, 20f))
        dispatcher.scheduler.advanceTimeBy(SAVE_PAUSE_TEST_MS - 200L)
        assertThat(pages.inkOf(note.id, 1)).isEmpty()

        dispatcher.scheduler.advanceTimeBy(400L)
        assertThat(pages.inkOf(note.id, 1)).hasSize(2)
    }

    @Test
    fun aNewNoteGetsOneBlankPage() {
        val vm = readyEditor()
        assertThat(vm.ready().page).isEqualTo(1)
        assertThat(vm.ready().pageCount).isEqualTo(1)
        assertThat(pages.count(note.id)).isEqualTo(1)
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
        vm.flush()
        assertThat(vm.ready().saveFailed).isTrue()
        assertThat(vm.ready().strokes).hasSize(1)

        pages.failSaves = false
        vm.addStroke(line(0f, 20f, y = 3f))
        vm.flush()
        assertThat(vm.ready().saveFailed).isFalse()
    }

    @Test
    fun pixelEraserCutsOnlyWhatItTouchesAndIsOneUndoStep() {
        val vm = readyEditor()
        vm.addStroke(polyline(listOf(0f, 20f, 40f, 60f, 80f, 100f)))
        vm.selectTool(InkTool.PIXEL_ERASER)

        vm.eraseAt(50f, 0f)
        vm.endErase()
        assertThat(vm.ready().strokes).hasSize(2)
        // Each piece keeps its own points plus the point where the eraser cut it.
        assertThat(vm.ready().strokes.map { it.points.size }).containsExactly(4, 4).inOrder()

        vm.undo()
        assertThat(vm.ready().strokes).hasSize(1)
        assertThat(vm.ready().strokes[0].points).hasSize(6)
    }

    @Test
    fun lassoSelectsStrokesInsideThePolygon() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.addStroke(line(0f, 100f, y = 500f))
        vm.selectTool(InkTool.LASSO)

        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))
        assertThat(vm.ready().selection).containsExactly(0)
    }

    @Test
    fun aTapInTheLassoClearsTheSelection() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.selectTool(InkTool.LASSO)
        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))
        assertThat(vm.ready().selection).isNotEmpty()

        vm.completeLasso(listOf(50f to 50f))
        assertThat(vm.ready().selection).isEmpty()
    }

    @Test
    fun movingTheSelectionIsOneUndoStep() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.selectTool(InkTool.LASSO)
        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))

        vm.moveSelection(0f, 50f)
        assertThat(vm.ready().canUndo).isFalse()
        vm.endGesture()
        assertThat(
            vm
                .ready()
                .strokes[0]
                .points[0]
                .y,
        ).isEqualTo(50f)

        vm.undo()
        assertThat(
            vm
                .ready()
                .strokes[0]
                .points[0]
                .y,
        ).isEqualTo(0f)
    }

    @Test
    fun duplicatingAndDeletingTheSelectionEachUndoOnce() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.selectTool(InkTool.LASSO)
        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))

        vm.duplicateSelection()
        assertThat(vm.ready().strokes).hasSize(2)
        assertThat(vm.ready().selection).containsExactly(1)
        vm.undo()
        assertThat(vm.ready().strokes).hasSize(1)

        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))
        vm.deleteSelection()
        assertThat(vm.ready().strokes).isEmpty()
        vm.undo()
        assertThat(vm.ready().strokes).hasSize(1)
    }

    @Test
    fun recolouringTheSelectionIsUndoable() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.selectTool(InkTool.LASSO)
        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))

        vm.selectColor(InkColors.ALL[2])
        assertThat(vm.ready().strokes[0].colorArgb).isEqualTo(InkColors.ALL[2])
        vm.undo()
        assertThat(vm.ready().strokes[0].colorArgb).isNotEqualTo(InkColors.ALL[2])
    }

    @Test
    fun anUndoClearsTheSelection() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 100f))
        vm.selectTool(InkTool.LASSO)
        vm.completeLasso(listOf(-10f to -10f, 200f to -10f, 200f to 10f, -10f to 10f))
        vm.addStroke(line(0f, 5f, y = 300f))
        vm.undo()
        assertThat(vm.ready().selection).isEmpty()
    }

    @Test
    fun deletingAPageKeepsTheOthersInOrder() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addPage(PageTemplate.BLANK)
        vm.addStroke(line(0f, 20f))
        vm.addPage(PageTemplate.BLANK)
        vm.addStroke(line(0f, 30f))
        vm.flush()

        vm.deletePage(2)
        assertThat(vm.ready().pageCount).isEqualTo(2)
        assertThat(pages.inkOf(note.id, 1)).hasSize(1)
        assertThat(pages.inkOf(note.id, 2)).hasSize(1)
        assertThat(pages.inkOf(note.id, 2)[0].points[1].x).isEqualTo(30f)
    }

    @Test
    fun aNoteKeepsItsLastPage() {
        val vm = readyEditor()
        vm.deletePage(1)
        assertThat(vm.ready().pageCount).isEqualTo(1)
        assertThat(pages.count(note.id)).isEqualTo(1)
    }

    @Test
    fun duplicatingAPageCopiesItsInkAfterIt() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addPage(PageTemplate.GRID)
        vm.previousPage()
        vm.duplicatePage()

        assertThat(vm.ready().pageCount).isEqualTo(3)
        assertThat(vm.ready().page).isEqualTo(2)
        assertThat(vm.ready().strokes).hasSize(1)
        assertThat(pages.inkOf(note.id, 3)).isEmpty()
    }

    @Test
    fun movingAPageReordersAndTheOpenPageFollowsIt() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addPage(PageTemplate.BLANK)
        vm.addStroke(line(0f, 20f))
        vm.addPage(PageTemplate.BLANK)
        vm.addStroke(line(0f, 30f))
        vm.flush()

        vm.movePage(from = 3, to = 1)
        assertThat(pages.inkOf(note.id, 1)[0].points[1].x).isEqualTo(30f)
        assertThat(pages.inkOf(note.id, 2)[0].points[1].x).isEqualTo(10f)
        assertThat(vm.ready().page).isEqualTo(1)
        assertThat(vm.ready().strokes).hasSize(1)
    }

    @Test
    fun pageListShowsEveryPageAsAThumbnail() {
        val vm = readyEditor()
        vm.addStroke(line(0f, 10f))
        vm.addPage(PageTemplate.LINED)
        vm.openPageList()
        assertThat(vm.ready().pageListOpen).isTrue()
        assertThat(vm.ready().thumbnails).hasSize(2)
        assertThat(vm.ready().thumbnails[0].strokes).hasSize(1)
        assertThat(vm.ready().thumbnails[1].template).isEqualTo(PageTemplate.LINED)
        vm.closePageList()
        assertThat(vm.ready().pageListOpen).isFalse()
    }

    @Test
    fun widthStepIsClampedAndPressureCanBeTurnedOff() {
        val vm = readyEditor()
        vm.selectWidth(9)
        assertThat(vm.ready().widthStep).isEqualTo(4)
        vm.selectWidth(-3)
        assertThat(vm.ready().widthStep).isEqualTo(0)

        vm.selectPen(PenType.MARKER)
        assertThat(vm.ready().pen).isEqualTo(PenType.MARKER)
        assertThat(vm.ready().pressureEnabled).isTrue()
        vm.setPressureEnabled(false)
        assertThat(vm.ready().pressureEnabled).isFalse()
    }

    @Test
    fun theRulerIsAViewElementThatShowsAndMoves() {
        val vm = readyEditor()
        assertThat(vm.ready().ruler.visible).isFalse()
        vm.toggleRuler()
        assertThat(vm.ready().ruler.visible).isTrue()

        vm.setRuler(Ruler(centerX = 10f, centerY = 20f, angleRad = 0.5f))
        assertThat(vm.ready().ruler.visible).isTrue()
        assertThat(vm.ready().ruler.centerX).isEqualTo(10f)
        assertThat(vm.ready().canUndo).isFalse()

        vm.setRulerCentimetres(true)
        assertThat(vm.ready().ruler.useCentimetres).isTrue()
    }

    @Test
    fun anOutOfRangePageIsIgnored() {
        val vm = readyEditor()
        vm.deletePage(7)
        vm.goToPage(9)
        assertThat(vm.ready().page).isEqualTo(1)
        assertThat(vm.ready().pageCount).isEqualTo(1)
        assertThat(vm.ready().notice).isNull()
    }

    private companion object {
        /** Mirrors the editor's save pause. Kept in step with EditorViewModel.SAVE_PAUSE_MS. */
        const val SAVE_PAUSE_TEST_MS = 600L
    }
}
