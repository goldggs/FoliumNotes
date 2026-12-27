package io.github.goldggs.foliumnotes.core.storage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Writes [text] to [target] so that a crash leaves either the old file or the new file, never a mix.
 * The data goes to a temp file in the same directory, is flushed to disk, and is then renamed over the target.
 */
internal fun writeAtomically(
    target: File,
    text: String,
) {
    val parent = requireNotNull(target.parentFile) { "Target has no parent directory" }
    if (!parent.isDirectory && !parent.mkdirs()) {
        throw IOException("Could not create directory")
    }
    val temp = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
    try {
        FileOutputStream(temp).use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
            stream.flush()
            stream.fd.sync()
        }
        Files.move(
            temp.toPath(),
            target.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    } finally {
        // After a successful move the temp name no longer exists, so this only cleans up failures.
        temp.delete()
    }
}
