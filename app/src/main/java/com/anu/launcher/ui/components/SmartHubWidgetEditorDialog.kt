package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubWidget

@Composable
internal fun SmartHubWidgetEditorDialog(
    widget: SmartHubWidget,
    onDismiss: () -> Unit,
    onAddWidgetToContainer: () -> Unit,
    onAddIconsToCanvas: () -> Unit = {},
    onOpenSlotSettings: (Int) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onSave: (SmartHubWidget) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var title by remember(widget.id) { mutableStateOf(widget.title) }
    var slots by remember(widget.id) { mutableStateOf(widget.slots) }
    LaunchedEffect(widget.slots) {
        val incomingById = widget.slots.associateBy { it.id }
        val keptInLocalOrder = slots.mapNotNull { incomingById[it.id] }
        val keptIds = keptInLocalOrder.mapTo(HashSet()) { it.id }
        val newlyAdded = widget.slots.filter { it.id !in keptIds }
        val merged = keptInLocalOrder + newlyAdded
        if (merged != slots) {
            slots = merged
        }
    }
    var dynamicCanvasHeight by remember(widget.id) { mutableStateOf(widget.dynamicCanvasHeight) }
    var gridColumns by remember(widget.id) { mutableIntStateOf(widget.gridColumns) }
    var gridRows by remember(widget.id) { mutableIntStateOf(widget.gridRows) }
    var showHeader by remember(widget.id) { mutableStateOf(widget.showHeader) }
    var autoCollapse by remember(widget.id) { mutableStateOf(widget.autoCollapse && widget.showHeader) }
    var zeroPadding by remember(widget.id) { mutableStateOf(widget.removePadding == true) }
    var pinnedAtTop by remember(widget.id) { mutableStateOf(widget.pinnedAtTop) }
    var enabled by remember(widget.id) { mutableStateOf(widget.enabled) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Edit Free-Grid Canvas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Container header title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SettingToggleRow(
                    title = "Dynamic canvas height (auto-fit)",
                    subtitle = "Automatically shrink/grow canvas height to fit placed widgets & icons (adds extra space while editing)",
                    checked = dynamicCanvasHeight,
                    onCheckedChange = { dynamicCanvasHeight = it }
                )
                SettingSliderRow(
                    title = "Canvas columns",
                    subtitle = "Number of full icon columns across the canvas (0.5-cell snap supported)",
                    value = gridColumns,
                    min = SmartHubCanvasConfig.MIN_COLUMNS,
                    max = SmartHubCanvasConfig.MAX_COLUMNS,
                    step = 1,
                    valueSuffix = "",
                    onValueChange = { gridColumns = it }
                )
                if (!dynamicCanvasHeight) {
                    SettingSliderRow(
                        title = "Canvas rows",
                        subtitle = "Fixed vertical rows in this canvas container",
                        value = gridRows,
                        min = SmartHubCanvasConfig.MIN_ROWS,
                        max = SmartHubCanvasConfig.MAX_ROWS,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { gridRows = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Items (${slots.size} widgets, ${widget.canvasIcons.size} icons)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onAddIconsToCanvas) {
                            Text("+ Icons", color = palette.primary, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = onAddWidgetToContainer) {
                            Text("+ Widget", color = palette.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                slots.forEachIndexed { idx, slot ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = slot.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (idx > 0) {
                                IconButton(
                                    onClick = {
                                        val mut = slots.toMutableList()
                                        mut.add(idx - 1, mut.removeAt(idx))
                                        slots = mut
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move widget earlier",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (idx < slots.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val mut = slots.toMutableList()
                                        mut.add(idx + 1, mut.removeAt(idx))
                                        slots = mut
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move widget later",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onOpenSlotSettings(slot.appWidgetId) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Widget settings",
                                    tint = palette.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            ConfirmableDangerIconButton(
                                contentDescription = "Remove widget",
                                iconSize = 15.dp,
                                buttonSize = 26.dp,
                                onConfirm = {
                                    slots = slots.filterNot { it.id == slot.id }
                                    onDeleteSlot(slot.id)
                                }
                            )
                        }

                        Text(
                            text = "Tap edit (pencil) on the canvas header or long-press the widget to drag & resize freely",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Show container header",
                    subtitle = "Display collapsible title bar above this widget container",
                    checked = showHeader,
                    onCheckedChange = {
                        showHeader = it
                        if (!it) autoCollapse = false
                    }
                )
                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep this widget container fixed at the top of Smart Hub while scrolling other sections",
                    checked = pinnedAtTop,
                    onCheckedChange = { pinnedAtTop = it }
                )
                SettingToggleRow(
                    title = "Auto-collapse container",
                    subtitle = "Start collapsed and fold back automatically on Back press or returning Home",
                    checked = autoCollapse,
                    onCheckedChange = {
                        autoCollapse = it
                        if (it) showHeader = true
                    }
                )
                SettingToggleRow(
                    title = "Edge-to-edge (0dp padding)",
                    subtitle = "Remove inner frame padding around widgets in this container",
                    checked = zeroPadding,
                    onCheckedChange = { zeroPadding = it }
                )
                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Show this widget container inside Smart Hub",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        onSave(
                            widget.copy(
                                title = title.trim().ifEmpty { widget.title },
                                slots = slots,
                                showHeader = showHeader,
                                autoCollapse = autoCollapse && showHeader,
                                removePadding = if (zeroPadding) true else null,
                                pinnedAtTop = pinnedAtTop,
                                enabled = enabled,
                                dynamicCanvasHeight = dynamicCanvasHeight,
                                gridColumns = gridColumns,
                                gridRows = gridRows
                            )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickContainerPresetChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = 0.75.dp,
                color = if (highlighted) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) palette.onPrimaryContainer else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
