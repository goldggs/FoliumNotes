package io.github.goldggs.foliumnotes.core.common

/**
 * The only two network endpoints in v1 (spec sections 8 and 9).
 * Keep these the only place the hosts are written in code.
 */
public object Endpoints {
    /** Bug report relay. Accepts POST to the root path. */
    public const val BUG_REPORT_ENDPOINT: String = "https://foliumnotes-relay.goldlol745.workers.dev/"

    /** Latest release metadata for the update check. */
    public const val UPDATE_VERSION_URL: String =
        "https://github.com/ianthella/FoliumNotes/releases/latest/download/version.json"

    /** Latest release APK for the update install. */
    public const val UPDATE_APK_URL: String =
        "https://github.com/ianthella/FoliumNotes/releases/latest/download/FoliumNotes.apk"
}
