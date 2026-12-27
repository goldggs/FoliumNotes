package io.github.goldggs.foliumnotes.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.model.NodeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Loads the note that is open. The drawing canvas arrives in Phase 2. */
@HiltViewModel
public class EditorViewModel
    @Inject
    constructor(
        private val repository: LibraryRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<EditorUiState>(EditorUiState.Loading)

        /** What the editor screen shows. */
        public val ui: StateFlow<EditorUiState> = mutable.asStateFlow()

        /** Loads [noteId]. Calling it again reloads the note. */
        public fun load(noteId: NodeId) {
            viewModelScope.launch {
                mutable.value = EditorUiState.Loading
                mutable.value =
                    when (val outcome = repository.note(noteId)) {
                        is Outcome.Success -> EditorUiState.Ready(outcome.value.title)
                        is Outcome.Failure -> EditorUiState.Failed(outcome.reason)
                        Outcome.Loading -> EditorUiState.Loading
                    }
            }
        }
    }

/** States of the editor screen. */
public sealed interface EditorUiState {
    /** The note is being read. */
    public data object Loading : EditorUiState

    /** The note was read. [title] is shown in the top bar. */
    public data class Ready(
        public val title: String,
    ) : EditorUiState

    /** The note could not be read. [reason] is kept for tests and is not shown raw. */
    public data class Failed(
        public val reason: FailureReason,
    ) : EditorUiState
}
