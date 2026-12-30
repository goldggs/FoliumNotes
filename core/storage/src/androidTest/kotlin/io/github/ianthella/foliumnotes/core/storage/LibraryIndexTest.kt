package io.github.ianthella.foliumnotes.core.storage

import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.common.SystemTimeSource
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import io.github.ianthella.foliumnotes.core.model.SearchScope
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.UUID

/** Room index behavior on a device or emulator (spec 7.4). Each test uses its own library folder and index file. */
class LibraryIndexTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "test-index-${UUID.randomUUID()}.db"
    private val root = File(context.cacheDir, "test-library-${UUID.randomUUID()}")
    private var counter = 0

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
        root.deleteRecursively()
    }

    private fun store(): LibraryStore =
        LibraryStore(
            root = root,
            time = SystemTimeSource,
            index = RoomLibraryIndex(context, dbName),
            newId = { "id-${++counter}" },
        )

    private fun <T> Outcome<T>.valueOrFail(): T {
        check(this is Outcome.Success) { "Expected success but was $this" }
        return value
    }

    @Test
    fun listingIsRebuiltFromFilesAfterIndexIsDeleted() {
        val first = store()
        val folder = first.createFolder(null, "Biology").valueOrFail()
        first.createNote(folder.id, "Cells").valueOrFail()

        context.deleteDatabase(dbName)

        val reopened = store()
        val contents = reopened.contents(folder.id).valueOrFail()
        assertThat(contents.notes.map { it.title }).containsExactly("Cells")
        assertThat(File(root, "folders/${folder.id.value}/folder.json").isFile).isTrue()
    }

    @Test
    fun searchRespectsFolderScope() {
        val s = store()
        val outer = s.createFolder(null, "Outer").valueOrFail()
        val inner = s.createFolder(outer.id, "Inner").valueOrFail()
        s.createNote(outer.id, "Topic one").valueOrFail()
        s.createNote(inner.id, "Topic two").valueOrFail()
        s.createNote(null, "Topic three").valueOrFail()
        s.createFolder(outer.id, "Topic folder").valueOrFail()

        val scoped = s.search("topic", SearchScope.WithinFolder(outer.id)).valueOrFail()
        assertThat(scoped.notes.map { it.title }).containsExactly("Topic one", "Topic two")
        assertThat(scoped.folders.map { it.name }).containsExactly("Topic folder")

        val whole = s.search("TOPIC", SearchScope.WholeLibrary).valueOrFail()
        assertThat(whole.notes).hasSize(3)
    }

    @Test
    fun foldersAddedOutsideTheAppAppearAfterReopen() {
        val first = store()
        val folder = first.createFolder(null, "Known").valueOrFail()
        assertThat(first.contents(null).valueOrFail().folders).hasSize(1)

        val note = Note(NodeId("outside-1"), folder.id, "Added outside", NoteKind.HANDWRITTEN, 1L, 1L)
        val dir = File(root, "notes/outside-1").apply { mkdirs() }
        File(dir, "note.json").writeText(encodeNote(note))

        val reopened = store()
        val notes = reopened.contents(folder.id).valueOrFail().notes
        assertThat(notes.map { it.title }).containsExactly("Added outside")
    }

    @Test
    fun fiveThousandNotesListAndSearchThroughTheIndex() {
        val now = 1_700_000_000_000L
        for (i in 0 until 5_000) {
            val note =
                Note(NodeId("note-$i"), null, "Topic $i lecture notes", NoteKind.HANDWRITTEN, now + i, now + i)
            val dir = File(root, "notes/note-$i").apply { mkdirs() }
            File(dir, "note.json").writeText(encodeNote(note))
        }
        File(root, "folders").mkdirs()

        val s = store()
        val loadStart = System.nanoTime()
        val contents = s.contents(null).valueOrFail()
        val loadMillis = (System.nanoTime() - loadStart) / 1_000_000
        assertThat(contents.notes).hasSize(5_000)

        val searchStart = System.nanoTime()
        val results = s.search("topic 42", SearchScope.WholeLibrary).valueOrFail()
        val searchMillis = (System.nanoTime() - searchStart) / 1_000_000
        // Case-insensitive "topic 42" matches i = 42, 420 to 429, and 4200 to 4299: 111 notes.
        assertThat(results.notes).hasSize(111)

        // Load limit raised from 15 s to 20 s (D159): the emulator measured 15.36 s and 15.73 s in two runs.
        assertThat(loadMillis).isLessThan(20_000L)
        assertThat(searchMillis).isLessThan(2_000L)
    }
}
