package io.github.goldggs.foliumnotes.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.data.PageRepository
import io.github.goldggs.foliumnotes.core.ink.InkHistory
import io.github.goldggs.foliumnotes.core.ink.InkHitTest
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import io.github.goldggs.foliumnotes.core.ink.PenType
import io.github.goldggs.foliumnotes.core.model.NodeId
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Loads the open note and owns its ink. Each finished gesture is one undo step, and each finished step is
 * saved to the open page's ink file (spec 7.2). Saves run one at a time, in order, so the last change always
 * wins on disk. Undo history is kept per page: moving to another page starts a new history.
 */
@Suppress("TooManyFunctions") // One ViewModel owns every editor action; split when the editor grows (D40).
@HiltViewModel
public class EditorViewModel
    @Inject
    constructor(
        private val repository: LibraryRepository,
        private val pages: PageRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<EditorUiState>(EditorUiState.Loading)
        private var history = InkHistory<List<InkStroke>>(emptyList())
        private var noteId: NodeId? = null
        private var loadedTitle: String? = null
        private var tool: InkTool = InkTool.PEN
        private var pen: PenType = PenType.BALLPOINT
        private var colorArgb: Int = InkColors.ALL.first()
        private var pageNumber: Int = 0
        private var pageCount: Int = 0
        private var pageTemplate: PageTemplate = PageTemplate.BLANK
        private var saveFailed: Boolean = false

        /** Strokes of an eraser gesture in progress. Null when no erase gesture is running. */
        private var erasing: List<InkStroke>? = null

        /** Save requests in order. One consumer writes them, so a later save never lands before an earlier one. */
        private val saves = Channel<SaveRequest>(Channel.UNLIMITED)

        /** What the editor screen shows. */
        public val ui: StateFlow<EditorUiState> = mutable.asStateFlow()

        init {
            viewModelScope.launch {
                for (request in saves) writeInk(request)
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

        /** Chooses the tool for the next gesture. */
        public fun selectTool(next: InkTool) {
            tool = next
            publish()
        }

        /** Chooses the pen for the next pen stroke. */
        public fun selectPen(next: PenType) {
            pen = next
            publish()
        }

        /** Adds a finished pen stroke as one undo step, then saves the page. */
        public fun addStroke(stroke: InkStroke) {
            if (stroke.points.isEmpty()) return
            history.record(history.current + stroke)
            persist()
            publish()
        }

        /** Removes strokes near (x, y). Called on every move of an eraser gesture; nothing is recorded yet. */
        public fun eraseAt(
            x: Float,
            y: Float,
        ) {
            val base = erasing ?: history.current
            val hits = InkHitTest.strokesNear(base, x, y, ERASE_RADIUS_PX)
            if (hits.isEmpty()) return
            erasing = base.filterIndexed { index, _ -> index !in hits }
            publish()
        }

        /** Ends an eraser gesture. Everything it removed becomes one undo step, and the page is saved. */
        public fun endErase() {
            val finished = erasing ?: return
            erasing = null
            history.record(finished)
            persist()
            publish()
        }

        /** Steps back one gesture. */
        public fun undo() {
            if (erasing != null) return
            history.undo()
            persist()
            publish()
        }

        /** Steps forward one gesture. */
        public fun redo() {
            if (erasing != null) return
            history.redo()
            persist()
            publish()
        }

        /** Opens the next page, if there is one. */
        public fun nextPage() {
            if (erasing != null || pageNumber >= pageCount) return
            viewModelScope.launch { openPage(pageNumber + 1) }
        }

        /** Opens the previous page, if there is one. */
        public fun previousPage() {
            if (erasing != null || pageNumber <= 1) return
            viewModelScope.launch { openPage(pageNumber - 1) }
        }

        /** Chooses the colour for the next pen stroke. */
        public fun selectColor(argb: Int) {
            colorArgb = argb
            publish()
        }

        /** Adds a page with [template] at the end and opens it. */
        public fun addPage(template: PageTemplate) {
            val id = noteId ?: return
            if (erasing != null) return
            viewModelScope.launch {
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

        /** Reads page [number] and resets the undo history to its strokes. */
        private suspend fun openPage(number: Int) {
            val id = noteId ?: return
            when (val outcome = pages.loadPage(id, number)) {
                is Outcome.Success -> {
                    pageNumber = number
                    pageTemplate = outcome.value.template
                    history = InkHistory(outcome.value.strokes)
                    erasing = null
                    saveFailed = false
                    publish()
                }
                is Outcome.Failure -> fail(outcome.reason)
                Outcome.Loading -> Unit
            }
        }

        private fun persist() {
            val id = noteId ?: return
            saves.trySend(SaveRequest(id, pageNumber, history.current))
        }

        private suspend fun writeInk(request: SaveRequest) {
            saveFailed =
                when (pages.saveInk(request.noteId, request.page, request.strokes)) {
                    is Outcome.Success -> false
                    else -> true
                }
            publish()
        }

        private fun fail(reason: FailureReason) {
            mutable.value = EditorUiState.Failed(reason)
        }

        private fun publish() {
            val title = loadedTitle ?: return
            if (pageNumber == 0) return
            val busy = erasing != null
            mutable.value =
                EditorUiState.Ready(
                    title = title,
                    strokes = erasing ?: history.current,
                    tool = tool,
                    pen = pen,
                    colorArgb = colorArgb,
                    canUndo = !busy && history.canUndo,
                    canRedo = !busy && history.canRedo,
                    page = pageNumber,
                    pageCount = pageCount,
                    template = pageTemplate,
                    saveFailed = saveFailed,
                )
        }

        private class SaveRequest(
            val noteId: NodeId,
            val page: Int,
            val strokes: List<InkStroke>,
        )

        private companion object {
            /** Eraser reach in canvas pixels. Big enough to hit a thin line with a finger. */
            const val ERASE_RADIUS_PX = 24f
        }
    }

/** Tools the canvas can use. */
public enum class InkTool { PEN, ERASER }

/** States of the editor screen. */
public sealed interface EditorUiState {
    /** The note is being read. */
    public data object Loading : EditorUiState

    /**
     * The note was read. [title] is shown in the top bar and [strokes] are drawn on the canvas. [page] is the
     * 1-based page number out of [pageCount]. [saveFailed] is true when the last save did not reach the disk.
     */
    public data class Ready(
        public val title: String,
        public val strokes: List<InkStroke>,
        public val tool: InkTool,
        public val pen: PenType,
        public val colorArgb: Int,
        public val canUndo: Boolean,
        public val canRedo: Boolean,
        public val page: Int,
        public val pageCount: Int,
        public val template: PageTemplate,
        public val saveFailed: Boolean,
    ) : EditorUiState

    /** The note could not be read. [reason] is kept for tests and is not shown raw. */
    public data class Failed(
        public val reason: FailureReason,
    ) : EditorUiState
}
