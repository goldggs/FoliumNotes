package io.github.goldggs.foliumnotes.core.storage

import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.ink.InkPage
import io.github.goldggs.foliumnotes.core.ink.InkPoint
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import io.github.goldggs.foliumnotes.core.model.NodeId
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PageStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val note = NodeId("note-1")

    private fun noteFolder(): File =
        File(temp.root, "notes/${note.value}").also {
            it.mkdirs()
            File(it, "note.json").writeText("{\"format\":\"foliumnotes-note\",\"version\":1}")
        }

    private fun pages(index: InMemoryLibraryIndex = InMemoryLibraryIndex()) = PageStore(temp.root, index)

    private fun stroke(vararg xs: Float) =
        InkStroke(
            penId = 2,
            colorArgb = 0xFF0055AA.toInt(),
            width = 7f,
            points = xs.mapIndexed { i, x -> InkPoint(x, x * 2f, 0.5f + i / 10f, 1_000L + i) },
        )

    private fun <T> Outcome<T>.valueOrFail(): T {
        check(this is Outcome.Success) { "Expected success but was $this" }
        return value
    }

    private fun <T> Outcome<T>.reasonOrFail(): FailureReason {
        check(this is Outcome.Failure) { "Expected failure but was $this" }
        return reason
    }

    @Test
    fun addedPageIsBlankAndIndexKeepsItsCount() {
        noteFolder()
        val index = InMemoryLibraryIndex()
        val store = pages(index)
        assertThat(store.addPage(note, PageTemplate.LINED).valueOrFail()).isEqualTo(1)
        assertThat(store.addPage(note, PageTemplate.GRID).valueOrFail()).isEqualTo(2)
        assertThat(index.pageCountOf(note)).isEqualTo(2)
        val first = store.loadPage(note, 1).valueOrFail()
        assertThat(first).isEqualTo(InkPage("1", PageTemplate.LINED, emptyList()))
        assertThat(store.loadPage(note, 2).valueOrFail().template).isEqualTo(PageTemplate.GRID)
    }

    @Test
    fun strokesSavedOnOnePageLoadBackOnThatPage() {
        noteFolder()
        val store = pages()
        store.addPage(note, PageTemplate.BLANK).valueOrFail()
        store.addPage(note, PageTemplate.BLANK).valueOrFail()
        val strokes = listOf(stroke(1f, 2f, 3f), stroke(10f, 20f))
        store.saveInk(note, 2, strokes).valueOrFail()
        assertThat(store.loadPage(note, 2).valueOrFail().strokes).isEqualTo(strokes)
        assertThat(store.loadPage(note, 1).valueOrFail().strokes).isEmpty()
    }

    @Test
    fun inkSurvivesARestart() {
        noteFolder()
        val strokes = listOf(stroke(1f, 2f, 3f, 4f), stroke(5f, 6f))
        val before = pages()
        before.addPage(note, PageTemplate.DOTTED).valueOrFail()
        before.saveInk(note, 1, strokes).valueOrFail()

        // A new store with a new, empty index: everything must come back from the files.
        val after = pages(InMemoryLibraryIndex())
        assertThat(after.pageCount(note).valueOrFail()).isEqualTo(1)
        val page = after.loadPage(note, 1).valueOrFail()
        assertThat(page.strokes).isEqualTo(strokes)
        assertThat(page.template).isEqualTo(PageTemplate.DOTTED)
    }

    @Test
    fun missingPageOrNoteIsNotFound() {
        val store = pages()
        assertThat(store.pageCount(note).reasonOrFail()).isEqualTo(FailureReason.NOT_FOUND)
        assertThat(store.loadPage(note, 1).reasonOrFail()).isEqualTo(FailureReason.NOT_FOUND)
        assertThat(store.addPage(note, PageTemplate.BLANK).reasonOrFail()).isEqualTo(FailureReason.NOT_FOUND)
        noteFolder()
        assertThat(store.pageCount(note).valueOrFail()).isEqualTo(0)
        assertThat(store.saveInk(note, 3, emptyList()).reasonOrFail()).isEqualTo(FailureReason.NOT_FOUND)
    }

    @Test
    fun damagedInkFailsAndIsKept() {
        noteFolder()
        val store = pages()
        store.addPage(note, PageTemplate.BLANK).valueOrFail()
        val inkFolder = File(temp.root, "notes/${note.value}/ink").also { it.mkdirs() }
        val ink = File(inkFolder, "1.bin")
        val damaged = byteArrayOf(0x46, 0x4E, 0x49, 0x4B, 0x01)
        ink.writeBytes(damaged)

        assertThat(store.loadPage(note, 1).reasonOrFail()).isEqualTo(FailureReason.UNREADABLE)
        assertThat(ink.readBytes()).isEqualTo(damaged)
    }

    @Test
    fun newerPageVersionIsRefusedAndKept() {
        noteFolder()
        val pagesDir = File(temp.root, "notes/${note.value}/pages").also { it.mkdirs() }
        val file = File(pagesDir, "1.json")
        file.writeText("{\"format\":\"foliumnotes-page\",\"version\":99,\"template\":\"blank\"}")
        assertThat(pages().loadPage(note, 1).reasonOrFail()).isEqualTo(FailureReason.UNSUPPORTED_VERSION)
        assertThat(file.readText()).contains("\"version\":99")
    }

    @Test
    fun unknownTemplateReadsAsBlank() {
        noteFolder()
        val pagesDir = File(temp.root, "notes/${note.value}/pages").also { it.mkdirs() }
        File(pagesDir, "1.json").writeText("{\"format\":\"foliumnotes-page\",\"version\":1,\"template\":\"sketchy\"}")
        assertThat(pages().loadPage(note, 1).valueOrFail().template).isEqualTo(PageTemplate.BLANK)
    }
}
