package io.github.ianthella.foliumnotes.core.update

/** The rules for when an update is offered (spec 8). */
public object UpdatePolicy {
    /** Whether [manifest] has a higher version code than the installed build. */
    public fun isNewer(
        manifest: UpdateManifest,
        installedVersionCode: Int,
    ): Boolean = manifest.versionCode > installedVersionCode

    /**
     * A launch check prompts only for a version newer than the one the user last chose "Not now" for. A later
     * release brings the prompt back.
     */
    public fun promptOnLaunch(
        manifest: UpdateManifest,
        installedVersionCode: Int,
        dismissedVersionCode: Int,
    ): Boolean = isNewer(manifest, installedVersionCode) && manifest.versionCode > dismissedVersionCode
}
