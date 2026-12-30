package io.github.ianthella.foliumnotes.feature.feedback

/**
 * What the host screen knows about the report. A null or empty value means the item is not available from that
 * screen, so its checkbox is not offered.
 */
public data class ReportContext(
    val trigger: String,
    val pen: String? = null,
    val penWidth: String? = null,
    val tool: String? = null,
    val pageCount: Int? = null,
    val strokeCount: Int? = null,
    val noteTitle: String? = null,
    val folderName: String? = null,
    val fileNames: List<String> = emptyList(),
    val pdfNames: List<String> = emptyList(),
)

/** Facts about the device and the app. Implemented on Android by AndroidDeviceFacts. */
public interface DeviceFactsSource {
    /** The app version name and version code. */
    public fun appVersion(): String

    /** The Android release and API level. */
    public fun androidVersion(): String

    /** The manufacturer and model. */
    public fun device(): String

    /** The screen size in pixels and the density. */
    public fun screen(): String

    /** Free storage in 1 GB buckets. */
    public fun freeStorage(): String

    /** The most recent log lines of this app, unredacted. The composer redacts them. */
    public fun recentLogLines(): List<String>

    /** The app's own storage roots, so redaction can shorten paths inside them. Empty when unknown. */
    public fun appRoots(): List<String> = emptyList()
}

/** What the user entered in the composer. */
public data class ReportDraft(
    val title: String,
    val category: ReportCategory,
    val description: String,
    val selected: Set<ReportItem>,
)

/** The exact content of a report, after redaction. This is what the preview shows and what gets sent. */
public data class ReportPreview(
    val title: String,
    val category: ReportCategory,
    val description: String,
    val diagnostics: List<Pair<String, String>>,
)

/** A field problem that stops the report from being previewed or sent. */
public enum class ReportProblem {
    TITLE_MISSING,
    TITLE_TOO_LONG,
    DESCRIPTION_TOO_LONG,
    DESCRIPTION_MISSING,
    CATEGORY_MISSING,
}
