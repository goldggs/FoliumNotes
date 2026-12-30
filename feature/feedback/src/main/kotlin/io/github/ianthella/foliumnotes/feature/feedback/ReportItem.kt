package io.github.ianthella.foliumnotes.feature.feedback

/**
 * Diagnostics the user can include. [key] names the field in the JSON body. [defaultOn] is the default checkbox
 * state from the spec. Note content is not in this list, so it can never be attached.
 */
public enum class ReportItem(
    public val key: String,
    public val defaultOn: Boolean,
) {
    APP_VERSION("appVersion", true),
    ANDROID("android", true),
    DEVICE("device", true),
    SCREEN("screen", true),
    STORAGE("freeStorage", true),
    TRIGGER("trigger", true),
    LOG("logLines", true),
    CRASH_TRACE("crashTrace", true),
    PEN("pen", true),
    PEN_WIDTH("penWidth", true),
    TOOL("tool", true),
    PAGE_COUNT("pageCount", false),
    STROKE_COUNT("strokeCount", false),
    NOTE_TITLE("noteTitle", false),
    FOLDER_NAME("folderName", false),
    FILE_NAMES("fileNames", false),
    PDF_NAMES("pdfNames", false),
}
