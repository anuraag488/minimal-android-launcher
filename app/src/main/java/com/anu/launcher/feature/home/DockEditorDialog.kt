package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.PickerFilterChipStrip
import com.anu.launcher.core.ui.PickerSearchField
import com.anu.launcher.core.ui.PickerSheetHeader
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.core.ui.launcherActionIconRes
import com.anu.launcher.feature.folder.FolderPreviewIcon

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.addDockToken
import com.anu.launcher.data.moveDockToken
import com.anu.launcher.data.removeDockToken
import com.anu.launcher.data.resetDockToDefaults
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DockTokens
import com.anu.launcher.ui.theme.LocalLauncherPalette

private enum class DockEditorTab(val label: String) {
    CURRENT("Order"),
    STYLE("Style"),
    ACTIONS("Actions"),
    ITEMS("Items")
}

private enum class DockItemCategory(val label: String) {
    ALL("All"),
    APPS("Apps"),
    FOLDERS("Folders"),
    SHORTCUTS("Shortcuts"),
    CONTACTS("Contacts")
}

private data class DockCandidate(
    val token: String,
    val title: String,
    val subtitle: String,
    val category: DockItemCategory
)

@Composable
internal fun DockEditorDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    hasLockAccessibility: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val cardShape = MaterialTheme.shapes.medium
    val state = stateHolder.state
    val currentTokens = remember(state.settings.dockTokens) {
        DockTokens.sanitize(state.settings.dockTokens)
    }
    val currentTokenSet = remember(currentTokens) { currentTokens.toSet() }
    val isCustomDock = currentTokens != DockTokens.DEFAULT_TOKENS ||
        state.settings.dockShowBackground ||
        state.settings.dockIconSizePercent != DockAppearanceConfig.DEFAULT_ICON_SIZE_PERCENT

    var activeTab by remember { mutableStateOf(DockEditorTab.CURRENT) }
    var itemCategory by remember { mutableStateOf(DockItemCategory.ALL) }
    var itemSearchQuery by remember { mutableStateOf("") }

    val actionEntries = remember(hasLockAccessibility) {
        buildList {
            add(Triple(DockTokens.DOCK_SEARCH, "Search (A–Z pad)", "Tap to search, swipe up for A–Z pad"))
            add(Triple(DockTokens.DOCK_DRAWER, "App Drawer", "Open full App Drawer"))
            add(Triple(DockTokens.DOCK_SORT, "Sort", "Change App Drawer sort order"))
            add(Triple(DockTokens.DOCK_FILTER, "Filter", "Switch All / Folders / Added / Hidden"))
            add(Triple(DockTokens.DOCK_MENU, "Menu", "Quick actions, Settings & Backup"))
            LauncherActionType.entries.forEach { act ->
                val sub = if (act.needsAccessibility && !hasLockAccessibility) {
                    "${act.subtitle} • Needs Accessibility"
                } else {
                    act.subtitle
                }
                add(Triple(DockTokens.forAction(act), act.label, sub))
            }
            add(Triple(DockTokens.ACTION_NOTIFICATION_HISTORY, "Notification History", "Open searchable notification history log"))
        }
    }

    val allItemCandidates = remember(allApps, state.folders, state.pinnedShortcuts, state.cachedContacts) {
        buildList {
            allApps
                .sortedBy { it.label.lowercase() }
                .forEach { app ->
                    add(DockCandidate(DockTokens.forApp(app.key), app.label, "App", DockItemCategory.APPS))
                }
            state.folders.values
                .filterNot { SmartFolders.isSmartFolder(it.id) }
                .sortedBy { it.name.lowercase() }
                .forEach { f ->
                    add(DockCandidate(DockTokens.forFolder(f.id), f.name, "Folder", DockItemCategory.FOLDERS))
                }
            listOf(
                SmartFolders.FREQUENT_ID to SmartFolders.FREQUENT_NAME,
                SmartFolders.NOTIFICATIONS_ID to SmartFolders.NOTIFICATIONS_NAME,
                SmartFolders.OTHER_APPS_ID to SmartFolders.OTHER_APPS_NAME
            ).forEach { (id, name) ->
                add(DockCandidate(DockTokens.forFolder(id), name, "Smart Folder", DockItemCategory.FOLDERS))
            }
            state.pinnedShortcuts.values
                .sortedBy { it.label.lowercase() }
                .forEach { sc ->
                    add(DockCandidate(DockTokens.forShortcut(sc.id), sc.label, "Shortcut", DockItemCategory.SHORTCUTS))
                }
            state.cachedContacts.values
                .sortedBy { it.displayName.lowercase() }
                .forEach { c ->
                    add(DockCandidate(DockTokens.forContact(c.lookupKey), c.displayName, "Contact", DockItemCategory.CONTACTS))
                }
        }
    }

    val filteredItemCandidates = remember(allItemCandidates, itemCategory, itemSearchQuery) {
        val byCat = if (itemCategory == DockItemCategory.ALL) {
            allItemCandidates
        } else {
            allItemCandidates.filter { it.category == itemCategory }
        }
        val q = itemSearchQuery.trim()
        if (q.isEmpty()) {
            byCat
        } else {
            byCat
                .mapNotNull { item ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(item.title, "", q)
                    if (rank >= 0) item to rank else null
                }
                .sortedWith(compareBy<Pair<DockCandidate, Int>> { it.second }.thenBy { it.first.title.lowercase() })
                .map { it.first }
        }
    }

    fun toggleDockToken(token: String, label: String) {
        if (token in currentTokenSet) {
            if (!stateHolder.removeDockToken(token)) {
                onShowToast("Keep at least 1 button on the dock")
            }
        } else {
            if (!stateHolder.addDockToken(token)) {
                onShowToast("Dock limit (${DockTokens.MAX_TOKENS} buttons) reached")
            } else {
                onShowToast("Added $label to dock")
            }
        }
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            PickerSheetHeader(
                title = "Customize Dock",
                subtitle = "${currentTokens.size}/${DockTokens.MAX_TOKENS} buttons • Reorder or add Actions & Items",
                onClose = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingsSegmentedOptionRow(
                options = DockEditorTab.entries,
                selected = activeTab,
                labelOf = { tab ->
                    if (tab == DockEditorTab.CURRENT) "${tab.label} (${currentTokens.size})" else tab.label
                },
                onSelect = { activeTab = it }
            )

            Spacer(modifier = Modifier.height(10.dp))

            when (activeTab) {
                DockEditorTab.CURRENT -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = currentTokens,
                            key = { _, tok -> tok },
                            contentType = { _, _ -> "dock_token_row" }
                        ) { idx, token ->
                            val (label, subtitle) = describeDockToken(token, state, appsByKey)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, cardShape)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DockTokenPreviewIcon(
                                    token = token,
                                    state = state,
                                    appsByKey = appsByKey,
                                    appIconByPackage = appIconByPackage,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { stateHolder.moveDockToken(token, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move $label left",
                                        tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { stateHolder.moveDockToken(token, +1) },
                                    enabled = idx < currentTokens.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move $label right",
                                        tint = if (idx < currentTokens.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (!stateHolder.removeDockToken(token)) {
                                            onShowToast("Keep at least 1 button on the dock")
                                        }
                                    },
                                    enabled = currentTokens.size > 1,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Remove $label",
                                        tint = if (currentTokens.size > 1) palette.danger else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                DockEditorTab.STYLE -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingToggleRow(
                            title = "Dock background",
                            subtitle = "Show a rounded card backdrop behind dock buttons",
                            checked = state.settings.dockShowBackground,
                            onCheckedChange = { enabled ->
                                stateHolder.updateSettings { copy(dockShowBackground = enabled) }
                            }
                        )
                        SettingSliderRow(
                            title = "Dock icon size",
                            subtitle = "Scale dock buttons and pinned item icons",
                            value = state.settings.dockIconSizePercent,
                            min = DockAppearanceConfig.MIN_ICON_SIZE_PERCENT,
                            max = DockAppearanceConfig.MAX_ICON_SIZE_PERCENT,
                            step = DockAppearanceConfig.ICON_SIZE_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { pct ->
                                stateHolder.updateSettings {
                                    copy(dockIconSizePercent = DockAppearanceConfig.sanitizeIconSizePercent(pct))
                                }
                            }
                        )
                    }
                }

                DockEditorTab.ACTIONS -> {
                    if (!hasLockAccessibility) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(palette.primaryContainer.copy(alpha = 0.55f))
                                .border(0.75.dp, palette.primary.copy(alpha = 0.45f), cardShape)
                                .clickable(onClick = onOpenAccessibilitySettings)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Enable Accessibility for Lock Screen, Shade & Recents",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Enable",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(actionEntries, key = { it.first }, contentType = { "dock_action" }) { (token, title, subtitle) ->
                            val isAdded = token in currentTokenSet
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(if (isAdded) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (isAdded) 1.dp else 0.75.dp,
                                        color = if (isAdded) palette.primary else palette.borderSubtle,
                                        shape = cardShape
                                    )
                                    .clickable { toggleDockToken(token, title) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DockTokenPreviewIcon(
                                    token = token,
                                    state = state,
                                    appsByKey = appsByKey,
                                    appIconByPackage = appIconByPackage,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    painter = painterResource(if (isAdded) R.drawable.ic_check else R.drawable.ic_add),
                                    contentDescription = if (isAdded) "Remove $title" else "Add $title",
                                    tint = if (isAdded) palette.primary else palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                DockEditorTab.ITEMS -> {
                    PickerSearchField(
                        query = itemSearchQuery,
                        onQueryChange = { itemSearchQuery = it },
                        placeholder = "Search apps, folders, shortcuts, contacts…"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PickerFilterChipStrip(
                        options = DockItemCategory.entries,
                        selected = itemCategory,
                        labelOf = { it.label },
                        onSelect = { itemCategory = it }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredItemCandidates, key = { it.token }, contentType = { "dock_candidate" }) { candidate ->
                            val isAdded = candidate.token in currentTokenSet
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(if (isAdded) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (isAdded) 1.dp else 0.75.dp,
                                        color = if (isAdded) palette.primary else palette.borderSubtle,
                                        shape = cardShape
                                    )
                                    .clickable { toggleDockToken(candidate.token, candidate.title) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DockTokenPreviewIcon(
                                    token = candidate.token,
                                    state = state,
                                    appsByKey = appsByKey,
                                    appIconByPackage = appIconByPackage,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = candidate.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    painter = painterResource(if (isAdded) R.drawable.ic_check else R.drawable.ic_add),
                                    contentDescription = if (isAdded) "Remove ${candidate.title}" else "Add ${candidate.title}",
                                    tint = if (isAdded) palette.primary else palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCustomDock) {
                    TextButton(onClick = {
                        stateHolder.resetDockToDefaults()
                        onShowToast("Dock reset to defaults")
                    }) {
                        Text("Reset defaults", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun describeDockToken(
    token: String,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>
): Pair<String, String> = when {
    token == DockTokens.DOCK_SEARCH -> "Search (A–Z pad)" to "Dock control"
    token == DockTokens.DOCK_DRAWER -> "App Drawer" to "Dock control"
    token == DockTokens.DOCK_SORT -> "Sort" to "Dock control"
    token == DockTokens.DOCK_FILTER -> "Filter" to "Dock control"
    token == DockTokens.DOCK_MENU -> "Menu" to "Dock control"
    token == DockTokens.ACTION_NOTIFICATION_HISTORY -> "Notification History" to "Launcher action"
    DockTokens.actionFrom(token) != null -> {
        val act = DockTokens.actionFrom(token)!!
        act.label to "Launcher action"
    }
    DockTokens.appKeyFrom(token) != null -> {
        val ak = DockTokens.appKeyFrom(token)!!
        (appsByKey[ak]?.label ?: state.rememberedAppLabels[ak] ?: "App") to "App"
    }
    DockTokens.folderIdFrom(token) != null -> {
        val fid = DockTokens.folderIdFrom(token)!!
        val name = state.resolveFolder(fid, appsByKey.keys)?.name ?: "Folder"
        name to if (SmartFolders.isSmartFolder(fid)) "Smart Folder" else "Folder"
    }
    DockTokens.shortcutIdFrom(token) != null -> {
        val sid = DockTokens.shortcutIdFrom(token)!!
        (state.pinnedShortcuts[sid]?.label ?: "Shortcut") to "Shortcut"
    }
    DockTokens.contactLookupKeyFrom(token) != null -> {
        val lk = DockTokens.contactLookupKeyFrom(token)!!
        (state.cachedContacts[lk]?.displayName ?: "Contact") to "Contact"
    }
    else -> token to "Item"
}

@Composable
private fun DockTokenPreviewIcon(
    token: String,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>
) {
    val palette = LocalLauncherPalette.current
    val iconShape = state.settings.iconShape
    val plateShape = remember(iconShape) { iconComposeShape(iconShape) }

    @Composable
    fun actionIconPlate(iconRes: Int) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(plateShape)
                .background(palette.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = palette.onPrimaryContainer,
                modifier = Modifier.size(17.dp)
            )
        }
    }

    when {
        token == DockTokens.DOCK_SEARCH -> actionIconPlate(R.drawable.ic_search)
        token == DockTokens.DOCK_DRAWER -> actionIconPlate(R.drawable.ic_apps)
        token == DockTokens.DOCK_SORT -> actionIconPlate(R.drawable.ic_sort)
        token == DockTokens.DOCK_FILTER -> actionIconPlate(R.drawable.ic_filter_list)
        token == DockTokens.DOCK_MENU -> actionIconPlate(R.drawable.ic_more_vert)
        token == DockTokens.ACTION_NOTIFICATION_HISTORY -> actionIconPlate(R.drawable.ic_history)
        DockTokens.actionFrom(token) != null -> actionIconPlate(launcherActionIconRes(DockTokens.actionFrom(token)!!))
        DockTokens.appKeyFrom(token) != null -> {
            val app = appsByKey[DockTokens.appKeyFrom(token)!!]
            if (app != null) {
                AppIconImage(app = app, size = 32.dp, iconShape = iconShape)
            } else {
                actionIconPlate(R.drawable.ic_apps)
            }
        }
        DockTokens.folderIdFrom(token) != null -> {
            val fid = DockTokens.folderIdFrom(token)!!
            val folder = state.resolveFolder(fid, appsByKey.keys)
            if (folder != null) {
                FolderPreviewIcon(
                    folder = folder,
                    appsByKey = appsByKey,
                    isLinked = state.isFolderLinked(fid),
                    size = 32.dp,
                    iconShape = iconShape,
                    pinnedShortcuts = state.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = state.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos
                )
            } else {
                actionIconPlate(R.drawable.ic_folder)
            }
        }
        DockTokens.shortcutIdFrom(token) != null -> {
            val sc = state.pinnedShortcuts[DockTokens.shortcutIdFrom(token)!!]
            if (sc != null) {
                PinnedShortcutIcon(
                    shortcut = sc,
                    icon = shortcutIcons[sc.id],
                    parentAppIcon = appIconByPackage[sc.packageName],
                    size = 32.dp,
                    iconShape = iconShape
                )
            } else {
                actionIconPlate(R.drawable.ic_shortcut)
            }
        }
        DockTokens.contactLookupKeyFrom(token) != null -> {
            val c = state.cachedContacts[DockTokens.contactLookupKeyFrom(token)!!]
            if (c != null) {
                ContactAvatarIcon(
                    displayName = c.displayName,
                    photo = cachedContactPhotos[c.lookupKey],
                    size = 32.dp,
                    iconShape = iconShape
                )
            } else {
                actionIconPlate(R.drawable.ic_person)
            }
        }
        else -> actionIconPlate(R.drawable.ic_apps)
    }
}
