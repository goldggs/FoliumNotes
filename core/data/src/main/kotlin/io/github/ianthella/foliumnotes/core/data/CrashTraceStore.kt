package io.github.ianthella.foliumnotes.core.data

import java.io.File

/**
 * Keeps the trace of the last crash on the device (spec 6.10). Only the newest trace is kept, and nothing is
 * sent from here: sending needs the review step of the bug report.
 */
public class CrashTraceStore(
    private val directory: File,
) {
    private val file: File get() = File(directory, FILE_NAME)

    /** Saves [trace] as the last crash, replacing any earlier one. Traces longer than [MAX_BYTES] are cut short. */
    public fun save(trace: String) {
        val bytes = trace.toByteArray(Charsets.UTF_8).let { if (it.size > MAX_BYTES) it.copyOf(MAX_BYTES) else it }
        directory.mkdirs()
        val temp = File(directory, "$FILE_NAME.tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(file)) {
            file.writeBytes(bytes)
            temp.delete()
        }
    }

    /** The saved trace, or null when no crash is waiting to be shown. */
    public fun read(): String? = if (file.isFile) file.readText(Charsets.UTF_8) else null

    /** Forgets the saved trace. */
    public fun clear() {
        file.delete()
    }

    /** Names of the crash file and its size limit. */
    public companion object {
        /** The file name inside the crash directory. */
        public const val FILE_NAME: String = "last-crash.txt"

        /** Largest trace kept, in bytes. */
        public const val MAX_BYTES: Int = 64 * 1024
    }
}
