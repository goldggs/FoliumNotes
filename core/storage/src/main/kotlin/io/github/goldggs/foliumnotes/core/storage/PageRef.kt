package io.github.goldggs.foliumnotes.core.storage

import io.github.goldggs.foliumnotes.core.ink.PageTemplate

/** One entry of a note's page index: a stable page id and its template. Strokes live in the ink file. */
internal data class PageRef(
    val id: String,
    val template: PageTemplate,
)
