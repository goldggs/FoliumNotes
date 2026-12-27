package io.github.goldggs.foliumnotes.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.ink.InkHistory
import io.github.goldggs.foliumnotes.core.ink.InkHitTest
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.model.NodeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Loads the open note and owns its ink. Each finished gesture is one undo step. Ink is held in memory
 * for now; saving it to the note's page files is the next Phase 2 step.
 */
@HiltViewModel
public class EditorViewModel
    @Inject
    constructor(
        private val repository: LibraryRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<EditorUiState>(EditorUiState.Loading)
        private val history = InkHistory<List<InkStroke>>(emptyList())
        private var loadedTitle: String? = null
        private var tool: InkTool = InkTool.PEN

        /** Strokes of an eraser gesture in progress. Null when no erase gesture is running. */
        private var erasing: List<InkStroke>? = null

        /** What the editor screen shows. */
        public val ui: StateFlow<EditorUiState> = mutable.asStateFlow()

        /** Loads [noteId]. Calling it again reloads the title. Ink already drawn stays. */
        public fun load(noteId: NodeId) {
            viewModelScope.launch {
                mutable.value = EditorUiState.Loading
                when (val outcome = repository.note(noteId)) {
                    is Outcome.Success -> {
                        loadedTitle = outcome.value.title
                        publish()
                    }
                    is Outcome.Failure -> mutable.value = EditorUiState.Failed(outcome.reason)
                    Outcome.Loading -> mutable.value = EditorUiState.Loading
                }
            }
        }

        /** Chooses the tool for the next gesture. */
        public fun selectTool(next: InkTool) {
            tool = next
            publish()
        }

        /** Adds a finished pen stroke as one undo step. */
        public fun addStroke(stroke: InkStroke) {
            if (stroke.points.isEmpty()) return
            history.record(history.current + stroke)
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

        /** Ends an eraser gesture. Everything it removed becomes one undo step. */
        public fun endErase() {
            val finished = erasing ?: return
            erasing = null
            history.record(finished)
            publish()
        }

        /** Steps back one gesture. */
        public fun undo() {
            if (erasing != null) return
            history.undo()
            publish()
        }

        /** Steps forward one gesture. */
        public fun redo() {
            if (erasing != null) return
            history.redo()
            publish()
        }

        private fun publish() {
            val title = loadedTitle ?: return
            val busy = erasing != null
            mutable.value =
                EditorUiState.Ready(
                    title = title,
                    strokes = erasing ?: history.current,
                    tool = tool,
                    canUndo = !busy && history.canUndo,
                    canRedo = !busy && history.canRedo,
                )
        }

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

    /** The note was read. [title] is shown in the top bar and [strokes] are drawn on the canvas. */
    public data class Ready(
        public val title: String,
        public val strokes: List<InkStroke>,
        public val tool: InkTool,
        public val canUndo: Boolean,
        public val canRedo: Boolean,
    ) : EditorUiState

    /** The note could not be read. [reason] is kept for tests and is not shown raw. */
    public data class Failed(
        public val reason: FailureReason,
    ) : EditorUiState
}
