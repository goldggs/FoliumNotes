package io.github.ianthella.foliumnotes.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ConflictNamesTest {
    @Test
    fun freeNameIsReturnedUnchanged() {
        assertThat(ConflictNames.resolve("Biology", listOf("Chemistry"))).isEqualTo("Biology")
    }

    @Test
    fun takenNameGetsNumberTwo() {
        assertThat(ConflictNames.resolve("Biology", listOf("Biology"))).isEqualTo("Biology (2)")
    }

    @Test
    fun numberingSkipsTakenSuffixes() {
        val existing = listOf("Biology", "Biology (2)", "Biology (3)")
        assertThat(ConflictNames.resolve("Biology", existing)).isEqualTo("Biology (4)")
    }

    @Test
    fun comparisonIgnoresCase() {
        assertThat(ConflictNames.resolve("biology", listOf("BIOLOGY"))).isEqualTo("biology (2)")
    }

    @Test
    fun existingSuffixIsNotStackedOnTwice() {
        assertThat(ConflictNames.resolve("Notes (2)", listOf("Notes (2)"))).isEqualTo("Notes (3)")
    }
}
