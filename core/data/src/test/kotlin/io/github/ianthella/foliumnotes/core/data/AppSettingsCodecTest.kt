package io.github.ianthella.foliumnotes.core.data

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.ink.InkColors
import io.github.ianthella.foliumnotes.core.ink.PenType
import org.junit.Test

class AppSettingsCodecTest {
    @Test
    fun aMissingOrUnknownThemeFallsBackToFollowingTheDevice() {
        assertThat(AppSettingsCodec.theme(null)).isEqualTo(ThemeMode.SYSTEM)
        assertThat(AppSettingsCodec.theme("PURPLE")).isEqualTo(ThemeMode.SYSTEM)
        assertThat(AppSettingsCodec.theme("DARK")).isEqualTo(ThemeMode.DARK)
        assertThat(AppSettingsCodec.theme("LIGHT")).isEqualTo(ThemeMode.LIGHT)
    }

    @Test
    fun aMissingOrRenamedPenFallsBackToBallpoint() {
        assertThat(AppSettingsCodec.pen(null)).isEqualTo(PenType.BALLPOINT)
        assertThat(AppSettingsCodec.pen("GONE")).isEqualTo(PenType.BALLPOINT)
        assertThat(AppSettingsCodec.pen("MARKER")).isEqualTo(PenType.MARKER)
    }

    @Test
    fun aColourOutsideThePaletteFallsBackToTheFirstOne() {
        assertThat(AppSettingsCodec.color(InkColors.ALL[2])).isEqualTo(InkColors.ALL[2])
        assertThat(AppSettingsCodec.color(0x12345678)).isEqualTo(InkColors.ALL.first())
    }

    @Test
    fun theDefaultsMatchTheFirstRunOfTheApp() {
        val defaults = AppSettings()
        assertThat(defaults.theme).isEqualTo(ThemeMode.SYSTEM)
        assertThat(defaults.defaultPen).isEqualTo(PenType.BALLPOINT)
        assertThat(defaults.pressureResponse).isTrue()
        assertThat(defaults.fingerDrawing).isFalse()
        assertThat(defaults.rulerCentimetres).isFalse()
    }
}
