package io.github.ianthella.foliumnotes.feature.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.ianthella.foliumnotes.core.designsystem.FoliumIconButton

private val suggestionCategoryLabels: Map<SuggestionCategory, Int> =
    mapOf(
        SuggestionCategory.MISSING_FEATURE to R.string.suggest_category_missing,
        SuggestionCategory.TUNE to R.string.suggest_category_tune,
        SuggestionCategory.OTHER to R.string.category_other,
    )

private val suggestionItemLabels: Map<SuggestionItem, Int> =
    mapOf(
        SuggestionItem.APP_VERSION to R.string.diag_app_version,
        SuggestionItem.TRIGGER to R.string.suggest_diag_screen,
        SuggestionItem.ANDROID to R.string.diag_android,
        SuggestionItem.DEVICE to R.string.diag_device,
        SuggestionItem.SCREEN to R.string.diag_screen,
        SuggestionItem.STORAGE to R.string.diag_storage,
        SuggestionItem.PEN_AND_TOOL to R.string.suggest_diag_pen_tool,
        SuggestionItem.PAGE_COUNT to R.string.diag_page_count,
        SuggestionItem.STROKE_COUNT to R.string.diag_stroke_count,
        SuggestionItem.NOTE_NAME to R.string.diag_note_title,
        SuggestionItem.FOLDER_NAME to R.string.diag_folder_name,
        SuggestionItem.FILE_NAMES to R.string.diag_file_names,
    )

/** The suggestion flow: composer, preview, then the explicit "Send suggestion" tap. Nothing is sent before it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SuggestionScreen(
    report: ReportContext,
    onBack: () -> Unit,
    viewModel: SuggestionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val goBack = {
        if (state.step == FeedbackStep.PREVIEW) viewModel.backToEdit() else onBack()
    }
    LaunchedEffect(Unit) { viewModel.open(report) }
    BackHandler(onBack = goBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.suggest_title)) },
                navigationIcon = {
                    FoliumIconButton(onClick = goBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val body = Modifier.padding(padding).fillMaxSize()
        when {
            state.loading -> Box(body) { Text(stringResource(R.string.report_loading), Modifier.padding(16.dp)) }
            state.step == FeedbackStep.COMPOSE -> SuggestionComposeContent(state, viewModel, body)
            state.step == FeedbackStep.PREVIEW -> SuggestionPreviewContent(state, viewModel, body)
            else -> SuggestionResultContent(state, onDone = onBack, modifier = body)
        }
    }
}

@Composable
private fun SuggestionComposeContent(
    state: SuggestionState,
    viewModel: SuggestionViewModel,
    modifier: Modifier,
) {
    val titleProblem =
        state.composeProblem?.takeIf {
            it == ReportProblem.TITLE_MISSING ||
                it == ReportProblem.TITLE_TOO_LONG
        }
    val descriptionProblem =
        state.composeProblem?.takeIf {
            it == ReportProblem.DESCRIPTION_MISSING || it == ReportProblem.DESCRIPTION_TOO_LONG
        }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.report_category), style = MaterialTheme.typography.titleSmall)
        if (state.composeProblem == ReportProblem.CATEGORY_MISSING) {
            Text(stringResource(R.string.report_problem_category_missing))
        }
        for (category in SuggestionCategory.entries) {
            CategoryRow(
                label = stringResource(suggestionCategoryLabels.getValue(category)),
                selected = state.category == category,
                onSelect = { viewModel.onCategory(category) },
            )
        }
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::onTitle,
            label = { Text(stringResource(R.string.report_title_field)) },
            supportingText = { Text(fieldSupport(titleProblem, state.title.length, R.string.report_title_counter)) },
            isError = titleProblem != null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::onDescription,
            label = { Text(stringResource(R.string.suggest_prompt)) },
            supportingText = {
                Text(fieldSupport(descriptionProblem, state.description.length, R.string.report_description_counter))
            },
            isError = descriptionProblem != null,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.report_diagnostics), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.report_diagnostics_help), style = MaterialTheme.typography.bodySmall)
        for (item in state.available) {
            DiagnosticRow(
                label = stringResource(suggestionItemLabels.getValue(item)),
                checked = item in state.selected,
                onToggle = { viewModel.onToggle(item) },
            )
        }
        Button(
            onClick = viewModel::onPreview,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.suggest_preview))
        }
    }
}

@Composable
private fun SuggestionPreviewContent(
    state: SuggestionState,
    viewModel: SuggestionViewModel,
    modifier: Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.suggest_public), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = state.previewTitle,
            onValueChange = { viewModel.onPreviewEdit(it, state.previewDescription) },
            label = { Text(stringResource(R.string.report_title_field)) },
            isError =
                state.previewProblem == ReportProblem.TITLE_MISSING ||
                    state.previewProblem == ReportProblem.TITLE_TOO_LONG,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.previewDescription,
            onValueChange = { viewModel.onPreviewEdit(state.previewTitle, it) },
            label = { Text(stringResource(R.string.suggest_prompt)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        state.previewProblem?.let { Text(stringResource(problemLabels.getValue(it))) }
        Text(stringResource(R.string.report_exact_text), style = MaterialTheme.typography.titleSmall)
        Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 2.dp) {
            Text(text = state.previewText, modifier = Modifier.padding(12.dp).testTag(PREVIEW_TAG))
        }
        if (state.unavailable) Text(stringResource(R.string.suggest_unavailable))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::backToEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.report_edit))
            }
            Button(
                onClick = viewModel::onSend,
                enabled = state.previewProblem == null && !state.sending,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.suggest_send))
            }
        }
        if (state.sending) Text(stringResource(R.string.report_sending))
    }
}

@Composable
private fun SuggestionResultContent(
    state: SuggestionState,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val chooser = stringResource(R.string.report_share_chooser)
    val text = state.previewText
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (state.sent) {
            Text(stringResource(R.string.suggest_sent), style = MaterialTheme.typography.titleMedium)
        }
        if (state.failed) {
            Text(stringResource(R.string.report_failed), style = MaterialTheme.typography.titleMedium)
            Button(
                onClick = { FeedbackShare.share(context, text, chooser) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.report_share))
            }
        }
        TextButton(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.report_done))
        }
    }
}

@Composable
private fun fieldSupport(
    problem: ReportProblem?,
    length: Int,
    counterText: Int,
): String =
    problem?.let { stringResource(problemLabels.getValue(it)) }
        ?: stringResource(counterText, length)
