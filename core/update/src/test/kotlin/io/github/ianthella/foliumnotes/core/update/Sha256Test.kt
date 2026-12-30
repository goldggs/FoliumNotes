package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Sha256Test {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theBytesOfAbcHaveTheKnownDigest() {
        assertThat(sha256Hex("abc".toByteArray()))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test
    fun aFileHashesToTheSameDigestAsItsBytes() {
        val file = File(folder.root, "sample.bin").apply { writeBytes("abc".toByteArray()) }
        assertThat(sha256Hex(file)).isEqualTo(sha256Hex("abc".toByteArray()))
    }
}
