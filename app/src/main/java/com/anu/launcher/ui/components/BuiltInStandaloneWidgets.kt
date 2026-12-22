package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.anu.launcher.R
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Generic standalone Home Screen host for any [HomeItem.BuiltinWidget] type.
 * Shares one resize/drag frame while delegating inner rendering by [BuiltinWidgetType].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInHomeWidgetCard(
    item: HomeItem.BuiltinWidget,
    pageIndex: Int,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean = false,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean = false,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearable: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeBuiltinWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    Box(modifier = modifier.fillMaxSize()) {
        when (item.type) {
            BuiltinWidgetType.WEATHER_CALENDAR -> {
                StandaloneWeatherCalendarContent(
                    item = item,
                    showWeather = showWeather,
                    weatherState = weatherState,
                    showCalendar = showCalendar,
                    hasCalendarPermission = hasCalendarPermission,
                    upcomingEvents = upcomingEvents,
                    isResizing = isResizing,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onRefreshWeather = onRefreshWeather,
                    onConfigureWeather = onConfigureWeather,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onOpenWeatherDetails = onOpenWeatherDetails,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onOpenCalendarEvent = onOpenCalendarEvent,
                    onOpenCalendarApp = onOpenCalendarApp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.NOTIFICATIONS -> {
                val pageHasMediaPlayer = remember(state.pages, pageIndex, state.smartHubBuiltins) {
                    val pageItems = state.pages.getOrNull(pageIndex)?.items.orEmpty()
                    pageItems.any { it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.MEDIA_PLAYER } ||
                        pageItems.filterIsInstance<HomeItem.SmartHub>().any { hub ->
                            state.activeBuiltinsForHub(hub).any { it.type == BuiltinWidgetType.MEDIA_PLAYER }
                        }
                }
                StandaloneNotificationsContent(
                    item = item,
                    notifications = notifications,
                    hasSiblingMediaPlayer = pageHasMediaPlayer,
                    hiddenOngoingCount = hiddenOngoingCount,
                    hasNotificationAccess = hasNotificationAccess,
                    isResizing = isResizing,
                    isOnScrollableHomePage = isOnScrollableHomePage,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onRequestNotificationAccess = onRequestNotificationAccess,
                    onOpenNotification = onOpenNotification,
                    onTriggerAction = onTriggerAction,
                    onSendDirectReply = onSendDirectReply,
                    onDismissNotification = onDismissNotification,
                    onCreateRuleFromNotification = onCreateRuleFromNotification,
                    onClearAllClearable = onClearAllClearable,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.APP_DRAWER -> {
                StandaloneAppDrawerContent(
                    item = item,
                    state = state,
                    allApps = allApps,
                    appsByKey = appsByKey,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    notifications = notifications,
                    isResizing = isResizing,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLaunchApp = onLaunchApp,
                    onFolderClick = onFolderClick,
                    onLongPressCard = onLongPressCard,
                    onFinishResize = onFinishResize
                )
            }

            BuiltinWidgetType.MEDIA_PLAYER -> {
                StandaloneMediaPlayerContent(
                    item = item,
                    notifications = notifications,
                    isResizing = isResizing,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onOpenNotification = onOpenNotification,
                    onTriggerAction = onTriggerAction,
                    onSendDirectReply = onSendDirectReply,
                    onDismissNotification = onDismissNotification,
                    onLongPressCard = onLongPressCard
                )
            }
        }

        if (isResizing) {
            HomeWidgetResizeFrame(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onFinishResize = onFinishResize,
                onResizeRect = onResizeRect,
                onStartDrag = { startRoot ->
                    val cur = latestItem
                    latestStartDrag(
                        DragPayload.HomeBuiltinWidget(
                            itemId = cur.id,
                            type = cur.type,
                            colSpan = cur.colSpan,
                            rowSpan = cur.rowSpan,
                            sourcePageIndex = latestPage
                        ),
                        startRoot
                    )
                },
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandaloneWeatherCalendarContent(
    item: HomeItem.BuiltinWidget,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    isResizing: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val cfg = item.config as? BuiltinWidgetConfig.WeatherCalendar ?: BuiltinWidgetConfig.WeatherCalendar()
    val effectiveShowWeather = cfg.showWeatherOverride ?: showWeather
    val effectiveShowCalendar = cfg.showCalendarOverride ?: showCalendar
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val padDp = if (isResizing) {
        9.dp
    } else {
        outerPaddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        ).dp
    }
    val contentPalette = remember(palette, behavior.showWidgetBorders) {
        resolveSmartHubContentPalette(
            palette = palette,
            hideOuterBackground = true,
            showWidgetBorders = behavior.showWidgetBorders
        )
    }

    CompositionLocalProvider(LocalLauncherPalette provides contentPalette) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padDp)
                .then(
                    if (isResizing) {
                        Modifier
                            .clip(outerShape)
                            .background(palette.dialogSurface)
                            .border(2.dp, palette.primary, outerShape)
                            .padding(6.dp)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (effectiveShowWeather || effectiveShowCalendar) {
                WeatherCalendarCombinedCard(
                    showWeather = effectiveShowWeather,
                    weatherState = weatherState,
                    showCalendar = effectiveShowCalendar,
                    hasCalendarPermission = hasCalendarPermission,
                    upcomingEvents = upcomingEvents,
                    onRefreshWeather = onRefreshWeather,
                    onConfigureWeather = onConfigureWeather,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onOpenWeatherDetails = onOpenWeatherDetails,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onOpenCalendarEvent = onOpenCalendarEvent,
                    onOpenCalendarApp = onOpenCalendarApp,
                    cardCornerRadius = outerRadius,
                    onLongPress = onLongPressCard
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(outerShape)
                        .background(contentPalette.cardSurfaceSubtle)
                        .border(0.75.dp, contentPalette.borderSubtle, outerShape)
                        .combinedClickable(onClick = onLongPressCard, onLongClick = onLongPressCard)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Enable Weather or Calendar in widget options",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentPalette.textMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandaloneNotificationsContent(
    item: HomeItem.BuiltinWidget,
    notifications: List<ActiveNotificationItem>,
    hasSiblingMediaPlayer: Boolean = false,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit,
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val smartHub = LocalSmartHubBridge.current
    val cardContext = LocalContext.current
    val cfg = item.config as? BuiltinWidgetConfig.Notifications ?: BuiltinWidgetConfig.Notifications()

    val effectiveShowHeader = item.showHeaderOverride ?: behavior.showNotificationsHeader
    val effectiveHideOuterBackground = item.hideBackgroundOverride ?: behavior.hideBackground
    val effectiveIncludePackages = cfg.includePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = cfg.excludePackagesOverride ?: behavior.excludePackages
    val effectiveGroupByApp = cfg.groupNotificationsOverride ?: behavior.groupNotificationsByApp
    val effectiveMaxVisibleCount = cfg.maxVisibleCountOverride ?: behavior.maxVisibleCount

    val resolvedState = remember(
        notifications,
        behavior,
        effectiveShowHeader,
        effectiveHideOuterBackground,
        effectiveGroupByApp,
        effectiveMaxVisibleCount,
        effectiveIncludePackages,
        effectiveExcludePackages,
        cfg.mediaDisplayMode,
        hasSiblingMediaPlayer,
        onDismissNotification,
        onClearAllClearable
    ) {
        resolveNotificationWidgetState(
            notifications = notifications,
            baseBehavior = behavior,
            showHeader = effectiveShowHeader,
            hideBackground = effectiveHideOuterBackground,
            groupByApp = effectiveGroupByApp,
            maxVisibleCount = effectiveMaxVisibleCount,
            includePackages = effectiveIncludePackages,
            excludePackages = effectiveExcludePackages,
            mediaDisplayMode = cfg.mediaDisplayMode,
            hasSiblingMediaPlayer = hasSiblingMediaPlayer,
            onDismissNotification = onDismissNotification,
            onClearAllClearable = onClearAllClearable
        )
    }
    val effectiveBehavior = resolvedState.effectiveBehavior
    val containerNotifications = resolvedState.containerNotifications
    val clearableCount = resolvedState.clearableCount
    val onClearWidgetNotifications = resolvedState.onClear
    val unseenContainerCount = resolvedState.unseenCount
    val groupedSlots = resolvedState.groupedSlots
    val truncatedCount = resolvedState.truncatedCount

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, behavior.textScalePercent) {
        val factor = behavior.textScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ) / 100f
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }
    val innerPadDp = if (effectiveHideOuterBackground) {
        0.dp
    } else {
        behavior.cardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ).dp
    }
    val showFrostedFrame = !effectiveHideOuterBackground && palette.isTransparentTheme && behavior.showWidgetBorders
    val showWidgetBorder = !effectiveHideOuterBackground &&
        behavior.showWidgetBorders &&
        !palette.isTransparentTheme &&
        palette.cardSurface.alpha > 0.02f
    val cardPalette = remember(palette, effectiveHideOuterBackground, behavior.showWidgetBorders) {
        resolveSmartHubContentPalette(
            palette = palette,
            hideOuterBackground = effectiveHideOuterBackground,
            showWidgetBorders = behavior.showWidgetBorders
        )
    }
    val outerCardHasFrame = !isResizing && !effectiveHideOuterBackground && (
        showFrostedFrame ||
            (palette.isTransparentTheme && LocalWallpaperBlurRenderState.current.isEnabled) ||
            (!palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f)
    )
    val outerCardBlurred = outerCardHasFrame && LocalWallpaperBlurRenderState.current.current != null

    val autoCollapseNotifications = behavior.autoCollapseWhenEmpty && effectiveShowHeader
    val isLauncherStarted = LocalIsLauncherStarted.current
    var autoCollapseNotifExpanded by remember(item.id, autoCollapseNotifications) {
        mutableStateOf(false)
    }
    NotificationAutoCollapseEffect(
        controllerKey = "${item.id}:notifications",
        enabled = autoCollapseNotifications,
        isLauncherStarted = isLauncherStarted,
        isExpanded = { autoCollapseNotifExpanded },
        onCollapse = { autoCollapseNotifExpanded = false }
    )
    val notificationsExpanded = if (autoCollapseNotifications) {
        autoCollapseNotifExpanded
    } else {
        NotificationUiRuntimeStore.isCardExpanded(cardContext, item.id)
    }
    val onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit = { notif ->
        if (autoCollapseNotifications) {
            autoCollapseNotifExpanded = false
        }
        onOpenNotification(notif)
    }
    LaunchedEffect(notifications, item.id) {
        NotificationUiRuntimeStore.pruneInactiveConversations(notifications.mapTo(HashSet()) { it.key })
        NotificationUiRuntimeStore.pruneInactiveAppGroups(item.id, notifications.mapTo(HashSet()) { it.packageName })
    }
    LaunchedEffect(isLauncherStarted, notificationsExpanded, hasNotificationAccess, groupedSlots) {
        if (isLauncherStarted && notificationsExpanded && hasNotificationAccess) {
            val visibleExpandedItems = collectVisibleNotificationSlotItems(item.id, groupedSlots)
            if (visibleExpandedItems.isNotEmpty()) {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleExpandedItems)
            }
        }
    }

    val listState = rememberLazyListState()
    val listScope = rememberCoroutineScope()
    DisposableEffect(item.id, listState, listScope, behavior.onRegisterScrollController, behavior.onUnregisterScrollController) {
        behavior.onRegisterScrollController?.invoke(
            item.id,
            { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 },
            {
                listScope.launch {
                    if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                        listState.animateScrollToItem(0)
                    }
                }
            }
        )
        onDispose { behavior.onUnregisterScrollController?.invoke(item.id) }
    }

    val hubSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val hubSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val gesturesEnabled = !isResizing &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)
    val listTracker = remember { BoundaryOverscrollTracker() }
    val listBoundarySwipe = rememberBoundaryOverscrollConnection(
        tracker = listTracker,
        enableDown = gesturesEnabled,
        dragThresholdPx = hubSwipeDragThresholdPx,
        flingThresholdPx = hubSwipeFlingThresholdPx,
        isAtTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 },
        isAtBottom = { !listState.canScrollForward },
        onSwipeDown = { latestSwipeDownHome?.invoke() },
        onSwipeUp = { latestSwipeUpHome?.invoke() }
    )

    var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalNotificationTextDensityApplied provides true,
            LocalParentHasWallpaperBlur provides outerCardBlurred,
            LocalLauncherPalette provides cardPalette,
            LocalSmartHubBehavior provides effectiveBehavior
        ) {
            val outerPad = if (isResizing) {
                9.dp
            } else {
                outerPaddingDp.coerceIn(
                    LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                    LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                ).dp
            }
            val effectiveExpanded = if (effectiveShowHeader) notificationsExpanded else true
            val highlightCollapsed = hasNotificationAccess && unseenContainerCount > 0 && !effectiveExpanded

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outerPad)
                    .wallpaperBlurBackdrop(
                        shape = outerShape,
                        enabled = !isResizing && outerCardHasFrame,
                        ignoreParentBlur = true
                    )
                    .then(
                        when {
                            isResizing -> Modifier
                                .clip(outerShape)
                                .background(palette.dialogSurface)
                                .border(2.dp, palette.primary, outerShape)
                            showFrostedFrame -> Modifier.frostedGlassSurface(
                                palette = palette,
                                shape = outerShape,
                                surfaceColor = palette.cardSurface,
                                borderWidth = if (highlightCollapsed) 1.25.dp else 1.dp,
                                elevatedSheen = false
                            ).then(
                                if (highlightCollapsed) Modifier.border(1.25.dp, palette.success.copy(alpha = 0.75f), outerShape)
                                else Modifier
                            )
                            showWidgetBorder -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                                .border(
                                    width = if (highlightCollapsed) 1.25.dp else 1.dp,
                                    color = if (highlightCollapsed) palette.success.copy(alpha = 0.75f) else palette.borderSubtle,
                                    shape = outerShape
                                )
                            !effectiveHideOuterBackground -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                            else -> Modifier
                        }
                    )
                    .padding(innerPadDp)
            ) {
                if (effectiveShowHeader) {
                    NotificationsSectionHeader(
                        count = containerNotifications.size,
                        unseenCount = unseenContainerCount,
                        onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                        snoozedCount = behavior.snoozedCount,
                        clearableCount = clearableCount,
                        hasAccess = hasNotificationAccess,
                        expanded = effectiveExpanded,
                        onToggleExpanded = {
                            val expanding = !notificationsExpanded
                            if (expanding) {
                                NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications)
                            }
                            if (autoCollapseNotifications) {
                                autoCollapseNotifExpanded = expanding
                            } else {
                                NotificationUiRuntimeStore.setCardExpanded(cardContext, item.id, expanding)
                            }
                        },
                        cardCornerRadius = innerRadius,
                        badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                        onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                        onOpenHistory = behavior.onOpenNotificationHistory,
                        onOpenRules = behavior.onOpenNotificationRules,
                        onOpenSettings = behavior.onOpenSettings,
                        onClearAll = onClearWidgetNotifications,
                        onLongPress = onLongPressCard,
                        embeddedInContainer = !effectiveHideOuterBackground,
                        title = item.title
                    )
                }

                if (effectiveExpanded) {
                    if (effectiveShowHeader) {
                        Spacer(modifier = Modifier.height(maxOf(itemSpacingDp, 4.dp)))
                    }
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isResizing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = true)
                            .pointerInput(listState, gesturesEnabled) {
                                awaitEachGesture {
                                    awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    listTracker.onTouchDown(
                                        isRestingAtTop = listState.firstVisibleItemIndex == 0 &&
                                            listState.firstVisibleItemScrollOffset == 0 &&
                                            !listState.isScrollInProgress,
                                        isRestingAtBottom = !listState.canScrollForward &&
                                            !listState.isScrollInProgress
                                    )
                                }
                            }
                            .nestedScroll(listBoundarySwipe),
                        verticalArrangement = Arrangement.spacedBy(itemSpacingDp),
                        contentPadding = PaddingValues(bottom = 2.dp)
                    ) {
                        notificationSectionItems(
                            cardId = item.id,
                            hasNotificationAccess = hasNotificationAccess,
                            hasTopSections = false,
                            containerNotifications = containerNotifications,
                            hiddenOngoingCount = hiddenOngoingCount,
                            groupedSlots = groupedSlots,
                            truncatedCount = truncatedCount,
                            behavior = effectiveBehavior,
                            smartHub = smartHub,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            innerRadius = innerRadius,
                            itemSpacingDp = itemSpacingDp,
                            onRequestNotificationAccess = onRequestNotificationAccess,
                            onOpenNotification = onOpenNotificationWithAutoCollapse,
                            onTriggerAction = onTriggerAction,
                            onSendDirectReply = onSendDirectReply,
                            onDismissNotification = onDismissNotification,
                            onSelectMenuNotification = { menuNotification = it },
                            onLongPressCard = onLongPressCard,
                            embeddedInContainer = !effectiveHideOuterBackground,
                            groupScrollPastTopPx = if (effectiveBehavior.stickyContainerHeaders) {
                                { slotKey -> lazyItemScrolledPastPx(listState, slotKey) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }

            menuNotification?.let { selected ->
                val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
                CompositionLocalProvider(LocalLauncherPalette provides palette) {
                    NotificationItemOptionsDialog(
                        notification = liveSelected,
                        onDismiss = { menuNotification = null },
                        onOpenNotification = {
                            menuNotification = null
                            onOpenNotificationWithAutoCollapse(liveSelected)
                        },
                        onDismissNotification = {
                            menuNotification = null
                            onDismissNotification(liveSelected.key)
                        },
                        onCreateRule = {
                            menuNotification = null
                            onCreateRuleFromNotification(liveSelected)
                        },
                        onResizeWidget = {
                            menuNotification = null
                            onLongPressCard()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StandaloneAppDrawerContent(
    item: HomeItem.BuiltinWidget,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifications: List<ActiveNotificationItem>,
    isResizing: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val cfg = item.config as? BuiltinWidgetConfig.AppDrawer ?: BuiltinWidgetConfig.AppDrawer()
    val effectiveState = remember(state, cfg) { cfg.applyToState(state) }
    val showFrostedFrame = palette.isTransparentTheme && state.settings.showWidgetBorders
    val isClearWidgetBg = (palette.isTransparentTheme && !showFrostedFrame) ||
        (!palette.isTransparentTheme && state.settings.surfaceOpacityPercent == 0)
    val showWidgetBorder = state.settings.showWidgetBorders && !palette.isTransparentTheme && state.settings.surfaceOpacityPercent > 0
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerShape = remember(safeRadiusDp) { RoundedCornerShape(safeRadiusDp.dp) }
    val drawerCardHasWallpaperBlur = !isResizing && !isClearWidgetBg && LocalWallpaperBlurRenderState.current.current != null

    CompositionLocalProvider(LocalParentHasWallpaperBlur provides drawerCardHasWallpaperBlur) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                    ).dp
                )
                .wallpaperBlurBackdrop(
                    shape = outerShape,
                    enabled = !isResizing && !isClearWidgetBg,
                    ignoreParentBlur = true
                )
                .then(
                    when {
                        isResizing -> Modifier
                            .clip(outerShape)
                            .background(palette.dialogSurface)
                            .border(2.dp, palette.primary, outerShape)
                        showFrostedFrame -> Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = outerShape,
                            surfaceColor = palette.cardSurfaceElevated,
                            borderWidth = 1.dp,
                            elevatedSheen = false
                        )
                        isClearWidgetBg -> Modifier
                            .clip(outerShape)
                            .background(Color.Transparent)
                        showWidgetBorder -> Modifier
                            .clip(outerShape)
                            .background(palette.cardSurface)
                            .border(1.dp, palette.borderSubtle, outerShape)
                        else -> Modifier
                            .clip(outerShape)
                            .background(palette.cardSurface)
                    }
                )
                .padding(
                    start = if (isResizing) 10.dp else 6.dp,
                    end = if (isResizing) 10.dp else 6.dp,
                    top = if (isResizing) 11.dp else 4.dp,
                    bottom = if (isResizing) 10.dp else 6.dp
                )
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                EmbeddedAppDrawerHost(
                    widgetId = item.id,
                    state = effectiveState,
                    allApps = allApps,
                    appsByKey = appsByKey,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    notifications = notifications,
                    isResizing = isResizing,
                    enableBoundarySwipes = true,
                    isClearBackground = isClearWidgetBg,
                    onFallbackLaunchApp = onLaunchApp,
                    onFallbackFolderClick = { folder -> onFolderClick(folder, null) },
                    onWidgetOptionsClick = onLongPressCard,
                    onFinishResize = onFinishResize
                )
            }
        }
    }
}

/**
 * Embedded App Drawer built-in widget section hosted inside a Smart Hub card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubEmbeddedAppDrawerSection(
    hubId: String,
    smartHub: SmartHubBridge,
    heightDp: Int,
    cardCornerRadius: Dp,
    isResizingHub: Boolean,
    onLongPressSection: () -> Unit,
    maxAvailableHeightDp: Dp = Dp.Unspecified,
    sectionKey: String = "hub_drawer_$hubId",
    title: String = "App Drawer",
    showHeader: Boolean = true,
    autoCollapse: Boolean = false,
    drawerConfig: BuiltinWidgetConfig.AppDrawer? = null
) {
    val palette = LocalLauncherPalette.current
    val drawerContext = LocalContext.current
    val drawerCardKey = sectionKey
    val effectiveAutoCollapse = autoCollapse && showHeader
    val isLauncherStarted = LocalIsLauncherStarted.current
    val effectiveDrawerState = remember(smartHub.launcherState, drawerConfig) {
        drawerConfig?.applyToState(smartHub.launcherState) ?: smartHub.launcherState
    }
    var autoCollapseExpanded by remember(drawerCardKey, effectiveAutoCollapse) { mutableStateOf(false) }
    NotificationAutoCollapseEffect(
        controllerKey = "$hubId:$drawerCardKey",
        enabled = effectiveAutoCollapse,
        isLauncherStarted = isLauncherStarted,
        isExpanded = { autoCollapseExpanded },
        onCollapse = { autoCollapseExpanded = false }
    )
    val expanded = when {
        !showHeader -> true
        effectiveAutoCollapse -> autoCollapseExpanded
        else -> NotificationUiRuntimeStore.isCardExpanded(drawerContext, drawerCardKey)
    }
    val safeHeightDp = heightDp.coerceIn(
        NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
        NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
    ).dp
    val effectiveHeightDp = if (maxAvailableHeightDp.isSpecified) {
        minOf(safeHeightDp, maxAvailableHeightDp).coerceAtLeast(132.dp)
    } else {
        safeHeightDp
    }
    val sectionShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val sectionProvidesBlur = LocalParentHasWallpaperBlur.current || LocalWallpaperBlurRenderState.current.current != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (expanded) Modifier.height(effectiveHeightDp) else Modifier)
            .wallpaperBlurBackdrop(shape = sectionShape)
            .then(
                if (palette.isTransparentTheme) {
                    Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = sectionShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                } else {
                    Modifier
                        .clip(sectionShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, sectionShape)
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = {
                            if (effectiveAutoCollapse) {
                                autoCollapseExpanded = !autoCollapseExpanded
                            } else {
                                NotificationUiRuntimeStore.setCardExpanded(drawerContext, drawerCardKey, !expanded)
                            }
                        },
                        onLongClick = onLongPressSection
                    )
                    .padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_apps),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = title.ifBlank { "App Drawer" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = palette.textMuted,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(16.dp)
                )
            }
        }
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                CompositionLocalProvider(LocalParentHasWallpaperBlur provides sectionProvidesBlur) {
                    EmbeddedAppDrawerHost(
                        widgetId = drawerCardKey,
                        state = effectiveDrawerState,
                        allApps = smartHub.allApps,
                        appsByKey = smartHub.appsByKey,
                        shortcutIcons = smartHub.shortcutIcons,
                        cachedContactPhotos = smartHub.cachedContactPhotos,
                        notifications = emptyList(),
                        isResizing = isResizingHub,
                        enableBoundarySwipes = false,
                        onFallbackLaunchApp = smartHub.onLaunchApp,
                        onFallbackLaunchShortcut = smartHub.onLaunchShortcut,
                        onFallbackOpenContact = smartHub.onOpenContact,
                        onFallbackFolderClick = { folder -> smartHub.onOpenFolder(folder, null) },
                        onWidgetOptionsClick = onLongPressSection
                    )
                }
            }
        }
    }
}

@Composable
private fun StandaloneMediaPlayerContent(
    item: HomeItem.BuiltinWidget,
    notifications: List<ActiveNotificationItem>,
    isResizing: Boolean,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val cfg = item.config as? BuiltinWidgetConfig.MediaPlayer ?: BuiltinWidgetConfig.MediaPlayer()
    val mediaNotifications = remember(notifications) { notifications.filter { it.isMedia } }
    if (mediaNotifications.isEmpty() && !cfg.showWhenIdle && !isResizing) {
        return
    }
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val padDp = if (isResizing) 9.dp else outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    val effectiveShowHeader = item.showHeaderOverride ?: false
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padDp)
    ) {
        SmartHubMediaPlayerCard(
            title = item.title,
            showHeader = effectiveShowHeader,
            mediaNotifications = mediaNotifications,
            cardCornerRadius = outerRadius,
            itemSpacingDp = itemSpacingDp,
            behavior = behavior,
            hubPalette = palette,
            showCloseButton = showCloseButton,
            closeButtonOnLeft = closeButtonOnLeft,
            onOpenNotification = onOpenNotification,
            onTriggerAction = onTriggerAction,
            onSendDirectReply = onSendDirectReply,
            onDismissNotification = onDismissNotification,
            onSelectMenuNotification = { onLongPressCard() },
            onLongPressSection = onLongPressCard
        )
    }
}
