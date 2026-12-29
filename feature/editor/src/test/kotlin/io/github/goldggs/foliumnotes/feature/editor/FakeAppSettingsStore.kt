package io.github.goldggs.foliumnotes.feature.editor

import io.github.goldggs.foliumnotes.core.data.AppSettings
import io.github.goldggs.foliumnotes.core.data.AppSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory settings for editor tests. */
internal class FakeAppSettingsStore(
    initial: AppSettings = AppSettings(),
) : AppSettingsStore {
    private val mutable = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = mutable.asStateFlow()

    override fun update(change: (AppSettings) -> AppSettings) {
        mutable.value = change(mutable.value)
    }
}
