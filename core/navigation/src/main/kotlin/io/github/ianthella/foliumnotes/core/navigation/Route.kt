package io.github.ianthella.foliumnotes.core.navigation

/**
 * Route contracts shared between features. Features never import each other,
 * they only import these types.
 */
public sealed interface Route {
    /** The library root. */
    public data object Library : Route

    /** Opens one note in the canvas editor. */
    public data class Editor(
        public val noteId: String,
    ) : Route

    /** The settings screen. */
    public data object Settings : Route
}
