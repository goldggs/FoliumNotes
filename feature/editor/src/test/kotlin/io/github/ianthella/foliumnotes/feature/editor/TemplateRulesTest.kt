package io.github.ianthella.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import org.junit.Test

class TemplateRulesTest {
    private val step = TemplateRules.STEP_MM * PageGeometry.UNITS_PER_MM

    @Test
    fun blankPageHasNoMarks() {
        assertThat(TemplateRules.horizontalRules(PageTemplate.BLANK)).isEmpty()
        assertThat(TemplateRules.verticalRules(PageTemplate.BLANK)).isEmpty()
        assertThat(TemplateRules.dots(PageTemplate.BLANK)).isEmpty()
    }

    @Test
    fun linedPageHasEveryFiveMillimetreRuleDownThePage() {
        val rules = TemplateRules.horizontalRules(PageTemplate.LINED)
        assertThat(rules).hasSize(59)
        assertThat(rules.first()).isWithin(EPS).of(step)
        assertThat(rules.zipWithNext { a, b -> b - a }.all { kotlin.math.abs(it - step) < EPS }).isTrue()
        assertThat(rules.last()).isLessThan(PageGeometry.HEIGHT)
        assertThat(TemplateRules.verticalRules(PageTemplate.LINED)).isEmpty()
    }

    @Test
    fun gridPageHasRulesInBothDirections() {
        assertThat(TemplateRules.horizontalRules(PageTemplate.GRID)).hasSize(59)
        val columns = TemplateRules.verticalRules(PageTemplate.GRID)
        assertThat(columns).isNotEmpty()
        assertThat(columns.last()).isLessThan(PageGeometry.WIDTH)
        assertThat(TemplateRules.dots(PageTemplate.GRID)).isEmpty()
    }

    @Test
    fun dottedPageHasADotAtEveryCrossingAndNoRules() {
        val dots = TemplateRules.dots(PageTemplate.DOTTED)
        val columns = TemplateRules.verticalRules(PageTemplate.GRID).size
        assertThat(dots).hasSize(59 * columns)
        assertThat(TemplateRules.horizontalRules(PageTemplate.DOTTED)).isEmpty()
        assertThat(dots.all { (x, y) -> x in 0f..PageGeometry.WIDTH && y in 0f..PageGeometry.HEIGHT }).isTrue()
    }

    private companion object {
        const val EPS = 0.001f
    }
}
