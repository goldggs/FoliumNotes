package io.github.ianthella.foliumnotes.core.pdf

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException

/** Result of opening a PDF to check that it can be read. Failures never throw to the caller. */
public sealed interface PdfProbeResult {
    /** The file opened and has [pageCount] pages. */
    public data class Ready(
        val pageCount: Int,
    ) : PdfProbeResult

    /** The file is encrypted and needs a password, which the app does not ask for. [detail] is for logs. */
    public data class PasswordProtected(
        val detail: String,
    ) : PdfProbeResult

    /** The file could not be read. [reason] says why. [detail] is for logs and bug reports, not for users. */
    public data class Unreadable(
        val reason: PdfFailure,
        val detail: String,
    ) : PdfProbeResult
}

/** Why a PDF cannot be used. The UI maps each value to one plain sentence. */
public enum class PdfFailure { EMPTY_FILE, CORRUPT, NO_PAGES }

/**
 * Opens [file] with the platform renderer and reports whether it has pages. Encrypted files are reported as
 * [PdfProbeResult.PasswordProtected]. Any other failure is [PdfProbeResult.Unreadable].
 */
public fun probePdf(file: File): PdfProbeResult {
    if (!file.isFile || file.length() == 0L) return PdfProbeResult.Unreadable(PdfFailure.EMPTY_FILE, "empty file")
    return try {
        countPages(file)
    } catch (error: SecurityException) {
        PdfProbeResult.PasswordProtected(error.javaClass.simpleName)
    } catch (error: IOException) {
        corrupt(error)
    } catch (error: IllegalArgumentException) {
        corrupt(error)
    } catch (error: IllegalStateException) {
        corrupt(error)
    }
}

private fun countPages(file: File): PdfProbeResult =
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            val count = renderer.pageCount
            if (count > 0) {
                PdfProbeResult.Ready(count)
            } else {
                PdfProbeResult.Unreadable(PdfFailure.NO_PAGES, "no pages")
            }
        }
    }

private fun corrupt(error: Throwable): PdfProbeResult.Unreadable =
    PdfProbeResult.Unreadable(PdfFailure.CORRUPT, error.javaClass.simpleName)
