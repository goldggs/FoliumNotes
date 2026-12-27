package io.github.goldggs.foliumnotes.core.storage

import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.common.TimeSource
import io.github.goldggs.foliumnotes.core.model.NodeId
import io.github.goldggs.foliumnotes.core.model.SearchScope
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LibraryStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private var clock = 1_000L
    private var counter = 0

    private fun store(root: File = temp.root) =
        LibraryStore(
            root = root,
            time = TimeSource { clock },
            index = InMemoryLibraryIndex(),
            newId = { "id-${++counter}" },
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
    fun createsFolderAndNoteFilesOnDisk() {
        val s = store()
        val folder = s.createFolder(null, "Biology").valueOrFail()
        val note = s.createNote(folder.id, "Cells").valueOrFail()

        assertThat(File(temp.root, "folders/${folder.id.value}/folder.json").isFile).isTrue()
        assertThat(File(temp.root, "notes/${note.id.value}/note.json").isFile).isTrue()
        assertThat(File(temp.root, "format.json").isFile).isTrue()
    }

    @Test
    fun libraryReloadsFromFilesWithoutMemory() {
        val first = store()
        val folder = first.createFolder(null, "Physics").valueOrFail()
        first.createNote(folder.id, "Forces").valueOrFail()

        val reopened = store()
        val inFolder = reopened.contents(folder.id).valueOrFail().notes.map { it.title }
        val loose = reopened.contents(null).valueOrFail().notes.map { it.title }
        assertThat(inFolder).containsExactly("Rome")
        assertThat(loose).containsExactly("Loose")

        assertThat(snapshotFiles()).isEqualTo(before)
    }

    /** Every file under the library root with its exact bytes, so any delete or rewrite shows up. */
    private fun snapshotFiles(): Map<String, String> =
        temp.root
            .walkTopDown()
            .filter { it.isFile }
            .associate { it.relativeTo(temp.root).path to it.readText(Charsets.UTF_8) }

    @Test
    fun newerFormatVersionIsRefusedAndFilesKept() {
        temp.root.mkdirs()
        File(temp.root, "format.json").writeText("""{"format":"foliumnotes-library","version":99}""")
        assertThat(store().contents(null).reasonOrFail()).isEqualTo(FailureReason.UNSUPPORTED_VERSION)
        assertThat(File(temp.root, "format.json").readText()).contains("99")
    }
}
