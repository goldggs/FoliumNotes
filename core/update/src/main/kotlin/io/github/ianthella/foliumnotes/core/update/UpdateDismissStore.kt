package io.github.ianthella.foliumnotes.core.update

/** Remembers the version code the user chose "Not now" for. */
public interface UpdateDismissStore {
    /** The version code last dismissed, or 0 when none. */
    public fun dismissedVersionCode(): Int

    /** Remembers [versionCode] as dismissed. */
    public fun dismiss(versionCode: Int)
}
