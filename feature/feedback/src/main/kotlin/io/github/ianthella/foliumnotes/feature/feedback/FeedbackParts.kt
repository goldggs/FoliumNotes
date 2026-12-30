package io.github.ianthella.foliumnotes.feature.feedback

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Test tag of the exact text shown in the preview. */
internal const val PREVIEW_TAG: String = "report-preview-text"

private val categoryLabels: Map<ReportCategory, Int> =
    mapOf(
        ReportCategory.DRAWING to R.string.category_drawing,
        ReportCategory.PDF to R.string.category_pdf,
        ReportCategory.FOLDERS to R.string.category_folders,
        ReportCategory.IMPORT_EXPORT to R.string.category_import_export,
        ReportCategory.OTHER to R.string.category_other,
        ReportCategory.CRASH to R.string.category_crash,
    )

private val itemLabels: Map<ReportItem, Int> =
    mapOf(
        ReportItem.APP_VERSION to R.string.diag_app_version,
        ReportItem.ANDROID to R.string.diag_android,
        ReportItem.DEVICE to R.string.diag_device,
        ReportItem.SCREEN to R.string.diag_screen,
        ReportItem.STORAGE to R.string.diag_storage,
        ReportItem.TRIGGER to R.string.diag_trigger,
        ReportItem.LOG to R.string.diag_logs,
        ReportItem.CRASH_TRACE to R.string.diag_crash,
        ReportItem.PEN to R.string.diag_pen,
        ReportItem.PEN_WIDTH to R.string.diag_pen_width,
        ReportItem.TOOL to R.string.diag_tool,
        ReportItem.PAGE_COUNT to R.string.diag_page_count,
        ReportItem.STROKE_COUNT to R.string.diag_stroke_count,
        ReportItem.NOTE_TITLE to R.string.diag_note_title,
        ReportItem.FOLDER_NAME to R.string.diag_folder_name,
        ReportItem.FILE_NAMES to R.string.diag_file_names,
        ReportItem.PDF_NAMES to R.string.diag_pdf_names,
    )

internal val problemLabels: Map<ReportProblem, Int> =
    mapOf(
        ReportProblem.TITLE_MISSING to R.string.report_problem_title_missing,
        ReportProblem.TITLE_TOO_LONG to R.string.report_problem_title_too_long,
        ReportProblem.DESCRIPTION_TOO_LONG to R.string.report_problem_description_too_long,
        ReportProblem.DESCRIPTION_MISSING to R.string.report_problem_description_missing,
        ReportProblem.CATEGORY_MISSING to R.string.report_problem_category_missing,
    )

/** The composer: title, category, description, and the diagnostics checkboxes. */
@Composable
internal fun ComposeContent(
    state: FeedbackState,
    viewModel: FeedbackViewModel,
    modifier: Modifier,
    onSuggest: () -> Unit,
) {
    val titleProblem = state.composeProblem?.takeIf { it != ReportProblem.DESCRIPTION_TOO_LONG }
    val descriptionProblem = state.composeProblem?.takeIf { it == ReportProblem.DESCRIPTION_TOO_LONG }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::onTitle,
            label = { Text(stringResource(R.string.report_title_field)) },
            supportingText = { Text(titleSupport(titleProblem, state.title.length)) },
            isError = titleProblem != null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.report_category), style = MaterialTheme.typography.titleSmall)
        for (category in ReportCategory.entries) {
            CategoryRow(
                label = stringResource(categoryLabels.getValue(category)),
                selected = state.category == category,
                onSelect = { viewModel.onCategory(category) },
            )
        }
        OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::onDescription,
            label = { Text(stringResource(R.string.report_description)) },
            supportingText = { Text(descriptionSupport(descriptionProblem, state.description.length)) },
            isError = descriptionProblem != null,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.report_diagnostics), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.report_diagnostics_help), style = MaterialTheme.typography.bodySmall)
        for (item in state.available) {
            DiagnosticRow(
                label = stringResource(itemLabels.getValue(item)),
                checked = item in state.selected,
                onToggle = { viewModel.onToggle(item) },
            )
        }
        Button(
            onClick = viewModel::onPreview,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.report_preview))
        }
        TextButton(onClick = onSuggest, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.suggest_switch))
        }
    }
}

/** The preview: the public notice, editable title and description, and the exact text that will be sent. */
@Composable
internal fun PreviewContent(
    state: FeedbackState,
    viewModel: FeedbackViewModel,
    modifier: Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.report_public), style = MaterialTheme.typography.bodyMedium)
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
            label = { Text(stringResource(R.string.report_description)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        state.previewProblem?.let { Text(stringResource(problemLabels.getValue(it))) }
        Text(stringResource(R.string.report_exact_text), style = MaterialTheme.typography.titleSmall)
        Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 2.dp) {
            Text(text = state.previewText, modifier = Modifier.padding(12.dp).testTag(PREVIEW_TAG))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::backToEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.report_edit))
            }
            Button(
                onClick = viewModel::onSend,
                enabled = state.previewProblem == null && !state.sending,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.report_send))
            }
        }
        if (state.sending) Text(stringResource(R.string.report_sending))
    }
}

/** The result: the thank-you line, or the failure with the share fallback. */
@Composable
internal fun ResultContent(
    state: FeedbackState,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val chooser = stringResource(R.string.report_share_chooser)
    val text = state.previewText
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (state.sent) {
            Text(stringResource(R.string.report_sent), style = MaterialTheme.typography.titleMedium)
            state.sentIssue?.let { Text(stringResource(R.string.report_sent_issue, it)) }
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
internal fun CategoryRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun DiagnosticRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun titleSupport(
    problem: ReportProblem?,
    length: Int,
): String =
    problem?.let { stringResource(problemLabels.getValue(it)) }
        ?: stringResource(R.string.report_title_counter, length)

@Composable
private fun descriptionSupport(
    problem: ReportProblem?,
    length: Int,
): String =
    problem?.let { stringResource(problemLabels.getValue(it)) }
        ?: stringResource(R.string.report_description_counter, length)
