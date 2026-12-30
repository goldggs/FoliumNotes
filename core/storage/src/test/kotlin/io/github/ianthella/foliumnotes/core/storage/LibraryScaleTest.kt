package io.github.ianthella.foliumnotes.core.storage

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.common.SystemTimeSource
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import io.github.ianthella.foliumnotes.core.model.SearchScope
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Scale check from Phase 1: 5,000 notes listed and searched. The fixture is written directly
 * (no fsync per file) so the test stays fast. The budgets are generous because CI runners are slow;
 * they catch accidental quadratic work, not small regressions.
 */
class LibraryScaleTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val noteCount = 5_000

    @Test
    fun listsAndSearchesFiveThousandNotesWithinBudget() {
        writeFixture(temp.root)
        val store = LibraryStore(temp.root, SystemTimeSource, InMemoryLibraryIndex())

        val loadStart = System.nanoTime()
        val contents = store.contents(null).valueOrFail()
        val loadMillis = (System.nanoTime() - loadStart) / 1_000_000
        assertThat(contents.notes).hasSize(noteCount)

        // Titles are "Topic $i lecture notes". Case-insensitive "topic 42" matches i = 42,
        // 420 to 429, and 4200 to 4299: 1 + 10 + 100 = 111 notes.
        val searchStart = System.nanoTime()
        val results = store.search("topic 42", SearchScope.WholeLibrary).valueOrFail()
        val searchMillis = (System.nanoTime() - searchStart) / 1_000_000
        assertThat(results.notes).hasSize(111)

        val warmStart = System.nanoTime()
        store.contents(null)
        val warmMillis = (System.nanoTime() - warmStart) / 1_000_000

        assertThat(loadMillis).isLessThan(15_000L)
        assertThat(searchMillis).isLessThan(2_000L)
        assertThat(warmMillis).isLessThan(1_000L)
    }

    private fun <T> Outcome<T>.valueOrFail(): T {
        check(this is Outcome.Success) { "Expected success but was $this" }
        return value
    }

    private fun writeFixture(root: File) {
        root.mkdirs()
        File(root, "format.json").writeText(encodeFormat())
        File(root, "folders").mkdirs()
        val now = 1_700_000_000_000L
        for (i in 0 until noteCount) {
            val note =
                Note(
                    id = NodeId("note-$i"),
                    folderId = null,
                    title = "Topic $i lecture notes",
                    kind = NoteKind.HANDWRITTEN,
                    created = now + i,
                    modified = now + i,
                )
            val dir = File(root, "notes/${note.id.value}")
            dir.mkdirs()
            File(dir, "note.json").writeText(encodeNote(note))
        }
    }
}
