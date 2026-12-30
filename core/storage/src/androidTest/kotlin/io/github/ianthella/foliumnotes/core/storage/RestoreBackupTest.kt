package io.github.ianthella.foliumnotes.core.storage

import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.backup.BackupProblem
import io.github.ianthella.foliumnotes.core.backup.BackupReader
import io.github.ianthella.foliumnotes.core.backup.BackupResult
import io.github.ianthella.foliumnotes.core.backup.BackupWriter
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.common.SystemTimeSource
import io.github.ianthella.foliumnotes.core.model.NodeId
import org.junit.After
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Export and restore through the real store and Room index on a device (spec 7.3, acceptance: a .fnbackup round trip
 * restores ink and page data exactly, and an interrupted import leaves the library unchanged).
 */
class RestoreBackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "restore-index-${UUID.randomUUID()}.db"
    private val root = File(context.cacheDir, "restore-library-${UUID.randomUUID()}")
    private var counter = 0

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
        root.deleteRecursively()
    }

    private fun store(newId: () -> String = { "id-${++counter}" }): LibraryStore =
        LibraryStore(
            root = root,
            time = SystemTimeSource,
            index = RoomLibraryIndex(context, dbName),
            newId = newId,
        )

    private fun <T> Outcome<T>.valueOrFail(): T {
        check(this is Outcome.Success) { "Expected success but was $this" }
        return value
    }

    private fun inkFile(noteId: NodeId): File = File(root, "notes/${noteId.value}/ink/1.bin")

    /** Writes the archive and reads it back, as the app does between export and import. */
    private fun throughArchive(files: Map<String, ByteArray>): Map<String, ByteArray> {
        val out = ByteArrayOutputStream()
        BackupWriter.write(files, appVersion = "test", createdAt = "2026-12-27T00:00:00Z", out = out)
        val read = BackupReader.read(ByteArrayInputStream(out.toByteArray()))
        check(read is BackupResult.Valid) { "The archive did not validate: $read" }
        return read.files
    }

    @Test
    fun aRoundTripRestoresInkExactlyUnderNewIds() {
        val s = store()
        val folder = s.createFolder(null, "Biology").valueOrFail()
        val note = s.createNote(folder.id, "Cells").valueOrFail()
        val ink = ByteArray(4096) { (it * 31 + 7).toByte() }
        inkFile(note.id).apply { parentFile!!.mkdirs() }.writeBytes(ink)

        val files = throughArchive(s.exportFiles(null).valueOrFail())
        assertThat(s.deleteNote(note.id)).isInstanceOf(Outcome.Success::class.java)

        val restored = s.restoreBackup(files, "Backup", parentId = null)
        assertThat(restored).isInstanceOf(RestoreResult.Restored::class.java)
        val wrapper = (restored as RestoreResult.Restored).folder
        val inside = s.contents(wrapper).valueOrFail()
        assertThat(inside.folders.map { it.name }).containsExactly("Biology")
        val biology = inside.folders.single()
        assertThat(biology.id).isNotEqualTo(folder.id)
        val cells = s.contents(biology.id).valueOrFail().notes.single()
        assertThat(cells.title).isEqualTo("Cells")
        assertThat(cells.id).isNotEqualTo(note.id)
        assertThat(inkFile(cells.id).readBytes()).isEqualTo(ink)
        assertThat(root.walkTopDown().any { it.name.startsWith(".import-") }).isFalse()
    }

    @Test
    fun aRestoredNameThatIsTakenGetsANumber() {
        val s = store()
        val first = s.restoreBackup(sampleFiles(), "Backup", null)
        val second = s.restoreBackup(sampleFiles(), "Backup", null)
        assertThat(first).isInstanceOf(RestoreResult.Restored::class.java)
        assertThat(second).isInstanceOf(RestoreResult.Restored::class.java)
        val names = s.contents(null).valueOrFail().folders.map { it.name }
        assertThat(names).containsExactly("Backup", "Backup (2)")
    }

    @Test
    fun aLayoutRefusalChangesNothing() {
        val s = store()
        s.createFolder(null, "Existing").valueOrFail()
        val bad = mapOf("folders/x/evil.txt" to byteArrayOf(1))
        val result = s.restoreBackup(bad, "Backup", null)
        assertThat(result).isInstanceOf(RestoreResult.Refused::class.java)
        assertThat((result as RestoreResult.Refused).problem).isEqualTo(BackupProblem.NOT_A_LIBRARY)
        assertThat(s.contents(null).valueOrFail().folders.map { it.name }).containsExactly("Existing")
    }

    @Test
    fun anInterruptedRestoreLeavesTheLibraryUnchanged() {
        // Every new ID is "same", so the first directory the restore moves already exists and the move fails.
        val s = store { "same" }
        s.createFolder(null, "Existing").valueOrFail()
        val before = root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).path to it.readBytes() }

        val result = s.restoreBackup(sampleFiles(), "Backup", null)

        assertThat(result).isInstanceOf(RestoreResult.Failed::class.java)
        assertThat((result as RestoreResult.Failed).reason).isEqualTo(FailureReason.UNKNOWN)
        val after = root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).path to it.readBytes() }
        assertThat(after.keys).containsExactlyElementsIn(before.keys)
        assertThat(root.walkTopDown().any { it.name.startsWith(".import-") }).isFalse()
    }

    private fun folderJson(id: String): ByteArray =
        """{"version":1,"id":"$id","parentId":null,"name":"Work","created":1,"modified":1}""".toByteArray()

    private fun noteJson(
        id: String,
        folder: String,
    ): ByteArray =
        """{"version":1,"id":"$id","folderId":"$folder","title":"Plan","kind":"HANDWRITTEN","created":1,"modified":1}"""
            .toByteArray()

    private fun sampleFiles(): Map<String, ByteArray> {
        val folderId = "00000000-0000-0000-0000-00000000000a"
        val noteId = "00000000-0000-0000-0000-00000000000b"
        return mapOf(
            "folders/$folderId/folder.json" to folderJson(folderId),
            "notes/$noteId/note.json" to noteJson(noteId, folderId),
            "notes/$noteId/ink/1.bin" to byteArrayOf(1, 2, 3),
        )
    }
}
