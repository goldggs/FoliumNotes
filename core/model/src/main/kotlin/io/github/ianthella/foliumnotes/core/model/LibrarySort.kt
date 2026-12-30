package io.github.ianthella.foliumnotes.core.model

/** Ordering for library entries. Ties are broken by id so the order is stable. */
public object LibrarySort {
    /** Orders folders by [order]. */
    public fun folders(
        folders: List<Folder>,
        order: SortOrder,
    ): List<Folder> =
        folders.sortedWith(comparatorFor(order, { it.name }, { it.created }, { it.modified }, { it.id.value }))

    /** Orders notes by [order]. */
    public fun notes(
        notes: List<Note>,
        order: SortOrder,
    ): List<Note> =
        notes.sortedWith(comparatorFor(order, { it.title }, { it.created }, { it.modified }, { it.id.value }))

    private fun <T> comparatorFor(
        order: SortOrder,
        name: (T) -> String,
        created: (T) -> Long,
        modified: (T) -> Long,
        id: (T) -> String,
    ): Comparator<T> {
        val byName = Comparator<T> { a, b -> String.CASE_INSENSITIVE_ORDER.compare(name(a), name(b)) }
        val byId = Comparator<T> { a, b -> id(a).compareTo(id(b)) }
        return when (order) {
            SortOrder.NAME -> byName.then(byId)
            SortOrder.DATE_CREATED ->
                Comparator<T> { a, b -> created(b).compareTo(created(a)) }.then(byName).then(byId)
            SortOrder.DATE_MODIFIED ->
                Comparator<T> { a, b -> modified(b).compareTo(modified(a)) }.then(byName).then(byId)
        }
    }
}
