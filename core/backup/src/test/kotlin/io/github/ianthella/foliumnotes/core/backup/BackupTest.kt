package io.github.ianthella.foliumnotes.core.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val files =
        mapOf(
            "folders/f1/folder.json" to """{"version":1}""".toByteArray(),
            "notes/n1/note.json" to """{"version":1,"title":"Cells"}""".toByteArray(),
            "notes/n1/ink/1.bin" to byteArrayOf(0x46, 0x4E, 0x49, 0x4B, 1, 0, 0, 0, 0, 0),
            "notes/n1/pdf/source.pdf" to ByteArray(300) { (it % 251).toByte() },
        )

    private fun archive(build: (ZipOutputStream) -> Unit): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use(build)
        return out.toByteArray()
    }

    private fun write(): ByteArray {
        val out = ByteArrayOutputStream()
        BackupWriter.write(files, appVersion = "1.0", createdAt = "2026-12-27T10:00:00Z", out = out)
        return out.toByteArray()
    }

    private fun read(
        bytes: ByteArray,
        limits: BackupLimits = BackupLimits.DEFAULT,
    ): BackupResult = BackupReader.read(ByteArrayInputStream(bytes), limits)

    private fun ZipOutputStream.entry(
        name: String,
        bytes: ByteArray,
    ) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun assertInvalid(
        result: BackupResult,
        problem: BackupProblem,
    ) {
        assertThat(result).isInstanceOf(BackupResult.Invalid::class.java)
        assertThat((result as BackupResult.Invalid).problem).isEqualTo(problem)
    }

    @Test
    fun aRoundTripRestoresEveryByteAndTheManifestNamesTheFormat() {
        val result = read(write())
        assertThat(result).isInstanceOf(BackupResult.Valid::class.java)
        val valid = result as BackupResult.Valid
        assertThat(valid.files.keys).containsExactlyElementsIn(files.keys)
        for ((path, bytes) in files) assertThat(valid.files.getValue(path)).isEqualTo(bytes)
        assertThat(valid.manifest.format).isEqualTo(BackupFormat.FORMAT)
        assertThat(valid.manifest.version).isEqualTo(BackupFormat.VERSION)
        assertThat(valid.manifest.appVersion).isEqualTo("1.0")
        assertThat(valid.manifest.entries).hasSize(files.size)
    }

    @Test
    fun aZipSlipEntryIsRefused() {
        val bytes = archive { it.entry("../evil.txt", byteArrayOf(1)) }
        assertInvalid(read(bytes), BackupProblem.ZIP_SLIP)
    }

    @Test
    fun anAbsoluteOrBackslashPathIsRefused() {
        assertInvalid(read(archive { it.entry("/etc/passwd", byteArrayOf(1)) }), BackupProblem.ZIP_SLIP)
        assertInvalid(read(archive { it.entry("notes\\..\\x", byteArrayOf(1)) }), BackupProblem.ZIP_SLIP)
    }

    @Test
    fun anEntryOverTheSizeLimitIsRefusedWithoutFillingMemory() {
        val limits = BackupLimits(maxEntryBytes = 1024, maxTotalBytes = 1 shl 20, maxEntries = 100)
        val bomb = archive { it.entry("notes/n1/ink/1.bin", ByteArray(64 * 1024)) }
        assertInvalid(read(bomb, limits), BackupProblem.TOO_LARGE)
    }

    @Test
    fun aBackupOverTheTotalLimitIsRefused() {
        val limits = BackupLimits(maxEntryBytes = 4096, maxTotalBytes = 1000, maxEntries = 100)
        val big =
            archive {
                it.entry("a.bin", ByteArray(600))
                it.entry("b.bin", ByteArray(600))
            }
        assertInvalid(read(big, limits), BackupProblem.TOO_LARGE)
    }

    @Test
    fun tooManyEntriesIsRefused() {
        val limits = BackupLimits(maxEntryBytes = 4096, maxTotalBytes = 1 shl 20, maxEntries = 2)
        val many =
            archive {
                it.entry("a", byteArrayOf(1))
                it.entry("b", byteArrayOf(1))
                it.entry("c", byteArrayOf(1))
            }
        assertInvalid(read(many, limits), BackupProblem.TOO_MANY_ENTRIES)
    }

    @Test
    fun aMissingManifestIsRefused() {
        assertInvalid(read(archive { it.entry("notes/n1/note.json", byteArrayOf(1)) }), BackupProblem.MANIFEST_MISSING)
    }

    @Test
    fun aMalformedManifestIsRefused() {
        val bytes = archive { it.entry(BackupFormat.MANIFEST_NAME, "{ not json".toByteArray()) }
        assertInvalid(read(bytes), BackupProblem.MANIFEST_INVALID)
    }

    @Test
    fun aWrongVersionIsRefusedWithAClearReason() {
        val manifest =
            """{"format":"foliumnotes-backup","version":2,"appVersion":"9","createdAt":"x","entries":[]}"""
        val bytes = archive { it.entry(BackupFormat.MANIFEST_NAME, manifest.toByteArray()) }
        val result = read(bytes)
        assertInvalid(result, BackupProblem.UNSUPPORTED_VERSION)
        assertThat((result as BackupResult.Invalid).detail).contains("version 2")
    }

    @Test
    fun aFileChangedAfterWritingIsRefusedByItsChecksum() {
        val original = write()
        val tampered =
            archive { zip ->
                zip.entry("folders/f1/folder.json", """{"version":9}""".toByteArray())
                zip.entry("notes/n1/note.json", files.getValue("notes/n1/note.json"))
                zip.entry("notes/n1/ink/1.bin", files.getValue("notes/n1/ink/1.bin"))
                zip.entry("notes/n1/pdf/source.pdf", files.getValue("notes/n1/pdf/source.pdf"))
                zip.entry(BackupFormat.MANIFEST_NAME, manifestBytesOf(original))
            }
        assertInvalid(read(tampered), BackupProblem.HASH_MISMATCH)
    }

    @Test
    fun aFileMissingOrAddedComparedWithTheManifestIsRefused() {
        val original = write()
        val extra =
            archive { zip ->
                files.forEach { (path, bytes) -> zip.entry(path, bytes) }
                zip.entry("extra.txt", byteArrayOf(1))
                zip.entry(BackupFormat.MANIFEST_NAME, manifestBytesOf(original))
            }
        assertInvalid(read(extra), BackupProblem.FILE_SET_MISMATCH)
    }

    @Test
    fun aFileThatIsNotAZipIsRefused() {
        assertInvalid(read("not a zip at all".toByteArray()), BackupProblem.NOT_A_BACKUP)
    }

    @Test
    fun publishWritesTheFilesIntoTheTargetFolder() {
        val target = temp.root.resolve("restored")
        val result = BackupStaging.publish(files, temp.root.resolve("staging"), target)
        assertThat(result).isEqualTo(PublishResult.Published)
        assertThat(target.resolve("notes/n1/note.json").readBytes()).isEqualTo(files.getValue("notes/n1/note.json"))
        assertThat(temp.root.resolve("staging").exists()).isFalse()
    }

    @Test
    fun publishNeverOverwritesAnExistingFolder() {
        val target = temp.root.resolve("restored").apply { mkdirs() }
        val result = BackupStaging.publish(files, temp.root.resolve("staging"), target)
        assertThat(result).isEqualTo(PublishResult.TargetExists)
        assertThat(target.list()).isEmpty()
    }

    @Test
    fun anInterruptedPublishLeavesTheLibraryUnchanged() {
        val target = temp.root.resolve("restored")
        // "notes" is a file in the staging folder, so writing notes/n1/... fails part way through.
        val blocked = mapOf("aaa.txt" to byteArrayOf(1), "notes" to byteArrayOf(2), "notes/n1/x" to byteArrayOf(3))
        val result = BackupStaging.publish(blocked, temp.root.resolve("staging"), target)
        assertThat(result).isInstanceOf(PublishResult.Failed::class.java)
        assertThat(target.exists()).isFalse()
        assertThat(temp.root.resolve("staging").exists()).isFalse()
    }

    private fun manifestBytesOf(archiveBytes: ByteArray): ByteArray {
        val valid = read(archiveBytes)
        check(valid is BackupResult.Valid)
        return kotlinx.serialization.json.Json.encodeToString(BackupManifest.serializer(), valid.manifest).toByteArray()
    }
}
