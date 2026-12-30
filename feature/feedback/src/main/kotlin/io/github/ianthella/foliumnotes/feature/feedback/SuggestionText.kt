package io.github.ianthella.foliumnotes.feature.feedback

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Builds the diagnostics, preview text, and JSON body of a suggestion. Pure, so it is unit tested. */
public object SuggestionText {
    /** Values for each diagnostic the context or the device can supply. Missing values are not offered. */
    public fun availableValues(
        report: ReportContext,
        facts: DeviceFactsSource,
    ): Map<SuggestionItem, String> {
        val values = linkedMapOf<SuggestionItem, String>()
        values[SuggestionItem.APP_VERSION] = facts.appVersion()
        values[SuggestionItem.TRIGGER] = report.trigger
        values[SuggestionItem.ANDROID] = facts.androidVersion()
        values[SuggestionItem.DEVICE] = facts.device()
        values[SuggestionItem.SCREEN] = facts.screen()
        values[SuggestionItem.STORAGE] = facts.freeStorage()
        penAndTool(report)?.let { values[SuggestionItem.PEN_AND_TOOL] = it }
        report.pageCount?.let { values[SuggestionItem.PAGE_COUNT] = it.toString() }
        report.strokeCount?.let { values[SuggestionItem.STROKE_COUNT] = it.toString() }
        report.noteTitle?.takeIf { it.isNotBlank() }?.let { values[SuggestionItem.NOTE_NAME] = it }
        report.folderName?.takeIf { it.isNotBlank() }?.let { values[SuggestionItem.FOLDER_NAME] = it }
        if (report.fileNames.isNotEmpty()) values[SuggestionItem.FILE_NAMES] = report.fileNames.joinToString("\n")
        return values
    }

    private fun penAndTool(report: ReportContext): String? =
        listOfNotNull(report.pen, report.penWidth, report.tool)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifEmpty { null }

    /** The default checkbox state for [available], in spec order. */
    public fun defaultSelection(available: Collection<SuggestionItem>): Set<SuggestionItem> =
        available.filter { it.defaultOn }.toSet()

    /** The first problem with the fields, or null. Category, title, and description are all required. */
    public fun problemWith(
        title: String,
        description: String,
        category: SuggestionCategory?,
    ): ReportProblem? =
        when {
            category == null -> ReportProblem.CATEGORY_MISSING
            title.trim().isEmpty() -> ReportProblem.TITLE_MISSING
            title.trim().length > ReportText.TITLE_LIMIT -> ReportProblem.TITLE_TOO_LONG
            description.trim().isEmpty() -> ReportProblem.DESCRIPTION_MISSING
            description.length > ReportText.DESCRIPTION_LIMIT -> ReportProblem.DESCRIPTION_TOO_LONG
            else -> null
        }

    /** Redacts every field and keeps only the selected, available diagnostics. */
    public fun preview(
        draft: SuggestionDraft,
        values: Map<SuggestionItem, String>,
        appRoots: List<String> = emptyList(),
    ): SuggestionPreview {
        val diagnostics =
            SuggestionItem.entries
                .filter { it in draft.selected }
                .mapNotNull { item -> values[item]?.let { item.key to Redaction.redact(it, appRoots) } }
        return SuggestionPreview(
            title = Redaction.redact(draft.title.trim(), appRoots),
            category = draft.category,
            description = Redaction.redact(draft.description.trim(), appRoots),
            diagnostics = diagnostics,
        )
    }

    /** The exact text shown in the preview and shared as a file. It matches the sent content. */
    public fun plainText(preview: SuggestionPreview): String =
        buildString {
            appendLine("Title: ${preview.title}")
            appendLine("Category: ${preview.category.wireName}")
            appendLine("Description:")
            appendLine(preview.description)
            appendLine("Diagnostics:")
            for ((key, value) in preview.diagnostics) {
                appendLine("$key:")
                appendLine(value)
            }
        }

    /** The JSON body posted to the suggestions Worker. */
    public fun toJson(preview: SuggestionPreview): JsonObject =
        buildJsonObject {
            put("title", preview.title)
            put("category", preview.category.wireName)
            put("description", preview.description)
            putJsonObject("diagnostics") {
                for ((key, value) in preview.diagnostics) put(key, value)
            }
        }
}
