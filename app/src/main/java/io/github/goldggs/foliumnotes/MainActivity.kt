package io.github.goldggs.foliumnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.goldggs.foliumnotes.core.data.AppSettingsStore
import io.github.goldggs.foliumnotes.core.data.ThemeMode
import io.github.goldggs.foliumnotes.core.designsystem.FoliumTheme
import io.github.goldggs.foliumnotes.feature.editor.EditorScreen
import io.github.goldggs.foliumnotes.feature.feedback.FeedbackScreen
import io.github.goldggs.foliumnotes.feature.feedback.ReportContext
import io.github.goldggs.foliumnotes.feature.library.LibraryScreen
import io.github.goldggs.foliumnotes.feature.settings.CrashNotice
import io.github.goldggs.foliumnotes.feature.settings.SettingsScreen
import io.github.goldggs.foliumnotes.feature.update.UpdatePrompt
import javax.inject.Inject

/**
 * Single activity host. The library is the start screen. Opening a note shows its editor, and system back
 * returns to the library. Settings opens from the library menu. Route contracts live in core:navigation.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsStore: AppSettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsStore.settings.collectAsState()
            FoliumTheme(darkTheme = settings.theme.isDark()) {
                var openedNoteId by rememberSaveable { mutableStateOf<String?>(null) }
                var settingsOpen by rememberSaveable { mutableStateOf(false) }
                var reportFrom by rememberSaveable { mutableStateOf<String?>(null) }
                var crashNoticeDone by rememberSaveable { mutableStateOf(false) }
                val noteId = openedNoteId
                val from = reportFrom
                when {
                    from != null ->
                        FeedbackScreen(
                            report = reportContext(from, settings.defaultPen.name),
                            crashReview = from == REPORT_FROM_CRASH,
                            onBack = { reportFrom = null },
                            onSent = { crashNoticeDone = true },
                        )
                    noteId != null -> EditorScreen(noteId = noteId, onBack = { openedNoteId = null })
                    settingsOpen ->
                        SettingsScreen(
                            onBack = { settingsOpen = false },
                            onReportProblem = { reportFrom = REPORT_FROM_SETTINGS },
                        )
                    else ->
                        LibraryScreen(
                            onOpenNote = { openedNoteId = it.value },
                            onOpenSettings = { settingsOpen = true },
                        )
                }
                if (from == null && !crashNoticeDone) {
                    CrashNotice(onReview = { reportFrom = REPORT_FROM_CRASH })
                }
                UpdatePrompt()
            }
        }
    }
}

private const val REPORT_FROM_SETTINGS = "settings"
private const val REPORT_FROM_CRASH = "crash"

/** What the report composer knows about where it was opened from. The pen is the default pen from Settings. */
private fun reportContext(
    from: String,
    defaultPen: String,
): ReportContext =
    if (from == REPORT_FROM_CRASH) {
        ReportContext(trigger = "Crash notice > Review report", pen = defaultPen)
    } else {
        ReportContext(trigger = "Settings > Report a problem", pen = defaultPen)
    }

/** Whether the dark scheme is used. [ThemeMode.SYSTEM] follows the device. */
@Composable
private fun ThemeMode.isDark(): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
