package io.github.ianthella.foliumnotes.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.AppSettings
import io.github.ianthella.foliumnotes.core.data.AppSettingsStore
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.core.update.UpdateRepository
import io.github.ianthella.foliumnotes.core.update.UpdateState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Result of the last export from Settings. Shown once, then cleared with [SettingsViewModel.messageShown]. */
public sealed interface SettingsMessage {
    /** The whole library was saved to [uri] as a file named [name]. */
    public data class Saved(
        public val name: String,
        public val uri: Uri,
    ) : SettingsMessage

    /** The export failed. Nothing in the library was changed. */
    public data object ExportFailed : SettingsMessage
}

/** Holds the Settings choices and runs the whole-library export. */
@HiltViewModel
public class SettingsViewModel
    @Inject
    constructor(
        private val store: AppSettingsStore,
        private val repository: LibraryRepository,
        private val updates: UpdateRepository,
    ) : ViewModel() {
        /** The current choices. */
        public val settings: StateFlow<AppSettings> = store.settings

        /** The update check state, shown under About. */
        public val update: StateFlow<UpdateState> = updates.state

        private val mutableMessage = MutableStateFlow<SettingsMessage?>(null)

        /** The last export result, or null when there is nothing to show. */
        public val message: StateFlow<SettingsMessage?> = mutableMessage.asStateFlow()

        /** Applies [change] to the choices. Saved at once. */
        public fun update(change: (AppSettings) -> AppSettings) {
            store.update(change)
        }

        /** Writes every folder and note to [destination], which the user chose as [name]. */
        public fun exportAll(
            name: String,
            destination: Uri,
            appVersion: String,
        ) {
            viewModelScope.launch {
                val outcome =
                    repository.exportBackup(folderId = null, destination = destination, appVersion = appVersion)
                mutableMessage.value =
                    when (outcome) {
                        is Outcome.Success -> SettingsMessage.Saved(name, destination)
                        else -> SettingsMessage.ExportFailed
                    }
            }
        }

        /** Checks for a newer release now. A newer one is offered by the update prompt. */
        public fun checkForUpdate() {
            viewModelScope.launch { updates.checkNow() }
        }

        /** Clears the shown result, so it is not shown again when the screen comes back. */
        public fun messageShown() {
            mutableMessage.value = null
        }
    }
