package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InkCodecTest {
    private val pointA = InkPoint(x = 1f, y = 2f, pressure = 0.5f, timestampMs = 7L)
    private val pointB = InkPoint(x = 10.25f, y = -3f, pressure = 1f, timestampMs = 9_000_000_000L)
    private val stroke =
        InkStroke(penId = 1, colorArgb = 0xFF112233.toInt(), width = 2.5f, points = listOf(pointA, pointB))

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    @Test
    fun encodesTheVersionOneLayoutExactly() {
        val single = InkStroke(penId = 1, colorArgb = 0xFF000000.toInt(), width = 2f, points = listOf(pointA))
        val bytes = InkCodec.encode(listOf(single))

        // Header: "FNIK", version 1, one stroke. Stroke: pen 1, color, width 2.0, one point.
        // Point: x 1.0, y 2.0, pressure 0.5, timestamp 7 ms. All little-endian.
        val expected =
            "464e494b" + "0100" + "01000000" +
                "0100" + "000000ff" + "00000040" + "01000000" +
                "0000803f" + "00000040" + "0000003f" + "0700000000000000"
        assertThat(hex(bytes)).isEqualTo(expected)
        assertThat(bytes.size).isEqualTo(44)
    }

    @Test
    fun roundTripsStrokesAndPoints() {
        val decoded = InkCodec.decode(InkCodec.encode(listOf(stroke, stroke.copy(penId = 1, points = emptyList()))))
        assertThat(decoded).containsExactly(stroke, stroke.copy(points = emptyList())).inOrder()
    }

    @Test
    fun emptyDrawingRoundTrips() {
        assertThat(InkCodec.decode(InkCodec.encode(emptyList()))).isEmpty()
    }

    @Test
    fun unknownPenIdIsKeptAndShownAsBallpoint() {
        val unknown = stroke.copy(penId = 4242)
        val decoded = InkCodec.decode(InkCodec.encode(listOf(unknown))).single()
        assertThat(decoded.penId).isEqualTo(4242)
        assertThat(PenType.fromId(decoded.penId)).isEqualTo(PenType.BALLPOINT)
    }

    @Test
    fun rejectsWrongMagic() {
        val bytes = InkCodec.encode(listOf(stroke))
        bytes[0] = 0
        assertInvalid(bytes, "magic")
    }

    @Test
    fun rejectsNewerVersionAndNeverGuesses() {
        val bytes = InkCodec.encode(listOf(stroke))
        bytes[4] = 2
        assertInvalid(bytes, "version 2")
    }

    @Test
    fun rejectsTruncatedFiles() {
        val bytes = InkCodec.encode(listOf(stroke))
        assertInvalid(bytes.copyOf(bytes.size - 1), "")
        assertInvalid(bytes.copyOf(3), "")
    }

    @Test
    fun rejectsTrailingBytes() {
        val bytes = InkCodec.encode(listOf(stroke)) + byteArrayOf(0)
        assertInvalid(bytes, "after the last stroke")
    }

    @Test
    fun rejectsCountsLargerThanTheFile() {
        val bytes = InkCodec.encode(listOf(stroke))
        // Stroke count claims 2^32 - 1 strokes. Must fail fast, not allocate.
        bytes[6] = -1
        bytes[7] = -1
        bytes[8] = -1
        bytes[9] = -1
        assertInvalid(bytes, "larger than the file")
    }

    @Test
    fun refusesToWritePenIdsThatDoNotFitSixteenBits() {
        val bad = stroke.copy(penId = 0x10000)
        val refused = runCatching { InkCodec.encode(listOf(bad)) }.exceptionOrNull()
        assertThat(refused).isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun assertInvalid(
        bytes: ByteArray,
        messagePart: String,
    ) {
        val failure = runCatching { InkCodec.decode(bytes) }.exceptionOrNull()
        assertThat(failure).isInstanceOf(InkFormatException::class.java)
        assertThat(failure?.message.orEmpty()).contains(messagePart)
    }
}
