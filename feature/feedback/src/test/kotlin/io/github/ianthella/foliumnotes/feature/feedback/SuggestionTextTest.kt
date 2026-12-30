package io.github.ianthella.foliumnotes.feature.feedback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SuggestionTextTest {
    private val facts =
        object : DeviceFactsSource {
            override fun appVersion() = "1.0.0 (29)"

            override fun androidVersion() = "Android 15 (API 35)"

            override fun device() = "Acme Tab 10"

            override fun screen() = "1200 x 1920 px, 320 dpi"

            override fun freeStorage() = "3 to 4 GB"

            override fun recentLogLines() = emptyList<String>()
        }

    private val context =
        ReportContext(
            trigger = "Settings > Send a suggestion",
            pen = "fountain",
            penWidth = "2 mm",
            tool = "pen",
            pageCount = 4,
        )

    @Test
    fun defaultsAreTheAppVersionAndTheScreenTheUserWasOn() {
        val values = SuggestionText.availableValues(context, facts)
        assertThat(values).containsKey(SuggestionItem.ANDROID)
        assertThat(values).containsKey(SuggestionItem.PAGE_COUNT)
        assertThat(SuggestionText.defaultSelection(values.keys))
            .containsExactly(SuggestionItem.APP_VERSION, SuggestionItem.TRIGGER)
    }

    @Test
    fun penAndToolAreJoinedIntoOneValue() {
        val values = SuggestionText.availableValues(context, facts)
        assertThat(values[SuggestionItem.PEN_AND_TOOL]).isEqualTo("fountain, 2 mm, pen")
    }

    @Test
    fun categoryTitleAndDescriptionAreRequired() {
        assertThat(SuggestionText.problemWith("t", "d", null)).isEqualTo(ReportProblem.CATEGORY_MISSING)
        assertThat(
            SuggestionText.problemWith("  ", "d", SuggestionCategory.TUNE),
        ).isEqualTo(ReportProblem.TITLE_MISSING)
        assertThat(SuggestionText.problemWith("t", "", SuggestionCategory.TUNE))
            .isEqualTo(ReportProblem.DESCRIPTION_MISSING)
        assertThat(SuggestionText.problemWith("x".repeat(101), "d", SuggestionCategory.OTHER))
            .isEqualTo(ReportProblem.TITLE_TOO_LONG)
        assertThat(SuggestionText.problemWith("t", "x".repeat(2001), SuggestionCategory.OTHER))
            .isEqualTo(ReportProblem.DESCRIPTION_TOO_LONG)
        assertThat(SuggestionText.problemWith("t", "d", SuggestionCategory.MISSING_FEATURE)).isNull()
    }

    @Test
    fun categoriesUseTheSpecNames() {
        assertThat(SuggestionCategory.entries.map { it.wireName })
            .containsExactly("Missing feature", "Tune something", "Other")
            .inOrder()
    }

    @Test
    fun previewRedactsAndTheExactTextMatchesWhatIsSent() {
        val values = SuggestionText.availableValues(context, facts)
        val draft =
            SuggestionDraft(
                title = "Ask jane@example.com",
                category = SuggestionCategory.MISSING_FEATURE,
                description = "Add a grid",
                selected = SuggestionText.defaultSelection(values.keys),
            )
        val preview = SuggestionText.preview(draft, values)
        assertThat(preview.title).isEqualTo("Ask <email>")
        val text = SuggestionText.plainText(preview)
        assertThat(text).contains("Category: Missing feature")
        assertThat(text).contains("Description:\nAdd a grid")
        assertThat(text).contains("appVersion:\n1.0.0 (29)")
        assertThat(text).doesNotContain("jane@example.com")
        assertThat(text).doesNotContain("device:")
    }

    @Test
    fun jsonBodyCarriesOnlyTheSelectedDiagnostics() {
        val values = SuggestionText.availableValues(context, facts)
        val draft =
            SuggestionDraft(
                title = "Grid",
                category = SuggestionCategory.TUNE,
                description = "Make the grid finer",
                selected = setOf(SuggestionItem.APP_VERSION),
            )
        val json = SuggestionText.toJson(SuggestionText.preview(draft, values))
        assertThat(json["category"].toString()).isEqualTo("\"Tune something\"")
        assertThat(json["diagnostics"].toString()).isEqualTo("{\"appVersion\":\"1.0.0 (29)\"}")
    }
}
