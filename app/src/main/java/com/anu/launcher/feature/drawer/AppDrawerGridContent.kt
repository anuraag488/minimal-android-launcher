package com.anu.launcher.feature.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.PillShape

/**
 * Full [LazyGridScope] body for [AppDrawerOverlay], covering Hidden, Folders, Added, A–Z jump,
 * Search, Sorted, Smart sectioned browsing, and the Private Space card.
 */
internal fun LazyGridScope.appDrawerGridContent(
    cols: Int,
    data: AppDrawerOverlayData,
    catalog: AppDrawerCatalogData,
    gridCtx: DrawerGridRenderContext,
    palette: LauncherPalette,
    sectionHeaderCornerRadius: Dp,
    isWorkTabBrowsing: Boolean,
    showContactsPermissionBanner: Boolean,
    showPrivateSpaceCard: Boolean,
    privateProfile: DeviceProfileInfo?,
    privateApps: List<AppInfo>,
    onToggleProfileQuietMode: ((Long, Boolean) -> Unit)?,
    onOpenPrivateSpaceSettings: (() -> Unit)?,
    onLongPressProfileApp: ((AppInfo) -> Unit)?,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?
) {
    val state = gridCtx.state
    val actions = gridCtx.actions
    val appIconByPackage = gridCtx.appIconByPackage
    val iconShape = gridCtx.iconShape
    val clearSearchFocus = gridCtx.clearSearchFocus

    when {
        data.filterMode == DrawerFilterMode.HIDDEN -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "hidden_banner",
                iconRes = R.drawable.ic_visibility_off,
                title = "Hidden items (${catalog.filteredHiddenFolders.size + catalog.filteredHiddenTiles.size})",
                actionLabel = "Back",
                onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredHiddenFolders.isEmpty() && catalog.filteredHiddenTiles.isEmpty()) {
                sharedDrawerEmptyNoticeItem(
                    cols = cols,
                    key = "hidden_empty",
                    title = if (catalog.isSearching) "No matching hidden items" else "No hidden items",
                    subtitle = "Long-press an app, folder, shortcut, or contact in App Drawer to hide it"
                )
            } else {
                drawerFolderGridItems(catalog.filteredHiddenFolders, "hidden_folder_", "hidden_folder:", gridCtx)
                drawerTileGridItems(catalog.filteredHiddenTiles, "hidden_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        data.filterMode == DrawerFilterMode.FOLDERS -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "folders_banner",
                iconRes = R.drawable.ic_folder,
                title = "Folders (${catalog.filteredFolders.size})",
                actionLabel = "Back",
                onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredFolders.isEmpty()) {
                sharedDrawerEmptyNoticeItem(
                    cols = cols,
                    key = "folders_empty",
                    title = if (catalog.isSearching) "No matching folders" else "No folders created yet",
                    subtitle = "Create folders from the 3-dot menu or drag apps together on Home"
                )
            } else if (state.settings.drawerViewType == DrawerViewType.APP_LIBRARY) {
                drawerAppLibraryFolderItems(catalog.filteredFolders, cols, "filter_applib_", "folder:", gridCtx)
            } else {
                drawerFolderGridItems(catalog.filteredFolders, "filter_folder_", "folder:", gridCtx)
            }
        }

        data.filterMode == DrawerFilterMode.ADDED -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "added_banner",
                iconRes = R.drawable.ic_shortcut,
                title = "Added Shortcuts & Contacts (${catalog.filteredAddedTiles.size})",
                actionLabel = "Back",
                onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredAddedTiles.isEmpty()) {
                sharedDrawerEmptyNoticeItem(
                    cols = cols,
                    key = "added_empty",
                    title = if (catalog.isSearching) "No matching added items" else "No shortcuts or contacts added",
                    subtitle = "Add shortcuts or contacts from the 3-dot menu"
                )
            } else {
                drawerTileGridItems(catalog.filteredAddedTiles, "added_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        catalog.azResult != null -> {
            val az = catalog.azResult
            item(span = { GridItemSpan(cols) }, key = "az_banner") {
                val azBannerShape = MaterialTheme.shapes.medium
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(azBannerShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, azBannerShape)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = az.letter,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val parts = buildList {
                            if (az.startsWith.isNotEmpty()) add("${az.startsWith.size} starting")
                            if (az.contains.isNotEmpty()) add("${az.contains.size} containing")
                        }
                        Text(
                            text = parts.joinToString(" • ").ifEmpty { "No matches" },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.pillBackground)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable { actions.onSelectAzLetter(null) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (az.startsWith.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "az_hdr_starts",
                    title = "Starts with ${az.letter}",
                    titleColor = palette.primary,
                    cornerRadius = sectionHeaderCornerRadius
                )
                drawerTileGridItems(az.startsWith, "az_starts_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
            if (az.contains.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "az_hdr_contains",
                    title = "Contains ${az.letter}",
                    titleColor = palette.textSecondary,
                    cornerRadius = sectionHeaderCornerRadius
                )
                drawerTileGridItems(az.contains, "az_contains_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        catalog.isSearching -> {
            if (catalog.searchMatchingFolders.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "search_hdr_folders",
                    title = "Folders",
                    titleColor = palette.primary,
                    cornerRadius = sectionHeaderCornerRadius
                )
                drawerFolderGridItems(catalog.searchMatchingFolders, "search_folder_", "folder:", gridCtx)
            }

            if (catalog.searchMatchingTiles.isNotEmpty()) {
                if (catalog.searchMatchingFolders.isNotEmpty()) {
                    sharedDrawerSectionHeaderItem(
                        cols = cols,
                        key = "search_hdr_items",
                        title = "Apps & Items",
                        titleColor = palette.textSecondary,
                        cornerRadius = sectionHeaderCornerRadius
                    )
                }
                drawerTileGridItems(catalog.searchMatchingTiles, "search_", DrawerBoundsSection.DEFAULT, gridCtx)
            }

            if (catalog.visibleAppShortcuts.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "search_hdr_shortcuts",
                    title = "Shortcuts",
                    titleColor = palette.primary,
                    cornerRadius = sectionHeaderCornerRadius
                )
                items(
                    items = catalog.visibleAppShortcuts,
                    key = { "sc_res_${it.packageName}_${it.shortcutInfo.id}" },
                    span = { GridItemSpan(cols) },
                    contentType = { "shortcut_search_row" }
                ) { shortcutItem ->
                    AppShortcutSearchResultRow(
                        shortcut = shortcutItem,
                        parentAppIcon = appIconByPackage[shortcutItem.packageName],
                        iconShape = iconShape,
                        onLaunch = {
                            clearSearchFocus()
                            actions.onLaunchAvailableShortcut(shortcutItem)
                        },
                        onPin = {
                            clearSearchFocus()
                            actions.onPinAvailableShortcut(shortcutItem)
                        },
                        onStartDrag = { payload, startPos ->
                            keyboardController?.hide()
                            actions.onStartDrag(payload, startPos)
                        },
                        onEndDrag = actions.onEndDrag
                    )
                }
            }

            if (catalog.visibleContacts.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "search_hdr_contacts",
                    title = "Contacts",
                    titleColor = palette.secondary,
                    cornerRadius = sectionHeaderCornerRadius
                )
                items(
                    items = catalog.visibleContacts,
                    key = { "contact_res_${it.lookupKey}" },
                    span = { GridItemSpan(cols) },
                    contentType = { "contact_search_row" }
                ) { contact ->
                    ContactSearchResultRow(
                        contact = contact,
                        iconShape = iconShape,
                        onOpen = {
                            clearSearchFocus()
                            actions.onOpenContact(contact.toCachedContact())
                        },
                        onDial = {
                            clearSearchFocus()
                            actions.onDialContact(contact.toCachedContact())
                        },
                        onMessage = {
                            clearSearchFocus()
                            actions.onMessageContact(contact.toCachedContact())
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onLongPressContact(contact.toCachedContact())
                        },
                        onStartDrag = { payload, startPos ->
                            keyboardController?.hide()
                            actions.onStartDrag(payload, startPos)
                        },
                        onEndDrag = actions.onEndDrag
                    )
                }
            } else if (showContactsPermissionBanner) {
                item(span = { GridItemSpan(cols) }, key = "contacts_perm_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                            .clickable(onClick = actions.onRequestContactsPermission)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_person),
                                contentDescription = null,
                                tint = palette.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Allow Contacts access to search people",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = actions.onRequestContactsPermission,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                        }
                    }
                }
            }
        }

        state.settings.drawerSortMode != DrawerSortMode.SMART || isWorkTabBrowsing -> {
            if (!isWorkTabBrowsing && state.settings.drawerSortMode != DrawerSortMode.SMART) {
                sharedDrawerBannerItem(
                    cols = cols,
                    key = "browse_sorted_banner",
                    iconRes = R.drawable.ic_sort,
                    title = "All Apps • ${state.settings.drawerSortMode.label}",
                    actionLabel = "Smart",
                    onAction = { actions.onSelectSortMode(DrawerSortMode.SMART) }
                )
            }
            drawerTileGridItems(catalog.sortedBrowseTiles, "sorted_", DrawerBoundsSection.DEFAULT, gridCtx)
        }

        else -> {
            val showHeaders = state.settings.showDrawerSections
            val isAppLibraryView = state.settings.drawerViewType == DrawerViewType.APP_LIBRARY
            val hiddenSections = state.settings.hiddenDrawerSections.toSet()
            val visibleSections = DrawerBrowseSection.sanitizeOrder(state.settings.drawerSectionOrder)
                .filterNot { it in hiddenSections }
            val foldersHidden = DrawerBrowseSection.FOLDERS in hiddenSections
            val nonEmptyCount = visibleSections.count { sec ->
                when (sec) {
                    DrawerBrowseSection.NOTIFICATIONS -> catalog.notifiedTiles.isNotEmpty()
                    DrawerBrowseSection.FAVOURITES -> catalog.favouriteTiles.isNotEmpty()
                    DrawerBrowseSection.FREQUENT -> catalog.frequentTiles.isNotEmpty()
                    DrawerBrowseSection.NEWLY_INSTALLED -> catalog.newlyInstalledTiles.isNotEmpty()
                    DrawerBrowseSection.FOLDERS -> catalog.browseFolders.isNotEmpty()
                    DrawerBrowseSection.APPS -> catalog.uncategorizedTiles.isNotEmpty()
                }
            }

            if (nonEmptyCount == 0) {
                sharedDrawerEmptyNoticeItem(
                    cols = cols,
                    key = "drawer_all_sections_hidden",
                    title = "No visible App Drawer sections",
                    subtitle = "Enable or unhide sections in Menu → Drawer sections"
                )
            } else if (!showHeaders && !isAppLibraryView) {
                val seenKeys = HashSet<String>()
                val orderedFlatTiles = buildList<DrawerTile> {
                    fun appendUnique(list: List<DrawerTile>) {
                        list.forEach { t -> if (seenKeys.add(t.stableKey)) add(t) }
                    }
                    visibleSections.forEach { sec ->
                        when (sec) {
                            DrawerBrowseSection.NEWLY_INSTALLED -> appendUnique(catalog.newlyInstalledTiles)
                            DrawerBrowseSection.NOTIFICATIONS -> appendUnique(catalog.notifiedTiles)
                            DrawerBrowseSection.FAVOURITES -> appendUnique(catalog.favouriteTiles)
                            DrawerBrowseSection.FREQUENT -> appendUnique(catalog.frequentTiles)
                            DrawerBrowseSection.FOLDERS -> appendUnique(catalog.browseFolders.map { DrawerTile.FolderTile(it) })
                            DrawerBrowseSection.APPS -> appendUnique(catalog.uncategorizedTiles)
                        }
                    }
                }
                drawerTileGridItems(orderedFlatTiles, "flat_", DrawerBoundsSection.DEFAULT, gridCtx)
            } else {
                val flatSeenKeys = if (!showHeaders) HashSet<String>() else null
                fun filterFlat(list: List<DrawerTile>): List<DrawerTile> =
                    if (flatSeenKeys == null) list else list.filter { flatSeenKeys.add(it.stableKey) }

                visibleSections.forEach { section ->
                    when (section) {
                        DrawerBrowseSection.NEWLY_INSTALLED -> {
                            val items = filterFlat(catalog.newlyInstalledTiles)
                            if (items.isNotEmpty()) {
                                if (showHeaders) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_newly_installed",
                                        title = "Newly Installed",
                                        titleColor = palette.secondary,
                                        cornerRadius = sectionHeaderCornerRadius
                                    )
                                }
                                drawerTileGridItems(items, "new_", DrawerBoundsSection.NEWLY_INSTALLED, gridCtx)
                            }
                        }

                        DrawerBrowseSection.NOTIFICATIONS -> {
                            val items = filterFlat(catalog.notifiedTiles)
                            if (items.isNotEmpty()) {
                                if (showHeaders) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_notifications",
                                        title = "Notifications (${items.size})",
                                        titleColor = palette.primary,
                                        cornerRadius = sectionHeaderCornerRadius
                                    )
                                }
                                drawerTileGridItems(items, "notif_", DrawerBoundsSection.NOTIFIED, gridCtx)
                            }
                        }

                        DrawerBrowseSection.FAVOURITES -> {
                            val items = filterFlat(catalog.favouriteTiles)
                            if (items.isNotEmpty()) {
                                if (showHeaders) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_favourites",
                                        title = "Favourites",
                                        titleColor = palette.primary,
                                        cornerRadius = sectionHeaderCornerRadius,
                                        trailing = if (catalog.hasReorderableFavourites && !state.settings.lockLayoutEditing) {
                                            {
                                                Text(
                                                    text = "Reorder",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.primary,
                                                    modifier = Modifier
                                                        .clip(PillShape)
                                                        .clickable(onClick = actions.onReorderFavourites)
                                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                                drawerTileGridItems(items, "fav_", DrawerBoundsSection.PINNED, gridCtx)
                            }
                        }

                        DrawerBrowseSection.FREQUENT -> {
                            val items = filterFlat(catalog.frequentTiles)
                            if (items.isNotEmpty()) {
                                if (showHeaders) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_frequent",
                                        title = "Frequent",
                                        titleColor = palette.primary,
                                        cornerRadius = sectionHeaderCornerRadius,
                                        trailing = {
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                modifier = Modifier
                                                    .clip(PillShape)
                                                    .clickable(onClick = actions.onClearUsageSuggestions)
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    )
                                }
                                drawerTileGridItems(items, "frequent_", DrawerBoundsSection.FREQUENT, gridCtx)
                            }
                        }

                        DrawerBrowseSection.FOLDERS -> {
                            val foldersList = if (flatSeenKeys == null) {
                                catalog.browseFolders
                            } else {
                                catalog.browseFolders.filter { flatSeenKeys.add("folder_${it.id}") }
                            }
                            if (foldersList.isNotEmpty()) {
                                if (showHeaders) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_folders",
                                        title = if (isAppLibraryView) "App Library" else "Folders",
                                        titleColor = palette.textSecondary,
                                        cornerRadius = sectionHeaderCornerRadius
                                    )
                                }
                                if (isAppLibraryView) {
                                    drawerAppLibraryFolderItems(foldersList, cols, "drawer_applib_", "folder:", gridCtx)
                                } else {
                                    drawerFolderGridItems(foldersList, "drawer_folder_", "folder:", gridCtx)
                                }
                            }
                        }

                        DrawerBrowseSection.APPS -> {
                            val items = filterFlat(catalog.uncategorizedTiles)
                            if (items.isNotEmpty()) {
                                if (showHeaders && nonEmptyCount > 1) {
                                    sharedDrawerSectionHeaderItem(
                                        cols = cols,
                                        key = "drawer_hdr_apps",
                                        title = if (state.settings.showOtherAppsFolderInDrawer && !foldersHidden) "Shortcuts & Contacts" else "Apps",
                                        titleColor = palette.textSecondary,
                                        cornerRadius = sectionHeaderCornerRadius
                                    )
                                }
                                drawerTileGridItems(items, "app_", DrawerBoundsSection.DEFAULT, gridCtx)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivateSpaceCard && privateProfile != null) {
        item(
            key = "private_space_${privateProfile.serialNumber}",
            span = { GridItemSpan(cols) }
        ) {
            PrivateSpaceDrawerCard(
                profile = privateProfile,
                privateApps = privateApps,
                columns = cols,
                iconShape = iconShape,
                onToggleLock = { lock ->
                    onToggleProfileQuietMode?.invoke(privateProfile.serialNumber, lock)
                },
                onOpenSettings = { onOpenPrivateSpaceSettings?.invoke() },
                onLaunchApp = { app ->
                    clearSearchFocus()
                    actions.onLaunchApp(app)
                },
                onLongPressApp = onLongPressProfileApp
            )
        }
    }
}
