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
import com.anu.launcher.core.ui.TokenBarReorderRow
import com.anu.launcher.core.ui.TokenBarResetDoneFooter
import com.anu.launcher.core.ui.TokenBarSelectableRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.ui.R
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
                            TokenBarReorderRow(
                                title = label,
                                subtitle = subtitle,
                                cardShape = cardShape,
                                canMoveUp = idx > 0,
                                canMoveDown = idx < currentTokens.lastIndex,
                                canRemove = currentTokens.size > 1,
                                onMoveUp = { stateHolder.moveDockToken(token, -1) },
                                onMoveDown = { stateHolder.moveDockToken(token, +1) },
                                onRemove = {
                                    if (!stateHolder.removeDockToken(token)) {
                                        onShowToast("Keep at least 1 button on the dock")
                                    }
                                },
                                moveUpDescription = "Move $label left",
                                moveDownDescription = "Move $label right",
                                removeDescription = "Remove $label"
                            ) {
                                DockTokenPreviewIcon(token, state, appsByKey, appIconByPackage, shortcutIcons, cachedContactPhotos)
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
                            TokenBarSelectableRow(
                                title = title,
                                subtitle = subtitle,
                                selected = token in currentTokenSet,
                                cardShape = cardShape,
                                onClick = { toggleDockToken(token, title) }
                            ) {
                                DockTokenPreviewIcon(token, state, appsByKey, appIconByPackage, shortcutIcons, cachedContactPhotos)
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
                            TokenBarSelectableRow(
                                title = candidate.title,
                                subtitle = candidate.subtitle,
                                selected = candidate.token in currentTokenSet,
                                cardShape = cardShape,
                                verticalPadding = 7.dp,
                                onClick = { toggleDockToken(candidate.token, candidate.title) }
                            ) {
                                DockTokenPreviewIcon(candidate.token, state, appsByKey, appIconByPackage, shortcutIcons, cachedContactPhotos)
                            }
                        }
                    }
                }
            }

            TokenBarResetDoneFooter(
                showReset = isCustomDock,
                resetLabel = "Reset defaults",
                onReset = {
                    stateHolder.resetDockToDefaults()
                    onShowToast("Dock reset to defaults")
                },
                onDone = onDismiss
            )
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
    else -> DockTokens.actionFrom(token)?.let { act ->
        act.label to "Launcher action"
    } ?: DockTokens.appKeyFrom(token)?.let { ak ->
        (appsByKey[ak]?.label ?: state.rememberedAppLabels[ak] ?: "App") to "App"
    } ?: DockTokens.folderIdFrom(token)?.let { fid ->
        val name = state.resolveFolder(fid, appsByKey.keys)?.name ?: "Folder"
        name to if (SmartFolders.isSmartFolder(fid)) "Smart Folder" else "Folder"
    } ?: DockTokens.shortcutIdFrom(token)?.let { sid ->
        (state.pinnedShortcuts[sid]?.label ?: "Shortcut") to "Shortcut"
    } ?: DockTokens.contactLookupKeyFrom(token)?.let { lk ->
        (state.cachedContacts[lk]?.displayName ?: "Contact") to "Contact"
    } ?: (token to "Item")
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
        else -> {
            val action = DockTokens.actionFrom(token)
            val appKey = if (action == null) DockTokens.appKeyFrom(token) else null
            val folderId = if (action == null && appKey == null) DockTokens.folderIdFrom(token) else null
            val shortcutId = if (action == null && appKey == null && folderId == null) DockTokens.shortcutIdFrom(token) else null
            val contactLookupKey = if (action == null && appKey == null && folderId == null && shortcutId == null) {
                DockTokens.contactLookupKeyFrom(token)
            } else {
                null
            }
            when {
                action != null -> actionIconPlate(launcherActionIconRes(action))
                appKey != null -> {
                    val app = appsByKey[appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 32.dp, iconShape = iconShape)
                    } else {
                        actionIconPlate(R.drawable.ic_apps)
                    }
                }
                folderId != null -> {
                    val folder = state.resolveFolder(folderId, appsByKey.keys)
                    if (folder != null) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folderId),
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
                shortcutId != null -> {
                    val sc = state.pinnedShortcuts[shortcutId]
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
                contactLookupKey != null -> {
                    val c = state.cachedContacts[contactLookupKey]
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
    }
}
