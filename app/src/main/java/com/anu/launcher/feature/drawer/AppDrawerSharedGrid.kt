package com.anu.launcher.feature.drawer

import com.anu.launcher.ui.theme.PillShape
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.TextButton
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.anu.launcher.R
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.feature.folder.AppLibraryFolderCard
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.feature.home.LocalBuiltinWidgetBridge
import com.anu.launcher.feature.home.ItemsWidgetTile
import com.anu.launcher.ui.theme.LocalLauncherPalette

/**
 * Non-snapshot bounds holder used inside LazyVerticalGrid items so [onGloballyPositioned] updates
 * during scrolling never trigger Compose state invalidations or per-frame recompositions.
 */
internal class DrawerBoundsBox {
    var rect: Rect? = null
}

internal fun LazyGridScope.sharedDrawerSectionHeaderItem(
    cols: Int,
    key: String,
    title: String,
    titleColor: Color,
    cornerRadius: Dp,
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    item(span = { GridItemSpan(cols) }, key = key) {
        val palette = LocalLauncherPalette.current
        val headerShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (compact) 1.dp else 2.dp)
                .clip(headerShape)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, headerShape)
                .padding(
                    horizontal = if (compact) 8.dp else 10.dp,
                    vertical = if (compact) 4.dp else 5.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = if (compact) FontWeight.SemiBold else FontWeight.Normal,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            trailing?.invoke()
        }
    }
}

internal fun LazyGridScope.sharedDrawerBannerItem(
    cols: Int,
    key: String,
    iconRes: Int,
    title: String,
    actionLabel: String,
    compact: Boolean = false,
    onAction: () -> Unit
) {
    item(span = { GridItemSpan(cols) }, key = key) {
        val palette = LocalLauncherPalette.current
        val bannerShape = if (compact) MaterialTheme.shapes.small else MaterialTheme.shapes.medium
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(bannerShape)
                .background(palette.primaryContainer.copy(alpha = 0.72f))
                .border(0.75.dp, palette.primary.copy(alpha = 0.55f), bannerShape)
                .padding(
                    horizontal = if (compact) 8.dp else 10.dp,
                    vertical = if (compact) 5.dp else 7.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))
                Text(
                    text = title,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!compact) {
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = actionLabel,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.dialogSurface)
                    .clickable(onClick = onAction)
                    .padding(
                        horizontal = if (compact) 8.dp else 10.dp,
                        vertical = if (compact) 3.dp else 4.dp
                    )
            )
        }
    }
}

internal fun LazyGridScope.sharedDrawerEmptyNoticeItem(
    cols: Int,
    key: String,
    title: String,
    subtitle: String
) {
    item(span = { GridItemSpan(cols) }, key = key) {
        val palette = LocalLauncherPalette.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
    }
}

internal fun LazyGridScope.sharedAppLibraryFolderItems(
    folderRows: List<List<LauncherFolder>>,
    appLibCols: Int,
    gridCols: Int,
    keyPrefix: String,
    boundsKeyFor: (LauncherFolder) -> String,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    iconShape: IconShapeOption,
    labelGap: Dp,
    isMergeHighlighted: (folderId: String) -> Boolean,
    onRegisterBounds: (boundsKey: String, folderId: String, rect: Rect) -> Unit,
    onUnregisterBounds: (boundsKey: String) -> Unit,
    clearSearchFocus: () -> Unit,
    onOpenFolder: (LauncherFolder, Rect?) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    val safeCols = appLibCols.coerceIn(2, 3)
    val appLibGap = if (safeCols >= 3) 8.dp else 10.dp
    val appLibIconSize = ((if (safeCols >= 3) 40.dp else 46.dp) * (state.settings.iconSizePercent / 100f))
        .coerceIn(24.dp, 80.dp)
    folderRows.forEachIndexed { rowIdx, rowFolders ->
        item(
            span = { GridItemSpan(gridCols) },
            key = "${keyPrefix}row_${rowIdx}_${rowFolders.first().id}"
        ) {
            val widgetBridge = LocalBuiltinWidgetBridge.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(appLibGap)
            ) {
                rowFolders.forEach { folder ->
                    key(folder.id) {
                    val bKey = boundsKeyFor(folder)
                    val boundsBox = remember(bKey) { DrawerBoundsBox() }
                    val highlighted = isMergeHighlighted(folder.id)
                    val folderPayload = DragPayload.DrawerFolder(folder.id)
                    val onOpenThisFolder: () -> Unit = {
                        clearSearchFocus()
                        onOpenFolder(folder, boundsBox.rect)
                    }
                    DisposableEffect(bKey) {
                        onDispose { onUnregisterBounds(bKey) }
                    }
                    val highlightShape = remember(iconShape) {
                        when (iconShape) {
                            IconShapeOption.SQUARE -> RectangleShape
                            IconShapeOption.SOFT_SQUARE -> RoundedCornerShape(10.dp)
                            else -> RoundedCornerShape(16.dp)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    val rect = coords.boundsInRoot()
                                    if (rect != boundsBox.rect) {
                                        boundsBox.rect = rect
                                        onRegisterBounds(bKey, folder.id, rect)
                                    }
                                }
                            }
                            .then(
                                if (highlighted) {
                                    Modifier
                                        .clip(highlightShape)
                                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                                        .border(2.dp, LocalLauncherPalette.current.secondary, highlightShape)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppLibraryFolderCard(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folder.id),
                            iconShape = iconShape,
                            targetIconSize = appLibIconSize,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            appIconByPackage = appIconByPackage,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = true,
                            onOpenFolder = onOpenThisFolder,
                            onLaunchApp = { app ->
                                clearSearchFocus()
                                onLaunchApp(app)
                            },
                            onLaunchShortcut = { sc ->
                                clearSearchFocus()
                                onLaunchShortcut(sc)
                            },
                            onOpenContact = { c ->
                                clearSearchFocus()
                                onOpenContact(c)
                            },
                            onOpenSubfolder = { child ->
                                clearSearchFocus()
                                onOpenFolder(child, boundsBox.rect)
                            },
                            onLongPressApp = { app, anchor ->
                                clearSearchFocus()
                                widgetBridge.longPressTile(ItemsWidgetTile.AppTile(app, false), anchor, folderId = folder.id)
                            },
                            onLongPressShortcut = { sc, anchor ->
                                clearSearchFocus()
                                widgetBridge.longPressTile(ItemsWidgetTile.ShortcutTile(sc, false), anchor, folderId = folder.id)
                            },
                            onLongPressContact = { c, anchor ->
                                clearSearchFocus()
                                widgetBridge.longPressTile(ItemsWidgetTile.ContactTile(c, false), anchor, folderId = folder.id)
                            },
                            onLongPressSubfolder = { child, anchor ->
                                clearSearchFocus()
                                widgetBridge.longPressTile(
                                    ItemsWidgetTile.FolderTile(child, state.isFolderLinked(child.id)),
                                    anchor,
                                    folderId = folder.id
                                )
                            },
                            folderSurfaceModifier = Modifier.drawerTileClickAndDrag(
                                dragKey = "$bKey:card",
                                payload = folderPayload,
                                onClick = onOpenThisFolder,
                                onStartDrag = onStartDrag,
                                onEndDrag = onEndDrag
                            )
                        )
                        Spacer(modifier = Modifier.height(labelGap))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .drawerTileClickAndDrag(
                                    dragKey = "$bKey:label",
                                    payload = folderPayload,
                                    onClick = onOpenThisFolder,
                                    onStartDrag = onStartDrag,
                                    onEndDrag = onEndDrag
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            GridTileLabel(folder.name, onWallpaper = false)
                        }
                    }
                    }
                }
                repeat(safeCols - rowFolders.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

internal fun LazyGridScope.sharedDrawerShortcutSearchItems(
    cols: Int,
    keyPrefix: String,
    shortcuts: List<AvailableAppShortcutItem>,
    appIconByPackage: Map<String, ImageBitmap?>,
    iconShape: IconShapeOption,
    onLaunch: (AvailableAppShortcutItem) -> Unit,
    onPin: (AvailableAppShortcutItem) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    items(
        items = shortcuts,
        key = { "${keyPrefix}${it.packageName}_${it.shortcutInfo.id}" },
        span = { GridItemSpan(cols) },
        contentType = { "shortcut_search_row" }
    ) { shortcutItem ->
        AppShortcutSearchResultRow(
            shortcut = shortcutItem,
            parentAppIcon = appIconByPackage[shortcutItem.packageName],
            iconShape = iconShape,
            onLaunch = { onLaunch(shortcutItem) },
            onPin = { onPin(shortcutItem) },
            onStartDrag = onStartDrag,
            onEndDrag = onEndDrag
        )
    }
}

internal fun LazyGridScope.sharedDrawerContactSearchItems(
    cols: Int,
    keyPrefix: String,
    contacts: List<ContactInfo>,
    iconShape: IconShapeOption,
    haptic: HapticFeedback,
    onOpen: (CachedContact) -> Unit,
    onDial: (CachedContact) -> Unit,
    onMessage: (CachedContact) -> Unit,
    onLongClick: (CachedContact) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    items(
        items = contacts,
        key = { "${keyPrefix}${it.lookupKey}" },
        span = { GridItemSpan(cols) },
        contentType = { "contact_search_row" }
    ) { contact ->
        ContactSearchResultRow(
            contact = contact,
            iconShape = iconShape,
            onOpen = { onOpen(contact.toCachedContact()) },
            onDial = { onDial(contact.toCachedContact()) },
            onMessage = { onMessage(contact.toCachedContact()) },
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick(contact.toCachedContact())
            },
            onStartDrag = onStartDrag,
            onEndDrag = onEndDrag
        )
    }
}

internal fun LazyGridScope.sharedDrawerContactsPermissionBannerItem(
    cols: Int,
    key: String,
    compact: Boolean = false,
    onRequestPermission: () -> Unit
) {
    item(span = { GridItemSpan(cols) }, key = key) {
        val palette = LocalLauncherPalette.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                .clickable(onClick = onRequestPermission)
                .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(R.drawable.ic_person),
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
                Text(
                    text = "Allow Contacts access to search people",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onRequestPermission,
                contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 10.dp, vertical = 0.dp),
                modifier = Modifier.height(if (compact) 28.dp else 30.dp)
            ) {
                Text(
                    text = "Allow",
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    color = palette.primary
                )
            }
        }
    }
}
internal fun LazyGridScope.sharedDrawerSearchResultsItems(
    cols: Int,
    keyPrefix: String,
    catalog: AppDrawerCatalogData,
    palette: com.anu.launcher.ui.theme.LauncherPalette,
    sectionHeaderCornerRadius: Dp,
    compact: Boolean,
    appIconByPackage: Map<String, ImageBitmap?>,
    iconShape: IconShapeOption,
    haptic: HapticFeedback,
    showContactsPermissionBanner: Boolean,
    showEmptyNotice: Boolean,
    onLaunchShortcut: (AvailableAppShortcutItem) -> Unit,
    onPinShortcut: (AvailableAppShortcutItem) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onDialContact: (CachedContact) -> Unit,
    onMessageContact: (CachedContact) -> Unit,
    onLongClickContact: (CachedContact) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onStartSearchItemDrag: (DragPayload, Offset) -> Unit,
    onEndSearchItemDrag: (Boolean) -> Unit,
    renderFolders: LazyGridScope.(folders: List<LauncherFolder>, keyPrefix: String) -> Unit,
    renderTiles: LazyGridScope.(tiles: List<DrawerTile>, keyPrefix: String) -> Unit
) {
    if (catalog.searchMatchingFolders.isNotEmpty()) {
        sharedDrawerSectionHeaderItem(
            cols = cols,
            key = "${keyPrefix}hdr_folders",
            title = "Folders",
            titleColor = palette.primary,
            cornerRadius = sectionHeaderCornerRadius,
            compact = compact
        )
        renderFolders(catalog.searchMatchingFolders, "${keyPrefix}folder_")
    }

    if (catalog.searchMatchingTiles.isNotEmpty()) {
        if (catalog.searchMatchingFolders.isNotEmpty()) {
            sharedDrawerSectionHeaderItem(
                cols = cols,
                key = "${keyPrefix}hdr_items",
                title = "Apps & Items",
                titleColor = palette.textSecondary,
                cornerRadius = sectionHeaderCornerRadius,
                compact = compact
            )
        }
        renderTiles(catalog.searchMatchingTiles, "${keyPrefix}tile_")
    }

    if (catalog.visibleAppShortcuts.isNotEmpty()) {
        sharedDrawerSectionHeaderItem(
            cols = cols,
            key = "${keyPrefix}hdr_shortcuts",
            title = "Shortcuts",
            titleColor = palette.primary,
            cornerRadius = sectionHeaderCornerRadius,
            compact = compact
        )
        sharedDrawerShortcutSearchItems(
            cols = cols,
            keyPrefix = "${keyPrefix}sc_",
            shortcuts = catalog.visibleAppShortcuts,
            appIconByPackage = appIconByPackage,
            iconShape = iconShape,
            onLaunch = onLaunchShortcut,
            onPin = onPinShortcut,
            onStartDrag = onStartSearchItemDrag,
            onEndDrag = onEndSearchItemDrag
        )
    }

    if (catalog.visibleContacts.isNotEmpty()) {
        sharedDrawerSectionHeaderItem(
            cols = cols,
            key = "${keyPrefix}hdr_contacts",
            title = "Contacts",
            titleColor = palette.secondary,
            cornerRadius = sectionHeaderCornerRadius,
            compact = compact
        )
        sharedDrawerContactSearchItems(
            cols = cols,
            keyPrefix = "${keyPrefix}contact_",
            contacts = catalog.visibleContacts,
            iconShape = iconShape,
            haptic = haptic,
            onOpen = onOpenContact,
            onDial = onDialContact,
            onMessage = onMessageContact,
            onLongClick = onLongClickContact,
            onStartDrag = onStartSearchItemDrag,
            onEndDrag = onEndSearchItemDrag
        )
    } else if (showContactsPermissionBanner) {
        sharedDrawerContactsPermissionBannerItem(
            cols = cols,
            key = "${keyPrefix}contacts_perm",
            compact = compact,
            onRequestPermission = onRequestContactsPermission
        )
    }

    if (
        showEmptyNotice &&
        catalog.searchMatchingFolders.isEmpty() &&
        catalog.searchMatchingTiles.isEmpty() &&
        catalog.visibleAppShortcuts.isEmpty() &&
        catalog.visibleContacts.isEmpty() &&
        !showContactsPermissionBanner
    ) {
        item(span = { GridItemSpan(cols) }, key = "${keyPrefix}empty") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching results",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

internal fun LazyGridScope.sharedDrawerSmartBrowseItems(
    cols: Int,
    keyPrefix: String,
    state: LauncherState,
    catalog: AppDrawerCatalogData,
    palette: com.anu.launcher.ui.theme.LauncherPalette,
    sectionHeaderCornerRadius: Dp,
    compact: Boolean,
    showEmptySectionsNotice: Boolean,
    onReorderFavourites: (() -> Unit)? = null,
    onClearUsageSuggestions: () -> Unit,
    renderTiles: LazyGridScope.(tiles: List<DrawerTile>, keyPrefix: String, section: DrawerBoundsSection) -> Unit,
    renderFolders: LazyGridScope.(folders: List<LauncherFolder>, keyPrefix: String) -> Unit,
    renderAppLibraryFolders: LazyGridScope.(folders: List<LauncherFolder>, keyPrefix: String) -> Unit
) {
    val showHeaders = state.settings.showDrawerSections
    val isAppLibraryView = state.settings.drawerViewType == com.anu.launcher.model.DrawerViewType.APP_LIBRARY
    val hiddenSections = state.settings.hiddenDrawerSections.toSet()
    val visibleSections = com.anu.launcher.model.DrawerBrowseSection.sanitizeOrder(state.settings.drawerSectionOrder)
        .filterNot { it in hiddenSections }
    val foldersHidden = com.anu.launcher.model.DrawerBrowseSection.FOLDERS in hiddenSections
    val nonEmptyCount = visibleSections.count { sec ->
        when (sec) {
            com.anu.launcher.model.DrawerBrowseSection.NOTIFICATIONS -> catalog.notifiedTiles.isNotEmpty()
            com.anu.launcher.model.DrawerBrowseSection.FAVOURITES -> catalog.favouriteTiles.isNotEmpty()
            com.anu.launcher.model.DrawerBrowseSection.FREQUENT -> catalog.frequentTiles.isNotEmpty()
            com.anu.launcher.model.DrawerBrowseSection.NEWLY_INSTALLED -> catalog.newlyInstalledTiles.isNotEmpty()
            com.anu.launcher.model.DrawerBrowseSection.FOLDERS -> catalog.browseFolders.isNotEmpty()
            com.anu.launcher.model.DrawerBrowseSection.APPS -> catalog.uncategorizedTiles.isNotEmpty()
        }
    }

    if (showEmptySectionsNotice && nonEmptyCount == 0) {
        sharedDrawerEmptyNoticeItem(
            cols = cols,
            key = "${keyPrefix}all_sections_hidden",
            title = "No visible App Drawer sections",
            subtitle = "Enable or unhide sections in Menu → Drawer sections"
        )
        return
    }

    if (!showHeaders && !isAppLibraryView) {
        val seenKeys = HashSet<String>()
        val orderedFlatTiles = buildList<DrawerTile> {
            fun appendUnique(list: List<DrawerTile>) {
                list.forEach { t -> if (seenKeys.add(t.stableKey)) add(t) }
            }
            visibleSections.forEach { sec ->
                when (sec) {
                    com.anu.launcher.model.DrawerBrowseSection.NEWLY_INSTALLED -> appendUnique(catalog.newlyInstalledTiles)
                    com.anu.launcher.model.DrawerBrowseSection.NOTIFICATIONS -> appendUnique(catalog.notifiedTiles)
                    com.anu.launcher.model.DrawerBrowseSection.FAVOURITES -> appendUnique(catalog.favouriteTiles)
                    com.anu.launcher.model.DrawerBrowseSection.FREQUENT -> appendUnique(catalog.frequentTiles)
                    com.anu.launcher.model.DrawerBrowseSection.FOLDERS -> appendUnique(catalog.browseFolders.map { DrawerTile.FolderTile(it) })
                    com.anu.launcher.model.DrawerBrowseSection.APPS -> appendUnique(catalog.uncategorizedTiles)
                }
            }
        }
        renderTiles(orderedFlatTiles, "${keyPrefix}flat_", DrawerBoundsSection.DEFAULT)
        return
    }

    val flatSeenKeys = if (!showHeaders) HashSet<String>() else null
    fun filterFlat(list: List<DrawerTile>): List<DrawerTile> =
        if (flatSeenKeys == null) list else list.filter { flatSeenKeys.add(it.stableKey) }

    visibleSections.forEach { section ->
        when (section) {
            com.anu.launcher.model.DrawerBrowseSection.NEWLY_INSTALLED -> {
                val items = filterFlat(catalog.newlyInstalledTiles)
                if (items.isNotEmpty()) {
                    if (showHeaders) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_newly_installed",
                            title = "Newly Installed",
                            titleColor = palette.secondary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact
                        )
                    }
                    renderTiles(items, "${keyPrefix}new_", DrawerBoundsSection.NEWLY_INSTALLED)
                }
            }

            com.anu.launcher.model.DrawerBrowseSection.NOTIFICATIONS -> {
                val items = filterFlat(catalog.notifiedTiles)
                if (items.isNotEmpty()) {
                    if (showHeaders) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_notifications",
                            title = "Notifications (${items.size})",
                            titleColor = palette.primary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact
                        )
                    }
                    renderTiles(items, "${keyPrefix}notif_", DrawerBoundsSection.NOTIFIED)
                }
            }

            com.anu.launcher.model.DrawerBrowseSection.FAVOURITES -> {
                val items = filterFlat(catalog.favouriteTiles)
                if (items.isNotEmpty()) {
                    if (showHeaders) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_favourites",
                            title = "Favourites",
                            titleColor = palette.primary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact,
                            trailing = if (onReorderFavourites != null && catalog.hasReorderableFavourites && !state.settings.lockLayoutEditing) {
                                {
                                    Text(
                                        text = "Reorder",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.primary,
                                        modifier = Modifier
                                            .clip(PillShape)
                                            .clickable(onClick = onReorderFavourites)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                    renderTiles(items, "${keyPrefix}fav_", DrawerBoundsSection.PINNED)
                }
            }

            com.anu.launcher.model.DrawerBrowseSection.FREQUENT -> {
                val items = filterFlat(catalog.frequentTiles)
                if (items.isNotEmpty()) {
                    if (showHeaders) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_frequent",
                            title = "Frequent",
                            titleColor = palette.primary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact,
                            trailing = {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .clickable(onClick = onClearUsageSuggestions)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        )
                    }
                    renderTiles(items, "${keyPrefix}frequent_", DrawerBoundsSection.FREQUENT)
                }
            }

            com.anu.launcher.model.DrawerBrowseSection.FOLDERS -> {
                val foldersList = if (flatSeenKeys == null) {
                    catalog.browseFolders
                } else {
                    catalog.browseFolders.filter { flatSeenKeys.add("folder_${it.id}") }
                }
                if (foldersList.isNotEmpty()) {
                    if (showHeaders) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_folders",
                            title = if (isAppLibraryView) "App Library" else "Folders",
                            titleColor = palette.textSecondary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact
                        )
                    }
                    if (isAppLibraryView) {
                        renderAppLibraryFolders(foldersList, "${keyPrefix}applib_")
                    } else {
                        renderFolders(foldersList, "${keyPrefix}folder_")
                    }
                }
            }

            com.anu.launcher.model.DrawerBrowseSection.APPS -> {
                val items = filterFlat(catalog.uncategorizedTiles)
                if (items.isNotEmpty()) {
                    if (showHeaders && nonEmptyCount > 1) {
                        sharedDrawerSectionHeaderItem(
                            cols = cols,
                            key = "${keyPrefix}hdr_apps",
                            title = if (state.settings.showOtherAppsFolderInDrawer && !foldersHidden) "Shortcuts & Contacts" else "Apps",
                            titleColor = palette.textSecondary,
                            cornerRadius = sectionHeaderCornerRadius,
                            compact = compact
                        )
                    }
                    renderTiles(items, "${keyPrefix}app_", DrawerBoundsSection.DEFAULT)
                }
            }
        }
    }
}

