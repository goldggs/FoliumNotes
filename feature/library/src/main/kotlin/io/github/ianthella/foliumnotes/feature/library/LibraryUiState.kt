package io.github.ianthella.foliumnotes.feature.library

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode

/** Everything the library screen shows. The screen reads only this. */
public data class LibraryUiState(
    public val screen: LibraryState = LibraryState.Loading,
    public val folderId: NodeId? = null,
    public val path: List<Folder> = emptyList(),
    public val searchOpen: Boolean = false,
    public val query: String = "",
    public val searchArea: SearchArea = SearchArea.CURRENT_FOLDER,
    public val sort: SortOrder = SortOrder.NAME,
    public val viewMode: ViewMode = ViewMode.LIST,
    public val dialog: LibraryDialog? = null,
    public val message: LibraryMessage? = null,
    public val backupExport: BackupExport? = null,
    public val noteExport: NoteExportRequest? = null,
    /** A note the user asked to open. The host navigates to it and clears this with [LibraryViewModel.noteOpened]. */
    public val openedNote: NodeId? = null,
)

/** Where a title search looks. */
public enum class SearchArea { CURRENT_FOLDER, WHOLE_LIBRARY }

/** A folder or note the user is acting on. [parentId] is its current folder, null at the root. */
public data class LibraryTarget(
    public val id: NodeId,
    public val isFolder: Boolean,
    public val name: String,
    public val parentId: NodeId?,
)

/** Which name the input dialog is changing. */
public enum class NameKind { NEW_FOLDER, NEW_NOTE, RENAME_FOLDER, RENAME_NOTE }

/** Dialogs the library can show. At most one is open at a time. */
public sealed interface LibraryDialog {
    /** Asks for a name. [error] is the reason the last attempt was refused, if any. */
    public data class NameInput(
        public val kind: NameKind,
        public val targetId: NodeId?,
        public val initialName: String,
        public val error: FailureReason?,
    ) : LibraryDialog

    /** Confirms a delete and states what it removes. */
    public data class ConfirmDelete(
        public val target: LibraryTarget,
        public val summary: DeleteSummary,
    ) : LibraryDialog

    /** Picks a destination. The root is always offered and is not in [destinations]. */
    public data class Move(
        public val target: LibraryTarget,
        public val destinations: List<Folder>,
    ) : LibraryDialog
}

/** A folder whose backup is waiting for a save location. */
public data class BackupExport(
    public val folderId: NodeId,
    public val suggestedName: String,
)

/** A note waiting for a save location: a PDF file, or a folder for its PNG pages. */
public data class NoteExportRequest(
    public val noteId: NodeId,
    public val suggestedName: String,
    public val asPdf: Boolean,
)

/** One-off messages shown as snackbars. */
public sealed interface LibraryMessage {
    /** A backup was saved to [uri] as [name]. */
    public data class Saved(
        public val name: String,
        public val uri: android.net.Uri,
    ) : LibraryMessage

    /** [count] PNG files were written, one per page. */
    public data class PngSaved(
        public val count: Int,
    ) : LibraryMessage

    /** A backup was restored into a new folder. */
    public data object Restored : LibraryMessage

    /** A backup was refused. Nothing was changed. */
    public data class Refused(
        public val problem: io.github.ianthella.foliumnotes.core.backup.BackupProblem,
    ) : LibraryMessage

    /** An action or read failed. [reason] maps to a plain sentence. */
    public data class Failed(
        public val reason: FailureReason,
    ) : LibraryMessage
}
