package io.github.ianthella.foliumnotes.core.data

import io.github.ianthella.foliumnotes.core.ink.InkColors
import io.github.ianthella.foliumnotes.core.ink.PenType

/**
 * Turns stored values back into settings. A value that is missing or no longer valid (a renamed pen, a colour
 * that left the palette) falls back to the default instead of failing. Pure, so it is tested on the JVM.
 */
public object AppSettingsCodec {
    /** The theme named by [raw], or the default. */
    public fun theme(raw: String?): ThemeMode = enumOrDefault(raw, AppSettings().theme)

    /** The pen named by [raw], or the default. */
    public fun pen(raw: String?): PenType = enumOrDefault(raw, AppSettings().defaultPen)

    /** [argb] when it is in the palette, or the default colour. */
    public fun color(argb: Int): Int = if (argb in InkColors.ALL) argb else AppSettings().defaultColorArgb

    private inline fun <reified T : Enum<T>> enumOrDefault(
        raw: String?,
        default: T,
    ): T = enumValues<T>().firstOrNull { it.name == raw } ?: default
}
