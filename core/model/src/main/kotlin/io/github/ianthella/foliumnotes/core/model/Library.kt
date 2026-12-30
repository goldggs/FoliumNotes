package io.github.ianthella.foliumnotes.core.model

/** A folder in the library. Folders nest to any depth. [parentId] is null for folders at the library root. */
public data class Folder(
    val id: NodeId,
    val parentId: NodeId?,
    val name: String,
    val created: Long,
    val modified: Long,
)

/** A note or an imported PDF. [folderId] is null for notes at the library root. */
public data class Note(
    val id: NodeId,
    val folderId: NodeId?,
    val title: String,
    val kind: NoteKind,
    val created: Long,
    val modified: Long,
)

/** What a library entry contains. */
public enum class NoteKind { HANDWRITTEN, PDF }

/** Sort options for the library (spec 6.1). */
public enum class SortOrder { NAME, DATE_CREATED, DATE_MODIFIED }

/** How the library lays out its entries. */
public enum class ViewMode { LIST, GRID }

/** Contents of one folder, or of the library root when [folder] is null. [path] runs from the root down to [folder]. */
public data class FolderContents(
    val folder: Folder?,
    val path: List<Folder>,
    val folders: List<Folder>,
    val notes: List<Note>,
)

/** What deleting a folder removes. [subfolderCount] excludes the folder itself. */
public data class DeleteSummary(
    val subfolderCount: Int,
    val noteCount: Int,
)

/** Results of a title search. */
public data class SearchResults(
    val folders: List<Folder>,
    val notes: List<Note>,
)

/** Where a search looks. */
public sealed interface SearchScope {
    /** Every folder and note in the library. */
    public data object WholeLibrary : SearchScope

    /** Everything inside the folder with [folderId], not including the folder itself. */
    public data class WithinFolder(
        val folderId: NodeId,
    ) : SearchScope
}
