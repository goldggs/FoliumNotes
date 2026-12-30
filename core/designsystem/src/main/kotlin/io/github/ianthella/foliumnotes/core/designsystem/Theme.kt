package io.github.ianthella.foliumnotes.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** Theme entry point. System theme is followed by default (spec 3). */
@Composable
public fun FoliumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = FoliumTypography,
        shapes = FoliumShapes,
        content = content,
    )
}

private val LightScheme: ColorScheme =
    lightColorScheme(
        background = FoliumColors.PaperLight,
        surface = FoliumColors.PaperLight,
        onBackground = FoliumColors.InkLight,
        onSurface = FoliumColors.InkLight,
        primary = FoliumColors.AccentLight,
        onPrimary = FoliumColors.PaperLight,
        outlineVariant = FoliumColors.RuleLight,
        error = FoliumColors.ErrorLight,
    )

private val DarkScheme: ColorScheme =
    darkColorScheme(
        background = FoliumColors.PaperDark,
        surface = FoliumColors.PaperDark,
        onBackground = FoliumColors.InkDark,
        onSurface = FoliumColors.InkDark,
        primary = FoliumColors.AccentDark,
        onPrimary = FoliumColors.PaperDark,
        outlineVariant = FoliumColors.RuleDark,
        error = FoliumColors.ErrorDark,
    )
