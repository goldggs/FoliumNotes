package io.github.ianthella.foliumnotes.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.data.CrashTraceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Reads and clears the stored crash trace. Nothing is sent from here (spec 6.10). */
@HiltViewModel
public class CrashNoticeViewModel
    @Inject
    constructor(
        private val traces: CrashTraceStore,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<String?>(null)

        /** The waiting crash trace, or null when there is none. */
        public val trace: StateFlow<String?> = mutable.asStateFlow()

        init {
            viewModelScope.launch {
                mutable.value = withContext(Dispatchers.IO) { traces.read() }
            }
        }

        /** Forgets the crash trace and hides the notice. */
        public fun dismiss() {
            viewModelScope.launch {
                withContext(Dispatchers.IO) { traces.clear() }
                mutable.value = null
            }
        }
    }
