package io.github.ianthella.foliumnotes

import android.app.UiAutomation
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File
import java.util.UUID

/**
 * Screenshot review and chrome checks for the main screens (Part E, D154).
 *
 * Each subclass runs the same screens at one size and theme. A rule sets the emulator's size, density, and night mode
 * before the app starts, and restores them afterwards. Every screenshot is saved as a PNG under
 * screenshots/design/<variant>/ in the app's external files folder. CI pulls that folder into the job artifact.
 *
 * Every clickable element on each screen must be at least 48 dp in both directions and must have a label (text or a
 * content description). A failure lists each element that breaks the rule. Results are logged under DESIGN_CHECK.
 */
abstract class DesignReviewBase(
    private val variant: String,
    size: ScreenSize,
    night: Boolean,
) {
    @get:Rule(order = 0)
    val device: TestRule = DeviceConfigRule(size, night)

    @get:Rule(order = 1)
    val pdf = ImportedPdfRule("pages200.pdf")

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val shots: File by lazy {
        File(requireNotNull(context.getExternalFilesDir(null)), "screenshots/design/$variant").apply { mkdirs() }
    }
    private val report = StringBuilder()

    @After
    fun removeNotesAddedByThisTest() {
        removeAppLibraryNotes(context, TITLE_PREFIX)
        File(shots, "checks.txt").writeText(report.toString())
        publish("checks.txt", "text/plain", report.toString().toByteArray())
        // The job log carries the per-element results (D145, D155), and this line says where the PNGs went.
        Log.i(TAG, "folder ${shots.absolutePath} exists=${shots.exists()} files=${shots.listFiles()?.size ?: -1}")
    }

    @Test
    fun libraryWithLongNoteTitleAndNoteEditor() {
        val title = "$TITLE_PREFIX ${"a long note title for the list ".repeat(2)}${shortId()}"
        compose.createNoteAndOpen(context, title)
        shot("note-long")
        checkChrome("note-long")

        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText(title), PAGE_LOAD_TIMEOUT_MS)
        shot("library-long")
        checkChrome("library-long")
    }

    @Test
    fun emptyNoteAndPageList() {
        compose.createNoteAndOpen(context, "${TITLE_PREFIX}empty ${shortId()}")
        shot("note-empty")
        checkChrome("note-empty")

        compose.onNodeWithContentDescription(string("action_more")).performClick()
        compose.onNodeWithText(string("action_pages")).performClick()
        compose.waitForIdle()
        shot("page-list")
        checkChrome("page-list")
    }

    @Test
    fun pdfNoteWithTwoHundredPages() {
        compose.openLibraryNote(pdf.note.title)
        shot("pdf-note")
        checkChrome("pdf-note")
    }

    @Test
    fun settingsScreen() {
        openSettings()
        shot("settings")
        checkChrome("settings")
    }

    @Test
    fun reportComposerEmptyAndWithErrors() {
        openSettings()
        compose.onNodeWithText(string("feedback_report")).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(string("report_title")), PAGE_LOAD_TIMEOUT_MS)
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), PAGE_LOAD_TIMEOUT_MS)
        shot("report-empty")
        checkChrome("report-empty")

        compose.onNodeWithText(string("report_preview")).performClick()
        compose.waitForIdle()
        shot("report-errors")
        checkChrome("report-errors")
    }

    @Test
    fun reportComposerWithLongText() {
        openSettings()
        compose.onNodeWithText(string("feedback_report")).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(string("report_title")), PAGE_LOAD_TIMEOUT_MS)
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), PAGE_LOAD_TIMEOUT_MS)
        typeLong()
        shot("report-long")
        checkChrome("report-long")
    }

    @Test
    fun suggestionComposerEmptyAndLongText() {
        openSettings()
        compose.onNodeWithText(string("feedback_suggest")).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(string("suggest_title")), PAGE_LOAD_TIMEOUT_MS)
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), PAGE_LOAD_TIMEOUT_MS)
        shot("suggestion-empty")
        checkChrome("suggestion-empty")

        typeLong()
        shot("suggestion-long")
        checkChrome("suggestion-long")
    }

    private fun openSettings() {
        compose.waitUntilAtLeastOneExists(hasContentDescription(string("action_more_options")), PAGE_LOAD_TIMEOUT_MS)
        compose.onNodeWithContentDescription(string("action_more_options")).performClick()
        compose.onAllNodesWithText(string("action_settings")).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText(string("settings_title")), PAGE_LOAD_TIMEOUT_MS)
    }

    /** Types a long title and a long description into the first two text fields, so the long-content state shows. */
    private fun typeLong() {
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Long text check ".repeat(6).take(100))
        if (fields.fetchSemanticsNodes().size > 1) {
            fields[1].performTextInput("Long description for the layout check. ".repeat(40).take(1500))
        }
        compose.waitForIdle()
    }

    /**
     * Copies a result to shared Downloads (MediaStore, minSdk 29). The connected-test task uninstalls the app after the
     * run, which removes its external files folder, so CI pulls these from Download/FoliumDesignReview instead (D160).
     */
    private fun publish(
        name: String,
        mime: String,
        bytes: ByteArray,
    ) {
        val resolver = context.contentResolver
        val relative = "Download/FoliumDesignReview/$variant"
        val where = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, where, arrayOf(name, "$relative/"))
        val values =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Log.e(TAG, "publish failed for $name")
            return
        }
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        Log.i(TAG, "published $relative/$name bytes=${bytes.size}")
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val file = File(shots, "$name.png")
        val png =
            java.io
                .ByteArrayOutputStream()
                .also {
                    bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        it,
                    )
                }.toByteArray()
        file.writeBytes(png)
        publish("$name.png", "image/png", png)
        Log.i(TAG, "shot ${file.name} bytes=${file.length()}")
    }

    /** Every clickable element must be 48 dp or larger in both directions and must have a label. */
    private fun checkChrome(screen: String) {
        compose.waitForIdle()
        val density = context.resources.displayMetrics.density
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val failures = mutableListOf<String>()
        nodes.forEach { node ->
            val widthDp = node.size.width / density
            val heightDp = node.size.height / density
            val label =
                node.config
                    .getOrNull(
                        SemanticsProperties.ContentDescription,
                    )?.joinToString(" ")
                    ?.takeIf { it.isNotBlank() }
                    ?: node.config
                        .getOrNull(
                            SemanticsProperties.Text,
                        )?.joinToString(" ") { it.text }
                        ?.takeIf { it.isNotBlank() }
            val line = "$variant $screen: %.0fx%.0f dp, label=%s".format(widthDp, heightDp, label ?: "NONE")
            report.appendLine(line)
            Log.i(TAG, line)
            if (widthDp < MIN_TARGET_DP || heightDp < MIN_TARGET_DP) failures += "small target: $line"
            if (label == null) failures += "no label: $line"
        }
        report.appendLine("$variant $screen: ${nodes.size} clickable, ${failures.size} failures")
        Log.i(TAG, "$variant $screen: ${nodes.size} clickable, ${failures.size} failures")
        assertWithMessage("$variant $screen: touch targets and labels").that(failures).isEmpty()
    }

    /** Looks a string up by name, because the strings live in several feature modules with their own R classes. */
    private fun string(name: String): String =
        context.getString(context.resources.getIdentifier(name, "string", context.packageName))

    private fun shortId(): String = UUID.randomUUID().toString().take(8)

    private companion object {
        const val TAG = "DESIGN_CHECK"
        const val TITLE_PREFIX = "Design review "
        const val MIN_TARGET_DP = 48f
    }
}

/** Phone and tablet sizes, in pixels and density. The dp sizes are 411 x 914 and 800 x 1280. */
enum class ScreenSize(
    val width: Int,
    val height: Int,
    val density: Int,
) {
    PHONE(1080, 2400, 420),
    TABLET(1600, 2560, 320),
}

/** Sets the size, density, and night mode before the app starts, and restores the defaults afterwards. */
class DeviceConfigRule(
    private val size: ScreenSize,
    private val night: Boolean,
) : TestRule {
    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
                shell(automation, "wm size ${size.width}x${size.height}")
                shell(automation, "wm density ${size.density}")
                shell(automation, "cmd uimode night ${if (night) "yes" else "no"}")
                try {
                    base.evaluate()
                } finally {
                    shell(automation, "wm size reset")
                    shell(automation, "wm density reset")
                    shell(automation, "cmd uimode night no")
                }
            }
        }

    private fun shell(
        automation: UiAutomation,
        command: String,
    ) {
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }
}

class PhoneLightDesignReviewTest : DesignReviewBase("phone-light", ScreenSize.PHONE, night = false)

class PhoneDarkDesignReviewTest : DesignReviewBase("phone-dark", ScreenSize.PHONE, night = true)

class TabletLightDesignReviewTest : DesignReviewBase("tablet-light", ScreenSize.TABLET, night = false)

class TabletDarkDesignReviewTest : DesignReviewBase("tablet-dark", ScreenSize.TABLET, night = true)
