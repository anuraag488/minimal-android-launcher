package com.anu.launcher.feature.home
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.core.ui.BoundaryOverscrollTracker
import com.anu.launcher.core.ui.LocalHomeGestureTouchGuard
import com.anu.launcher.core.ui.guardHomeGesturesForScrollableWidget
import com.anu.launcher.core.ui.lazyItemScrolledPastPx
import com.anu.launcher.core.ui.rememberBoundaryOverscrollConnection
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.feature.notifications.LocalNotificationTextDensityApplied
import com.anu.launcher.feature.notifications.LocalNotificationWidgetBehavior
import com.anu.launcher.feature.notifications.NotificationItemOptionsDialog
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore
import com.anu.launcher.feature.notifications.NotificationsSectionHeader
import com.anu.launcher.feature.notifications.collectVisibleNotificationSlotItems
import com.anu.launcher.feature.notifications.notificationSectionItems
import com.anu.launcher.feature.notifications.resolveBuiltinWidgetContentPalette
import com.anu.launcher.feature.notifications.resolveNotificationWidgetState
import com.anu.launcher.feature.weather.WeatherCalendarCombinedCard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DockTokens
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.data.defaultItemsWidgetConfig
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.anu.launcher.feature.drawer.DrawerAzPadCell
import com.anu.launcher.feature.drawer.EmbeddedAppDrawerWidgetCard
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.rememberSurfaceCornerRadiusDp
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Standalone Home Grid host for built-in widgets (Weather & Calendar, Notifications,
 * Items, App Drawer, Dock, and Empty placeholder), synced to their configured settings.
 */
@Composable
fun BuiltInHomeWidgetCard(
    item: HomeItem.BuiltinWidget,
    pageIndex: Int,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    hasContactsPermission: Boolean = false,
    azPadRows: List<List<DrawerAzPadCell>> = emptyList(),
    isResizing: Boolean,
    showOutlineHighlight: Boolean = false,
    isOnScrollableHomePage: Boolean = false,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean = false,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onLongPressCard: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeBuiltinWidget, Offset) -> Unit,
    onEndDrag: () -> Unit,
    freeformBounds: FreeformBounds? = null,
    pageWidthDp: Float = 360f,
    maxBottomDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP,
    snapStepDp: Int = FreeformConfig.DEFAULT_SNAP_DP,
    siblingBounds: List<FreeformBounds> = emptyList(),
    onResizeFreeform: ((FreeformBounds) -> Boolean)? = null,
    onCommitFreeformHistory: ((FreeformBounds) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dispatch = LocalLauncherDispatch.current
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    Box(modifier = modifier.fillMaxSize()) {
        when (item.type) {
            BuiltinWidgetType.WEATHER_CALENDAR -> {
                StandaloneWeatherCalendarCard(
                    showWeather = showWeather,
                    weatherState = weatherState,
                    showCalendar = showCalendar,
                    hasCalendarPermission = hasCalendarPermission,
                    upcomingEvents = upcomingEvents,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.NOTIFICATIONS -> {
                StandaloneNotificationsCard(
                    item = item,
                    notifications = notifications,
                    hiddenOngoingCount = hiddenOngoingCount,
                    hasNotificationAccess = hasNotificationAccess,
                    isResizing = isResizing,
                    isOnScrollableHomePage = isOnScrollableHomePage,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.ITEMS -> {
                StandaloneItemsWidgetCard(
                    item = item,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.APP_DRAWER -> {
                EmbeddedAppDrawerWidgetCard(
                    item = item,
                    hasContactsPermission = hasContactsPermission,
                    isResizing = isResizing,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.DOCK -> {
                StandaloneDockWidgetCard(
                    azPadRows = azPadRows,
                    cornerRadiusDp = cornerRadiusDp,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }

            BuiltinWidgetType.EMPTY -> {
                StandaloneEmptyWidgetCard(
                    isResizing = isResizing,
                    outerPaddingDp = outerPaddingDp,
                    onLongPressCard = onLongPressCard
                )
            }
        }

        val effectivePadDp = outerPaddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        ).dp
        val effectiveCornerRadiusDp = cornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        ).dp

        if (!isResizing && showOutlineHighlight) {
            val guideLabel = when (item.type) {
                BuiltinWidgetType.EMPTY -> "Empty"
                BuiltinWidgetType.NOTIFICATIONS -> "Notifications"
                BuiltinWidgetType.DOCK -> "Dock"
                BuiltinWidgetType.WEATHER_CALENDAR -> "Weather & Calendar"
                BuiltinWidgetType.APP_DRAWER -> "App Drawer"
                BuiltinWidgetType.ITEMS -> item.itemsConfig?.title?.takeIf { it.isNotBlank() } ?: "Items"
            }
            WidgetGuideOutlineOverlay(
                outerPad = effectivePadDp,
                cornerRadius = effectiveCornerRadiusDp,
                label = guideLabel,
                centerLabel = item.type == BuiltinWidgetType.EMPTY
            )
        }

        if (isResizing) {
            val resizeShape = remember(effectiveCornerRadiusDp) { RoundedCornerShape(effectiveCornerRadiusDp) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(effectivePadDp)
                    .clip(resizeShape)
                    .border(2.dp, LocalLauncherPalette.current.primary, resizeShape)
            )
            val builtinDragStart: (Offset) -> Unit = { startRoot ->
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
            }
            if (freeformBounds != null && onResizeFreeform != null) {
                FreeformResizeFrame(
                    itemId = item.id,
                    currentBounds = freeformBounds,
                    minWFrac = item.minFreeformWFrac(),
                    minHDp = item.minFreeformHDp(),
                    pageWidthDp = pageWidthDp,
                    maxBottomDp = maxBottomDp,
                    snapStepDp = snapStepDp,
                    siblingBounds = siblingBounds,
                    onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                    onResizeBounds = onResizeFreeform,
                    onCommitHistory = onCommitFreeformHistory,
                    onStartDrag = builtinDragStart,
                    onEndDrag = onEndDrag
                )
            } else {
                HomeWidgetResizeFrame(
                    itemId = item.id,
                    currentRect = item.gridRect(),
                    minColSpan = item.type.minHomeColSpan(maxSubColumns),
                    minRowSpan = item.type.minHomeRowSpan(maxSubRows),
                    maxSubColumns = maxSubColumns,
                    maxSubRows = maxSubRows,
                    subCellWidthPx = subCellWidthPx,
                    subCellHeightPx = subCellHeightPx,
                    onFinishResize = { dispatch(LauncherCommand.FinishResizeWidget) },
                    onResizeRect = onResizeRect,
                    onStartDrag = builtinDragStart,
                    onEndDrag = onEndDrag
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandaloneWeatherCalendarCard(
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationWidgetBehavior.current
    val wcOverride = LocalSurfaceColorOverrides.current.weatherCalendar
    val safeRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.WEATHER_CALENDAR, cornerRadiusDp)
    val outerRadius = safeRadiusDp.dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val padDp = outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    val contentPalette = remember(palette, behavior.showWidgetBorders, wcOverride) {
        val overridden = palette.withSurfaceOverride(LauncherSurfaceTarget.WEATHER_CALENDAR, wcOverride)
        if (wcOverride.backgroundOpacityPercent != null) {
            overridden
        } else {
            resolveBuiltinWidgetContentPalette(
                palette = overridden,
                hideOuterBackground = true,
                showWidgetBorders = behavior.showWidgetBorders
            )
        }
    }

    ProvideSurfaceTextScale(LauncherSurfaceTarget.WEATHER_CALENDAR) {
        com.anu.launcher.ui.theme.ProvideSurfacePalette(contentPalette) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padDp),
                contentAlignment = Alignment.Center
            ) {
                val wcShowBorder = wcOverride.borderOpacityPercent != 0 &&
                    (behavior.showWidgetBorders || wcOverride.border != null || (wcOverride.borderOpacityPercent ?: 0) > 0)
                if (showWeather || showCalendar) {
                    WeatherCalendarCombinedCard(
                        showWeather = showWeather,
                        weatherState = weatherState,
                        showCalendar = showCalendar,
                        hasCalendarPermission = hasCalendarPermission,
                        upcomingEvents = upcomingEvents,
                        cardCornerRadius = outerRadius,
                        fillHeight = true,
                        showBorder = wcShowBorder,
                        onLongPress = onLongPressCard
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .wallpaperBlurBackdrop(shape = outerShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = contentPalette,
                                shape = outerShape,
                                surfaceColor = contentPalette.cardSurfaceSubtle,
                                borderWidth = if (wcShowBorder) 0.75.dp else 0.dp,
                                elevatedSheen = false
                            )
                            .combinedClickable(onClick = onLongPressCard, onLongClick = onLongPressCard)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Enable Weather or Calendar in settings",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentPalette.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandaloneNotificationsCard(
    item: HomeItem.BuiltinWidget,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val notifSurfaceOverride = LocalSurfaceColorOverrides.current.notifications
    val palette = remember(basePalette, notifSurfaceOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.NOTIFICATIONS, notifSurfaceOverride)
    }
    val behavior = LocalNotificationWidgetBehavior.current
    val widgetBridge = LocalBuiltinWidgetBridge.current
    val dispatch = LocalLauncherDispatch.current
    val cardContext = LocalContext.current
    val onDismissNotification: (String) -> Unit = remember(dispatch) { { key -> dispatch(LauncherCommand.DismissNotification(key)) } }
    val onClearAllClearable: () -> Unit = remember(dispatch) { { dispatch(LauncherCommand.ClearAllClearableNotifications) } }

    val effectiveShowHeader = behavior.showNotificationsHeader
    val effectiveHideOuterBackground = behavior.hideBackground

    val resolvedState = remember(
        notifications,
        behavior,
        effectiveShowHeader,
        effectiveHideOuterBackground,
        onDismissNotification,
        onClearAllClearable
    ) {
        resolveNotificationWidgetState(
            notifications = notifications,
            baseBehavior = behavior,
            showHeader = effectiveShowHeader,
            hideBackground = effectiveHideOuterBackground,
            groupByApp = behavior.groupNotificationsByApp,
            maxVisibleCount = behavior.maxVisibleCount,
            includePackages = behavior.includePackages,
            excludePackages = behavior.excludePackages,
            onDismissNotification = onDismissNotification,
            onClearAllClearable = onClearAllClearable
        )
    }
    val effectiveBehavior = resolvedState.effectiveBehavior
    val containerNotifications = resolvedState.containerNotifications
    val clearableCount = resolvedState.clearableCount
    val onClearWidgetNotifications = resolvedState.onClear
    val unseenContainerCount by remember(containerNotifications) {
        derivedStateOf {
            containerNotifications.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
        }
    }
    val groupedSlots = resolvedState.groupedSlots
    val truncatedCount = resolvedState.truncatedCount

    val safeRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.NOTIFICATIONS, cornerRadiusDp)
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val baseDensity = LocalDensity.current
    val notifExtraScale = behavior.textScalePercent.coerceIn(
        NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
        NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
    ) / 100f
    val innerPadDp = if (effectiveHideOuterBackground) {
        0.dp
    } else {
        behavior.cardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ).dp
    }
    val outerNotifSurfaceColor = if (
        palette.isTransparentTheme &&
        notifSurfaceOverride.background == null &&
        notifSurfaceOverride.backgroundOpacityPercent == null
    ) {
        palette.cardSurfaceSubtle
    } else {
        palette.cardSurface
    }
    val notifBorderForcedOff = notifSurfaceOverride.borderOpacityPercent == 0
    val notifBorderForcedOn = notifSurfaceOverride.border != null || (notifSurfaceOverride.borderOpacityPercent ?: 0) > 0
    val effectiveNotifBorder = !notifBorderForcedOff && (behavior.showWidgetBorders || notifBorderForcedOn)
    val showFrostedFrame = !effectiveHideOuterBackground && palette.isTransparentTheme && effectiveNotifBorder
    val showWidgetBorder = !effectiveHideOuterBackground &&
        effectiveNotifBorder &&
        !palette.isTransparentTheme &&
        (outerNotifSurfaceColor.alpha > 0.02f || notifBorderForcedOn)
    val cardPalette = remember(palette, effectiveHideOuterBackground, behavior.showWidgetBorders, notifSurfaceOverride.backgroundOpacityPercent) {
        if (notifSurfaceOverride.backgroundOpacityPercent != null) {
            palette
        } else {
            resolveBuiltinWidgetContentPalette(
                palette = palette,
                hideOuterBackground = effectiveHideOuterBackground,
                showWidgetBorders = behavior.showWidgetBorders
            )
        }
    }
    val outerCardHasFrame = !isResizing && !effectiveHideOuterBackground && (
        showFrostedFrame ||
            palette.isTransparentTheme ||
            LocalWallpaperBlurRenderState.current.isEnabled ||
            outerNotifSurfaceColor.alpha > 0.02f
    )
    val outerCardBlurred = outerCardHasFrame && LocalWallpaperBlurRenderState.current.current != null

    val autoCollapseNotifications = behavior.autoCollapseWhenEmpty && effectiveShowHeader
    val isLauncherStarted = LocalIsLauncherStarted.current
    var autoCollapseNotifExpanded by remember(item.id, autoCollapseNotifications) {
        mutableStateOf(false)
    }
    LaunchedEffect(isLauncherStarted, autoCollapseNotifications) {
        if (!isLauncherStarted && autoCollapseNotifications) {
            autoCollapseNotifExpanded = false
        }
    }
    DisposableEffect(item.id, autoCollapseNotifications) {
        val key = "${item.id}:notifications"
        if (autoCollapseNotifications) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = key,
                isExpanded = { autoCollapseNotifExpanded },
                collapse = { autoCollapseNotifExpanded = false }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(key)
        }
        onDispose { NotificationUiRuntimeStore.unregisterAutoCollapseController(key) }
    }
    val notificationsExpanded = if (autoCollapseNotifications) {
        autoCollapseNotifExpanded
    } else {
        NotificationUiRuntimeStore.isCardExpanded(cardContext, item.id)
    }
    val onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit = { notif ->
        if (autoCollapseNotifications) {
            autoCollapseNotifExpanded = false
        }
        dispatch(LauncherCommand.OpenNotification(notif))
    }
    val activeNotifKeys = remember(notifications) {
        notifications.mapTo(HashSet(notifications.size)) { it.key }
    }
    val activeNotifPackages = remember(notifications) {
        notifications.mapTo(HashSet(notifications.size)) { it.packageName }
    }
    LaunchedEffect(activeNotifKeys, activeNotifPackages, item.id) {
        NotificationUiRuntimeStore.pruneInactiveConversations(activeNotifKeys)
        NotificationUiRuntimeStore.pruneInactiveAppGroups(item.id, activeNotifPackages)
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

    val notifSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val notifSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val homeGestureGuard = LocalHomeGestureTouchGuard.current
    // When hosted inside HomeScreen, HomeScreen's unified pageBoundaryNestedScroll handles
    // boundary swipes so there is no duplicate trigger.
    val gesturesEnabled = !isResizing &&
        !isOnScrollableHomePage &&
        homeGestureGuard == null &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)
    val listTracker = remember { BoundaryOverscrollTracker() }
    val listBoundarySwipe = rememberBoundaryOverscrollConnection(
        tracker = listTracker,
        enableDown = gesturesEnabled && behavior.onSwipeDownHome != null,
        enableUp = gesturesEnabled && behavior.onSwipeUpHome != null,
        dragThresholdPx = notifSwipeDragThresholdPx,
        flingThresholdPx = notifSwipeFlingThresholdPx,
        isAtTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 },
        isAtBottom = { !listState.canScrollForward },
        onSwipeDown = { latestSwipeDownHome?.invoke() },
        onSwipeUp = { latestSwipeUpHome?.invoke() }
    )

    var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        ProvideSurfaceTextScale(
            target = LauncherSurfaceTarget.NOTIFICATIONS,
            extraScale = notifExtraScale
        ) {
        com.anu.launcher.ui.theme.ProvideSurfacePalette(cardPalette) {
        CompositionLocalProvider(
            LocalNotificationTextDensityApplied provides true,
            LocalParentHasWallpaperBlur provides outerCardBlurred,
            LocalNotificationWidgetBehavior provides effectiveBehavior
        ) {
            val outerPad = outerPaddingDp.coerceIn(
                LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
            ).dp
            val effectiveExpanded = if (effectiveShowHeader) notificationsExpanded else true
            val highlightCollapsed = hasNotificationAccess && unseenContainerCount > 0 && !effectiveExpanded

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(outerPad)
                    .wallpaperBlurBackdrop(
                        shape = outerShape,
                        enabled = outerCardHasFrame,
                        ignoreParentBlur = true
                    )
                    .then(
                        when {
                            showFrostedFrame -> Modifier.frostedGlassSurface(
                                palette = palette,
                                shape = outerShape,
                                surfaceColor = outerNotifSurfaceColor,
                                borderWidth = if (highlightCollapsed) 0.dp else 1.dp,
                                elevatedSheen = false
                            ).then(
                                if (highlightCollapsed) Modifier.border(1.25.dp, palette.success.copy(alpha = 0.75f), outerShape)
                                else Modifier
                            )
                            showWidgetBorder -> Modifier
                                .clip(outerShape)
                                .background(outerNotifSurfaceColor)
                                .border(
                                    width = if (highlightCollapsed) 1.25.dp else 1.dp,
                                    color = if (highlightCollapsed) palette.success.copy(alpha = 0.75f) else palette.borderSubtle,
                                    shape = outerShape
                                )
                            !effectiveHideOuterBackground && palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                                palette = palette,
                                shape = outerShape,
                                surfaceColor = outerNotifSurfaceColor,
                                borderWidth = 0.dp,
                                elevatedSheen = false
                            )
                            !effectiveHideOuterBackground -> Modifier
                                .clip(outerShape)
                                .background(outerNotifSurfaceColor)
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
                        onClearAll = onClearWidgetNotifications,
                        onLongPress = onLongPressCard,
                        embeddedInContainer = !effectiveHideOuterBackground,
                        title = "Notifications"
                    )
                }

                val notifTransitions = LocalLauncherTransitions.current
                AnimatedVisibility(
                    visible = effectiveExpanded,
                    enter = notifTransitions.expandEnter(),
                    exit = notifTransitions.shrinkExit(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (effectiveShowHeader) {
                            Spacer(modifier = Modifier.height(maxOf(itemSpacingDp, 4.dp)))
                        }
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = !isResizing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .guardHomeGesturesForScrollableWidget(
                                    canScrollBackward = { listState.canScrollBackward },
                                    canScrollForward = { listState.canScrollForward }
                                )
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
                                widgetBridge = widgetBridge,
                                showCloseButton = showCloseButton,
                                closeButtonOnLeft = closeButtonOnLeft,
                                innerRadius = innerRadius,
                                itemSpacingDp = itemSpacingDp,
                                onOpenNotification = onOpenNotificationWithAutoCollapse,
                                onSelectMenuNotification = { menuNotification = it },
                                onLongPressCard = onLongPressCard,
                                embeddedInContainer = !effectiveHideOuterBackground,
                                groupScrollPastTopPx = if (effectiveBehavior.stickyGroupHeaders) {
                                    { slotKey -> lazyItemScrolledPastPx(listState, slotKey) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }

        }
        }
        }

        menuNotification?.let { selected ->
            val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
            com.anu.launcher.ui.theme.ProvideSurfacePalette(basePalette) {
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
                        dispatch(LauncherCommand.CreateRuleFromNotification(liveSelected))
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

@Composable
private fun StandaloneItemsWidgetCard(
    item: HomeItem.BuiltinWidget,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationWidgetBehavior.current
    val bridge = LocalBuiltinWidgetBridge.current
    val container = item.itemsConfig ?: remember(item.id) { defaultItemsWidgetConfig(item.id) }
    val itemsOverride = LocalSurfaceColorOverrides.current.itemsWidget
    val safeRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.ITEMS_WIDGET, cornerRadiusDp)
    val outerRadius = safeRadiusDp.dp
    val padDp = outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    val contentPalette = remember(palette, behavior.showWidgetBorders, itemsOverride) {
        val overridden = palette.withSurfaceOverride(LauncherSurfaceTarget.ITEMS_WIDGET, itemsOverride)
        if (itemsOverride.backgroundOpacityPercent != null) {
            overridden
        } else {
            resolveBuiltinWidgetContentPalette(
                palette = overridden,
                hideOuterBackground = true,
                showWidgetBorders = behavior.showWidgetBorders
            )
        }
    }

    ProvideSurfaceTextScale(LauncherSurfaceTarget.ITEMS_WIDGET) {
        com.anu.launcher.ui.theme.ProvideSurfacePalette(contentPalette) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padDp)
            ) {
                val itemsShowBorder = itemsOverride.borderOpacityPercent != 0 &&
                    (behavior.showWidgetBorders || itemsOverride.border != null || (itemsOverride.borderOpacityPercent ?: 0) > 0)
                ItemsWidgetCard(
                    container = container,
                    bridge = bridge,
                    cardCornerRadius = outerRadius,
                    cardId = item.id,
                    onLongPressCard = onLongPressCard,
                    fillContainerHeight = true,
                    hideWhenEmpty = false,
                    showBorder = itemsShowBorder
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandaloneDockWidgetCard(
    azPadRows: List<List<DrawerAzPadCell>>,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val dockOverride = LocalSurfaceColorOverrides.current.dock
    val palette = remember(basePalette, dockOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.DOCK, dockOverride)
    }
    val behavior = LocalNotificationWidgetBehavior.current
    val bridge = LocalBuiltinWidgetBridge.current
    val showBg = bridge.launcherState.settings.dockShowBackground
    val safeRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.DOCK, cornerRadiusDp)
    val outerShape = remember(safeRadiusDp) { RoundedCornerShape(safeRadiusDp.dp) }
    val padDp = outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    val dockSurfaceColor = if (
        palette.isTransparentTheme &&
        dockOverride.background == null &&
        dockOverride.backgroundOpacityPercent == null
    ) {
        palette.cardSurfaceSubtle
    } else {
        palette.cardSurface
    }
    val dockBorderForcedOff = dockOverride.borderOpacityPercent == 0
    val dockBorderForcedOn = dockOverride.border != null || (dockOverride.borderOpacityPercent ?: 0) > 0
    val dockShowBorder = !dockBorderForcedOff && (behavior.showWidgetBorders || dockBorderForcedOn)
    val dockOuterBlurred = showBg && LocalWallpaperBlurRenderState.current.current != null
    val bgMod = if (!showBg) {
        Modifier
    } else {
        Modifier
            .wallpaperBlurBackdrop(shape = outerShape, enabled = true, ignoreParentBlur = true)
            .frostedGlassSurface(
                palette = palette,
                shape = outerShape,
                surfaceColor = dockSurfaceColor,
                borderWidth = if (dockShowBorder) 1.dp else 0.dp,
                elevatedSheen = false
            )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padDp)
            .then(bgMod)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPressCard
            )
            .then(if (showBg) Modifier.padding(horizontal = 8.dp, vertical = 4.dp) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        ProvideSurfaceTextScale(LauncherSurfaceTarget.DOCK) {
            com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                CompositionLocalProvider(
                    LocalParentHasWallpaperBlur provides dockOuterBlurred
                ) {
                    val dockHasUsageSmartFolder = remember(bridge.launcherState.settings.dockTokens) {
                        bridge.launcherState.settings.dockTokens.any { token ->
                            val folderId = DockTokens.folderIdFrom(token)
                            folderId == SmartFolders.FREQUENT_ID || folderId == SmartFolders.OTHER_APPS_ID
                        }
                    }
                    LauncherBottomDockRow(
                        state = if (dockHasUsageSmartFolder) bridge.liveStateProvider() else bridge.launcherState,
                        azPadRows = azPadRows,
                        onLongPressDock = onLongPressCard,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandaloneEmptyWidgetCard(
    isResizing: Boolean,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val padDp = outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padDp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPressCard
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isResizing) {
            Text(
                text = "Empty",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary
            )
        }
    }
}
