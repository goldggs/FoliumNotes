package io.github.goldggs.foliumnotes.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.goldggs.foliumnotes.core.ink.PenType
import io.github.goldggs.foliumnotes.core.model.NodeId

/** Opens one note: the page canvas with pen, eraser, undo, and redo. */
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
    val ready = state as? EditorUiState.Ready
    val title = ready?.title ?: stringResource(R.string.editor_title_default)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (ready != null) ToolActions(ready, viewModel)
                },
            )
        },
        bottomBar = {
            if (ready != null) {
                Column {
                    PenPicker(ready.pen, viewModel::selectPen)
                    PageBar(ready, viewModel)
                }
            }
        },
    ) { padding ->
        when (state) {
            EditorUiState.Loading ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            is EditorUiState.Ready ->
                InkCanvas(
                    strokes = ready?.strokes.orEmpty(),
                    tool = ready?.tool ?: InkTool.PEN,
                    pen = ready?.pen ?: PenType.BALLPOINT,
                    onStroke = viewModel::addStroke,
                    onEraseAt = viewModel::eraseAt,
                    onEraseEnd = viewModel::endErase,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            is EditorUiState.Failed ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.note_open_failed),
                        textAlign = TextAlign.Center,
                    )
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    if (selected) {
        FilledTonalIconButton(onClick = onClick) { Icon(icon, label) }
    } else {
        IconButton(onClick = onClick) { Icon(icon, label) }
    }
}

@Composable
private fun ToolActions(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
) {
    ToolButton(
        selected = ready.tool == InkTool.PEN,
        icon = Icons.Filled.Edit,
        label = stringResource(R.string.tool_pen),
        onClick = { viewModel.selectTool(InkTool.PEN) },
    )
    ToolButton(
        selected = ready.tool == InkTool.ERASER,
        icon = Icons.Filled.Delete,
        label = stringResource(R.string.tool_eraser),
        onClick = { viewModel.selectTool(InkTool.ERASER) },
    )
    IconButton(onClick = viewModel::undo, enabled = ready.canUndo) {
        Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.action_undo))
    }
    IconButton(onClick = viewModel::redo, enabled = ready.canRedo) {
        Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.action_redo))
    }
}

@Composable
private fun PenPicker(
    selected: PenType,
    onPick: (PenType) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        PenType.entries.forEach { pen ->
            TextButton(
                onClick = { onPick(pen) },
                enabled = pen != selected,
            ) { Text(text = stringResource(penLabel(pen))) }
        }
    }
}

private fun penLabel(pen: PenType): Int =
    when (pen) {
        PenType.BALLPOINT -> R.string.pen_ballpoint
        PenType.FOUNTAIN -> R.string.pen_fountain
        PenType.PENCIL -> R.string.pen_pencil
        PenType.MARKER -> R.string.pen_marker
        PenType.HIGHLIGHTER -> R.string.pen_highlighter
        PenType.BRUSH -> R.string.pen_brush
    }

@Composable
private fun PageBar(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        if (ready.saveFailed) {
            Text(
                text = stringResource(R.string.save_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(verticalAlignment = CenterVertically) {
            IconButton(onClick = viewModel::previousPage, enabled = ready.page > 1) {
                Icon(Icons.Filled.KeyboardArrowLeft, stringResource(R.string.action_previous_page))
            }
            Text(text = stringResource(R.string.page_label, ready.page, ready.pageCount))
            IconButton(onClick = viewModel::nextPage, enabled = ready.page < ready.pageCount) {
                Icon(Icons.Filled.KeyboardArrowRight, stringResource(R.string.action_next_page))
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = viewModel::addPage) {
                Icon(Icons.Filled.Add, stringResource(R.string.action_add_page))
            }
        }
    }
}
