package io.github.goldggs.foliumnotes.core.navigation

/**
 * Route contracts shared between features. Features never import each other,
 * they only import these types.
 */
public sealed interface Route {
    public data object Library : Route
    public data class Editor(public val noteId: String) : Route
    public data object Settings : Route
}
