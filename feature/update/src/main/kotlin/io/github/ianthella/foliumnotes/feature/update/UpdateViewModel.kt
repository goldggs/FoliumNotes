package io.github.ianthella.foliumnotes.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.update.UpdateManifest
import io.github.ianthella.foliumnotes.core.update.UpdateRepository
import io.github.ianthella.foliumnotes.core.update.UpdateState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Drives the update prompt. Every action is one tap or one launch; nothing installs on its own. */
@HiltViewModel
public class UpdateViewModel
    @Inject
    constructor(
        private val repository: UpdateRepository,
    ) : ViewModel() {
        /** The current update state. */
        public val state: StateFlow<UpdateState> = repository.state

        /** The check once per launch. Later calls do nothing. */
        public fun checkOnLaunch() {
            viewModelScope.launch { repository.checkOnLaunch() }
        }

        /** The user tapped Install. */
        public fun download(manifest: UpdateManifest) {
            viewModelScope.launch { repository.download(manifest) }
        }

        /** The user tapped Not now. */
        public fun dismiss(manifest: UpdateManifest) {
            repository.dismiss(manifest)
        }

        /** The message or step is done, so the screen returns to normal. */
        public fun acknowledge() {
            repository.acknowledge()
        }

        /** The app is back in front, so the install may now continue if the permission was granted. */
        public fun continueInstall() {
            repository.continueInstall()
        }
    }
