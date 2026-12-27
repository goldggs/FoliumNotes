package io.github.goldggs.foliumnotes.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.goldggs.foliumnotes.core.model.NodeId

/** Opens one note. Phase 1 shows the note's title only; the drawing canvas is added in Phase 2. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun EditorScreen(
    noteId: String,
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(noteId) { viewModel.load(NodeId(noteId)) }
    BackHandler(onBack = onBack)
    val title = (state as? EditorUiState.Ready)?.title ?: stringResource(R.string.editor_title_default)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                EditorUiState.Loading -> CircularProgressIndicator()
                is EditorUiState.Ready ->
                    Text(
                        text = stringResource(R.string.canvas_unavailable),
                        textAlign = TextAlign.Center,
                    )
                is EditorUiState.Failed ->
                    Text(
                        text = stringResource(R.string.note_open_failed),
                        textAlign = TextAlign.Center,
                    )
            }
        }
    }
}
