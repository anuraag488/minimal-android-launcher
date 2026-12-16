package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurBackdrop
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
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
    val behavior = LocalNotificationCardBehavior.current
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

    val barPosHolder = remember(item.id) { NotificationBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .onGloballyPositioned { coords ->
                        barPosHolder.coords = coords
                        barPosHolder.rootPos = coords.positionInRoot()
                    }
                    .pointerInput(item.id) {
                        var lastRootPos = Offset.Zero
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                val cur = latestItem
                                val startRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (barPosHolder.rootPos + localOffset)
                                lastRootPos = startRoot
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
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                latestDragDelta(rootDelta)
                            },
                            onDragEnd = { latestEndDrag() },
                            onDragCancel = { latestCancelDrag() }
                        )
                    }
            )
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
            WidgetResizeFloatingDoneChip(
                spanLabel = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                onFinish = onFinishResize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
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
    val behavior = LocalNotificationCardBehavior.current
    val quickHub = LocalNotificationCardQuickHubBridge.current
    val cardContext = LocalContext.current

    val effectiveShowCardHeader = item.showCardHeaderOverride ?: behavior.showCardHeader
    val effectiveHideOuterBackground = item.hideCardBackgroundOverride ?: behavior.hideCardBackground
    val effectiveIncludePackages = item.notificationIncludePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = item.notificationExcludePackagesOverride ?: behavior.excludePackages
    val effectiveGroupByApp = item.groupNotificationsOverride ?: behavior.groupNotificationsByApp
    val effectiveMaxVisibleCount = item.maxVisibleCountOverride ?: behavior.maxVisibleCount
    val effectiveBehavior = remember(
        behavior,
        effectiveShowCardHeader,
        effectiveHideOuterBackground,
        effectiveIncludePackages,
        effectiveExcludePackages,
        effectiveGroupByApp,
        effectiveMaxVisibleCount
    ) {
        behavior.copy(
            showNotifications = true,
            showCardHeader = effectiveShowCardHeader,
            hideCardBackground = effectiveHideOuterBackground,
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
    val clearableCount = remember(containerNotifications) {
        containerNotifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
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

    val autoCollapseNotifications = behavior.autoCollapseWhenEmpty && effectiveShowCardHeader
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
    val barPosHolder = remember(item.id) { NotificationBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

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
    val notifCardProvidesBlur = !effectiveHideOuterBackground && LocalWallpaperBlurBackdrop.current != null

    val hubSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val hubSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val swipeEnabled = !isResizing &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)
    val listSwipeTracker = remember { NotifHubBoundarySwipeTracker() }
    val listBoundarySwipe = rememberNotifHubBoundarySwipeConnection(
        tracker = listSwipeTracker,
        enabled = swipeEnabled,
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
            LocalNotificationCardBehavior provides effectiveBehavior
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
                if (effectiveShowCardHeader) {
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
                        onClearAll = onClearAllClearable,
                        onLongPress = onLongPressCard,
                        embeddedInContainer = !effectiveHideOuterBackground
                    )
                }

                if (notificationsExpanded) {
                    if (effectiveShowCardHeader) {
                        Spacer(modifier = Modifier.height(maxOf(itemSpacingDp, 4.dp)))
                    }
                    LazyColumn(
                        state = listState,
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
                        item(key = "standalone_notif_body") {
                            NotificationSectionColumnContent(
                                cardId = item.id,
                                hasNotificationAccess = hasNotificationAccess,
                                hasTopSections = false,
                                containerNotifications = containerNotifications,
                                hiddenOngoingCount = hiddenOngoingCount,
                                groupedSlots = groupedSlots,
                                truncatedCount = truncatedCount,
                                behavior = effectiveBehavior,
                                quickHub = quickHub,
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
                                embeddedInContainer = !effectiveHideOuterBackground
                            )
                        }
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .onGloballyPositioned { coords ->
                        barPosHolder.coords = coords
                        barPosHolder.rootPos = coords.positionInRoot()
                    }
                    .pointerInput(item.id) {
                        var lastRootPos = Offset.Zero
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                val cur = latestItem
                                val startRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (barPosHolder.rootPos + localOffset)
                                lastRootPos = startRoot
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
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                latestDragDelta(rootDelta)
                            },
                            onDragEnd = { latestEndDrag() },
                            onDragCancel = { latestCancelDrag() }
                        )
                    }
            )
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
            WidgetResizeFloatingDoneChip(
                spanLabel = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                onFinish = onFinishResize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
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
    hubCardId: String,
    quickHub: NotificationCardQuickHubBridge,
    heightDp: Int,
    cardCornerRadius: Dp,
    isResizingHub: Boolean,
    onLongPressSection: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val bridge = LocalAppDrawerWidgetHostBridge.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val state = quickHub.launcherState
    val widgetId = "hub_drawer_$hubCardId"

    DisposableEffect(widgetId) {
        onDispose {
            bridge?.onWidgetSearchFocusChange?.invoke(widgetId, false)
            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
            bridge?.onUnregisterWidgetScrollController?.invoke(widgetId)
            bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(widgetId)
        }
    }

    var fallbackSearchQuery by remember(widgetId) { mutableStateOf("") }
    var fallbackAzLetter by remember(widgetId) { mutableStateOf<String?>(null) }
    var fallbackFilterMode by remember(widgetId) { mutableStateOf(DrawerFilterMode.ALL) }
    val widgetSearchQuery = bridge?.getWidgetSearchQuery?.invoke(widgetId) ?: fallbackSearchQuery
    val widgetAzLetter = bridge?.getWidgetAzLetter?.invoke(widgetId) ?: fallbackAzLetter
    val widgetFilterMode = bridge?.getWidgetFilterMode?.invoke(widgetId) ?: fallbackFilterMode
    val setWidgetSearchQuery: (String) -> Unit = { q ->
        if (bridge != null) bridge.onWidgetSearchQueryChange(widgetId, q) else fallbackSearchQuery = q
    }
    val setWidgetAzLetter: (String?) -> Unit = { letter ->
        if (bridge != null) bridge.onWidgetAzLetterChange(widgetId, letter) else fallbackAzLetter = letter
    }
    val selectWidgetFilterMode: (DrawerFilterMode) -> Unit = { mode ->
        if (bridge != null) bridge.onWidgetSelectFilterMode(widgetId, mode) else fallbackFilterMode = mode
    }

    var widgetAppShortcuts by remember(widgetId) { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var widgetContacts by remember(widgetId) { mutableStateOf<List<ContactInfo>>(emptyList()) }
    val hasContactsPermission = bridge?.hasContactsPermission ?: false
    val refreshKey = bridge?.refreshKey ?: 0

    LaunchedEffect(
        widgetSearchQuery,
        state.settings.iconShape,
        state.settings.reshapeLegacyIcons,
        state.settings.normalizeIconSizes,
        refreshKey
    ) {
        val q = widgetSearchQuery.trim()
        if (q.isEmpty()) {
            widgetAppShortcuts = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        widgetAppShortcuts = AppRepository.searchAppShortcuts(
            context = context,
            query = q,
            iconShape = state.settings.iconShape,
            reshapeLegacyIcons = state.settings.reshapeLegacyIcons,
            normalizeIconSizes = state.settings.normalizeIconSizes
        )
    }

    LaunchedEffect(widgetSearchQuery, hasContactsPermission, state.settings.iconShape, refreshKey) {
        val q = widgetSearchQuery.trim()
        if (q.isEmpty() || !hasContactsPermission) {
            widgetContacts = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        widgetContacts = ContactsRepository.searchContacts(
            context = context,
            query = q,
            iconShape = state.settings.iconShape
        )
    }

    val safeHeightDp = heightDp.coerceIn(
        NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
        NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
    ).dp
    val sectionShape = RoundedCornerShape(cardCornerRadius)
    val canRegisterBounds = bridge != null && !bridge.isFullDrawerOpen && !isResizingHub
    val sectionProvidesBlur = LocalParentHasWallpaperBlur.current || LocalWallpaperBlurBackdrop.current != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(safeHeightDp)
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
        CompositionLocalProvider(LocalParentHasWallpaperBlur provides sectionProvidesBlur) {
            AppDrawerOverlay(
                state = state,
                allApps = quickHub.allApps,
                appsByKey = quickHub.appsByKey,
                shortcutIcons = quickHub.shortcutIcons,
                cachedContactPhotos = quickHub.cachedContactPhotos,
                appShortcutSearchResults = widgetAppShortcuts,
                contactSearchResults = widgetContacts,
                hasContactsPermission = hasContactsPermission,
                notifications = quickHub.notifications,
                searchQuery = widgetSearchQuery,
                selectedAzLetter = widgetAzLetter,
                filterMode = widgetFilterMode,
                onSelectFilterMode = selectWidgetFilterMode,
                onSelectSortMode = { mode -> bridge?.onSelectSortMode?.invoke(mode) },
                autoFocusSearch = false,
                refreshKey = refreshKey,
                isDraggingOverHome = bridge?.getIsDraggingOverHome?.invoke() == true,
                isDraggingDrawerAppInDrawer = bridge != null && !bridge.isFullDrawerOpen && bridge.getIsDraggingDrawerAppInDrawer(),
                draggedAppKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedAppKey() else null,
                draggedShortcutId = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedShortcutId() else null,
                draggedContactLookupKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedContactLookupKey() else null,
                hoverTarget = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getHoverTarget() else null,
                onSearchAutoFocusConsumed = {},
                onRegisterDrawerBounds = { key, rect ->
                    if (canRegisterBounds) bridge?.onRegisterDrawerBounds?.invoke(key, rect)
                },
                onUnregisterDrawerBounds = { key ->
                    if (canRegisterBounds) bridge?.onUnregisterDrawerBounds?.invoke(key)
                },
                onRegisterDrawerTopY = { topY ->
                    if (canRegisterBounds) bridge?.onRegisterDrawerTopY?.invoke(topY)
                },
                onSearchQueryChange = { q ->
                    setWidgetSearchQuery(q)
                    if (q.isNotBlank()) setWidgetAzLetter(null)
                },
                onSelectAzLetter = { setWidgetAzLetter(it) },
                onClose = {
                    setWidgetSearchQuery("")
                    setWidgetAzLetter(null)
                },
                onCreateDrawerFolder = { bridge?.onCreateDrawerFolder?.invoke() },
                onReorderPinnedItems = { bridge?.onReorderPinnedItems?.invoke() },
                onAddDrawerShortcut = { bridge?.onAddDrawerShortcut?.invoke() },
                onAddDrawerContact = { bridge?.onAddDrawerContact?.invoke() },
                onCreateContact = { bridge?.onCreateContact?.invoke() },
                onOpenSettings = { bridge?.onOpenSettings?.invoke() },
                onBackupLayout = { bridge?.onBackupLayout?.invoke() },
                onRestoreLayout = { bridge?.onRestoreLayout?.invoke() },
                onRequestContactsPermission = { bridge?.onRequestContactsPermission?.invoke() },
                onLaunchApp = { app ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        if (bridge != null) bridge.onLaunchApp(app, wasSearch)
                        else quickHub.onLaunchApp(app)
                    }
                },
                onLaunchPinnedShortcut = { sc ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        bridge?.onLaunchPinnedShortcut?.invoke(sc, wasSearch)
                            ?: quickHub.onLaunchShortcut(sc)
                    }
                },
                onLaunchAvailableShortcut = { scItem ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        bridge?.onLaunchAvailableShortcut?.invoke(scItem, wasSearch)
                    }
                },
                onPinAvailableShortcut = { scItem ->
                    bridge?.onPinAvailableShortcut?.invoke(scItem)
                },
                onOpenContact = { contact ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        bridge?.onOpenContact?.invoke(contact, wasSearch)
                            ?: quickHub.onOpenContact(contact)
                    }
                },
                onDialContact = { contact ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        bridge?.onDialContact?.invoke(contact, wasSearch)
                    }
                },
                onMessageContact = { contact ->
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    setWidgetSearchQuery("")
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    if (!isResizingHub) {
                        bridge?.onMessageContact?.invoke(contact, wasSearch)
                    }
                },
                onLongPressContact = { contact ->
                    bridge?.onLongPressContact?.invoke(contact)
                },
                onFolderClick = { folder ->
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    val wasSearch = widgetSearchQuery.isNotBlank()
                    if (!isResizingHub) {
                        if (bridge != null) bridge.onFolderClick(folder, wasSearch)
                        else quickHub.onOpenFolder(folder, null)
                    }
                },
                onLongPressRecentSearchItem = { recentItem, rect ->
                    bridge?.onLongPressRecentSearchItem?.invoke(recentItem, rect)
                },
                onClearRecentSearches = {
                    bridge?.onClearRecentSearches?.invoke()
                },
                onStartDrag = { payload, startPos ->
                    if (!isResizingHub) bridge?.onStartDrag?.invoke(payload, startPos)
                },
                onDragDelta = { delta ->
                    if (!isResizingHub) bridge?.onDragDelta?.invoke(delta)
                },
                onEndDrag = { wasShort ->
                    if (!isResizingHub) bridge?.onEndDrag?.invoke(wasShort)
                },
                onCancelDrag = {
                    bridge?.onCancelDrag?.invoke()
                },
                isEmbeddedWidget = true,
                onEmbeddedWidgetOptionsClick = if (!state.settings.lockLayoutEditing && !isResizingHub) {
                    {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressSection()
                    }
                } else {
                    null
                },
                onEmbeddedSwipeDownAtTop = null,
                onEmbeddedSwipeUpAtBottom = null,
                onSearchFocusChange = { focused ->
                    bridge?.onWidgetSearchFocusChange?.invoke(widgetId, focused)
                },
                onExternalAzPadOverlayChange = { overlayState ->
                    if (!isResizingHub) {
                        bridge?.onUpdateWidgetAzPadOverlay?.invoke(overlayState)
                    } else {
                        bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
                    }
                },
                onRegisterScrollController = { isScrolled, scrollToTop ->
                    bridge?.onRegisterWidgetScrollController?.invoke(widgetId, isScrolled, scrollToTop)
                },
                onUnregisterScrollController = {
                    bridge?.onUnregisterWidgetScrollController?.invoke(widgetId)
                },
                onRegisterSearchOverlayCloser = { isOpen, close ->
                    bridge?.onRegisterWidgetSearchOverlayCloser?.invoke(widgetId, isOpen, close)
                },
                onUnregisterSearchOverlayCloser = {
                    bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(widgetId)
                }
            )
        }
    }
}
