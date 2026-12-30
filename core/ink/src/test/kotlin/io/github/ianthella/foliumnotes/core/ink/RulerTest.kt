package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.PI

class RulerTest {
    private val mm = PageGeometry.UNITS_PER_MM

    @Test
    fun snapsToTheEdgeWhenCloseEnough() {
        val ruler = Ruler(centerX = 500f, centerY = 300f, lengthUnits = 400f, visible = true)
        val (x, y) = ruler.snap(600f, 304f, threshold = 12f)
        assertThat(x).isWithin(1e-3f).of(600f)
        assertThat(y).isWithin(1e-3f).of(300f)
    }

    @Test
    fun doesNotSnapFarAwayOrWhenHidden() {
        val shown = Ruler(centerX = 500f, centerY = 300f, lengthUnits = 400f, visible = true)
        assertThat(shown.snap(600f, 400f, threshold = 12f)).isEqualTo(600f to 400f)
        val hidden = shown.copy(visible = false)
        assertThat(hidden.snap(600f, 300f, threshold = 12f)).isEqualTo(600f to 300f)
    }

    @Test
    fun rotatedRulerSnapsToItsOwnEdge() {
        val ruler = Ruler(centerX = 0f, centerY = 0f, angleRad = (PI / 2).toFloat(), lengthUnits = 200f, visible = true)
        val (x, y) = ruler.snap(5f, 40f, threshold = 12f)
        assertThat(x).isWithin(1e-3f).of(0f)
        assertThat(y).isWithin(1e-3f).of(40f)
    }

    @Test
    fun ticksAreEveryMillimetreOrEveryCentimetre() {
        val millimetres = Ruler(centerX = 0f, centerY = 0f, lengthUnits = 20f * mm)
        assertThat(millimetres.ticks()).hasSize(21)
        val centimetres = millimetres.copy(useCentimetres = true)
        assertThat(centimetres.ticks()).hasSize(3)
        assertThat(centimetres.ticks()[1]).isWithin(1e-3f).of(10f * mm)
    }

    @Test
    fun bodyHitTestUsesSlop() {
        val ruler = Ruler(centerX = 500f, centerY = 300f, lengthUnits = 400f, visible = true)
        assertThat(ruler.contains(500f, 320f, slop = 30f)).isTrue()
        assertThat(ruler.contains(500f, 340f, slop = 30f)).isFalse()
        assertThat(ruler.contains(900f, 300f, slop = 30f)).isFalse()
    }

    @Test
    fun movingAndRotatingKeepTheOthers() {
        val ruler = Ruler(centerX = 10f, centerY = 20f, lengthUnits = 100f, visible = true)
        val moved = ruler.moved(5f, -5f)
        assertThat(moved.centerX).isEqualTo(15f)
        assertThat(moved.lengthUnits).isEqualTo(100f)
        assertThat(ruler.rotated(0.5f).angleRad).isWithin(1e-6f).of(0.5f)
    }
}
