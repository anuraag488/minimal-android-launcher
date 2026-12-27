package com.anu.launcher.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.BuiltInHomeWidgetCard
import com.anu.launcher.ui.components.GridWidgetCard
import com.anu.launcher.ui.components.LauncherCommand
import com.anu.launcher.ui.components.LocalLauncherDispatch
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.ui.components.AppLibraryFolderCard
import com.anu.launcher.ui.components.HomeWidgetResizeFrame
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import com.anu.launcher.model.IconShapeOption

@Immutable
internal data class HomePageRenderMetrics(
    val pageIndex: Int,
    val canvasSubRows: Int,
    val gridViewportHeightDp: Dp,
    val subCellWidthDp: Dp,
    val subCellHeightDp: Dp,
    val subCellWidthPx: Float,
    val subCellHeightPx: Float,
    val adaptiveIconSize: Dp,
    val tilePadding: Dp,
    val tileLabelGap: Dp,
    val effectiveVerticalScroll: Boolean
)

@Immutable
internal data class HomePlacedItemDragState(
    val effectiveRect: GridRect,
    val isResizing: Boolean,
    val anyWidgetResizing: Boolean,
    val isBeingDragged: Boolean,
    val isMergeHighlighted: Boolean,
    val showOtherWidgetGuides: Boolean
)

@Composable
internal fun HomePlacedItem(
    item: HomeItem,
    state: LauncherState,
    data: HomeScreenData,
    itemDrag: HomePlacedItemDragState,
    interactions: HomeScreenInteractionCallbacks,
    metrics: HomePageRenderMetrics,
    appIconByPackage: Map<String, ImageBitmap?>,
    isPageWidgetLongPressSuppressed: () -> Boolean,
    guardedOnLongPressWidget: (String) -> Unit
) {
    val dispatch = LocalLauncherDispatch.current
    val appsByKey = data.appsByKey
    val shortcutIcons = data.shortcutIcons
    val cachedContactPhotos = data.cachedContactPhotos
    val appWidgetHost = data.appWidgetHost
    val appWidgetManager = data.appWidgetManager
    val onStartHomeDrag = interactions.onStartHomeDrag
    val onEndHomeDrag = interactions.onEndHomeDrag
    val onResizeWidgetRect = interactions.onResizeWidgetRect
    val pageIndex = metrics.pageIndex
    val canvasSubRows = metrics.canvasSubRows
    val subCellWidthDp = metrics.subCellWidthDp
    val subCellHeightDp = metrics.subCellHeightDp
    val subCellWidthPx = metrics.subCellWidthPx
    val subCellHeightPx = metrics.subCellHeightPx
    val adaptiveIconSize = metrics.adaptiveIconSize
    val tilePadding = metrics.tilePadding
    val tileLabelGap = metrics.tileLabelGap
    val iconShape = state.settings.iconShape
    val palette = LocalLauncherPalette.current
    val notifiedAppKeys = LocalNotifiedAppKeys.current

    key(item.id) {
        val transitions = LocalLauncherTransitions.current
        val effectiveRect = itemDrag.effectiveRect
        val animXState = animateDpAsState(
            targetValue = subCellWidthDp * effectiveRect.col,
            animationSpec = transitions.spatialSpec(0.90f),
            label = "home_item_x"
        )
        val animYState = animateDpAsState(
            targetValue = subCellHeightDp * effectiveRect.row,
            animationSpec = transitions.spatialSpec(0.90f),
            label = "home_item_y"
        )
        val itemModifier = Modifier
            .offset { IntOffset(animXState.value.roundToPx(), animYState.value.roundToPx()) }
            .width(subCellWidthDp * effectiveRect.colSpan)
            .height(subCellHeightDp * effectiveRect.rowSpan)

        val showOtherWidgetGuides = itemDrag.showOtherWidgetGuides
        val isBeingDragged = itemDrag.isBeingDragged
        val anyWidgetResizing = itemDrag.anyWidgetResizing
        val pageRemovePadding = state.pages.getOrNull(pageIndex)?.removePadding == true
        when (item) {
            is HomeItem.Widget -> {
                val isWidgetResizing = itemDrag.isResizing
                Box(
                    modifier = itemModifier
                        .zIndex(if (isWidgetResizing) 10f else 0f)
                        .alpha(if (isBeingDragged) 0.28f else 1f)
                ) {
                    GridWidgetCard(
                        widgetItem = item,
                        pageIndex = pageIndex,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        isResizing = isWidgetResizing,
                        showOutlineHighlight = showOtherWidgetGuides && !isWidgetResizing && !isBeingDragged,
                        paddingDp = when (item.removePadding) {
                            true -> 0
                            false -> state.settings.widgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                            null -> if (pageRemovePadding) 0 else state.settings.widgetPaddingDp
                        },
                        maxSubColumns = state.subColumns,
                        maxSubRows = canvasSubRows,
                        subCellWidthPx = subCellWidthPx,
                        subCellHeightPx = subCellHeightPx,
                        suppressLongPress = isPageWidgetLongPressSuppressed,
                        onLongPressWidget = {
                            if (!isPageWidgetLongPressSuppressed()) {
                                dispatch(LauncherCommand.LongPressWidget(item.id))
                            }
                        },
                        onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                        onResizeRect = { newRect ->
                            onResizeWidgetRect(item.id, newRect)
                        },
                        onRebindWidgetClick = { dispatch(LauncherCommand.RebindHomeWidget(item)) },
                        onStartWidgetDrag = { payload, startPos ->
                            onStartHomeDrag(payload, startPos)
                        },
                        onEndWidgetDrag = { onEndHomeDrag(false) }
                    )
                }
            }

            is HomeItem.BuiltinWidget -> {
                val isWidgetResizing = itemDrag.isResizing
                Box(
                    modifier = itemModifier
                        .zIndex(if (isWidgetResizing) 10f else 0f)
                        .alpha(if (isBeingDragged) 0.28f else 1f)
                ) {
                    BuiltInHomeWidgetCard(
                        item = item,
                        pageIndex = pageIndex,
                        notifications = data.notifications,
                        hiddenOngoingCount = data.hiddenOngoingCount,
                        hasNotificationAccess = data.hasNotificationAccess,
                        showWeather = state.settings.showWeatherWidget,
                        weatherState = data.weatherState,
                        showCalendar = state.settings.showCalendarWidget,
                        hasCalendarPermission = data.hasCalendarPermission,
                        upcomingEvents = data.upcomingCalendarEvents,
                        hasContactsPermission = data.hasContactsPermission,
                        azPadRows = data.dockAzPadRows,
                        isResizing = isWidgetResizing,
                        showOutlineHighlight = showOtherWidgetGuides && !isWidgetResizing && !isBeingDragged,
                        isOnScrollableHomePage = metrics.effectiveVerticalScroll,
                        showCloseButton = state.settings.showNotificationCloseButton,
                        closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                        cornerRadiusDp = state.settings.cardCornerRadiusDp,
                        outerPaddingDp = when (item.removePadding) {
                            true -> 0
                            false -> state.settings.widgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                            null -> if (pageRemovePadding) 0 else state.settings.widgetPaddingDp
                        },
                        maxSubColumns = state.subColumns,
                        maxSubRows = canvasSubRows,
                        subCellWidthPx = subCellWidthPx,
                        subCellHeightPx = subCellHeightPx,
                        onLongPressCard = { guardedOnLongPressWidget(item.id) },
                        onResizeRect = { newRect -> onResizeWidgetRect(item.id, newRect) },
                        onStartDrag = { payload, startPos -> onStartHomeDrag(payload, startPos) },
                        onEndDrag = { onEndHomeDrag(false) }
                    )
                }
            }

            is HomeItem.AppShortcut -> {
                val app = appsByKey[item.appKey]
                if (app != null) {
                    val isHighlighted = itemDrag.isMergeHighlighted
                    Box(
                        modifier = itemModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        DraggableHomeTile(
                            payload = DragPayload.HomeApp(
                                itemId = item.id,
                                appKey = item.appKey,
                                sourcePageIndex = pageIndex
                            ),
                            dragKey = item.id,
                            isBeingDragged = isBeingDragged,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = tilePadding,
                            onClick = {
                                if (anyWidgetResizing) {
                                    dispatch(LauncherCommand.FinishResizeWidget)
                                } else {
                                    dispatch(LauncherCommand.LaunchApp(app))
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            AppIconImage(app = app, size = adaptiveIconSize, iconShape = iconShape, showNotificationBadge = true)
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(app.label, onWallpaper = true)
                        }
                    }
                }
            }

            is HomeItem.FolderRef -> {
                val effectiveKeys = if (item.folderId == SmartFolders.OTHER_APPS_ID) {
                    SmartFolders.personalAndCloneAppKeys(appsByKey)
                } else {
                    appsByKey.keys
                }
                val needsLiveUsageForSmartFolder = item.folderId == SmartFolders.FREQUENT_ID ||
                    item.folderId == SmartFolders.OTHER_APPS_ID
                val folderState = if (needsLiveUsageForSmartFolder) {
                    com.anu.launcher.ui.components.LocalBuiltinWidgetBridge.current.liveStateProvider()
                } else {
                    state
                }
                val folder = folderState.resolveFolder(
                    folderId = item.folderId,
                    availableAppKeys = effectiveKeys,
                    notifiedAppKeys = notifiedAppKeys
                )
                if (folder != null) {
                    val isHighlighted = itemDrag.isMergeHighlighted
                    val isFolderResizing = itemDrag.isResizing
                    val isEnlargedCard = item.isEnlargedCard
                    val isSmartFolder = SmartFolders.isSmartFolder(folder.id)
                    Box(
                        modifier = itemModifier
                            .zIndex(if (isFolderResizing) 10f else 0f),
                        contentAlignment = Alignment.Center
                    ) {
                        val homeFolderPayload = DragPayload.HomeFolder(
                            itemId = item.id,
                            folderId = folder.id,
                            sourcePageIndex = pageIndex,
                            colSpan = item.colSpan,
                            rowSpan = item.rowSpan
                        )
                        val onHomeFolderTap = {
                            if (anyWidgetResizing) {
                                dispatch(LauncherCommand.FinishResizeWidget)
                            } else {
                                dispatch(LauncherCommand.OpenHomeFolder(folder))
                            }
                        }
                        if (isEnlargedCard) {
                            val enlargedHighlightShape = remember(iconShape) {
                                when (iconShape) {
                                    IconShapeOption.SQUARE -> RectangleShape
                                    IconShapeOption.SOFT_SQUARE -> RoundedCornerShape(10.dp)
                                    else -> RoundedCornerShape(16.dp)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (isBeingDragged) 0.28f else 1f)
                                    .then(
                                        if (isHighlighted) {
                                            Modifier
                                                .clip(enlargedHighlightShape)
                                                .background(palette.secondary.copy(alpha = 0.28f))
                                                .border(2.dp, palette.secondary, enlargedHighlightShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppLibraryFolderCard(
                                        folder = folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(folder.id),
                                        iconShape = iconShape,
                                        targetIconSize = adaptiveIconSize,
                                        fillContainer = true,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        appIconByPackage = appIconByPackage,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        showNotificationBadge = true,
                                        onOpenFolder = {
                                            if (anyWidgetResizing) {
                                                dispatch(LauncherCommand.FinishResizeWidget)
                                            } else {
                                                dispatch(LauncherCommand.OpenHomeFolder(folder))
                                            }
                                        },
                                        onLaunchApp = { app ->
                                            if (anyWidgetResizing) {
                                                dispatch(LauncherCommand.FinishResizeWidget)
                                            } else {
                                                dispatch(LauncherCommand.LaunchApp(app))
                                            }
                                        },
                                        onLaunchShortcut = { sc ->
                                            if (anyWidgetResizing) {
                                                dispatch(LauncherCommand.FinishResizeWidget)
                                            } else {
                                                dispatch(LauncherCommand.LaunchPinnedShortcut(sc))
                                            }
                                        },
                                        onOpenContact = { c ->
                                            if (anyWidgetResizing) {
                                                dispatch(LauncherCommand.FinishResizeWidget)
                                            } else {
                                                dispatch(LauncherCommand.OpenContact(c))
                                            }
                                        },
                                        onOpenSubfolder = { child ->
                                            if (anyWidgetResizing) {
                                                dispatch(LauncherCommand.FinishResizeWidget)
                                            } else {
                                                dispatch(LauncherCommand.OpenHomeFolder(child))
                                            }
                                        },
                                        onLongPressApp = { app, rect ->
                                            val center = rect?.center ?: Offset.Zero
                                            onStartHomeDrag(
                                                DragPayload.FolderApp(
                                                    folderId = folder.id,
                                                    appKey = app.key,
                                                    fromLocation = FolderLocation.HOME,
                                                    isSmartFolder = isSmartFolder
                                                ),
                                                center
                                            )
                                            onEndHomeDrag(true)
                                        },
                                        onLongPressShortcut = { sc, rect ->
                                            val center = rect?.center ?: Offset.Zero
                                            onStartHomeDrag(
                                                DragPayload.FolderShortcut(
                                                    folderId = folder.id,
                                                    shortcutId = sc.id,
                                                    fromLocation = FolderLocation.HOME,
                                                    isSmartFolder = isSmartFolder
                                                ),
                                                center
                                            )
                                            onEndHomeDrag(true)
                                        },
                                        onLongPressContact = { c, rect ->
                                            val center = rect?.center ?: Offset.Zero
                                            onStartHomeDrag(
                                                DragPayload.FolderContact(
                                                    folderId = folder.id,
                                                    lookupKey = c.lookupKey,
                                                    fromLocation = FolderLocation.HOME,
                                                    isSmartFolder = isSmartFolder
                                                ),
                                                center
                                            )
                                            onEndHomeDrag(true)
                                        },
                                        onLongPressSubfolder = { child, rect ->
                                            val center = rect?.center ?: Offset.Zero
                                            onStartHomeDrag(
                                                DragPayload.FolderSubfolder(
                                                    parentFolderId = folder.id,
                                                    childFolderId = child.id,
                                                    fromLocation = FolderLocation.HOME
                                                ),
                                                center
                                            )
                                            onEndHomeDrag(true)
                                        },
                                        folderSurfaceModifier = Modifier.homeTileClickAndDrag(
                                            dragKey = "${item.id}:card",
                                            payload = homeFolderPayload,
                                            onClick = onHomeFolderTap,
                                            onStartDrag = onStartHomeDrag,
                                            onEndDrag = onEndHomeDrag
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(tileLabelGap))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .homeTileClickAndDrag(
                                            dragKey = "${item.id}:label",
                                            payload = homeFolderPayload,
                                            onClick = onHomeFolderTap,
                                            onStartDrag = onStartHomeDrag,
                                            onEndDrag = onEndHomeDrag
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    GridTileLabel(folder.name, onWallpaper = true)
                                }
                            }
                        } else {
                            DraggableHomeTile(
                                payload = homeFolderPayload,
                                dragKey = item.id,
                                isBeingDragged = isBeingDragged,
                                isMergeHighlighted = isHighlighted,
                                tilePadding = tilePadding,
                                onClick = onHomeFolderTap,
                                onStartDrag = onStartHomeDrag,
                                onEndDrag = onEndHomeDrag
                            ) {
                                FolderPreviewIcon(
                                    folder = folder,
                                    appsByKey = appsByKey,
                                    isLinked = state.isFolderLinked(folder.id),
                                    size = adaptiveIconSize,
                                    iconShape = iconShape,
                                    pinnedShortcuts = state.pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContacts = state.cachedContacts,
                                    cachedContactPhotos = cachedContactPhotos,
                                    showNotificationBadge = true
                                )
                                Spacer(modifier = Modifier.height(tileLabelGap))
                                GridTileLabel(folder.name, onWallpaper = true)
                            }
                        }
                        if (isFolderResizing) {
                            HomeWidgetResizeFrame(
                                itemId = item.id,
                                currentRect = item.gridRect(),
                                minColSpan = HomeGridConfig.SUBGRID_SCALE,
                                minRowSpan = HomeGridConfig.SUBGRID_SCALE,
                                maxSubColumns = state.subColumns,
                                maxSubRows = canvasSubRows,
                                subCellWidthPx = subCellWidthPx,
                                subCellHeightPx = subCellHeightPx,
                                onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                                onResizeRect = { newRect ->
                                    onResizeWidgetRect(item.id, newRect)
                                },
                                onStartDrag = { startRoot ->
                                    onStartHomeDrag(
                                        DragPayload.HomeFolder(
                                            itemId = item.id,
                                            folderId = folder.id,
                                            sourcePageIndex = pageIndex,
                                            colSpan = item.colSpan,
                                            rowSpan = item.rowSpan
                                        ),
                                        startRoot
                                    )
                                },
                                onEndDrag = { onEndHomeDrag(false) }
                            )
                        }
                    }
                }
            }

            is HomeItem.PinnedShortcutRef -> {
                val sc = state.pinnedShortcuts[item.shortcutId]
                if (sc != null) {
                    val parentIcon = appIconByPackage[sc.packageName]
                    Box(
                        modifier = itemModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        DraggableHomeTile(
                            payload = DragPayload.HomePinnedShortcut(
                                itemId = item.id,
                                shortcutId = sc.id,
                                sourcePageIndex = pageIndex
                            ),
                            dragKey = item.id,
                            isBeingDragged = isBeingDragged,
                            isMergeHighlighted = false,
                            tilePadding = tilePadding,
                            onClick = {
                                if (anyWidgetResizing) {
                                    dispatch(LauncherCommand.FinishResizeWidget)
                                } else {
                                    dispatch(LauncherCommand.LaunchPinnedShortcut(sc))
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = adaptiveIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(sc.label, onWallpaper = true)
                        }
                    }
                }
            }

            is HomeItem.ContactRef -> {
                val contact = state.cachedContacts[item.lookupKey]
                if (contact != null) {
                    Box(
                        modifier = itemModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        DraggableHomeTile(
                            payload = DragPayload.HomeContact(
                                itemId = item.id,
                                lookupKey = contact.lookupKey,
                                sourcePageIndex = pageIndex
                            ),
                            dragKey = item.id,
                            isBeingDragged = isBeingDragged,
                            isMergeHighlighted = false,
                            tilePadding = tilePadding,
                            onClick = {
                                if (anyWidgetResizing) {
                                    dispatch(LauncherCommand.FinishResizeWidget)
                                } else {
                                    dispatch(LauncherCommand.OpenContact(contact))
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = adaptiveIconSize,
                                iconShape = iconShape,
                                contactLookupKey = contact.lookupKey
                            )
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(contact.displayName, onWallpaper = true)
                        }
                    }
                }
            }
        }
    }
}


