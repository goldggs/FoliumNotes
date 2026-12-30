package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PenGeometryTest {
    private fun stroke(
        pen: PenType,
        pressures: List<Float>,
        width: Float = 10f,
    ) = InkStroke(
        penId = pen.id,
        colorArgb = 0,
        width = width,
        points = pressures.mapIndexed { i, p -> InkPoint(i.toFloat(), 0f, p, i.toLong()) },
    )

    @Test
    fun sixPensHaveFiveWidthStepsEach() {
        PenType.entries.forEach { assertThat(it.stepCount).isEqualTo(5) }
        assertThat(PenType.entries.map { it.id }).containsExactly(1, 2, 3, 4, 5, 6).inOrder()
    }

    @Test
    fun unknownPenIdIsDrawnAsBallpoint() {
        assertThat(PenType.fromId(99)).isEqualTo(PenType.BALLPOINT)
    }

    @Test
    fun markerHasNoPressureResponse() {
        val widths = PenGeometry.pointWidths(stroke(PenType.MARKER, listOf(0f, 1f)), pressureEnabled = true)
        assertThat(widths[0]).isWithin(1e-4f).of(widths[1])
    }

    @Test
    fun ballpointRespondsSlightlyAndFountainMoreStrongly() {
        // Indexes 7 and 12 sit away from both tapered ends, so taper does not affect them.
        val pressures =
            List(20) { i ->
                if (i == 7) {
                    0f
                } else if (i == 12) {
                    1f
                } else {
                    0.5f
                }
            }
        val ballpoint = PenGeometry.pointWidths(stroke(PenType.BALLPOINT, pressures, width = 10f), true)
        val fountain = PenGeometry.pointWidths(stroke(PenType.FOUNTAIN, pressures, width = 10f), true)
        val ballpointSpread = ballpoint[12] - ballpoint[7]
        val fountainSpread = fountain[12] - fountain[7]
        assertThat(ballpointSpread).isGreaterThan(0f)
        assertThat(fountainSpread).isGreaterThan(ballpointSpread * 3)
    }

    @Test
    fun pressureOffGivesTheSameWidthForAnyPressure() {
        val soft = PenGeometry.pointWidths(stroke(PenType.BRUSH, listOf(0.1f, 0.1f)), pressureEnabled = false)
        val hard = PenGeometry.pointWidths(stroke(PenType.BRUSH, listOf(0.9f, 0.9f)), pressureEnabled = false)
        assertThat(soft[0]).isWithin(1e-4f).of(hard[0])
    }

    @Test
    fun fountainTapersAtBothEnds() {
        val pressures = List(20) { 1f }
        val widths = PenGeometry.pointWidths(stroke(PenType.FOUNTAIN, pressures), pressureEnabled = true)
        assertThat(widths[0]).isLessThan(widths[10])
        assertThat(widths[19]).isLessThan(widths[10])
        assertThat(widths[10]).isWithin(1e-4f).of(widths[9])
    }

    @Test
    fun brushSmoothsPressureSpikes() {
        // Unsmoothed, a full-pressure spike would give width 10 * 1.6 = 16. Neighbours pull it down.
        val spiky = stroke(PenType.BRUSH, listOf(0.2f, 1f, 0.2f, 0.2f, 0.2f))
        val widths = PenGeometry.pointWidths(spiky, pressureEnabled = true)
        assertThat(widths[1]).isLessThan(16f)
    }

    @Test
    fun widthNeverDropsBelowTheMinimum() {
        val widths = PenGeometry.pointWidths(stroke(PenType.FOUNTAIN, listOf(0f, 0f), width = 0.01f), true)
        assertThat(widths.all { it >= 0.5f }).isTrue()
    }
}
