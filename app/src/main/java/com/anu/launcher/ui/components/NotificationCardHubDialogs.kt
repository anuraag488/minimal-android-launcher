package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CompactChipConfig
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.SmartHubWidgetSlotConfig


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCardContainersSheetDialog(
    containers: List<NotificationCardItemContainer>,
    hubWidgets: List<SmartHubWidget> = emptyList(),
    sectionOrder: List<String> = emptyList(),
    showWeatherCalendar: Boolean = true,
    showNotifications: Boolean = true,
    pinWeatherCalendar: Boolean = false,
    pinNotifications: Boolean = false,
    notificationIncludeCount: Int = 0,
    notificationExcludeCount: Int = 0,
    onToggleWeatherCalendar: (Boolean) -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onEditWeatherCalendar: () -> Unit = {},
    onEditNotifications: () -> Unit = {},
    onMoveSection: (String, Int) -> Unit = { _, _ -> },
    onResetSectionOrder: () -> Unit = {},
    onAddThirdPartyWidget: () -> Unit = {},
    onAddWidgetToHubContainer: (String) -> Unit = {},
    onUpdateHubWidget: (SmartHubWidget) -> Unit = {},
    onToggleHubWidget: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteHubWidget: (String) -> Unit = {},
    onDeleteHubWidgetSlot: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    onOpenHubWidgetSettings: (Int) -> Unit = {},
    onDismiss: () -> Unit,
    onCreatePreset: (NotificationCardItemContainer) -> Unit,
    onCreateCustom: () -> Unit,
    onEditContainer: (NotificationCardItemContainer) -> Unit,
    onToggleContainer: (String, Boolean) -> Unit,
    onMoveContainer: (String, Int) -> Unit,
    onDeleteContainer: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val allFolders = LocalLauncherFolders.current
    val quickHubBridge = LocalNotificationCardQuickHubBridge.current
    val sortedUserFolders = remember(allFolders) {
        allFolders.values.sortedBy { it.name.lowercase() }
    }
    var showQuickFolderPicker by remember { mutableStateOf(false) }
    var editingHubWidgetId by remember { mutableStateOf<String?>(null) }
    val containersById = remember(containers) { containers.associateBy { it.id } }
    val widgetsById = remember(hubWidgets) { hubWidgets.associateBy { it.id } }
    val orderedTokens = remember(sectionOrder, containers, hubWidgets) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = sectionOrder,
            containerIds = containers.map { it.id },
            widgetIds = hubWidgets.map { it.id }
        )
    }
    val defaultOrder = remember(containers, hubWidgets) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = emptyList(),
            containerIds = containers.map { it.id },
            widgetIds = hubWidgets.map { it.id }
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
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
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Smart Hub Sections & Widgets",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Reorder Weather, Notifications, containers & 3rd-party widgets",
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

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickContainerPresetChip("+ Pinned") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Pinned",
                            sources = listOf(NotificationCardContainerSource.PINNED),
                            style = NotificationCardContainerStyle.GRID,
                            columns = 5,
                            maxItems = 10
                        )
                    )
                }
                QuickContainerPresetChip("+ Most Used & Recent") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Most Used & Recent",
                            sources = listOf(
                                NotificationCardContainerSource.MOST_USED,
                                NotificationCardContainerSource.RECENT_SEARCHES
                            ),
                            style = NotificationCardContainerStyle.CHIPS,
                            columns = 5,
                            maxItems = 10,
                            sourceMaxItems = mapOf(
                                NotificationCardContainerSource.MOST_USED to 6,
                                NotificationCardContainerSource.RECENT_SEARCHES to 4
                            )
                        )
                    )
                }
                QuickContainerPresetChip("+ Folders") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Folders",
                            sources = listOf(NotificationCardContainerSource.FOLDERS),
                            style = NotificationCardContainerStyle.HORIZONTAL_ROW,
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
                        showQuickFolderPicker = !showQuickFolderPicker
                    }
                }
                QuickContainerPresetChip("+ Pinned Strip") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Quick Dock",
                            sources = listOf(NotificationCardContainerSource.PINNED),
                            style = NotificationCardContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0,
                            showHeader = false
                        )
                    )
                }
                QuickContainerPresetChip("+ 3rd-Party Widget", highlighted = true) {
                    onDismiss()
                    onAddThirdPartyWidget()
                }
                QuickContainerPresetChip("+ Custom", highlighted = true, onClick = onCreateCustom)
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
                                            NotificationCardItemContainer(
                                                id = UUID.randomUUID().toString(),
                                                title = folder.name,
                                                sources = listOf(NotificationCardContainerSource.FOLDER_CONTENTS),
                                                style = NotificationCardContainerStyle.GRID,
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
                                    appsByKey = quickHubBridge.appsByKey,
                                    isLinked = false,
                                    size = 18.dp,
                                    iconShape = quickHubBridge.launcherState.settings.iconShape,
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(orderedTokens, key = { _, tok -> tok }) { idx, token ->
                    val canMoveUp = idx > 0
                    val canMoveDown = idx < orderedTokens.lastIndex
                    when {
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
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Weather & Calendar",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = if (pinWeatherCalendar) {
                                                "Built-in • Pinned at top • Tap to configure Weather & Calendar"
                                            } else {
                                                "Built-in • Tap to configure Weather, Calendar & Pin"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    Switch(
                                        checked = showWeatherCalendar,
                                        onCheckedChange = onToggleWeatherCalendar
                                    )
                                }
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
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Notifications",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                        val notifSub = buildList {
                                            add("Built-in")
                                            if (pinNotifications) add("Pinned")
                                            if (notificationIncludeCount > 0) add("Only $notificationIncludeCount app${if (notificationIncludeCount == 1) "" else "s"}")
                                            if (notificationExcludeCount > 0) add("$notificationExcludeCount excluded")
                                            if (size == 1) add("Tap for settings & app filters")
                                        }.joinToString(" • ")
                                        Text(
                                            text = notifSub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    Switch(
                                        checked = showNotifications,
                                        onCheckedChange = onToggleNotifications
                                    )
                                }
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

                        SmartHubSectionKeys.containerIdFrom(token) != null -> {
                            val cid = SmartHubSectionKeys.containerIdFrom(token)!!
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
                                            val sourceLabelOf: (NotificationCardContainerSource) -> String = { src ->
                                                if (src == NotificationCardContainerSource.FOLDER_CONTENTS && container.sourceFolderIds.isNotEmpty()) {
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
                                                NotificationCardContainerStyle.GRID -> "${container.columns} cols"
                                                NotificationCardContainerStyle.HORIZONTAL_ROW -> "Horizontal strip"
                                                NotificationCardContainerStyle.CHIPS -> buildString {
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
                                            val sortDesc = if (container.sortMode != NotificationCardContainerSortMode.SOURCE_ORDER) {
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
                                        Switch(
                                            checked = container.enabled,
                                            onCheckedChange = { onToggleContainer(container.id, it) }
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
                                        IconButton(
                                            onClick = { onDeleteContainer(container.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = "Delete container",
                                                tint = palette.danger,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SmartHubSectionKeys.widgetIdFrom(token) != null -> {
                            val wid = SmartHubSectionKeys.widgetIdFrom(token)!!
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
                                                if (hw.slots.size == 1) {
                                                    val s = hw.slots.first()
                                                    add("Widget container")
                                                    add("${SmartHubWidgetSlotConfig.formatWidthLabel(s.widthSpan)} • ${s.heightDp}dp")
                                                } else {
                                                    add("Widget container (${hw.slots.size} widgets)")
                                                }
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
                                        Switch(
                                            checked = hw.enabled,
                                            onCheckedChange = { onToggleHubWidget(hw.id, it) }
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
                                        IconButton(
                                            onClick = { onDeleteHubWidget(hw.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = "Delete widget",
                                                tint = palette.danger,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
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
                if (orderedTokens != defaultOrder) {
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

@Composable
private fun SmartHubWidgetEditorDialog(
    widget: SmartHubWidget,
    onDismiss: () -> Unit,
    onAddWidgetToContainer: () -> Unit,
    onOpenSlotSettings: (Int) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onSave: (SmartHubWidget) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var title by remember(widget.id) { mutableStateOf(widget.title) }
    var slots by remember(widget.id, widget.slots) { mutableStateOf(widget.slots) }
    var showHeader by remember(widget.id) { mutableStateOf(widget.showHeader) }
    var autoCollapse by remember(widget.id) { mutableStateOf(widget.autoCollapse && widget.showHeader) }
    var zeroPadding by remember(widget.id) { mutableStateOf(widget.removePadding == true) }
    var pinnedAtTop by remember(widget.id) { mutableStateOf(widget.pinnedAtTop) }
    var enabled by remember(widget.id) { mutableStateOf(widget.enabled) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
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
                    text = "Edit Widget Container",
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
                    .heightIn(max = 500.dp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Widgets in container (${slots.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    TextButton(onClick = onAddWidgetToContainer) {
                        Text("+ Add widget", color = palette.primary, fontWeight = FontWeight.SemiBold)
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
                            IconButton(
                                onClick = {
                                    slots = slots.filterNot { it.id == slot.id }
                                    onDeleteSlot(slot.id)
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Remove widget",
                                    tint = palette.danger,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        Text(
                            text = "Width in row (widgets pack side-by-side automatically)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SmartHubWidgetSlotConfig.WIDTH_OPTIONS.forEach { (span, lbl) ->
                                val isSel = SmartHubWidgetSlotConfig.sanitizeWidthSpan(slot.widthSpan) == span
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSel) 1.5.dp else 0.75.dp,
                                            color = if (isSel) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            slots = slots.map { s ->
                                                if (s.id == slot.id) s.copy(widthSpan = span) else s
                                            }
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSel) palette.onPrimaryContainer else palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        SettingSliderRow(
                            title = "Height",
                            subtitle = "",
                            value = slot.heightDp,
                            min = SmartHubWidgetSlotConfig.MIN_HEIGHT_DP,
                            max = SmartHubWidgetSlotConfig.MAX_HEIGHT_DP,
                            step = 10,
                            valueSuffix = "dp",
                            onValueChange = { nextH ->
                                slots = slots.map { s ->
                                    if (s.id == slot.id) s.copy(heightDp = nextH) else s
                                }
                            }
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
                                enabled = enabled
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
private fun QuickContainerPresetChip(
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
                width = 1.dp,
                color = if (highlighted) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) palette.onPrimaryContainer else palette.textPrimary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCardContainerEditorDialog(
    existing: NotificationCardItemContainer?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onSave: (NotificationCardItemContainer) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    var selectedSources by remember(existing) {
        mutableStateOf(
            existing?.sources?.takeIf { it.isNotEmpty() } ?: listOf(NotificationCardContainerSource.PINNED)
        )
    }
    var style by remember(existing) { mutableStateOf(existing?.style ?: NotificationCardContainerStyle.GRID) }
    var columns by remember(existing) {
        mutableIntStateOf(existing?.columns ?: NotificationCardContainerConfig.DEFAULT_COLUMNS)
    }
    var maxItems by remember(existing) {
        mutableIntStateOf(existing?.maxItems ?: NotificationCardContainerConfig.DEFAULT_MAX_ITEMS)
    }
    var showHeader by remember(existing) { mutableStateOf(existing?.showHeader ?: true) }
    var autoCollapse by remember(existing) { mutableStateOf((existing?.autoCollapse ?: false) && (existing?.showHeader ?: true)) }
    var pinnedAtTop by remember(existing) { mutableStateOf(existing?.pinnedAtTop ?: false) }
    var includeApps by remember(existing) { mutableStateOf(existing?.includeApps ?: true) }
    var includeShortcuts by remember(existing) { mutableStateOf(existing?.includeShortcuts ?: true) }
    var includeContacts by remember(existing) { mutableStateOf(existing?.includeContacts ?: true) }
    var includeFolders by remember(existing) { mutableStateOf(existing?.includeFolders ?: true) }
    var manualTokens by remember(existing) { mutableStateOf(existing?.manualItemTokens ?: emptyList()) }
    var sortMode by remember(existing) {
        mutableStateOf(existing?.sortMode ?: NotificationCardContainerSortMode.SOURCE_ORDER)
    }
    var customItemOrder by remember(existing) { mutableStateOf(existing?.customItemOrder ?: emptyList()) }
    var excludeShownAbove by remember(existing) { mutableStateOf(existing?.excludeShownAbove ?: false) }
    var excludedContainerIds by remember(existing) { mutableStateOf(existing?.excludedContainerIds ?: emptyList()) }
    var excludedSources by remember(existing) { mutableStateOf(existing?.excludedSources ?: emptyList()) }
    var excludeHomeApps by remember(existing) { mutableStateOf(existing?.excludeHomeApps ?: false) }
    var excludeFolderItems by remember(existing) { mutableStateOf(existing?.excludeFolderItems ?: false) }
    var excludedItemTokens by remember(existing) { mutableStateOf(existing?.excludedItemTokens ?: emptyList()) }
    var chipSizePercent by remember(existing) { mutableStateOf(existing?.chipSizePercent) }
    var chipColumns by remember(existing) {
        mutableIntStateOf(
            CompactChipConfig.sanitizeColumns(existing?.chipColumns ?: CompactChipConfig.DEFAULT_COLUMNS)
        )
    }
    var sourceMaxItems by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.sources.size >= 2 && existing.sourceMaxItems.isNotEmpty()) {
                existing.sourceMaxItems
            } else {
                emptyMap()
            }
        )
    }
    var selectedSourceFolderIds by remember(existing) {
        mutableStateOf(existing?.sourceFolderIds ?: emptyList())
    }
    var folderSourceSearch by remember { mutableStateOf("") }
    var showExcludedItemsPicker by remember { mutableStateOf(false) }
    var excludeItemSearch by remember { mutableStateOf("") }
    var manualSearch by remember { mutableStateOf("") }
    val notifiedAppKeys = LocalNotifiedAppKeys.current
    val otherContainers = remember(launcherState.notificationCardContainers, existing?.id) {
        launcherState.notificationCardContainers.filter { it.id != existing?.id }
    }

    val resolvedTitle = title.trim().ifEmpty {
        if (selectedSources == listOf(NotificationCardContainerSource.FOLDER_CONTENTS) && selectedSourceFolderIds.isNotEmpty()) {
            val names = selectedSourceFolderIds.mapNotNull { launcherState.folders[it]?.name }
            names.take(2).joinToString(" & ").ifEmpty { "Folder contents" }
        } else {
            selectedSources.joinToString(" & ") { it.label }.ifEmpty { "Quick Items" }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existing != null) "Edit Quick Container" else "New Quick Container",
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
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Container title") },
                    placeholder = { Text(resolvedTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Included sources (combine one or more)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationCardContainerSource.entries.forEach { src ->
                        val isSel = src in selectedSources
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    val nextSources = if (isSel) {
                                        if (selectedSources.size > 1) selectedSources - src else selectedSources
                                    } else {
                                        selectedSources + src
                                    }
                                    selectedSources = nextSources
                                    if (!isSel && src == NotificationCardContainerSource.FOLDER_CONTENTS && selectedSourceFolderIds.isEmpty()) {
                                        launcherState.folders.values
                                            .minByOrNull { it.name.lowercase() }
                                            ?.let { firstFolder -> selectedSourceFolderIds = listOf(firstFolder.id) }
                                    }
                                    if (sourceMaxItems.isNotEmpty()) {
                                        sourceMaxItems = NotificationCardContainerConfig.syncSourceSplitForSources(
                                            nextSources = nextSources,
                                            current = sourceMaxItems,
                                            totalMax = maxItems
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = src.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                    }
                }

                if (selectedSources.size >= 2 && sortMode == NotificationCardContainerSortMode.SOURCE_ORDER) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Source order",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        selectedSources.forEachIndexed { idx, src ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${src.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = selectedSources.toMutableList()
                                            mut.add(idx - 1, mut.removeAt(idx))
                                            selectedSources = mut
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move source up",
                                        tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < selectedSources.lastIndex) {
                                            val mut = selectedSources.toMutableList()
                                            mut.add(idx + 1, mut.removeAt(idx))
                                            selectedSources = mut
                                        }
                                    },
                                    enabled = idx < selectedSources.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move source down",
                                        tint = if (idx < selectedSources.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (NotificationCardContainerSource.FOLDER_CONTENTS in selectedSources) {
                    val userFoldersSorted = remember(launcherState.folders) {
                        launcherState.folders.values.sortedBy { it.name.lowercase() }
                    }
                    val filteredFolders = remember(userFoldersSorted, folderSourceSearch) {
                        val q = folderSourceSearch.trim()
                        if (q.isEmpty()) userFoldersSorted
                        else userFoldersSorted.filter { it.name.contains(q, ignoreCase = true) }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Select folder(s) (${selectedSourceFolderIds.size} selected)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (selectedSourceFolderIds.isNotEmpty()) {
                                TextButton(onClick = { selectedSourceFolderIds = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (userFoldersSorted.isEmpty()) {
                            Text(
                                text = "No folders created yet. Create a folder in the App Drawer or Home Screen first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            if (selectedSourceFolderIds.size >= 2) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 120.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.cardSurfaceElevated)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    selectedSourceFolderIds.forEachIndexed { idx, fid ->
                                        val f = launcherState.folders[fid]
                                        val fname = f?.name ?: fid
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${idx + 1}.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.primary,
                                                modifier = Modifier.width(22.dp)
                                            )
                                            if (f != null) {
                                                FolderPreviewIcon(
                                                    folder = f,
                                                    appsByKey = appsByKey,
                                                    isLinked = false,
                                                    size = 20.dp,
                                                    iconShape = launcherState.settings.iconShape,
                                                    showNotificationBadge = false
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text(
                                                text = fname,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        val mut = selectedSourceFolderIds.toMutableList()
                                                        mut.add(idx - 1, mut.removeAt(idx))
                                                        selectedSourceFolderIds = mut
                                                    }
                                                },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (idx < selectedSourceFolderIds.lastIndex) {
                                                        val mut = selectedSourceFolderIds.toMutableList()
                                                        mut.add(idx + 1, mut.removeAt(idx))
                                                        selectedSourceFolderIds = mut
                                                    }
                                                },
                                                enabled = idx < selectedSourceFolderIds.lastIndex,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = if (idx < selectedSourceFolderIds.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedSourceFolderIds = selectedSourceFolderIds - fid },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_close),
                                                    contentDescription = "Remove",
                                                    tint = palette.textMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (userFoldersSorted.size > 6) {
                                OutlinedTextField(
                                    value = folderSourceSearch,
                                    onValueChange = { folderSourceSearch = it },
                                    placeholder = { Text("Search folders…") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                filteredFolders.forEach { folder ->
                                    val isChecked = folder.id in selectedSourceFolderIds
                                    val count = folder.appKeys.size +
                                        folder.shortcutIds.size +
                                        folder.contactLookupKeys.size +
                                        folder.childFolderIds.size
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSourceFolderIds = if (isChecked) {
                                                    selectedSourceFolderIds - folder.id
                                                } else {
                                                    (selectedSourceFolderIds + folder.id).distinct()
                                                }
                                            }
                                            .padding(vertical = 3.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedSourceFolderIds = if (checked) {
                                                    (selectedSourceFolderIds + folder.id).distinct()
                                                } else {
                                                    selectedSourceFolderIds - folder.id
                                                }
                                            }
                                        )
                                        FolderPreviewIcon(
                                            folder = folder,
                                            appsByKey = appsByKey,
                                            isLinked = false,
                                            size = 22.dp,
                                            iconShape = launcherState.settings.iconShape,
                                            showNotificationBadge = false
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$count item${if (count == 1) "" else "s"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (NotificationCardContainerSource.MANUAL in selectedSources) {
                    val manualCandidates = remember(launcherState, allApps) {
                        buildList<Triple<String, String, String>> {
                            launcherState.folders.values
                                .sortedBy { it.name.lowercase() }
                                .forEach { add(Triple("folder:${it.id}", it.name, "Folder")) }
                            launcherState.pinnedShortcuts.values
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("shortcut:${it.id}", it.label, "Shortcut")) }
                            launcherState.cachedContacts.values
                                .sortedBy { it.displayName.lowercase() }
                                .forEach { add(Triple("contact:${it.lookupKey}", it.displayName, "Contact")) }
                            allApps
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("app:${it.key}", it.label, "App")) }
                        }
                    }
                    val filteredCandidates = remember(manualCandidates, manualSearch) {
                        val q = manualSearch.trim()
                        if (q.isEmpty()) manualCandidates
                        else manualCandidates.mapNotNull { cand ->
                            val pkg = if (cand.first.startsWith("app:")) cand.first.removePrefix("app:").substringBefore('/') else ""
                            val rank = AppSearchMatcher.labelOrPackageMatchRank(cand.second, pkg, q)
                            if (rank >= 0) cand to rank else null
                        }.sortedWith(compareBy<Pair<Triple<String, String, String>, Int>> { it.second }.thenBy { it.first.second.lowercase() })
                            .map { it.first }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manual picks (${manualTokens.size} selected)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (manualTokens.isNotEmpty()) {
                                TextButton(onClick = { manualTokens = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (manualTokens.isNotEmpty()) {
                            val labelByToken = remember(manualCandidates) {
                                manualCandidates.associate { it.first to it.second }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.cardSurfaceElevated)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                manualTokens.forEachIndexed { idx, tok ->
                                    val lbl = labelByToken[tok] ?: tok.substringAfter(':')
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        ContainerTokenSmallIcon(
                                            token = tok,
                                            launcherState = launcherState,
                                            appsByKey = appsByKey,
                                            appIconByPackage = appIconByPackage,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos
                                        )
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val mut = manualTokens.toMutableList()
                                                    mut.add(idx - 1, mut.removeAt(idx))
                                                    manualTokens = mut
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < manualTokens.lastIndex) {
                                                    val mut = manualTokens.toMutableList()
                                                    mut.add(idx + 1, mut.removeAt(idx))
                                                    manualTokens = mut
                                                }
                                            },
                                            enabled = idx < manualTokens.lastIndex,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = if (idx < manualTokens.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { manualTokens = manualTokens - tok },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_close),
                                                contentDescription = "Remove",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = manualSearch,
                            onValueChange = { manualSearch = it },
                            placeholder = { Text("Search apps, folders, shortcuts, contacts…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredCandidates.take(80).forEach { (tok, lbl, kind) ->
                                val isChecked = tok in manualTokens
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            manualTokens = if (isChecked) manualTokens - tok else manualTokens + tok
                                        }
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            manualTokens = if (it) (manualTokens + tok).distinct() else manualTokens - tok
                                        }
                                    )
                                    val iconShape = launcherState.settings.iconShape
                                    when {
                                        tok.startsWith("app:") -> appsByKey[tok.removePrefix("app:")]?.let { app ->
                                            AppIconImage(app = app, size = 22.dp, iconShape = iconShape)
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("shortcut:") -> launcherState.pinnedShortcuts[tok.removePrefix("shortcut:")]?.let { sc ->
                                            PinnedShortcutIcon(
                                                shortcut = sc,
                                                icon = shortcutIcons[sc.id],
                                                parentAppIcon = appIconByPackage[sc.packageName],
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("contact:") -> launcherState.cachedContacts[tok.removePrefix("contact:")]?.let { c ->
                                            ContactAvatarIcon(
                                                displayName = c.displayName,
                                                photo = cachedContactPhotos[c.lookupKey],
                                                size = 22.dp,
                                                iconShape = iconShape,
                                                showBadge = false
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("folder:") -> launcherState.folders[tok.removePrefix("folder:")]?.let { f ->
                                            FolderPreviewIcon(
                                                folder = f,
                                                appsByKey = appsByKey,
                                                isLinked = false,
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                    }
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = kind,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Include item types",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Text(
                    text = "Choose which item types can appear in this container (applies to Recently Used, Most Used, Folder contents, etc.)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Apps",
                        iconRes = R.drawable.ic_apps,
                        selected = includeApps,
                        onClick = { includeApps = !includeApps },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Shortcuts",
                        iconRes = R.drawable.ic_shortcut,
                        selected = includeShortcuts,
                        onClick = { includeShortcuts = !includeShortcuts },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Contacts",
                        iconRes = R.drawable.ic_person,
                        selected = includeContacts,
                        onClick = { includeContacts = !includeContacts },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Folders",
                        iconRes = R.drawable.ic_folder,
                        selected = includeFolders,
                        onClick = { includeFolders = !includeFolders },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!includeApps && !includeShortcuts && !includeContacts && !includeFolders) {
                    Text(
                        text = "Select at least one item type to show items in this container.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger
                    )
                }

                Text(
                    text = "Item sort order",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationCardContainerSortMode.entries.forEach { mode ->
                        val isSel = mode == sortMode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { sortMode = mode }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                    }
                }

                if (sortMode == NotificationCardContainerSortMode.CUSTOM) {
                    val previewBridge = remember(
                        launcherState,
                        allApps,
                        appsByKey,
                        appIconByPackage,
                        shortcutIcons,
                        cachedContactPhotos,
                        notifiedAppKeys
                    ) {
                        NotificationCardQuickHubBridge(
                            launcherState = launcherState,
                            allApps = allApps,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos,
                            notifiedAppKeys = notifiedAppKeys
                        )
                    }
                    val customPreviewItems = remember(
                        selectedSources,
                        selectedSourceFolderIds,
                        manualTokens,
                        customItemOrder,
                        maxItems,
                        excludedSources,
                        excludeHomeApps,
                        excludeFolderItems,
                        excludedItemTokens,
                        includeApps,
                        includeShortcuts,
                        includeContacts,
                        includeFolders,
                        previewBridge
                    ) {
                        resolveQuickHubItems(
                            container = NotificationCardItemContainer(
                                id = existing?.id ?: "preview",
                                title = resolvedTitle,
                                sources = selectedSources,
                                maxItems = maxItems,
                                manualItemTokens = manualTokens,
                                sortMode = NotificationCardContainerSortMode.CUSTOM,
                                customItemOrder = customItemOrder,
                                excludedSources = excludedSources,
                                excludeHomeApps = excludeHomeApps,
                                excludeFolderItems = excludeFolderItems,
                                excludedItemTokens = excludedItemTokens,
                                sourceFolderIds = selectedSourceFolderIds,
                                includeApps = includeApps,
                                includeShortcuts = includeShortcuts,
                                includeContacts = includeContacts,
                                includeFolders = includeFolders
                            ),
                            bridge = previewBridge,
                            applyMaxLimit = false
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Custom order (${customPreviewItems.size} items)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (customPreviewItems.size >= 2) {
                                TextButton(
                                    onClick = {
                                        customItemOrder = customPreviewItems
                                            .sortedBy { it.label.lowercase() }
                                            .map { it.uniqueKey }
                                    }
                                ) {
                                    Text("Sort A–Z", color = palette.primary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (customPreviewItems.isEmpty()) {
                            Text(
                                text = "No items currently available from the selected sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                customPreviewItems.forEachIndexed { idx, tile ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary,
                                            modifier = Modifier.width(24.dp)
                                        )
                                        ContainerTokenSmallIcon(
                                            token = tile.uniqueKey,
                                            launcherState = launcherState,
                                            appsByKey = appsByKey,
                                            appIconByPackage = appIconByPackage,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos
                                        )
                                        Text(
                                            text = tile.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val orderedKeys = customPreviewItems.map { it.uniqueKey }.toMutableList()
                                                    orderedKeys.add(idx - 1, orderedKeys.removeAt(idx))
                                                    customItemOrder = orderedKeys
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < customPreviewItems.lastIndex) {
                                                    val orderedKeys = customPreviewItems.map { it.uniqueKey }.toMutableList()
                                                    orderedKeys.add(idx + 1, orderedKeys.removeAt(idx))
                                                    customItemOrder = orderedKeys
                                                }
                                            },
                                            enabled = idx < customPreviewItems.lastIndex,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = if (idx < customPreviewItems.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Exclusions & deduplication",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingToggleRow(
                        title = "Hide items already shown above",
                        subtitle = "Skip items displayed in containers above this one and backfill with next items",
                        checked = excludeShownAbove,
                        onCheckedChange = { excludeShownAbove = it }
                    )

                    SettingToggleRow(
                        title = "Hide Home screen apps",
                        subtitle = "Exclude apps already placed on Home pages or Home folders",
                        checked = excludeHomeApps,
                        onCheckedChange = { excludeHomeApps = it }
                    )

                    SettingToggleRow(
                        title = "Hide items inside folders",
                        subtitle = "Exclude apps, shortcuts, contacts & nested folders already inside a folder",
                        checked = excludeFolderItems,
                        onCheckedChange = { excludeFolderItems = it }
                    )

                    if (otherContainers.isNotEmpty()) {
                        Text(
                            text = "Exclude specific containers",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            otherContainers.forEach { other ->
                                val isEx = other.id in excludedContainerIds
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isEx) 1.5.dp else 1.dp,
                                            color = if (isEx) palette.danger else palette.borderSubtle,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable {
                                            excludedContainerIds = if (isEx) {
                                                excludedContainerIds - other.id
                                            } else {
                                                excludedContainerIds + other.id
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isEx) "✕ ${other.title}" else other.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isEx) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isEx) Color.White else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val excludableSources = remember(selectedSources) {
                        NotificationCardContainerSource.entries.filter {
                            it != NotificationCardContainerSource.MANUAL &&
                                it != NotificationCardContainerSource.FOLDER_CONTENTS &&
                                it !in selectedSources
                        }
                    }
                    if (excludableSources.isNotEmpty()) {
                        Text(
                            text = "Exclude sources",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            excludableSources.forEach { src ->
                                val isEx = src in excludedSources
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isEx) 1.5.dp else 1.dp,
                                            color = if (isEx) palette.danger else palette.borderSubtle,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable {
                                            excludedSources = if (isEx) excludedSources - src else excludedSources + src
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isEx) "✕ ${src.label}" else src.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isEx) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isEx) Color.White else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showExcludedItemsPicker = !showExcludedItemsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (excludedItemTokens.isNotEmpty()) {
                                "Hide specific items (${excludedItemTokens.size} hidden)"
                            } else {
                                "Hide specific items…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                        Icon(
                            painter = painterResource(if (showExcludedItemsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showExcludedItemsPicker) {
                        val excludeCandidates = remember(launcherState, allApps) {
                            buildList<Triple<String, String, String>> {
                                launcherState.folders.values
                                    .sortedBy { it.name.lowercase() }
                                    .forEach { add(Triple("folder:${it.id}", it.name, "Folder")) }
                                launcherState.pinnedShortcuts.values
                                    .sortedBy { it.label.lowercase() }
                                    .forEach { add(Triple("shortcut:${it.id}", it.label, "Shortcut")) }
                                launcherState.cachedContacts.values
                                    .sortedBy { it.displayName.lowercase() }
                                    .forEach { add(Triple("contact:${it.lookupKey}", it.displayName, "Contact")) }
                                allApps
                                    .sortedBy { it.label.lowercase() }
                                    .forEach { add(Triple("app:${it.key}", it.label, "App")) }
                            }
                        }
                        val filteredExcludeCandidates = remember(excludeCandidates, excludeItemSearch, excludedItemTokens) {
                            val q = excludeItemSearch.trim()
                            val baseList = if (q.isEmpty()) {
                                excludeCandidates.sortedByDescending { it.first in excludedItemTokens }
                            } else {
                                excludeCandidates.mapNotNull { cand ->
                                    val pkg = if (cand.first.startsWith("app:")) cand.first.removePrefix("app:").substringBefore('/') else ""
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(cand.second, pkg, q)
                                    if (rank >= 0) cand to rank else null
                                }.sortedWith(
                                    compareBy<Pair<Triple<String, String, String>, Int>> { it.second }
                                        .thenBy { it.first.second.lowercase() }
                                ).map { it.first }
                            }
                            baseList
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = excludeItemSearch,
                                onValueChange = { excludeItemSearch = it },
                                placeholder = { Text("Search items to hide…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (excludedItemTokens.isNotEmpty()) {
                                TextButton(onClick = { excludedItemTokens = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 160.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredExcludeCandidates.take(60).forEach { (tok, lbl, kind) ->
                                val isHidden = tok in excludedItemTokens
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            excludedItemTokens = if (isHidden) {
                                                excludedItemTokens - tok
                                            } else {
                                                (excludedItemTokens + tok).distinct()
                                            }
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isHidden,
                                        onCheckedChange = { checked ->
                                            excludedItemTokens = if (checked) {
                                                (excludedItemTokens + tok).distinct()
                                            } else {
                                                excludedItemTokens - tok
                                            }
                                        }
                                    )
                                    ContainerTokenSmallIcon(
                                        token = tok,
                                        launcherState = launcherState,
                                        appsByKey = appsByKey,
                                        appIconByPackage = appIconByPackage,
                                        shortcutIcons = shortcutIcons,
                                        cachedContactPhotos = cachedContactPhotos
                                    )
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = kind,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Layout style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationCardContainerStyle.entries.forEach { option ->
                        val isSel = option == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { style = option }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textPrimary
                            )
                        }
                    }
                }

                if (style == NotificationCardContainerStyle.GRID) {
                    GridStepperRow(
                        title = "Grid columns",
                        value = columns,
                        min = NotificationCardContainerConfig.MIN_COLUMNS,
                        max = NotificationCardContainerConfig.MAX_COLUMNS,
                        onChange = { columns = it }
                    )
                }

                if (style == NotificationCardContainerStyle.CHIPS) {
                    GridStepperRow(
                        title = if (chipColumns == CompactChipConfig.AUTO_COLUMNS) "Chip columns (Auto)" else "Chip columns",
                        value = chipColumns,
                        min = CompactChipConfig.AUTO_COLUMNS,
                        max = CompactChipConfig.MAX_COLUMNS,
                        step = 1,
                        onChange = { chipColumns = it }
                    )
                    val globalChipSize = launcherState.settings.compactChipSizePercent
                    val effectiveChipSize = chipSizePercent ?: globalChipSize
                    SettingSliderRow(
                        title = "Compact chip size",
                        subtitle = if (chipSizePercent == null) {
                            "Using global chip size ($globalChipSize%)"
                        } else {
                            "Custom override for this container (global is $globalChipSize%)"
                        },
                        value = effectiveChipSize,
                        min = CompactChipConfig.MIN_SIZE_PERCENT,
                        max = CompactChipConfig.MAX_SIZE_PERCENT,
                        step = CompactChipConfig.SIZE_STEP_PERCENT,
                        valueSuffix = "%",
                        onValueChange = { chipSizePercent = it }
                    )
                    if (chipSizePercent != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { chipSizePercent = null }) {
                                Text(
                                    text = "Use global ($globalChipSize%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }

                GridStepperRow(
                    title = if (maxItems == 0) "Max items (All)" else "Max items",
                    value = maxItems,
                    min = NotificationCardContainerConfig.MIN_MAX_ITEMS,
                    max = NotificationCardContainerConfig.MAX_MAX_ITEMS,
                    step = 1,
                    onChange = { newMax ->
                        maxItems = newMax
                        if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                            if (newMax > 0) {
                                sourceMaxItems = NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                    sources = selectedSources,
                                    current = sourceMaxItems,
                                    newTotal = newMax
                                )
                            }
                        }
                    }
                )

                if (selectedSources.size >= 2) {
                    val splitEnabled = sourceMaxItems.isNotEmpty()
                    SettingToggleRow(
                        title = "Split items per source",
                        subtitle = if (maxItems > 0) {
                            "Balance slots per source totaling $maxItems (shortfalls auto-fill from other sources)"
                        } else {
                            "Set an optional max cap for each source individually (0 = All)"
                        },
                        checked = splitEnabled,
                        onCheckedChange = { enable ->
                            sourceMaxItems = if (enable) {
                                NotificationCardContainerConfig.buildBalancedSourceSplit(selectedSources, maxItems)
                            } else {
                                emptyMap()
                            }
                        }
                    )

                    if (splitEnabled) {
                        val effectiveSplit = if (maxItems > 0) {
                            val sum = selectedSources.sumOf { (sourceMaxItems[it] ?: 0).coerceAtLeast(0) }
                            if (sum == maxItems) {
                                sourceMaxItems
                            } else {
                                NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                    sources = selectedSources,
                                    current = sourceMaxItems,
                                    newTotal = maxItems
                                )
                            }
                        } else {
                            sourceMaxItems
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (maxItems > 0) {
                                        "Per-source quota (total = $maxItems)"
                                    } else {
                                        "Per-source limits (0 = All)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                                if (maxItems > 0) {
                                    TextButton(
                                        onClick = {
                                            sourceMaxItems = NotificationCardContainerConfig.buildBalancedSourceSplit(
                                                selectedSources,
                                                maxItems
                                            )
                                        }
                                    ) {
                                        Text(
                                            text = "Balance",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                }
                            }
                            selectedSources.forEach { src ->
                                val qVal = effectiveSplit[src] ?: 0
                                val qMax = if (maxItems > 0) maxItems else NotificationCardContainerConfig.MAX_MAX_ITEMS
                                GridStepperRow(
                                    title = if (maxItems == 0 && qVal == 0) "${src.label} (All)" else src.label,
                                    value = qVal,
                                    min = 0,
                                    max = qMax,
                                    step = 1,
                                    onChange = { nextVal ->
                                        sourceMaxItems = NotificationCardContainerConfig.adjustLinkedSourceQuota(
                                            sources = selectedSources,
                                            current = effectiveSplit,
                                            changedSource = src,
                                            requestedValue = nextVal,
                                            totalMax = maxItems
                                        )
                                    }
                                )
                            }
                            if (maxItems > 0) {
                                Text(
                                    text = "Adjusting one source automatically rebalances the others. If a source has fewer unique items available, other sources backfill the leftover slots.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                SettingToggleRow(
                    title = "Show container header",
                    subtitle = "Show collapsible title bar with item count above this container",
                    checked = showHeader,
                    onCheckedChange = {
                        showHeader = it
                        if (!it) autoCollapse = false
                    }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep this container fixed at the top of Smart Hub while scrolling other sections",
                    checked = pinnedAtTop,
                    onCheckedChange = { pinnedAtTop = it }
                )

                SettingToggleRow(
                    title = "Auto-collapse container",
                    subtitle = "Start collapsed and automatically collapse after launching an item or returning Home",
                    checked = autoCollapse,
                    onCheckedChange = {
                        autoCollapse = it
                        if (it) showHeader = true
                    }
                )

                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display this container inside Smart Hub",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        onSave(
                            NotificationCardItemContainer(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                title = resolvedTitle,
                                enabled = enabled,
                                sources = selectedSources,
                                style = style,
                                columns = columns,
                                maxItems = maxItems,
                                showHeader = showHeader,
                                manualItemTokens = manualTokens,
                                sortMode = sortMode,
                                customItemOrder = customItemOrder,
                                excludeShownAbove = excludeShownAbove,
                                excludedContainerIds = excludedContainerIds.filter { it != existing?.id },
                                excludedSources = excludedSources.filter { it !in selectedSources },
                                excludeHomeApps = excludeHomeApps,
                                excludeFolderItems = excludeFolderItems,
                                excludedItemTokens = excludedItemTokens,
                                chipSizePercent = if (style == NotificationCardContainerStyle.CHIPS) chipSizePercent else null,
                                chipColumns = if (style == NotificationCardContainerStyle.CHIPS) {
                                    CompactChipConfig.sanitizeColumns(chipColumns)
                                } else {
                                    CompactChipConfig.DEFAULT_COLUMNS
                                },
                                sourceMaxItems = if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                    if (maxItems > 0) {
                                        NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                            sources = selectedSources,
                                            current = sourceMaxItems,
                                            newTotal = maxItems
                                        )
                                    } else {
                                        LinkedHashMap<NotificationCardContainerSource, Int>().apply {
                                            selectedSources.forEach { src ->
                                                put(
                                                    src,
                                                    (sourceMaxItems[src] ?: 0).coerceIn(
                                                        0,
                                                        NotificationCardContainerConfig.MAX_MAX_ITEMS
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    emptyMap()
                                },
                                sourceFolderIds = if (NotificationCardContainerSource.FOLDER_CONTENTS in selectedSources) {
                                    selectedSourceFolderIds.distinct()
                                } else {
                                    emptyList()
                                },
                                autoCollapse = autoCollapse && showHeader,
                                pinnedAtTop = pinnedAtTop,
                                includeApps = includeApps,
                                includeShortcuts = includeShortcuts,
                                includeContacts = includeContacts,
                                includeFolders = includeFolders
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
fun NotificationCardHubConfigDialog(
    card: HomeItem.NotificationCard,
    allContainers: List<NotificationCardItemContainer>,
    allHubWidgets: List<SmartHubWidget> = emptyList(),
    globalShowNotifications: Boolean,
    globalShowWeatherCalendar: Boolean,
    globalPinWeatherCalendar: Boolean,
    globalSearchPosition: NotificationCardSearchPosition,
    onDismiss: () -> Unit,
    onManageGlobalContainers: () -> Unit,
    onSave: (
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?,
        enabledHubWidgetIdsOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var pinWcOv by remember(card.id) { mutableStateOf(card.pinWeatherCalendarOverride) }
    var searchPosOv by remember(card.id) { mutableStateOf(card.searchPositionOverride) }
    var useCustomContainers by remember(card.id) { mutableStateOf(card.enabledContainerIdsOverride != null) }
    var selectedContainerIds by remember(card.id) {
        mutableStateOf(
            card.enabledContainerIdsOverride ?: allContainers.filter { it.enabled }.map { it.id }
        )
    }
    var useCustomWidgets by remember(card.id) { mutableStateOf(card.enabledHubWidgetIdsOverride != null) }
    var selectedHubWidgetIds by remember(card.id) {
        mutableStateOf(
            card.enabledHubWidgetIdsOverride ?: allHubWidgets.filter { it.enabled }.map { it.id }
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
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
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Customize This Smart Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Override sections, containers & widgets for this Smart Hub instance only",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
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
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTriStateRow(
                    title = "Notifications section",
                    globalLabel = if (globalShowNotifications) "Global (On)" else "Global (Off)",
                    value = showNotifOv,
                    onChange = { showNotifOv = it }
                )

                HubTriStateRow(
                    title = "Weather & Calendar card",
                    globalLabel = if (globalShowWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = showWcOv,
                    onChange = { showWcOv = it }
                )

                HubTriStateRow(
                    title = "Pin Weather & Calendar at top",
                    globalLabel = if (globalPinWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = pinWcOv,
                    onChange = { pinWcOv = it }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Floating Search button",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    val posOptions: List<Pair<NotificationCardSearchPosition?, String>> = listOf(
                        null to "Global (${globalSearchPosition.label})",
                        NotificationCardSearchPosition.OFF to "Off",
                        NotificationCardSearchPosition.BOTTOM_LEFT to "Left",
                        NotificationCardSearchPosition.BOTTOM_CENTER to "Center",
                        NotificationCardSearchPosition.BOTTOM_RIGHT to "Right"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        posOptions.forEach { (opt, lbl) ->
                            val sel = searchPosOv == opt
                            Box(
                                modifier = Modifier
                                    .weight(if (opt == null) 1.5f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (sel) 1.5.dp else 1.dp,
                                        color = if (sel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { searchPosOv = opt }
                                    .padding(vertical = 7.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (opt == null) "Global" else lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Custom Quick Item Containers",
                    subtitle = if (useCustomContainers) {
                        "Choose exactly which containers appear in this widget"
                    } else {
                        "Showing all globally enabled containers (${allContainers.count { it.enabled }})"
                    },
                    checked = useCustomContainers,
                    onCheckedChange = { useCustomContainers = it }
                )

                if (useCustomContainers) {
                    if (allContainers.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No containers created yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onManageGlobalContainers()
                                }
                            ) {
                                Text("Create containers", color = palette.primary)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allContainers.forEach { container ->
                                val isSel = container.id in selectedContainerIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedContainerIds = if (isSel) {
                                                selectedContainerIds - container.id
                                            } else {
                                                selectedContainerIds + container.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedContainerIds = if (checked) {
                                                (selectedContainerIds + container.id).distinct()
                                            } else {
                                                selectedContainerIds - container.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = container.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = container.sources.joinToString(" + ") { it.label } + " • " + container.style.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (allHubWidgets.isNotEmpty()) {
                    HorizontalDivider(color = palette.divider)
                    SettingToggleRow(
                        title = "Custom 3rd-Party Widgets",
                        subtitle = if (useCustomWidgets) {
                            "Choose which 3rd-party widgets appear in this Smart Hub"
                        } else {
                            "Showing all globally enabled widgets (${allHubWidgets.count { it.enabled }})"
                        },
                        checked = useCustomWidgets,
                        onCheckedChange = { useCustomWidgets = it }
                    )
                    if (useCustomWidgets) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allHubWidgets.forEach { hw ->
                                val isSel = hw.id in selectedHubWidgetIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedHubWidgetIds = if (isSel) {
                                                selectedHubWidgetIds - hw.id
                                            } else {
                                                selectedHubWidgetIds + hw.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedHubWidgetIds = if (checked) {
                                                (selectedHubWidgetIds + hw.id).distinct()
                                            } else {
                                                selectedHubWidgetIds - hw.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hw.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = if (hw.slots.size == 1) "Widget container • ${hw.slots.first().heightDp}dp" else "Widget container • ${hw.slots.size} widgets",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        showNotifOv = null
                        showWcOv = null
                        pinWcOv = null
                        searchPosOv = null
                        useCustomContainers = false
                        selectedContainerIds = allContainers.filter { it.enabled }.map { it.id }
                        useCustomWidgets = false
                        selectedHubWidgetIds = allHubWidgets.filter { it.enabled }.map { it.id }
                    }
                ) {
                    Text("Reset to global", color = palette.textSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                showNotifOv,
                                showWcOv,
                                pinWcOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null,
                                if (useCustomWidgets) selectedHubWidgetIds else null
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
}

@Composable
private fun HubTriStateRow(
    title: String,
    globalLabel: String,
    value: Boolean?,
    onChange: (Boolean?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val options: List<Pair<Boolean?, String>> = listOf(
                null to globalLabel,
                true to "Show",
                false to "Hide"
            )
            options.forEach { (opt, lbl) ->
                val sel = value == opt
                Box(
                    modifier = Modifier
                        .weight(if (opt == null) 1.4f else 1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                        .border(
                            width = if (sel) 1.5.dp else 1.dp,
                            color = if (sel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onChange(opt) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ContainerTokenSmallIcon(
    token: String,
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>
) {
    val iconShape = launcherState.settings.iconShape
    when {
        token.startsWith("app:") -> appsByKey[token.removePrefix("app:")]?.let { app ->
            AppIconImage(app = app, size = 20.dp, iconShape = iconShape)
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("shortcut:") -> launcherState.pinnedShortcuts[token.removePrefix("shortcut:")]?.let { sc ->
            PinnedShortcutIcon(
                shortcut = sc,
                icon = shortcutIcons[sc.id],
                parentAppIcon = appIconByPackage[sc.packageName],
                size = 20.dp,
                iconShape = iconShape
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("contact:") -> launcherState.cachedContacts[token.removePrefix("contact:")]?.let { c ->
            ContactAvatarIcon(
                displayName = c.displayName,
                photo = cachedContactPhotos[c.lookupKey],
                size = 20.dp,
                iconShape = iconShape,
                showBadge = false
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("folder:") -> launcherState.folders[token.removePrefix("folder:")]?.let { f ->
            FolderPreviewIcon(
                folder = f,
                appsByKey = appsByKey,
                isLinked = false,
                size = 20.dp,
                iconShape = iconShape
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

@Composable
fun SmartHubWeatherCalendarSettingsDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit,
    onConfigureWeatherClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.85f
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
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Weather & Calendar Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Configure Weather, Calendar & Pin for Smart Hub",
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
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display Weather & Calendar container inside Smart Hub",
                    checked = settings.showWeatherCalendarCard,
                    onCheckedChange = { stateHolder.setShowWeatherCalendarCard(it) }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep Weather & Calendar fixed at the top while scrolling other Smart Hub sections",
                    checked = settings.pinWeatherCalendarInNotificationCard,
                    onCheckedChange = { stateHolder.setPinWeatherCalendarInNotificationCard(it) }
                )

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Show weather (Google Weather API)",
                    subtitle = "Display live temperature, feels-like & rain chance",
                    checked = settings.showWeatherInNotificationCard,
                    onCheckedChange = { stateHolder.setShowWeatherInNotificationCard(it) }
                )

                if (settings.showWeatherInNotificationCard) {
                    val weatherConfigLabel = buildString {
                        append("Google Weather API & location (")
                        append(if (settings.weatherApiKey.isNotBlank()) "Key set" else "Set API key")
                        if (settings.weatherManualLocation.isNotBlank()) {
                            append(" • ${settings.weatherManualLocation}")
                        }
                        append(" • ${WeatherConfig.formatIntervalLabel(settings.weatherUpdateIntervalMinutes)}")
                        append(if (settings.weatherUseFahrenheit) " • °F)" else " • °C)")
                    }
                    ActionMenuRow(
                        iconRes = R.drawable.ic_weather,
                        label = weatherConfigLabel,
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onConfigureWeatherClick()
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Show upcoming calendar events",
                    subtitle = "Display your next upcoming calendar events inside the container",
                    checked = settings.showCalendarInNotificationCard,
                    onCheckedChange = { stateHolder.setShowCalendarInNotificationCard(it) }
                )

                if (settings.showCalendarInNotificationCard) {
                    GridStepperRow(
                        title = "Upcoming events shown",
                        value = settings.calendarEventCount,
                        min = CalendarWidgetConfig.MIN_EVENT_COUNT,
                        max = CalendarWidgetConfig.MAX_EVENT_COUNT,
                        onChange = { stateHolder.setCalendarEventCount(it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SmartHubNotificationsSettingsDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val notificationRuleCount = launcherState.notificationRules.count { it.enabled }
    var showIncludeAppsPicker by remember { mutableStateOf(false) }
    var includeAppSearch by remember { mutableStateOf("") }
    var showExcludeAppsPicker by remember { mutableStateOf(false) }
    var excludeAppSearch by remember { mutableStateOf("") }
    var showNotificationPreviewStudio by remember { mutableStateOf(false) }

    val uniqueApps = remember(allApps) {
        allApps
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.90f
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
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notifications Container Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "App filters, swipe actions, layout, preview, history & rules",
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
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display live notifications inside Smart Hub",
                    checked = settings.showNotificationsInNotificationCard,
                    onCheckedChange = { stateHolder.setShowNotificationsInNotificationCard(it) }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep the Notifications header pinned at the top of Smart Hub",
                    checked = settings.pinNotificationsInSmartHub,
                    onCheckedChange = { stateHolder.setPinNotificationsInSmartHub(it) }
                )

                HorizontalDivider(color = palette.divider)

                Text(
                    text = "App filter (Include / Exclude apps)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Include apps picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showIncludeAppsPicker = !showIncludeAppsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.notificationIncludePackages.isNotEmpty()) {
                                    "Include apps (only ${settings.notificationIncludePackages.size} selected)"
                                } else {
                                    "Include apps (All apps)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "When selected, only notifications from these apps appear in this container",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(
                            painter = painterResource(if (showIncludeAppsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showIncludeAppsPicker) {
                        val includeSet = settings.notificationIncludePackages.toSet()
                        val filteredIncludeApps = remember(uniqueApps, includeAppSearch, includeSet) {
                            val q = includeAppSearch.trim()
                            if (q.isEmpty()) {
                                uniqueApps.sortedByDescending { it.packageName in includeSet }
                            } else {
                                uniqueApps.mapNotNull { app ->
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                    if (rank >= 0) app to rank else null
                                }.sortedWith(
                                    compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                ).map { it.first }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = includeAppSearch,
                                onValueChange = { includeAppSearch = it },
                                placeholder = { Text("Search apps to include…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.notificationIncludePackages.isNotEmpty()) {
                                TextButton(onClick = { stateHolder.setNotificationIncludePackages(emptyList()) }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredIncludeApps.take(80).forEach { app ->
                                val isSel = app.packageName in includeSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = if (isSel) {
                                                settings.notificationIncludePackages - app.packageName
                                            } else {
                                                settings.notificationIncludePackages + app.packageName
                                            }
                                            stateHolder.setNotificationIncludePackages(next)
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                settings.notificationIncludePackages + app.packageName
                                            } else {
                                                settings.notificationIncludePackages - app.packageName
                                            }
                                            stateHolder.setNotificationIncludePackages(next)
                                        }
                                    )
                                    AppIconImage(
                                        app = app,
                                        size = 20.dp,
                                        iconShape = settings.iconShape
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.divider)

                    // Exclude apps picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showExcludeAppsPicker = !showExcludeAppsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.notificationExcludePackages.isNotEmpty()) {
                                    "Exclude apps (${settings.notificationExcludePackages.size} hidden)"
                                } else {
                                    "Exclude apps (None)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Hide notifications from selected apps in this container",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(
                            painter = painterResource(if (showExcludeAppsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showExcludeAppsPicker) {
                        val excludeSet = settings.notificationExcludePackages.toSet()
                        val filteredExcludeApps = remember(uniqueApps, excludeAppSearch, excludeSet) {
                            val q = excludeAppSearch.trim()
                            if (q.isEmpty()) {
                                uniqueApps.sortedByDescending { it.packageName in excludeSet }
                            } else {
                                uniqueApps.mapNotNull { app ->
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                    if (rank >= 0) app to rank else null
                                }.sortedWith(
                                    compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                ).map { it.first }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = excludeAppSearch,
                                onValueChange = { excludeAppSearch = it },
                                placeholder = { Text("Search apps to exclude…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.notificationExcludePackages.isNotEmpty()) {
                                TextButton(onClick = { stateHolder.setNotificationExcludePackages(emptyList()) }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredExcludeApps.take(80).forEach { app ->
                                val isSel = app.packageName in excludeSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = if (isSel) {
                                                settings.notificationExcludePackages - app.packageName
                                            } else {
                                                settings.notificationExcludePackages + app.packageName
                                            }
                                            stateHolder.setNotificationExcludePackages(next)
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                settings.notificationExcludePackages + app.packageName
                                            } else {
                                                settings.notificationExcludePackages - app.packageName
                                            }
                                            stateHolder.setNotificationExcludePackages(next)
                                        }
                                    )
                                    AppIconImage(
                                        app = app,
                                        size = 20.dp,
                                        iconShape = settings.iconShape
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Hide ongoing & non-clearable notifications",
                    subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                    checked = settings.hideOngoingNotifications,
                    onCheckedChange = { stateHolder.setHideOngoingNotifications(it) }
                )

                SettingSliderRow(
                    title = "Max visible notifications",
                    subtitle = "Limit rows shown inside the card (0 = unlimited; extra items show a View all button)",
                    value = settings.notificationMaxVisibleCount,
                    min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                    max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                    step = 1,
                    valueSuffix = "",
                    onValueChange = { stateHolder.setNotificationMaxVisibleCount(it) }
                )

                SettingToggleRow(
                    title = "Show Notifications header bar",
                    subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
                    checked = settings.showNotificationCardHeader,
                    onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
                )

                SettingToggleRow(
                    title = "Auto-collapse when empty",
                    subtitle = "Hide the empty placeholder message when there are no active notifications",
                    checked = settings.autoCollapseEmptyNotifications,
                    onCheckedChange = { stateHolder.setAutoCollapseEmptyNotifications(it) }
                )

                SettingToggleRow(
                    title = "Group notifications by app",
                    subtitle = "Combine multiple alerts from the same app into an expandable group card",
                    checked = settings.groupNotificationsByApp,
                    onCheckedChange = { stateHolder.setGroupNotificationsByApp(it) }
                )

                HorizontalDivider(color = palette.divider)

                Text(
                    text = "Swipe left action",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                NotificationSwipeActionRow(
                    selected = settings.notificationSwipeLeftAction,
                    onSelect = { stateHolder.setNotificationSwipeLeftAction(it) }
                )

                Text(
                    text = "Swipe right action",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                NotificationSwipeActionRow(
                    selected = settings.notificationSwipeRightAction,
                    onSelect = { stateHolder.setNotificationSwipeRightAction(it) }
                )

                Text(
                    text = "Default snooze duration",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationWidgetConfig.SNOOZE_PRESETS_MINUTES.forEach { mins ->
                        val isSelected = settings.notificationSnoozeMinutes == mins
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { stateHolder.setNotificationSnoozeMinutes(mins) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = NotificationWidgetConfig.formatSnoozeLabel(mins),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                NotificationAppearanceLivePreviewCard(
                    settings = settings,
                    showPinStudioButton = true,
                    onOpenPreviewStudio = { showNotificationPreviewStudio = true }
                )

                NotificationAppearanceControls(
                    stateHolder = stateHolder,
                    includeHeaderToggle = false
                )

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Record notification history",
                    subtitle = "Keep a local searchable log of received and dismissed notifications",
                    checked = settings.notificationHistoryEnabled,
                    onCheckedChange = { stateHolder.setNotificationHistoryEnabled(it) }
                )

                if (settings.notificationHistoryEnabled) {
                    SettingSliderRow(
                        title = "History retention limit",
                        subtitle = "Maximum saved notification history entries",
                        value = settings.notificationHistoryLimit,
                        min = NotificationWidgetConfig.MIN_HISTORY_LIMIT,
                        max = NotificationWidgetConfig.MAX_HISTORY_LIMIT,
                        step = NotificationWidgetConfig.HISTORY_LIMIT_STEP,
                        valueSuffix = "",
                        onValueChange = { limit ->
                            stateHolder.setNotificationHistoryLimit(limit)
                            NotificationHistoryStore.trimToLimit(context, limit)
                        }
                    )
                }

                ActionMenuRow(
                    iconRes = R.drawable.ic_history,
                    label = "View notification history",
                    tint = palette.primary
                ) {
                    onDismiss()
                    onOpenNotificationHistory()
                }

                ActionMenuRow(
                    iconRes = R.drawable.ic_rule,
                    label = if (notificationRuleCount > 0) {
                        "Notification rules ($notificationRuleCount active)"
                    } else {
                        "Notification rules"
                    },
                    tint = palette.primary
                ) {
                    onDismiss()
                    onOpenNotificationRules()
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }

    if (showNotificationPreviewStudio) {
        NotificationAppearancePreviewStudioDialog(
            stateHolder = stateHolder,
            onDismiss = { showNotificationPreviewStudio = false }
        )
    }
}
