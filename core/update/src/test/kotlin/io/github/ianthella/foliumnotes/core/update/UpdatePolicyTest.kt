package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdatePolicyTest {
    private val manifest = UpdateManifest(11, "1.1.0", "a".repeat(64), 29, "2026-12-01")

    @Test
    fun aLaunchPromptNeedsAVersionNewerThanInstalledAndNotDismissed() {
        assertThat(UpdatePolicy.promptOnLaunch(manifest, installedVersionCode = 10, dismissedVersionCode = 0)).isTrue()
        assertThat(UpdatePolicy.promptOnLaunch(manifest, installedVersionCode = 11, dismissedVersionCode = 0))
            .isFalse()
        assertThat(UpdatePolicy.promptOnLaunch(manifest, installedVersionCode = 10, dismissedVersionCode = 11))
            .isFalse()
    }
}
