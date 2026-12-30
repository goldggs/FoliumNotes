package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InkHitTestTest {
    private fun stroke(vararg xy: Pair<Float, Float>) =
        InkStroke(
            penId = 1,
            colorArgb = 0,
            width = 1f,
            points = xy.map { (x, y) -> InkPoint(x, y, 1f, 0L) },
        )

    @Test
    fun segmentDistanceUsesTheNearestPointOnTheSegment() {
        // Segment from (0,0) to (10,0). A point above the middle is 3 away; past the end it is measured to the end.
        assertThat(InkHitTest.distanceToSegment(5f, 3f, 0f, 0f, 10f, 0f)).isWithin(1e-4f).of(3f)
        assertThat(InkHitTest.distanceToSegment(13f, 4f, 0f, 0f, 10f, 0f)).isWithin(1e-4f).of(5f)
    }

    @Test
    fun degenerateSegmentIsAPoint() {
        assertThat(InkHitTest.distanceToSegment(3f, 4f, 0f, 0f, 0f, 0f)).isWithin(1e-4f).of(5f)
    }

    @Test
    fun findsOnlyStrokesWithinRadius() {
        val strokes =
            listOf(
                stroke(0f to 0f, 100f to 0f),
                stroke(0f to 50f, 100f to 50f),
                stroke(200f to 200f),
            )
        assertThat(InkHitTest.strokesNear(strokes, 50f, 10f, radius = 12f)).containsExactly(0)
        assertThat(InkHitTest.strokesNear(strokes, 50f, 42f, radius = 12f)).containsExactly(1)
        assertThat(InkHitTest.strokesNear(strokes, 50f, 25f, radius = 12f)).isEmpty()
    }

    @Test
    fun emptyStrokeIsNeverHit() {
        val empty = InkStroke(penId = 1, colorArgb = 0, width = 1f, points = emptyList())
        assertThat(InkHitTest.strokesNear(listOf(empty), 0f, 0f, radius = 1000f)).isEmpty()
    }
}
