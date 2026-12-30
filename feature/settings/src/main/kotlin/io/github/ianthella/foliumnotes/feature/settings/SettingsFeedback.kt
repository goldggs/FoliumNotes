package io.github.ianthella.foliumnotes.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * The Feedback group in Settings. The report composer opens from [onReportProblem], and the suggestion flow opens
 * from [onSuggestion].
 */

@Composable
internal fun FeedbackSection(
    onReportProblem: () -> Unit,
    onSuggestion: () -> Unit,
) {
    SectionHeader(stringResource(R.string.section_feedback))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(R.string.feedback_report_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onReportProblem, modifier = Modifier.padding(top = 8.dp).heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.feedback_report))
        }
        Text(
            text = stringResource(R.string.feedback_suggest_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
        Button(onClick = onSuggestion, modifier = Modifier.padding(top = 8.dp).heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.feedback_suggest))
        }
    }
}
