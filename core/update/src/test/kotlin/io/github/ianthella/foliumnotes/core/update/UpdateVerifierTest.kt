package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateVerifierTest {
    private val hash = "a".repeat(64)
    private val manifest = UpdateManifest(11, "1.1.0", hash, 29, "2026-12-01")
    private val installed = PackageFacts(10, "our-signer")
    private val good = PackageFacts(11, "our-signer")

    private fun verify(
        fileSha256: String = hash,
        archive: PackageFacts? = good,
        installedFacts: PackageFacts? = installed,
        sdk: Int = 34,
        target: UpdateManifest = manifest,
    ) = UpdateVerifier.verify(target, fileSha256, archive, installedFacts, sdk)

    @Test
    fun aMatchingUpdatePasses() {
        assertThat(verify()).isNull()
    }

    @Test
    fun aHashMismatchIsRefused() {
        assertThat(verify(fileSha256 = "b".repeat(64))).isEqualTo(UpdateRefusal.HASH_MISMATCH)
    }

    @Test
    fun anUnreadableArchiveIsRefused() {
        assertThat(verify(archive = null)).isEqualTo(UpdateRefusal.UNREADABLE_APK)
    }

    @Test
    fun anUnknownInstalledCertificateIsRefused() {
        assertThat(verify(installedFacts = null)).isEqualTo(UpdateRefusal.UNREADABLE_APK)
    }

    @Test
    fun anApkWithAnotherVersionCodeThanTheListingIsRefused() {
        assertThat(verify(archive = PackageFacts(12, "our-signer"))).isEqualTo(UpdateRefusal.LISTING_MISMATCH)
    }

    @Test
    fun aDifferentSignerIsRefused() {
        assertThat(verify(archive = PackageFacts(11, "someone-else"))).isEqualTo(UpdateRefusal.SIGNER_MISMATCH)
    }

    @Test
    fun aMissingSignerIsRefused() {
        assertThat(verify(archive = PackageFacts(11, null))).isEqualTo(UpdateRefusal.SIGNER_MISMATCH)
    }

    @Test
    fun aDowngradeIsRefused() {
        val same = PackageFacts(10, "our-signer")
        val listing = UpdateManifest(10, "1.0.0", hash, 29, "2026-12-01")
        assertThat(verify(archive = same, target = listing)).isEqualTo(UpdateRefusal.NOT_NEWER)
    }

    @Test
    fun anUpdateNeedingANewerAndroidIsRefused() {
        assertThat(verify(sdk = 28)).isEqualTo(UpdateRefusal.NEEDS_NEWER_ANDROID)
    }
}
