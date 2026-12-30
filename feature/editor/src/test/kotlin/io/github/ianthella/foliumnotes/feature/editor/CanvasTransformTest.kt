package io.github.ianthella.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import org.junit.Test

class CanvasTransformTest {
    @Test
    fun fitWidthPutsThePageEdgeToEdge() {
        val t = CanvasTransform.fitWidth(500f)
        assertThat(t.pageX(0f)).isEqualTo(0f)
        assertThat(t.pageX(500f)).isEqualTo(PageGeometry.WIDTH)
        assertThat(t.offsetY).isEqualTo(0f)
    }

    @Test
    fun fitPageShowsTheWholePageCentred() {
        val t = CanvasTransform.fitPage(400f, 1000f)
        assertThat(t.pageY(0f)).isLessThan(t.pageY(1f))
        assertThat(t.offsetX).isEqualTo(0f)
        assertThat(t.scale * PageGeometry.HEIGHT).isAtMost(1000f + 1e-3f)
        assertThat(t.scale * PageGeometry.WIDTH).isAtMost(400f + 1e-3f)
    }

    @Test
    fun screenAndPageConvertBothWays() {
        val t = CanvasTransform(scale = 0.5f, offsetX = 30f, offsetY = -10f)
        val px = t.pageX(130f)
        assertThat(px).isEqualTo(200f)
        assertThat(px * t.scale + t.offsetX).isEqualTo(130f)
    }

    @Test
    fun zoomKeepsThePointUnderTheFingerInPlace() {
        val t = CanvasTransform.fitWidth(500f)
        val before = t.pageX(250f) to t.pageY(120f)
        val z = t.zoomAt(2f, 250f, 120f, minScale = 0.1f, maxScale = 10f)
        assertThat(z.pageX(250f)).isWithin(1e-3f).of(before.first)
        assertThat(z.pageY(120f)).isWithin(1e-3f).of(before.second)
    }

    @Test
    fun zoomStaysInsideTheLimits() {
        val t = CanvasTransform.fitWidth(500f)
        val (min, max) = t.limitsFor(500f, 800f)
        assertThat(t.zoomAt(1000f, 0f, 0f, min, max).scale).isEqualTo(max)
        assertThat(t.zoomAt(0.0001f, 0f, 0f, min, max).scale).isEqualTo(min)
    }

    @Test
    fun panMovesTheView() {
        val t = CanvasTransform.fitWidth(500f).panBy(-20f, 15f)
        assertThat(t.offsetX).isEqualTo(-20f)
        assertThat(t.offsetY).isEqualTo(15f)
    }
}
