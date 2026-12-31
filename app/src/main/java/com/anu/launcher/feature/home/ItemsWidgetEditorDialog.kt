package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.ExpressiveConnectedButtonGroup
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.LauncherPopupMenu
import com.anu.launcher.core.ui.LauncherPopupMenuItem
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsFilterChip
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.feature.notifications.LocalNotifiedAppKeys

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.NewlyInstalledConfig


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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.ItemsWidgetDefaults
import com.anu.launcher.model.ItemsWidgetHorizontalAlignment
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.ItemsWidgetSortMode
import com.anu.launcher.model.ItemsWidgetStyle
import com.anu.launcher.model.ItemsWidgetVerticalAlignment
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID
import com.anu.launcher.model.SmartFolders

@Composable
fun ItemsWidgetEditorDialog(
    existing: ItemsWidgetConfig?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    isDynamicFolder: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ItemsWidgetConfig) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val draft = remember(existing) { ItemsWidgetEditorDraft(existing) }
    with(draft) {
        val notifiedAppKeys = LocalNotifiedAppKeys.current
        val otherItemsWidgets = remember(launcherState.pages, launcherState.folders, existing?.id) {
            buildList {
                launcherState.pages.forEach { page ->
                    page.items.forEach { item ->
                        val cfg = (item as? com.anu.launcher.model.HomeItem.BuiltinWidget)
                            ?.takeIf { it.type == com.anu.launcher.model.BuiltinWidgetType.ITEMS }
                            ?.itemsConfig
                        if (cfg != null && cfg.id != existing?.id) add(cfg)
                    }
                }
                launcherState.folders.values.forEach { f ->
                    val cfg = f.dynamicConfig
                    if (cfg != null && cfg.id != existing?.id) add(cfg)
                }
            }.distinctBy { it.id }
        }

        val resolvedTitle = title.trim().ifEmpty {
            if (selectedSources == listOf(ItemsWidgetSource.FOLDER_CONTENTS) && selectedSourceFolderIds.isNotEmpty()) {
                val names = selectedSourceFolderIds.mapNotNull { fid ->
                    launcherState.resolveFolder(fid, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.name
                }
                names.take(2).joinToString(" & ").ifEmpty { "Folder contents" }
            } else {
                selectedSources.joinToString(" & ") { it.label }.ifEmpty { "Items" }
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
                        text = when {
                            isDynamicFolder && existing != null -> "Edit Dynamic Folder"
                            isDynamicFolder -> "New Dynamic Folder"
                            existing != null -> "Edit Items Widget"
                            else -> "New Items Widget"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    CompactIconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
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
                        label = { Text(if (isDynamicFolder) "Folder name" else "Widget title") },
                        placeholder = { Text(resolvedTitle) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = launcherOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    ItemsEditorSectionHeading("Included sources (combine one or more)")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ItemsWidgetSource.entries.forEach { src ->
                            val isSel = src in selectedSources
                            ItemsEditorSelectablePill(label = src.label, selected = isSel) {
                                val nextSources = if (isSel) {
                                    if (selectedSources.size > 1) selectedSources - src else selectedSources
                                } else {
                                    selectedSources + src
                                }
                                selectedSources = nextSources
                                if (!isSel && src == ItemsWidgetSource.FOLDER_CONTENTS && selectedSourceFolderIds.isEmpty()) {
                                    launcherState.folders.values
                                        .minByOrNull { it.name.lowercase() }
                                        ?.let { firstFolder -> selectedSourceFolderIds = listOf(firstFolder.id) }
                                }
                                if (sourceMaxItems.isNotEmpty()) {
                                    sourceMaxItems = ItemsWidgetDefaults.syncSourceSplitForSources(nextSources, sourceMaxItems, maxItems)
                                }
                                if (sourceSortModes.isNotEmpty()) {
                                    val nextSet = nextSources.toSet()
                                    sourceSortModes = sourceSortModes.filterKeys { it in nextSet }
                                }
                            }
                        }
                    }

                    if (selectedSources.size >= 2 && sortMode == ItemsWidgetSortMode.SOURCE_ORDER) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Source order & sort",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Arrange sources and optionally choose a sort order per source",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                                if (sourceSortModes.isNotEmpty()) {
                                    TextButton(onClick = { sourceSortModes = emptyMap() }) {
                                        Text(
                                            text = "Reset",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                }
                            }
                            selectedSources.forEachIndexed { idx, src ->
                                key(src) {
                                    val srcSort = sourceSortModes[src] ?: ItemsWidgetSortMode.SOURCE_ORDER
                                    val hasCustomSrcSort = srcSort != ItemsWidgetSortMode.SOURCE_ORDER
                                    var sortMenuExpanded by remember { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${src.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .clip(PillShape)
                                                    .background(if (hasCustomSrcSort) palette.primaryContainer else palette.cardSurfaceElevated)
                                                    .border(
                                                        width = if (hasCustomSrcSort) 1.dp else 0.75.dp,
                                                        color = if (hasCustomSrcSort) palette.primary else palette.borderSubtle,
                                                        shape = PillShape
                                                    )
                                                    .clickable { sortMenuExpanded = true }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_sort),
                                                    contentDescription = "Sort ${src.label}",
                                                    tint = if (hasCustomSrcSort) palette.onPrimaryContainer else palette.textMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = srcSort.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (hasCustomSrcSort) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (hasCustomSrcSort) palette.onPrimaryContainer else palette.textSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            LauncherPopupMenu(
                                                expanded = sortMenuExpanded,
                                                onDismissRequest = { sortMenuExpanded = false }
                                            ) {
                                                ItemsWidgetSortMode.perSourceEntries.forEach { opt ->
                                                    LauncherPopupMenuItem(
                                                        text = opt.label,
                                                        selected = opt == srcSort,
                                                        onClick = {
                                                            sortMenuExpanded = false
                                                            sourceSortModes = if (opt == ItemsWidgetSortMode.SOURCE_ORDER) {
                                                                sourceSortModes - src
                                                            } else {
                                                                sourceSortModes + (src to opt)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(2.dp))
                                        CompactIconButton(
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
                                        CompactIconButton(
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
                    }

                    if (ItemsWidgetSource.FOLDERS in selectedSources) {
                        SettingToggleRow(
                            title = "Include smart folders",
                            subtitle = "Show enabled smart folders (Frequent, Notifications, Other) alongside your folders",
                            checked = includeSmartFolders,
                            onCheckedChange = { includeSmartFolders = it }
                        )
                        if (includeSmartFolders) {
                            val smartFolderChoices = listOf(
                                Triple(SmartFolders.FREQUENT_ID, SmartFolders.FREQUENT_NAME, launcherState.settings.showFrequentFolderInDrawer),
                                Triple(SmartFolders.NOTIFICATIONS_ID, SmartFolders.NOTIFICATIONS_NAME, launcherState.settings.showNotificationsFolderInDrawer),
                                Triple(SmartFolders.OTHER_APPS_ID, SmartFolders.OTHER_APPS_NAME, launcherState.settings.showOtherAppsFolderInDrawer)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Smart folders in this widget (tap to exclude)",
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
                                                .clip(PillShape)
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
                                                    shape = PillShape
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

                    if (ItemsWidgetSource.NEWLY_INSTALLED in selectedSources) {
                        GridStepperRow(
                            title = "Newly installed window (days)",
                            value = newlyInstalledDays,
                            min = NewlyInstalledConfig.MIN_WINDOW_DAYS,
                            max = NewlyInstalledConfig.MAX_WINDOW_DAYS,
                            onChange = { newlyInstalledDays = it }
                        )
                    }

                    if (ItemsWidgetSource.FOLDER_CONTENTS in selectedSources) {
                        FolderContentsSourceSection(
                            launcherState = launcherState,
                            appsByKey = appsByKey,
                            notifiedAppKeys = notifiedAppKeys
                        )
                    }

                    if (ItemsWidgetSource.MANUAL in selectedSources) {
                        ManualItemsSourceSection(
                            launcherState = launcherState,
                            allApps = allApps,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos
                        )
                    }

                    ItemsEditorSectionHeading("Include item types")
                    Text(
                        text = if (isDynamicFolder) "Choose which item types can appear in this dynamic folder (applies to Frequent, Folder contents, etc.)" else "Choose which item types can appear in this widget (applies to Frequent, Folder contents, etc.)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    listOf(
                        listOf(
                            Triple("Apps", R.drawable.ic_apps, includeApps to { includeApps = !includeApps }),
                            Triple("Shortcuts", R.drawable.ic_shortcut, includeShortcuts to { includeShortcuts = !includeShortcuts })
                        ),
                        listOf(
                            Triple("Contacts", R.drawable.ic_person, includeContacts to { includeContacts = !includeContacts }),
                            Triple("Folders", R.drawable.ic_folder, includeFolders to { includeFolders = !includeFolders })
                        )
                    ).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (lbl, icon, stateAndToggle) ->
                                SettingsFilterChip(lbl, icon, stateAndToggle.first, stateAndToggle.second, Modifier.weight(1f))
                            }
                        }
                    }
                    if (!includeApps && !includeShortcuts && !includeContacts && !includeFolders) {
                        Text(
                            text = "Select at least one item type to show items in this widget.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.danger
                        )
                    }

                    ItemsEditorSectionHeading("Item sort order")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ItemsWidgetSortMode.entries.forEach { mode ->
                            ItemsEditorSelectablePill(label = mode.label, selected = mode == sortMode) { sortMode = mode }
                        }
                    }

                    if (sortMode == ItemsWidgetSortMode.SOURCE_ORDER && selectedSources.size >= 2) {
                        Text(
                            text = "Follows your Source order & per-source sort settings above (or pick a global sort here to blend all sources together).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                    if (sortMode == ItemsWidgetSortMode.FRECENCY) {
                        Text(
                            text = "Blends recent launches, launch frequency, favourites, newly installed apps & active alerts into one smart ranking.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }

                    if (sortMode == ItemsWidgetSortMode.CUSTOM) {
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
                        otherItemsWidgets = otherItemsWidgets
                    )

                    if (!isDynamicFolder) {
                        ItemsEditorSectionHeading("Scroll direction")
                        ExpressiveConnectedButtonGroup(
                            options = ItemsWidgetStyle.entries,
                            selected = style,
                            labelOf = { it.label },
                            onSelect = { style = it }
                        )

                        if (style == ItemsWidgetStyle.GRID) {
                            GridStepperRow(
                                title = "Columns",
                                value = columns,
                                min = ItemsWidgetDefaults.MIN_COLUMNS,
                                max = ItemsWidgetDefaults.MAX_COLUMNS,
                                onChange = { columns = it }
                            )
                            SettingToggleRow(
                                title = "Fit to widget height (no scroll)",
                                subtitle = "Evenly fill the widget height without vertical scrolling (auto-scales icons to fit)",
                                checked = fitToHeight,
                                onCheckedChange = { fitToHeight = it }
                            )
                        } else {
                            GridStepperRow(
                                title = "Rows",
                                value = stripRows,
                                min = ItemsWidgetDefaults.MIN_STRIP_ROWS,
                                max = ItemsWidgetDefaults.MAX_STRIP_ROWS,
                                onChange = { stripRows = it }
                            )
                        }

                        ItemsEditorSectionHeading("Horizontal alignment")
                        ExpressiveConnectedButtonGroup(ItemsWidgetHorizontalAlignment.entries, horizontalAlignment, { it.label }, onSelect = { horizontalAlignment = it })

                        if (!(style == ItemsWidgetStyle.GRID && fitToHeight)) {
                            ItemsEditorSectionHeading("Vertical alignment")
                            ExpressiveConnectedButtonGroup(ItemsWidgetVerticalAlignment.entries, verticalAlignment, { it.label }, onSelect = { verticalAlignment = it })
                        }
                    }

                    GridStepperRow(
                        title = if (maxItems == 0) "Max items (All)" else "Max items",
                        value = maxItems,
                        min = ItemsWidgetDefaults.MIN_MAX_ITEMS,
                        max = ItemsWidgetDefaults.MAX_MAX_ITEMS,
                        step = 1,
                        onChange = { newMax ->
                            maxItems = newMax
                            if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                if (newMax > 0) {
                                    sourceMaxItems = ItemsWidgetDefaults.rescaleSourceSplitToTotal(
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
                        title = if (isDynamicFolder) "Show folder label" else "Show widget header",
                        subtitle = if (isDynamicFolder) {
                            "Show folder name below the App Library card on Home"
                        } else {
                            "Show collapsible title bar with item count above this widget"
                        },
                        checked = showHeader,
                        onCheckedChange = {
                            showHeader = it
                            if (!it) autoCollapse = false
                        }
                    )

                    if (!isDynamicFolder) {
                        SettingToggleRow(
                            title = "Auto-collapse widget",
                            subtitle = "Start collapsed and automatically collapse after launching an item or returning Home",
                            checked = autoCollapse,
                            onCheckedChange = {
                                autoCollapse = it
                                if (it) showHeader = true
                            }
                        )
                    }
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
                        Text(stringResource(R.string.cancel), color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                ItemsWidgetConfig(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    title = resolvedTitle,
                                    enabled = enabled,
                                    sources = selectedSources,
                                    style = style,
                                    columns = columns,
                                    maxItems = maxItems,
                                    showHeader = showHeader,
                                    manualItemTokens = if (ItemsWidgetSource.MANUAL in selectedSources) manualTokens else emptyList(),
                                    sortMode = sortMode,
                                    customItemOrder = customItemOrder,
                                    excludedContainerIds = excludedContainerIds.filter { it != existing?.id },
                                    excludedSources = excludedSources.filter { it !in selectedSources },
                                    excludeHomeApps = excludeHomeApps,
                                    excludeFolderItems = excludeFolderItems,
                                    excludedItemTokens = excludedItemTokens,
                                    sourceMaxItems = if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                        if (maxItems > 0) {
                                            ItemsWidgetDefaults.rescaleSourceSplitToTotal(
                                                sources = selectedSources,
                                                current = sourceMaxItems,
                                                newTotal = maxItems
                                            )
                                        } else {
                                            LinkedHashMap<ItemsWidgetSource, Int>().apply {
                                                selectedSources.forEach { src ->
                                                    put(
                                                        src,
                                                        (sourceMaxItems[src] ?: 0).coerceIn(
                                                            0,
                                                            ItemsWidgetDefaults.MAX_MAX_ITEMS
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        emptyMap()
                                    },
                                    sourceSortModes = if (selectedSources.size >= 2) {
                                        val activeSet = selectedSources.toSet()
                                        sourceSortModes
                                            .filterKeys { it in activeSet }
                                            .filterValues { it != ItemsWidgetSortMode.SOURCE_ORDER && it != ItemsWidgetSortMode.CUSTOM }
                                    } else {
                                        emptyMap()
                                    },
                                    sourceFolderIds = if (ItemsWidgetSource.FOLDER_CONTENTS in selectedSources) {
                                        selectedSourceFolderIds.distinct()
                                    } else {
                                        emptyList()
                                    },
                                    autoCollapse = autoCollapse && showHeader,
                                    stripRows = if (style == ItemsWidgetStyle.HORIZONTAL_ROW) {
                                        stripRows.coerceIn(ItemsWidgetDefaults.MIN_STRIP_ROWS, ItemsWidgetDefaults.MAX_STRIP_ROWS)
                                    } else {
                                        ItemsWidgetDefaults.DEFAULT_STRIP_ROWS
                                    },
                                    newlyInstalledDays = newlyInstalledDays.coerceIn(
                                        NewlyInstalledConfig.MIN_WINDOW_DAYS,
                                        NewlyInstalledConfig.MAX_WINDOW_DAYS
                                    ),
                                    includeApps = includeApps,
                                    includeShortcuts = includeShortcuts,
                                    includeContacts = includeContacts,
                                    includeFolders = includeFolders,
                                    includeSmartFolders = includeSmartFolders,
                                    fitToHeight = style == ItemsWidgetStyle.GRID && fitToHeight,
                                    horizontalAlignment = horizontalAlignment,
                                    verticalAlignment = verticalAlignment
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

@Composable
private fun ItemsEditorSectionHeading(text: String) {
    val palette = LocalLauncherPalette.current
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = palette.primary)
}

@Composable
private fun ItemsEditorSelectablePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(PillShape)
            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.primary else palette.borderSubtle, PillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary
        )
    }
}


