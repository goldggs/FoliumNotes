package io.github.ianthella.foliumnotes.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NameRulesTest {
    @Test
    fun blankNamesAreEmpty() {
        assertThat(NameRules.problemWith("")).isEqualTo(NameProblem.EMPTY)
        assertThat(NameRules.problemWith("   ")).isEqualTo(NameProblem.EMPTY)
    }

    @Test
    fun namesOverTheLimitAreTooLong() {
        assertThat(NameRules.problemWith("a".repeat(NameRules.MAX_LENGTH))).isNull()
        assertThat(NameRules.problemWith("a".repeat(NameRules.MAX_LENGTH + 1))).isEqualTo(NameProblem.TOO_LONG)
    }

    @Test
    fun pathCharactersAreRefused() {
        listOf("a/b", "a\\b", "a:b", "a*b", "a?b", "a\"b", "a<b", "a>b", "a|b", "a\u0007b").forEach { name ->
            assertThat(NameRules.problemWith(name)).isEqualTo(NameProblem.INVALID_CHARACTERS)
        }
    }

    @Test
    fun ordinaryNamesAreAccepted() {
        assertThat(NameRules.problemWith("Biology 101 (week 3)")).isNull()
        assertThat(NameRules.problemWith("Notes - draft.v2")).isNull()
    }

    @Test
    fun normalizeTrimsSurroundingSpaces() {
        assertThat(NameRules.normalize("  Physics  ")).isEqualTo("Physics")
    }
}
