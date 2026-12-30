@file:Suppress("TooManyFunctions") // The editor is many small composables; each is one control or one row.

package io.github.ianthella.foliumnotes.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ianthella.foliumnotes.core.designsystem.FoliumIconButton
import io.github.ianthella.foliumnotes.core.designsystem.FoliumSpacing
import io.github.ianthella.foliumnotes.core.ink.InkColors
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.PageGeometry
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.ink.PenType
import io.github.ianthella.foliumnotes.core.model.NodeId

/** Opens one note: the page canvas with tools, pens, colours, ruler, selection, pages, undo, and redo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun EditorScreen(
    noteId: String,
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(noteId) { viewModel.load(NodeId(noteId)) }
    FlushWhenLeaving(viewModel)
    BackHandler(onBack = onBack)
    val ready = state as? EditorUiState.Ready
    val title = ready?.title ?: stringResource(R.string.editor_title_default)
    var zoom by remember { mutableStateOf<ZoomRequest?>(null) }
    var deleteTarget by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            EditorTopBar(ready, title, onBack, viewModel, onZoom = { zoom = it }, onDelete = { deleteTarget = it })
        },
        bottomBar = { if (ready != null) EditorBottomBar(ready, viewModel) },
    ) { padding ->
        val body = Modifier.fillMaxSize().padding(padding)
        when {
            ready != null ->
                InkCanvas(
                    input = ready.toCanvasInput(),
                    actions = canvasActions(viewModel),
                    zoomRequest = zoom,
                    modifier = body,
                )
            state is EditorUiState.Failed -> FailedNote(body)
            else ->
                Box(modifier = body, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
    if (ready?.pageListOpen == true) {
        PageSheet(ready, viewModel, onDelete = { deleteTarget = it })
    }
    deleteTarget?.let { target ->
        DeletePageDialog(
            onConfirm = {
                viewModel.deletePage(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

/** Saves pending ink when the app goes to the background and when the screen closes. */
@Composable
private fun FlushWhenLeaving(viewModel: EditorViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, viewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) viewModel.flush()
            }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            viewModel.flush()
            viewModel.closeDocument()
        }
    }
}

private fun EditorUiState.Ready.toCanvasInput(): InkCanvasInput =
    InkCanvasInput(
        strokes = strokes,
        template = template,
        selection = selection,
        tool = tool,
        pen = pen,
        strokeWidth = pen.dynamics.widthSteps[widthStep],
        colorArgb = colorArgb,
        pressureEnabled = pressureEnabled,
        ruler = ruler,
        background = pdfPage,
        fingerDraws = fingerDraws,
    )

private fun canvasActions(viewModel: EditorViewModel): InkCanvasActions =
    InkCanvasActions(
        onStroke = viewModel::addStroke,
        onErase = viewModel::eraseAt,
        onGestureEnd = viewModel::endGesture,
        onLasso = viewModel::completeLasso,
        onMoveSelection = viewModel::moveSelection,
        onRuler = viewModel::setRuler,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(
    ready: EditorUiState.Ready?,
    title: String,
    onBack: () -> Unit,
    viewModel: EditorViewModel,
    onZoom: (ZoomRequest) -> Unit,
    onDelete: (Int) -> Unit,
) {
    TopAppBar(
        title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            FoliumIconButton(onClick = onBack, modifier = TouchTargetModifier) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            if (ready != null) {
                FoliumIconButton(onClick = viewModel::undo, enabled = ready.canUndo, modifier = TouchTargetModifier) {
                    Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.action_undo))
                }
                FoliumIconButton(onClick = viewModel::redo, enabled = ready.canRedo, modifier = TouchTargetModifier) {
                    Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.action_redo))
                }
                EditorMenu(ready, viewModel, onZoom, onDelete)
            }
        },
    )
}

@Composable
private fun EditorMenu(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
    onZoom: (ZoomRequest) -> Unit,
    onDelete: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FoliumIconButton(onClick = { open = true }, modifier = TouchTargetModifier) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuItem(R.string.action_fit_width) {
                onZoom(ZoomRequest(fitPage = false))
                open = false
            }
            MenuItem(R.string.action_fit_page) {
                onZoom(ZoomRequest(fitPage = true))
                open = false
            }
            MenuItem(if (ready.ruler.visible) R.string.ruler_hide else R.string.ruler_show) {
                viewModel.toggleRuler()
                open = false
            }
            MenuItem(R.string.action_pages) {
                viewModel.openPageList()
                open = false
            }
            if (ready.editablePages) {
                MenuItem(R.string.action_duplicate_page) {
                    viewModel.duplicatePage()
                    open = false
                }
                MenuItem(R.string.action_delete_page, enabled = ready.pageCount > 1) {
                    onDelete(ready.page)
                    open = false
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    label: Int,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = stringResource(label)) },
        onClick = onClick,
        enabled = enabled,
    )
}

@Composable
private fun EditorBottomBar(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ToolRow(ready.tool, viewModel::selectTool)
        when (ready.tool) {
            InkTool.PEN -> {
                PenRow(ready.pen, viewModel::selectPen)
                WidthRow(ready.widthStep, ready.pressureEnabled, viewModel)
                ColorPicker(ready.colorArgb, ready.recentColors, viewModel::selectColor)
            }
            InkTool.STROKE_ERASER, InkTool.PIXEL_ERASER -> EraserRow(ready.eraserStep, viewModel::selectEraserSize)
            InkTool.LASSO ->
                if (ready.selection.isNotEmpty()) {
                    SelectionRow(ready, viewModel)
                    ColorPicker(ready.colorArgb, ready.recentColors, viewModel::selectColor)
                }
            InkTool.RULER -> RulerRow(ready.ruler, viewModel)
        }
        PageBar(ready, viewModel)
    }
}

@Composable
private fun ToolRow(
    selected: InkTool,
    onPick: (InkTool) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        InkTool.entries.forEach { tool ->
            FilterChip(
                selected = tool == selected,
                onClick = { onPick(tool) },
                label = { Text(text = stringResource(toolLabel(tool))) },
                modifier = TouchTargetModifier.padding(end = 6.dp),
            )
        }
    }
}

private fun toolLabel(tool: InkTool): Int =
    when (tool) {
        InkTool.PEN -> R.string.tool_pen
        InkTool.STROKE_ERASER -> R.string.tool_stroke_eraser
        InkTool.PIXEL_ERASER -> R.string.tool_pixel_eraser
        InkTool.LASSO -> R.string.tool_lasso
        InkTool.RULER -> R.string.tool_ruler
    }

@Composable
private fun PenRow(
    selected: PenType,
    onPick: (PenType) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        PenType.entries.forEach { pen ->
            FilterChip(
                selected = pen == selected,
                onClick = { onPick(pen) },
                label = { Text(text = stringResource(penLabel(pen))) },
                modifier = TouchTargetModifier.padding(end = 6.dp),
            )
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
private fun WidthRow(
    widthStep: Int,
    pressureEnabled: Boolean,
    viewModel: EditorViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        repeat(PenType.BALLPOINT.stepCount) { step ->
            FilterChip(
                selected = step == widthStep,
                onClick = { viewModel.selectWidth(step) },
                label = { Text(text = stringResource(R.string.width_step, step + 1)) },
                modifier = TouchTargetModifier.padding(end = 6.dp),
            )
        }
        FilterChip(
            modifier = TouchTargetModifier,
            selected = pressureEnabled,
            onClick = { viewModel.setPressureEnabled(!pressureEnabled) },
            label = { Text(text = stringResource(R.string.pressure_response)) },
        )
    }
}

@Composable
private fun EraserRow(
    selected: Int,
    onPick: (Int) -> Unit,
) {
    val labels = listOf(R.string.eraser_small, R.string.eraser_medium, R.string.eraser_large)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = index == selected,
                onClick = { onPick(index) },
                label = { Text(text = stringResource(label)) },
                modifier = TouchTargetModifier.padding(end = 6.dp),
            )
        }
    }
}

@Composable
private fun SelectionRow(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.selection_count, ready.selection.size, ready.selection.size),
            modifier = Modifier.padding(end = 8.dp),
        )
        TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = viewModel::duplicateSelection) {
            Text(stringResource(R.string.action_duplicate))
        }
        TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = viewModel::deleteSelection) {
            Text(stringResource(R.string.action_delete))
        }
        TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = viewModel::clearSelection) {
            Text(stringResource(R.string.action_clear_selection))
        }
    }
}

@Composable
private fun RulerRow(
    ruler: io.github.ianthella.foliumnotes.core.ink.Ruler,
    viewModel: EditorViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        FilterChip(
            selected = ruler.visible,
            onClick = viewModel::toggleRuler,
            label = { Text(text = stringResource(if (ruler.visible) R.string.ruler_hide else R.string.ruler_show)) },
            modifier = TouchTargetModifier.padding(end = 6.dp),
        )
        FilterChip(
            selected = !ruler.useCentimetres,
            onClick = { viewModel.setRulerCentimetres(false) },
            label = { Text(text = stringResource(R.string.ruler_mm)) },
            modifier = TouchTargetModifier.padding(end = 6.dp),
        )
        FilterChip(
            modifier = TouchTargetModifier,
            selected = ruler.useCentimetres,
            onClick = { viewModel.setRulerCentimetres(true) },
            label = { Text(text = stringResource(R.string.ruler_cm)) },
        )
    }
}

@Composable
private fun ColorPicker(
    selected: Int,
    recent: List<Int>,
    onPick: (Int) -> Unit,
) {
    var customOpen by remember { mutableStateOf(false) }
    val recentFirst = (recent + InkColors.ALL).distinct()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        recentFirst.forEach { argb ->
            ColorSwatch(argb = argb, selected = argb == selected, onPick = onPick)
        }
        TextButton(
            onClick = { customOpen = true },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(text = stringResource(R.string.color_custom))
        }
    }
    if (customOpen) {
        CustomColorDialog(
            initial = selected,
            onDismiss = { customOpen = false },
            onPick = {
                customOpen = false
                onPick(it)
            },
        )
    }
}

@Composable
private fun ColorSwatch(
    argb: Int,
    selected: Boolean,
    onPick: (Int) -> Unit,
) {
    val name = stringResource(R.string.color_swatch, colorHex(argb))
    Box(
        modifier =
            Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = name }
                .clickable(role = Role.Button, onClick = { onPick(argb) }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(if (selected) 36.dp else 32.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    ),
        )
    }
}

/** Lets the user set any colour by its six-digit hex value. */
@Composable
private fun CustomColorDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(colorHex(initial).removePrefix("#")) }
    val parsed = parseHex(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.color_custom)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(HEX_LENGTH).uppercase() },
                    label = { Text(text = stringResource(R.string.color_hex_label)) },
                    prefix = { Text(text = "#") },
                    isError = parsed == null,
                    singleLine = true,
                    supportingText = {
                        if (parsed == null) Text(text = stringResource(R.string.color_hex_invalid))
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = parsed != null,
                onClick = { parsed?.let(onPick) },
            ) {
                Text(text = stringResource(R.string.action_done))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

private const val HEX_LENGTH = 6
private const val HEX_RADIX = 16
private const val RGB_MASK = 0xFFFFFF
private const val OPAQUE_ALPHA = 0xFF000000L

private fun colorHex(argb: Int): String = "#%06X".format(argb and RGB_MASK)

private fun parseHex(text: String): Int? =
    if (text.length == HEX_LENGTH && text.all { it.isDigit() || it.uppercaseChar() in 'A'..'F' }) {
        (OPAQUE_ALPHA or text.toLong(HEX_RADIX)).toInt()
    } else {
        null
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
        if (ready.notice != null) {
            Text(
                text = stringResource(R.string.page_change_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (ready.pdfFailed) {
            Text(
                text = stringResource(R.string.pdf_page_unreadable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(verticalAlignment = CenterVertically) {
            FoliumIconButton(
                onClick = viewModel::previousPage,
                enabled = ready.page > 1,
                modifier = TouchTargetModifier,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.action_previous_page))
            }
            Text(text = stringResource(R.string.page_label, ready.page, ready.pageCount))
            FoliumIconButton(
                onClick = viewModel::nextPage,
                enabled = ready.page < ready.pageCount,
                modifier = TouchTargetModifier,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.action_next_page))
            }
            if (ready.editablePages) {
                Spacer(modifier = Modifier.width(8.dp))
                AddPageButton(onPick = viewModel::addPage)
            }
        }
    }
}

/** Opens a menu of paper templates. The chosen template is the new page's paper. */
@Composable
private fun AddPageButton(onPick: (PageTemplate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FoliumIconButton(onClick = { open = true }, modifier = TouchTargetModifier) {
            Icon(Icons.Filled.Add, stringResource(R.string.action_add_page))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PageTemplate.entries.forEach { template ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(templateLabel(template))) },
                    onClick = {
                        open = false
                        onPick(template)
                    },
                )
            }
        }
    }
}

private fun templateLabel(template: PageTemplate): Int =
    when (template) {
        PageTemplate.BLANK -> R.string.template_blank
        PageTemplate.LINED -> R.string.template_lined
        PageTemplate.GRID -> R.string.template_grid
        PageTemplate.DOTTED -> R.string.template_dotted
    }

/** Page list with a thumbnail of every page. Rows reorder, copy, delete, and open pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageSheet(
    ready: EditorUiState.Ready,
    viewModel: EditorViewModel,
    onDelete: (Int) -> Unit,
) {
    // The drag handle is 48 dp wide, so its touch area meets the 48 dp rule (D157).
    ModalBottomSheet(
        onDismissRequest = viewModel::closePageList,
        dragHandle = { BottomSheetDefaults.DragHandle(width = FoliumSpacing.touchTarget) },
    ) {
        Text(
            text = stringResource(R.string.pages_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        JumpToPage(
            pageCount = ready.pageCount,
            current = ready.page,
            onJump = { viewModel.goToPage(it) },
            onDone = viewModel::closePageList,
        )
        LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
            itemsIndexed(ready.thumbnails) { index, page ->
                PageRow(
                    number = index + 1,
                    page = page,
                    current = index + 1 == ready.page,
                    pageCount = if (ready.editablePages) ready.pageCount else null,
                    viewModel = viewModel,
                    // The confirmation is a dialog of its own, so the page list closes first.
                    onDelete = {
                        viewModel.closePageList()
                        onDelete(it)
                    },
                )
            }
        }
    }
}

/** Opens a page by number. Out-of-range numbers and the current page are refused by the button. */
@Composable
private fun JumpToPage(
    pageCount: Int,
    current: Int,
    onJump: (Int) -> Unit,
    onDone: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val target = text.toIntOrNull()
    val valid = target != null && target in 1..pageCount && target != current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { typed -> text = typed.filter { it.isDigit() }.take(JUMP_DIGITS) },
            label = { Text(stringResource(R.string.jump_to_page)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                if (target != null) {
                    onJump(target)
                    onDone()
                }
            },
            enabled = valid,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.action_go))
        }
    }
}

private const val JUMP_DIGITS: Int = 4

/** The smallest touch target for a control on the editor (48 dp), as the Material guidance asks. */
private val TouchTargetModifier: Modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)

@Composable
private fun PageRow(
    number: Int,
    page: InkPage,
    current: Boolean,
    pageCount: Int?,
    viewModel: EditorViewModel,
    onDelete: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { viewModel.goToPage(number) }.padding(vertical = 8.dp),
        verticalAlignment = CenterVertically,
    ) {
        val outline = MaterialTheme.colorScheme.outline
        Canvas(
            modifier = Modifier.width(THUMB_WIDTH).height(THUMB_HEIGHT).border(1.dp, outline),
        ) {
            val scale = size.width / PageGeometry.WIDTH
            withTransform({ scale(scale, scale, Offset.Zero) }) {
                drawPageContent(page.strokes, page.template, pressureEnabled = true)
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = stringResource(R.string.page_number, number),
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            )
            if (pageCount != null) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        viewModel.movePage(
                            number,
                            number - 1,
                        )
                    }, enabled = number > 1) {
                        Text(stringResource(R.string.action_move_earlier))
                    }
                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        viewModel.movePage(
                            number,
                            number + 1,
                        )
                    }, enabled = number < pageCount) {
                        Text(stringResource(R.string.action_move_later))
                    }
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { viewModel.duplicatePage(number) },
                    ) {
                        Text(stringResource(R.string.action_copy))
                    }
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { onDelete(number) },
                        enabled =
                            pageCount > 1,
                    ) {
                        Text(stringResource(R.string.action_delete_page))
                    }
                }
            }
        }
    }
}

@Composable
private fun DeletePageDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.page_delete_title)) },
        text = { Text(text = stringResource(R.string.page_delete_message)) },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onConfirm) {
                Text(text = stringResource(R.string.action_confirm_delete))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FailedNote(modifier: Modifier) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text = stringResource(R.string.note_open_failed), textAlign = TextAlign.Center)
    }
}

private val THUMB_WIDTH = 56.dp
private val THUMB_HEIGHT = 80.dp
