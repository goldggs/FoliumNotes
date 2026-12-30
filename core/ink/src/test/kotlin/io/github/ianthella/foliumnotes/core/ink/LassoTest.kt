package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LassoTest {
    private val square = listOf(0f to 0f, 100f to 0f, 100f to 100f, 0f to 100f)

    private fun at(
        x: Float,
        y: Float,
    ) = InkStroke(1, 0, 1f, listOf(InkPoint(x, y, 1f, 0L)))

    @Test
    fun containsIsTrueInsideAndFalseOutside() {
        assertThat(InkHitTest.contains(square, 50f, 50f)).isTrue()
        assertThat(InkHitTest.contains(square, 150f, 50f)).isFalse()
        assertThat(InkHitTest.contains(square, -1f, 50f)).isFalse()
    }

    @Test
    fun selectsStrokesWithAPointInside() {
        val strokes = listOf(at(50f, 50f), at(200f, 200f), at(10f, 90f))
        assertThat(InkHitTest.strokesInPolygon(strokes, square)).containsExactly(0, 2)
    }

    @Test
    fun degeneratePolygonSelectsNothing() {
        assertThat(InkHitTest.strokesInPolygon(listOf(at(0f, 0f)), listOf(0f to 0f, 1f to 1f))).isEmpty()
    }

    @Test
    fun concavePolygonIsHandled() {
        val notch = listOf(0f to 0f, 100f to 0f, 100f to 100f, 50f to 40f, 0f to 100f)
        assertThat(InkHitTest.contains(notch, 50f, 80f)).isFalse()
        assertThat(InkHitTest.contains(notch, 50f, 20f)).isTrue()
    }
}
