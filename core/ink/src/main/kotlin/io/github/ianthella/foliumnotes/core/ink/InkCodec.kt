package io.github.ianthella.foliumnotes.core.ink

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The ink file could not be read. [message] is for developers; it is never shown raw to users. */
public class InkFormatException(
    message: String,
) : IllegalArgumentException(message)

/**
 * Reads and writes the ink file, version 1 (docs/FORMAT.md). Little-endian throughout.
 * Readers reject unknown versions and never guess at damaged data.
 */
public object InkCodec {
    public const val CURRENT_VERSION: Int = 1

    private val magic = "FNIK".toByteArray(Charsets.US_ASCII)
    private const val HEADER_BYTES = 10 // magic (4) + version (2) + stroke count (4)
    private const val STROKE_HEADER_BYTES = 14 // pen (2) + color (4) + width (4) + point count (4)
    private const val POINT_BYTES = 20 // x, y, pressure (3 x 4) + timestamp (8)
    private const val MAX_PEN_ID = 0xFFFF
    private const val UINT16_MASK = 0xFFFF
    private const val UINT32_MASK = 0xFFFFFFFFL

    /** Serializes [strokes] to the version 1 layout. */
    public fun encode(strokes: List<InkStroke>): ByteArray {
        val size = HEADER_BYTES + strokes.sumOf { STROKE_HEADER_BYTES + it.points.size * POINT_BYTES }
        val buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(magic)
        buffer.putShort(CURRENT_VERSION.toShort())
        buffer.putInt(strokes.size)
        for (stroke in strokes) {
            require(stroke.penId in 0..MAX_PEN_ID) { "Pen id must fit in 16 bits" }
            buffer.putShort(stroke.penId.toShort())
            buffer.putInt(stroke.colorArgb)
            buffer.putFloat(stroke.width)
            buffer.putInt(stroke.points.size)
            for (point in stroke.points) {
                buffer.putFloat(point.x)
                buffer.putFloat(point.y)
                buffer.putFloat(point.pressure)
                buffer.putLong(point.timestampMs)
            }
        }
        return buffer.array()
    }

    /** Parses [bytes]. Throws [InkFormatException] for a bad magic, an unknown version, or a damaged layout. */
    public fun decode(bytes: ByteArray): List<InkStroke> {
        if (bytes.size < HEADER_BYTES) reject("Ink file is shorter than its header")
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magicRead = ByteArray(magic.size).also { buffer.get(it) }
        if (!magicRead.contentEquals(magic)) reject("Ink file has the wrong magic bytes")
        val version = buffer.short.toInt() and UINT16_MASK
        if (version != CURRENT_VERSION) reject("Unsupported ink version $version")
        val count = buffer.int.toLong() and UINT32_MASK
        if (count * STROKE_HEADER_BYTES >
            buffer.remaining()
        ) {
            reject("Stroke count is larger than the file")
        }

        val strokes = ArrayList<InkStroke>(count.toInt())
        repeat(count.toInt()) {
            strokes += readStroke(buffer)
        }
        if (buffer.hasRemaining()) reject("Ink file has bytes after the last stroke")
        return strokes
    }

    private fun reject(message: String): Nothing = throw InkFormatException(message)

    private fun readStroke(buffer: ByteBuffer): InkStroke {
        if (buffer.remaining() < STROKE_HEADER_BYTES) reject("Ink file ends inside a stroke")
        val penId = buffer.short.toInt() and UINT16_MASK
        val color = buffer.int
        val width = buffer.float
        val pointCount = buffer.int.toLong() and UINT32_MASK
        if (pointCount * POINT_BYTES >
            buffer.remaining()
        ) {
            reject("Point count is larger than the file")
        }
        val points = ArrayList<InkPoint>(pointCount.toInt())
        repeat(pointCount.toInt()) {
            points +=
                InkPoint(
                    x = buffer.float,
                    y = buffer.float,
                    pressure = buffer.float,
                    timestampMs = buffer.long,
                )
        }
        return InkStroke(penId = penId, colorArgb = color, width = width, points = points)
    }
}
