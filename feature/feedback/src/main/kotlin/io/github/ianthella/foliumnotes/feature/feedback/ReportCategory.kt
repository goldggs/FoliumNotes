package io.github.ianthella.foliumnotes.feature.feedback

/** Categories offered in the report composer. [wireName] is the value the relay accepts (BUILD_PROMPT section 9.4). */
public enum class ReportCategory(
    public val wireName: String,
) {
    DRAWING("Drawing"),
    PDF("PDF"),
    FOLDERS("Folders"),
    IMPORT_EXPORT("Import or export"),
    OTHER("Other"),
    CRASH("Crash"),
}
