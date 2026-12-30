package io.github.ianthella.foliumnotes.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibrarySortTest {
    private fun note(
        id: String,
        title: String,
        created: Long,
        modified: Long,
    ) = Note(NodeId(id), null, title, NoteKind.HANDWRITTEN, created, modified)

    private val notes =
        listOf(
            note("a", "banana", created = 1L, modified = 30L),
            note("b", "Apple", created = 3L, modified = 10L),
            note("c", "cherry", created = 2L, modified = 20L),
        )

    @Test
    fun nameSortIgnoresCase() {
        assertThat(LibrarySort.notes(notes, SortOrder.NAME).map { it.title })
            .containsExactly("Apple", "banana", "cherry")
            .inOrder()
    }

    @Test
    fun dateCreatedSortsNewestFirst() {
        assertThat(LibrarySort.notes(notes, SortOrder.DATE_CREATED).map { it.id.value })
            .containsExactly("b", "c", "a")
            .inOrder()
    }

    @Test
    fun dateModifiedSortsNewestFirst() {
        assertThat(LibrarySort.notes(notes, SortOrder.DATE_MODIFIED).map { it.id.value })
            .containsExactly("a", "c", "b")
            .inOrder()
    }

    @Test
    fun equalKeysFallBackToIdSoOrderIsStable() {
        val same = listOf(note("z", "Same", 1L, 1L), note("m", "Same", 1L, 1L))
        assertThat(LibrarySort.notes(same, SortOrder.DATE_MODIFIED).map { it.id.value })
            .containsExactly("m", "z")
            .inOrder()
    }
}
