package io.github.ianthella.foliumnotes.core.storage

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class AtomicFileTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun crashBeforeTheRenameKeepsTheOldFile() {
        val target = temp.newFile("ink.bin").also { it.writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            writeBytesAtomically(target, byteArrayOf(9, 9, 9, 9)) { throw IOException("simulated crash") }
        } catch (expected: IOException) {
            // The simulated crash is expected.
        }
        assertThat(target.readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
        assertThat(
            temp.root
                .listFiles()
                .orEmpty()
                .map { it.name }
                .filter { it.endsWith(".tmp") },
        ).isEmpty()
    }

    @Test
    fun successfulWriteReplacesTheFile() {
        val target = temp.newFile("page.json")
        writeBytesAtomically(target, byteArrayOf(4, 5))
        assertThat(target.readBytes()).isEqualTo(byteArrayOf(4, 5))
    }
}
