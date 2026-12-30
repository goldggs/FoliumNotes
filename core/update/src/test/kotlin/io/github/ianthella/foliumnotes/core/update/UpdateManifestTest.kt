package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateManifestTest {
    private val hash = "ABCDEF0123456789".repeat(4)

    private fun text(
        code: String = "11",
        sha: String = hash,
    ) = """{"versionCode":$code,"versionName":"1.1.0","apkSha256":"$sha","minSdk":29,"releasedAt":"2026-12-01",""" +
        """"extra":true}"""

    @Test
    fun aValidManifestIsReadAndTheChecksumIsLowercased() {
        val manifest = parseUpdateManifest(text())
        assertThat(manifest?.versionCode).isEqualTo(11)
        assertThat(manifest?.apkSha256).isEqualTo(hash.lowercase())
    }

    @Test
    fun aMissingFieldIsRejected() {
        assertThat(parseUpdateManifest("""{"versionCode":11}""")).isNull()
    }

    @Test
    fun aWrongTypeIsRejected() {
        assertThat(parseUpdateManifest(text(code = "\"eleven\""))).isNull()
    }

    @Test
    fun aChecksumThatIsNotSixtyFourHexDigitsIsRejected() {
        assertThat(parseUpdateManifest(text(sha = "abc"))).isNull()
        assertThat(parseUpdateManifest(text(sha = "z".repeat(64)))).isNull()
    }

    @Test
    fun aVersionCodeBelowOneIsRejected() {
        assertThat(parseUpdateManifest(text(code = "0"))).isNull()
    }

    @Test
    fun notJsonAtAllIsRejected() {
        assertThat(parseUpdateManifest("<html>not found</html>")).isNull()
    }
}
