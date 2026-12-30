package io.github.ianthella.foliumnotes.feature.editor

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.AppSettingsStore
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.core.data.PageRepository
import io.github.ianthella.foliumnotes.core.ink.InkHistory
import io.github.ianthella.foliumnotes.core.ink.InkHitTest
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.ink.PixelEraser
import io.github.ianthella.foliumnotes.core.ink.Ruler
import io.github.ianthella.foliumnotes.core.ink.StrokeEdits
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.NoteKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Loads the open note and owns its ink. Each finished gesture is one undo step. Changes are saved to the open
 * page's ink file after a short pause, on leaving the screen, and when the app goes to the background (spec 7.2).
 * Saves and page operations run one at a time, in order, so the last change always wins on disk. Undo history is
 * kept per page.
 */
@Suppress("TooManyFunctions") // One ViewModel owns every editor action; split when the editor grows (D40).
@HiltViewModel
public class EditorViewModel
    @Inject
    constructor(
        private val repository: LibraryRepository,
        private val pages: PageRepository,
        private val appSettings: AppSettingsStore,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<EditorUiState>(EditorUiState.Loading)
        private var history = InkHistory<List<InkStroke>>(emptyList())
        private var noteId: NodeId? = null
        private var loadedTitle: String? = null
        private var tool: InkTool = InkTool.PEN
        private var pen: PenType = appSettings.settings.value.defaultPen
        private var widthStep: Int = DEFAULT_WIDTH_STEP
        private var pressureEnabled: Boolean = appSettings.settings.value.pressureResponse
        private var colorArgb: Int = appSettings.settings.value.defaultColorArgb

        /** Colours chosen this session, most recent first. Not saved between sessions. */
        private var recentColors: List<Int> = emptyList()
        private var eraserStep: Int = DEFAULT_ERASER_STEP
        private var ruler: Ruler =
            Ruler(
                centerX = PageGeometry.WIDTH / 2f,
                centerY = PageGeometry.HEIGHT / 3f,
                useCentimetres = appSettings.settings.value.rulerCentimetres,
            )
        private var selection: Set<Int> = emptySet()
        private var pageNumber: Int = 0
        private var pageCount: Int = 0
        private var pageTemplate: PageTemplate = PageTemplate.BLANK
        private var saveFailed: Boolean = false
        private var thumbnails: List<InkPage> = emptyList()
        private var pageListOpen: Boolean = false
        private var notice: FailureReason? = null

        /** True for a PDF note. Page n of the note is PDF page n, so pages cannot be added, removed, or reordered. */
        private var isPdf: Boolean = false
        private var pdfPage: ImageBitmap? = null
        private var pdfFailed: Boolean = false

        /** Strokes of an eraser or selection-move gesture in progress. Null when no such gesture runs. */
        private var preview: List<InkStroke>? = null

        /** Disk work in order: saves and page operations. One consumer runs them one at a time. */
        private val work = Channel<suspend () -> Unit>(Channel.UNLIMITED)
        private var pendingJob: Job? = null
        private var pendingWrite: PendingWrite? = null

        /** What the editor screen shows. */
        public val ui: StateFlow<EditorUiState> = mutable.asStateFlow()

        init {
            viewModelScope.launch {
                for (job in work) runCatching { job() }
            }
        }

        /** Loads [id]. The first page opens; a note with no pages gets a blank one first. */
        public fun load(id: NodeId) {
            viewModelScope.launch {
                mutable.value = EditorUiState.Loading
                val note =
                    when (val outcome = repository.note(id)) {
                        is Outcome.Success -> outcome.value
                        is Outcome.Failure -> return@launch fail(outcome.reason)
                        Outcome.Loading -> return@launch
                    }
                noteId = id
                loadedTitle = note.title
                isPdf = note.kind == NoteKind.PDF
                val count =
                    when (val outcome = pages.pageCount(id)) {
                        is Outcome.Success -> outcome.value
                        is Outcome.Failure -> return@launch fail(outcome.reason)
                        Outcome.Loading -> return@launch
                    }
                if (count == 0) {
                    when (val outcome = pages.addPage(id, PageTemplate.BLANK)) {
                        is Outcome.Success -> pageCount = outcome.value
                        is Outcome.Failure -> return@launch fail(outcome.reason)
                        Outcome.Loading -> return@launch
                    }
                } else {
                    pageCount = count
                }
                openPage(1)
            }
        }

        /** Chooses the tool for the next gesture. Changing tool clears the selection. */
        public fun selectTool(next: InkTool) {
            if (next != tool) selection = emptySet()
            tool = next
            publish()
        }

        /** Chooses the pen for the next pen stroke. */
        public fun selectPen(next: PenType) {
            pen = next
            publish()
        }

        /** Chooses the width step (0 finest to 4 broadest) for the next pen stroke. */
        public fun selectWidth(step: Int) {
            widthStep = step.coerceIn(0, PenType.BALLPOINT.stepCount - 1)
            publish()
        }

        /** Turns pressure response on or off for drawing. The stored pressure is not changed. */
        public fun setPressureEnabled(enabled: Boolean) {
            pressureEnabled = enabled
            publish()
        }

        /** Chooses the eraser size (0 small, 1 medium, 2 large). */
        public fun selectEraserSize(step: Int) {
            eraserStep = step.coerceIn(0, ERASER_RADII.size - 1)
            publish()
        }

        /** Chooses the colour for the next pen stroke. With a selection, it also recolours the selection. */
        public fun selectColor(argb: Int) {
            colorArgb = argb
            recentColors = (listOf(argb) + recentColors).distinct().take(RECENT_COLOR_COUNT)
            if (selection.isNotEmpty()) recolorSelection(argb) else publish()
        }

        /** Shows or hides the ruler. Hiding does not change its position. */
        public fun toggleRuler() {
            ruler = ruler.copy(visible = !ruler.visible)
            publish()
        }

        /** Sets the ruler ticks to centimetres (true) or millimetres (false). */
        public fun setRulerCentimetres(enabled: Boolean) {
            ruler = ruler.copy(useCentimetres = enabled)
            publish()
        }

        /** Moves or turns the ruler. It is a view element, so this is not an undo step. */
        public fun setRuler(next: Ruler) {
            ruler = next.copy(visible = ruler.visible, useCentimetres = ruler.useCentimetres)
            publish()
        }

        /** Adds a finished pen stroke as one undo step, then schedules a save. */
        public fun addStroke(stroke: InkStroke) {
            if (stroke.points.isEmpty()) return
            commit(history.current + stroke)
        }

        /** Stroke eraser or pixel eraser, depending on the tool. Each call extends the gesture in progress. */
        public fun eraseAt(
            x: Float,
            y: Float,
        ) {
            val base = preview ?: history.current
            val radius = ERASER_RADII[eraserStep]
            val next =
                if (tool == InkTool.PIXEL_ERASER) {
                    PixelEraser.erase(base, x, y, radius)
                } else {
                    StrokeEdits.eraseWholeStrokes(base, x, y, radius)
                }
            if (next === base) return
            selection = emptySet()
            preview = next
            publish()
        }

        /** Ends an eraser gesture. Everything it removed becomes one undo step, and the change is scheduled to save. */
        public fun endErase() {
            endGesture()
        }

        /** Ends the gesture in progress: an erase or a selection move. */
        public fun endGesture() {
            val finished = preview ?: return
            preview = null
            // A move keeps its strokes selected. Erasing clears the selection when it starts, so it stays empty.
            if (finished !== history.current) commit(finished, newSelection = selection) else publish()
        }

        /** Makes the polygon's strokes the selection. A very small polygon (a tap) clears it. */
        public fun completeLasso(points: List<Pair<Float, Float>>) {
            val tiny = points.size < MIN_LASSO_POINTS || points.isTiny()
            selection = if (tiny) emptySet() else InkHitTest.strokesInPolygon(history.current, points)
            publish()
        }

        /** Clears the selection. */
        public fun clearSelection() {
            selection = emptySet()
            publish()
        }

        /** Moves the selection by ([dx], [dy]) from where the gesture started. Shown live; one undo step at the end. */
        public fun moveSelection(
            dx: Float,
            dy: Float,
        ) {
            if (selection.isEmpty()) return
            preview = StrokeEdits.translate(history.current, selection, dx, dy)
            publish()
        }

        /** Copies the selection a little to the right and down. The copies become the new selection. */
        public fun duplicateSelection() {
            if (selection.isEmpty()) return
            val (next, copies) = StrokeEdits.duplicate(history.current, selection, DUPLICATE_OFFSET, DUPLICATE_OFFSET)
            commit(next, copies)
        }

        /** Deletes the selected strokes. */
        public fun deleteSelection() {
            if (selection.isEmpty()) return
            commit(StrokeEdits.delete(history.current, selection))
        }

        /** Sets the colour of the selected strokes. */
        public fun recolorSelection(argb: Int) {
            if (selection.isEmpty()) return
            // Recolouring keeps the same strokes at the same indexes, so the selection stays for more actions.
            commit(StrokeEdits.recolor(history.current, selection, argb), newSelection = selection)
        }

        /** Steps back one gesture. */
        public fun undo() {
            if (preview != null || !history.canUndo) return
            history.undo()
            selection = emptySet()
            commitSaveOnly()
        }

        /** Steps forward one gesture. */
        public fun redo() {
            if (preview != null || !history.canRedo) return
            history.redo()
            selection = emptySet()
            commitSaveOnly()
        }

        /** Opens the next page, if there is one. */
        public fun nextPage() {
            if (preview != null || pageNumber >= pageCount) return
            val target = pageNumber + 1
            enqueue { openPage(target) }
        }

        /** Opens the previous page, if there is one. */
        public fun previousPage() {
            if (preview != null || pageNumber <= 1) return
            val target = pageNumber - 1
            enqueue { openPage(target) }
        }

        /** Adds a page with [template] at the end and opens it. */
        public fun addPage(template: PageTemplate) {
            val id = noteId ?: return
            if (isPdf) return
            if (preview != null) return
            enqueue {
                when (val outcome = pages.addPage(id, template)) {
                    is Outcome.Success -> {
                        pageCount = outcome.value
                        openPage(outcome.value)
                    }
                    is Outcome.Failure -> fail(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Deletes the open page. The screen asks for confirmation first. A note keeps at least one page. */
        public fun deletePage(number: Int = pageNumber) {
            val id = noteId ?: return
            if (isPdf) return
            if (preview != null || pageCount < 2 || number !in 1..pageCount) return
            enqueue {
                when (val outcome = pages.deletePage(id, number)) {
                    is Outcome.Success -> {
                        pageCount = outcome.value
                        openPage(minOf(number, pageCount))
                        if (pageListOpen) loadThumbnails()
                    }
                    is Outcome.Failure -> reportFailure(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Copies the open page to the slot after it and opens the copy. */
        public fun duplicatePage(number: Int = pageNumber) {
            val id = noteId ?: return
            if (isPdf) return
            if (preview != null || number !in 1..pageCount) return
            enqueue {
                when (val outcome = pages.duplicatePage(id, number)) {
                    is Outcome.Success -> {
                        pageCount = outcome.value
                        openPage(number + 1)
                        if (pageListOpen) loadThumbnails()
                    }
                    is Outcome.Failure -> reportFailure(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Opens page [number] (1-based), if it exists. */
        public fun goToPage(number: Int) {
            if (preview != null || number == pageNumber || number !in 1..pageCount) return
            enqueue { openPage(number) }
        }

        /** Moves page [from] to position [to] (both 1-based). */
        public fun movePage(
            from: Int,
            to: Int,
        ) {
            val id = noteId
            if (id == null || isPdf || preview != null) return
            if (from == to || !validPage(from) || !validPage(to)) return
            enqueue {
                when (val outcome = pages.movePage(id, from, to)) {
                    is Outcome.Success -> {
                        openPage(pageAfterMove(pageNumber, from, to))
                        if (pageListOpen) loadThumbnails()
                    }
                    is Outcome.Failure -> reportFailure(outcome.reason)
                    Outcome.Loading -> Unit
                }
            }
        }

        /** Opens the page list with thumbnails. Pending ink is saved first so the thumbnails are current. */
        public fun openPageList() {
            if (pageListOpen) return
            pageListOpen = true
            enqueue {
                loadThumbnails()
                publish()
            }
        }

        /** Closes the page list. */
        public fun closePageList() {
            pageListOpen = false
            thumbnails = emptyList()
            publish()
        }

        /**
         * Closes the PDF file of the note, if it is open. Called when the screen closes. Pages render again on
         * demand.
         */
        public fun closeDocument() {
            val id = noteId ?: return
            if (isPdf) enqueue { pages.releasePdf(id) }
        }

        /** Saves pending ink now. Called when the app goes to the background and when the screen closes. */
        public fun flush() {
            flushNow()
        }

        private fun commit(
            next: List<InkStroke>,
            newSelection: Set<Int>? = null,
        ) {
            history.record(next)
            preview = null
            selection = newSelection ?: emptySet()
            schedule()
            publish()
        }

        /** Undo and redo change the strokes, so they save. */
        private fun commitSaveOnly() {
            schedule()
            publish()
        }

        /** Saves after [SAVE_PAUSE_MS] without another change. Each change replaces the pending save. */
        private fun schedule() {
            val id = noteId ?: return
            pendingWrite = PendingWrite(id, pageNumber, history.current)
            pendingJob?.cancel()
            pendingJob =
                viewModelScope.launch {
                    delay(SAVE_PAUSE_MS)
                    pendingJob = null
                    sendPending()
                }
        }

        private fun flushNow() {
            pendingJob?.cancel()
            pendingJob = null
            sendPending()
        }

        private fun sendPending() {
            val write = pendingWrite ?: return
            pendingWrite = null
            work.trySend { writeInk(write) }
        }

        /** The PDF page as an image, or null when it cannot be rendered. The page shows blank with a message then. */
        private suspend fun renderPdf(
            id: NodeId,
            number: Int,
        ): ImageBitmap? = (pages.renderPdfPage(id, number) as? Outcome.Success)?.value?.asImageBitmap()

        /** Runs [job] after any pending save, so the job never sees ink that has not reached the disk. */
        private fun enqueue(job: suspend () -> Unit) {
            flushNow()
            work.trySend(job)
        }

        private suspend fun loadThumbnails() {
            val id = noteId ?: return
            thumbnails =
                (1..pageCount).mapNotNull { number ->
                    (pages.loadPage(id, number) as? Outcome.Success)?.value
                }
        }

        /** Reads page [number] and resets the undo history and selection to its strokes. */
        private suspend fun openPage(number: Int) {
            val id = noteId ?: return
            when (val outcome = pages.loadPage(id, number)) {
                is Outcome.Success -> {
                    pageNumber = number
                    pageTemplate = outcome.value.template
                    history = InkHistory(outcome.value.strokes)
                    pdfPage = if (isPdf) renderPdf(id, number) else null
                    pdfFailed = isPdf && pdfPage == null
                    preview = null
                    selection = emptySet()
                    saveFailed = false
                    notice = null
                    publish()
                }
                is Outcome.Failure -> fail(outcome.reason)
                Outcome.Loading -> Unit
            }
        }

        private suspend fun writeInk(write: PendingWrite) {
            saveFailed =
                when (pages.saveInk(write.noteId, write.page, write.strokes)) {
                    is Outcome.Success -> false
                    else -> true
                }
            publish()
        }

        /** Shows that a page change did not happen. The current page stays open. */
        private fun reportFailure(reason: FailureReason) {
            notice = reason
            publish()
        }

        private fun validPage(number: Int): Boolean = number in 1..pageCount

        /** Where page [page] ends up after page [from] moves to position [to]. */
        private fun pageAfterMove(
            page: Int,
            from: Int,
            to: Int,
        ): Int =
            when {
                page == from -> to
                from < to && page in (from + 1)..to -> page - 1
                from > to && page in to until from -> page + 1
                else -> page
            }

        private fun fail(reason: FailureReason) {
            mutable.value = EditorUiState.Failed(reason)
        }

        private fun publish() {
            val title = loadedTitle ?: return
            if (pageNumber == 0) return
            val busy = preview != null
            mutable.value =
                EditorUiState.Ready(
                    title = title,
                    pdfPage = pdfPage,
                    pdfFailed = pdfFailed,
                    editablePages = !isPdf,
                    strokes = preview ?: history.current,
                    tool = tool,
                    pen = pen,
                    widthStep = widthStep,
                    pressureEnabled = pressureEnabled,
                    colorArgb = colorArgb,
                    recentColors = recentColors,
                    eraserStep = eraserStep,
                    ruler = ruler,
                    selection = selection,
                    canUndo = !busy && history.canUndo,
                    canRedo = !busy && history.canRedo,
                    page = pageNumber,
                    pageCount = pageCount,
                    template = pageTemplate,
                    saveFailed = saveFailed,
                    thumbnails = thumbnails,
                    pageListOpen = pageListOpen,
                    notice = notice,
                    fingerDraws = appSettings.settings.value.fingerDrawing,
                )
        }

        private class PendingWrite(
            val noteId: NodeId,
            val page: Int,
            val strokes: List<InkStroke>,
        )

        private companion object {
            /** Pause after the last change before saving. */
            const val SAVE_PAUSE_MS = 500L
            const val MIN_LASSO_POINTS = 3
            const val RECENT_COLOR_COUNT = 6
            const val DUPLICATE_OFFSET = 5f * (PageGeometry.UNITS_PER_MM)
            const val DEFAULT_WIDTH_STEP = 2
            const val DEFAULT_ERASER_STEP = 1
            val ERASER_RADII = listOf(4f, 8f, 16f)

            fun List<Pair<Float, Float>>.isTiny(): Boolean {
                val xs = map { it.first }
                val ys = map { it.second }
                return (xs.max() - xs.min()) < MIN_LASSO_EXTENT && (ys.max() - ys.min()) < MIN_LASSO_EXTENT
            }

            const val MIN_LASSO_EXTENT = 3f
        }
    }

/** Tools the canvas can use. */
public enum class InkTool { PEN, STROKE_ERASER, PIXEL_ERASER, LASSO, RULER }

/** States of the editor screen. */
public sealed interface EditorUiState {
    /** The note is being read. */
    public data object Loading : EditorUiState

    /**
     * The note was read. [title] is shown in the top bar and [strokes] are drawn on the canvas. [page] is the
     * 1-based page number out of [pageCount]. [saveFailed] is true when the last save did not reach the disk.
     * [thumbnails] holds every page while [pageListOpen] is true. [notice] is set when a page change was refused.
     */
    public data class Ready(
        public val title: String,
        public val strokes: List<InkStroke>,
        public val tool: InkTool,
        public val pen: PenType,
        public val widthStep: Int,
        public val pressureEnabled: Boolean,
        public val colorArgb: Int,
        public val recentColors: List<Int>,
        public val eraserStep: Int,
        public val ruler: Ruler,
        public val selection: Set<Int>,
        public val canUndo: Boolean,
        public val canRedo: Boolean,
        public val page: Int,
        public val pageCount: Int,
        public val template: PageTemplate,
        public val saveFailed: Boolean,
        public val thumbnails: List<InkPage>,
        public val pageListOpen: Boolean,
        public val notice: FailureReason?,
        /** The PDF page as an image. Null for a handwritten page or when the page could not be rendered. */
        public val pdfPage: ImageBitmap?,
        /** True when a PDF page could not be rendered. The screen says so. */
        public val pdfFailed: Boolean,
        /** False for a PDF note: its pages cannot be added, copied, moved, or deleted. */
        public val editablePages: Boolean,
        /** True when a finger draws instead of panning (Settings). Pen and palm rules still apply. */
        public val fingerDraws: Boolean = false,
    ) : EditorUiState

    /** The note could not be read. [reason] is kept for tests and is not shown raw. */
    public data class Failed(
        public val reason: FailureReason,
    ) : EditorUiState
}
