@file:Suppress("TooManyFunctions") // Screen pieces stay together until the editor adds its own files (D42).

package io.github.ianthella.foliumnotes.feature.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ianthella.foliumnotes.core.backup.BackupProblem
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.designsystem.EmptyState
import io.github.ianthella.foliumnotes.core.designsystem.FoliumIconButton
import io.github.ianthella.foliumnotes.core.model.DeleteSummary
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.FolderTree
import io.github.ianthella.foliumnotes.core.model.NameProblem
import io.github.ianthella.foliumnotes.core.model.NameRules
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode

/** Library screen. Stateless apart from transient menus; all data comes from [LibraryViewModel]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun LibraryScreen(
    viewModel: LibraryViewModel = hiltViewModel(),
    onOpenNote: (NodeId) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val messageString = state.message?.let { messageText(it) }
    val files = rememberFileActions(state, viewModel)
    val context = LocalContext.current
    val openLabel = stringResource(R.string.action_open)

    BackHandler(enabled = state.searchOpen || state.path.isNotEmpty()) {
        if (state.searchOpen) viewModel.setSearchOpen(false) else viewModel.goUp()
    }

    LaunchedEffect(state.openedNote) {
        val noteId = state.openedNote ?: return@LaunchedEffect
        onOpenNote(noteId)
        viewModel.noteOpened()
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val text = messageString ?: return@LaunchedEffect
        if (message is LibraryMessage.Saved) {
            val result =
                snackbarHost.showSnackbar(text, actionLabel = openLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) openSaved(context, message.uri)
        } else {
            snackbarHost.showSnackbar(text)
        }
        viewModel.messageShown()
    }

    Scaffold(
        topBar = { LibraryTopBar(state, viewModel, files.requestRestore, onOpenSettings) },
        bottomBar = {
            if (state.screen !is LibraryState.Loading) {
                BottomActions(
                    onNewFolder = viewModel::showNewFolder,
                    onNewNote = viewModel::showNewNote,
                    onImport = files.requestImport,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        ScreenBody(state, viewModel, Modifier.fillMaxSize().padding(padding))
    }

    state.dialog?.let { dialog -> LibraryDialogHost(dialog, viewModel) }
}

@Composable
private fun ScreenBody(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    modifier: Modifier,
) {
    Column(modifier = modifier) {
        if (state.searchOpen) {
            SearchBar(state, viewModel)
        }
        when (val screen = state.screen) {
            LibraryState.Loading -> LoadingBody()
            is LibraryState.Empty ->
                EmptyBody(
                    folderName = screen.folderName,
                    onNewFolder = viewModel::showNewFolder,
                )
            is LibraryState.Content -> ContentBody(screen, state, viewModel)
            is LibraryState.Error -> ErrorBody(screen.reason, viewModel::refresh)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTopBar(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onImportBackup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val title = state.path.lastOrNull()?.name ?: stringResource(R.string.library_title)
    TopAppBar(
        title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (state.path.isNotEmpty()) {
                FoliumIconButton(onClick = viewModel::goUp) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_go_up))
                }
            }
        },
        actions = {
            FoliumIconButton(onClick = { viewModel.setSearchOpen(!state.searchOpen) }) {
                Icon(Icons.Filled.Search, stringResource(R.string.action_search))
            }
            SortMenu(current = state.sort, onSelect = viewModel::setSort)
            FoliumIconButton(
                onClick = {
                    val next = if (state.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
                    viewModel.setViewMode(next)
                },
            ) {
                val (icon, label) =
                    if (state.viewMode == ViewMode.LIST) {
                        Icons.Filled.GridView to R.string.action_show_grid
                    } else {
                        Icons.AutoMirrored.Filled.ViewList to R.string.action_show_list
                    }
                Icon(icon, stringResource(label))
            }
            OverflowMenu(onImportBackup = onImportBackup, onOpenSettings = onOpenSettings)
        },
    )
}

@Composable
private fun OverflowMenu(
    onImportBackup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FoliumIconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_import_backup)) },
                onClick = {
                    open = false
                    onImportBackup()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_settings)) },
                onClick = {
                    open = false
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun SortMenu(
    current: SortOrder,
    onSelect: (SortOrder) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FoliumIconButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.action_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(stringResource(sortLabel(order))) },
                    trailingIcon = {
                        if (order == current) Icon(Icons.Filled.Check, stringResource(R.string.sort_selected))
                    },
                    onClick = {
                        open = false
                        onSelect(order)
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchBar(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.search_label)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                FoliumIconButton(onClick = { viewModel.setSearchOpen(false) }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.action_close_search))
                }
            },
        )
        if (state.path.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    modifier = Modifier.minimumTouchTarget(),
                    selected = state.searchArea == SearchArea.CURRENT_FOLDER,
                    onClick = { viewModel.setSearchArea(SearchArea.CURRENT_FOLDER) },
                    label = { Text(stringResource(R.string.search_this_folder)) },
                )
                FilterChip(
                    modifier = Modifier.minimumTouchTarget(),
                    selected = state.searchArea == SearchArea.WHOLE_LIBRARY,
                    onClick = { viewModel.setSearchArea(SearchArea.WHOLE_LIBRARY) },
                    label = { Text(stringResource(R.string.search_whole_library)) },
                )
            }
        }
    }
}

@Composable
private fun LoadingBody() {
    val label = stringResource(R.string.loading_library)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        )
    }
}

@Composable
private fun EmptyBody(
    folderName: String?,
    onNewFolder: () -> Unit,
) {
    val message =
        if (folderName == null) {
            stringResource(R.string.library_empty_message)
        } else {
            stringResource(R.string.folder_empty_message)
        }
    EmptyState(
        message = message,
        primaryLabel = stringResource(R.string.action_new_folder),
        onPrimary = onNewFolder,
    )
}

@Composable
private fun ErrorBody(
    reason: FailureReason,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = stringResource(failureText(reason)), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(
            modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
            onClick = onRetry,
        ) {
            Text(stringResource(R.string.action_try_again))
        }
    }
}

@Composable
private fun ContentBody(
    screen: LibraryState.Content,
    state: LibraryUiState,
    viewModel: LibraryViewModel,
) {
    if (screen.folders.isEmpty() && screen.notes.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Text(
                text =
                    if (state.query.isBlank()) {
                        stringResource(R.string.folder_empty_message)
                    } else {
                        stringResource(R.string.search_no_matches)
                    },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }
    if (state.viewMode == ViewMode.GRID) {
        GridContent(screen, viewModel)
    } else {
        ListContent(screen, viewModel)
    }
}

@Composable
private fun GridContent(
    screen: LibraryState.Content,
    viewModel: LibraryViewModel,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(screen.folders, key = { "folder-${it.id.value}" }) { folder ->
            EntryTile(
                name = folder.name,
                subtitle = stringResource(R.string.kind_folder),
                icon = Icons.Filled.Folder,
                onOpen = { viewModel.openFolder(folder) },
                menu = { close -> FolderMenu(folder, viewModel, close) },
            )
        }
        items(screen.notes, key = { "note-${it.id.value}" }) { note ->
            EntryTile(
                name = note.title,
                subtitle = stringResource(R.string.kind_note),
                icon = Icons.Filled.Description,
                onOpen = { viewModel.openNote(note) },
                menu = { close -> NoteMenu(note, viewModel, close) },
            )
        }
    }
}

@Composable
private fun ListContent(
    screen: LibraryState.Content,
    viewModel: LibraryViewModel,
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(screen.folders, key = { "folder-${it.id.value}" }) { folder ->
            EntryRow(
                name = folder.name,
                subtitle = stringResource(R.string.kind_folder),
                icon = Icons.Filled.Folder,
                onOpen = { viewModel.openFolder(folder) },
                menu = { close -> FolderMenu(folder, viewModel, close) },
            )
        }
        items(screen.notes, key = { "note-${it.id.value}" }) { note ->
            EntryRow(
                name = note.title,
                subtitle = stringResource(R.string.kind_note),
                icon = Icons.Filled.Description,
                onOpen = { viewModel.openNote(note) },
                menu = { close -> NoteMenu(note, viewModel, close) },
            )
        }
    }
}

@Composable
private fun EntryRow(
    name: String,
    subtitle: String,
    icon: ImageVector,
    onOpen: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        EntryMenuButton(name = name, menu = menu)
    }
}

@Composable
private fun EntryTile(
    name: String,
    subtitle: String,
    icon: ImageVector,
    onOpen: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
                .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Box(modifier = Modifier.weight(1f))
            EntryMenuButton(name = name, menu = menu)
        }
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EntryMenuButton(
    name: String,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FoliumIconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.entry_more_actions, name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu { open = false }
        }
    }
}

@Composable
private fun FolderMenu(
    folder: Folder,
    viewModel: LibraryViewModel,
    close: () -> Unit,
) {
    val target = LibraryTarget(folder.id, isFolder = true, name = folder.name, parentId = folder.parentId)
    MenuItem(R.string.action_rename) {
        close()
        viewModel.showRename(target)
    }
    MenuItem(R.string.action_move) {
        close()
        viewModel.showMove(target)
    }
    MenuItem(R.string.action_export_backup) {
        close()
        viewModel.requestBackupExport(folder)
    }
    MenuItem(R.string.action_delete) {
        close()
        viewModel.showDelete(target)
    }
}

@Composable
private fun NoteMenu(
    note: Note,
    viewModel: LibraryViewModel,
    close: () -> Unit,
) {
    val target = LibraryTarget(note.id, isFolder = false, name = note.title, parentId = note.folderId)
    MenuItem(R.string.action_rename) {
        close()
        viewModel.showRename(target)
    }
    MenuItem(R.string.action_move) {
        close()
        viewModel.showMove(target)
    }
    MenuItem(R.string.action_duplicate) {
        close()
        viewModel.duplicate(note)
    }
    MenuItem(R.string.action_export_pdf) {
        close()
        viewModel.requestNoteExport(note, asPdf = true)
    }
    MenuItem(R.string.action_export_png) {
        close()
        viewModel.requestNoteExport(note, asPdf = false)
    }
    MenuItem(R.string.action_delete) {
        close()
        viewModel.showDelete(target)
    }
}

@Composable
private fun MenuItem(
    label: Int,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun BottomActions(
    onNewFolder: () -> Unit,
    onNewNote: () -> Unit,
    onImport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onNewFolder,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.action_new_folder), modifier = Modifier.padding(start = 8.dp))
        }
        Button(
            onClick = onNewNote,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.action_new_note), modifier = Modifier.padding(start = 8.dp))
        }
        OutlinedButton(
            onClick = onImport,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.action_import_pdf))
        }
    }
}

/** The file pickers and savers of the library, with the effects that open them when a request is pending. */
private class FileActions(
    val requestImport: () -> Unit,
    val requestRestore: () -> Unit,
)

@Composable
private fun rememberFileActions(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
): FileActions {
    val context = LocalContext.current
    val appVersion = remember { appVersionName(context) }
    val importPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importPdf(uri)
        }
    val backupSaver =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            viewModel.saveBackup(uri, appVersion)
        }
    val backupPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.restoreBackup(uri)
        }
    val pdfSaver =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            viewModel.savePdf(uri)
        }
    val pngFolderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            viewModel.savePngs(uri)
        }
    LaunchedEffect(state.backupExport) {
        state.backupExport?.let { backupSaver.launch(it.suggestedName) }
    }
    LaunchedEffect(state.noteExport) {
        state.noteExport?.let { request ->
            if (request.asPdf) pdfSaver.launch(request.suggestedName) else pngFolderPicker.launch(null)
        }
    }
    return FileActions(
        requestImport = { importPicker.launch(arrayOf("application/pdf")) },
        requestRestore = { backupPicker.launch(arrayOf("*/*")) },
    )
}

private fun appVersionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "unknown"

private fun openSaved(
    context: Context,
    uri: Uri,
) {
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/octet-stream")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun LibraryDialogHost(
    dialog: LibraryDialog,
    viewModel: LibraryViewModel,
) {
    when (dialog) {
        is LibraryDialog.NameInput -> NameDialog(dialog, viewModel)
        is LibraryDialog.ConfirmDelete -> DeleteDialog(dialog, viewModel)
        is LibraryDialog.Move -> MoveDialog(dialog, viewModel)
    }
}

@Composable
private fun NameDialog(
    dialog: LibraryDialog.NameInput,
    viewModel: LibraryViewModel,
) {
    var text by remember(dialog) { mutableStateOf(dialog.initialName) }
    val problem = NameRules.problemWith(text)
    val error =
        when {
            problem != null -> stringResource(problemText(problem))
            dialog.error != null -> stringResource(failureText(dialog.error))
            else -> null
        }
    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text(stringResource(nameTitle(dialog.kind))) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                isError = error != null,
                label = { Text(stringResource(R.string.name_label)) },
                supportingText = { if (error != null) Text(error) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = problem == null,
                onClick = { viewModel.confirmName(text) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DeleteDialog(
    dialog: LibraryDialog.ConfirmDelete,
    viewModel: LibraryViewModel,
) {
    val target = dialog.target
    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(deleteMessage(target, dialog.summary)) },
        confirmButton = {
            TextButton(
                onClick = { viewModel.confirmDelete(target) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun deleteMessage(
    target: LibraryTarget,
    summary: DeleteSummary,
): String {
    if (!target.isFolder) return stringResource(R.string.delete_note_message, target.name)
    val parts =
        buildList {
            if (summary.subfolderCount > 0) {
                add(pluralStringResource(R.plurals.count_subfolders, summary.subfolderCount, summary.subfolderCount))
            }
            if (summary.noteCount > 0) {
                add(pluralStringResource(R.plurals.count_notes, summary.noteCount, summary.noteCount))
            }
        }
    return if (parts.isEmpty()) {
        stringResource(R.string.delete_empty_folder_message, target.name)
    } else {
        stringResource(R.string.delete_folder_message, target.name, parts.joinToString(" and "))
    }
}

@Composable
private fun MoveDialog(
    dialog: LibraryDialog.Move,
    viewModel: LibraryViewModel,
) {
    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text(stringResource(R.string.move_title)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                item(key = "root") {
                    MoveOption(stringResource(R.string.move_to_root)) {
                        viewModel.confirmMove(dialog.target, destination = null)
                    }
                }
                items(dialog.destinations, key = { it.id.value }) { folder ->
                    val depth = FolderTree.path(dialog.destinations, folder.id).size - 1
                    MoveOption(folder.name, indent = depth) {
                        viewModel.confirmMove(dialog.target, destination = folder.id)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::dismissDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun MoveOption(
    label: String,
    indent: Int = 0,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
                .padding(start = (16 + indent * 16).dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(text = label, modifier = Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun Modifier.minimumTouchTarget(): Modifier = heightIn(min = 48.dp)

private fun sortLabel(order: SortOrder): Int =
    when (order) {
        SortOrder.NAME -> R.string.sort_name
        SortOrder.DATE_CREATED -> R.string.sort_created
        SortOrder.DATE_MODIFIED -> R.string.sort_modified
    }

private fun nameTitle(kind: NameKind): Int =
    when (kind) {
        NameKind.NEW_FOLDER -> R.string.dialog_new_folder
        NameKind.NEW_NOTE -> R.string.dialog_new_note
        NameKind.RENAME_FOLDER -> R.string.dialog_rename_folder
        NameKind.RENAME_NOTE -> R.string.dialog_rename_note
    }

private fun problemText(problem: NameProblem): Int =
    when (problem) {
        NameProblem.EMPTY -> R.string.error_name_empty
        NameProblem.TOO_LONG -> R.string.error_name_too_long
        NameProblem.INVALID_CHARACTERS -> R.string.error_name_characters
    }

private fun backupProblemText(problem: BackupProblem): Int =
    when (problem) {
        BackupProblem.NOT_A_BACKUP -> R.string.backup_refused_not_backup
        BackupProblem.ZIP_SLIP -> R.string.backup_refused_zip_slip
        BackupProblem.TOO_LARGE -> R.string.backup_refused_too_large
        BackupProblem.TOO_MANY_ENTRIES -> R.string.backup_refused_too_many
        BackupProblem.MANIFEST_MISSING -> R.string.backup_refused_manifest_missing
        BackupProblem.MANIFEST_INVALID -> R.string.backup_refused_manifest_invalid
        BackupProblem.UNSUPPORTED_VERSION -> R.string.backup_refused_version
        BackupProblem.FILE_SET_MISMATCH -> R.string.backup_refused_file_set
        BackupProblem.HASH_MISMATCH -> R.string.backup_refused_hash
        BackupProblem.NOT_A_LIBRARY -> R.string.backup_refused_layout
    }

internal fun failureText(reason: FailureReason): Int =
    when (reason) {
        FailureReason.PDF_PASSWORD -> R.string.error_pdf_password
        FailureReason.PDF_UNREADABLE -> R.string.error_pdf_unreadable
        else -> storageFailureText(reason)
    }

private fun storageFailureText(reason: FailureReason): Int =
    when (reason) {
        FailureReason.NOT_FOUND -> R.string.error_not_found
        FailureReason.UNREADABLE -> R.string.error_unreadable
        FailureReason.UNSUPPORTED_VERSION -> R.string.error_unsupported_version
        FailureReason.NO_SPACE -> R.string.error_no_space
        FailureReason.DENIED -> R.string.error_denied
        FailureReason.INVALID_NAME -> R.string.error_name_characters
        FailureReason.NAME_TAKEN -> R.string.error_name_taken
        FailureReason.INVALID_MOVE -> R.string.error_invalid_move
        // Network and unknown failures show the generic message.
        else -> R.string.error_generic
    }

@Composable
private fun messageText(message: LibraryMessage): String =
    when (message) {
        is LibraryMessage.Failed -> stringResource(failureText(message.reason))
        is LibraryMessage.Saved -> stringResource(R.string.backup_saved, message.name)
        is LibraryMessage.PngSaved -> stringResource(R.string.png_saved, message.count)
        LibraryMessage.Restored -> stringResource(R.string.backup_restored)
        is LibraryMessage.Refused -> stringResource(backupProblemText(message.problem))
    }
