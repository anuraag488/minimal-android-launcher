package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.anu.launcher.model.CompactChipConfig
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.anu.launcher.model.SmartHubContainerSource
import com.anu.launcher.model.SmartHubContainerSortMode
import com.anu.launcher.model.SmartHubContainerStyle
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubWidget

@Composable
fun SmartHubContainersSheetDialog(
    containers: List<SmartHubItemContainer>,
    hubWidgets: List<SmartHubWidget> = emptyList(),
    hubBuiltins: List<SmartHubBuiltinWidget> = emptyList(),
    useBuiltinEntities: Boolean = false,
    sectionOrder: List<String> = emptyList(),
    showWeatherCalendar: Boolean = true,
    showNotifications: Boolean = true,
    showAppDrawer: Boolean = false,
    appDrawerHeightDp: Int = NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP,
    pinWeatherCalendar: Boolean = false,
    pinNotifications: Boolean = false,
    autoCollapseNotifications: Boolean = false,
    notificationIncludeCount: Int = 0,
    notificationExcludeCount: Int = 0,
    sheetTitle: String = "Smart Hub Sections & Widgets",
    sheetSubtitle: String = "Add & reorder built-in widgets, containers & 3rd-party canvases",
    perHubMode: Boolean = false,
    reusableContainers: List<SmartHubItemContainer> = emptyList(),
    reusableHubWidgets: List<SmartHubWidget> = emptyList(),
    reusableHubBuiltins: List<SmartHubBuiltinWidget> = emptyList(),
    onAttachExistingContainer: (String) -> Unit = {},
    onAttachExistingHubWidget: (String) -> Unit = {},
    onAttachExistingBuiltin: (String) -> Unit = {},
    onCreateBuiltin: (BuiltinWidgetType) -> Unit = {},
    onEditBuiltin: (SmartHubBuiltinWidget) -> Unit = {},
    onToggleBuiltin: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteBuiltin: (String) -> Unit = {},
    onToggleWeatherCalendar: (Boolean) -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onToggleAppDrawer: (Boolean) -> Unit = {},
    onChangeAppDrawerHeight: (Int) -> Unit = {},
    onEditWeatherCalendar: () -> Unit = {},
    onEditNotifications: () -> Unit = {},
    onEditAppDrawer: () -> Unit = {},
    onMoveSection: (String, Int) -> Unit = { _, _ -> },
    onResetSectionOrder: () -> Unit = {},
    onAddDirectWidgetToSmartHub: () -> Unit = {},
    onCreateSmartHubCanvas: () -> Unit = {},
    onAddWidgetToHubContainer: (String) -> Unit = {},
    onAddIconsToHubCanvas: (String) -> Unit = {},
    onUpdateHubWidget: (SmartHubWidget) -> Unit = {},
    onToggleHubWidget: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteHubWidget: (String) -> Unit = {},
    onDeleteHubWidgetSlot: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    onOpenHubWidgetSettings: (Int) -> Unit = {},
    onDismiss: () -> Unit,
    onCreatePreset: (SmartHubItemContainer) -> Unit,
    onCreateCustom: () -> Unit,
    onEditContainer: (SmartHubItemContainer) -> Unit,
    onToggleContainer: (String, Boolean) -> Unit,
    onDeleteContainer: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val allFolders = LocalLauncherFolders.current
    val smartHubBridge = LocalSmartHubBridge.current
    val sortedUserFolders = remember(allFolders) {
        allFolders.values.sortedBy { it.name.lowercase() }
    }
    var showQuickFolderPicker by remember { mutableStateOf(false) }
    var showExistingPicker by remember { mutableStateOf(false) }
    var showBuiltinPicker by remember { mutableStateOf(false) }
    var editingHubWidgetId by remember { mutableStateOf<String?>(null) }
    val containersById = remember(containers) { containers.associateBy { it.id } }
    val widgetsById = remember(hubWidgets) { hubWidgets.associateBy { it.id } }
    val builtinsById = remember(hubBuiltins) { hubBuiltins.associateBy { it.id } }
    val orderedTokens = remember(sectionOrder, containers, hubWidgets, hubBuiltins, useBuiltinEntities) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = sectionOrder,
            containerIds = containers.map { it.id },
            widgetIds = hubWidgets.map { it.id },
            builtinIds = if (useBuiltinEntities) hubBuiltins.map { it.id } else emptyList(),
            includeLegacyBuiltins = !useBuiltinEntities
        )
    }
    val visibleTokens = orderedTokens
    val defaultVisibleOrder = remember(containers, hubWidgets, hubBuiltins, useBuiltinEntities) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = emptyList(),
            containerIds = containers.map { it.id },
            widgetIds = hubWidgets.map { it.id },
            builtinIds = if (useBuiltinEntities) hubBuiltins.map { it.id } else emptyList(),
            includeLegacyBuiltins = !useBuiltinEntities
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = sheetTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = sheetSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                QuickContainerPresetChip("+ Pinned") {
                    onCreatePreset(
                        SmartHubItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Pinned",
                            sources = listOf(SmartHubContainerSource.PINNED),
                            style = SmartHubContainerStyle.GRID,
                            columns = 5,
                            maxItems = 10
                        )
                    )
                }
                QuickContainerPresetChip("+ Most Used & Recent") {
                    onCreatePreset(
                        SmartHubItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Most Used & Recent",
                            sources = listOf(
                                SmartHubContainerSource.MOST_USED,
                                SmartHubContainerSource.RECENTLY_USED
                            ),
                            style = SmartHubContainerStyle.CHIPS,
                            columns = 5,
                            maxItems = 10,
                            sourceMaxItems = mapOf(
                                SmartHubContainerSource.MOST_USED to 6,
                                SmartHubContainerSource.RECENTLY_USED to 4
                            )
                        )
                    )
                }
                QuickContainerPresetChip("+ Folders") {
                    onCreatePreset(
                        SmartHubItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Folders",
                            sources = listOf(SmartHubContainerSource.FOLDERS),
                            style = SmartHubContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0
                        )
                    )
                }
                if (sortedUserFolders.isNotEmpty()) {
                    QuickContainerPresetChip(
                        label = if (showQuickFolderPicker) "✕ Pick folder" else "+ Folder contents",
                        highlighted = showQuickFolderPicker
                    ) {
                        val next = !showQuickFolderPicker
                        showQuickFolderPicker = next
                        if (next) {
                            showExistingPicker = false
                        }
                    }
                }
                QuickContainerPresetChip("+ Pinned Strip") {
                    onCreatePreset(
                        SmartHubItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Quick Dock",
                            sources = listOf(SmartHubContainerSource.PINNED),
                            style = SmartHubContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0,
                            showHeader = false
                        )
                    )
                }
                QuickContainerPresetChip("+ Newly Installed") {
                    onCreatePreset(
                        SmartHubItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Newly Installed",
                            sources = listOf(SmartHubContainerSource.NEWLY_INSTALLED),
                            style = SmartHubContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0,
                            showHeader = true
                        )
                    )
                }
                QuickContainerPresetChip("+ Widget", highlighted = true) {
                    onDismiss()
                    onAddDirectWidgetToSmartHub()
                }
                QuickContainerPresetChip("+ Free-Grid Canvas", highlighted = true) {
                    onDismiss()
                    onCreateSmartHubCanvas()
                }
                if (useBuiltinEntities) {
                    QuickContainerPresetChip(
                        label = if (showBuiltinPicker) "✕ Built-in" else "+ Built-in",
                        highlighted = true
                    ) {
                        val next = !showBuiltinPicker
                        showBuiltinPicker = next
                        if (next) {
                            showQuickFolderPicker = false
                            showExistingPicker = false
                        }
                    }
                }
                QuickContainerPresetChip("+ Custom", highlighted = true, onClick = onCreateCustom)
                val reusableCount = reusableContainers.size + reusableHubWidgets.size +
                    if (useBuiltinEntities) reusableHubBuiltins.size else 0
                if (perHubMode && reusableCount > 0) {
                    QuickContainerPresetChip(
                        label = if (showExistingPicker) "✕ Existing" else "+ Existing ($reusableCount)",
                        highlighted = showExistingPicker
                    ) {
                        val next = !showExistingPicker
                        showExistingPicker = next
                        if (next) {
                            showQuickFolderPicker = false
                            showBuiltinPicker = false
                        }
                    }
                }
            }

            if (useBuiltinEntities && showBuiltinPicker) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Add a built-in widget to Smart Hub:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmartHubBuiltinRegistry.all.forEach { spec ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.cardSurfaceElevated)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable {
                                        showBuiltinPicker = false
                                        onCreateBuiltin(spec.type)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(spec.iconRes),
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "+ ${spec.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (perHubMode && showExistingPicker && (reusableContainers.isNotEmpty() || reusableHubWidgets.isNotEmpty() || (useBuiltinEntities && reusableHubBuiltins.isNotEmpty()))) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tap an existing container or canvas to add to this Smart Hub:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        reusableContainers.forEach { c ->
                            QuickContainerPresetChip("+ ${c.title}") {
                                onAttachExistingContainer(c.id)
                            }
                        }
                        reusableHubWidgets.forEach { hw ->
                            QuickContainerPresetChip("+ ${hw.title} (Canvas)", highlighted = true) {
                                onAttachExistingHubWidget(hw.id)
                            }
                        }
                        if (useBuiltinEntities) {
                            reusableHubBuiltins.forEach { bw ->
                                QuickContainerPresetChip("+ ${bw.title} (Built-in)", highlighted = true) {
                                    onAttachExistingBuiltin(bw.id)
                                }
                            }
                        }
                    }
                }
            }

            if (showQuickFolderPicker && sortedUserFolders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tap a folder to add its contents as a container:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sortedUserFolders.forEach { folder ->
                            val itemCount = folder.appKeys.size +
                                folder.shortcutIds.size +
                                folder.contactLookupKeys.size +
                                folder.childFolderIds.size
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.cardSurfaceElevated)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable {
                                        showQuickFolderPicker = false
                                        onCreatePreset(
                                            SmartHubItemContainer(
                                                id = UUID.randomUUID().toString(),
                                                title = folder.name,
                                                sources = listOf(SmartHubContainerSource.FOLDER_CONTENTS),
                                                style = SmartHubContainerStyle.GRID,
                                                columns = 5,
                                                maxItems = 0,
                                                sourceFolderIds = listOf(folder.id)
                                            )
                                        )
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FolderPreviewIcon(
                                    folder = folder,
                                    appsByKey = smartHubBridge.appsByKey,
                                    isLinked = false,
                                    size = 18.dp,
                                    iconShape = smartHubBridge.launcherState.settings.iconShape,
                                    showNotificationBadge = false
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${folder.name} ($itemCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (visibleTokens.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No sections in Smart Hub • Tap any + chip above to add built-in widgets, containers, or canvases",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(visibleTokens, key = { _, tok -> tok }) { idx, token ->
                    val canMoveUp = idx > 0
                    val canMoveDown = idx < visibleTokens.lastIndex
                    when {
                        SmartHubSectionKeys.builtinIdFrom(token) != null -> {
                            val bid = SmartHubSectionKeys.builtinIdFrom(token).orEmpty()
                            val bw = builtinsById[bid]
                            if (bw != null) {
                                val spec = SmartHubBuiltinRegistry[bw.type]
                                val metaText = spec.summary(bw, smartHubBridge.launcherState.settings)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                        .clickable { onEditBuiltin(bw) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(spec.iconRes),
                                            contentDescription = null,
                                            tint = if (bw.enabled || perHubMode) palette.primary else palette.textHint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bw.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (bw.enabled || perHubMode) palette.textPrimary else palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = metaText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!perHubMode) {
                                            LauncherSwitch(
                                                checked = bw.enabled,
                                                onCheckedChange = { onToggleBuiltin(bw.id, it) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (canMoveUp) {
                                            IconButton(
                                                onClick = { onMoveSection(token, -1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (canMoveDown) {
                                            IconButton(
                                                onClick = { onMoveSection(token, +1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onEditBuiltin(bw) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit),
                                                contentDescription = "Edit ${bw.title}",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        ConfirmableDangerIconButton(
                                            contentDescription = "Delete ${bw.title}",
                                            iconSize = 16.dp,
                                            buttonSize = 28.dp,
                                            onConfirm = { onDeleteBuiltin(bw.id) }
                                        )
                                    }
                                }
                            }
                        }

                        token == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .clickable(onClick = onEditWeatherCalendar)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_weather),
                                        contentDescription = null,
                                        tint = if (showWeatherCalendar) palette.primary else palette.textHint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Weather & Calendar",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (showWeatherCalendar) palette.textPrimary else palette.textSecondary
                                        )
                                        Text(
                                            text = when {
                                                !showWeatherCalendar -> "Built-in • Off • Toggle on to show in Smart Hub"
                                                pinWeatherCalendar -> "Built-in • Pinned at top • Tap to configure Weather & Calendar"
                                                else -> "Built-in • Tap to configure Weather, Calendar & Pin"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    LauncherSwitch(
                                        checked = showWeatherCalendar,
                                        onCheckedChange = onToggleWeatherCalendar
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canMoveUp) {
                                        IconButton(
                                            onClick = { onMoveSection(token, -1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (canMoveDown) {
                                        IconButton(
                                            onClick = { onMoveSection(token, +1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onEditWeatherCalendar,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = "Weather & Calendar settings",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        token == SmartHubSectionKeys.NOTIFICATIONS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .clickable(onClick = onEditNotifications)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_notifications),
                                        contentDescription = null,
                                        tint = if (showNotifications) palette.primary else palette.textHint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Notifications",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (showNotifications) palette.textPrimary else palette.textSecondary
                                        )
                                        val notifSub = if (!showNotifications) {
                                            "Built-in • Off • Toggle on to show in Smart Hub"
                                        } else {
                                            buildList {
                                                add("Built-in")
                                                if (pinNotifications) add("Pinned")
                                                if (autoCollapseNotifications) add("Auto-collapse")
                                                if (notificationIncludeCount > 0) add("Only $notificationIncludeCount app${if (notificationIncludeCount == 1) "" else "s"}")
                                                if (notificationExcludeCount > 0) add("$notificationExcludeCount excluded")
                                                if (size == 1) add("Tap for settings & app filters")
                                            }.joinToString(" • ")
                                        }
                                        Text(
                                            text = notifSub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    LauncherSwitch(
                                        checked = showNotifications,
                                        onCheckedChange = onToggleNotifications
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canMoveUp) {
                                        IconButton(
                                            onClick = { onMoveSection(token, -1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (canMoveDown) {
                                        IconButton(
                                            onClick = { onMoveSection(token, +1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onEditNotifications,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = "Notifications settings",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        token == SmartHubSectionKeys.APP_DRAWER -> {
                            val clampedDrawerH = appDrawerHeightDp.coerceIn(
                                NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                                NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .clickable(onClick = onEditAppDrawer)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_apps),
                                        contentDescription = null,
                                        tint = if (showAppDrawer) palette.primary else palette.textHint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "App Drawer",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (showAppDrawer) palette.textPrimary else palette.textSecondary
                                        )
                                        Text(
                                            text = if (showAppDrawer) {
                                                "Built-in widget • Height ${clampedDrawerH}dp • Tap for Drawer settings"
                                            } else {
                                                "Built-in widget • Off • Toggle on to show in Smart Hub"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    LauncherSwitch(
                                        checked = showAppDrawer,
                                        onCheckedChange = onToggleAppDrawer
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (showAppDrawer) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    onChangeAppDrawerHeight(
                                                        (clampedDrawerH - NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP)
                                                            .coerceAtLeast(NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP)
                                                    )
                                                },
                                                enabled = clampedDrawerH > NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP
                                            ) {
                                                Text("−20dp", style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(
                                                onClick = {
                                                    onChangeAppDrawerHeight(
                                                        (clampedDrawerH + NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP)
                                                            .coerceAtMost(NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP)
                                                    )
                                                },
                                                enabled = clampedDrawerH < NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
                                            ) {
                                                Text("+20dp", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (canMoveUp) {
                                            IconButton(
                                                onClick = { onMoveSection(token, -1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (canMoveDown) {
                                            IconButton(
                                                onClick = { onMoveSection(token, +1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = onEditAppDrawer,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit),
                                                contentDescription = "App Drawer settings",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SmartHubSectionKeys.containerIdFrom(token) != null -> {
                            val cid = SmartHubSectionKeys.containerIdFrom(token).orEmpty()
                            val container = containersById[cid]
                            if (container != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                        .clickable { onEditContainer(container) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = container.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sourceLabelOf: (SmartHubContainerSource) -> String = { src ->
                                                if (src == SmartHubContainerSource.FOLDER_CONTENTS && container.sourceFolderIds.isNotEmpty()) {
                                                    val names = container.sourceFolderIds.mapNotNull { allFolders[it]?.name }
                                                    when (names.size) {
                                                        0 -> src.label
                                                        1 -> "Folder: ${names.first()}"
                                                        else -> "Folders: ${names.take(2).joinToString(", ")}" + if (names.size > 2) " +${names.size - 2}" else ""
                                                    }
                                                } else {
                                                    src.label
                                                }
                                            }
                                            val sourcesDesc = if (container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()) {
                                                container.sources.joinToString(" + ") { src ->
                                                    val lbl = sourceLabelOf(src)
                                                    val q = container.sourceMaxItems[src]
                                                    if (q != null) {
                                                        val qLabel = if (container.maxItems == 0 && q == 0) "All" else "$q"
                                                        "$lbl ($qLabel)"
                                                    } else {
                                                        lbl
                                                    }
                                                }
                                            } else {
                                                container.sources.joinToString(" + ", transform = sourceLabelOf)
                                            }
                                            val styleDesc = when (container.style) {
                                                SmartHubContainerStyle.GRID -> "${container.columns} cols"
                                                SmartHubContainerStyle.HORIZONTAL_ROW -> "Horizontal strip"
                                                SmartHubContainerStyle.CHIPS -> buildString {
                                                    append("Chips")
                                                    val parts = buildList {
                                                        container.chipSizePercent?.let { add("$it%") }
                                                        if (container.chipColumns > CompactChipConfig.AUTO_COLUMNS) {
                                                            add("${container.chipColumns} cols")
                                                        }
                                                    }
                                                    if (parts.isNotEmpty()) {
                                                        append(" (${parts.joinToString(" • ")})")
                                                    }
                                                }
                                            }
                                            val maxDesc = if (container.maxItems == 0) "All" else "Max ${container.maxItems}"
                                            val sortDesc = if (container.sortMode != SmartHubContainerSortMode.SOURCE_ORDER) {
                                                " • ${container.sortMode.label}"
                                            } else {
                                                ""
                                            }
                                            val exDesc = when {
                                                container.excludeShownAbove && (
                                                    container.excludedContainerIds.isNotEmpty() ||
                                                        container.excludedSources.isNotEmpty() ||
                                                        container.excludeHomeApps ||
                                                        container.excludeFolderItems ||
                                                        container.excludedItemTokens.isNotEmpty()
                                                    ) -> " • Dedup + filters"
                                                container.excludeShownAbove -> " • Dedup above"
                                                container.hasAnyExclusion -> " • Filtered"
                                                else -> ""
                                            }
                                            val typeDesc = if (container.hasTypeFilter) {
                                                val allowed = buildList {
                                                    if (container.includeApps) add("Apps")
                                                    if (container.includeShortcuts) add("Shortcuts")
                                                    if (container.includeContacts) add("Contacts")
                                                    if (container.includeFolders) add("Folders")
                                                }
                                                if (allowed.isEmpty()) " • No types" else " • ${allowed.joinToString("+")}"
                                            } else {
                                                ""
                                            }
                                            val pinDesc = if (container.pinnedAtTop) " • Pinned" else ""
                                            val foldDesc = if (container.autoCollapse && container.showHeader) " • Auto-collapse" else ""
                                            Text(
                                                text = "$sourcesDesc • $styleDesc$sortDesc$typeDesc$exDesc$pinDesc$foldDesc • $maxDesc",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!perHubMode) {
                                            LauncherSwitch(
                                                checked = container.enabled,
                                                onCheckedChange = { onToggleContainer(container.id, it) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (canMoveUp) {
                                            IconButton(
                                                onClick = { onMoveSection(token, -1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (canMoveDown) {
                                            IconButton(
                                                onClick = { onMoveSection(token, +1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onEditContainer(container) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit),
                                                contentDescription = "Edit container",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        ConfirmableDangerIconButton(
                                            contentDescription = "Delete container",
                                            iconSize = 16.dp,
                                            buttonSize = 28.dp,
                                            onConfirm = { onDeleteContainer(container.id) }
                                        )
                                    }
                                }
                            }
                        }

                        SmartHubSectionKeys.widgetIdFrom(token) != null -> {
                            val wid = SmartHubSectionKeys.widgetIdFrom(token).orEmpty()
                            val hw = widgetsById[wid]
                            if (hw != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                        .clickable { editingHubWidgetId = hw.id }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_widgets),
                                            contentDescription = null,
                                            tint = palette.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hw.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val wMeta = buildList {
                                                val sizeText = if (hw.dynamicCanvasHeight) {
                                                    "${hw.gridColumns} cols, Auto"
                                                } else {
                                                    "${hw.gridColumns}×${hw.gridRows}"
                                                }
                                                add("Free-Grid Canvas ($sizeText)")
                                                val parts = buildList {
                                                    if (hw.slots.isNotEmpty()) add("${hw.slots.size}w")
                                                    if (hw.canvasIcons.isNotEmpty()) add("${hw.canvasIcons.size} icons")
                                                }
                                                if (parts.isNotEmpty()) add(parts.joinToString(" + "))
                                                if (hw.pinnedAtTop) add("Pinned")
                                                if (!hw.showHeader) add("No header")
                                                if (hw.autoCollapse && hw.showHeader) add("Auto-collapse")
                                                if (hw.removePadding == true) add("0dp pad")
                                            }.joinToString(" • ")
                                            Text(
                                                text = wMeta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!perHubMode) {
                                            LauncherSwitch(
                                                checked = hw.enabled,
                                                onCheckedChange = { onToggleHubWidget(hw.id, it) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (canMoveUp) {
                                            IconButton(
                                                onClick = { onMoveSection(token, -1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (canMoveDown) {
                                            IconButton(
                                                onClick = { onMoveSection(token, +1) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { editingHubWidgetId = hw.id },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit),
                                                contentDescription = "Edit widget",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        ConfirmableDangerIconButton(
                                            contentDescription = "Delete canvas",
                                            iconSize = 16.dp,
                                            buttonSize = 28.dp,
                                            onConfirm = { onDeleteHubWidget(hw.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (visibleTokens != defaultVisibleOrder) {
                    TextButton(onClick = onResetSectionOrder) {
                        Text("Reset order", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }

    editingHubWidgetId?.let { editId ->
        val targetWidget = widgetsById[editId]
        if (targetWidget == null) {
            editingHubWidgetId = null
        } else {
            SmartHubWidgetEditorDialog(
                widget = targetWidget,
                onDismiss = { editingHubWidgetId = null },
                onAddWidgetToContainer = {
                    editingHubWidgetId = null
                    onDismiss()
                    onAddWidgetToHubContainer(targetWidget.id)
                },
                onAddIconsToCanvas = {
                    editingHubWidgetId = null
                    onDismiss()
                    onAddIconsToHubCanvas(targetWidget.id)
                },
                onOpenSlotSettings = { appWidgetId ->
                    onOpenHubWidgetSettings(appWidgetId)
                },
                onDeleteSlot = { slotId ->
                    onDeleteHubWidgetSlot(targetWidget.id, slotId)
                },
                onSave = { updated ->
                    onUpdateHubWidget(updated)
                    editingHubWidgetId = null
                }
            )
        }
    }
}
