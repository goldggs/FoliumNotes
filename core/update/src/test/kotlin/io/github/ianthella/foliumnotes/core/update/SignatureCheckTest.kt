package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SignatureCheckTest {
    private val release = "8F3D0A1B2C3D4E5F60718293A4B5C6D7E8F90A1B2C3D4E5F60718293A4B5C6D7"

    // The same digest as the release value, written the way keytool prints it: lowercase pairs with colons.
    private val installedSame = release.lowercase().chunked(2).joinToString(":")
    private val installedOther = "00".repeat(32)

    @Test
    fun debugBuildsSkipTheCheckWhateverTheCertificate() {
        assertThat(checkSignature(true, release, installedOther)).isEqualTo(SignatureStatus.Skipped)
        assertThat(checkSignature(true, "", null)).isEqualTo(SignatureStatus.Skipped)
    }

    @Test
    fun releaseBuildWithoutAnEmbeddedCertificateIsNotChecked() {
        assertThat(checkSignature(false, "", installedSame)).isEqualTo(SignatureStatus.NotChecked)
        assertThat(checkSignature(false, "  ", installedSame)).isEqualTo(SignatureStatus.NotChecked)
    }

    @Test
    fun anUnreadableInstalledCertificateIsUnknownNotAMismatch() {
        assertThat(checkSignature(false, release, null)).isEqualTo(SignatureStatus.Unknown)
        assertThat(checkSignature(false, release, "")).isEqualTo(SignatureStatus.Unknown)
    }

    @Test
    fun matchingCertificateIsAMatchWhateverTheFormatting() {
        assertThat(checkSignature(false, release, installedSame)).isEqualTo(SignatureStatus.Match)
        assertThat(checkSignature(false, release.lowercase(), release)).isEqualTo(SignatureStatus.Match)
    }

    @Test
    fun otherCertificateIsAMismatch() {
        assertThat(checkSignature(false, release, installedOther)).isEqualTo(SignatureStatus.Mismatch)
    }

    @Test
    fun normalizeDropsSeparatorsAndKeepsHexDigits() {
        assertThat(normalizeDigest("AB:cd 0f")).isEqualTo("abcd0f")
        assertThat(normalizeDigest("xyz")).isEmpty()
    }
}
