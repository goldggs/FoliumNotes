package io.github.ianthella.foliumnotes.core.common

/**
 * The network endpoints of the app (spec sections 8, 9, and 10b).
 * Keep these the only place the hosts are written in code.
 */
public object Endpoints {
    /** Bug report relay. Accepts POST to the root path. */
    public const val BUG_REPORT_ENDPOINT: String = "https://foliumnotes-relay.goldlol745.workers.dev/"

    /**
     * Suggestions Worker (Phase 7b). Empty until the owner deploys the Worker and sets the real address. While it is
     * empty, sending a suggestion shows "Suggestions are not available in this build." The entry point stays visible.
     */
    public const val SUGGESTIONS_ENDPOINT: String = ""

    /** Latest release metadata for the update check. */
    public const val UPDATE_VERSION_URL: String =
        "https://github.com/ianthella/FoliumNotes/releases/latest/download/version.json"

    /** Latest release APK for the update install. */
    public const val UPDATE_APK_URL: String =
        "https://github.com/ianthella/FoliumNotes/releases/latest/download/FoliumNotes.apk"
}
