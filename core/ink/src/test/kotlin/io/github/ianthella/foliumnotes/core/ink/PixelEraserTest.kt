package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PixelEraserTest {
    private companion object {
        const val EPS = 0.001f
    }

    private fun line(
        vararg xs: Float,
        y: Float = 0f,
    ) = InkStroke(1, 0xFF000000.toInt(), 2f, xs.mapIndexed { i, x -> InkPoint(x, y, 1f, i.toLong()) })

    @Test
    fun untouchedStrokeComesBackAsTheSameInstance() {
        val strokes = listOf(line(0f, 10f, 20f))
        val result = PixelEraser.erase(strokes, 500f, 500f, 5f)
        assertThat(result).isSameInstanceAs(strokes)
    }

    @Test
    fun eraserSplitsAStrokeAroundTheCut() {
        val strokes = listOf(line(0f, 10f, 20f, 30f, 40f, 50f, 60f))
        val result = PixelEraser.erase(strokes, 30f, 0f, 6f)
        assertThat(result).hasSize(2)
        // Each piece ends on the edge of the circle: it enters at x=24 and leaves at x=36.
        assertThat(result[0].points.map { it.x }.dropLast(1)).containsExactly(0f, 10f, 20f).inOrder()
        assertThat(result[0].points.last().x).isWithin(EPS).of(24f)
        assertThat(result[1].points.first().x).isWithin(EPS).of(36f)
        assertThat(result[1].points.map { it.x }.drop(1)).containsExactly(40f, 50f, 60f).inOrder()
    }

    @Test
    fun segmentCrossingTheCircleIsCutEvenWhenItsEndsAreOutside() {
        // Points at 0 and 100 are far from the eraser at 50, but the segment between them passes through it.
        // Both sides survive: one piece ends at x=45 and the other starts at x=55. Losing a side is data loss.
        val strokes = listOf(line(0f, 100f, 200f))
        val result = PixelEraser.erase(strokes, 50f, 0f, 5f)
        assertThat(result).hasSize(2)
        assertThat(result[0].points.map { it.x }).hasSize(2)
        assertThat(result[0].points.first().x).isWithin(EPS).of(0f)
        assertThat(result[0].points.last().x).isWithin(EPS).of(45f)
        assertThat(result[1].points.first().x).isWithin(EPS).of(55f)
        assertThat(result[1].points.map { it.x }.drop(1)).containsExactly(100f, 200f).inOrder()
    }

    @Test
    fun keepsPenAndColourOnPieces() {
        val source = line(0f, 10f, 20f, 30f, 40f).copy(penId = 4, colorArgb = 0xFF00FF00.toInt(), width = 9f)
        val pieces = PixelEraser.erase(listOf(source), 20f, 0f, 1f)
        assertThat(pieces.all { it.penId == 4 && it.colorArgb == 0xFF00FF00.toInt() && it.width == 9f }).isTrue()
    }

    @Test
    fun strokeFullyCoveredDisappears() {
        val result = PixelEraser.erase(listOf(line(0f, 10f)), 5f, 0f, 50f)
        assertThat(result).isEmpty()
    }
}
