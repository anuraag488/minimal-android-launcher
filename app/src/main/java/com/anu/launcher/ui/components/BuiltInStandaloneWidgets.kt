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
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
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
 * Standalone Home Screen Weather & Calendar widget.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInWeatherCalendarWidgetCard(
    item: HomeItem.WeatherCalendarWidget,
    pageIndex: Int,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    isResizing: Boolean,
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
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeWeatherCalendarWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val effectiveShowWeather = item.showWeatherOverride ?: showWeather
    val effectiveShowCalendar = item.showCalendarOverride ?: showCalendar
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val outerShape = RoundedCornerShape(outerRadius)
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

    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    Box(modifier = modifier.fillMaxSize()) {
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
                        DragPayload.HomeWeatherCalendarWidget(
                            itemId = cur.id,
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

/**
 * Standalone Home Screen Notifications widget (independent of Smart Hub).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInNotificationsWidgetCard(
    item: HomeItem.NotificationsWidget,
    pageIndex: Int,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean = false,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeNotificationsWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val smartHub = LocalSmartHubBridge.current
    val cardContext = LocalContext.current

    val effectiveShowHeader = item.showHeaderOverride ?: behavior.showNotificationsHeader
    val effectiveHideOuterBackground = item.hideBackgroundOverride ?: behavior.hideBackground
    val effectiveIncludePackages = item.notificationIncludePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = item.notificationExcludePackagesOverride ?: behavior.excludePackages
    val effectiveGroupByApp = item.groupNotificationsOverride ?: behavior.groupNotificationsByApp
    val effectiveMaxVisibleCount = item.maxVisibleCountOverride ?: behavior.maxVisibleCount
    val effectiveBehavior = remember(
        behavior,
        effectiveShowHeader,
        effectiveHideOuterBackground,
        effectiveIncludePackages,
        effectiveExcludePackages,
        effectiveGroupByApp,
        effectiveMaxVisibleCount
    ) {
        behavior.copy(
            showNotifications = true,
            showNotificationsHeader = effectiveShowHeader,
            hideBackground = effectiveHideOuterBackground,
            includePackages = effectiveIncludePackages,
            excludePackages = effectiveExcludePackages,
            groupNotificationsByApp = effectiveGroupByApp,
            maxVisibleCount = effectiveMaxVisibleCount
        )
    }

    val includePkgSet = remember(effectiveIncludePackages) { effectiveIncludePackages.toSet() }
    val excludePkgSet = remember(effectiveExcludePackages) { effectiveExcludePackages.toSet() }
    val containerNotifications = remember(notifications, includePkgSet, excludePkgSet) {
        if (includePkgSet.isEmpty() && excludePkgSet.isEmpty()) {
            notifications
        } else {
            notifications.filter { n ->
                val included = includePkgSet.isEmpty() || n.packageName in includePkgSet || n.isRuleForceIncluded
                val excluded = n.packageName in excludePkgSet && !n.isRuleForceIncluded
                included && !excluded
            }
        }
    }
    val clearableKeys = remember(containerNotifications) {
        containerNotifications
            .filter { it.isClearable && !it.isMedia && !it.isOngoing }
            .map { it.key }
    }
    val clearableCount = clearableKeys.size
    val hasPackageFilter = includePkgSet.isNotEmpty() || excludePkgSet.isNotEmpty()
    val onClearWidgetNotifications: () -> Unit = {
        if (hasPackageFilter) {
            clearableKeys.forEach(onDismissNotification)
        } else {
            onClearAllClearable()
        }
    }
    val unseenContainerCount = containerNotifications.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = RoundedCornerShape(outerRadius)
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val maxVisibleCap = effectiveMaxVisibleCount.coerceIn(
        NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
        NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
    )
    val displayedNotifications = remember(containerNotifications, maxVisibleCap) {
        if (maxVisibleCap > 0 && containerNotifications.size > maxVisibleCap) {
            containerNotifications.take(maxVisibleCap)
        } else {
            containerNotifications
        }
    }
    val groupedSlots = remember(displayedNotifications, effectiveGroupByApp) {
        if (!effectiveGroupByApp) {
            displayedNotifications.map { NotificationDisplaySlot.Single(it) }
        } else {
            buildNotificationDisplaySlots(displayedNotifications)
        }
    }
    val truncatedCount = (containerNotifications.size - displayedNotifications.size).coerceAtLeast(0)

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, behavior.textScalePercent) {
        val factor = behavior.textScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ) / 100f
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }
    val contentPalette = remember(palette, effectiveHideOuterBackground, behavior.showWidgetBorders) {
        resolveSmartHubContentPalette(
            palette = palette,
            hideOuterBackground = true,
            showWidgetBorders = behavior.showWidgetBorders
        )
    }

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
        val regKey = "${item.id}:notifications"
        if (autoCollapseNotifications) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { autoCollapseNotifExpanded },
                collapse = { autoCollapseNotifExpanded = false }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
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
        onOpenNotification(notif)
    }
    LaunchedEffect(notifications, item.id) {
        NotificationUiRuntimeStore.pruneInactiveConversations(notifications.mapTo(HashSet()) { it.key })
        NotificationUiRuntimeStore.pruneInactiveAppGroups(item.id, notifications.mapTo(HashSet()) { it.packageName })
    }
    LaunchedEffect(isLauncherStarted, notificationsExpanded, hasNotificationAccess, groupedSlots) {
        if (isLauncherStarted && notificationsExpanded && hasNotificationAccess) {
            val visibleExpandedItems = buildList {
                groupedSlots.forEach { slot ->
                    when (slot) {
                        is NotificationDisplaySlot.Single -> add(slot.item)
                        is NotificationDisplaySlot.AppGroup -> {
                            if (NotificationUiRuntimeStore.isAppGroupExpanded(item.id, slot.packageName)) {
                                addAll(slot.items)
                            }
                        }
                    }
                }
            }
            if (visibleExpandedItems.isNotEmpty()) {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleExpandedItems)
            }
        }
    }

    val listState = rememberLazyListState()
    val listScope = rememberCoroutineScope()
    DisposableEffect(item.id, listState, behavior.onRegisterScrollController, behavior.onUnregisterScrollController) {
        behavior.onRegisterScrollController?.invoke(
            item.id,
            { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 },
            { listScope.launch { listState.animateScrollToItem(0) } }
        )
        onDispose {
            behavior.onUnregisterScrollController?.invoke(item.id)
        }
    }

    var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    val outerSizeModifier = modifier.fillMaxSize()
    val outerPadDpVal = if (isResizing) {
        9.dp
    } else {
        outerPaddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        ).dp
    }
    val highlightCollapsedNotifCard = hasNotificationAccess && unseenContainerCount > 0 && !notificationsExpanded
    val notifCardProvidesBlur = !effectiveHideOuterBackground && LocalWallpaperBlurRenderState.current.current != null

    val hubSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val hubSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val swipeEnabled = !isResizing &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)
    val listSwipeTracker = remember { BoundaryOverscrollTracker() }
    val listBoundarySwipe = rememberBoundaryOverscrollConnection(
        tracker = listSwipeTracker,
        enableDown = swipeEnabled,
        dragThresholdPx = hubSwipeDragThresholdPx,
        flingThresholdPx = hubSwipeFlingThresholdPx,
        isAtTop = {
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset == 0
        },
        isAtBottom = { !listState.canScrollForward },
        onSwipeDown = { latestSwipeDownHome?.invoke() },
        onSwipeUp = { latestSwipeUpHome?.invoke() }
    )

    BoxWithConstraints(modifier = outerSizeModifier) {
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalNotificationTextDensityApplied provides true,
            LocalParentHasWallpaperBlur provides notifCardProvidesBlur,
            LocalLauncherPalette provides contentPalette,
            LocalSmartHubBehavior provides effectiveBehavior
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .padding(outerPadDpVal)
                    .then(
                        when {
                            isResizing -> Modifier
                                .clip(outerShape)
                                .background(palette.dialogSurface)
                                .border(2.dp, palette.primary, outerShape)
                            effectiveHideOuterBackground -> Modifier
                            else -> Modifier.unifiedNotifContainerSurface(
                                palette = contentPalette,
                                shape = outerShape,
                                highlightUnseen = highlightCollapsedNotifCard
                            )
                        }
                    )
                    .padding(
                        horizontal = if (effectiveHideOuterBackground && !isResizing) 0.dp else 6.dp,
                        vertical = if (effectiveHideOuterBackground && !isResizing) 0.dp else 5.dp
                    )
            ) {
                if (effectiveShowHeader) {
                    NotificationsSectionHeader(
                        count = containerNotifications.size,
                        unseenCount = unseenContainerCount,
                        onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                        snoozedCount = behavior.snoozedCount,
                        clearableCount = clearableCount,
                        hasAccess = hasNotificationAccess,
                        expanded = notificationsExpanded,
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
                        embeddedInContainer = !effectiveHideOuterBackground
                    )
                }

                if (notificationsExpanded) {
                    if (effectiveShowHeader) {
                        Spacer(modifier = Modifier.height(maxOf(itemSpacingDp, 4.dp)))
                    }
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isResizing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(listState, swipeEnabled) {
                                awaitEachGesture {
                                    awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    listSwipeTracker.onTouchDown(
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
                        DragPayload.HomeNotificationsWidget(
                            itemId = cur.id,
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
    autoCollapse: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val drawerContext = LocalContext.current
    val drawerCardKey = sectionKey
    val effectiveAutoCollapse = autoCollapse && showHeader
    val isLauncherStarted = LocalIsLauncherStarted.current
    var autoCollapseExpanded by remember(drawerCardKey, effectiveAutoCollapse) { mutableStateOf(false) }
    LaunchedEffect(isLauncherStarted, effectiveAutoCollapse) {
        if (!isLauncherStarted && effectiveAutoCollapse) {
            autoCollapseExpanded = false
        }
    }
    DisposableEffect(hubId, drawerCardKey, effectiveAutoCollapse) {
        val regKey = "$hubId:$drawerCardKey"
        if (effectiveAutoCollapse) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { autoCollapseExpanded },
                collapse = { autoCollapseExpanded = false }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
    }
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
    val sectionShape = RoundedCornerShape(cardCornerRadius)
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
                        state = smartHub.launcherState,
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
