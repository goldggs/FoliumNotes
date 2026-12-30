package io.github.ianthella.foliumnotes.feature.editor

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PalmRejectionTest {
    @Test
    fun aTouchRightAfterThePenIsAPalm() {
        assertThat(PalmRejection.isPalm(touchMillis = 1_000L, lastPenMillis = 900L)).isTrue()
    }

    @Test
    fun aTouchLongAfterThePenIsAFingerAgain() {
        assertThat(PalmRejection.isPalm(touchMillis = 900L + PalmRejection.HOLD_OFF_MS + 1, lastPenMillis = 900L))
            .isFalse()
    }

    @Test
    fun withNoPenEverSeenATouchIsAFinger() {
        assertThat(PalmRejection.isPalm(touchMillis = 1_000L, lastPenMillis = null)).isFalse()
    }

    @Test
    fun aTouchBeforeThePenIsNotAPalm() {
        assertThat(PalmRejection.isPalm(touchMillis = 500L, lastPenMillis = 900L)).isFalse()
    }
}
