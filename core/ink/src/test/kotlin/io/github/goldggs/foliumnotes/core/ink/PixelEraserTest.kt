package io.github.goldggs.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PixelEraserTest {
    private fun line(vararg xs: Float, y: Float = 0f) =
        InkStroke(1, 0xFF000000.toInt(), 2f, xs.mapIndexed { i, x -> InkPoint(x, y, 1f, i.toLong()) })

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
        assertThat(result[0].points.map { it.x }).containsExactly(0f, 10f, 20f).inOrder()
        assertThat(result[1].points.map { it.x }).containsExactly(40f, 50f, 60f).inOrder()
    }

    @Test
    fun segmentCrossingTheCircleIsCutEvenWhenItsEndsAreOutside() {
        // Points at 0 and 100 are far from the eraser at 50, but the segment between them passes through it.
        val strokes = listOf(line(0f, 100f, 200f))
        val result = PixelEraser.erase(strokes, 50f, 0f, 5f)
        assertThat(result.map { it.points.map { p -> p.x } })
            .containsExactly(listOf(100f, 200f)).inOrder()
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
