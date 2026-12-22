package com.anu.launcher.ui.components

import com.anu.launcher.model.NewlyInstalledConfig

import com.anu.launcher.model.SmartHubPinPosition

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
import com.anu.launcher.model.CompactChipConfig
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartHubContainerConfig
import com.anu.launcher.model.SmartHubContainerSource
import com.anu.launcher.model.SmartHubContainerSortMode
import com.anu.launcher.model.SmartHubContainerStyle
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID
import com.anu.launcher.model.SmartFolders

@Composable
fun SmartHubContainerEditorDialog(
    existing: SmartHubItemContainer?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onSave: (SmartHubItemContainer) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val draft = remember(existing) { ContainerEditorDraft(existing) }
    with(draft) {
        val notifiedAppKeys = LocalNotifiedAppKeys.current
        val otherContainers = remember(launcherState.smartHubContainers, existing?.id) {
            launcherState.smartHubContainers.filter { it.id != existing?.id }
        }

        val resolvedTitle = title.trim().ifEmpty {
            if (selectedSources == listOf(SmartHubContainerSource.FOLDER_CONTENTS) && selectedSourceFolderIds.isNotEmpty()) {
                val names = selectedSourceFolderIds.mapNotNull { fid ->
                    launcherState.resolveFolder(fid, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.name
                }
                names.take(2).joinToString(" & ").ifEmpty { "Folder contents" }
            } else {
                selectedSources.joinToString(" & ") { it.label }.ifEmpty { "Quick Items" }
            }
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
                        SmartHubContainerSource.entries.forEach { src ->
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
                                        if (!isSel && src == SmartHubContainerSource.FOLDER_CONTENTS && selectedSourceFolderIds.isEmpty()) {
                                            launcherState.folders.values
                                                .minByOrNull { it.name.lowercase() }
                                                ?.let { firstFolder -> selectedSourceFolderIds = listOf(firstFolder.id) }
                                        }
                                        if (sourceMaxItems.isNotEmpty()) {
                                            sourceMaxItems = SmartHubContainerConfig.syncSourceSplitForSources(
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

                    if (selectedSources.size >= 2 && sortMode == SmartHubContainerSortMode.SOURCE_ORDER) {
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

                    if (SmartHubContainerSource.FOLDERS in selectedSources) {
                        SettingToggleRow(
                            title = "Include smart folders",
                            subtitle = "Show enabled smart folders (Most Used, Notifications, Other) alongside your folders",
                            checked = includeSmartFolders,
                            onCheckedChange = { includeSmartFolders = it }
                        )
                        if (includeSmartFolders) {
                            val smartFolderChoices = listOf(
                                Triple(SmartFolders.MOST_USED_ID, SmartFolders.MOST_USED_NAME, launcherState.settings.showMostUsedFolderInDrawer),
                                Triple(SmartFolders.NOTIFICATIONS_ID, SmartFolders.NOTIFICATIONS_NAME, launcherState.settings.showNotificationsFolderInDrawer),
                                Triple(SmartFolders.OTHER_APPS_ID, SmartFolders.OTHER_APPS_NAME, launcherState.settings.showOtherAppsFolderInDrawer)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Smart folders in this container (tap to exclude)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    smartFolderChoices.forEach { (smartId, smartName, enabledGlobally) ->
                                        val token = "folder:$smartId"
                                        val isExcluded = token in excludedItemTokens
                                        val chipLabel = when {
                                            isExcluded -> "✕ $smartName"
                                            !enabledGlobally -> "✓ $smartName (off)"
                                            else -> "✓ $smartName"
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    when {
                                                        isExcluded -> palette.errorContainer
                                                        enabledGlobally -> palette.primaryContainer
                                                        else -> palette.cardSurfaceElevated
                                                    }
                                                )
                                                .border(
                                                    width = if (isExcluded || enabledGlobally) 1.25.dp else 1.dp,
                                                    color = when {
                                                        isExcluded -> palette.danger
                                                        enabledGlobally -> palette.primary
                                                        else -> palette.borderSubtle
                                                    },
                                                    shape = RoundedCornerShape(999.dp)
                                                )
                                                .clickable {
                                                    excludedItemTokens = if (isExcluded) {
                                                        excludedItemTokens - token
                                                    } else {
                                                        (excludedItemTokens + token).distinct()
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isExcluded || enabledGlobally) FontWeight.SemiBold else FontWeight.Normal,
                                                color = when {
                                                    isExcluded -> palette.onErrorContainer
                                                    enabledGlobally -> palette.onPrimaryContainer
                                                    else -> palette.textMuted
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (SmartHubContainerSource.NEWLY_INSTALLED in selectedSources) {
                        GridStepperRow(
                            title = "Newly installed window (days)",
                            value = newlyInstalledDays,
                            min = NewlyInstalledConfig.MIN_WINDOW_DAYS,
                            max = NewlyInstalledConfig.MAX_WINDOW_DAYS,
                            onChange = { newlyInstalledDays = it }
                        )
                    }

                    if (SmartHubContainerSource.FOLDER_CONTENTS in selectedSources) {
                        FolderContentsSourceSection(
                            launcherState = launcherState,
                            appsByKey = appsByKey,
                            notifiedAppKeys = notifiedAppKeys
                        )
                    }

                    if (SmartHubContainerSource.MANUAL in selectedSources) {
                        ManualItemsSourceSection(
                            launcherState = launcherState,
                            allApps = allApps,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos
                        )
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
                        SmartHubContainerSortMode.entries.forEach { mode ->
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

                    if (sortMode == SmartHubContainerSortMode.CUSTOM) {
                        CustomSortOrderSection(
                            existing = existing,
                            launcherState = launcherState,
                            allApps = allApps,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos,
                            notifiedAppKeys = notifiedAppKeys,
                            resolvedTitle = resolvedTitle
                        )
                    }

                    ExclusionsSection(
                        launcherState = launcherState,
                        allApps = allApps,
                        appsByKey = appsByKey,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = shortcutIcons,
                        cachedContactPhotos = cachedContactPhotos,
                        otherContainers = otherContainers
                    )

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
                        SmartHubContainerStyle.entries.forEach { option ->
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

                    if (style == SmartHubContainerStyle.GRID) {
                        GridStepperRow(
                            title = "Grid columns",
                            value = columns,
                            min = SmartHubContainerConfig.MIN_COLUMNS,
                            max = SmartHubContainerConfig.MAX_COLUMNS,
                            onChange = { columns = it }
                        )
                    }

                    if (style == SmartHubContainerStyle.HORIZONTAL_ROW) {
                        GridStepperRow(
                            title = "Horizontal rows",
                            value = stripRows,
                            min = SmartHubContainerConfig.MIN_STRIP_ROWS,
                            max = SmartHubContainerConfig.MAX_STRIP_ROWS,
                            onChange = { stripRows = it }
                        )
                    }

                    if (style == SmartHubContainerStyle.CHIPS) {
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
                        min = SmartHubContainerConfig.MIN_MAX_ITEMS,
                        max = SmartHubContainerConfig.MAX_MAX_ITEMS,
                        step = 1,
                        onChange = { newMax ->
                            maxItems = newMax
                            if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                if (newMax > 0) {
                                    sourceMaxItems = SmartHubContainerConfig.rescaleSourceSplitToTotal(
                                        sources = selectedSources,
                                        current = sourceMaxItems,
                                        newTotal = newMax
                                    )
                                }
                            }
                        }
                    )

                    if (selectedSources.size >= 2) {
                        SourceSplitSection()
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

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Pin position",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = when (pinPosition) {
                                SmartHubPinPosition.NONE -> "Scrolls normally with other Smart Hub sections"
                                SmartHubPinPosition.TOP -> "Fixed at the top of Smart Hub while other sections scroll"
                                SmartHubPinPosition.BOTTOM -> "Fixed at the bottom of Smart Hub for easy thumb reach"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmartHubPinPosition.entries.forEach { option ->
                                val isSel = option == pinPosition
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
                                        .clickable { pinPosition = option }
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
                    }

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
                                SmartHubItemContainer(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    title = resolvedTitle,
                                    enabled = enabled,
                                    sources = selectedSources,
                                    style = style,
                                    columns = columns,
                                    maxItems = maxItems,
                                    showHeader = showHeader,
                                    manualItemTokens = if (SmartHubContainerSource.MANUAL in selectedSources) manualTokens else emptyList(),
                                    sortMode = sortMode,
                                    customItemOrder = customItemOrder,
                                    excludeShownAbove = excludeShownAbove,
                                    excludedContainerIds = excludedContainerIds.filter { it != existing?.id },
                                    excludedSources = excludedSources.filter { it !in selectedSources },
                                    excludeHomeApps = excludeHomeApps,
                                    excludeFolderItems = excludeFolderItems,
                                    excludedItemTokens = excludedItemTokens,
                                    chipSizePercent = if (style == SmartHubContainerStyle.CHIPS) chipSizePercent else null,
                                    chipColumns = if (style == SmartHubContainerStyle.CHIPS) {
                                        CompactChipConfig.sanitizeColumns(chipColumns)
                                    } else {
                                        CompactChipConfig.DEFAULT_COLUMNS
                                    },
                                    sourceMaxItems = if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                        if (maxItems > 0) {
                                            SmartHubContainerConfig.rescaleSourceSplitToTotal(
                                                sources = selectedSources,
                                                current = sourceMaxItems,
                                                newTotal = maxItems
                                            )
                                        } else {
                                            LinkedHashMap<SmartHubContainerSource, Int>().apply {
                                                selectedSources.forEach { src ->
                                                    put(
                                                        src,
                                                        (sourceMaxItems[src] ?: 0).coerceIn(
                                                            0,
                                                            SmartHubContainerConfig.MAX_MAX_ITEMS
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        emptyMap()
                                    },
                                    sourceFolderIds = if (SmartHubContainerSource.FOLDER_CONTENTS in selectedSources) {
                                        selectedSourceFolderIds.distinct()
                                    } else {
                                        emptyList()
                                    },
                                    autoCollapse = autoCollapse && showHeader,
                                    pinnedAtTop = pinPosition == SmartHubPinPosition.TOP,
                                    pinPosition = pinPosition,
                                    stripRows = if (style == SmartHubContainerStyle.HORIZONTAL_ROW) {
                                        stripRows.coerceIn(SmartHubContainerConfig.MIN_STRIP_ROWS, SmartHubContainerConfig.MAX_STRIP_ROWS)
                                    } else {
                                        SmartHubContainerConfig.DEFAULT_STRIP_ROWS
                                    },
                                    newlyInstalledDays = newlyInstalledDays.coerceIn(
                                        NewlyInstalledConfig.MIN_WINDOW_DAYS,
                                        NewlyInstalledConfig.MAX_WINDOW_DAYS
                                    ),
                                    includeApps = includeApps,
                                    includeShortcuts = includeShortcuts,
                                    includeContacts = includeContacts,
                                    includeFolders = includeFolders,
                                    includeSmartFolders = includeSmartFolders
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
}
