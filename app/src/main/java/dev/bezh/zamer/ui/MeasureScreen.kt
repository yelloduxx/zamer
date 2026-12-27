package dev.bezh.zamer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bezh.zamer.R
import dev.bezh.zamer.data.HistoryEntry
import dev.bezh.zamer.domain.Draft
import dev.bezh.zamer.domain.Formatter
import dev.bezh.zamer.domain.MeasureMode
import dev.bezh.zamer.domain.MeasureResult
import dev.bezh.zamer.domain.Quantity
import dev.bezh.zamer.domain.Side
import dev.bezh.zamer.domain.Workspace

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MeasureScreen(
    vm: MeasureViewModel,
    contentPadding: PaddingValues,
    onPair: () -> Unit,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenSketch: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val formatter = remember(ui.settings.units, ui.settings.decimals) {
        Formatter(ui.settings.units, ui.settings.decimals)
    }
    val haptics = LocalHapticFeedback.current
    val hapticsOn by rememberUpdatedState(ui.settings.haptics)
    LaunchedEffect(vm) {
        vm.deviceReadings.collect { if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val inset = Modifier.padding(horizontal = ScreenPadding)
        ConnectionPill(
            link = ui.link,
            onRequestPermission = onRequestPermission,
            onEnableBluetooth = onEnableBluetooth,
            onPair = onPair,
            modifier = inset,
        )
        val ws = ui.workspace ?: return@Column
        val pager = rememberPagerState(initialPage = ws.mode.ordinal) { MeasureMode.entries.size }
        var guideOpen by rememberSaveable { mutableStateOf(false) }
        val mode by rememberUpdatedState(ws.mode)
        val selectMode by rememberUpdatedState<(MeasureMode) -> Unit> { selected ->
            guideOpen = selected == MeasureMode.HEIGHT && !ui.heightGuideHidden
            if (selected != mode) vm.setMode(selected)
        }
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { page ->
                MeasureMode.entries[page].let { if (it != mode) selectMode(it) }
            }
        }
        LaunchedEffect(ws.mode) {
            if (pager.currentPage != ws.mode.ordinal) pager.animateScrollToPage(ws.mode.ordinal)
        }
        if (guideOpen && ws.mode == MeasureMode.HEIGHT && pager.settledPage == ws.mode.ordinal) {
            HeightGuideDialog(hidden = ui.heightGuideHidden) { hide ->
                guideOpen = false
                if (hide) vm.hideHeightGuide()
            }
        }

        ModeSelector(MeasureMode.entries[pager.targetPage], selectMode, inset)
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = ScreenPadding),
            pageSpacing = ScreenPadding,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f),
        ) { page ->
            val pageMode = MeasureMode.entries[page]
            val current = pageMode == ws.mode
            ModePage(
                mode = pageMode,
                ws = ws,
                lastMm = ui.lastPut?.mm.takeIf { current },
                putId = ui.lastPut?.id,
                saved = ui.saved,
                formatter = formatter,
                onSelectSlot = { if (current) vm.selectSlot(it) },
                onRename = vm::rename,
                onOpenSketch = onOpenSketch,
                onHeightGuide = { if (current) guideOpen = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (ui.recent.isNotEmpty()) {
            RecentReadings(ui.recent, formatter, inset) { vm.put(it) }
        }
        ActionRow(canUndo = ws.draft().values.any { it != null }, onUndo = vm::undo, onReset = vm::reset, modifier = inset)
    }
}

@Composable
private fun ModePage(
    mode: MeasureMode,
    ws: Workspace,
    lastMm: Int?,
    putId: Long?,
    saved: Map<Long, HistoryEntry>,
    formatter: Formatter,
    onSelectSlot: (Int) -> Unit,
    onRename: (Long, String) -> Unit,
    onOpenSketch: () -> Unit,
    onHeightGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = ws.draft(mode)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Readout(
            mode = mode,
            draft = draft,
            result = ws.result(mode),
            saved = (draft as? Draft.Complete)?.savedId?.let(saved::get),
            lastMm = lastMm,
            putId = putId,
            formatter = formatter,
            onRename = onRename,
            onOpenSketch = onOpenSketch.takeIf { mode == MeasureMode.AREA },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        if (mode.sides.size > 1) {
            SlotRow(mode, draft, formatter, onSelectSlot)
        }
        if (mode == MeasureMode.HEIGHT) {
            FilledTonalButton(onClick = onHeightGuide, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                FitText(stringResource(R.string.height_guide), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ModeSelector(selected: MeasureMode, onSelect: (MeasureMode) -> Unit, modifier: Modifier = Modifier) {
    val modes = MeasureMode.entries
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        modes.forEachIndexed { i, mode ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .semantics { role = Role.RadioButton },
                contentPadding = PaddingValues(horizontal = 4.dp),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                FitText(stringResource(mode.label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun prompt(mode: MeasureMode, side: Side) = when (side) {
    Side.LENGTH -> if (mode == MeasureMode.DISTANCE) R.string.slot_next_distance else R.string.slot_next_length
    Side.WIDTH -> R.string.slot_next_width
    Side.HEIGHT -> R.string.slot_next_height
    Side.BASE -> R.string.slot_next_base
    Side.HYPOTENUSE -> R.string.slot_next_hypotenuse
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Readout(
    mode: MeasureMode,
    draft: Draft,
    result: MeasureResult?,
    saved: HistoryEntry?,
    lastMm: Int?,
    putId: Long?,
    formatter: Formatter,
    onRename: (Long, String) -> Unit,
    onOpenSketch: (() -> Unit)?,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val impossible = draft is Draft.Complete && result == null
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(44.dp),
        color = when {
            result != null -> scheme.primaryContainer
            impossible -> scheme.errorContainer
            else -> scheme.surfaceContainerHigh
        },
        contentColor = when {
            result != null -> scheme.onPrimaryContainer
            impossible -> scheme.onErrorContainer
            else -> scheme.onSurface
        },
    ) {
        Box {
            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    val title: String
                    val quantity: Quantity?
                    val extra: String?
                    if (result != null) {
                        title = stringResource(
                            when (result.mode) {
                                MeasureMode.DISTANCE -> R.string.result_distance
                                MeasureMode.AREA -> R.string.result_area
                                MeasureMode.VOLUME -> R.string.result_volume
                                MeasureMode.HEIGHT -> R.string.result_height
                            },
                        )
                        quantity = formatter.primary(result)
                        extra = when (result) {
                            is MeasureResult.Area ->
                                "${stringResource(R.string.extra_perimeter)} · ${formatter.lengthFromMetres(result.perimeterMetres)}"
                            is MeasureResult.Volume -> "${stringResource(R.string.extra_floor)} · ${formatter.area(result.floorSquareMetres)}"
                            is MeasureResult.Distance, is MeasureResult.Height -> null
                        }
                    } else if (impossible) {
                        title = stringResource(R.string.height_impossible)
                        quantity = null
                        extra = null
                    } else if (draft is Draft.Filling && (lastMm != null || draft.values.any { it != null })) {
                        title = stringResource(prompt(mode, mode.sides[draft.next]))
                        quantity = lastMm?.let(formatter::length)
                        extra = lastMm?.let { stringResource(R.string.last_reading) }
                    } else {
                        title = stringResource(R.string.hero_hint_start)
                        quantity = null
                        extra = null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (quantity == null) {
                            Box(
                                Modifier
                                    .size(112.dp)
                                    .clip(MaterialShapes.Cookie9Sided.toShape())
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (impossible) Icons.Rounded.ErrorOutline else Icons.Rounded.Straighten,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = LocalContentColorAlpha(0.85f),
                        )
                        if (quantity != null) {
                            AnimatedContent(
                                targetState = quantity to putId,
                                transitionSpec = {
                                    (slideInVertically(tween(280)) { it / 3 } + fadeIn(tween(280))) togetherWith
                                        (slideOutVertically(tween(200)) { -it / 3 } + fadeOut(tween(160)))
                                },
                                label = "reading",
                            ) { (q, _) ->
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = q.number,
                                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp, lineHeight = 92.sp),
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = q.unit,
                                        style = MaterialTheme.typography.headlineLarge,
                                        modifier = Modifier.padding(bottom = 12.dp),
                                    )
                                }
                            }
                        }
                        if (extra != null) {
                            Text(text = extra, style = MaterialTheme.typography.titleMedium, color = LocalContentColorAlpha(0.75f))
                        }
                    }
                }
                if (result != null && saved != null) {
                    InlineName(saved, onRename)
                }
            }
            if (onOpenSketch != null) {
                FilledTonalIconButton(
                    onClick = onOpenSketch,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                ) {
                    Icon(Icons.Rounded.Draw, contentDescription = stringResource(R.string.sketch_title))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InlineName(saved: HistoryEntry, onRename: (Long, String) -> Unit) {
    var editing by rememberSaveable(saved.id) { mutableStateOf(false) }
    if (!editing) {
        FilledTonalButton(onClick = { editing = true }, shapes = ButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(saved.title ?: stringResource(R.string.name_it), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    NameField(saved.title, onCommit = {
        onRename(saved.id, it)
        editing = false
    })
}

@Composable
private fun LocalContentColorAlpha(alpha: Float) =
    androidx.compose.material3.LocalContentColor.current.copy(alpha = alpha)

@Composable
internal fun SlotRow(mode: MeasureMode, draft: Draft, formatter: Formatter, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = TileSpacing) {
        draft.values.forEachIndexed { i, mm ->
            val waiting = draft is Draft.Filling && i == draft.next
            Surface(
                onClick = { onSelect(i) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = if (waiting) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(mode.sides[i].label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val q = mm?.let(formatter::length)
                    Text(
                        text = q?.toString() ?: "—",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (q == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ActionRow(canUndo: Boolean, onUndo: () -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier) {
    val padding = PaddingValues(horizontal = 16.dp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.weight(1f).height(72.dp),
            contentPadding = padding,
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            FitText(stringResource(R.string.action_undo), style = MaterialTheme.typography.titleMedium)
        }
        Button(
            onClick = onReset,
            modifier = Modifier.weight(1f).height(72.dp),
            contentPadding = padding,
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            FitText(stringResource(R.string.action_reset), style = MaterialTheme.typography.titleMedium)
        }
    }
}
