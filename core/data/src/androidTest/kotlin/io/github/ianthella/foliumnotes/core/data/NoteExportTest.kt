package io.github.ianthella.foliumnotes.core.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkPoint
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.ink.PenType
import org.junit.After
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.UUID

/**
 * Checks PNG and PDF export against the ink it was given. A black ballpoint stroke is drawn at a known height on each
 * page, and the exported pixels must show it there and nowhere else.
 */
class NoteExportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scratch = File(context.cacheDir, "note-export-${UUID.randomUUID().toString().take(8)}")

    @After
    fun tearDown() {
        scratch.deleteRecursively()
    }

    /** A black horizontal stroke at [y] page units, from x = 100 to x = 900. */
    private fun inkAt(y: Float): InkStroke =
        InkStroke(
            penId = PenType.BALLPOINT.id,
            colorArgb = Color.BLACK,
            width = STROKE_UNITS,
            points = listOf(InkPoint(100f, y, 1f, 0L), InkPoint(900f, y, 1f, 10L)),
        )

    private fun page(
        y: Float,
        background: Bitmap? = null,
    ): ExportedPage = ExportedPage(background, InkPage("p-$y", PageTemplate.BLANK, listOf(inkAt(y))))

    private fun isInk(pixel: Int): Boolean =
        Color.alpha(pixel) == 255 && Color.red(pixel) < DARK && Color.green(pixel) < DARK && Color.blue(pixel) < DARK

    private fun isRed(pixel: Int): Boolean =
        Color.red(pixel) > BRIGHT && Color.green(pixel) < DARK && Color.blue(pixel) < DARK

    /** The smallest rectangle that holds every ink pixel, as left, top, right, bottom. Null when there is none. */
    private fun inkBounds(bitmap: Bitmap): IntArray? {
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (isInk(bitmap.getPixel(x, y))) {
                    left = minOf(left, x)
                    top = minOf(top, y)
                    right = maxOf(right, x)
                    bottom = maxOf(bottom, y)
                }
            }
        }
        return if (right < 0) null else intArrayOf(left, top, right, bottom)
    }

    @Test
    fun pngPagesAreNumberedAndShowTheInkOnlyOnTheirOwnPage() {
        val files = linkedMapOf<String, ByteArrayOutputStream>()
        val open: (String) -> OutputStream = { name -> ByteArrayOutputStream().also { files[name] = it } }
        writePngPage(page(y = 200f), pngFileName("Notes", 1), open)
        writePngPage(page(y = 600f), pngFileName("Notes", 2), open)
        assertThat(files.keys).containsExactly("Notes-1.png", "Notes-2.png").inOrder()

        val first = decode(files.getValue("Notes-1.png"))
        assertThat(first.width).isEqualTo(NoteWriter.PNG_WIDTH)
        assertThat(first.height).isEqualTo(NoteWriter.PNG_HEIGHT)
        // Page units scale by PNG_WIDTH / 1000. The stroke sits at y = 200 units, so it is at 248 px.
        val scale = NoteWriter.PNG_WIDTH / 1000f
        val bounds = inkBounds(first) ?: error("No ink on page 1")
        assertThat(bounds[0]).isAtMost((100 * scale).toInt() + 2)
        assertThat(bounds[2]).isAtLeast((900 * scale).toInt() - 2)
        assertThat(bounds[1]).isAtMost((200 * scale).toInt())
        assertThat(bounds[3]).isAtLeast((200 * scale).toInt())
        assertThat(bounds[1]).isAtLeast((200 * scale).toInt() - 40)
        assertThat(bounds[3]).isAtMost((200 * scale).toInt() + 40)
        assertThat(first.getPixel(5, 5)).isEqualTo(Color.WHITE)

        val second = decode(files.getValue("Notes-2.png"))
        val secondBounds = inkBounds(second) ?: error("No ink on page 2")
        assertThat(secondBounds[1]).isAtLeast((600 * scale).toInt() - 40)
        assertThat(secondBounds[3]).isAtMost((600 * scale).toInt() + 40)
    }

    @Test
    fun pdfPagesShowTheInkOnTopOfThePdfPageAndNowhereElse() {
        val background = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val builder = PdfBuilder()
        builder.add(page(y = 200f, background = background))
        builder.add(page(y = 600f))
        scratch.mkdirs()
        val file = File(scratch, "export.pdf")
        file.outputStream().use { builder.writeTo(it) }

        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                assertThat(renderer.pageCount).isEqualTo(2)
                val one = renderPage(renderer, 0)
                val two = renderPage(renderer, 1)

                // The PDF page is 595 by 842 points, so a page unit is 0.595 points.
                val scale = NoteWriter.PDF_WIDTH / 1000f
                val bounds = inkBounds(one) ?: error("No ink on PDF page 1")
                assertThat(bounds[0]).isAtMost((100 * scale).toInt() + 2)
                assertThat(bounds[2]).isAtLeast((900 * scale).toInt() - 2)
                assertThat(bounds[1]).isAtLeast((200 * scale).toInt() - 20)
                assertThat(bounds[3]).isAtMost((200 * scale).toInt() + 20)
                // The ink is on top: where there is no ink, the PDF page background shows.
                assertThat(isRed(one.getPixel(20, 700))).isTrue()
                assertThat(isInk(one.getPixel(297, 119))).isTrue()

                // Page 2 has its own ink lower down and no PDF background, so its blank area is white.
                val twoBounds = inkBounds(two) ?: error("No ink on PDF page 2")
                assertThat(twoBounds[1]).isAtLeast((600 * scale).toInt() - 20)
                assertThat(twoBounds[3]).isAtMost((600 * scale).toInt() + 20)
                assertThat(two.getPixel(20, 700)).isEqualTo(Color.WHITE)
            }
        }
    }

    private fun renderPage(
        renderer: PdfRenderer,
        index: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(NoteWriter.PDF_WIDTH, NoteWriter.PDF_HEIGHT, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        renderer.openPage(index).use { page ->
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
        }
        return bitmap
    }

    private fun decode(bytes: ByteArrayOutputStream): Bitmap {
        val raw = bytes.toByteArray()
        return BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: error("The exported file is not a PNG")
    }

    private companion object {
        const val STROKE_UNITS = 40f
        const val DARK = 80
        const val BRIGHT = 200
    }
}
