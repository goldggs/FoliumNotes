package io.github.ianthella.foliumnotes

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Automated part of the forbidden-defaults check (spec section 3, D153). It reads every main source and resource file
 * in the repository. A visual review of each screen is recorded in docs/DESIGN.md, because a test cannot judge taste.
 * Unit tests run with the app module as the working directory, so the repository root is one level up.
 */
class ForbiddenDefaultsTest {
    private val repoRoot = File("..").canonicalFile

    private val mainFiles: List<File> by lazy {
        repoRoot
            .walkTopDown()
            .onEnter { dir -> dir.name !in skippedDirs }
            .filter { file -> file.isFile && file.extension in setOf("kt", "java", "xml") }
            .filter { file -> file.path.contains("${File.separator}src${File.separator}main${File.separator}") }
            .toList()
    }

    private fun hitsFor(
        pattern: Regex,
        files: List<File> = mainFiles,
    ): List<String> =
        files.flatMap { file ->
            pattern.findAll(file.readText()).map { "${file.relativeTo(repoRoot)}: ${it.value}" }.toList()
        }

    @Test
    fun noGenericCopyFromTheForbiddenList() {
        // Spec section 3: generic copy such as "Get started", "Elevate your notes", "Seamless", "Powerful", "Unlock".
        val phrases = Regex("(?i)get started|elevate your notes|seamless|powerful|unlock")
        val hits = hitsFor(phrases, mainFiles.filter { it.extension == "xml" })
        assertWithMessage("generic copy in strings").that(hits).isEmpty()
    }

    @Test
    fun noButtonSaysOkOrContinue() {
        // Spec section 3: buttons say what happens, so "OK" and "Continue" are not used as labels.
        val labels = Regex(">\\s*(OK|Ok|ok|Continue|continue)\\s*<")
        val hits = hitsFor(labels, mainFiles.filter { it.extension == "xml" })
        assertWithMessage("button labels that name no action").that(hits).isEmpty()
    }

    @Test
    fun noSystemOrReflexFontFamilies() {
        // Spec section 3: no Inter, Roboto, or the system font chosen by reflex. The one typeface is Literata.
        val fonts = Regex("(?i)\\bRoboto\\b|\\bInter\\b|FontFamily\\.(Default|SansSerif|Monospace|Serif|Cursive)")
        val hits = hitsFor(fonts)
        assertWithMessage("system or reflex font use").that(hits).isEmpty()
    }

    @Test
    fun noGradientFills() {
        // Spec section 3: no purple, indigo, or blue-to-purple gradients, and no gradient-filled headline text.
        val gradients =
            Regex("Brush\\.(linearGradient|verticalGradient|horizontalGradient|radialGradient|sweepGradient)")
        val hits = hitsFor(gradients)
        assertWithMessage("gradient fills").that(hits).isEmpty()
    }

    @Test
    fun noPurpleOrIndigoColors() {
        // Spec section 3: no purple or indigo. A colour with hue from 240 to 300 degrees and saturation above 0.3 is
        // flagged. Colours are read from hex literals in Kotlin and XML.
        val colour = Regex("(?:#|0xFF)([0-9A-Fa-f]{6})\\b")
        // The pen colour palette in core/ink is the user's own choice of ink, so it is content and not chrome (D153).
        val chromeFiles = mainFiles.filter { !it.path.contains("core${File.separator}ink${File.separator}") }
        val hits =
            chromeFiles.flatMap { file ->
                colour
                    .findAll(file.readText())
                    .mapNotNull { match ->
                        val hex = match.groupValues[1]
                        val (hue, saturation) = hueAndSaturation(hex)
                        if (hue in 240.0..300.0 && saturation > 0.3) "${file.relativeTo(repoRoot)}: #$hex" else null
                    }.toList()
            }
        assertWithMessage("purple or indigo colours").that(hits).isEmpty()
    }

    private fun hueAndSaturation(hex: String): Pair<Double, Double> {
        val r = hex.substring(0, 2).toInt(16) / 255.0
        val g = hex.substring(2, 4).toInt(16) / 255.0
        val b = hex.substring(4, 6).toInt(16) / 255.0
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (delta == 0.0) return 0.0 to 0.0
        val saturation = delta / (1 - kotlin.math.abs(max + min - 1))
        val hue =
            60 *
                when (max) {
                    r -> ((g - b) / delta) % 6
                    g -> (b - r) / delta + 2
                    else -> (r - g) / delta + 4
                }
        return (if (hue < 0) hue + 360 else hue) to saturation
    }

    private companion object {
        val skippedDirs = setOf("build", ".git", ".gradle", "node_modules", ".idea", "outputs")
    }
}
