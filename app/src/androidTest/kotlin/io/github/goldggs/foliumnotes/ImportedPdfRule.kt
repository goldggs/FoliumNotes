package io.github.goldggs.foliumnotes

import androidx.test.platform.app.InstrumentationRegistry
import io.github.goldggs.foliumnotes.core.model.Note
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Imports a PDF fixture before the activity starts. The library's view model loads its list when it is created and
 * survives an activity recreate, so an import made after launch would never show in the library. Rules run in order,
 * so this rule must have a lower order than the Compose rule.
 */
internal class ImportedPdfRule(
    private val fixtureName: String,
) : TestRule {
    lateinit var note: Note
        private set

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                val outcome = importFixtureIntoAppLibrary(context, fixtureName)
                note =
                    checkNotNull((outcome as? io.github.goldggs.foliumnotes.core.common.Outcome.Success)?.value) {
                        "The PDF fixture $fixtureName did not import: $outcome"
                    }
                base.evaluate()
            }
        }
}
