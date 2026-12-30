package io.github.ianthella.foliumnotes.feature.feedback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RedactionTest {
    @Test
    fun emailAddressesBecomePlaceholders() {
        assertThat(Redaction.redact("mail jane.doe@example.com now")).isEqualTo("mail <email> now")
    }

    @Test
    fun ipv4AddressesBecomePlaceholders() {
        assertThat(Redaction.redact("server 192.168.1.20 failed")).isEqualTo("server <ip> failed")
    }

    @Test
    fun compressedIpv6AddressesBecomePlaceholders() {
        assertThat(Redaction.redact("addr 2001:db8::1 ok")).isEqualTo("addr <ip> ok")
    }

    @Test
    fun clockTimesAreLeftAlone() {
        assertThat(Redaction.redact("12:30:45 started")).isEqualTo("12:30:45 started")
    }

    @Test
    fun pathsOutsideTheAppBecomePlaceholders() {
        assertThat(Redaction.redact("file /storage/emulated/0/Download/secret.pdf opened"))
            .isEqualTo("file <path> opened")
    }

    @Test
    fun pathsInsideTheAppKeepOnlyTheAppFolderNames() {
        val root = "/data/user/0/io.github.ianthella.foliumnotes"
        val line = "read $root/files/crash ok"
        assertThat(Redaction.redact(line, listOf(root))).isEqualTo("read app:/files/crash ok")
        assertThat(Redaction.redact(line)).isEqualTo("read <path> ok")
    }

    @Test
    fun githubTokensBecomePlaceholders() {
        assertThat(Redaction.redact("key ghp_abcdefghijklmnopqrstuvwxyz0123 end")).isEqualTo("key <token> end")
    }

    @Test
    fun bearerCredentialsBecomePlaceholders() {
        assertThat(Redaction.redact("Authorization: Bearer abc.def")).isEqualTo("Authorization: Bearer <token>")
    }

    @Test
    fun longTokenLikeStringsBecomePlaceholders() {
        assertThat(Redaction.redact("id 9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c end")).isEqualTo("id <token> end")
    }

    @Test
    fun longWordsWithoutDigitsAreKept() {
        assertThat(Redaction.redact("Antidisestablishmentarianism")).isEqualTo("Antidisestablishmentarianism")
    }

    @Test
    fun ordinaryTextIsUnchanged() {
        val text = "Pen stops on page 3 after 2 minutes"
        assertThat(Redaction.redact(text)).isEqualTo(text)
    }
}
