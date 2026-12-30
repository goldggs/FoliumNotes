package io.github.ianthella.foliumnotes.core.update

/** Why a downloaded update was not installed. The text for each reason lives in feature:update. */
public enum class UpdateRefusal {
    /** The file could not be downloaded, or the download was cut short. */
    DOWNLOAD_FAILED,

    /** The file's SHA-256 is not the one published in version.json. */
    HASH_MISMATCH,

    /** The file is not a readable APK, or the installed app's certificate could not be read. */
    UNREADABLE_APK,

    /** The APK's own version code is not the one listed in version.json. */
    LISTING_MISMATCH,

    /** The APK is signed with a different certificate from the installed app. */
    SIGNER_MISMATCH,

    /** The update is not a higher version code than the installed build. */
    NOT_NEWER,

    /** This device runs an older Android than the update requires. */
    NEEDS_NEWER_ANDROID,
}
