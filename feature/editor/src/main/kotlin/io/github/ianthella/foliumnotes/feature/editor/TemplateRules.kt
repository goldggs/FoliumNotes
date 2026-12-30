package io.github.ianthella.foliumnotes.feature.editor

import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import io.github.ianthella.foliumnotes.core.ink.PageTemplate

/** Where a template's marks sit, in page units. Pure, so the layout is tested on the JVM. */
internal object TemplateRules {
    /** Distance between marks: 5 mm. */
    const val STEP_MM: Float = 5f

    private val step: Float = STEP_MM * PageGeometry.UNITS_PER_MM

    private val dotPositions: List<Pair<Float, Float>> by lazy {
        val ys = marks(PageGeometry.HEIGHT)
        val xs = marks(PageGeometry.WIDTH)
        ys.flatMap { y -> xs.map { x -> x to y } }
    }

    /** Y positions of the horizontal rules. Lined and grid pages have them. */
    fun horizontalRules(template: PageTemplate): List<Float> =
        if (template == PageTemplate.LINED || template == PageTemplate.GRID) marks(PageGeometry.HEIGHT) else emptyList()

    /** X positions of the vertical rules. Only grid pages have them. */
    fun verticalRules(template: PageTemplate): List<Float> =
        if (template == PageTemplate.GRID) marks(PageGeometry.WIDTH) else emptyList()

    /** Dot centres. Only dotted pages have them; the list is computed once. */
    fun dots(template: PageTemplate): List<Pair<Float, Float>> =
        if (template == PageTemplate.DOTTED) dotPositions else emptyList()

    /** Marks every [step] units, starting one step in, while they stay inside [limit]. */
    private fun marks(limit: Float): List<Float> =
        generateSequence(step) { it + step }.takeWhile { it < limit }.toList()
}
