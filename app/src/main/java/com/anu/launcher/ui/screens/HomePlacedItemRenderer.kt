package com.anu.launcher.ui.screens

import androidx.compose.runtime.Immutable
import androidx.compose.foundation.ScrollState
import com.anu.launcher.ui.components.BuiltInHomeWidgetCard
import com.anu.launcher.model.BuiltinWidgetType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.BuiltInSmartHubCard
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.GridWidgetCard
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.ui.components.AppLibraryFolderCard
import com.anu.launcher.ui.components.HomeWidgetResizeFrame
import androidx.compose.ui.graphics.ImageBitmap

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

@Composable
internal fun HomePlacedItem(
    item: HomeItem,
    state: LauncherState,
    data: HomeScreenData,
    drag: HomeScreenDragState,
    interactions: HomeScreenInteractionCallbacks,
    feeds: HomeScreenFeedCallbacks,
    metrics: HomePageRenderMetrics,
    pageScrollState: ScrollState,
    appIconByPackage: Map<String, ImageBitmap?>,
    pageSmartHubs: List<HomeItem.SmartHub> = emptyList(),
    isPageWidgetLongPressSuppressed: () -> Boolean,
    guardedOnLongPressWidget: (String) -> Unit
) {
    val allApps = data.allApps
    val appsByKey = data.appsByKey
    val shortcutIcons = data.shortcutIcons
    val cachedContactPhotos = data.cachedContactPhotos
    val appWidgetHost = data.appWidgetHost
    val appWidgetManager = data.appWidgetManager
    val notifications = data.notifications
    val hiddenOngoingCount = data.hiddenOngoingCount
    val hasNotificationAccess = data.hasNotificationAccess
    val weatherState = data.weatherState
    val hasCalendarPermission = data.hasCalendarPermission
    val upcomingCalendarEvents = data.upcomingCalendarEvents
    val resizingWidgetId = drag.resizingWidgetId
    val draggedHomeItemId = drag.draggedHomeItemId
    val hoverTarget = drag.hoverTarget
    val onLaunchApp = interactions.onLaunchApp
    val onLaunchPinnedShortcut = interactions.onLaunchPinnedShortcut
    val onOpenContact = interactions.onOpenContact
    val onFolderClick = interactions.onFolderClick
    val onStartHomeDrag = interactions.onStartHomeDrag
    val onHomeDragDelta = interactions.onHomeDragDelta
    val onEndHomeDrag = interactions.onEndHomeDrag
    val onCancelHomeDrag = interactions.onCancelHomeDrag
    val onLongPressWidget = interactions.onLongPressWidget
    val onFinishResizeWidget = interactions.onFinishResizeWidget
    val onResizeWidgetRect = interactions.onResizeWidgetRect
    val onRebindHomeWidgetClick = interactions.onRebindHomeWidgetClick
    val onClickFolderInWidget = interactions.onClickFolderInWidget
    val onRefreshWeather = feeds.onRefreshWeather
    val onConfigureWeather = feeds.onConfigureWeather
    val onRequestLocationPermission = feeds.onRequestLocationPermission
    val onOpenWeatherDetails = feeds.onOpenWeatherDetails
    val onRequestCalendarPermission = feeds.onRequestCalendarPermission
    val onOpenCalendarEvent = feeds.onOpenCalendarEvent
    val onOpenCalendarApp = feeds.onOpenCalendarApp
    val onRequestNotificationAccess = feeds.onRequestNotificationAccess
    val onOpenNotification = feeds.onOpenNotification
    val onTriggerNotificationAction = feeds.onTriggerNotificationAction
    val onSendDirectReply = feeds.onSendDirectReply
    val onDismissNotification = feeds.onDismissNotification
    val onCreateRuleFromNotification = feeds.onCreateRuleFromNotification
    val onClearAllClearableNotifications = feeds.onClearAllClearableNotifications
    val pageIndex = metrics.pageIndex
    val canvasSubRows = metrics.canvasSubRows
    val gridViewportHeightDp = metrics.gridViewportHeightDp
    val subCellWidthDp = metrics.subCellWidthDp
    val subCellHeightDp = metrics.subCellHeightDp
    val subCellWidthPx = metrics.subCellWidthPx
    val subCellHeightPx = metrics.subCellHeightPx
    val adaptiveIconSize = metrics.adaptiveIconSize
    val tilePadding = metrics.tilePadding
    val tileLabelGap = metrics.tileLabelGap
    val effectiveVerticalScroll = metrics.effectiveVerticalScroll
    val iconShape = state.settings.iconShape
    val density = LocalDensity.current
    val palette = LocalLauncherPalette.current
    val notifiedAppKeys = LocalNotifiedAppKeys.current

    key(item.id) {
        val itemModifier = Modifier
            .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row)
            .width(subCellWidthDp * item.colSpan)
            .height(subCellHeightDp * item.rowSpan)

        when (item) {
            is HomeItem.Widget -> {
                val isWidgetResizing = resizingWidgetId == item.id
                Box(
                    modifier = itemModifier
                        .zIndex(if (isWidgetResizing) 10f else 0f)
                        .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                ) { /* math_bounds_widget */
                    GridWidgetCard(
                        widgetItem = item,
                        pageIndex = pageIndex,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        isResizing = isWidgetResizing,
                        paddingDp = when (item.removePadding) {
                            true -> 0
                            false -> state.settings.widgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                            null -> state.settings.widgetPaddingDp
                        },
                        maxSubColumns = state.subColumns,
                        maxSubRows = canvasSubRows,
                        subCellWidthPx = subCellWidthPx,
                        subCellHeightPx = subCellHeightPx,
                        suppressLongPress = isPageWidgetLongPressSuppressed,
                        onLongPressWidget = {
                            if (!isPageWidgetLongPressSuppressed()) {
                                onLongPressWidget(item.id)
                            }
                        },
                        onFinishResize = onFinishResizeWidget,
                        onResizeRect = { newRect ->
                            onResizeWidgetRect(item.id, newRect)
                        },
                        onRebindWidgetClick = { onRebindHomeWidgetClick(item) },
                        onStartWidgetDrag = { payload, startPos ->
                            onStartHomeDrag(payload, startPos)
                        },
                        onWidgetDragDelta = onHomeDragDelta,
                        onEndWidgetDrag = { onEndHomeDrag(false) },
                        onCancelWidgetDrag = onCancelHomeDrag
                    )
                }
            }

            is HomeItem.AppShortcut -> {
                val app = appsByKey[item.appKey]
                if (app != null) {
                    val isHighlighted =
                        hoverTarget is HoverTarget.HomeApp && hoverTarget.itemId == item.id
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
                            dragKey = item.id, /* clean_tile_app */
                            isBeingDragged = draggedHomeItemId == item.id,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = tilePadding,
                            onClick = {
                                if (resizingWidgetId != null) {
                                    onFinishResizeWidget()
                                } else {
                                    onLaunchApp(app)
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onDragDelta = onHomeDragDelta,
                            onEndDrag = onEndHomeDrag,
                            onCancelDrag = onCancelHomeDrag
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
                val folder = state.resolveFolder(
                    folderId = item.folderId,
                    availableAppKeys = effectiveKeys,
                    notifiedAppKeys = notifiedAppKeys
                )
                if (folder != null) {
                    val isHighlighted =
                        hoverTarget is HoverTarget.HomeFolder && hoverTarget.itemId == item.id
                    val isFolderResizing = resizingWidgetId == item.id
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
                            if (resizingWidgetId != null) {
                                onFinishResizeWidget()
                            } else {
                                onFolderClick(folder)
                            }
                        }
                        if (isEnlargedCard) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                    .clip(RoundedCornerShape(16.dp)) /* math_bounds_folder */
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
                                            if (resizingWidgetId != null) {
                                                onFinishResizeWidget()
                                            } else {
                                                onFolderClick(folder)
                                            }
                                        },
                                        onLaunchApp = { app ->
                                            if (resizingWidgetId != null) {
                                                onFinishResizeWidget()
                                            } else {
                                                onLaunchApp(app)
                                            }
                                        },
                                        onLaunchShortcut = { sc ->
                                            if (resizingWidgetId != null) {
                                                onFinishResizeWidget()
                                            } else {
                                                onLaunchPinnedShortcut(sc)
                                            }
                                        },
                                        onOpenContact = { c ->
                                            if (resizingWidgetId != null) {
                                                onFinishResizeWidget()
                                            } else {
                                                onOpenContact(c)
                                            }
                                        },
                                        onOpenSubfolder = { child ->
                                            if (resizingWidgetId != null) {
                                                onFinishResizeWidget()
                                            } else {
                                                onFolderClick(child)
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
                                            onDragDelta = onHomeDragDelta,
                                            onEndDrag = onEndHomeDrag,
                                            onCancelDrag = onCancelHomeDrag
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(tileLabelGap))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .homeTileClickAndDrag(
                                            dragKey = "${item.id}:label",
                                            payload = homeFolderPayload,
                                            onClick = onHomeFolderTap,
                                            onStartDrag = onStartHomeDrag,
                                            onDragDelta = onHomeDragDelta,
                                            onEndDrag = onEndHomeDrag,
                                            onCancelDrag = onCancelHomeDrag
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
                                isBeingDragged = draggedHomeItemId == item.id,
                                isMergeHighlighted = isHighlighted,
                                tilePadding = tilePadding,
                                onClick = onHomeFolderTap,
                                onStartDrag = onStartHomeDrag,
                                onDragDelta = onHomeDragDelta,
                                onEndDrag = onEndHomeDrag,
                                onCancelDrag = onCancelHomeDrag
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
                                onFinishResize = onFinishResizeWidget,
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
                                onDragDelta = onHomeDragDelta,
                                onEndDrag = { onEndHomeDrag(false) },
                                onCancelDrag = onCancelHomeDrag
                            )
                        }
                    }
                }
            }

            is HomeItem.SmartHub -> {
                val isCardResizing = resizingWidgetId == item.id
                val isHubDropHighlighted = hoverTarget is HoverTarget.HomeSmartHubCard && hoverTarget.cardId == item.id
                val cardTopPx = with(density) { (subCellHeightDp * item.row).toPx() }
                Box(
                    modifier = itemModifier
                        .zIndex(if (isCardResizing) 10f else 0f)
                        .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                        .then(
                            if (isHubDropHighlighted) {
                                Modifier
                                    .clip(RoundedCornerShape(state.settings.cardCornerRadiusDp.dp))
                                    .border(2.dp, palette.primary, RoundedCornerShape(state.settings.cardCornerRadiusDp.dp))
                            } else {
                                Modifier
                            }
                        )
                ) { /* math_bounds_smarthub */
                    BuiltInSmartHubCard(
                        item = item,
                        pageIndex = pageIndex,
                        pageSmartHubs = pageSmartHubs,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        notifications = notifications,
                        hiddenOngoingCount = hiddenOngoingCount,
                        hasNotificationAccess = hasNotificationAccess,
                        isResizing = isCardResizing,
                        isOnScrollableHomePage = effectiveVerticalScroll,
                        visibleViewportHeightDp = gridViewportHeightDp,
                        pageScrollOffsetFromCardTopPx = {
                            if (effectiveVerticalScroll) {
                                pageScrollState.value.toFloat() - cardTopPx
                            } else {
                                0f
                            }
                        },
                        showCloseButton = state.settings.showNotificationCloseButton,
                        closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                        cornerRadiusDp = state.settings.cardCornerRadiusDp,
                        outerPaddingDp = state.settings.widgetPaddingDp,
                        showWeather = state.settings.showWeatherInSmartHub,
                        weatherState = weatherState,
                        showCalendar = state.settings.showCalendarInSmartHub,
                        hasCalendarPermission = hasCalendarPermission,
                        upcomingEvents = upcomingCalendarEvents,
                        maxSubColumns = state.subColumns,
                        maxSubRows = canvasSubRows,
                        subCellWidthPx = subCellWidthPx,
                        subCellHeightPx = subCellHeightPx,
                        onRefreshWeather = onRefreshWeather,
                        onConfigureWeather = onConfigureWeather,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenWeatherDetails = onOpenWeatherDetails,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenCalendarEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenNotification = onOpenNotification,
                        onTriggerAction = onTriggerNotificationAction,
                        onSendDirectReply = onSendDirectReply,
                        onDismissNotification = onDismissNotification,
                        onCreateRuleFromNotification = onCreateRuleFromNotification,
                        onClearAllClearable = onClearAllClearableNotifications,
                        onLongPressCard = { guardedOnLongPressWidget(item.id) },
                        onFinishResize = onFinishResizeWidget,
                        onResizeRect = { newRect ->
                            onResizeWidgetRect(item.id, newRect)
                        },
                        onStartDrag = { payload, startPos ->
                            onStartHomeDrag(payload, startPos)
                        },
                        onDragDelta = onHomeDragDelta,
                        onEndDrag = { onEndHomeDrag(false) },
                        onCancelDrag = onCancelHomeDrag
                    )
                }
            }

            is HomeItem.BuiltinWidget -> {
                val isBuiltinResizing = resizingWidgetId == item.id
                val isDrawerDropHighlighted = item.type == BuiltinWidgetType.APP_DRAWER &&
                    hoverTarget is HoverTarget.HomeAppDrawerCard &&
                    hoverTarget.widgetId == item.id
                Box(
                    modifier = itemModifier
                        .zIndex(if (isBuiltinResizing) 10f else 0f)
                        .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                        .then(
                            if (isDrawerDropHighlighted) {
                                Modifier
                                    .clip(RoundedCornerShape(state.settings.cardCornerRadiusDp.dp))
                                    .border(2.dp, palette.primary, RoundedCornerShape(state.settings.cardCornerRadiusDp.dp))
                            } else {
                                Modifier
                            }
                        )
                ) { /* math_bounds_builtin */
                    BuiltInHomeWidgetCard(
                        item = item,
                        pageIndex = pageIndex,
                        state = state,
                        allApps = allApps,
                        appsByKey = appsByKey,
                        shortcutIcons = shortcutIcons,
                        cachedContactPhotos = cachedContactPhotos,
                        notifications = notifications,
                        hiddenOngoingCount = hiddenOngoingCount,
                        hasNotificationAccess = hasNotificationAccess,
                        showWeather = state.settings.showWeatherInSmartHub,
                        weatherState = weatherState,
                        showCalendar = state.settings.showCalendarInSmartHub,
                        hasCalendarPermission = hasCalendarPermission,
                        upcomingEvents = upcomingCalendarEvents,
                        isResizing = isBuiltinResizing,
                        isOnScrollableHomePage = effectiveVerticalScroll,
                        showCloseButton = state.settings.showNotificationCloseButton,
                        closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                        cornerRadiusDp = state.settings.cardCornerRadiusDp,
                        outerPaddingDp = state.settings.widgetPaddingDp,
                        maxSubColumns = state.subColumns,
                        maxSubRows = canvasSubRows,
                        subCellWidthPx = subCellWidthPx,
                        subCellHeightPx = subCellHeightPx,
                        onRefreshWeather = onRefreshWeather,
                        onConfigureWeather = onConfigureWeather,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenWeatherDetails = onOpenWeatherDetails,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenCalendarEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenNotification = onOpenNotification,
                        onTriggerAction = onTriggerNotificationAction,
                        onSendDirectReply = onSendDirectReply,
                        onDismissNotification = onDismissNotification,
                        onCreateRuleFromNotification = onCreateRuleFromNotification,
                        onClearAllClearable = onClearAllClearableNotifications,
                        onLaunchApp = { app ->
                            if (resizingWidgetId != null) {
                                onFinishResizeWidget()
                            } else {
                                onLaunchApp(app)
                            }
                        },
                        onFolderClick = onClickFolderInWidget,
                        onLongPressCard = { guardedOnLongPressWidget(item.id) },
                        onFinishResize = onFinishResizeWidget,
                        onResizeRect = { newRect ->
                            onResizeWidgetRect(item.id, newRect)
                        },
                        onStartDrag = { payload, startPos ->
                            onStartHomeDrag(payload, startPos)
                        },
                        onDragDelta = onHomeDragDelta,
                        onEndDrag = { onEndHomeDrag(false) },
                        onCancelDrag = onCancelHomeDrag
                    )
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
                            isBeingDragged = draggedHomeItemId == item.id,
                            isMergeHighlighted = false,
                            tilePadding = tilePadding,
                            onClick = {
                                if (resizingWidgetId != null) {
                                    onFinishResizeWidget()
                                } else {
                                    onLaunchPinnedShortcut(sc)
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onDragDelta = onHomeDragDelta,
                            onEndDrag = onEndHomeDrag,
                            onCancelDrag = onCancelHomeDrag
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
                            isBeingDragged = draggedHomeItemId == item.id,
                            isMergeHighlighted = false,
                            tilePadding = tilePadding,
                            onClick = {
                                if (resizingWidgetId != null) {
                                    onFinishResizeWidget()
                                } else {
                                    onOpenContact(contact)
                                }
                            },
                            onStartDrag = onStartHomeDrag,
                            onDragDelta = onHomeDragDelta,
                            onEndDrag = onEndHomeDrag,
                            onCancelDrag = onCancelHomeDrag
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
