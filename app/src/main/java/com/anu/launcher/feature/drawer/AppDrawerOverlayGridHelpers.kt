package com.anu.launcher.feature.drawer
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.feature.home.rememberResolvedDynamicFolder
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.core.ui.PinnedShortcutIcon

internal enum class DrawerBoundsSection {
    DEFAULT,
    NOTIFIED,
    PINNED,
    FREQUENT,
    NEWLY_INSTALLED
}

internal class DrawerGridRenderContext(
    val state: LauncherState,
    val appsByKey: Map<String, com.anu.launcher.model.AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val drag: AppDrawerOverlayDragState,
    val iconSize: Dp,
    val tilePadding: Dp,
    val labelGap: Dp,
    val iconShape: com.anu.launcher.model.IconShapeOption,
    val actions: AppDrawerOverlayActions,
    val clearSearchFocus: () -> Unit
)

internal fun LazyGridScope.drawerFolderGridItems(
    folders: List<LauncherFolder>,
    keyPrefix: String,
    boundsPrefix: String,
    ctx: DrawerGridRenderContext
) {
    items(
        items = folders,
        key = { "$keyPrefix${it.id}" },
        contentType = { "drawer_folder_tile" }
    ) { folder ->
        val isHighlighted = ctx.drag.hoverTarget is HoverTarget.DrawerFolder && ctx.drag.hoverTarget.folderId == folder.id
        val bKey = "$boundsPrefix${folder.id}"
        DraggableDrawerTile(
            payload = DragPayload.DrawerFolder(folder.id),
            isBeingDragged = false,
            isMergeHighlighted = isHighlighted,
            tilePadding = ctx.tilePadding,
            boundsKey = bKey,
            onBoundsChanged = { rect -> ctx.actions.onRegisterBounds(bKey, rect) },
            onDisposeBounds = { ctx.actions.onUnregisterBounds(bKey) },
            onClick = {
                ctx.clearSearchFocus()
                ctx.actions.onFolderClick(folder)
            },
            onStartDrag = ctx.actions.onStartDrag,
            onEndDrag = ctx.actions.onEndDrag
        ) {
            FolderPreviewIcon(
                folder = folder,
                appsByKey = ctx.appsByKey,
                isLinked = ctx.state.isFolderLinked(folder.id),
                size = ctx.iconSize,
                iconShape = ctx.iconShape,
                pinnedShortcuts = ctx.state.pinnedShortcuts,
                shortcutIcons = ctx.shortcutIcons,
                cachedContacts = ctx.state.cachedContacts,
                cachedContactPhotos = ctx.cachedContactPhotos,
                showNotificationBadge = true
            )
            Spacer(modifier = Modifier.height(ctx.labelGap))
            GridTileLabel(folder.name, onWallpaper = false)
        }
    }
}

internal fun LazyGridScope.drawerTileGridItems(
    tiles: List<DrawerTile>,
    keyPrefix: String,
    boundsSection: DrawerBoundsSection,
    ctx: DrawerGridRenderContext
) {
    items(
        items = tiles,
        key = { "$keyPrefix${it.stableKey}" },
        contentType = { it::class }
    ) { tile ->
        val payload: DragPayload
        val bKey: String
        val isDragged: Boolean
        val isMergeTarget: Boolean
        val onTileClick: () -> Unit
        val label: String
        when (tile) {
            is DrawerTile.AppTile -> {
                payload = DragPayload.DrawerApp(tile.app.key)
                bKey = when (boundsSection) {
                    DrawerBoundsSection.NOTIFIED -> "notified_app:${tile.app.key}"
                    DrawerBoundsSection.PINNED -> "pinned_app:${tile.app.key}"
                    DrawerBoundsSection.FREQUENT -> "frequent_app:${tile.app.key}"
                    DrawerBoundsSection.NEWLY_INSTALLED -> "new_app:${tile.app.key}"
                    DrawerBoundsSection.DEFAULT -> "app:${tile.app.key}"
                }
                isDragged = ctx.drag.draggedAppKey == tile.app.key
                isMergeTarget = ctx.drag.hoverTarget is HoverTarget.DrawerApp && ctx.drag.hoverTarget.appKey == tile.app.key
                onTileClick = { ctx.clearSearchFocus(); ctx.actions.onLaunchApp(tile.app) }
                label = tile.app.label
            }
            is DrawerTile.ShortcutTile -> {
                payload = DragPayload.DrawerShortcut(tile.shortcut.id)
                bKey = when (boundsSection) {
                    DrawerBoundsSection.PINNED -> "pinned_sc:${tile.shortcut.id}"
                    DrawerBoundsSection.FREQUENT -> "frequent_sc:${tile.shortcut.id}"
                    DrawerBoundsSection.NOTIFIED,
                    DrawerBoundsSection.NEWLY_INSTALLED,
                    DrawerBoundsSection.DEFAULT -> "shortcut:${tile.shortcut.id}"
                }
                isDragged = ctx.drag.draggedShortcutId == tile.shortcut.id
                isMergeTarget = false
                onTileClick = { ctx.clearSearchFocus(); ctx.actions.onLaunchPinnedShortcut(tile.shortcut) }
                label = tile.shortcut.label
            }
            is DrawerTile.ContactTile -> {
                payload = DragPayload.DrawerContact(tile.contact.lookupKey)
                bKey = when (boundsSection) {
                    DrawerBoundsSection.PINNED -> "pinned_contact:${tile.contact.lookupKey}"
                    DrawerBoundsSection.FREQUENT -> "frequent_contact:${tile.contact.lookupKey}"
                    DrawerBoundsSection.NOTIFIED,
                    DrawerBoundsSection.NEWLY_INSTALLED,
                    DrawerBoundsSection.DEFAULT -> "contact:${tile.contact.lookupKey}"
                }
                isDragged = ctx.drag.draggedContactLookupKey == tile.contact.lookupKey
                isMergeTarget = false
                onTileClick = { ctx.clearSearchFocus(); ctx.actions.onOpenContact(tile.contact) }
                label = tile.contact.displayName
            }
            is DrawerTile.FolderTile -> {
                payload = DragPayload.DrawerFolder(tile.folder.id)
                bKey = when (boundsSection) {
                    DrawerBoundsSection.FREQUENT -> "frequent_folder:${tile.folder.id}"
                    else -> "folder:${tile.folder.id}"
                }
                isDragged = false
                isMergeTarget = ctx.drag.hoverTarget is HoverTarget.DrawerFolder && ctx.drag.hoverTarget.folderId == tile.folder.id
                onTileClick = { ctx.clearSearchFocus(); ctx.actions.onFolderClick(tile.folder) }
                label = tile.folder.name
            }
        }
        DraggableDrawerTile(
            payload = payload,
            isBeingDragged = isDragged,
            isMergeHighlighted = isMergeTarget,
            tilePadding = ctx.tilePadding,
            boundsKey = bKey,
            onBoundsChanged = { rect -> ctx.actions.onRegisterBounds(bKey, rect) },
            onDisposeBounds = { ctx.actions.onUnregisterBounds(bKey) },
            onClick = onTileClick,
            onStartDrag = ctx.actions.onStartDrag,
            onEndDrag = ctx.actions.onEndDrag
        ) {
            when (tile) {
                is DrawerTile.AppTile -> AppIconImage(
                    app = tile.app,
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    showNotificationBadge = true,
                    isPinnedBadge = ctx.state.isAppPinnedInDrawer(tile.app.key)
                )
                is DrawerTile.ShortcutTile -> PinnedShortcutIcon(
                    shortcut = tile.shortcut,
                    icon = ctx.shortcutIcons[tile.shortcut.id],
                    parentAppIcon = ctx.appIconByPackage[tile.shortcut.packageName],
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    isPinnedBadge = ctx.state.isShortcutPinnedInDrawer(tile.shortcut.id)
                )
                is DrawerTile.ContactTile -> ContactAvatarIcon(
                    displayName = tile.contact.displayName,
                    photo = ctx.cachedContactPhotos[tile.contact.lookupKey],
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    contactLookupKey = tile.contact.lookupKey,
                    isPinnedBadge = ctx.state.isContactPinnedInDrawer(tile.contact.lookupKey)
                )
                is DrawerTile.FolderTile -> FolderPreviewIcon(
                    folder = rememberResolvedDynamicFolder(tile.folder),
                    appsByKey = ctx.appsByKey,
                    isLinked = ctx.state.isFolderLinked(tile.folder.id),
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    pinnedShortcuts = ctx.state.pinnedShortcuts,
                    shortcutIcons = ctx.shortcutIcons,
                    cachedContacts = ctx.state.cachedContacts,
                    cachedContactPhotos = ctx.cachedContactPhotos,
                    showNotificationBadge = true
                )
            }
            Spacer(modifier = Modifier.height(ctx.labelGap))
            GridTileLabel(label, onWallpaper = false)
        }
    }
}

internal fun LazyGridScope.drawerAppLibraryFolderItems(
    folders: List<LauncherFolder>,
    gridCols: Int,
    keyPrefix: String,
    boundsPrefix: String,
    ctx: DrawerGridRenderContext
) {
    val appLibCols = ctx.state.settings.appLibraryFolderColumns.coerceIn(2, 3)
    sharedAppLibraryFolderItems(
        folderRows = folders.chunked(appLibCols),
        appLibCols = appLibCols,
        gridCols = gridCols,
        keyPrefix = keyPrefix,
        boundsKeyFor = { "$boundsPrefix${it.id}" },
        state = ctx.state,
        appsByKey = ctx.appsByKey,
        appIconByPackage = ctx.appIconByPackage,
        shortcutIcons = ctx.shortcutIcons,
        cachedContactPhotos = ctx.cachedContactPhotos,
        iconShape = ctx.iconShape,
        labelGap = 5.dp,
        isMergeHighlighted = { fid ->
            ctx.drag.hoverTarget is HoverTarget.DrawerFolder && ctx.drag.hoverTarget.folderId == fid
        },
        onRegisterBounds = { bKey, _, rect -> ctx.actions.onRegisterBounds(bKey, rect) },
        onUnregisterBounds = { bKey -> ctx.actions.onUnregisterBounds(bKey) },
        clearSearchFocus = ctx.clearSearchFocus,
        onOpenFolder = { folder, _ -> ctx.actions.onFolderClick(folder) },
        onLaunchApp = ctx.actions.onLaunchApp,
        onLaunchShortcut = ctx.actions.onLaunchPinnedShortcut,
        onOpenContact = ctx.actions.onOpenContact,
        onStartDrag = ctx.actions.onStartDrag,
        onEndDrag = ctx.actions.onEndDrag
    )
}
