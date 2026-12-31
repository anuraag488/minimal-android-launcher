package com.anu.launcher.feature.home

import androidx.compose.material3.MaterialTheme
import com.anu.launcher.core.ui.folderCardHighlightShape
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
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.feature.notifications.LocalNotifiedAppKeys
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.feature.folder.AppLibraryFolderCard
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
internal data class HomePageRenderMetrics(
    val pageIndex: Int,
    val pageWidthDp: Dp,
    val canvasHeightDp: Dp,
    val gridViewportHeightDp: Dp,
    val adaptiveIconSize: Dp,
    val tilePadding: Dp,
    val tileLabelGap: Dp,
    val effectiveVerticalScroll: Boolean
)

private fun resolveFreeformIconSize(
    boxWidthDp: Dp,
    boxHeightDp: Dp,
    tilePadding: Dp,
    tileLabelGap: Dp,
    iconSizePercent: Int
): Dp {
    val labelReserve = 16.dp
    val safeW = (boxWidthDp - tilePadding * 2).coerceAtLeast(20.dp)
    val safeH = (boxHeightDp - (tilePadding * 2 + tileLabelGap + labelReserve)).coerceAtLeast(20.dp)
    val maxFitting = minOf(safeW, safeH)
    val base = (minOf(boxWidthDp, boxHeightDp) * 0.64f).coerceIn(24.dp, 148.dp)
    return (base * (iconSizePercent / 100f)).coerceIn(20.dp, minOf(160.dp, maxFitting))
}

@Immutable
internal data class HomePlacedItemDragState(
    val isResizing: Boolean,
    val anyWidgetResizing: Boolean,
    val isResizeModeActive: Boolean = false,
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
    val onResizeItemFreeform = interactions.onResizeItemFreeform
    val onCommitFreeformResizeHistory = interactions.onCommitFreeformResizeHistory
    val pageIndex = metrics.pageIndex
    val adaptiveIconSize = metrics.adaptiveIconSize
    val tilePadding = metrics.tilePadding
    val tileLabelGap = metrics.tileLabelGap
    val iconShape = state.settings.iconShape
    val palette = LocalLauncherPalette.current
    val notifiedAppKeys = LocalNotifiedAppKeys.current

    key(item.id) {
        val transitions = LocalLauncherTransitions.current
        val rawBounds = item.freeform
        val effectiveBounds = if (!metrics.effectiveVerticalScroll) {
            rawBounds.sanitized(
                minWFrac = item.minFreeformWFrac(),
                minHDp = item.minFreeformHDp(),
                maxBottomDp = metrics.gridViewportHeightDp.value
            )
        } else {
            rawBounds
        }
        val targetWidthDp = (metrics.pageWidthDp * effectiveBounds.wFrac).coerceAtLeast(32.dp)
        val targetHeightDp = effectiveBounds.hDp.dp.coerceAtLeast(32.dp)
        val itemIconSize = resolveFreeformIconSize(
            boxWidthDp = targetWidthDp,
            boxHeightDp = targetHeightDp,
            tilePadding = tilePadding,
            tileLabelGap = tileLabelGap,
            iconSizePercent = state.settings.iconSizePercent
        )
        val animXState = animateDpAsState(
            targetValue = metrics.pageWidthDp * effectiveBounds.xFrac,
            animationSpec = transitions.spatialSpec(0.90f),
            label = "home_item_x"
        )
        val animYState = animateDpAsState(
            targetValue = effectiveBounds.yDp.dp,
            animationSpec = transitions.spatialSpec(0.90f),
            label = "home_item_y"
        )
        val itemModifier = Modifier
            .offset { IntOffset(animXState.value.roundToPx(), animYState.value.roundToPx()) }
            .width(targetWidthDp)
            .height(targetHeightDp)

        val showOtherWidgetGuides = itemDrag.showOtherWidgetGuides
        val isBeingDragged = itemDrag.isBeingDragged
        val anyWidgetResizing = itemDrag.anyWidgetResizing
        val isResizeModeActive = itemDrag.isResizeModeActive
        val resizeMaxBottomDp = if (metrics.effectiveVerticalScroll && !item.pinMode.isPinned) {
            FreeformConfig.MAX_CANVAS_HEIGHT_DP
        } else {
            metrics.gridViewportHeightDp.value
        }
        val siblingFreeformBounds = if (itemDrag.isResizing) {
            state.pages.getOrNull(pageIndex)?.items
                ?.asSequence()
                ?.filter { it.id != item.id && it.pinMode == item.pinMode }
                ?.map { it.freeform }
                ?.toList()
                .orEmpty()
        } else {
            emptyList()
        }
        val commitFreeformResize: (com.anu.launcher.model.FreeformBounds) -> Boolean = { nextBounds ->
            onResizeItemFreeform(item.id, nextBounds, metrics.gridViewportHeightDp.value)
        }
        val commitFreeformHistory: (com.anu.launcher.model.FreeformBounds) -> Unit = { beforeBounds ->
            onCommitFreeformResizeHistory(item.id, beforeBounds)
        }
        val pageRemovePadding = state.pages.getOrNull(pageIndex)?.removePadding == true
        fun dispatchOrFinishResize(cmd: LauncherCommand) = when {
            isResizeModeActive -> dispatch(LauncherCommand.SelectResizeItem(item.id))
            anyWidgetResizing -> dispatch(LauncherCommand.FinishResizeWidget)
            else -> dispatch(cmd)
        }
        fun resolveWidgetPaddingDp(removePadding: Boolean?): Int = when (removePadding) {
            true -> 0
            false -> state.settings.widgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
            null -> if (pageRemovePadding) 0 else state.settings.widgetPaddingDp
        }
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
                        onTapSelectForResize = if (isResizeModeActive && !isWidgetResizing && !isBeingDragged) ({ dispatch(LauncherCommand.SelectResizeItem(item.id)) }) else null,
                        paddingDp = resolveWidgetPaddingDp(item.removePadding),
                        suppressLongPress = isPageWidgetLongPressSuppressed,
                        onLongPressWidget = {
                            if (!isPageWidgetLongPressSuppressed()) {
                                dispatch(LauncherCommand.LongPressWidget(item.id))
                            }
                        },
                        onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                        onRebindWidgetClick = { dispatch(LauncherCommand.RebindHomeWidget(item)) },
                        onStartWidgetDrag = { payload, startPos ->
                            onStartHomeDrag(payload, startPos)
                        },
                        onEndWidgetDrag = { onEndHomeDrag(false) },
                        freeformBounds = effectiveBounds,
                        pageWidthDp = metrics.pageWidthDp.value,
                        maxBottomDp = resizeMaxBottomDp,
                        snapStepDp = state.settings.freeformSnapDp,
                        siblingBounds = siblingFreeformBounds,
                        onResizeFreeform = commitFreeformResize,
                        onCommitFreeformHistory = commitFreeformHistory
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
                        onTapSelectForResize = if (isResizeModeActive && !isWidgetResizing && !isBeingDragged) ({ dispatch(LauncherCommand.SelectResizeItem(item.id)) }) else null,
                        isOnScrollableHomePage = metrics.effectiveVerticalScroll,
                        showCloseButton = state.settings.showNotificationCloseButton,
                        closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                        cornerRadiusDp = state.settings.cardCornerRadiusDp,
                        outerPaddingDp = resolveWidgetPaddingDp(item.removePadding),
                        onLongPressCard = { guardedOnLongPressWidget(item.id) },
                        onStartDrag = { payload, startPos -> onStartHomeDrag(payload, startPos) },
                        onEndDrag = { onEndHomeDrag(false) },
                        freeformBounds = effectiveBounds,
                        pageWidthDp = metrics.pageWidthDp.value,
                        maxBottomDp = resizeMaxBottomDp,
                        snapStepDp = state.settings.freeformSnapDp,
                        siblingBounds = siblingFreeformBounds,
                        onResizeFreeform = commitFreeformResize,
                        onCommitFreeformHistory = commitFreeformHistory
                    )
                }
            }

            is HomeItem.AppShortcut -> {
                val app = appsByKey[item.appKey]
                if (app != null) {
                    val isHighlighted = itemDrag.isMergeHighlighted
                    val isAppResizing = itemDrag.isResizing
                    Box(
                        modifier = itemModifier.zIndex(if (isAppResizing) 10f else 0f),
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
                            fillMaxHeight = true,
                            onClick = { dispatchOrFinishResize(LauncherCommand.LaunchApp(app)) },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            AppIconImage(app = app, size = itemIconSize, iconShape = iconShape, showNotificationBadge = true)
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(app.label, onWallpaper = true)
                        }
                        if (!isAppResizing && isResizeModeActive && !isBeingDragged) {
                            WidgetGuideOutlineOverlay(
                                outerPad = 2.dp,
                                cornerRadius = 12.dp,
                                onClick = { dispatch(LauncherCommand.SelectResizeItem(item.id)) }
                            )
                        }
                        if (isAppResizing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(2.dp, palette.primary, MaterialTheme.shapes.medium)
                            )
                            FreeformResizeFrame(
                                itemId = item.id,
                                currentBounds = effectiveBounds,
                                minWFrac = item.minFreeformWFrac(),
                                minHDp = item.minFreeformHDp(),
                                pageWidthDp = metrics.pageWidthDp.value,
                                maxBottomDp = resizeMaxBottomDp,
                                snapStepDp = state.settings.freeformSnapDp,
                                siblingBounds = siblingFreeformBounds,
                                onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                                onResizeBounds = commitFreeformResize,
                                onCommitHistory = commitFreeformHistory,
                                onStartDrag = { startRoot ->
                                    onStartHomeDrag(
                                        DragPayload.HomeApp(
                                            itemId = item.id,
                                            appKey = item.appKey,
                                            sourcePageIndex = pageIndex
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

            is HomeItem.FolderRef -> {
                val effectiveKeys = if (item.folderId == SmartFolders.OTHER_APPS_ID) {
                    SmartFolders.personalAndCloneAppKeys(appsByKey)
                } else {
                    appsByKey.keys
                }
                val needsLiveUsageForSmartFolder = item.folderId == SmartFolders.FREQUENT_ID ||
                    item.folderId == SmartFolders.OTHER_APPS_ID
                val folderState = if (needsLiveUsageForSmartFolder) {
                    LocalBuiltinWidgetBridge.current.liveStateProvider()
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
                            isEnlarged = isEnlargedCard
                        )
                        val dynamicCfg = folder.dynamicConfig
                        val onHomeFolderTap = { dispatchOrFinishResize(LauncherCommand.OpenHomeFolder(folder)) }
                        if (dynamicCfg != null && isEnlargedCard) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (isBeingDragged) 0.28f else 1f)
                            ) {
                                DynamicItemsCardSurface(
                                    container = dynamicCfg,
                                    cardId = item.id,
                                    cornerRadiusDp = state.settings.cardCornerRadiusDp,
                                    outerPaddingDp = resolveWidgetPaddingDp(null),
                                    onLongPressCard = {
                                        if (!isPageWidgetLongPressSuppressed()) {
                                            onStartHomeDrag(homeFolderPayload, Offset.Zero)
                                            onEndHomeDrag(true)
                                        }
                                    }
                                )
                            }
                        } else if (isEnlargedCard) {
                            val enlargedHighlightShape = folderCardHighlightShape(iconShape)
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
                                    fun triggerFolderItemMenuDrag(payload: DragPayload, rect: androidx.compose.ui.geometry.Rect?) {
                                        onStartHomeDrag(payload, rect?.center ?: Offset.Zero)
                                        onEndHomeDrag(true)
                                    }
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
                                        onOpenFolder = onHomeFolderTap,
                                        onLaunchApp = { app -> dispatchOrFinishResize(LauncherCommand.LaunchApp(app)) },
                                        onLaunchShortcut = { sc -> dispatchOrFinishResize(LauncherCommand.LaunchPinnedShortcut(sc)) },
                                        onOpenContact = { c -> dispatchOrFinishResize(LauncherCommand.OpenContact(c)) },
                                        onOpenSubfolder = { child -> dispatchOrFinishResize(LauncherCommand.OpenHomeFolder(child)) },
                                        onLongPressApp = { app, rect ->
                                            triggerFolderItemMenuDrag(DragPayload.FolderApp(folder.id, app.key, FolderLocation.HOME, isSmartFolder), rect)
                                        },
                                        onLongPressShortcut = { sc, rect ->
                                            triggerFolderItemMenuDrag(DragPayload.FolderShortcut(folder.id, sc.id, FolderLocation.HOME, isSmartFolder), rect)
                                        },
                                        onLongPressContact = { c, rect ->
                                            triggerFolderItemMenuDrag(DragPayload.FolderContact(folder.id, c.lookupKey, FolderLocation.HOME, isSmartFolder), rect)
                                        },
                                        onLongPressSubfolder = { child, rect ->
                                            triggerFolderItemMenuDrag(DragPayload.FolderSubfolder(folder.id, child.id, FolderLocation.HOME), rect)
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
                                fillMaxHeight = true,
                                onClick = onHomeFolderTap,
                                onStartDrag = onStartHomeDrag,
                                onEndDrag = onEndHomeDrag
                            ) {
                                val compactPreviewFolder = if (dynamicCfg != null) {
                                    resolveDynamicFolderSnapshot(folder, LocalBuiltinWidgetBridge.current)
                                } else {
                                    folder
                                }
                                FolderPreviewIcon(
                                    folder = compactPreviewFolder,
                                    appsByKey = appsByKey,
                                    isLinked = state.isFolderLinked(folder.id),
                                    size = itemIconSize,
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
                        if (!isFolderResizing && isResizeModeActive && !isBeingDragged) {
                            WidgetGuideOutlineOverlay(
                                outerPad = 2.dp,
                                cornerRadius = 14.dp,
                                onClick = { dispatch(LauncherCommand.SelectResizeItem(item.id)) }
                            )
                        }
                        if (isFolderResizing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .border(2.dp, palette.primary, MaterialTheme.shapes.large)
                            )
                            FreeformResizeFrame(
                                itemId = item.id,
                                currentBounds = effectiveBounds,
                                minWFrac = item.minFreeformWFrac(),
                                minHDp = item.minFreeformHDp(),
                                pageWidthDp = metrics.pageWidthDp.value,
                                maxBottomDp = resizeMaxBottomDp,
                                snapStepDp = state.settings.freeformSnapDp,
                                siblingBounds = siblingFreeformBounds,
                                onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                                onResizeBounds = commitFreeformResize,
                                onCommitHistory = commitFreeformHistory,
                                onStartDrag = { startRoot ->
                                    onStartHomeDrag(
                                        DragPayload.HomeFolder(
                                            itemId = item.id,
                                            folderId = folder.id,
                                            sourcePageIndex = pageIndex,
                                            isEnlarged = isEnlargedCard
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
                    val isShortcutResizing = itemDrag.isResizing
                    Box(
                        modifier = itemModifier.zIndex(if (isShortcutResizing) 10f else 0f),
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
                            fillMaxHeight = true,
                            onClick = { dispatchOrFinishResize(LauncherCommand.LaunchPinnedShortcut(sc)) },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = itemIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(sc.label, onWallpaper = true)
                        }
                        if (!isShortcutResizing && isResizeModeActive && !isBeingDragged) {
                            WidgetGuideOutlineOverlay(
                                outerPad = 2.dp,
                                cornerRadius = 12.dp,
                                onClick = { dispatch(LauncherCommand.SelectResizeItem(item.id)) }
                            )
                        }
                        if (isShortcutResizing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(2.dp, palette.primary, MaterialTheme.shapes.medium)
                            )
                            FreeformResizeFrame(
                                itemId = item.id,
                                currentBounds = effectiveBounds,
                                minWFrac = item.minFreeformWFrac(),
                                minHDp = item.minFreeformHDp(),
                                pageWidthDp = metrics.pageWidthDp.value,
                                maxBottomDp = resizeMaxBottomDp,
                                snapStepDp = state.settings.freeformSnapDp,
                                siblingBounds = siblingFreeformBounds,
                                onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                                onResizeBounds = commitFreeformResize,
                                onCommitHistory = commitFreeformHistory,
                                onStartDrag = { startRoot ->
                                    onStartHomeDrag(
                                        DragPayload.HomePinnedShortcut(
                                            itemId = item.id,
                                            shortcutId = sc.id,
                                            sourcePageIndex = pageIndex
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

            is HomeItem.ContactRef -> {
                val contact = state.cachedContacts[item.lookupKey]
                if (contact != null) {
                    val isContactResizing = itemDrag.isResizing
                    Box(
                        modifier = itemModifier.zIndex(if (isContactResizing) 10f else 0f),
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
                            fillMaxHeight = true,
                            onClick = { dispatchOrFinishResize(LauncherCommand.OpenContact(contact)) },
                            onStartDrag = onStartHomeDrag,
                            onEndDrag = onEndHomeDrag
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = itemIconSize,
                                iconShape = iconShape,
                                contactLookupKey = contact.lookupKey
                            )
                            Spacer(modifier = Modifier.height(tileLabelGap))
                            GridTileLabel(contact.displayName, onWallpaper = true)
                        }
                        if (!isContactResizing && isResizeModeActive && !isBeingDragged) {
                            WidgetGuideOutlineOverlay(
                                outerPad = 2.dp,
                                cornerRadius = 12.dp,
                                onClick = { dispatch(LauncherCommand.SelectResizeItem(item.id)) }
                            )
                        }
                        if (isContactResizing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(2.dp, palette.primary, MaterialTheme.shapes.medium)
                            )
                            FreeformResizeFrame(
                                itemId = item.id,
                                currentBounds = effectiveBounds,
                                minWFrac = item.minFreeformWFrac(),
                                minHDp = item.minFreeformHDp(),
                                pageWidthDp = metrics.pageWidthDp.value,
                                maxBottomDp = resizeMaxBottomDp,
                                snapStepDp = state.settings.freeformSnapDp,
                                siblingBounds = siblingFreeformBounds,
                                onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                                onResizeBounds = commitFreeformResize,
                                onCommitHistory = commitFreeformHistory,
                                onStartDrag = { startRoot ->
                                    onStartHomeDrag(
                                        DragPayload.HomeContact(
                                            itemId = item.id,
                                            lookupKey = contact.lookupKey,
                                            sourcePageIndex = pageIndex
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
        }
    }
}


