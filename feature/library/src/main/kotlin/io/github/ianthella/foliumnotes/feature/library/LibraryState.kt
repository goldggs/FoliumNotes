package io.github.ianthella.foliumnotes.feature.library

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.Note

/** Every state the library screen can show. The UI must handle each one. */
public sealed interface LibraryState {
    /** Data is being read from storage. */
    public data object Loading : LibraryState

    /** The current folder has nothing in it. [folderName] is null at the library root. */
    public data class Empty(
        public val folderName: String?,
    ) : LibraryState

    /** The folder has folders and notes to list. */
    public data class Content(
        public val folders: List<Folder>,
        public val notes: List<Note>,
    ) : LibraryState

    /** Reading the library failed. The reason maps to a plain message. */
    public data class Error(
        public val reason: FailureReason,
    ) : LibraryState
}
