package io.github.ianthella.foliumnotes.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.data.AppSettings
import io.github.ianthella.foliumnotes.core.data.ThemeMode
import io.github.ianthella.foliumnotes.core.designsystem.FoliumTheme
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.update.UpdateState
import org.junit.Rule
import org.junit.Test

class SettingsContentTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        fontScale: Float,
        actions: SettingsActions,
    ) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                FoliumTheme(darkTheme = false) {
                    SettingsContent(
                        settings = AppSettings(),
                        info = AppInfo(versionName = "1.0.0", build = "7"),
                        update = UpdateState.Idle,
                        snackbarHost = SnackbarHostState(),
                        actions = actions,
                    )
                }
            }
        }
    }

    private fun actions(
        onPen: (PenType) -> Unit = {},
        onExport: () -> Unit = {},
    ): SettingsActions =
        SettingsActions(
            onTheme = { _: ThemeMode -> },
            onPen = onPen,
            onColor = { _: Int -> },
            onPressure = { _: Boolean -> },
            onFinger = { _: Boolean -> },
            onCentimetres = { _: Boolean -> },
            onExportAll = onExport,
            onSource = {},
            onLicenses = {},
            onCheckUpdate = {},
            onBack = {},
        )

    @Test
    fun atTheLargestFontTheExportButtonIsStillReachableAndVisible() {
        show(fontScale = 2f, actions = actions())
        compose.onNodeWithText("Export all data").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingAPenReportsThePenChosen() {
        var chosen: PenType? = null
        show(fontScale = 1f, actions = actions(onPen = { chosen = it }))
        compose.onNodeWithText("Marker").performScrollTo().performClick()
        assertThat(chosen).isEqualTo(PenType.MARKER)
    }

    @Test
    fun exportAllDataCallsBack() {
        var exported = false
        show(fontScale = 1f, actions = actions(onExport = { exported = true }))
        compose.onNodeWithText("Export all data").performScrollTo().performClick()
        assertThat(exported).isTrue()
    }
}
