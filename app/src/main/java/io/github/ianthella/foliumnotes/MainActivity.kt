package io.github.ianthella.foliumnotes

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
import io.github.ianthella.foliumnotes.core.data.AppSettingsStore
import io.github.ianthella.foliumnotes.core.data.ThemeMode
import io.github.ianthella.foliumnotes.core.designsystem.FoliumTheme
import io.github.ianthella.foliumnotes.core.update.ApkInspector
import io.github.ianthella.foliumnotes.core.update.SignatureStatus
import io.github.ianthella.foliumnotes.core.update.checkSignature
import io.github.ianthella.foliumnotes.feature.editor.EditorScreen
import io.github.ianthella.foliumnotes.feature.feedback.FeedbackScreen
import io.github.ianthella.foliumnotes.feature.feedback.ReportContext
import io.github.ianthella.foliumnotes.feature.feedback.SuggestionScreen
import io.github.ianthella.foliumnotes.feature.library.LibraryScreen
import io.github.ianthella.foliumnotes.feature.settings.CrashNotice
import io.github.ianthella.foliumnotes.feature.settings.SettingsScreen
import io.github.ianthella.foliumnotes.feature.update.UpdatePrompt
import javax.inject.Inject

/**
 * Single activity host. The library is the start screen. Opening a note shows its editor, and system back
 * returns to the library. Settings opens from the library menu. Route contracts live in core:navigation.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsStore: AppSettingsStore

    @Inject
    lateinit var apkInspector: ApkInspector

    /**
     * True only when a release build embeds a certificate and the installed one differs.
     * Debug builds and unknown certificates do not warn.
     */
    private fun signatureMismatch(): Boolean =
        checkSignature(
            debugBuild = BuildConfig.DEBUG,
            expectedSha256 = BuildConfig.RELEASE_CERT_SHA256,
            installedSha256 = apkInspector.installed()?.signerSha256,
        ) == SignatureStatus.Mismatch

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
                // Shown once per launch when the installed certificate is not the release certificate (spec 11).
                var signatureWarning by rememberSaveable { mutableStateOf(signatureMismatch()) }
                if (signatureWarning) SignatureWarningDialog(onDismiss = { signatureWarning = false })
                val noteId = openedNoteId
                val from = reportFrom
                when {
                    from == SUGGEST_FROM_SETTINGS || from == SUGGEST_FROM_REPORT ->
                        SuggestionScreen(
                            report = reportContext(from, settings.defaultPen.name),
                            onBack = { reportFrom = if (from == SUGGEST_FROM_REPORT) REPORT_FROM_SETTINGS else null },
                        )
                    from != null ->
                        FeedbackScreen(
                            report = reportContext(from, settings.defaultPen.name),
                            crashReview = from == REPORT_FROM_CRASH,
                            onBack = { reportFrom = null },
                            onSent = { crashNoticeDone = true },
                            onSuggest = { reportFrom = SUGGEST_FROM_REPORT },
                        )
                    noteId != null -> EditorScreen(noteId = noteId, onBack = { openedNoteId = null })
                    settingsOpen ->
                        SettingsScreen(
                            onBack = { settingsOpen = false },
                            onReportProblem = { reportFrom = REPORT_FROM_SETTINGS },
                            onSuggestion = { reportFrom = SUGGEST_FROM_SETTINGS },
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
private const val SUGGEST_FROM_SETTINGS = "suggest-settings"
private const val SUGGEST_FROM_REPORT = "suggest-report"

/**
 * What the composers know about where they were opened from. The trigger names the screen the user was on. The pen
 * is the default pen from Settings.
 */
private fun reportContext(
    from: String,
    defaultPen: String,
): ReportContext {
    val trigger =
        when (from) {
            REPORT_FROM_CRASH -> "Crash notice > Review report"
            SUGGEST_FROM_SETTINGS -> "Settings > Send a suggestion"
            SUGGEST_FROM_REPORT -> "Report a problem > Send a suggestion"
            else -> "Settings > Report a problem"
        }
    return ReportContext(trigger = trigger, pen = defaultPen)
}

/** Whether the dark scheme is used. [ThemeMode.SYSTEM] follows the device. */
@Composable
private fun ThemeMode.isDark(): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
