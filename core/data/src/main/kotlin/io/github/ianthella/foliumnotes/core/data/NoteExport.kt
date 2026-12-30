package io.github.ianthella.foliumnotes.core.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.createBitmap
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PenType
import java.io.OutputStream
import kotlin.math.roundToInt

/** Page size in page units (spec 6.2): 1000 wide, 1414 high. Ink coordinates use these units. */
internal const val EXPORT_UNITS_WIDTH: Float = 1000f

/** One page to export: an optional background bitmap (a PDF page) and the ink on it. */
internal class ExportedPage(
    val background: Bitmap?,
    val ink: InkPage,
)

/**
 * Paints ink onto an Android canvas. Each stroke is drawn as short segments whose width follows the pen's pressure
 * range, and the pen's opacity is applied. This approximates the screen rendering and is not pixel identical.
 */
internal object InkPainter {
    private const val MIN_WIDTH_PX = 0.5f

    fun paint(
        canvas: Canvas,
        strokes: List<InkStroke>,
        scale: Float,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in strokes) paintStroke(canvas, paint, stroke, scale)
    }

    private fun paintStroke(
        canvas: Canvas,
        paint: Paint,
        stroke: InkStroke,
        scale: Float,
    ) {
        val pen = PenType.fromId(stroke.penId)
        paint.color = stroke.colorArgb
        paint.alpha = (Color.alpha(stroke.colorArgb) * pen.finish.opacity.coerceIn(0f, 1f)).roundToInt()
        val points = stroke.points
        if (points.size == 1) {
            val width = maxOf(MIN_WIDTH_PX, stroke.width * scale)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(points[0].x * scale, points[0].y * scale, width / 2f, paint)
            paint.style = Paint.Style.STROKE
            return
        }
        for (index in 1 until points.size) {
            val from = points[index - 1]
            val to = points[index]
            val pressure = ((from.pressure + to.pressure) / 2f).coerceIn(0f, 1f)
            val range = pen.dynamics.pressureHigh - pen.dynamics.pressureLow
            val factor = pen.dynamics.pressureLow + range * pressure
            paint.strokeWidth = maxOf(MIN_WIDTH_PX, stroke.width * factor * scale)
            canvas.drawLine(from.x * scale, from.y * scale, to.x * scale, to.y * scale, paint)
        }
    }
}

/** Quality of the PNG encoder. PNG is lossless, so this only sets the compression effort. */
internal const val PNG_QUALITY: Int = 100

/** The file name of page [number] (from 1) of a note whose file-safe title is [title]. */
internal fun pngFileName(
    title: String,
    number: Int,
): String = "$title-$number.png"

/**
 * Renders [page] as a PNG and writes it to the stream that [open] returns for [name]. The stream is closed. The
 * bitmap is recycled whether or not the write succeeds. Tests pass an in-memory [open]; the app passes a folder writer.
 */
internal fun writePngPage(
    page: ExportedPage,
    name: String,
    open: (String) -> OutputStream,
) {
    val bitmap = NoteWriter.renderPng(page)
    try {
        open(name).use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    } finally {
        bitmap.recycle()
    }
}

/** Draws pages and writes them as PDF or PNG. */
internal object NoteWriter {
    const val PDF_WIDTH: Int = 595
    const val PDF_HEIGHT: Int = 842
    const val PNG_WIDTH: Int = 1240
    const val PNG_HEIGHT: Int = 1754

    /** Draws one page onto a canvas of [width] by [height] pixels or points. */
    fun drawPage(
        canvas: Canvas,
        page: ExportedPage,
        width: Int,
        height: Int,
    ) {
        canvas.drawColor(Color.WHITE)
        page.background?.let { bitmap ->
            canvas.drawBitmap(bitmap, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), null)
        }
        InkPainter.paint(canvas, page.ink.strokes, width / EXPORT_UNITS_WIDTH)
    }

    /** Renders one page as a PNG-sized bitmap. The caller recycles it. */
    fun renderPng(page: ExportedPage): Bitmap {
        val bitmap = createBitmap(PNG_WIDTH, PNG_HEIGHT, Bitmap.Config.ARGB_8888)
        drawPage(Canvas(bitmap), page, PNG_WIDTH, PNG_HEIGHT)
        return bitmap
    }
}

/** Builds a PDF one page at a time, so a long note never holds every page in memory at once. */
internal class PdfBuilder {
    private val document = PdfDocument()
    private var pageNumber = 0

    fun add(page: ExportedPage) {
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(NoteWriter.PDF_WIDTH, NoteWriter.PDF_HEIGHT, pageNumber).create()
        val pdfPage = document.startPage(info)
        NoteWriter.drawPage(pdfPage.canvas, page, NoteWriter.PDF_WIDTH, NoteWriter.PDF_HEIGHT)
        document.finishPage(pdfPage)
    }

    fun writeTo(out: OutputStream) {
        try {
            document.writeTo(out)
        } finally {
            document.close()
        }
    }
}
