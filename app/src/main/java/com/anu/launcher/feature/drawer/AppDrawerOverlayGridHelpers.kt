package com.anu.launcher.feature.drawer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut

internal enum class DrawerBoundsSection {
    DEFAULT,
    NOTIFIED,
    PINNED,
    FREQUENT,
    NEWLY_INSTALLED
}

@Immutable
internal data class DrawerGridMetrics(
    val tilePadding: Dp,
    val labelGap: Dp,
    val hSpacing: Dp,
    val vSpacing: Dp,
    val colWidth: Dp,
    val iconSize: Dp
)

internal fun computeDrawerGridMetrics(
    containerWidthDp: Dp,
    cols: Int,
    settings: LauncherSettings
): DrawerGridMetrics {
    val safeCols = cols.coerceAtLeast(1)
    val tilePadding = settings.iconTilePaddingDp.dp
    val labelGap = (tilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
    val hSpacing = (tilePadding + 4.dp).coerceIn(2.dp, 18.dp)
    val vSpacing = (tilePadding * 1.5f + 6.dp).coerceIn(4.dp, 22.dp)
    val colWidth = ((containerWidthDp - hSpacing * (safeCols - 1)) / safeCols).coerceAtLeast(36.dp)
    val maxSafeIcon = (colWidth - (tilePadding * 2)).coerceAtLeast(28.dp)
    val baseIcon = if (safeCols >= 6) 42.dp else if (safeCols == 5) 48.dp else 54.dp
    val iconSize = (baseIcon * (settings.iconSizePercent / 100f))
        .coerceIn(28.dp, minOf(92.dp, maxSafeIcon))
    return DrawerGridMetrics(
        tilePadding = tilePadding,
        labelGap = labelGap,
        hSpacing = hSpacing,
        vSpacing = vSpacing,
        colWidth = colWidth,
        iconSize = iconSize
    )
}

internal class DrawerGridRenderContext(
    val state: LauncherState,
    val appsByKey: Map<String, AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val iconSize: Dp,
    val tilePadding: Dp,
    val labelGap: Dp,
    val iconShape: IconShapeOption,
    val boundsNamespace: String = "",
    val appLibraryLabelGap: Dp = 5.dp,
    val isFolderMergeHighlighted: (folderId: String) -> Boolean,
    val isAppMergeHighlighted: (appKey: String) -> Boolean = { false },
    val isTileBeingDragged: (DrawerTile) -> Boolean = { false },
    val onRegisterBounds: (boundsKey: String, folderId: String?, rect: Rect) -> Unit,
    val onUnregisterBounds: (boundsKey: String, folderId: String?) -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder, Rect?) -> Unit,
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onEndDrag: (Boolean) -> Unit,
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
        val isHighlighted = ctx.isFolderMergeHighlighted(folder.id)
        val bKey = if (ctx.boundsNamespace.isEmpty()) {
            "$boundsPrefix${folder.id}"
        } else {
            "${ctx.boundsNamespace}$keyPrefix${folder.id}"
        }
        val boundsBox = remember(bKey) { DrawerBoundsBox() }
        DraggableDrawerTile(
            payload = DragPayload.DrawerFolder(folder.id),
            isBeingDragged = false,
            isMergeHighlighted = isHighlighted,
            tilePadding = ctx.tilePadding,
            boundsKey = bKey,
            onBoundsChanged = { rect ->
                boundsBox.rect = rect
                ctx.onRegisterBounds(bKey, folder.id, rect)
            },
            onDisposeBounds = { ctx.onUnregisterBounds(bKey, folder.id) },
            onClick = {
                ctx.clearSearchFocus()
                ctx.onFolderClick(folder, boundsBox.rect)
            },
            onStartDrag = ctx.onStartDrag,
            onEndDrag = ctx.onEndDrag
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
        val folderIdForBounds: String?
        val isDragged = ctx.isTileBeingDragged(tile)
        val isMergeTarget: Boolean
        val label: String
        when (tile) {
            is DrawerTile.AppTile -> {
                payload = DragPayload.DrawerApp(tile.app.key)
                folderIdForBounds = null
                bKey = if (ctx.boundsNamespace.isEmpty()) {
                    when (boundsSection) {
                        DrawerBoundsSection.NOTIFIED -> "notified_app:${tile.app.key}"
                        DrawerBoundsSection.PINNED -> "pinned_app:${tile.app.key}"
                        DrawerBoundsSection.FREQUENT -> "frequent_app:${tile.app.key}"
                        DrawerBoundsSection.NEWLY_INSTALLED -> "new_app:${tile.app.key}"
                        DrawerBoundsSection.DEFAULT -> "app:${tile.app.key}"
                    }
                } else {
                    "${ctx.boundsNamespace}$keyPrefix${tile.stableKey}"
                }
                isMergeTarget = ctx.isAppMergeHighlighted(tile.app.key)
                label = tile.app.label
            }
            is DrawerTile.ShortcutTile -> {
                payload = DragPayload.DrawerShortcut(tile.shortcut.id)
                folderIdForBounds = null
                bKey = if (ctx.boundsNamespace.isEmpty()) {
                    when (boundsSection) {
                        DrawerBoundsSection.PINNED -> "pinned_sc:${tile.shortcut.id}"
                        DrawerBoundsSection.FREQUENT -> "frequent_sc:${tile.shortcut.id}"
                        DrawerBoundsSection.NOTIFIED,
                        DrawerBoundsSection.NEWLY_INSTALLED,
                        DrawerBoundsSection.DEFAULT -> "shortcut:${tile.shortcut.id}"
                    }
                } else {
                    "${ctx.boundsNamespace}$keyPrefix${tile.stableKey}"
                }
                isMergeTarget = false
                label = tile.shortcut.label
            }
            is DrawerTile.ContactTile -> {
                payload = DragPayload.DrawerContact(tile.contact.lookupKey)
                folderIdForBounds = null
                bKey = if (ctx.boundsNamespace.isEmpty()) {
                    when (boundsSection) {
                        DrawerBoundsSection.PINNED -> "pinned_contact:${tile.contact.lookupKey}"
                        DrawerBoundsSection.FREQUENT -> "frequent_contact:${tile.contact.lookupKey}"
                        DrawerBoundsSection.NOTIFIED,
                        DrawerBoundsSection.NEWLY_INSTALLED,
                        DrawerBoundsSection.DEFAULT -> "contact:${tile.contact.lookupKey}"
                    }
                } else {
                    "${ctx.boundsNamespace}$keyPrefix${tile.stableKey}"
                }
                isMergeTarget = false
                label = tile.contact.displayName
            }
            is DrawerTile.FolderTile -> {
                payload = DragPayload.DrawerFolder(tile.folder.id)
                folderIdForBounds = tile.folder.id
                bKey = if (ctx.boundsNamespace.isEmpty()) {
                    when (boundsSection) {
                        DrawerBoundsSection.FREQUENT -> "frequent_folder:${tile.folder.id}"
                        else -> "folder:${tile.folder.id}"
                    }
                } else {
                    "${ctx.boundsNamespace}$keyPrefix${tile.stableKey}"
                }
                isMergeTarget = ctx.isFolderMergeHighlighted(tile.folder.id)
                label = tile.folder.name
            }
        }
        val boundsBox = remember(bKey) { DrawerBoundsBox() }
        val onTileClick: () -> Unit = {
            ctx.clearSearchFocus()
            when (tile) {
                is DrawerTile.AppTile -> ctx.onLaunchApp(tile.app)
                is DrawerTile.ShortcutTile -> ctx.onLaunchPinnedShortcut(tile.shortcut)
                is DrawerTile.ContactTile -> ctx.onOpenContact(tile.contact)
                is DrawerTile.FolderTile -> ctx.onFolderClick(tile.folder, boundsBox.rect)
            }
        }
        DraggableDrawerTile(
            payload = payload,
            isBeingDragged = isDragged,
            isMergeHighlighted = isMergeTarget,
            tilePadding = ctx.tilePadding,
            boundsKey = bKey,
            onBoundsChanged = { rect ->
                boundsBox.rect = rect
                ctx.onRegisterBounds(bKey, folderIdForBounds, rect)
            },
            onDisposeBounds = { ctx.onUnregisterBounds(bKey, folderIdForBounds) },
            onClick = onTileClick,
            onStartDrag = ctx.onStartDrag,
            onEndDrag = ctx.onEndDrag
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
                    folder = tile.folder,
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
        boundsKeyFor = { folder ->
            if (ctx.boundsNamespace.isEmpty()) {
                "$boundsPrefix${folder.id}"
            } else {
                "${ctx.boundsNamespace}$keyPrefix${folder.id}"
            }
        },
        state = ctx.state,
        appsByKey = ctx.appsByKey,
        appIconByPackage = ctx.appIconByPackage,
        shortcutIcons = ctx.shortcutIcons,
        cachedContactPhotos = ctx.cachedContactPhotos,
        iconShape = ctx.iconShape,
        labelGap = ctx.appLibraryLabelGap,
        isMergeHighlighted = ctx.isFolderMergeHighlighted,
        onRegisterBounds = { bKey, fid, rect -> ctx.onRegisterBounds(bKey, fid, rect) },
        onUnregisterBounds = { bKey -> ctx.onUnregisterBounds(bKey, bKey) },
        clearSearchFocus = ctx.clearSearchFocus,
        onOpenFolder = ctx.onFolderClick,
        onLaunchApp = ctx.onLaunchApp,
        onLaunchShortcut = ctx.onLaunchPinnedShortcut,
        onOpenContact = ctx.onOpenContact,
        onStartDrag = ctx.onStartDrag,
        onEndDrag = ctx.onEndDrag
    )
}
