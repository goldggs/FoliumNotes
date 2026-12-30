package io.github.ianthella.foliumnotes.core.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.UUID

/**
 * Moves a restored backup into the library. Files are written to a staging folder inside the library root first, then
 * each top-level folder or note directory is moved into place. If a move fails, the directories already moved are
 * removed, so the library is unchanged.
 */
internal object LibraryPublish {
    private const val STAGING_PREFIX = ".import-"

    fun publish(
        root: File,
        files: Map<String, ByteArray>,
    ) {
        val staging = File(root, STAGING_PREFIX + UUID.randomUUID())
        val moved = mutableListOf<File>()
        try {
            for ((path, bytes) in files) {
                val file = File(staging, path)
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            }
            for (dir in topLevelDirs(files.keys)) {
                val target = File(root, dir)
                if (target.exists()) throw IOException("The target already exists")
                Files.move(File(staging, dir).toPath(), target.toPath())
                moved += target
            }
        } catch (error: IOException) {
            moved.forEach { it.deleteRecursively() }
            throw error
        } finally {
            staging.deleteRecursively()
        }
    }

    /** The folder and note directories an archive creates, for example `folders/<id>` and `notes/<id>`. */
    private fun topLevelDirs(paths: Collection<String>): Set<String> =
        paths.mapTo(LinkedHashSet()) { path -> path.split('/').take(2).joinToString("/") }
}
