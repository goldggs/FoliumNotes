package io.github.ianthella.foliumnotes.feature.feedback

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Builds the diagnostics, the preview text, and the JSON body of a bug report. Pure, so it is unit tested. */
public object ReportText {
    public const val LOG_LINE_LIMIT: Int = 50
    public const val LOG_TEXT_LIMIT: Int = 6_000
    public const val TITLE_LIMIT: Int = 100
    public const val DESCRIPTION_LIMIT: Int = 2000

    /**
     * Values for each diagnostic the context or the device can supply. Items without a value are left out, so
     * their checkboxes are not offered. The crash trace is only present when [crashTrace] is not null.
     */
    public fun availableValues(
        report: ReportContext,
        facts: DeviceFactsSource,
        crashTrace: String?,
    ): Map<ReportItem, String> {
        val values = linkedMapOf<ReportItem, String>()
        values[ReportItem.APP_VERSION] = facts.appVersion()
        values[ReportItem.ANDROID] = facts.androidVersion()
        values[ReportItem.DEVICE] = facts.device()
        values[ReportItem.SCREEN] = facts.screen()
        values[ReportItem.STORAGE] = facts.freeStorage()
        values[ReportItem.TRIGGER] = report.trigger
        logText(facts.recentLogLines())?.let { values[ReportItem.LOG] = it }
        crashTrace?.takeIf { it.isNotBlank() }?.let { values[ReportItem.CRASH_TRACE] = it }
        addContextValues(report, values)
        return values
    }

    private fun addContextValues(
        report: ReportContext,
        values: MutableMap<ReportItem, String>,
    ) {
        putIfPresent(values, ReportItem.PEN, report.pen)
        putIfPresent(values, ReportItem.PEN_WIDTH, report.penWidth)
        putIfPresent(values, ReportItem.TOOL, report.tool)
        putIfPresent(values, ReportItem.PAGE_COUNT, report.pageCount?.toString())
        putIfPresent(values, ReportItem.STROKE_COUNT, report.strokeCount?.toString())
        putIfPresent(values, ReportItem.NOTE_TITLE, report.noteTitle)
        putIfPresent(values, ReportItem.FOLDER_NAME, report.folderName)
        putIfPresent(values, ReportItem.FILE_NAMES, report.fileNames.joinToString("\n").ifEmpty { null })
        putIfPresent(values, ReportItem.PDF_NAMES, report.pdfNames.joinToString("\n").ifEmpty { null })
    }

    private fun putIfPresent(
        values: MutableMap<ReportItem, String>,
        item: ReportItem,
        value: String?,
    ) {
        if (!value.isNullOrBlank()) values[item] = value
    }

    private fun logText(lines: List<String>): String? {
        if (lines.isEmpty()) return null
        return lines.takeLast(LOG_LINE_LIMIT).joinToString("\n").take(LOG_TEXT_LIMIT)
    }

    /** The default checkbox state for [available], in spec order. */
    public fun defaultSelection(available: Collection<ReportItem>): Set<ReportItem> =
        available.filter { it.defaultOn }.toSet()

    /** Redacts every field and keeps only the diagnostics that are selected and available. */
    public fun preview(
        draft: ReportDraft,
        values: Map<ReportItem, String>,
        appRoots: List<String> = emptyList(),
    ): ReportPreview {
        val diagnostics =
            ReportItem.entries
                .filter { it in draft.selected }
                .mapNotNull { item -> values[item]?.let { item.key to Redaction.redact(it, appRoots) } }
        return ReportPreview(
            title = Redaction.redact(draft.title.trim(), appRoots),
            category = draft.category,
            description = Redaction.redact(draft.description.trim(), appRoots),
            diagnostics = diagnostics,
        )
    }

    /** The first problem with a title and description, or null when both are acceptable. */
    public fun problemWith(
        title: String,
        description: String,
    ): ReportProblem? =
        when {
            title.trim().isEmpty() -> ReportProblem.TITLE_MISSING
            title.trim().length > TITLE_LIMIT -> ReportProblem.TITLE_TOO_LONG
            description.length > DESCRIPTION_LIMIT -> ReportProblem.DESCRIPTION_TOO_LONG
            else -> null
        }

    /** The exact text shown in the preview and shared as a file. It matches the sent content line for line. */
    public fun plainText(preview: ReportPreview): String =
        buildString {
            appendLine("Title: ${preview.title}")
            appendLine("Category: ${preview.category.wireName}")
            appendLine("Description:")
            appendLine(preview.description.ifEmpty { "(none)" })
            appendLine("Diagnostics:")
            for ((key, value) in preview.diagnostics) {
                appendLine("$key:")
                appendLine(value)
            }
        }

    /** The JSON body posted to the relay. Diagnostics are nested under one object. */
    public fun toJson(preview: ReportPreview): JsonObject =
        buildJsonObject {
            put("title", preview.title)
            put("category", preview.category.wireName)
            put("description", preview.description)
            putJsonObject("diagnostics") {
                for ((key, value) in preview.diagnostics) put(key, value)
            }
        }
}
