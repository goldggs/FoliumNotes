package io.github.goldggs.foliumnotes.core.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.min

/**
 * Renders PDF pages to bitmaps for the editor, with a shared memory budget.
 *
 * Every page is drawn into a box of [BOX_WIDTH_PX] by [BOX_HEIGHT_PX], centred and scaled to fit, on a white
 * background. The box has the aspect of a handwritten page, so ink coordinates match on both kinds of page.
 *
 * [PdfRenderer] allows one open page at a time, so all renders run under one lock. Rendered bitmaps are kept in a
 * [RenderCache] of [budgetBytes]. Evicted bitmaps are not recycled, because the screen may still be drawing them.
 * The garbage collector frees them once nothing refers to them.
 */
public class PdfPageRenderer(
    budgetBytes: Long = DEFAULT_BUDGET_BYTES,
) {
    private data class PageKey(
        val path: String,
        val page: Int,
    )

    private class Document(
        val descriptor: ParcelFileDescriptor,
        val renderer: PdfRenderer,
    )

    private val lock = Mutex()
    private val documents = HashMap<String, Document>()
    private val cache = RenderCache<PageKey, Bitmap>(budgetBytes, sizeOf = { it.allocationByteCount.toLong() })

    /** Bytes of rendered bitmaps currently cached. Never above the budget. */
    public val cachedBytes: Long
        get() = cache.sizeBytes

    /**
     * Returns page [number] (1-based) of [file] as a [BOX_WIDTH_PX] by [BOX_HEIGHT_PX] bitmap, or null when the page
     * cannot be rendered. Runs on the IO dispatcher.
     */
    public suspend fun render(
        file: File,
        number: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val key = PageKey(file.path, number)
                cache[key] ?: drawPage(file, number)?.also { cache.put(key, it) }
            }
        }

    /** Closes the open document for [file]. Cached bitmaps stay until they are evicted. */
    public suspend fun release(file: File): Unit =
        withContext(Dispatchers.IO) {
            lock.withLock {
                documents.remove(file.path)?.let(::close)
            }
        }

    private fun drawPage(
        file: File,
        number: Int,
    ): Bitmap? {
        val document = openDocument(file) ?: return null
        if (number !in 1..document.renderer.pageCount) return null
        val bitmap = Bitmap.createBitmap(BOX_WIDTH_PX, BOX_HEIGHT_PX, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        document.renderer.openPage(number - 1).use { page ->
            val scale = min(BOX_WIDTH_PX.toFloat() / page.width, BOX_HEIGHT_PX.toFloat() / page.height)
            val matrix =
                Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(
                        (BOX_WIDTH_PX - page.width * scale) / 2f,
                        (BOX_HEIGHT_PX - page.height * scale) / 2f,
                    )
                }
            page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
        return bitmap
    }

    private fun openDocument(file: File): Document? {
        documents[file.path]?.let { return it }
        return try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                Document(descriptor, PdfRenderer(descriptor)).also { documents[file.path] = it }
            } catch (error: SecurityException) {
                descriptor.close()
                throw error
            }
        } catch (error: IOException) {
            null
        } catch (error: SecurityException) {
            null
        } catch (error: IllegalArgumentException) {
            null
        }
    }

    private fun close(document: Document) {
        document.renderer.close()
        document.descriptor.close()
    }

    public companion object {
        /** Width of the page box in pixels. Height follows the handwritten page aspect (1000 by 1414 units). */
        public const val BOX_WIDTH_PX: Int = 1200

        /** Height of the page box in pixels. */
        public const val BOX_HEIGHT_PX: Int = 1697

        /** Shared budget for rendered pages: about seven pages at the box size. */
        public const val DEFAULT_BUDGET_BYTES: Long = 64L * 1024 * 1024
    }
}
