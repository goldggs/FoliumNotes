package io.github.ianthella.foliumnotes.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Checks the palette against the contrast rules in spec 12: 4.5:1 for text, and the near-black dark paper. */
class PaletteContrastTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val lighter = maxOf(a.luminance(), b.luminance())
        val darker = minOf(a.luminance(), b.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun bodyTextIsReadableOnBothPapers() {
        assertThat(contrast(FoliumColors.InkLight, FoliumColors.PaperLight)).isAtLeast(4.5f)
        assertThat(contrast(FoliumColors.InkDark, FoliumColors.PaperDark)).isAtLeast(4.5f)
    }

    @Test
    fun primaryActionTextIsReadableOnTheAccent() {
        assertThat(contrast(FoliumColors.PaperLight, FoliumColors.AccentLight)).isAtLeast(4.5f)
        assertThat(contrast(FoliumColors.PaperDark, FoliumColors.AccentDark)).isAtLeast(4.5f)
    }

    @Test
    fun errorTextIsReadableOnBothPapers() {
        assertThat(contrast(FoliumColors.ErrorLight, FoliumColors.PaperLight)).isAtLeast(4.5f)
        assertThat(contrast(FoliumColors.ErrorDark, FoliumColors.PaperDark)).isAtLeast(4.5f)
    }

    @Test
    fun theDarkThemeIsNearBlackNotGray() {
        assertThat(FoliumColors.PaperDark.luminance()).isLessThan(0.01f)
    }
}
