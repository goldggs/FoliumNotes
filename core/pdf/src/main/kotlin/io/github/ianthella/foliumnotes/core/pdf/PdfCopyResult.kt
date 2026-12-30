package io.github.ianthella.foliumnotes.core.pdf

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Result of copying a PDF into app storage. */
public sealed interface PdfCopyResult {
    /** The copy is complete and holds [bytes] bytes. */
    public data class Copied(
        val bytes: Long,
    ) : PdfCopyResult

    /** The copy failed. Nothing was left at the destination. [detail] names the cause, for logs. */
    public data class Failed(
        val detail: String,
    ) : PdfCopyResult
}

/**
 * Copies [input] to [destination] through a temporary file in the same folder, then renames it into place. A crash
 * leaves either no destination file or the whole copy. The source stream is read to its end and then closed.
 */
public fun copyPdfAtomically(
    input: InputStream,
    destination: File,
): PdfCopyResult {
    val directory = destination.absoluteFile.parentFile ?: return PdfCopyResult.Failed("no parent folder")
    var temp: File? = null
    return try {
        val created = File.createTempFile("import-", ".tmp", directory)
        temp = created
        val bytes =
            input.use { source ->
                created.outputStream().use { target ->
                    val copied = source.copyTo(target)
                    target.flush()
                    target.fd.sync()
                    copied
                }
            }
        Files.move(
            created.toPath(),
            destination.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
        PdfCopyResult.Copied(bytes)
    } catch (error: IOException) {
        PdfCopyResult.Failed(error.javaClass.simpleName)
    } finally {
        temp?.takeIf { it.exists() }?.delete()
    }
}
