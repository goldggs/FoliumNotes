package io.github.ianthella.foliumnotes.feature.feedback

/** Categories for a suggestion. [wireName] is the value the suggestions Worker accepts (BUILD_PROMPT 10b). */
public enum class SuggestionCategory(
    public val wireName: String,
) {
    MISSING_FEATURE("Missing feature"),
    TUNE("Tune something"),
    OTHER("Other"),
}

/**
 * Diagnostics a suggestion can include. [key] names the field in the JSON body. [defaultOn] is the spec default.
 * Note content is not in this list, so it can never be attached.
 */
public enum class SuggestionItem(
    public val key: String,
    public val defaultOn: Boolean,
) {
    APP_VERSION("appVersion", true),
    TRIGGER("screen", true),
    ANDROID("android", false),
    DEVICE("device", false),
    SCREEN("screenSize", false),
    STORAGE("freeStorage", false),
    PEN_AND_TOOL("penAndTool", false),
    PAGE_COUNT("pageCount", false),
    STROKE_COUNT("strokeCount", false),
    NOTE_NAME("noteName", false),
    FOLDER_NAME("folderName", false),
    FILE_NAMES("fileNames", false),
}

/** What the user entered for a suggestion. */
public data class SuggestionDraft(
    val title: String,
    val category: SuggestionCategory,
    val description: String,
    val selected: Set<SuggestionItem>,
)

/** The exact content of a suggestion after redaction. This is what the preview shows and what gets sent. */
public data class SuggestionPreview(
    val title: String,
    val category: SuggestionCategory,
    val description: String,
    val diagnostics: List<Pair<String, String>>,
)
