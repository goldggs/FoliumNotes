package io.github.ianthella.foliumnotes.feature.settings

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.ianthella.foliumnotes.core.data.AppSettings
import io.github.ianthella.foliumnotes.core.data.ThemeMode
import io.github.ianthella.foliumnotes.core.designsystem.FoliumIconButton
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.update.UpdateState

/** The version shown in About. Unknown values are shown as "Unknown". */
private const val EXPORT_FILE_NAME = "FoliumNotes-all-data.fnbackup"
private const val SOURCE_URL = "https://github.com/ianthella/FoliumNotes"

internal data class AppInfo(
    val versionName: String,
    val build: String,
)

/** Everything the Settings content can ask for. Each call is one user action. */
internal data class SettingsActions(
    val onTheme: (ThemeMode) -> Unit,
    val onPen: (PenType) -> Unit,
    val onColor: (Int) -> Unit,
    val onPressure: (Boolean) -> Unit,
    val onFinger: (Boolean) -> Unit,
    val onCentimetres: (Boolean) -> Unit,
    val onExportAll: () -> Unit,
    val onReportProblem: () -> Unit = {},
    val onSuggestion: () -> Unit = {},
    val onCheckUpdate: () -> Unit,
    val onSource: () -> Unit,
    val onLicenses: () -> Unit,
    val onBack: () -> Unit,
)

/**
 * The Settings screen. Changes are saved at once. Back returns to the library, and from the licenses page back
 * returns to Settings.
 */
@Composable
public fun SettingsScreen(
    onBack: () -> Unit,
    onReportProblem: () -> Unit = {},
    onSuggestion: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val message by viewModel.message.collectAsState()
    val update by viewModel.update.collectAsState()
    val snackbarHost = remember { SnackbarHostState() }
    val unknown = stringResource(R.string.unknown_value)
    val info = remember { appInfo(context, unknown) }
    val apacheText = remember { readRaw(context, R.raw.apache_license_2_0) }
    val oflText = remember { readRaw(context, R.raw.ofl_literata) }
    var licensesOpen by rememberSaveable { mutableStateOf(false) }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(OCTET_STREAM)) { uri ->
            if (uri != null) viewModel.exportAll(EXPORT_FILE_NAME, uri, info.versionName)
        }
    BackHandler {
        if (licensesOpen) {
            licensesOpen = false
        } else {
            onBack()
        }
    }
    val text = message?.let { settingsMessageText(it) }.orEmpty()
    val openLabel = stringResource(R.string.action_open)
    LaunchedEffect(message) {
        val shown = message ?: return@LaunchedEffect
        if (shown is SettingsMessage.Saved) {
            val result =
                snackbarHost.showSnackbar(
                    message = text,
                    actionLabel = openLabel,
                    duration = SnackbarDuration.Long,
                )
            if (result == SnackbarResult.ActionPerformed) openSaved(context, shown.uri)
        } else {
            snackbarHost.showSnackbar(text)
        }
        viewModel.messageShown()
    }
    if (licensesOpen) {
        LicensesContent(apache = apacheText, ofl = oflText, onBack = { licensesOpen = false })
    } else {
        SettingsContent(
            settings = settings,
            info = info,
            update = update,
            snackbarHost = snackbarHost,
            actions =
                settingsActions(
                    viewModel = viewModel,
                    context = context,
                    onBack = onBack,
                    onLicenses = { licensesOpen = true },
                    onExportAll = { exportLauncher.launch(EXPORT_FILE_NAME) },
                    feedback = FeedbackRoutes(onReportProblem, onSuggestion),
                ),
        )
    }
}

@Composable
private fun settingsMessageText(message: SettingsMessage): String =
    when (message) {
        is SettingsMessage.Saved -> stringResource(R.string.export_saved, message.name)
        SettingsMessage.ExportFailed -> stringResource(R.string.export_failed)
    }

private fun settingsActions(
    viewModel: SettingsViewModel,
    context: Context,
    onBack: () -> Unit,
    onLicenses: () -> Unit,
    onExportAll: () -> Unit,
    feedback: FeedbackRoutes,
): SettingsActions =
    SettingsActions(
        onTheme = { mode -> viewModel.update { it.copy(theme = mode) } },
        onPen = { pen -> viewModel.update { it.copy(defaultPen = pen) } },
        onColor = { argb -> viewModel.update { it.copy(defaultColorArgb = argb) } },
        onPressure = { on -> viewModel.update { it.copy(pressureResponse = on) } },
        onFinger = { on -> viewModel.update { it.copy(fingerDrawing = on) } },
        onCentimetres = { on -> viewModel.update { it.copy(rulerCentimetres = on) } },
        onExportAll = onExportAll,
        onReportProblem = feedback.onReportProblem,
        onSuggestion = feedback.onSuggestion,
        onCheckUpdate = viewModel::checkForUpdate,
        onSource = { openUrl(context, SOURCE_URL) },
        onLicenses = onLicenses,
        onBack = onBack,
    )

/** Stateless Settings content, so it can be tested without the view model. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsContent(
    settings: AppSettings,
    info: AppInfo,
    update: UpdateState,
    snackbarHost: SnackbarHostState,
    actions: SettingsActions,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    FoliumIconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            AppearanceSection(settings.theme, actions.onTheme)
            DrawingSection(settings, actions)
            DataSection(actions.onExportAll)
            FeedbackSection(actions.onReportProblem, actions.onSuggestion)
            AboutSection(info, update, actions)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AppearanceSection(
    theme: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
) {
    SectionHeader(stringResource(R.string.section_appearance))
    ChoiceRow(stringResource(R.string.theme_system), theme == ThemeMode.SYSTEM) { onTheme(ThemeMode.SYSTEM) }
    ChoiceRow(stringResource(R.string.theme_light), theme == ThemeMode.LIGHT) { onTheme(ThemeMode.LIGHT) }
    ChoiceRow(stringResource(R.string.theme_dark), theme == ThemeMode.DARK) { onTheme(ThemeMode.DARK) }
}

@Composable
private fun DrawingSection(
    settings: AppSettings,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.section_drawing))
    SubHeader(stringResource(R.string.default_pen))
    penNames().forEach { (pen, name) ->
        ChoiceRow(name, settings.defaultPen == pen) { actions.onPen(pen) }
    }
    SubHeader(stringResource(R.string.default_color))
    ColorGrid(selected = settings.defaultColorArgb, onSelect = actions.onColor)
    SwitchRow(
        title = stringResource(R.string.pressure_response),
        help = stringResource(R.string.pressure_response_help),
        checked = settings.pressureResponse,
        onChange = actions.onPressure,
    )
    SwitchRow(
        title = stringResource(R.string.finger_drawing),
        help = stringResource(R.string.finger_drawing_help),
        checked = settings.fingerDrawing,
        onChange = actions.onFinger,
    )
    SubHeader(stringResource(R.string.ruler_units))
    ChoiceRow(stringResource(R.string.unit_millimetres), !settings.rulerCentimetres) {
        actions.onCentimetres(false)
    }
    ChoiceRow(stringResource(R.string.unit_centimetres), settings.rulerCentimetres) {
        actions.onCentimetres(true)
    }
}

@Composable
private fun DataSection(onExportAll: () -> Unit) {
    SectionHeader(stringResource(R.string.section_data))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(R.string.export_all_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onExportAll, modifier = Modifier.padding(top = 8.dp).heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.export_all))
        }
    }
}

@Composable
private fun AboutSection(
    info: AppInfo,
    update: UpdateState,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.section_about))
    InfoRow(stringResource(R.string.about_version), info.versionName)
    InfoRow(stringResource(R.string.about_build), info.build)
    InfoRow(stringResource(R.string.about_license), stringResource(R.string.about_license_value))
    TextButton(onClick = actions.onCheckUpdate, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
        Text(stringResource(R.string.settings_check_update))
    }
    updateStatus(update)?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
    TextButton(onClick = actions.onSource, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
        Text(stringResource(R.string.about_source))
    }
    TextButton(onClick = actions.onLicenses, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
        Text(stringResource(R.string.about_licenses))
    }
}

@Composable
private fun updateStatus(update: UpdateState): String? =
    when (update) {
        UpdateState.Checking -> stringResource(R.string.settings_update_checking)
        UpdateState.UpToDate -> stringResource(R.string.settings_update_latest)
        is UpdateState.CheckFailed -> stringResource(R.string.settings_update_failed)
        else -> null
    }

@Composable
private fun penNames(): List<Pair<PenType, String>> =
    listOf(
        PenType.BALLPOINT to stringResource(R.string.pen_ballpoint),
        PenType.FOUNTAIN to stringResource(R.string.pen_fountain),
        PenType.PENCIL to stringResource(R.string.pen_pencil),
        PenType.MARKER to stringResource(R.string.pen_marker),
        PenType.HIGHLIGHTER to stringResource(R.string.pen_highlighter),
        PenType.BRUSH to stringResource(R.string.pen_brush),
    )
