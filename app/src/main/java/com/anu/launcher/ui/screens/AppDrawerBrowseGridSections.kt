package com.anu.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.RecentlyUsedStyleOption
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.PinnedShortcutIcon
import androidx.compose.runtime.CompositionLocalProvider
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.ui.components.CompactChipTrailingBadges
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.model.FolderPreviewStyle
import com.anu.launcher.ui.components.AppLibraryFolderCard
import com.anu.launcher.model.LauncherFolder
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.SmartFolders
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.DisposableEffect

internal fun LazyGridScope.drawerPinnedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_pinned_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Pinned",
                    titleColor = palette.primary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerPinnedChipRows(
                env = env,
                tiles = pinnedDrawerTiles,
                rowKeyPrefix = "pinned_chip_row"
            )
        } else {
        items(
            items = pinnedDrawerTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedPinnedDrawerTile.AppTile -> "app"
                    is ResolvedPinnedDrawerTile.ShortcutTile -> "shortcut"
                    is ResolvedPinnedDrawerTile.ContactTile -> "contact"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "pinned_app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(
                            app = app,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            showNotificationBadge = true,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedPinnedDrawerTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "pinned_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedPinnedDrawerTile.ContactTile -> {
                    val contact = tile.contact
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerContact(contact.lookupKey),
                        isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                        tileHeight = drawerTileHeight,
                        boundsKey = "pinned_contact:${contact.lookupKey}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_contact:${contact.lookupKey}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_contact:${contact.lookupKey}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onOpenContact(contact)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = drawerIconSize,
                            iconShape = iconShape,
                            contactLookupKey = contact.lookupKey,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_pinned_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerAppLibraryFolderRows(
    env: DrawerGridRenderEnv,
    folders: List<LauncherFolder>,
    rowKeyPrefix: String
) {
    with(env) {
        val appLibCols = state.settings.appLibraryFolderColumns.coerceIn(2, 3)
        val rowGap = if (appLibCols >= 3) 8.dp else 12.dp
        folders.chunked(appLibCols).forEachIndexed { rowIdx, rowFolders ->
            item(
                span = { GridItemSpan(drawerCols) },
                key = "${rowKeyPrefix}_${appLibCols}_${rowIdx}_${rowFolders.first().id}",
                contentType = "app_library_folder_row"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    rowFolders.forEach { folder ->
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
                        val folderBoundsKey = "folder:${folder.id}"
                        val folderPayload = DragPayload.DrawerFolder(folder.id)
                        val onOpenThisFolder = {
                            keyboardController?.hide()
                            onFolderClick(folder)
                        }
                        DisposableEffect(folderBoundsKey) {
                            onDispose { onUnregisterDrawerBounds(folderBoundsKey) }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { coords ->
                                    onRegisterDrawerBounds(folderBoundsKey, coords.boundsInRoot())
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (isHighlighted) {
                                        Modifier
                                            .background(palette.secondary.copy(alpha = 0.28f))
                                            .border(2.dp, palette.secondary, RoundedCornerShape(16.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val isSmartFolder = SmartFolders.isSmartFolder(folder.id)
                            AppLibraryFolderCard(
                                    folder = folder,
                                    appsByKey = appsByKey,
                                    isLinked = state.isFolderLinked(folder.id),
                                    iconShape = iconShape,
                                    targetIconSize = drawerIconSize,
                                    pinnedShortcuts = state.pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    appIconByPackage = appIconByPackage,
                                    cachedContacts = state.cachedContacts,
                                    cachedContactPhotos = cachedContactPhotos,
                                    showNotificationBadge = true,
                                    onOpenFolder = {
                                        keyboardController?.hide()
                                        onFolderClick(folder)
                                    },
                                    onLaunchApp = { app ->
                                        keyboardController?.hide()
                                        onLaunchApp(app)
                                    },
                                    onLaunchShortcut = { sc ->
                                        keyboardController?.hide()
                                        onLaunchPinnedShortcut(sc)
                                    },
                                    onOpenContact = { c ->
                                        keyboardController?.hide()
                                        onOpenContact(c)
                                    },
                                    onOpenSubfolder = { child ->
                                        keyboardController?.hide()
                                        onFolderClick(child)
                                    },
                                    onLongPressApp = { app, rect ->
                                        keyboardController?.hide()
                                        val center = rect?.center ?: Offset.Zero
                                        onStartDrag(
                                            DragPayload.FolderApp(
                                                folderId = folder.id,
                                                appKey = app.key,
                                                fromLocation = FolderLocation.DRAWER,
                                                isSmartFolder = isSmartFolder
                                            ),
                                            center
                                        )
                                        onEndDrag(true)
                                    },
                                    onLongPressShortcut = { sc, rect ->
                                        keyboardController?.hide()
                                        val center = rect?.center ?: Offset.Zero
                                        onStartDrag(
                                            DragPayload.FolderShortcut(
                                                folderId = folder.id,
                                                shortcutId = sc.id,
                                                fromLocation = FolderLocation.DRAWER,
                                                isSmartFolder = isSmartFolder
                                            ),
                                            center
                                        )
                                        onEndDrag(true)
                                    },
                                    onLongPressContact = { c, rect ->
                                        keyboardController?.hide()
                                        val center = rect?.center ?: Offset.Zero
                                        onStartDrag(
                                            DragPayload.FolderContact(
                                                folderId = folder.id,
                                                lookupKey = c.lookupKey,
                                                fromLocation = FolderLocation.DRAWER,
                                                isSmartFolder = isSmartFolder
                                            ),
                                            center
                                        )
                                        onEndDrag(true)
                                    },
                                    onLongPressSubfolder = { child, rect ->
                                        keyboardController?.hide()
                                        val center = rect?.center ?: Offset.Zero
                                        onStartDrag(
                                            DragPayload.FolderSubfolder(
                                                parentFolderId = folder.id,
                                                childFolderId = child.id,
                                                fromLocation = FolderLocation.DRAWER
                                            ),
                                            center
                                        )
                                        onEndDrag(true)
                                    },
                                    folderSurfaceModifier = Modifier.drawerTileClickAndDrag(
                                        dragKey = "applib_card:${folder.id}",
                                        payload = folderPayload,
                                        onClick = onOpenThisFolder,
                                        onStartDrag = onStartDrag,
                                        onDragDelta = onDragDelta,
                                        onEndDrag = onEndDrag,
                                        onCancelDrag = onCancelDrag
                                    )
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .drawerTileClickAndDrag(
                                            dragKey = "applib_label:${folder.id}",
                                            payload = folderPayload,
                                            onClick = onOpenThisFolder,
                                            onStartDrag = onStartDrag,
                                            onDragDelta = onDragDelta,
                                            onEndDrag = onEndDrag,
                                            onCancelDrag = onCancelDrag
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                                }
                        }
                    }
                    repeat(appLibCols - rowFolders.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerFoldersSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_folders", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Folders",
                    titleColor = palette.primary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerFolderChipRows(
                env = env,
                folders = drawerFolders,
                rowKeyPrefix = "drawer_folder_chip_row",
                boundsPrefix = "folder:"
            )
        } else if (state.settings.folderPreviewStyle == FolderPreviewStyle.APP_LIBRARY) {
            drawerAppLibraryFolderRows(
                env = env,
                folders = drawerFolders,
                rowKeyPrefix = "app_lib_folder_row"
            )
        } else {
        items(
            items = drawerFolders,
            key = { "folder_${it.id}" },
            contentType = { "folder" }
        ) { folder ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
            DraggableDrawerTile(
                payload = DragPayload.DrawerFolder(folder.id),
                isBeingDragged = false,
                isMergeHighlighted = isHighlighted,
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

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_folders", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerNewlyInstalledSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val newlyInstalledApps = catalog.newlyInstalledDrawerApps
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_newly_installed", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Newly Installed",
                    titleColor = palette.secondary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerNotifiedAppChipRows(
                env = env,
                apps = newlyInstalledApps,
                rowKeyPrefix = "new_app_chip_row",
                boundsPrefix = "new_app:"
            )
        } else {
            items(
                items = newlyInstalledApps,
                key = { "new_app_${it.key}" },
                contentType = { "app" }
            ) { app ->
                val isHighlighted =
                    hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                DraggableDrawerTile(
                    payload = DragPayload.DrawerApp(app.key),
                    isBeingDragged = draggedAppKey == app.key,
                    isMergeHighlighted = isHighlighted,
                    tilePadding = drawerTilePadding,
                    tileHeight = drawerTileHeight,
                    boundsKey = "new_app:${app.key}",
                    onBoundsChanged = { rect ->
                        onRegisterDrawerBounds("new_app:${app.key}", rect)
                    },
                    onDisposeBounds = {
                        onUnregisterDrawerBounds("new_app:${app.key}")
                    },
                    onClick = {
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                ) {
                    AppIconImage(
                        app = app,
                        size = drawerIconSize,
                        iconShape = iconShape,
                        showNotificationBadge = true
                    )
                    Spacer(modifier = Modifier.height(drawerLabelGap))
                    GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_newly_installed", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerNotificationsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_notified_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Notifications",
                    titleColor = palette.danger
                )
            }
        }

        if (isCompactChipsMode) {
            drawerNotifiedAppChipRows(
                env = env,
                apps = notifiedDrawerApps,
                rowKeyPrefix = "notified_chip_row"
            )
        } else {
        items(
            items = notifiedDrawerApps,
            key = { "notified_app_${it.key}" },
            contentType = { "app" }
        ) { app ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
            DraggableDrawerTile(
                payload = DragPayload.DrawerApp(app.key),
                isBeingDragged = draggedAppKey == app.key,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "notified_app:${app.key}",
                onBoundsChanged = { rect ->
                    onRegisterDrawerBounds("notified_app:${app.key}", rect)
                },
                onDisposeBounds = {
                    onUnregisterDrawerBounds("notified_app:${app.key}")
                },
                onClick = {
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                AppIconImage(
                    app = app,
                    size = drawerIconSize,
                    iconShape = iconShape,
                    showNotificationBadge = true
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_notified_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerMostUsedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val mostUsedTiles = catalog.mostUsedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_most_used", contentType = "section_header") {
                val clearChipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Most Used",
                    titleColor = palette.tertiary,
                    trailing = {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier
                                .clip(clearChipShape)
                                .clickable(onClick = onClearMostUsed)
                                .padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                )
            }
        }

        if (isCompactChipsMode) {
            drawerMostUsedChipRows(
                env = env,
                tiles = mostUsedTiles,
                rowKeyPrefix = "most_used_chip_row"
            )
        } else {
        items(
            items = mostUsedTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedMostUsedTile.AppTile -> "app"
                    is ResolvedMostUsedTile.ShortcutTile -> "shortcut"
                    is ResolvedMostUsedTile.ContactTile -> "contact"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedMostUsedTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "most_used_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ContactTile -> {
                    val contact = tile.contact
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerContact(contact.lookupKey),
                        isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "most_used_contact:${contact.lookupKey}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_contact:${contact.lookupKey}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_contact:${contact.lookupKey}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onOpenContact(contact)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = drawerIconSize,
                            iconShape = iconShape,
                            contactLookupKey = contact.lookupKey
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_most_used", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyGridScope.drawerRecentlyUsedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val resolvedRecentlyUsed = catalog.resolvedRecentlyUsed
    with(env) {
        val recentChipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)

        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_recently_used", contentType = "recent_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Recently Used",
                    titleColor = palette.primary,
                    trailing = {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier
                                .clip(recentChipShape)
                                .clickable(onClick = onClearRecentlyUsed)
                                .padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                )
            }
        }

        if (isCompactChipsMode && state.settings.recentlyUsedStyle == RecentlyUsedStyleOption.ICON_GRID) {
            drawerRecentlyUsedChipRows(
                env = env,
                items = resolvedRecentlyUsed,
                chipShape = recentChipShape,
                rowKeyPrefix = "recent_wrap_chip_row"
            )
        } else if (state.settings.recentlyUsedStyle == RecentlyUsedStyleOption.ICON_GRID) {
            items(
                items = resolvedRecentlyUsed,
                key = { "recent_grid_${it.itemId}" },
                contentType = { recent ->
                    when (recent) {
                        is ResolvedRecentlyUsedItem.AppItem -> "app"
                        is ResolvedRecentlyUsedItem.ShortcutItem -> "shortcut"
                        is ResolvedRecentlyUsedItem.FolderItem -> "folder"
                        is ResolvedRecentlyUsedItem.ContactItem -> "contact"
                    }
                }
            ) { recent ->
                when (recent) {
                    is ResolvedRecentlyUsedItem.AppItem -> {
                        val app = recent.app
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerApp(app.key),
                            isBeingDragged = draggedAppKey == app.key,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_app:${app.key}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_app:${app.key}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_app:${app.key}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchApp(app)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentlyUsedItem.ShortcutItem -> {
                        val sc = recent.shortcut
                        val parentIcon = appIconByPackage[sc.packageName]
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerShortcut(sc.id),
                            isBeingDragged = draggedShortcutId == sc.id,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_sc:${sc.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_sc:${sc.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_sc:${sc.id}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchPinnedShortcut(sc)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = drawerIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentlyUsedItem.FolderItem -> {
                        val folder = recent.folder
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerFolder(folder.id),
                            isBeingDragged = false,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_folder:${folder.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_folder:${folder.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_folder:${folder.id}")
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

                    is ResolvedRecentlyUsedItem.ContactItem -> {
                        val contact = recent.contact
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerContact(contact.lookupKey),
                            isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_contact:${contact.lookupKey}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_contact:${contact.lookupKey}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_contact:${contact.lookupKey}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onOpenContact(contact)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = drawerIconSize,
                                iconShape = iconShape,
                                contactLookupKey = contact.lookupKey
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                        }
                    }
                }
            }
        } else {
            item(span = { GridItemSpan(drawerCols) }, key = "recently_used_chips", contentType = "recent_chips") {
                LazyRow(
                    modifier = if (isEmbeddedWidget) Modifier.nestedScroll(widgetHorizScrollBlocker) else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    lazyRowItems(
                        items = resolvedRecentlyUsed,
                        key = { "recent_${it.itemId}" }
                    ) { recent ->
                        val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                        val recentBadge = drawerRecentlyUsedBadgeInfo(recent, state, notificationBadgesByPackage)
                        val recentLinked = (recent as? ResolvedRecentlyUsedItem.FolderItem)?.let { state.isFolderLinked(it.folder.id) } == true
                        val recentSc = (recent as? ResolvedRecentlyUsedItem.ShortcutItem)?.shortcut
                        val recentHasOwner = recentSc != null && !LauncherBuiltinShortcuts.isBuiltin(recentSc)
                        val recentOwnerIcon = if (recentHasOwner) recentSc?.let { appIconByPackage[it.packageName] } else null
                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                                .clip(recentChipShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, recentChipShape)
                                .combinedClickable(
                                    onClick = {
                                        keyboardController?.hide()
                                        when (recent) {
                                            is ResolvedRecentlyUsedItem.AppItem -> onLaunchApp(recent.app)
                                            is ResolvedRecentlyUsedItem.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                            is ResolvedRecentlyUsedItem.FolderItem -> onFolderClick(recent.folder)
                                            is ResolvedRecentlyUsedItem.ContactItem -> onOpenContact(recent.contact)
                                        }
                                    },
                                    onLongClick = {
                                        keyboardController?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressRecentlyUsedItem(recent.rawItem, rectHolder.rect)
                                    }
                                )
                                .padding(
                                    start = chipMetrics.hPadStartDp.dp,
                                    end = chipMetrics.hPadEndDp.dp,
                                    top = chipMetrics.vPadDp.dp,
                                    bottom = chipMetrics.vPadDp.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(
                                LocalNotificationBadgesByPackage provides emptyMap(),
                                LocalIconBadgeAppearance provides badgeAppearance.copy(suppressIconOverlayBadges = true)
                            ) {
                                when (recent) {
                                    is ResolvedRecentlyUsedItem.AppItem -> {
                                        AppIconImage(
                                            app = recent.app,
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            showNotificationBadge = false
                                        )
                                    }
                                    is ResolvedRecentlyUsedItem.ShortcutItem -> {
                                        val parentIcon = appIconByPackage[recent.shortcut.packageName]
                                        PinnedShortcutIcon(
                                            shortcut = recent.shortcut,
                                            icon = shortcutIcons[recent.shortcut.id],
                                            parentAppIcon = parentIcon,
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape
                                        )
                                    }
                                    is ResolvedRecentlyUsedItem.FolderItem -> {
                                        FolderPreviewIcon(
                                            folder = recent.folder,
                                            appsByKey = appsByKey,
                                            isLinked = state.isFolderLinked(recent.folder.id),
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            pinnedShortcuts = state.pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContacts = state.cachedContacts,
                                            cachedContactPhotos = cachedContactPhotos,
                                            showNotificationBadge = false
                                        )
                                    }
                                    is ResolvedRecentlyUsedItem.ContactItem -> {
                                        ContactAvatarIcon(
                                            displayName = recent.contact.displayName,
                                            photo = cachedContactPhotos[recent.contact.lookupKey],
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            showBadge = false
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
                            Text(
                                text = recent.label,
                                style = chipTextStyle,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CompactChipTrailingBadges(
                                chipScale = chipMetrics.sizePercent / 100f,
                                notificationBadge = recentBadge,
                                isLinked = recentLinked,
                                showShortcutOwner = recentHasOwner,
                                shortcutOwnerIcon = recentOwnerIcon
                            )
                        }
                    }
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_recently_used", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerOtherAppsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val newlyInstalledDrawerApps = catalog.newlyInstalledDrawerApps
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentlyUsed = catalog.resolvedRecentlyUsed
    val restUnifiedTiles = catalog.restUnifiedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_all_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = if (pinnedDrawerTiles.isNotEmpty() || newlyInstalledDrawerApps.isNotEmpty() || notifiedDrawerApps.isNotEmpty() || mostUsedTiles.isNotEmpty() || resolvedRecentlyUsed.isNotEmpty()) "Other Apps" else "All Apps",
                    titleColor = palette.textSecondary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = restUnifiedTiles,
                rowKeyPrefix = "other_apps_chip_row"
            )
        } else {
        items(
            items = restUnifiedTiles,
            key = { it.stableKey },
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

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_all_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

internal fun LazyGridScope.drawerSearchExtraSections(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    showContactsPermissionBanner: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    val unifiedTiles = catalog.unifiedTiles
    val visibleAppShortcuts = catalog.visibleAppShortcuts
    val visibleContacts = catalog.visibleContacts
    with(env) {
        // 3. Matching App Shortcuts when searching
        if (visibleAppShortcuts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_shortcuts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_shortcuts_search") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Shortcuts",
                    titleColor = palette.primary
                )
            }

            items(
                items = visibleAppShortcuts,
                key = { "app_shortcut_result_${it.packageName}_${it.shortcutInfo.id}" },
                span = { GridItemSpan(drawerCols) }
            ) { shortcutItem ->
                val parentAppIcon = appIconByPackage[shortcutItem.packageName]
                AppShortcutSearchResultRow(
                    shortcut = shortcutItem,
                    parentAppIcon = parentAppIcon,
                    iconShape = iconShape,
                    onLaunch = {
                        keyboardController?.hide()
                        onLaunchAvailableShortcut(shortcutItem)
                    },
                    onPin = {
                        keyboardController?.hide()
                        onPinAvailableShortcut(shortcutItem)
                    },
                    onStartDrag = { payload, startPos ->
                        keyboardController?.hide()
                        onStartDrag(payload, startPos)
                    },
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }

        // 4. Matching Contacts when searching
        if (visibleContacts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_contacts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_contacts_search") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Contacts",
                    titleColor = palette.secondary
                )
            }

            items(
                items = visibleContacts,
                key = { "contact_result_${it.lookupKey}" },
                span = { GridItemSpan(drawerCols) }
            ) { contact ->
                ContactSearchResultRow(
                    contact = contact,
                    iconShape = iconShape,
                    onOpen = {
                        keyboardController?.hide()
                        onOpenContact(contact.toCachedContact())
                    },
                    onDial = {
                        keyboardController?.hide()
                        onDialContact(contact.toCachedContact())
                    },
                    onMessage = {
                        keyboardController?.hide()
                        onMessageContact(contact.toCachedContact())
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressContact(contact.toCachedContact())
                    },
                    onStartDrag = { payload, startPos ->
                        keyboardController?.hide()
                        onStartDrag(payload, startPos)
                    },
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        } else if (showContactsPermissionBanner) {
            item(span = { GridItemSpan(drawerCols) }, key = "contacts_permission_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) 8.dp else 0.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestContactsPermission)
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
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onRequestContactsPermission,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}
