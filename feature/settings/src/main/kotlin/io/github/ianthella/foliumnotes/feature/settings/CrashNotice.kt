package io.github.ianthella.foliumnotes.feature.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

/**
 * The notice shown on the first launch after a crash. "Review report" opens the bug report composer with the
 * crash trace included. Nothing is sent from this notice; the composer shows the exact text first.
 */
@Composable
public fun CrashNotice(
    onReview: () -> Unit,
    viewModel: CrashNoticeViewModel = hiltViewModel(),
) {
    val trace by viewModel.trace.collectAsState()
    if (trace == null) return
    AlertDialog(
        onDismissRequest = {},
        text = { Text(text = stringResource(R.string.crash_notice)) },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onReview) {
                Text(stringResource(R.string.crash_review))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = viewModel::dismiss) {
                Text(stringResource(R.string.crash_dismiss))
            }
        },
    )
}
