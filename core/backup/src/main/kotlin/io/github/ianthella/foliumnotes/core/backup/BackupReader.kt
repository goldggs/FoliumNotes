package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** The outcome of reading a backup. Nothing is written by the reader; the caller stages and publishes the files. */
public sealed interface BackupResult {
    /** A backup that passed every check. [files] holds the payload entries, not the manifest. */
    public class Valid(
        public val files: Map<String, ByteArray>,
        public val manifest: BackupManifest,
    ) : BackupResult

    /** A backup refused by [problem]. [detail] is a plain sentence for the user. */
    public class Invalid(
        public val problem: BackupProblem,
        public val detail: String,
    ) : BackupResult
}

/**
 * Reads and validates a `.fnbackup` archive in memory. Checks run in this order: zip slip and limits while reading
 * each entry, the manifest's presence and format, the format version, the exact file set, and each file's size and
 * SHA-256. The first failing check decides the result, and nothing is written.
 */
public object BackupReader {
    private val json = Json { ignoreUnknownKeys = false }

    /** Reads [input] as a backup. Returns [BackupResult.Valid] with the payload files, or the first refusal. */
    public fun read(
        input: InputStream,
        limits: BackupLimits = BackupLimits.DEFAULT,
    ): BackupResult =
        try {
            val files = readEntries(input, limits)
            val manifest = parseManifest(files)
            BackupResult.Valid(files - BackupFormat.MANIFEST_NAME, manifest)
        } catch (refused: Refused) {
            BackupResult.Invalid(refused.problem, refused.detail)
        } catch (error: ZipException) {
            BackupResult.Invalid(BackupProblem.NOT_A_BACKUP, error.message ?: "The file is not a zip archive")
        } catch (error: IOException) {
            BackupResult.Invalid(BackupProblem.NOT_A_BACKUP, error.message ?: "The file cannot be read")
        }

    /** Thrown inside the reader; caught once in [read] and turned into [BackupResult.Invalid]. */
    private class Refused(
        val problem: BackupProblem,
        val detail: String,
    ) : Exception(detail)

    private fun refuse(
        problem: BackupProblem,
        detail: String,
    ): Nothing = throw Refused(problem, detail)

    private fun readEntries(
        input: InputStream,
        limits: BackupLimits,
    ): Map<String, ByteArray> {
        val files = LinkedHashMap<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (entry.isDirectory) {
                    checkName(entry.name.trimEnd('/'))
                } else {
                    readPayload(zip, entry.name, files, limits)
                }
            }
        }
        if (files.isEmpty()) refuse(BackupProblem.NOT_A_BACKUP, "The file is not a zip archive")
        return files
    }

    private fun checkName(name: String) {
        if (!isSafeEntryName(name)) refuse(BackupProblem.ZIP_SLIP, "An entry path is unsafe")
    }

    private fun readPayload(
        zip: InputStream,
        name: String,
        files: MutableMap<String, ByteArray>,
        limits: BackupLimits,
    ) {
        checkName(name)
        if (name in files) refuse(BackupProblem.NOT_A_BACKUP, "An entry appears twice")
        if (files.size >= limits.maxEntries) refuse(BackupProblem.TOO_MANY_ENTRIES, "Too many entries")
        val bytes =
            readBounded(zip, limits.maxEntryBytes)
                ?: refuse(BackupProblem.TOO_LARGE, "An entry is too large")
        files[name] = bytes
        if (files.values.sumOf { it.size.toLong() } > limits.maxTotalBytes) {
            refuse(BackupProblem.TOO_LARGE, "The backup is too large")
        }
    }

    /** Reads the entry, or returns null as soon as it exceeds [max] bytes, so a zip bomb never fills memory. */
    private fun readBounded(
        zip: InputStream,
        max: Long,
    ): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            if (out.size() + read > max) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseManifest(files: Map<String, ByteArray>): BackupManifest {
        val manifestBytes =
            files[BackupFormat.MANIFEST_NAME]
                ?: refuse(BackupProblem.MANIFEST_MISSING, "backup.json is missing")
        val manifest = decodeManifest(manifestBytes)
        if (manifest.format != BackupFormat.FORMAT) refuse(BackupProblem.NOT_A_BACKUP, "Not a FoliumNotes backup")
        if (manifest.version != BackupFormat.VERSION) {
            refuse(
                BackupProblem.UNSUPPORTED_VERSION,
                "This backup uses format version ${manifest.version}. This app reads version ${BackupFormat.VERSION}.",
            )
        }
        checkFiles(manifest, files - BackupFormat.MANIFEST_NAME)
        return manifest
    }

    private fun decodeManifest(bytes: ByteArray): BackupManifest =
        try {
            json.decodeFromString(BackupManifest.serializer(), bytes.toString(Charsets.UTF_8))
        } catch (error: SerializationException) {
            refuse(BackupProblem.MANIFEST_INVALID, error.message ?: "backup.json cannot be read")
        } catch (error: IllegalArgumentException) {
            refuse(BackupProblem.MANIFEST_INVALID, error.message ?: "backup.json cannot be read")
        }

    private fun checkFiles(
        manifest: BackupManifest,
        files: Map<String, ByteArray>,
    ) {
        val listed = manifest.entries.associateBy { it.path }
        if (listed.size != manifest.entries.size) refuse(BackupProblem.MANIFEST_INVALID, "A path is listed twice")
        if (listed.keys != files.keys) refuse(BackupProblem.FILE_SET_MISMATCH, "The files do not match the manifest")
        for ((path, bytes) in files) {
            val expected = listed.getValue(path)
            if (expected.size != bytes.size.toLong() || expected.sha256 != sha256Hex(bytes)) {
                refuse(BackupProblem.HASH_MISMATCH, "A file does not match its checksum")
            }
        }
    }

    private const val BUFFER_BYTES = 8192
}
