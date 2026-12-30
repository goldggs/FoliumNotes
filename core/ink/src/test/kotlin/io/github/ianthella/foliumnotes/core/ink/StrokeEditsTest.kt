package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StrokeEditsTest {
    private fun line(
        x: Float,
        y: Float,
        color: Int = 1,
    ) = InkStroke(1, color, 2f, listOf(InkPoint(x, y, 1f, 0L), InkPoint(x + 10f, y, 1f, 1L)))

    @Test
    fun strokeEraserRemovesWholeStrokesTouchedByTheEraser() {
        val strokes = listOf(line(0f, 0f), line(0f, 100f))
        val result = StrokeEdits.eraseWholeStrokes(strokes, 5f, 1f, 4f)
        assertThat(result).containsExactly(strokes[1]).inOrder()
    }

    @Test
    fun strokeEraserReturnsTheSameListWhenNothingIsHit() {
        val strokes = listOf(line(0f, 0f))
        assertThat(StrokeEdits.eraseWholeStrokes(strokes, 500f, 500f, 4f)).isSameInstanceAs(strokes)
    }

    @Test
    fun translateMovesOnlySelectedStrokes() {
        val strokes = listOf(line(0f, 0f), line(0f, 0f))
        val moved = StrokeEdits.translate(strokes, setOf(1), dx = 5f, dy = 7f)
        assertThat(moved[0]).isEqualTo(strokes[0])
        assertThat(moved[1].points[0].x).isEqualTo(5f)
        assertThat(moved[1].points[0].y).isEqualTo(7f)
    }

    @Test
    fun duplicateAppendsCopiesAndReturnsTheirIndexes() {
        val strokes = listOf(line(0f, 0f), line(0f, 50f))
        val (result, added) = StrokeEdits.duplicate(strokes, setOf(0), dx = 20f, dy = 20f)
        assertThat(result).hasSize(3)
        assertThat(added).containsExactly(2)
        assertThat(result[2].points[0].x).isEqualTo(20f)
        assertThat(result[0]).isEqualTo(strokes[0])
    }

    @Test
    fun deleteAndRecolourLeaveOthersAlone() {
        val strokes = listOf(line(0f, 0f, color = 1), line(0f, 9f, color = 2), line(0f, 18f, color = 3))
        assertThat(StrokeEdits.delete(strokes, setOf(1))).containsExactly(strokes[0], strokes[2]).inOrder()
        val recoloured = StrokeEdits.recolor(strokes, setOf(0, 2), colorArgb = 99)
        assertThat(recoloured.map { it.colorArgb }).containsExactly(99, 2, 99).inOrder()
    }

    @Test
    fun boundsCoverTheSelection() {
        val strokes = listOf(line(0f, 0f), line(100f, 50f))
        val box = StrokeEdits.bounds(strokes, setOf(1))!!
        assertThat(box.left).isEqualTo(100f)
        assertThat(box.right).isEqualTo(110f)
        assertThat(box.bottom).isEqualTo(50f)
        assertThat(StrokeEdits.bounds(strokes, emptySet())).isNull()
    }
}
