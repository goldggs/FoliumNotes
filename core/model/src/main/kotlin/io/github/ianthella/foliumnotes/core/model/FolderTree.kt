package io.github.ianthella.foliumnotes.core.model

/** Pure rules about how folders nest. No I/O. */
public object FolderTree {
    /** Ids of the folder [rootId] and every folder below it. */
    public fun subtreeIds(
        folders: Collection<Folder>,
        rootId: NodeId,
    ): Set<NodeId> {
        val children = folders.groupBy { it.parentId }
        val result = LinkedHashSet<NodeId>()
        val queue = ArrayDeque<NodeId>()
        queue.addLast(rootId)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (result.add(id)) {
                children[id].orEmpty().forEach { queue.addLast(it.id) }
            }
        }
        return result
    }

    /** Folders from the library root down to [id], inclusive. Empty for null or an unknown id. */
    public fun path(
        folders: Collection<Folder>,
        id: NodeId?,
    ): List<Folder> {
        if (id == null) return emptyList()
        val byId = folders.associateBy { it.id }
        val result = ArrayDeque<Folder>()
        val seen = HashSet<NodeId>()
        var current: Folder? = byId[id]
        while (current != null && seen.add(current.id)) {
            result.addFirst(current)
            current = current.parentId?.let { byId[it] }
        }
        return result.toList()
    }

    /**
     * Folders that [movingId] may be moved into: every folder except itself and its descendants.
     * A null [movingId] means a note is moving, so every folder is a valid destination.
     */
    public fun validDestinations(
        folders: Collection<Folder>,
        movingId: NodeId?,
    ): List<Folder> {
        if (movingId == null) return folders.toList()
        val excluded = subtreeIds(folders, movingId)
        return folders.filterNot { it.id in excluded }
    }

    /** True when moving [id] under [newParent] would put it inside itself. */
    public fun isInvalidMove(
        folders: Collection<Folder>,
        id: NodeId,
        newParent: NodeId?,
    ): Boolean = newParent != null && newParent in subtreeIds(folders, id)
}
