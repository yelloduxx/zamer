package dev.bezh.zamer.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bezh.zamer.R
import dev.bezh.zamer.data.Settings
import dev.bezh.zamer.data.imageName
import dev.bezh.zamer.data.saveToGallery
import dev.bezh.zamer.data.shareDxf
import dev.bezh.zamer.data.shareImage
import dev.bezh.zamer.domain.Background
import dev.bezh.zamer.domain.Formatter
import dev.bezh.zamer.domain.GRID_MM
import dev.bezh.zamer.domain.Note
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.SideRef
import dev.bezh.zamer.domain.Sketch
import dev.bezh.zamer.domain.SketchShape
import dev.bezh.zamer.domain.Snap
import dev.bezh.zamer.domain.toDxf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val GridSpacing = 24.dp

private val MinDotGap = 12.dp

private val DotSteps = listOf(1, 2, 10, 20)

private const val MIN_SCALE = 0.1f
private const val MAX_SCALE = 4f

private const val FIT_MAX_SCALE = 2f
private val FitPadding = 40.dp

private const val MAX_PHOTO_ZOOM = 8f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SketchScreen(
    vm: SketchViewModel,
    onBack: () -> Unit,
    onPair: () -> Unit,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val units = ui.settings.sketchUnits ?: ui.settings.units
    val formatter = rememberFormatter(units, ui.settings.decimals)
    val haptics = LocalHapticFeedback.current
    val countOnEntry = remember { ui.assignedCount }
    LaunchedEffect(ui.assignedCount) {
        if (ui.assignedCount > countOnEntry && ui.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    val doc = vm.editor.display(ui.open ?: return)
    var tool by rememberSaveable { mutableStateOf(SketchTool.LINE) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var fits by remember { mutableIntStateOf(0) }
    val sketch = doc.sketch
    val photo by produceState<ImageBitmap?>(null, doc.background) {
        value = (doc.background as? Background.Photo)?.let { vm.photo(it.file, Int.MAX_VALUE) }
    }
    var editing by remember { mutableStateOf<Typing?>(null) }
    LaunchedEffect(sketch.target) {
        val typing = editing
        if (typing is Typing.Length && typing.side != sketch.target) editing = null
    }
    BackHandler(enabled = editing != null) { editing = null }
    var picked by remember { mutableStateOf<Long?>(null) }
    val pickedNote = picked?.takeIf { id -> sketch.shapes.any { it.id == id } }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val saved = stringResource(R.string.sketch_saved)
    val saveFailed = stringResource(R.string.sketch_save_failed)
    val dxfFailed = stringResource(R.string.sketch_dxf_failed)
    // Its own measurer, so rendering off the main thread never shares the canvas's text cache.
    val exportMeasurer = rememberTextMeasurer(cacheSize = 0)
    val labelStyle = MaterialTheme.typography.labelLarge
    val overPhoto = photoColors(MaterialTheme.colorScheme)
    val caption = listOfNotNull(
        doc.name,
        sketch.totalArea?.let { stringResource(R.string.sketch_total_area, formatter.area(it).toString()) },
    ).joinToString(" · ").ifEmpty { null }
    var exporting by remember { mutableStateOf(false) }
    fun export(use: suspend (Bitmap, String) -> Unit) {
        exporting = true
        scope.launch {
            try {
                val full = (doc.background as? Background.Photo)?.let { vm.exportPhoto(it.file) }
                val image = withContext(Dispatchers.Default) {
                    renderSketch(doc, full, caption, formatter, exportMeasurer, labelStyle, overPhoto)
                }
                if (image != null) use(image, imageName(doc.title(context)))
            } finally {
                exporting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val inset = Modifier.padding(horizontal = ScreenPadding)
        val drawn = sketch.shapes.isNotEmpty() || doc.background is Background.Photo
        SketchTopBar(
            title = doc.title(context),
            name = doc.name,
            onRename = { vm.rename(doc.id, it) },
            onBack = onBack,
            onSave = {
                export { image, name ->
                    snackbar.showSnackbar(if (saveToGallery(context, image, name)) saved else saveFailed)
                }
            },
            onShare = { export { image, name -> if (!shareImage(context, image, name)) snackbar.showSnackbar(saveFailed) } },
            onShareDxf = if (doc.background == Background.Plan) {
                {
                    scope.launch {
                        val dxf = doc.toDxf()
                        if (dxf == null || !shareDxf(context, dxf, imageName(doc.title(context)))) snackbar.showSnackbar(dxfFailed)
                    }
                }
            } else {
                null
            },
            canExport = drawn && !exporting,
        ) {
            ConnectionPill(
                link = ui.link,
                onRequestPermission = onRequestPermission,
                onEnableBluetooth = onEnableBluetooth,
                onPair = onPair,
                compact = true,
            )
        }
        Box(inset.weight(1f).fillMaxWidth()) {
            key(doc.id) {
                SketchCanvas(
                    sketch = sketch,
                    background = doc.background,
                    photo = photo,
                    tool = tool,
                    formatter = formatter,
                    fits = fits,
                    settings = ui.settings,
                    onDraw = { a, b -> vm.draw(tool, a, b) },
                    picked = pickedNote,
                    marker = (editing as? Typing.Text)?.takeIf { it.id == null }?.at,
                    onSelect = {
                        picked = null
                        vm.select(it)
                    },
                    onEdit = {
                        picked = null
                        vm.select(it)
                        editing = Typing.Length(it)
                    },
                    onPick = {
                        picked = it
                        vm.select(null)
                    },
                    onPlace = { editing = Typing.Text(it) },
                    onWrite = {
                        vm.select(null)
                        picked = it.id
                        editing = Typing.Text(it.at, it.id, it.text)
                    },
                    onMove = vm::move,
                    onRotate = vm::rotate,
                    onDragEnd = vm::dragEnd,
                    onPickUp = { if (ui.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onTouch = { editing = null },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    sketch.totalArea?.let {
                        AreaBadge(stringResource(R.string.sketch_total_area, formatter.area(it).toString()))
                    }
                }
                SketchSettings(
                    settings = ui.settings,
                    background = doc.background,
                    update = vm::updateOptions,
                    enabled = editing == null,
                )
                FilledTonalIconButton(onClick = { fits++ }, enabled = drawn) {
                    Icon(Icons.Rounded.FitScreen, contentDescription = stringResource(R.string.sketch_fit))
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
        when (val typing = editing) {
            is Typing.Length -> {
                val measured = sketch.shapes.firstOrNull { it.id == typing.side.shapeId }?.sides?.getOrNull(typing.side.side)
                val shown = measured?.let { formatter.length(it).number }.orEmpty()
                key(typing) {
                    LengthField(
                        initial = shown,
                        unit = formatter.length(0).unit,
                        valid = { formatter.parseLength(it) != null },
                        onDone = { text ->
                            if (text.isNotBlank() && text.trim() == shown) {
                                editing = null
                            } else {
                                formatter.parseLength(text)?.let {
                                    editing = null
                                    vm.put(it)
                                }
                            }
                        },
                        onCancel = { editing = null },
                        modifier = inset,
                    )
                }
            }
            is Typing.Text -> key(typing) {
                NoteField(
                    initial = typing.initial,
                    onDone = { text ->
                        editing = null
                        if (text.isNotBlank()) {
                            if (typing.id == null) vm.note(typing.at, text) else vm.write(typing.id, text)
                            tool = SketchTool.LINE
                        }
                    },
                    onCancel = { editing = null },
                    modifier = inset,
                )
            }
            null -> Text(
                stringResource(
                    when {
                        tool == SketchTool.TEXT -> R.string.sketch_prompt_note
                        sketch.activeShape is Segment -> R.string.sketch_prompt_line
                        sketch.activeShape is Rect -> R.string.sketch_prompt_rect
                        sketch.target != null -> R.string.sketch_prompt_measure
                        sketch.shapes.isEmpty() -> R.string.sketch_prompt_draw
                        else -> R.string.sketch_prompt_select
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                modifier = inset,
            )
        }
        if (editing == null) {
            if (ui.recent.isNotEmpty()) {
                RecentReadings(ui.recent, formatter, inset) { vm.put(it) }
            }
            ToolSelector(tool, { tool = it }, inset)
            Row(inset.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val action = Modifier.weight(1f).height(72.dp)
                FilledTonalButton(
                    onClick = vm::undo,
                    enabled = sketch.shapes.isNotEmpty() || sketch.past.isNotEmpty(),
                    modifier = action,
                    contentPadding = ActionPadding,
                    shapes = ButtonDefaults.shapes(),
                ) { ActionLabel(Icons.AutoMirrored.Rounded.Undo, R.string.action_undo) }
                FilledTonalButton(
                    onClick = { if (pickedNote != null) vm.erase(pickedNote) else vm.deleteSelected() },
                    enabled = sketch.target != null || pickedNote != null,
                    modifier = action,
                    contentPadding = ActionPadding,
                    shapes = ButtonDefaults.shapes(),
                ) { ActionLabel(Icons.Rounded.Delete, R.string.action_delete) }
                Button(
                    onClick = { confirmClear = true },
                    enabled = sketch.shapes.isNotEmpty(),
                    modifier = action,
                    contentPadding = ActionPadding,
                    shapes = ButtonDefaults.shapes(),
                ) { ActionLabel(Icons.Rounded.DeleteSweep, R.string.action_clear) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            text = { Text(stringResource(R.string.sketch_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clear()
                }) { Text(stringResource(R.string.action_clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private val ActionPadding = PaddingValues(horizontal = 8.dp)

private sealed interface Typing {
    data class Length(val side: SideRef) : Typing

    data class Text(val at: Pt, val id: Long? = null, val initial: String = "") : Typing
}

@Composable
internal fun SketchTopBar(
    title: String,
    name: String?,
    onRename: (String) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    canExport: Boolean,
    renaming: Boolean = false,
    onShareDxf: (() -> Unit)? = null,
    pill: @Composable () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(renaming) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = ScreenPadding, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (editing) {
            NameField(
                initial = name,
                onCommit = {
                    editing = false
                    onRename(it)
                },
                modifier = Modifier.weight(1f).padding(start = ScreenPadding - 4.dp),
            )
        } else {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClickLabel = stringResource(R.string.action_rename)) { editing = true }
                    .padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
            )
            ExportMenu(onSave, onShare, onShareDxf, enabled = canExport)
            pill()
        }
    }
}

@Composable
private fun ExportMenu(onSave: () -> Unit, onShare: () -> Unit, onShareDxf: (() -> Unit)?, enabled: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(Icons.Rounded.IosShare, contentDescription = stringResource(R.string.sketch_export))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.sketch_save_gallery)) },
                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                onClick = {
                    open = false
                    onSave()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = {
                    open = false
                    onShare()
                },
            )
            if (onShareDxf != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sketch_share_dxf)) },
                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                    onClick = {
                        open = false
                        onShareDxf()
                    },
                )
            }
        }
    }
}

@Composable
internal fun LengthField(
    initial: String,
    unit: String,
    valid: (String) -> Boolean,
    onDone: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InlineField(
        initial = TextFieldValue(initial, TextRange(0, initial.length)),
        label = R.string.slot_length,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        onDone = onDone,
        onCancel = onCancel,
        modifier = modifier,
        valid = valid,
        suffix = unit,
    )
}

@Composable
internal fun NoteField(initial: String, onDone: (String) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    InlineField(
        initial = TextFieldValue(initial, TextRange(initial.length)),
        label = R.string.sketch_note,
        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        onDone = onDone,
        onCancel = onCancel,
        modifier = modifier,
    )
}

@Composable
private fun InlineField(
    initial: TextFieldValue,
    label: Int,
    keyboard: KeyboardOptions,
    onDone: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
    valid: (String) -> Boolean = { true },
    suffix: String? = null,
) {
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(label)) },
            suffix = suffix?.let { { Text(it) } },
            isError = text.text.isNotBlank() && !valid(text.text),
            singleLine = true,
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions(onDone = { onDone(text.text) }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        IconButton(onClick = onCancel) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
        }
        FilledIconButton(onClick = { onDone(text.text) }) {
            Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.action_apply))
        }
    }
}

@Composable
internal fun AreaBadge(text: String, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier) {
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

@Composable
internal fun ActionLabel(icon: ImageVector, label: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        FitText(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ToolSelector(selected: SketchTool, onSelect: (SketchTool) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val last = SketchTool.entries.lastIndex
        SketchTool.entries.forEachIndexed { i, t ->
            ToggleButton(
                checked = t == selected,
                onCheckedChange = { onSelect(t) },
                modifier = Modifier
                    .weight(if (t == SketchTool.RECT) 1.4f else 1f)
                    .height(48.dp)
                    .semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                val label = when (t) {
                    SketchTool.LINE -> R.string.sketch_tool_line
                    SketchTool.RECT -> R.string.sketch_tool_rect
                    SketchTool.TEXT -> R.string.sketch_tool_text
                }
                FitText(stringResource(label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun SketchSettings(
    settings: Settings,
    background: Background,
    update: ((Settings) -> Settings) -> Unit,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(onClick = { open = true }, enabled = enabled) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.sketch_settings))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SketchSwitch(R.string.sketch_snap, settings.sketchSnapping) { on ->
                update { it.copy(sketchSnapping = on) }
            }
            SketchSwitch(R.string.sketch_join, settings.sketchJoin) { on ->
                update { it.copy(sketchJoin = on) }
            }
            SketchSwitch(R.string.sketch_loupe, settings.sketchLoupe) { on ->
                update { it.copy(sketchLoupe = on) }
            }
            SketchSwitch(R.string.sketch_scale, settings.scaleFor(background)) { on ->
                update { if (background == Background.Plan) it.copy(planScale = on) else it.copy(photoScale = on) }
            }
            val units = settings.sketchUnits ?: settings.units
            HorizontalDivider()
            Text(
                stringResource(R.string.settings_units),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, top = 12.dp),
            )
            unitOptions.forEach { (label, value) ->
                DropdownMenuItem(
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        selected = units == value
                    },
                    text = { Text(stringResource(label)) },
                    leadingIcon = { RadioButton(selected = units == value, onClick = null) },
                    onClick = {
                        update { it.copy(sketchUnits = value) }
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SketchSwitch(label: Int, checked: Boolean, change: (Boolean) -> Unit) {
    DropdownMenuItem(
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        text = { Text(stringResource(label)) },
        trailingIcon = { Switch(checked = checked, onCheckedChange = null) },
        onClick = { change(!checked) },
    )
}

internal val HandleRadius = 8.dp

private val Sketch.activeShape: SketchShape?
    get() = target?.let { ref -> shapes.firstOrNull { it.id == ref.shapeId } }

private sealed interface Touch {
    data object Pending : Touch

    data class Drawing(val start: Pt, val end: Snap, val startJoined: Boolean) : Touch

    data class Rotating(val rect: Rect) : Touch

    data class Carrying(val id: Long, val shift: Pt = Pt(0, 0), val moved: Boolean = false, val joint: Pt? = null) : Touch

    data class Adjusting(val line: Segment, val start: Boolean, val end: Snap, val finger: Offset) : Touch

    data object Viewing : Touch
}

@Composable
internal fun SketchCanvas(
    sketch: Sketch,
    background: Background,
    photo: ImageBitmap?,
    tool: SketchTool,
    formatter: Formatter,
    fits: Int,
    settings: Settings,
    picked: Long?,
    marker: Pt?,
    onDraw: (Pt, Pt) -> Unit,
    onSelect: (SideRef?) -> Unit,
    onEdit: (SideRef) -> Unit,
    onPick: (Long?) -> Unit,
    onPlace: (Pt) -> Unit,
    onWrite: (Note) -> Unit,
    onMove: (Long, Pt) -> Unit,
    onRotate: (Long, Double) -> Unit,
    onDragEnd: (Long, Boolean, Pt, Boolean) -> Unit,
    onPickUp: () -> Unit,
    onTouch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val spacing = with(density) { GridSpacing.toPx() }
    val joinReach = with(density) { 14.dp.toPx() }
    val alignReach = with(density) { 15.dp.toPx() }
    val tapReach = with(density) { 24.dp.toPx() }
    val handleRadius = with(density) { HandleRadius.toPx() }
    val noteReach = with(density) { 8.dp.toPx() }
    val minDotGap = with(density) { MinDotGap.toPx() }
    val padding = with(density) { FitPadding.toPx() }
    var pxPerUnit by rememberSaveable { mutableFloatStateOf(spacing / GRID_MM) }
    var originX by rememberSaveable { mutableFloatStateOf(spacing) }
    var originY by rememberSaveable { mutableFloatStateOf(spacing) }
    var framed by rememberSaveable { mutableStateOf(background == Background.Plan) }
    var gesture by remember { mutableStateOf<Touch?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val labels = remember(measurer, labelStyle, formatter) { SketchLabels(measurer, labelStyle, formatter) }

    fun zoomRange(): ClosedFloatingPointRange<Float> = when (background) {
        Background.Plan -> spacing * MIN_SCALE / GRID_MM..spacing * MAX_SCALE / GRID_MM
        is Background.Photo -> {
            val whole = minOf(canvasSize.width.toFloat() / background.width, canvasSize.height.toFloat() / background.height)
            whole..whole * MAX_PHOTO_ZOOM
        }
    }

    fun keepOnPhoto() {
        if (background !is Background.Photo) return
        fun clamp(origin: Float, extent: Float, room: Float) =
            if (extent <= room) (room - extent) / 2 else origin.coerceIn(room - extent, 0f)
        originX = clamp(originX, background.width * pxPerUnit, canvasSize.width.toFloat())
        originY = clamp(originY, background.height * pxPerUnit, canvasSize.height.toFloat())
    }

    fun fit() {
        if (canvasSize == IntSize.Zero) return
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val view = when (background) {
            Background.Plan -> fitView(
                sketch.shapes.flatMap { it.points }, w, h, padding,
                zoomRange().start..spacing * FIT_MAX_SCALE / GRID_MM,
                with(density) { noteBoxes(sketch.shapes, labels) },
            )
            is Background.Photo -> fitView(listOf(Pt(0, 0), Pt(background.width, background.height)), w, h, 0f, zoomRange())
        } ?: return
        pxPerUnit = view.pxPerUnit
        originX = view.originX
        originY = view.originY
    }

    fun onScreen(p: Pt): Boolean {
        val at = SketchView(originX, originY, pxPerUnit).at(p)
        return at.x in 0f..canvasSize.width.toFloat() && at.y in 0f..canvasSize.height.toFloat()
    }

    LaunchedEffect(fits) { if (fits > 0) fit() }
    LaunchedEffect(canvasSize) {
        if (canvasSize == IntSize.Zero) return@LaunchedEffect
        if (!framed) {
            fit()
            framed = true
        } else if (background is Background.Photo) {
            pxPerUnit = pxPerUnit.coerceIn(zoomRange())
            keepOnPhoto()
        }
    }
    var shown by remember { mutableStateOf(sketch.shapes) }
    LaunchedEffect(sketch.shapes) {
        val before = shown
        shown = sketch.shapes
        val measured = before.map { it.id } == sketch.shapes.map { it.id } && before.map { it.sides } != sketch.shapes.map { it.sides }
        val old = before.flatMapTo(HashSet()) { it.points }
        if (measured && sketch.shapes.any { s -> s.points.any { it !in old && !onScreen(it) } }) fit()
    }
    val current by rememberUpdatedState(sketch)
    val draw by rememberUpdatedState(onDraw)
    val currentTool by rememberUpdatedState(tool)
    val options by rememberUpdatedState(settings)
    val rotate by rememberUpdatedState(onRotate)
    val adjust by rememberUpdatedState(onDragEnd)
    val selected by rememberUpdatedState(sketch.activeShape?.takeIf { tool != SketchTool.TEXT && picked == null })
    val select by rememberUpdatedState(onSelect)
    val edit by rememberUpdatedState(onEdit)
    val move by rememberUpdatedState(onMove)
    val pickUp by rememberUpdatedState(onPickUp)
    val touch by rememberUpdatedState(onTouch)
    val pick by rememberUpdatedState(onPick)
    val place by rememberUpdatedState(onPlace)
    val write by rememberUpdatedState(onWrite)
    val currentLabels by rememberUpdatedState(labels)

    val colors = when (background) {
        Background.Plan -> planColors(scheme)
        is Background.Photo -> photoColors(scheme)
    }
    val grid = when (background) {
        Background.Plan -> GRID_MM
        is Background.Photo -> null
    }

    val canvasColor = if (grid != null) scheme.surfaceContainerLow else Color.Black
    Canvas(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(canvasColor)
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                var lastTap: Pair<Long, Offset>? = null
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touch()
                    val second = lastTap?.let { (at, p) ->
                        down.uptimeMillis - at <= viewConfiguration.doubleTapTimeoutMillis && (down.position - p).getDistance() <= tapReach
                    } == true
                    lastTap = null
                    fun unitsPerPx() = 1 / pxPerUnit
                    fun world(p: Offset) = Offset(p.x - originX, p.y - originY) * unitsPerPx()
                    fun step() = grid?.let { it * dotStep(it * pxPerUnit, minDotGap) }
                    fun snap(p: Offset, from: Pt? = null, exclude: Long? = null): Snap {
                        val at = world(p)
                        return current.snap(
                            at.x, at.y, joinReach * unitsPerPx(), alignReach * unitsPerPx(), step(), from, exclude,
                            join = options.sketchJoin, alignToDrawing = options.sketchSnapping,
                        )
                    }
                    val view = SketchView(originX, originY, pxPerUnit)
                    val rect = selected as? Rect
                    val center = rect?.let { (view.at(it.a) + view.at(it.b)) / 2f }
                    val corner = rect?.points?.map(view::at)?.minByOrNull { (it - down.position).getDistance() }
                        ?.takeIf { (it - down.position).getDistance() <= minOf(tapReach, (it - checkNotNull(center)).getDistance() * 0.6f) }
                    fun turn(position: Offset): Touch.Rotating {
                        val pivot = checkNotNull(center)
                        val v = checkNotNull(corner) - pivot
                        val w = v + (position - down.position)
                        val delta = atan2(w.y, w.x) - atan2(v.y, v.x)
                        return Touch.Rotating(checkNotNull(rect).copy(angle = rect.angle + delta))
                    }
                    val handle = (selected as? Segment)?.let { line ->
                        val a = view.at(line.a)
                        val b = view.at(line.b)
                        val da = (down.position - a).getDistance()
                        val db = (down.position - b).getDistance()
                        // Reserve the middle of short lines for moving the whole segment.
                        val reach = ((a - b).getDistance() / 3).coerceIn(handleRadius, tapReach)
                        if (minOf(da, db) <= reach) line to (da <= db) else null
                    }
                    val slop = if (handle == null && corner == null) viewConfiguration.touchSlop else minOf(3.dp.toPx(), viewConfiguration.touchSlop)
                    fun adjustTo(position: Offset): Touch.Adjusting {
                        val (line, start) = checkNotNull(handle)
                        val point = if (start) line.a else line.b
                        val anchor = if (start) line.b else line.a
                        val end = snap(view.at(point) + (position - down.position), anchor, line.id)
                        return Touch.Adjusting(line, start, end, position)
                    }
                    fun drawFrom(start: Pt) = start.takeIf { currentTool == SketchTool.LINE }
                    fun sideAtDown() = world(down.position).let { current.sideAt(it.x, it.y, tapReach * unitsPerPx()) }
                    fun noteAtDown(): Note? {
                        return current.shapes.filterIsInstance<Note>().lastOrNull {
                            noteBox(it, view, noteText(it, currentLabels)).inflate(noteReach).contains(down.position)
                        }
                    }

                    val hit = world(down.position).let { current.shapeAt(it.x, it.y, tapReach * unitsPerPx()) }
                    val movable = selected?.takeIf {
                        handle == null && corner == null && hit == it.id && noteAtDown() == null
                    }
                    fun carry(id: Long, position: Offset): Touch.Carrying {
                        val drag = (position - down.position) * unitsPerPx()
                        val shift = current.dropShift(
                            id, drag.x, drag.y,
                            reach = joinReach * unitsPerPx(),
                            step = if (options.sketchSnapping) step() else null,
                            joinEnds = options.sketchJoin,
                        )
                        val joint = if (options.sketchJoin) {
                            current.shapes.firstOrNull { it.id == id }?.points?.map { it + shift }?.firstOrNull { p ->
                                current.shapes.any { it.id != id && p in it.points }
                            }
                        } else null
                        return Touch.Carrying(id, shift, moved = true, joint = joint)
                    }

                    var state: Touch = Touch.Pending
                    var highlighted: Pt? = null
                    var held = false
                    var lastAt = down.uptimeMillis
                    while (true) {
                        val event = if (state == Touch.Pending && !held && !second && handle == null && corner == null && movable == null) {
                            val wait = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis - lastAt
                            withTimeoutOrNull(wait.coerceAtLeast(0)) { awaitPointerEvent() }
                        } else {
                            awaitPointerEvent()
                        }
                        if (event == null) {
                            held = true
                            (noteAtDown()?.id ?: world(down.position).let { current.shapeAt(it.x, it.y, tapReach * unitsPerPx()) })?.let {
                                state = Touch.Carrying(it)
                                gesture = state
                                pickUp()
                            }
                            continue
                        }
                        lastAt = event.changes.first().uptimeMillis
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0 && state == Touch.Viewing) break
                        if (state == Touch.Viewing || pressed > 1) {
                            state = Touch.Viewing
                            gesture = null
                            val centroid = event.calculateCentroid()
                            if (centroid.isSpecified) {
                                val pan = event.calculatePan()
                                val next = (pxPerUnit * event.calculateZoom()).coerceIn(zoomRange())
                                val k = next / pxPerUnit
                                originX = centroid.x - (centroid.x - pan.x - originX) * k
                                originY = centroid.y - (centroid.y - pan.y - originY) * k
                                pxPerUnit = next
                                keepOnPhoto()
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val moved = (change.position - down.position).getDistance() > slop
                        state = when (val now = state) {
                            Touch.Pending -> when {
                                !moved -> now
                                handle != null -> adjustTo(change.position)
                                corner != null -> turn(change.position)
                                movable != null -> carry(movable.id, change.position)
                                currentTool == SketchTool.TEXT -> Touch.Viewing
                                else -> {
                                    val start = snap(down.position)
                                    Touch.Drawing(start.at, snap(change.position, drawFrom(start.at)), start.joined)
                                }
                            }
                            is Touch.Adjusting -> adjustTo(change.position)
                            is Touch.Rotating -> turn(change.position)
                            is Touch.Drawing -> now.copy(end = snap(change.position, drawFrom(now.start)))
                            is Touch.Carrying -> if (now.moved || moved) carry(now.id, change.position) else now
                            Touch.Viewing -> now
                        }
                        val joint = when (val preview = state) {
                            is Touch.Adjusting -> preview.end.takeIf { it.joined }?.at
                            is Touch.Drawing -> preview.end.takeIf { it.joined }?.at
                            is Touch.Carrying -> preview.joint
                            else -> null
                        }
                        if (joint != null && joint != highlighted) pickUp()
                        highlighted = joint
                        // A fast drag can finish between move events. Commit the release position.
                        if (pressed == 0) break
                        if (state != Touch.Pending) {
                            gesture = state
                            change.consume()
                        }
                    }
                    when (val end = state) {
                        Touch.Viewing -> Unit
                        is Touch.Drawing -> draw(end.start, end.end.at)
                        is Touch.Adjusting -> adjust(end.line.id, end.start, end.end.at, end.end.joined)
                        is Touch.Rotating -> rotate(end.rect.id, end.rect.angle)
                        is Touch.Carrying -> when {
                            end.moved -> move(end.id, end.shift)
                            current.shapes.any { it.id == end.id && it is Note } -> pick(end.id)
                            else -> select(sideAtDown() ?: SideRef(end.id, 0))
                        }
                        Touch.Pending -> {
                            val note = noteAtDown()
                            val side = if (handle != null) SideRef(handle.first.id, 0) else sideAtDown() ?: hit?.let { SideRef(it, 0) }
                            when {
                                second && note != null -> write(note)
                                second && side != null -> edit(side)
                                currentTool == SketchTool.TEXT -> note?.let(write) ?: world(down.position).let {
                                    place(Pt(it.x.roundToInt(), it.y.roundToInt()))
                                }
                                else -> {
                                    if (note != null) pick(note.id) else select(side)
                                    if (!held && (note != null || side != null)) lastTap = lastAt to down.position
                                }
                            }
                        }
                    }
                    // Publish the final geometry before dropping the drag preview.
                    gesture = null
                }
            },
    ) {
        val view = SketchView(originX, originY, pxPerUnit)
        var gridPoints: List<Offset>? = null
        fun DrawScope.backdrop() {
            when (background) {
                Background.Plan -> {
                    val unit = GRID_MM * pxPerUnit * dotStep(GRID_MM * pxPerUnit, minDotGap)
                    val columns = ceil(-originX / unit).toInt()..floor((size.width - originX) / unit).toInt()
                    val rows = ceil(-originY / unit).toInt()..floor((size.height - originY) / unit).toInt()
                    val dots = gridPoints ?: buildList {
                        for (x in columns) for (y in rows) add(Offset(originX + x * unit, originY + y * unit))
                    }.also { gridPoints = it }
                    drawPoints(dots, PointMode.Points, scheme.outlineVariant, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
                is Background.Photo -> photo?.let {
                    drawImage(
                        it,
                        dstOffset = IntOffset(originX.roundToInt(), originY.roundToInt()),
                        dstSize = IntSize((background.width * pxPerUnit).roundToInt(), (background.height * pxPerUnit).roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            }
        }
        backdrop()

        val carried = gesture as? Touch.Carrying
        val adjusting = gesture as? Touch.Adjusting
        val rotated = (gesture as? Touch.Rotating)?.rect
        val adjusted = adjusting?.let {
            current.adjustedLine(it.line, it.start, it.end.at, settings.scaleFor(background), background is Background.Photo, it.end.joined)
        }
        val shapes = current.shapes.map { s ->
            when {
                s.id == carried?.id -> s.mapPoints { it + carried.shift }
                s.id == adjusted?.id -> adjusted
                s.id == rotated?.id -> rotated
                else -> s
            }
        }
        drawShapes(shapes, view, colors, labels, target = current.target, picked = picked, carried = carried?.id)
        val active = selected
        if (active != null && (carried == null || carried.id == active.id)) {
            shapes.firstOrNull { it.id == active.id }?.points?.forEach { point ->
                val center = view.at(point)
                colors.halo?.let { drawCircle(it, 10.dp.toPx(), center) }
                drawCircle(colors.raised, handleRadius, center)
                val joined = settings.sketchJoin && shapes.any { it.id != active.id && point in it.points }
                drawCircle(if (joined) JointColor else colors.onSelected, 5.dp.toPx(), center)
            }
        }
        marker?.let {
            colors.halo?.let { halo -> drawCircle(halo, 8.dp.toPx(), view.at(it)) }
            drawCircle(colors.raised, 6.dp.toPx(), view.at(it))
        }

        val drawing = gesture as? Touch.Drawing
        (drawing?.end ?: adjusting?.end)?.let { end ->
            val guide = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            end.guides.forEach { g ->
                val p = view.at(g.through)
                val (from, to) = if (g.vertical) Offset(p.x, 0f) to Offset(p.x, size.height) else Offset(0f, p.y) to Offset(size.width, p.y)
                drawLine(colors.raised.copy(alpha = 0.5f), from, to, 1.dp.toPx(), pathEffect = guide)
            }
        }
        if (settings.sketchLoupe && adjusting != null && adjusted != null) {
            val focus = view.at(if (adjusting.start) adjusted.a else adjusted.b)
            drawEndpointLoupe(adjusting.finger, focus, canvasColor, adjusting.end.joined) {
                backdrop()
                drawShapes(shapes, view, colors, labels = null, target = current.target, stroke = 0.75.dp.toPx())
            }
        }
        drawing?.let { (a, end) ->
            val b = end.at
            val shape: SketchShape = if (tool == SketchTool.LINE) Segment(0, a, b) else Rect(0, a, b)
            shape.edges.forEach {
                drawLine(colors.raised.copy(alpha = 0.7f), view.at(it.a), view.at(it.b), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        fun highlight(point: Pt) {
            val at = view.at(point)
            drawCircle(Color.Black.copy(alpha = 0.8f), 14.dp.toPx(), at, style = Stroke(6.dp.toPx()))
            drawCircle(JointColor, 14.dp.toPx(), at, style = Stroke(3.dp.toPx()))
            drawCircle(JointColor, 4.dp.toPx(), at)
        }
        if (drawing?.startJoined == true) highlight(drawing.start)
        (drawing?.end ?: adjusting?.end)?.takeIf { it.joined }?.let { highlight(it.at) }
        carried?.joint?.let(::highlight)
    }
}

private fun dotStep(dotPx: Float, minGap: Float) = DotSteps.firstOrNull { dotPx * it >= minGap } ?: DotSteps.last()
