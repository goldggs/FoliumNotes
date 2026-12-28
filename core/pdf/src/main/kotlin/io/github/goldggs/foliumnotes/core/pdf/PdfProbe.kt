package io.github.goldggs.foliumnotes.core.pdf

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

    /** The file is encrypted and needs a password, which the app does not ask for. */
    public data object PasswordProtected : PdfProbeResult

    /** The file could not be read. [reason] says why, for the error message. */
    public data class Unreadable(
        val reason: PdfFailure,
    ) : PdfProbeResult
}

/** Why a PDF cannot be used. The UI maps each value to one plain sentence. */
public enum class PdfFailure { EMPTY_FILE, CORRUPT, NO_PAGES }

/**
 * Opens [file] with the platform renderer and reports whether it has pages. Encrypted files are reported as
 * [PdfProbeResult.PasswordProtected]. Any other failure is [PdfProbeResult.Unreadable].
 */
public fun probePdf(file: File): PdfProbeResult {
    if (!file.isFile || file.length() == 0L) return PdfProbeResult.Unreadable(PdfFailure.EMPTY_FILE)
    return try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount
                if (count > 0) PdfProbeResult.Ready(count) else PdfProbeResult.Unreadable(PdfFailure.NO_PAGES)
            }
        }
    } catch (error: SecurityException) {
        PdfProbeResult.PasswordProtected
    } catch (error: IOException) {
        PdfProbeResult.Unreadable(PdfFailure.CORRUPT)
    } catch (error: IllegalArgumentException) {
        PdfProbeResult.Unreadable(PdfFailure.CORRUPT)
    } catch (error: IllegalStateException) {
        PdfProbeResult.Unreadable(PdfFailure.CORRUPT)
    }
}
