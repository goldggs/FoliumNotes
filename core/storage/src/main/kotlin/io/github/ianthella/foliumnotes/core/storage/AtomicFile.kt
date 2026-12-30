package io.github.ianthella.foliumnotes.core.storage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/** Writes [text] as UTF-8 to [target] atomically. See [writeBytesAtomically]. */
internal fun writeAtomically(
    target: File,
    text: String,
) {
    writeBytesAtomically(target, text.toByteArray(Charsets.UTF_8))
}

/**
 * Writes [bytes] to [target] atomically: a temp file in the same folder is written and flushed to disk, then
 * renamed over the target. A crash leaves either the old file or the new file, never a mix.
 *
 * [beforeMove] runs after the temp file is safely on disk and before the rename. Tests use it to simulate a
 * crash at that point. Production code passes nothing.
 */
internal fun writeBytesAtomically(
    target: File,
    bytes: ByteArray,
    beforeMove: () -> Unit = {},
) {
    val parent = requireNotNull(target.parentFile) { "Target has no parent directory" }
    if (!parent.isDirectory && !parent.mkdirs()) {
        throw IOException("Could not create directory")
    }
    val temp = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
    try {
        FileOutputStream(temp).use { stream ->
            stream.write(bytes)
            stream.flush()
            stream.fd.sync()
        }
        beforeMove()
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
