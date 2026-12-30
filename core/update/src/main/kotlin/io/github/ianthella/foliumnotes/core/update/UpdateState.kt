package io.github.ianthella.foliumnotes.core.update

import java.io.File

/** Where the update check and install are. The update prompt and Settings both read this. */
public sealed interface UpdateState {
    /** Nothing to show. */
    public data object Idle : UpdateState

    /** A check is running. */
    public data object Checking : UpdateState

    /** The installed build is the newest. Shown after a manual check. */
    public data object UpToDate : UpdateState

    /** The check could not finish. [manual] is false for the check at launch, which shows a short message. */
    public data class CheckFailed(
        public val manual: Boolean,
    ) : UpdateState

    /** A newer build is available. */
    public data class Available(
        public val manifest: UpdateManifest,
    ) : UpdateState

    /** The APK is downloading and being checked. */
    public data class Downloading(
        public val manifest: UpdateManifest,
    ) : UpdateState

    /** The download was refused and deleted. */
    public data class Refused(
        public val reason: UpdateRefusal,
    ) : UpdateState

    /** The APK is verified, but this app may not install packages yet. */
    public data class NeedsInstallPermission(
        public val file: File,
    ) : UpdateState

    /** The APK is verified and can be handed to the system installer. */
    public data class ReadyToInstall(
        public val file: File,
    ) : UpdateState
}
