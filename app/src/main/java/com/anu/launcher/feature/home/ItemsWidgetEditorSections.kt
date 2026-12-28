package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.launcherCheckboxColors
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.feature.notifications.LocalNotifiedAppKeys

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.NewlyInstalledConfig


import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CompactChipConfig
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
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
import androidx.compose.runtime.Stable
import com.anu.launcher.model.SmartFolders

@Stable
internal class ItemsWidgetEditorDraft(existing: ItemsWidgetConfig?) {
    var title by mutableStateOf(existing?.title ?: "")
    var enabled by mutableStateOf(existing?.enabled ?: true)
    var selectedSources by mutableStateOf(
        existing?.sources?.takeIf { it.isNotEmpty() } ?: listOf(ItemsWidgetSource.PINNED)
    )
    var style by mutableStateOf(existing?.style ?: ItemsWidgetStyle.GRID)
    var columns by mutableIntStateOf(existing?.columns ?: ItemsWidgetDefaults.DEFAULT_COLUMNS)
    var maxItems by mutableIntStateOf(existing?.maxItems ?: ItemsWidgetDefaults.DEFAULT_MAX_ITEMS)
    var showHeader by mutableStateOf(existing?.showHeader ?: true)
    var autoCollapse by mutableStateOf(existing != null && existing.autoCollapse && existing.showHeader)
    var stripRows by mutableIntStateOf(
        (existing?.stripRows ?: ItemsWidgetDefaults.DEFAULT_STRIP_ROWS)
            .coerceIn(ItemsWidgetDefaults.MIN_STRIP_ROWS, ItemsWidgetDefaults.MAX_STRIP_ROWS)
    )
    var newlyInstalledDays by mutableIntStateOf(
        (existing?.newlyInstalledDays ?: NewlyInstalledConfig.DEFAULT_WINDOW_DAYS)
            .coerceIn(NewlyInstalledConfig.MIN_WINDOW_DAYS, NewlyInstalledConfig.MAX_WINDOW_DAYS)
    )
    var includeApps by mutableStateOf(existing?.includeApps ?: true)
    var includeShortcuts by mutableStateOf(existing?.includeShortcuts ?: true)
    var includeContacts by mutableStateOf(existing?.includeContacts ?: true)
    var includeFolders by mutableStateOf(existing?.includeFolders ?: true)
    var includeSmartFolders by mutableStateOf(existing?.includeSmartFolders ?: true)
    var fitToHeight by mutableStateOf(existing?.fitToHeight ?: false)
    var horizontalAlignment by mutableStateOf(existing?.horizontalAlignment ?: ItemsWidgetHorizontalAlignment.START)
    var verticalAlignment by mutableStateOf(existing?.verticalAlignment ?: ItemsWidgetVerticalAlignment.TOP)
    var manualTokens by mutableStateOf(existing?.manualItemTokens ?: emptyList())
    var sortMode by mutableStateOf(existing?.sortMode ?: ItemsWidgetSortMode.SOURCE_ORDER)
    var sourceSortModes by mutableStateOf(
        existing?.sourceSortModes
            ?.filterValues { it != ItemsWidgetSortMode.SOURCE_ORDER && it != ItemsWidgetSortMode.CUSTOM }
            ?: emptyMap()
    )
    var customItemOrder by mutableStateOf(existing?.customItemOrder ?: emptyList())
    var excludedContainerIds by mutableStateOf(existing?.excludedContainerIds ?: emptyList())
    var excludedSources by mutableStateOf(existing?.excludedSources ?: emptyList())
    var excludeHomeApps by mutableStateOf(existing?.excludeHomeApps ?: false)
    var excludeFolderItems by mutableStateOf(existing?.excludeFolderItems ?: false)
    var excludedItemTokens by mutableStateOf(existing?.excludedItemTokens ?: emptyList())
    var chipSizePercent by mutableStateOf(existing?.chipSizePercent)
    var chipColumns by mutableIntStateOf(
        CompactChipConfig.sanitizeColumns(existing?.chipColumns ?: CompactChipConfig.DEFAULT_COLUMNS)
    )
    var sourceMaxItems by mutableStateOf(
        if (existing != null && existing.sources.size >= 2 && existing.sourceMaxItems.isNotEmpty()) {
            existing.sourceMaxItems
        } else {
            emptyMap()
        }
    )
    var selectedSourceFolderIds by mutableStateOf(existing?.sourceFolderIds ?: emptyList())
    var folderSourceSearch by mutableStateOf("")
    var showExcludedItemsPicker by mutableStateOf(false)
    var excludeItemSearch by mutableStateOf("")
    var manualSearch by mutableStateOf("")
}

@Composable
internal fun ItemsWidgetEditorDraft.FolderContentsSourceSection(
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    notifiedAppKeys: List<String>
) {
    val palette = LocalLauncherPalette.current
    val userFoldersSorted = remember(
        launcherState.folders,
        launcherState.settings.frequentFolderLimit,
        launcherState.settings.frequentIncludeApps,
        launcherState.settings.frequentIncludeShortcuts,
        launcherState.settings.frequentIncludeContacts,
        launcherState.settings.frequentIncludeFolders,
        appsByKey,
        notifiedAppKeys
    ) {
        buildList {
            launcherState.resolveFolder(SmartFolders.FREQUENT_ID, appsByKey.keys)?.let { add(it) }
            launcherState.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.let { add(it) }
            launcherState.resolveFolder(SmartFolders.OTHER_APPS_ID, appsByKey.keys)?.let { add(it) }
            addAll(launcherState.folders.values.sortedBy { it.name.lowercase() })
        }
    }
    val filteredFolders = remember(userFoldersSorted, folderSourceSearch) {
        val q = folderSourceSearch.trim()
        if (q.isEmpty()) userFoldersSorted
        else userFoldersSorted.filter { it.name.contains(q, ignoreCase = true) }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                        .clip(MaterialTheme.shapes.small)
                        .background(palette.cardSurfaceElevated)
                        .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.small)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    selectedSourceFolderIds.forEachIndexed { idx, fid ->
                        val f = launcherState.resolveFolder(fid, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)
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
                    shape = MaterialTheme.shapes.medium,
                    colors = launcherOutlinedTextFieldColors(),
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
                            colors = launcherCheckboxColors(),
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

@Composable
internal fun ItemsWidgetEditorDraft.ManualItemsSourceSection(
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>
) {
    val palette = LocalLauncherPalette.current
    val manualCandidates = remember(
        launcherState.folders,
        launcherState.pinnedShortcuts,
        launcherState.cachedContacts,
        allApps
    ) {
        buildList<Triple<String, String, String>> {
            add(Triple("folder:${SmartFolders.FREQUENT_ID}", SmartFolders.FREQUENT_NAME, "Smart folder"))
            add(Triple("folder:${SmartFolders.NOTIFICATIONS_ID}", SmartFolders.NOTIFICATIONS_NAME, "Smart folder"))
            add(Triple("folder:${SmartFolders.OTHER_APPS_ID}", SmartFolders.OTHER_APPS_NAME, "Smart folder"))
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
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                    .clip(MaterialTheme.shapes.small)
                    .background(palette.cardSurfaceElevated)
                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.small)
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
                        ItemsWidgetTokenSmallIcon(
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
            shape = MaterialTheme.shapes.medium,
            colors = launcherOutlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
        ) {
            itemsIndexed(
                items = filteredCandidates,
                key = { idx, item -> "manual_${item.first}_$idx" },
                contentType = { _, _ -> "manual_candidate" }
            ) { _, (tok, lbl, kind) ->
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
                        colors = launcherCheckboxColors(),
                        checked = isChecked,
                        onCheckedChange = {
                            manualTokens = if (it) (manualTokens + tok).distinct() else manualTokens - tok
                        }
                    )
                    ItemsWidgetTokenSmallIcon(
                        token = tok,
                        launcherState = launcherState,
                        appsByKey = appsByKey,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = shortcutIcons,
                        cachedContactPhotos = cachedContactPhotos,
                        iconSize = 22.dp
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

@Composable
internal fun ItemsWidgetEditorDraft.CustomSortOrderSection(
    existing: ItemsWidgetConfig?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifiedAppKeys: List<String>,
    resolvedTitle: String
) {
    val palette = LocalLauncherPalette.current
    val previewBridge = remember(
        launcherState,
        allApps,
        appsByKey,
        appIconByPackage,
        shortcutIcons,
        cachedContactPhotos,
        notifiedAppKeys
    ) {
        BuiltinWidgetBridge(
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
        includeSmartFolders,
        previewBridge
    ) {
        resolveItemsWidgetTiles(
            container = ItemsWidgetConfig(
                id = existing?.id ?: "preview",
                title = resolvedTitle,
                sources = selectedSources,
                maxItems = maxItems,
                manualItemTokens = manualTokens,
                sortMode = ItemsWidgetSortMode.CUSTOM,
                customItemOrder = customItemOrder,
                excludedSources = excludedSources,
                excludeHomeApps = excludeHomeApps,
                excludeFolderItems = excludeFolderItems,
                excludedItemTokens = excludedItemTokens,
                sourceFolderIds = selectedSourceFolderIds,
                includeApps = includeApps,
                includeShortcuts = includeShortcuts,
                includeContacts = includeContacts,
                includeFolders = includeFolders,
                includeSmartFolders = includeSmartFolders
            ),
            bridge = previewBridge,
            applyMaxLimit = false
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                        ItemsWidgetTokenSmallIcon(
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

@Composable
internal fun ItemsWidgetEditorDraft.ExclusionsSection(
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    otherItemsWidgets: List<ItemsWidgetConfig>
) {
    val palette = LocalLauncherPalette.current
    Text(
        text = "Exclusions & deduplication",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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

        if (otherItemsWidgets.isNotEmpty()) {
            Text(
                text = "Exclude specific Items widgets",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                otherItemsWidgets.forEach { other ->
                    val isEx = other.id in excludedContainerIds
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                            .border(
                                width = if (isEx) 1.5.dp else 1.dp,
                                color = if (isEx) palette.danger else palette.borderSubtle,
                                shape = PillShape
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
                            color = if (isEx) palette.onDangerContainer else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val excludableSources = remember(selectedSources) {
            ItemsWidgetSource.entries.filter {
                it != ItemsWidgetSource.MANUAL &&
                    it != ItemsWidgetSource.FOLDER_CONTENTS &&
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
                            .clip(PillShape)
                            .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                            .border(
                                width = if (isEx) 1.5.dp else 1.dp,
                                color = if (isEx) palette.danger else palette.borderSubtle,
                                shape = PillShape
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
                            color = if (isEx) palette.onDangerContainer else palette.textSecondary
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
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
            val excludeCandidates = remember(
                launcherState.folders,
                launcherState.pinnedShortcuts,
                launcherState.cachedContacts,
                allApps
            ) {
                buildList<Triple<String, String, String>> {
                    add(Triple("folder:${SmartFolders.FREQUENT_ID}", SmartFolders.FREQUENT_NAME, "Smart folder"))
                    add(Triple("folder:${SmartFolders.NOTIFICATIONS_ID}", SmartFolders.NOTIFICATIONS_NAME, "Smart folder"))
                    add(Triple("folder:${SmartFolders.OTHER_APPS_ID}", SmartFolders.OTHER_APPS_NAME, "Smart folder"))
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
                    shape = MaterialTheme.shapes.medium,
                    colors = launcherOutlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                if (excludedItemTokens.isNotEmpty()) {
                    TextButton(onClick = { excludedItemTokens = emptyList() }) {
                        Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
            ) {
                itemsIndexed(
                    items = filteredExcludeCandidates,
                    key = { idx, item -> "${item.first}_$idx" },
                    contentType = { _, _ -> "exclude_candidate" }
                ) { _, (tok, lbl, kind) ->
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
                            colors = launcherCheckboxColors(),
                            checked = isHidden,
                            onCheckedChange = { checked ->
                                excludedItemTokens = if (checked) {
                                    (excludedItemTokens + tok).distinct()
                                } else {
                                    excludedItemTokens - tok
                                }
                            }
                        )
                        ItemsWidgetTokenSmallIcon(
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
}

@Composable
internal fun ItemsWidgetEditorDraft.SourceSplitSection() {
    val palette = LocalLauncherPalette.current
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
                ItemsWidgetDefaults.buildBalancedSourceSplit(selectedSources, maxItems)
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
                ItemsWidgetDefaults.rescaleSourceSplitToTotal(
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
                .clip(MaterialTheme.shapes.medium)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                            sourceMaxItems = ItemsWidgetDefaults.buildBalancedSourceSplit(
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
                val qMax = if (maxItems > 0) maxItems else ItemsWidgetDefaults.MAX_MAX_ITEMS
                GridStepperRow(
                    title = if (maxItems == 0 && qVal == 0) "${src.label} (All)" else src.label,
                    value = qVal,
                    min = 0,
                    max = qMax,
                    step = 1,
                    onChange = { nextVal ->
                        sourceMaxItems = ItemsWidgetDefaults.adjustLinkedSourceQuota(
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

@Composable
internal fun ItemsWidgetTokenSmallIcon(
    token: String,
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val iconShape = launcherState.settings.iconShape
    when {
        token.startsWith("app:") -> appsByKey[token.removePrefix("app:")]?.let { app ->
            AppIconImage(
                app = app,
                size = iconSize,
                iconShape = iconShape,
                showNotificationBadge = false
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("shortcut:") -> launcherState.pinnedShortcuts[token.removePrefix("shortcut:")]?.let { sc ->
            PinnedShortcutIcon(
                shortcut = sc,
                icon = shortcutIcons[sc.id],
                parentAppIcon = appIconByPackage[sc.packageName],
                size = iconSize,
                iconShape = iconShape
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("contact:") -> launcherState.cachedContacts[token.removePrefix("contact:")]?.let { c ->
            ContactAvatarIcon(
                displayName = c.displayName,
                photo = cachedContactPhotos[c.lookupKey],
                size = iconSize,
                iconShape = iconShape,
                showBadge = false
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("folder:") -> launcherState.resolveFolder(token.removePrefix("folder:"), appsByKey.keys, notifiedAppKeys = LocalNotifiedAppKeys.current)?.let { f ->
            FolderPreviewIcon(
                folder = f,
                appsByKey = appsByKey,
                isLinked = false,
                size = iconSize,
                iconShape = iconShape,
                showNotificationBadge = false
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}


