package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.json.Json
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes a `.fnbackup` archive: the given files plus `backup.json` with their sizes and SHA-256 hashes. */
public object BackupWriter {
    private val json = Json { prettyPrint = false }

    /**
     * Writes [files] (relative path to bytes) into [out]. Every path must pass [isSafeEntryName]. The stream is closed
     * when the archive is complete.
     */
    public fun write(
        files: Map<String, ByteArray>,
        appVersion: String,
        createdAt: String,
        out: OutputStream,
    ) {
        require(files.keys.all(::isSafeEntryName)) { "A backup path is not a safe relative path" }
        require(BackupFormat.MANIFEST_NAME !in files) { "The manifest name is reserved" }
        val manifest =
            BackupManifest(
                format = BackupFormat.FORMAT,
                version = BackupFormat.VERSION,
                appVersion = appVersion,
                createdAt = createdAt,
                entries =
                    files.toSortedMap().map { (path, bytes) ->
                        ManifestEntry(path = path, size = bytes.size.toLong(), sha256 = sha256Hex(bytes))
                    },
            )
        ZipOutputStream(out).use { zip ->
            for ((path, bytes) in files.toSortedMap()) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST_NAME))
            zip.write(json.encodeToString(BackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
}
