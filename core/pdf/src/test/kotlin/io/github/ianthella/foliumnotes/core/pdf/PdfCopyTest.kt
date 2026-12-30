package io.github.ianthella.foliumnotes.core.pdf

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class PdfCopyTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theCopyHasTheSourceBytesAndNoTempFileIsLeft() {
        val destination = File(folder.root, "source.pdf")
        val bytes = ByteArray(70_000) { (it % 251).toByte() }

        val result = copyPdfAtomically(ByteArrayInputStream(bytes), destination)

        assertThat(result).isEqualTo(PdfCopyResult.Copied(bytes.size.toLong()))
        assertThat(destination.readBytes()).isEqualTo(bytes)
        assertThat(folder.root.listFiles()!!.map { it.name }).containsExactly("source.pdf")
    }

    @Test
    fun aCopyReplacesAnEarlierFileWhole() {
        val destination = File(folder.root, "source.pdf")
        destination.writeBytes(ByteArray(500) { 1 })

        copyPdfAtomically(ByteArrayInputStream(byteArrayOf(9, 8, 7)), destination)

        assertThat(destination.readBytes()).isEqualTo(byteArrayOf(9, 8, 7))
    }

    @Test
    fun aMissingFolderFailsWithoutCreatingAnything() {
        val destination = File(folder.root, "missing/source.pdf")

        val result = copyPdfAtomically(ByteArrayInputStream(byteArrayOf(1)), destination)

        assertThat(result).isInstanceOf(PdfCopyResult.Failed::class.java)
        assertThat(destination.exists()).isFalse()
    }
}
