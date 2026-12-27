package io.github.goldggs.foliumnotes.core.model

/** A folder in the library. Folders nest to any depth. */
public data class Folder(
    val id: NodeId,
    val parentId: NodeId?,
    val name: String,
    val created: Long,
    val modified: Long,
)

/** A note or an imported PDF in the library. */
public data class Note(
    val id: NodeId,
    val folderId: NodeId,
    val title: String,
    val kind: NoteKind,
    val created: Long,
    val modified: Long,
)

/** What a library entry contains. */
public enum class NoteKind { HANDWRITTEN, PDF }

/** Library sort options (spec 6.1). */
public enum class SortOrder { NAME, DATE_CREATED, DATE_MODIFIED }
