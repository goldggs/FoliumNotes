@file:Suppress("MagicNumber") // Colour values are fixed palette entries, not logic.

package io.github.goldggs.foliumnotes.feature.editor

/** The ink palette (ARGB). Each stroke stores its own colour, so changing the palette never recolours old ink. */
public object InkColors {
    /** Colours offered by the picker. The first one is the default. */
    public val ALL: List<Int> =
        listOf(
            0xFF1B1B1B.toInt(),
            0xFF1E5BD8.toInt(),
            0xFFD0312D.toInt(),
            0xFF2E7D32.toInt(),
            0xFFE8772E.toInt(),
            0xFF7B3FA0.toInt(),
            0xFF00838F.toInt(),
            0xFF6D4C41.toInt(),
        )
}
