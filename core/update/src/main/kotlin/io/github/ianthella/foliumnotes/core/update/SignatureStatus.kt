package io.github.ianthella.foliumnotes.core.update

/** What the startup signature check found. Only [Mismatch] shows a warning. */
public sealed interface SignatureStatus {
    /** Debug builds use a debug key, so the check is skipped (spec 11). */
    public data object Skipped : SignatureStatus

    /** The build has no expected certificate embedded, so there is nothing to compare. */
    public data object NotChecked : SignatureStatus

    /** The installed certificate could not be read. Nothing is claimed either way. */
    public data object Unknown : SignatureStatus

    /** The installed certificate is the expected release certificate. */
    public data object Match : SignatureStatus

    /** The installed certificate is not the release certificate. Offline use is never blocked. */
    public data object Mismatch : SignatureStatus
}
