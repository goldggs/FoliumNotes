package io.github.ianthella.foliumnotes.core.data

import io.github.ianthella.foliumnotes.core.ink.InkColors
import io.github.ianthella.foliumnotes.core.ink.PenType
import kotlinx.coroutines.flow.StateFlow

/** Which colour scheme the app uses. [SYSTEM] follows the device (spec 6.9). */
public enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * App-wide choices from Settings. Stored on the device only. The defaults are what the app does before the
 * user changes anything. Finger drawing is off by default, so a finger pans and zooms.
 */
public data class AppSettings(
    public val theme: ThemeMode = ThemeMode.SYSTEM,
    public val defaultPen: PenType = PenType.BALLPOINT,
    public val defaultColorArgb: Int = InkColors.ALL.first(),
    public val pressureResponse: Boolean = true,
    public val fingerDrawing: Boolean = false,
    public val rulerCentimetres: Boolean = false,
)

/** Reads and changes [AppSettings]. Every change is saved at once and seen by every collector. */
public interface AppSettingsStore {
    /** The current choices. Emits again after each [update]. */
    public val settings: StateFlow<AppSettings>

    /** Saves the result of [change] applied to the current choices. */
    public fun update(change: (AppSettings) -> AppSettings)
}
