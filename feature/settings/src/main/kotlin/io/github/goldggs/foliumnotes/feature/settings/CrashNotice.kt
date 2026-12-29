package io.github.goldggs.foliumnotes.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

/**
 * The notice shown on the first launch after a crash. "Review report" shows the stored trace. The trace is only
 * shown on this device; sending it is a later step with its own review.
 */
@Composable
public fun CrashNotice(viewModel: CrashNoticeViewModel = hiltViewModel()) {
    val trace by viewModel.trace.collectAsState()
    var reviewing by rememberSaveable { mutableStateOf(false) }
    val current = trace ?: return
    if (reviewing) {
        CrashReview(trace = current, onClose = { reviewing = false }, onDismiss = viewModel::dismiss)
    } else {
        AlertDialog(
            onDismissRequest = {},
            text = { Text(text = stringResource(R.string.crash_notice)) },
            confirmButton = {
                TextButton(onClick = { reviewing = true }) { Text(stringResource(R.string.crash_review)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismiss) { Text(stringResource(R.string.crash_dismiss)) }
            },
        )
    }
}

@Composable
private fun CrashReview(
    trace: String,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scroll = rememberScrollState()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.crash_review_title)) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(scroll).testTag(CRASH_TRACE_TAG)) {
                Text(stringResource(R.string.crash_review_help))
                Text(text = trace)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.crash_dismiss)) }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
        },
    )
}

/** Test tag of the scrolling crash trace, so tests can find it. */
internal const val CRASH_TRACE_TAG: String = "crash-trace"
