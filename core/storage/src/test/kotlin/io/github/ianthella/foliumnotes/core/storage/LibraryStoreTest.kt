package io.github.ianthella.foliumnotes.core.storage

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.common.TimeSource
import io.github.ianthella.foliumnotes.core.model.FolderContents
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.SearchScope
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
        val contents = reopened.contents(folder.id).valueOrFail()
        assertThat(contents.notes.map { it.title }).containsExactly("Forces")
        assertThat(contents.path.map { it.name }).containsExactly("Physics")
    }

    @Test
    fun duplicateNamesGetNumberedSuffix() {
        val s = store()
        s.createNote(null, "Draft").valueOrFail()
        val second = s.createNote(null, "Draft").valueOrFail()
        assertThat(second.title).isEqualTo("Draft (2)")
    }

    @Test
    fun renameRefusesNameTakenBySibling() {
        val s = store()
        s.createNote(null, "Alpha").valueOrFail()
        val beta = s.createNote(null, "Beta").valueOrFail()
        assertThat(s.renameNote(beta.id, "alpha").reasonOrFail()).isEqualTo(FailureReason.NAME_TAKEN)
    }

    @Test
    fun invalidNamesAreRefused() {
        val s = store()
        assertThat(s.createFolder(null, "a/b").reasonOrFail()).isEqualTo(FailureReason.INVALID_NAME)
        assertThat(s.createFolder(null, "   ").reasonOrFail()).isEqualTo(FailureReason.INVALID_NAME)
    }

    @Test
    fun folderCannotMoveIntoItself() {
        val s = store()
        val folder = s.createFolder(null, "Loop").valueOrFail()
        assertThat(s.moveFolder(folder.id, folder.id).reasonOrFail()).isEqualTo(FailureReason.INVALID_MOVE)
    }

    @Test
    fun deletingFolderRemovesDescendantsAndReportsCounts() {
        val s = store()
        val outer = s.createFolder(null, "Outer").valueOrFail()
        val inner = s.createFolder(outer.id, "Inner").valueOrFail()
        s.createNote(inner.id, "Deep").valueOrFail()
        s.createNote(outer.id, "Shallow").valueOrFail()

        val summary = s.describeFolderDeletion(outer.id).valueOrFail()
        assertThat(summary.subfolderCount).isEqualTo(1)
        assertThat(summary.noteCount).isEqualTo(2)

        s.deleteFolder(outer.id).valueOrFail()
        assertThat(s.allFolders().valueOrFail()).isEmpty()
        assertThat(s.contents(null).valueOrFail().notes).isEmpty()
    }

    @Test
    fun duplicateCopiesNoteWithSuffix() {
        val s = store()
        val original = s.createNote(null, "Plan").valueOrFail()
        val copy = s.duplicateNote(original.id).valueOrFail()
        assertThat(copy.id).isNotEqualTo(original.id)
        assertThat(copy.title).isEqualTo("Plan (copy)")
    }

    @Test
    fun searchMatchesTitlesAndHonoursScope() {
        val s = store()
        val folder = s.createFolder(null, "Chemistry").valueOrFail()
        s.createNote(folder.id, "Acids").valueOrFail()
        s.createNote(null, "Acid rain").valueOrFail()

        val all = s.search("acid", SearchScope.WholeLibrary).valueOrFail()
        assertThat(all.notes.map { it.title }).containsExactly("Acids", "Acid rain")

        val scoped = s.search("acid", SearchScope.WithinFolder(folder.id)).valueOrFail()
        assertThat(scoped.notes.map { it.title }).containsExactly("Acids")
    }

    @Test
    fun unknownFolderReportsNotFound() {
        val s = store()
        assertThat(s.contents(NodeId("nope")).reasonOrFail()).isEqualTo(FailureReason.NOT_FOUND)
    }

    @Test
    fun corruptFileIsSkippedNotDeleted() {
        val s = store()
        val note = s.createNote(null, "Keep").valueOrFail()
        val broken = File(temp.root, "notes/broken-id")
        broken.mkdirs()
        File(broken, "note.json").writeText("{ not json")

        val notes = store().contents(null).valueOrFail().notes
        assertThat(notes.map { it.id }).containsExactly(note.id)
        assertThat(File(broken, "note.json").isFile).isTrue()
    }

    @Test
    fun rebuildNeverDeletesSourceFiles() {
        val first = store()
        val folder = first.createFolder(null, "History").valueOrFail()
        first.createNote(folder.id, "Rome").valueOrFail()
        first.createNote(null, "Loose").valueOrFail()
        val before = snapshotFiles()

        // A brand-new index starts stale, so opening forces a full rebuild from the files.
        val reopened = store()
        val inFolder = titlesOf(reopened.contents(folder.id))
        val loose = titlesOf(reopened.contents(null))
        assertThat(inFolder).containsExactly("Rome")
        assertThat(loose).containsExactly("Loose")

        assertThat(snapshotFiles()).isEqualTo(before)
    }

    private fun titlesOf(result: Outcome<FolderContents>): List<String> {
        val contents = result.valueOrFail()
        return contents.notes.map { it.title }
    }

    /** Every file under the library root with its exact bytes, so any delete or rewrite shows up. */
    private fun snapshotFiles(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        for (file in temp.root.walkTopDown()) {
            if (file.isFile) result[file.relativeTo(temp.root).path] = file.readText(Charsets.UTF_8)
        }
        return result
    }

    @Test
    fun newerFormatVersionIsRefusedAndFilesKept() {
        temp.root.mkdirs()
        File(temp.root, "format.json").writeText("""{"format":"foliumnotes-library","version":99}""")
        assertThat(store().contents(null).reasonOrFail()).isEqualTo(FailureReason.UNSUPPORTED_VERSION)
        assertThat(File(temp.root, "format.json").readText()).contains("99")
    }
}
