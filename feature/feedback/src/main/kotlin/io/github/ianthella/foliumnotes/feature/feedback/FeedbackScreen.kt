package io.github.ianthella.foliumnotes.feature.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.ianthella.foliumnotes.core.designsystem.FoliumIconButton

/**
 * The bug report composer. The flow is composer, then preview, then the explicit send. Nothing is sent before
 * "Send report". [crashReview] opens the composer from the crash notice with the Crash category preselected.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun FeedbackScreen(
    report: ReportContext,
    crashReview: Boolean,
    onBack: () -> Unit,
    onSent: () -> Unit,
    onSuggest: () -> Unit,
    viewModel: FeedbackViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val goBack = {
        if (state.step == FeedbackStep.PREVIEW) viewModel.backToEdit() else onBack()
    }
    LaunchedEffect(Unit) { viewModel.open(report, crashReview) }
    LaunchedEffect(state.sent) { if (state.sent) onSent() }
    BackHandler(onBack = goBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_title)) },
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
            state.step == FeedbackStep.COMPOSE -> ComposeContent(state, viewModel, body, onSuggest)
            state.step == FeedbackStep.PREVIEW -> PreviewContent(state, viewModel, body)
            else -> ResultContent(state, onDone = onBack, modifier = body)
        }
    }
}
