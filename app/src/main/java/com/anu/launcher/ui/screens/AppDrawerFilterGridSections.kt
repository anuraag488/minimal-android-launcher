package com.anu.launcher.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import kotlinx.coroutines.launch

internal fun LazyGridScope.drawerHiddenItemsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val filteredHiddenFolders = catalog.filteredHiddenFolders
    val filteredHiddenTiles = catalog.filteredHiddenTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "hidden_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val countShown = filteredHiddenFolders.size + filteredHiddenTiles.size
                    Text(
                        text = "Hidden items ($countShown)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show normal",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable(onClick = {
                            onSelectAzLetter(null)
                            onSelectFilterMode(DrawerFilterMode.ALL)
                        })
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (filteredHiddenFolders.isEmpty() && filteredHiddenTiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "hidden_empty_state", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching hidden items" else "No hidden items",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Long-press any app, folder, shortcut, or contact in App Drawer to hide it",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else {
            if (isCompactChipsMode) {
                if (filteredHiddenFolders.isNotEmpty()) {
                    drawerFolderChipRows(
                        env = env,
                        folders = filteredHiddenFolders,
                        rowKeyPrefix = "hidden_folder_chip_row",
                        boundsPrefix = "hidden_folder:"
                    )
                }
                if (filteredHiddenTiles.isNotEmpty()) {
                    drawerUnifiedChipRows(
                        env = env,
                        tiles = filteredHiddenTiles,
                        rowKeyPrefix = "hidden_tile_chip_row"
                    )
                }
            } else {
            if (filteredHiddenFolders.isNotEmpty()) {
                items(
                    items = filteredHiddenFolders,
                    key = { "hidden_folder_${it.id}" },
                    contentType = { "folder" }
                ) { folder ->
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerFolder(folder.id),
                        isBeingDragged = false,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "hidden_folder:${folder.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("hidden_folder:${folder.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("hidden_folder:${folder.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onFolderClick(folder)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folder.id),
                            size = drawerIconSize,
                            iconShape = iconShape,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }

            items(
                items = filteredHiddenTiles,
                key = { "hidden_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }
    }
}

internal fun LazyGridScope.drawerFilteredFoldersSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val folders = catalog.filteredAllFolders
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "folders_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All Folders (${folders.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable {
                            onSelectAzLetter(null)
                            onSelectFilterMode(DrawerFilterMode.ALL)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (folders.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "folders_filter_empty", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching folders" else "No folders created yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Create folders from the 3-dot menu or drag one app onto another",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else if (isCompactChipsMode) {
            drawerFolderChipRows(
                env = env,
                folders = folders,
                rowKeyPrefix = "filter_folder_chip_row",
                boundsPrefix = "folder:"
            )
        } else {
            items(
                items = folders,
                key = { "filter_folder_${it.id}" },
                contentType = { "folder" }
            ) { folder ->
                DraggableDrawerTile(
                    payload = DragPayload.DrawerFolder(folder.id),
                    isBeingDragged = false,
                    isMergeHighlighted = hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id,
                    tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                    boundsKey = "folder:${folder.id}",
                    onBoundsChanged = { rect ->
                        onRegisterDrawerBounds("folder:${folder.id}", rect)
                    },
                    onDisposeBounds = {
                        onUnregisterDrawerBounds("folder:${folder.id}")
                    },
                    onClick = {
                        keyboardController?.hide()
                        onFolderClick(folder)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                ) {
                    FolderPreviewIcon(
                        folder = folder,
                        appsByKey = appsByKey,
                        isLinked = state.isFolderLinked(folder.id),
                        size = drawerIconSize,
                        iconShape = iconShape,
                        pinnedShortcuts = state.pinnedShortcuts,
                        shortcutIcons = shortcutIcons,
                        cachedContacts = state.cachedContacts,
                        cachedContactPhotos = cachedContactPhotos,
                        showNotificationBadge = true
                    )
                    Spacer(modifier = Modifier.height(drawerLabelGap))
                    GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerFilteredAddedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val tiles = catalog.filteredAddedTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "added_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Added Shortcuts & Contacts (${tiles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable {
                            onSelectAzLetter(null)
                            onSelectFilterMode(DrawerFilterMode.ALL)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (tiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "added_filter_empty", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching added items" else "No shortcuts or contacts added",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add shortcuts or contacts from the 3-dot menu to see them here",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = tiles,
                rowKeyPrefix = "added_chip_row"
            )
        } else {
            items(
                items = tiles,
                key = { "added_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerFilteredRecentlyUpdatedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val tiles = catalog.filteredRecentlyUpdatedTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "updated_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Recently updated (${tiles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable {
                            onSelectAzLetter(null)
                            onSelectFilterMode(DrawerFilterMode.ALL)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (tiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "updated_filter_empty", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching recently updated apps" else "No apps updated in the last 7 days",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }
            }
        } else if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = tiles,
                rowKeyPrefix = "updated_chip_row"
            )
        } else {
            items(
                items = tiles,
                key = { "updated_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerSortedFlatSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val tiles = catalog.sortedFlatTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "sort_mode_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sort),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "Sorted by: ${sortMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Smart",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer)
                        .clickable { onSelectSortMode(DrawerSortMode.SMART) }
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = tiles,
                rowKeyPrefix = "sorted_chip_row"
            )
        } else {
        items(
            items = tiles,
            key = { "sorted_${it.stableKey}" },
            contentType = { drawerUnifiedContentType(it) }
        ) { tile ->
            DrawerUnifiedTileCell(
                tile = tile,
                onWallpaper = isTransparentDrawerSurface,
                appIconByPackage = appIconByPackage,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                draggedAppKey = draggedAppKey,
                draggedShortcutId = draggedShortcutId,
                draggedContactLookupKey = draggedContactLookupKey,
                hoverTarget = hoverTarget,
                drawerIconSize = drawerIconSize,
                drawerTileHeight = drawerTileHeight,
                drawerTilePadding = drawerTilePadding,
                drawerLabelGap = drawerLabelGap,
                iconShape = iconShape,
                onRegisterDrawerBounds = onRegisterDrawerBounds,
                onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                onLaunchApp = { app ->
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    keyboardController?.hide()
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    keyboardController?.hide()
                    onOpenContact(contact)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }
        }
    }
}

internal fun LazyGridScope.drawerAzFilterSection(
    env: DrawerGridRenderEnv,
    azFilterResult: AzLetterFilterResult
) {
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "az_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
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
                            text = azFilterResult.letter,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val summaryParts = buildList {
                        if (azFilterResult.startsWith.isNotEmpty()) {
                            add("${azFilterResult.startsWith.size} starting")
                        }
                        if (azFilterResult.contains.isNotEmpty()) {
                            add("${azFilterResult.contains.size} containing")
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" • ").ifEmpty { "No matches" },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.pillBackground)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                        .clickable {
                            onSelectAzLetter(null)
                            scope.launch { gridState.scrollToItem(0) }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (azFilterResult.startsWith.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_starts", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Starts with ${azFilterResult.letter}",
                    titleColor = palette.primary
                )
            }

            if (isCompactChipsMode) {
                drawerUnifiedChipRows(
                    env = env,
                    tiles = azFilterResult.startsWith,
                    rowKeyPrefix = "az_starts_chip_row"
                )
            } else {
            items(
                items = azFilterResult.startsWith,
                key = { "az_starts_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }

        if (azFilterResult.startsWith.isNotEmpty() && azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_divider", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        if (azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_contains", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Contains ${azFilterResult.letter}",
                    titleColor = palette.textSecondary
                )
            }

            if (isCompactChipsMode) {
                drawerUnifiedChipRows(
                    env = env,
                    tiles = azFilterResult.contains,
                    rowKeyPrefix = "az_contains_chip_row"
                )
            } else {
            items(
                items = azFilterResult.contains,
                key = { "az_contains_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }
    }
}
