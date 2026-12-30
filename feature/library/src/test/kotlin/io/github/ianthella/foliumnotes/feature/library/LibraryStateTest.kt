package io.github.ianthella.foliumnotes.feature.library

import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.common.FailureReason
import org.junit.Test

class LibraryStateTest {
    @Test
    fun errorStateKeepsFailureReason() {
        val state = LibraryState.Error(FailureReason.UNREADABLE)
        assertThat(state.reason).isEqualTo(FailureReason.UNREADABLE)
    }
}
