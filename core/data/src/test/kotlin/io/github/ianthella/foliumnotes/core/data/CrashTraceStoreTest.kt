package io.github.ianthella.foliumnotes.core.data

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashTraceStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun store(): CrashTraceStore = CrashTraceStore(folder.root)

    @Test
    fun withoutACrashThereIsNothingToShow() {
        assertThat(store().read()).isNull()
    }

    @Test
    fun aSavedTraceIsReadBackAndANewerOneReplacesIt() {
        val store = store()
        store.save("first")
        store.save("second")
        assertThat(store.read()).isEqualTo("second")
    }

    @Test
    fun aLongTraceIsCutToTheLimit() {
        val store = store()
        store.save("a".repeat(CrashTraceStore.MAX_BYTES + 1000))
        assertThat(store.read()?.length).isEqualTo(CrashTraceStore.MAX_BYTES)
    }

    @Test
    fun clearingForgetsTheTrace() {
        val store = store()
        store.save("crash")
        store.clear()
        assertThat(store.read()).isNull()
    }
}
