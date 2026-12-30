package io.github.ianthella.foliumnotes.core.backup

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The outcome of publishing a validated backup into the library. */
public sealed interface PublishResult {
    /** The folder was written and moved into place. */
    public data object Published : PublishResult

    /** The target already exists. Nothing is overwritten. */
    public data object TargetExists : PublishResult

    /** Writing failed part way. The staging folder is removed and the target is never created. */
    public class Failed(
        public val detail: String,
    ) : PublishResult
}

/**
 * Writes validated files into a staging folder, then moves the whole folder to [target] in one rename. A failure while
 * writing leaves [target] untouched and removes the staging folder.
 */
public object BackupStaging {
    /** Writes [files] under [staging], then renames [staging] to [target]. */
    public fun publish(
        files: Map<String, ByteArray>,
        staging: File,
        target: File,
    ): PublishResult {
        if (target.exists()) return PublishResult.TargetExists
        staging.deleteRecursively()
        try {
            for ((path, bytes) in files) {
                val file = File(staging, path)
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            }
            target.parentFile?.mkdirs()
            Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            return PublishResult.Published
        } catch (error: IOException) {
            staging.deleteRecursively()
            return PublishResult.Failed(error.message ?: "The backup could not be written")
        }
    }
}
