package com.anu.launcher.feature.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.PillShape

/**
 * Unified [LazyGridScope] engine shared by both [AppDrawerOverlay] and
 * [EmbeddedAppDrawerWidgetCard], covering Hidden, Folders, Added, A–Z jump,
 * Search, Sorted, Smart sectioned browsing, and the optional Private Space card.
 */
internal fun LazyGridScope.appDrawerGridContent(
    cols: Int,
    filterMode: DrawerFilterMode,
    catalog: AppDrawerCatalogData,
    gridCtx: DrawerGridRenderContext,
    palette: LauncherPalette,
    sectionHeaderCornerRadius: Dp,
    compact: Boolean = false,
    keyNamespace: String = "",
    isWorkTabBrowsing: Boolean = false,
    showContactsPermissionBanner: Boolean = false,
    showEmptySearchNotice: Boolean = false,
    showEmptySectionsNotice: Boolean = true,
    showPrivateSpaceCard: Boolean = false,
    privateProfile: DeviceProfileInfo? = null,
    privateApps: List<AppInfo> = emptyList(),
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onReorderFavourites: (() -> Unit)? = null,
    onClearUsageSuggestions: (() -> Unit)? = null,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onDialContact: (CachedContact) -> Unit,
    onMessageContact: (CachedContact) -> Unit,
    onLongClickSearchContact: (CachedContact) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onStartSearchItemDrag: (DragPayload, Offset) -> Unit,
    onToggleProfileQuietMode: ((Long, Boolean) -> Unit)? = null,
    onOpenPrivateSpaceSettings: (() -> Unit)? = null,
    onLongPressProfileApp: ((AppInfo) -> Unit)? = null,
    haptic: HapticFeedback
) {
    val state = gridCtx.state
    val appIconByPackage = gridCtx.appIconByPackage
    val iconShape = gridCtx.iconShape
    val clearSearchFocus = gridCtx.clearSearchFocus

    when {
        filterMode == DrawerFilterMode.HIDDEN -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "${keyNamespace}hidden_banner",
                iconRes = R.drawable.ic_visibility_off,
                title = "Hidden items (${catalog.filteredHiddenFolders.size + catalog.filteredHiddenTiles.size})",
                actionLabel = "Back",
                compact = compact,
                onAction = { onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredHiddenFolders.isEmpty() && catalog.filteredHiddenTiles.isEmpty()) {
                sharedDrawerEmptyNoticeItem(
                    cols = cols,
                    key = "${keyNamespace}hidden_empty",
                    title = if (catalog.isSearching) "No matching hidden items" else "No hidden items",
                    subtitle = "Long-press an app, folder, shortcut, or contact in App Drawer to hide it"
                )
            } else {
                drawerFolderGridItems(catalog.filteredHiddenFolders, "${keyNamespace}hidden_folder_", "hidden_folder:", gridCtx)
                drawerTileGridItems(catalog.filteredHiddenTiles, "${keyNamespace}hidden_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        filterMode == DrawerFilterMode.FOLDERS -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "${keyNamespace}folders_banner",
                iconRes = R.drawable.ic_folder,
                title = "Folders (${catalog.filteredFolders.size})",
                actionLabel = "Back",
                compact = compact,
                onAction = { onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredFolders.isEmpty()) {
                if (!compact) {
                    sharedDrawerEmptyNoticeItem(
                        cols = cols,
                        key = "${keyNamespace}folders_empty",
                        title = if (catalog.isSearching) "No matching folders" else "No folders created yet",
                        subtitle = "Create folders from the 3-dot menu or drag apps together on Home"
                    )
                }
            } else if (state.settings.drawerViewType == DrawerViewType.APP_LIBRARY) {
                drawerAppLibraryFolderItems(catalog.filteredFolders, cols, "${keyNamespace}filter_applib_", "folder:", gridCtx)
            } else {
                drawerFolderGridItems(catalog.filteredFolders, "${keyNamespace}filter_folder_", "folder:", gridCtx)
            }
        }

        filterMode == DrawerFilterMode.ADDED -> {
            sharedDrawerBannerItem(
                cols = cols,
                key = "${keyNamespace}added_banner",
                iconRes = R.drawable.ic_shortcut,
                title = if (compact) "Added (${catalog.filteredAddedTiles.size})" else "Added Shortcuts & Contacts (${catalog.filteredAddedTiles.size})",
                actionLabel = "Back",
                compact = compact,
                onAction = { onSelectFilterMode(DrawerFilterMode.ALL) }
            )
            if (catalog.filteredAddedTiles.isEmpty()) {
                if (!compact) {
                    sharedDrawerEmptyNoticeItem(
                        cols = cols,
                        key = "${keyNamespace}added_empty",
                        title = if (catalog.isSearching) "No matching added items" else "No shortcuts or contacts added",
                        subtitle = "Add shortcuts or contacts from the 3-dot menu"
                    )
                }
            } else {
                drawerTileGridItems(catalog.filteredAddedTiles, "${keyNamespace}added_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        catalog.azResult != null -> {
            val az = catalog.azResult
            if (compact) {
                sharedDrawerBannerItem(
                    cols = cols,
                    key = "${keyNamespace}az_banner",
                    iconRes = R.drawable.ic_search,
                    title = "Letter ${az.letter}",
                    actionLabel = "Clear",
                    compact = true,
                    onAction = { onSelectAzLetter(null) }
                )
            } else {
                item(span = { GridItemSpan(cols) }, key = "${keyNamespace}az_banner") {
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
                                .clickable { onSelectAzLetter(null) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (az.startsWith.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "${keyNamespace}az_hdr_starts",
                    title = "Starts with ${az.letter}",
                    titleColor = palette.primary,
                    cornerRadius = sectionHeaderCornerRadius,
                    compact = compact
                )
                drawerTileGridItems(az.startsWith, "${keyNamespace}az_starts_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
            if (az.contains.isNotEmpty()) {
                sharedDrawerSectionHeaderItem(
                    cols = cols,
                    key = "${keyNamespace}az_hdr_contains",
                    title = "Contains ${az.letter}",
                    titleColor = palette.textSecondary,
                    cornerRadius = sectionHeaderCornerRadius,
                    compact = compact
                )
                drawerTileGridItems(az.contains, "${keyNamespace}az_contains_", DrawerBoundsSection.DEFAULT, gridCtx)
            }
        }

        catalog.isSearching -> {
            sharedDrawerSearchResultsItems(
                cols = cols,
                keyPrefix = "${keyNamespace}search_",
                catalog = catalog,
                palette = palette,
                sectionHeaderCornerRadius = sectionHeaderCornerRadius,
                compact = compact,
                appIconByPackage = appIconByPackage,
                iconShape = iconShape,
                haptic = haptic,
                showContactsPermissionBanner = showContactsPermissionBanner,
                showEmptyNotice = showEmptySearchNotice,
                onLaunchShortcut = { clearSearchFocus(); onLaunchAvailableShortcut(it) },
                onPinShortcut = { clearSearchFocus(); onPinAvailableShortcut(it) },
                onOpenContact = { clearSearchFocus(); gridCtx.onOpenContact(it) },
                onDialContact = { clearSearchFocus(); onDialContact(it) },
                onMessageContact = { clearSearchFocus(); onMessageContact(it) },
                onLongClickContact = onLongClickSearchContact,
                onRequestContactsPermission = onRequestContactsPermission,
                onStartSearchItemDrag = onStartSearchItemDrag,
                onEndSearchItemDrag = gridCtx.onEndDrag,
                renderFolders = { folders, prefix ->
                    drawerFolderGridItems(folders, prefix, "folder:", gridCtx)
                },
                renderTiles = { tiles, prefix ->
                    drawerTileGridItems(tiles, prefix, DrawerBoundsSection.DEFAULT, gridCtx)
                }
            )
        }

        state.settings.drawerSortMode != DrawerSortMode.SMART || isWorkTabBrowsing -> {
            if (!isWorkTabBrowsing && state.settings.drawerSortMode != DrawerSortMode.SMART) {
                sharedDrawerBannerItem(
                    cols = cols,
                    key = "${keyNamespace}browse_sorted_banner",
                    iconRes = R.drawable.ic_sort,
                    title = "All Apps • ${state.settings.drawerSortMode.label}",
                    actionLabel = "Smart",
                    compact = compact,
                    onAction = { onSelectSortMode(DrawerSortMode.SMART) }
                )
            }
            drawerTileGridItems(catalog.sortedBrowseTiles, "${keyNamespace}sorted_", DrawerBoundsSection.DEFAULT, gridCtx)
        }

        else -> {
            sharedDrawerSmartBrowseItems(
                cols = cols,
                keyPrefix = if (keyNamespace.isEmpty()) "drawer_" else keyNamespace,
                state = state,
                catalog = catalog,
                palette = palette,
                sectionHeaderCornerRadius = sectionHeaderCornerRadius,
                compact = compact,
                showEmptySectionsNotice = showEmptySectionsNotice,
                onReorderFavourites = onReorderFavourites,
                onClearUsageSuggestions = onClearUsageSuggestions,
                renderTiles = { tiles, prefix, section ->
                    drawerTileGridItems(tiles, prefix, section, gridCtx)
                },
                renderFolders = { folders, prefix ->
                    drawerFolderGridItems(folders, prefix, "folder:", gridCtx)
                },
                renderAppLibraryFolders = { folders, prefix ->
                    drawerAppLibraryFolderItems(folders, cols, prefix, "folder:", gridCtx)
                }
            )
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
                    gridCtx.onLaunchApp(app)
                },
                onLongPressApp = onLongPressProfileApp
            )
        }
    }
}
