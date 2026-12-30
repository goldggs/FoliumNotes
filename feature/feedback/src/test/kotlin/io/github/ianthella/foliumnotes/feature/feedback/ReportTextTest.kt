package io.github.ianthella.foliumnotes.feature.feedback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReportTextTest {
    private val facts =
        object : DeviceFactsSource {
            override fun appVersion() = "1.0.0 (29)"

            override fun androidVersion() = "Android 15 (API 35)"

            override fun device() = "Acme Tab 10"

            override fun screen() = "1200 x 1920 px, 320 dpi"

            override fun freeStorage() = "3 to 4 GB"

            override fun recentLogLines() = listOf("12-27 10:22:33 I/Foo: started")
        }

    private val settingsContext = ReportContext(trigger = "Settings > Report a problem", pen = "fountain")

    @Test
    fun defaultsIncludeTheSpecItemsAndLeaveNoteDetailsOut() {
        val values = ReportText.availableValues(settingsContext, facts, crashTrace = null)
        assertThat(values.keys)
            .containsExactly(
                ReportItem.APP_VERSION,
                ReportItem.ANDROID,
                ReportItem.DEVICE,
                ReportItem.SCREEN,
                ReportItem.STORAGE,
                ReportItem.TRIGGER,
                ReportItem.LOG,
                ReportItem.PEN,
            ).inOrder()
        assertThat(ReportText.defaultSelection(values.keys)).containsExactlyElementsIn(values.keys)
    }

    @Test
    fun optionalItemsAreOffByDefaultEvenWhenAvailable() {
        val context = settingsContext.copy(pageCount = 5, noteTitle = "Lecture", fileNames = listOf("a.pdf"))
        val values = ReportText.availableValues(context, facts, crashTrace = null)
        assertThat(values).containsKey(ReportItem.PAGE_COUNT)
        assertThat(values).containsKey(ReportItem.NOTE_TITLE)
        val selected = ReportText.defaultSelection(values.keys)
        assertThat(selected).doesNotContain(ReportItem.PAGE_COUNT)
        assertThat(selected).doesNotContain(ReportItem.NOTE_TITLE)
        assertThat(selected).doesNotContain(ReportItem.FILE_NAMES)
    }

    @Test
    fun crashTraceAppearsOnlyWhenThereIsOne() {
        assertThat(ReportText.availableValues(settingsContext, facts, null)).doesNotContainKey(ReportItem.CRASH_TRACE)
        val values = ReportText.availableValues(settingsContext, facts, "java.lang.IllegalStateException")
        assertThat(values[ReportItem.CRASH_TRACE]).isEqualTo("java.lang.IllegalStateException")
    }

    @Test
    fun onlyTheLastFiftyLogLinesAreKept() {
        val many =
            object : DeviceFactsSource by facts {
                override fun recentLogLines() = (1..60).map { "line $it" }
            }
        val log = ReportText.availableValues(settingsContext, many, null)[ReportItem.LOG].orEmpty()
        val lines = log.lines()
        assertThat(lines).hasSize(ReportText.LOG_LINE_LIMIT)
        assertThat(lines.first()).isEqualTo("line 11")
        assertThat(lines.last()).isEqualTo("line 60")
    }

    @Test
    fun previewRedactsEveryFieldAndKeepsOnlySelectedDiagnostics() {
        val values = ReportText.availableValues(settingsContext, facts, null)
        val draft =
            ReportDraft(
                title = "  Mail jane@example.com  ",
                category = ReportCategory.DRAWING,
                description = "Opened /storage/emulated/0/Download/x.pdf",
                selected = setOf(ReportItem.APP_VERSION),
            )
        val preview = ReportText.preview(draft, values)
        assertThat(preview.title).isEqualTo("Mail <email>")
        assertThat(preview.description).isEqualTo("Opened <path>")
        assertThat(preview.diagnostics).containsExactly(ReportItem.APP_VERSION.key to "1.0.0 (29)")
    }

    @Test
    fun plainTextIsTheExactTextThatGetsSent() {
        val values = ReportText.availableValues(settingsContext, facts, null)
        val draft = ReportDraft("Pen stops", ReportCategory.DRAWING, "", ReportText.defaultSelection(values.keys))
        val preview = ReportText.preview(draft, values)
        val text = ReportText.plainText(preview)
        assertThat(text).contains("Title: Pen stops")
        assertThat(text).contains("Category: Drawing")
        assertThat(text).contains("Description:\n(none)")
        assertThat(text).contains("appVersion:\n1.0.0 (29)")
        assertThat(text).contains("device:\nAcme Tab 10")
        assertThat(text).contains("pen:\nfountain")
    }

    @Test
    fun jsonBodyNestsDiagnosticsUnderOneObject() {
        val values = ReportText.availableValues(settingsContext, facts, null)
        val draft = ReportDraft("Pen stops", ReportCategory.CRASH, "", setOf(ReportItem.APP_VERSION))
        val json = ReportText.toJson(ReportText.preview(draft, values))
        assertThat(json["title"].toString()).isEqualTo("\"Pen stops\"")
        assertThat(json["category"].toString()).isEqualTo("\"Crash\"")
        assertThat(json["diagnostics"].toString()).isEqualTo("{\"appVersion\":\"1.0.0 (29)\"}")
    }

    @Test
    fun titleAndDescriptionLimitsAreChecked() {
        assertThat(ReportText.problemWith("   ", "")).isEqualTo(ReportProblem.TITLE_MISSING)
        assertThat(ReportText.problemWith("x".repeat(101), "")).isEqualTo(ReportProblem.TITLE_TOO_LONG)
        assertThat(ReportText.problemWith("ok", "x".repeat(2001))).isEqualTo(ReportProblem.DESCRIPTION_TOO_LONG)
        assertThat(ReportText.problemWith("x".repeat(100), "x".repeat(2000))).isNull()
    }
}
