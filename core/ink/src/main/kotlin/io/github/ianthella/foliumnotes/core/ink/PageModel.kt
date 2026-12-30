package io.github.ianthella.foliumnotes.core.ink

/** Paper templates. The id is stored in the page index. Unknown ids read as blank. */
public enum class PageTemplate(
    public val id: String,
) {
    BLANK("blank"),
    LINED("lined"),
    GRID("grid"),
    DOTTED("dotted"),
    ;

    /** Lookup helpers for stored template ids. */
    public companion object {
        /** Maps a stored id to a template. Unknown ids are shown as blank. */
        public fun fromId(id: String): PageTemplate = entries.firstOrNull { it.id == id } ?: BLANK
    }
}

/** One page of a note: its stable [id], its paper [template], and its strokes in page order. */
public data class InkPage(
    val id: String,
    val template: PageTemplate,
    val strokes: List<InkStroke>,
)

/**
 * Page coordinates. Strokes, templates, and the ruler are stored in these units, so zoom never changes
 * the data. A page is [WIDTH] units wide, the width of A4 paper (210 mm).
 */
public object PageGeometry {
    public const val WIDTH: Float = 1000f
    public const val HEIGHT: Float = 1414f
    public const val UNITS_PER_MM: Float = WIDTH / 210f
}
