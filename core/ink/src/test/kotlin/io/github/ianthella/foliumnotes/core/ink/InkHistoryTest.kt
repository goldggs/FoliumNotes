package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InkHistoryTest {
    @Test
    fun undoAndRedoStepThroughRecordedSnapshots() {
        val history = InkHistory(listOf("a"))
        history.record(listOf("a", "b"))
        history.record(listOf("a", "b", "c"))

        assertThat(history.undo()).isTrue()
        assertThat(history.current).containsExactly("a", "b").inOrder()
        assertThat(history.undo()).isTrue()
        assertThat(history.current).containsExactly("a").inOrder()
        assertThat(history.canUndo).isFalse()

        assertThat(history.redo()).isTrue()
        assertThat(history.current).containsExactly("a", "b").inOrder()
    }

    @Test
    fun recordingAfterUndoClearsRedo() {
        val history = InkHistory(0)
        history.record(1)
        history.undo()
        history.record(2)

        assertThat(history.canRedo).isFalse()
        assertThat(history.redo()).isFalse()
        assertThat(history.current).isEqualTo(2)
    }

    @Test
    fun emptyHistoryReportsNothingToDo() {
        val history = InkHistory("start")
        assertThat(history.undo()).isFalse()
        assertThat(history.redo()).isFalse()
        assertThat(history.current).isEqualTo("start")
    }

    @Test
    fun oldestStepsAreDroppedBeyondTheLimit() {
        val history = InkHistory(0, limit = 2)
        history.record(1)
        history.record(2)
        history.record(3)

        assertThat(history.undo()).isTrue()
        assertThat(history.undo()).isTrue()
        assertThat(history.undo()).isFalse()
        assertThat(history.current).isEqualTo(1)
    }
}
