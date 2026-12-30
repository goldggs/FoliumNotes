package io.github.ianthella.foliumnotes.core.update

/** Checks a downloaded APK against its listing and the installed app (spec 8). Pure, so tests need no device. */
public object UpdateVerifier {
    /**
     * Runs the checks in order and returns the first refusal, or null when the update may be installed.
     * [fileSha256] is the SHA-256 of the downloaded file. [archive] and [installed] are null when unreadable.
     */
    public fun verify(
        manifest: UpdateManifest,
        fileSha256: String,
        archive: PackageFacts?,
        installed: PackageFacts?,
        deviceSdk: Int,
    ): UpdateRefusal? {
        if (fileSha256 != manifest.apkSha256) return UpdateRefusal.HASH_MISMATCH
        if (archive == null || installed == null) return UpdateRefusal.UNREADABLE_APK
        return when {
            archive.versionCode != manifest.versionCode -> UpdateRefusal.LISTING_MISMATCH
            archive.signerSha256 == null || archive.signerSha256 != installed.signerSha256 ->
                UpdateRefusal.SIGNER_MISMATCH
            manifest.versionCode <= installed.versionCode -> UpdateRefusal.NOT_NEWER
            manifest.minSdk > deviceSdk -> UpdateRefusal.NEEDS_NEWER_ANDROID
            else -> null
        }
    }
}
