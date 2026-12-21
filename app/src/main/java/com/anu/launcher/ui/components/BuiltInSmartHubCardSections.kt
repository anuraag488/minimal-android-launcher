package com.anu.launcher.ui.components

import androidx.compose.foundation.layout.size
import com.anu.launcher.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.HomeItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.appwidget.AppWidgetManager
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LauncherPalette
import kotlinx.coroutines.CoroutineScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity

@Composable
internal fun ColumnScope.SmartHubPinnedTopSectionsBlock(
    item: HomeItem.SmartHub,
    pinnedTopBlockTokens: List<String>,
    hasLazyListItems: Boolean,
    containerSpacingDp: Dp,
    itemSpacingDp: Dp,
    floatingBottomPad: Dp,
    innerRadius: Dp,
    notifCardShape: RoundedCornerShape,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    highlightCollapsedNotifCard: Boolean,
    notifCardProvidesBlur: Boolean,
    hubPalette: LauncherPalette,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    visibleQuickContainersById: Map<String, SmartHubItemContainer>,
    resolvedQuickContainerItems: Map<String, List<SmartHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    smartHub: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    showHeaderRow: Boolean,
    effectiveExpanded: Boolean,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    unseenContainerCount: Int,
    clearableCount: Int,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: SmartHubBehaviorConfig,
    effectiveBehavior: SmartHubBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    isResizing: Boolean,
    isEditingSmartHubCanvas: Boolean,
    hubGesturesEnabled: Boolean,
    pinnedNotifMaxHeightDp: Dp,
    pinnedNotifListState: LazyListState,
    pinnedNotifTracker: BoundaryOverscrollTracker,
    pinnedNotifBoundarySwipe: NestedScrollConnection,
    otherPinnedHeightsPx: MutableMap<String, Int>,
    computeHeaderStickyOffsetPx: () -> Int,
    onPinnedBlockHeightChange: (Int) -> Unit,
    onNotifHeaderHeightChange: (Int) -> Unit,
    onToggleNotificationsExpanded: () -> Unit,
    onClearContainerNotifications: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    @Composable
    fun RenderPinnedNonNotifToken(pinnedTok: String) {
        when {
            pinnedTok == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { sz ->
                            if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                otherPinnedHeightsPx[pinnedTok] = sz.height
                            }
                        }
                ) {
                    WeatherCalendarCombinedCard(
                        showWeather = showWeather,
                        weatherState = weatherState,
                        showCalendar = showCalendar,
                        hasCalendarPermission = hasCalendarPermission,
                        upcomingEvents = upcomingEvents,
                        onRefreshWeather = onRefreshWeather,
                        onConfigureWeather = onConfigureWeather,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenWeatherDetails = onOpenWeatherDetails,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenCalendarEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        cardCornerRadius = innerRadius,
                        onLongPress = { onLongPressSection(SmartHubSectionKeys.WEATHER_CALENDAR) }
                    )
                }
            }
            else -> {
                SmartHubSectionKeys.containerIdFrom(pinnedTok)?.let { cid ->
                visibleQuickContainersById[cid]?.let { container ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                    otherPinnedHeightsPx[pinnedTok] = sz.height
                                }
                            }
                    ) {
                        SmartHubContainerCard(
                            container = container,
                            bridge = smartHub,
                            cardCornerRadius = innerRadius,
                            cardId = item.id,
                            onLongPressCard = { onLongPressSection(SmartHubSectionKeys.forContainer(container.id)) },
                            preResolvedItems = resolvedQuickContainerItems[container.id]
                        )
                    }
                }
                }
                SmartHubSectionKeys.widgetIdFrom(pinnedTok)?.let { wid ->
                activeHubWidgetsById[wid]?.let { hubWidget ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                    otherPinnedHeightsPx[pinnedTok] = sz.height
                                }
                            }
                    ) {
                            SmartHubCanvasSectionItem(
                                hubWidget = hubWidget,
                                cardId = item.id,
                                smartHub = smartHub,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                cardCornerRadius = innerRadius,
                                onLongPressSection = onLongPressSection
                            )
                    }
                }
                }
            }
        }
    }

        val pinnedColumnModifier = if (!hasLazyListItems) {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        } else {
            Modifier.fillMaxWidth()
        }
        Column(
            modifier = pinnedColumnModifier
                .zIndex(4f)
                .offset { IntOffset(0, computeHeaderStickyOffsetPx()) }
                .onSizeChanged { sz ->
                    onPinnedBlockHeightChange(sz.height)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            pinnedTopBlockTokens.forEachIndexed { pinnedIdx, pinnedTok ->
                if (pinnedIdx > 0) {
                    Spacer(modifier = Modifier.height(containerSpacingDp))
                }
                if (pinnedTok == SmartHubSectionKeys.NOTIFICATIONS) {
                    val unifiedPinnedNotifCardMod = if (!hasLazyListItems && effectiveExpanded) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = true)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(
                        modifier = unifiedPinnedNotifCardMod
                            .unifiedNotifContainerSurface(
                                palette = hubPalette,
                                shape = notifCardShape,
                                highlightUnseen = highlightCollapsedNotifCard
                            )
                            .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
                    ) {
                        CompositionLocalProvider(
                            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
                        ) {
                            if (showHeaderRow) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { sz ->
                                            onNotifHeaderHeightChange(sz.height)
                                        }
                                ) {
                                    NotificationsSectionHeader(
                                        count = containerNotifications.size,
                                        unseenCount = unseenContainerCount,
                                        onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                                        snoozedCount = behavior.snoozedCount,
                                        clearableCount = clearableCount,
                                        hasAccess = hasNotificationAccess,
                                        expanded = effectiveExpanded,
                                        onToggleExpanded = onToggleNotificationsExpanded,
                                        cardCornerRadius = innerRadius,
                                        badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                                        onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                                        onOpenHistory = behavior.onOpenNotificationHistory,
                                        onOpenRules = behavior.onOpenNotificationRules,
                                        onOpenSettings = behavior.onOpenSettings,
                                        onClearAll = onClearContainerNotifications,
                                        onLongPress = { onLongPressSection(SmartHubSectionKeys.NOTIFICATIONS) },
                                        embeddedInContainer = true
                                    )
                                }
                            }
                            if (effectiveExpanded) {
                                if (showHeaderRow) {
                                    Spacer(modifier = Modifier.height(notifContainerGapDp))
                                }
                                val pinnedNotifModifier = if (!hasLazyListItems) {
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = true)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = pinnedNotifMaxHeightDp)
                                }
                                LazyColumn(
                                    state = pinnedNotifListState,
                                    userScrollEnabled = !isResizing && !isEditingSmartHubCanvas,
                                    modifier = pinnedNotifModifier
                                        .pointerInput(pinnedNotifListState, hubGesturesEnabled, hasLazyListItems) {
                                            awaitEachGesture {
                                                awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = PointerEventPass.Initial
                                                )
                                                pinnedNotifTracker.onTouchDown(
                                                    isRestingAtTop = pinnedNotifListState.firstVisibleItemIndex == 0 &&
                                                        pinnedNotifListState.firstVisibleItemScrollOffset == 0 &&
                                                        !pinnedNotifListState.isScrollInProgress,
                                                    isRestingAtBottom = !hasLazyListItems &&
                                                        !pinnedNotifListState.canScrollForward &&
                                                        !pinnedNotifListState.isScrollInProgress
                                                )
                                            }
                                        }
                                        .nestedScroll(pinnedNotifBoundarySwipe),
                                    verticalArrangement = Arrangement.spacedBy(itemSpacingDp),
                                    contentPadding = PaddingValues(bottom = if (!hasLazyListItems) floatingBottomPad else 0.dp)
                                ) {
                                    notificationSectionItems(
                                        cardId = item.id,
                                        hasNotificationAccess = hasNotificationAccess,
                                        hasTopSections = hasTopSections,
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
                                        onSelectMenuNotification = onSelectMenuNotification,
                                        onLongPressCard = { onLongPressSection(SmartHubSectionKeys.NOTIFICATIONS) },
                                        embeddedInContainer = true,
                                        groupScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                            { slotKey ->
                                                lazyItemScrolledPastPx(pinnedNotifListState, slotKey)
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    RenderPinnedNonNotifToken(pinnedTok)
                }
            }
        }
        if (hasLazyListItems) {
            Spacer(modifier = Modifier.height(containerSpacingDp))
        }
}

@Composable
internal fun ColumnScope.SmartHubScrollableSectionsColumn(
    item: HomeItem.SmartHub,
    scrollableSectionTokens: List<String>,
    pinnedTopBlockTokens: List<String>,
    visibleQuickContainersById: Map<String, SmartHubItemContainer>,
    resolvedQuickContainerItems: Map<String, List<SmartHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    smartHub: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifListState: LazyListState,
    notifListScope: CoroutineScope,
    hubPalette: LauncherPalette,
    baseDensity: Density,
    cardInnerHeightPx: Int,
    effectiveViewportDp: Dp,
    availableInViewportDp: Dp,
    smartHubAppDrawerHeightDp: Int,
    containerSpacingDp: Dp,
    itemSpacingDp: Dp,
    floatingBottomPad: Dp,
    innerRadius: Dp,
    notifCardShape: RoundedCornerShape,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    notifPadVPx: Int,
    highlightCollapsedNotifCard: Boolean,
    notifCardProvidesBlur: Boolean,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    showHeaderRow: Boolean,
    notificationsExpanded: Boolean,
    effectiveExpanded: Boolean,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    unseenContainerCount: Int,
    clearableCount: Int,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: SmartHubBehaviorConfig,
    effectiveBehavior: SmartHubBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    isEditingSmartHubCanvas: Boolean,
    hubGesturesEnabled: Boolean,
    hubSwipeDragThresholdPx: Float,
    hubSwipeFlingThresholdPx: Float,
    computeHeaderStickyOffsetPx: () -> Int,
    pageScrollOffsetFromCardTopPx: () -> Float,
    onSwipeUpHome: (() -> Unit)?,
    onSwipeDownHome: (() -> Unit)?,
    onToggleNotificationsExpanded: () -> Unit,
    onClearContainerNotifications: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val latestPageScrollOffsetFromCardTopPx by rememberUpdatedState(pageScrollOffsetFromCardTopPx)
    val latestSwipeUpHome by rememberUpdatedState(onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(onSwipeDownHome)
    val listModifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    val notifListTracker = remember { BoundaryOverscrollTracker() }
    val notifListBoundarySwipe = rememberBoundaryOverscrollConnection(
        tracker = notifListTracker,
        enableDown = hubGesturesEnabled,
        dragThresholdPx = hubSwipeDragThresholdPx,
        flingThresholdPx = hubSwipeFlingThresholdPx,
        isAtTop = {
            notifListState.firstVisibleItemIndex == 0 &&
                notifListState.firstVisibleItemScrollOffset == 0
        },
        isAtBottom = { !notifListState.canScrollForward },
        onSwipeDown = { latestSwipeDownHome?.invoke() },
        onSwipeUp = { latestSwipeUpHome?.invoke() }
    )

    val pageStickyIntoNotifListPx: () -> Float = {
        if (!isOnScrollableHomePage || isResizing) {
            0f
        } else if (pinnedTopBlockTokens.isNotEmpty()) {
            computeHeaderStickyOffsetPx().toFloat()
        } else {
            latestPageScrollOffsetFromCardTopPx().coerceAtLeast(0f)
        }
    }

    val scrollableHeaderSpecs = remember(
        scrollableSectionTokens,
        visibleQuickContainersById,
        activeHubWidgetsById,
        resolvedQuickContainerItems,
        showHeaderRow,
        hasNotificationAccess,
        containerNotifications.size,
        unseenContainerCount
    ) {
        buildList {
            var idx = 0
            scrollableSectionTokens.forEach { tok ->
                when {
                    tok == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                        idx++
                    }
                    tok == SmartHubSectionKeys.APP_DRAWER -> {
                        add(
                            SmartHubScrolledCollapsedHeader(
                                lazyIndex = idx,
                                sectionToken = tok,
                                title = "App Drawer",
                                iconRes = R.drawable.ic_apps,
                                iconSizeDp = 13,
                                useSecondarySmallStyle = true
                            )
                        )
                        idx++
                    }
                    tok == SmartHubSectionKeys.NOTIFICATIONS -> {
                        if (showHeaderRow) {
                            val title = if (hasNotificationAccess && containerNotifications.isNotEmpty()) {
                                "Notifications (${containerNotifications.size})"
                            } else {
                                "Notifications"
                            }
                            add(
                                SmartHubScrolledCollapsedHeader(
                                    lazyIndex = idx,
                                    sectionToken = tok,
                                    title = title,
                                    iconRes = R.drawable.ic_notifications,
                                    iconSizeDp = 15,
                                    unseenCount = if (hasNotificationAccess) unseenContainerCount else 0
                                )
                            )
                        }
                        idx++
                    }
                    else -> {
                        SmartHubSectionKeys.containerIdFrom(tok)?.let { cid ->
                            visibleQuickContainersById[cid]?.let { container ->
                                if (container.showHeader) {
                                    val count = resolvedQuickContainerItems[container.id]?.size ?: 0
                                    add(
                                        SmartHubScrolledCollapsedHeader(
                                            lazyIndex = idx,
                                            sectionToken = SmartHubSectionKeys.forContainer(container.id),
                                            title = "${container.title} ($count)",
                                            iconRes = null
                                        )
                                    )
                                }
                                idx++
                            }
                        }
                        SmartHubSectionKeys.widgetIdFrom(tok)?.let { wid ->
                            activeHubWidgetsById[wid]?.let { hubWidget ->
                                if (hubWidget.showHeader) {
                                    val totalCount = hubWidget.slots.size + hubWidget.canvasIcons.size
                                    add(
                                        SmartHubScrolledCollapsedHeader(
                                            lazyIndex = idx,
                                            sectionToken = SmartHubSectionKeys.forWidget(hubWidget.id),
                                            title = if (totalCount > 0) "${hubWidget.title} ($totalCount)" else hubWidget.title,
                                            iconRes = R.drawable.ic_apps,
                                            iconSizeDp = 14
                                        )
                                    )
                                }
                                idx++
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDensity = LocalDensity.current
    val collapsedRowHeightDp = with(activeDensity) { maxOf(32.dp, 26.sp.toDp()) }
    val trayMaxHeightDp = (effectiveViewportDp * 0.36f).coerceIn(92.dp, 196.dp)
    val collapsedRowHeightPx = with(activeDensity) { collapsedRowHeightDp.toPx() }
    val trayItemGapPx = with(activeDensity) { containerSpacingDp.toPx() }
    val trayBottomGapPx = trayItemGapPx.roundToInt()
    val trayMaxHeightPx = with(activeDensity) { trayMaxHeightDp.toPx() }.roundToInt()
    val stickyHandoffBandPx = (collapsedRowHeightPx + with(activeDensity) { 4.dp.toPx() }).roundToInt()
    val triggerSlopPx = with(activeDensity) { 4.dp.toPx() }.roundToInt()
    var measuredTrayHeightPx by remember(item.id) { mutableIntStateOf(0) }

    fun computeTrayHeightPx(count: Int): Int {
        if (count <= 0) return 0
        val raw = count * collapsedRowHeightPx + (count - 1) * trayItemGapPx
        return raw.roundToInt().coerceAtMost(trayMaxHeightPx)
    }

    fun computeTrayWithGapPx(count: Int): Int =
        if (count <= 0) 0 else computeTrayHeightPx(count) + trayBottomGapPx

    val scrolledCollapsedHeaders by remember(
        behavior.pinCollapsedScrolledHeaders,
        behavior.stickyContainerHeaders,
        scrollableHeaderSpecs,
        notifListState,
        isOnScrollableHomePage,
        isResizing,
        collapsedRowHeightPx,
        trayItemGapPx,
        trayBottomGapPx,
        trayMaxHeightPx,
        stickyHandoffBandPx,
        triggerSlopPx
    ) {
        derivedStateOf {
            if (!behavior.pinCollapsedScrolledHeaders || isResizing || scrollableHeaderSpecs.isEmpty()) {
                emptyList()
            } else {
                val firstIdx = notifListState.firstVisibleItemIndex
                val firstOffset = notifListState.firstVisibleItemScrollOffset
                val pageStickyPx = if (isOnScrollableHomePage) {
                    pageStickyIntoNotifListPx().roundToInt()
                } else {
                    0
                }
                if (firstIdx == 0 && firstOffset <= triggerSlopPx && pageStickyPx <= triggerSlopPx) {
                    emptyList()
                } else {
                    val visibleItems = notifListState.layoutInfo.visibleItemsInfo
                    var pinnedCount = 0
                    var result: MutableList<SmartHubScrolledCollapsedHeader>? = null
                    for (i in scrollableHeaderSpecs.indices) {
                        val spec = scrollableHeaderSpecs[i]
                        val handoffY = pageStickyPx + computeTrayWithGapPx(pinnedCount)
                        val isScrolledPast = if (spec.lazyIndex < firstIdx) {
                            true
                        } else {
                            var visItem: androidx.compose.foundation.lazy.LazyListItemInfo? = null
                            for (v in visibleItems.indices) {
                                val candidate = visibleItems[v]
                                if (candidate.index == spec.lazyIndex) {
                                    visItem = candidate
                                    break
                                } else if (candidate.index > spec.lazyIndex) {
                                    break
                                }
                            }
                            if (visItem == null) {
                                false
                            } else if (behavior.stickyContainerHeaders) {
                                visItem.offset <= handoffY - triggerSlopPx &&
                                    (visItem.offset + visItem.size) <= handoffY + stickyHandoffBandPx
                            } else {
                                visItem.offset <= handoffY - triggerSlopPx
                            }
                        }
                        if (isScrolledPast) {
                            if (result == null) {
                                result = ArrayList(scrollableHeaderSpecs.size)
                            }
                            result.add(spec)
                            pinnedCount++
                        }
                    }
                    result ?: emptyList()
                }
            }
        }
    }

    LaunchedEffect(scrolledCollapsedHeaders.isEmpty()) {
        if (scrolledCollapsedHeaders.isEmpty() && measuredTrayHeightPx != 0) {
            measuredTrayHeightPx = 0
        }
    }

    fun effectiveTrayHeightPx(count: Int): Int {
        if (count <= 0) return 0
        return if (count == scrolledCollapsedHeaders.size && measuredTrayHeightPx > 0) {
            measuredTrayHeightPx
        } else {
            computeTrayHeightPx(count)
        }
    }

    fun effectiveTrayWithGapPx(count: Int): Int =
        if (count <= 0) 0 else effectiveTrayHeightPx(count) + trayBottomGapPx

    val computeCollapsedTrayStickyOffsetPx: () -> Int = {
        if (!isOnScrollableHomePage || isResizing) {
            0
        } else if (pinnedTopBlockTokens.isNotEmpty()) {
            computeHeaderStickyOffsetPx()
        } else {
            val scrolledPast = latestPageScrollOffsetFromCardTopPx()
            if (scrolledPast <= 0f) {
                0
            } else {
                val trayH = effectiveTrayHeightPx(scrolledCollapsedHeaders.size)
                val maxTravel = (cardInnerHeightPx - trayH).coerceAtLeast(0)
                scrolledPast.roundToInt().coerceIn(0, maxTravel)
            }
        }
    }

    fun stickyTopInsetForIndex(targetLazyIndex: Int): Float {
        val baseSticky = pageStickyIntoNotifListPx()
        if (!behavior.pinCollapsedScrolledHeaders || isResizing) return baseSticky
        val headers = scrolledCollapsedHeaders
        if (headers.isEmpty()) return baseSticky
        var pinnedAbove = 0
        for (i in headers.indices) {
            if (headers[i].lazyIndex < targetLazyIndex) {
                pinnedAbove++
            } else {
                break
            }
        }
        return baseSticky + effectiveTrayWithGapPx(pinnedAbove).toFloat()
    }

    Box(modifier = listModifier) {
        LazyColumn(
            state = notifListState,
            userScrollEnabled = !isResizing && !isEditingSmartHubCanvas,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val trayCount = scrolledCollapsedHeaders.size
                    val clipTop = if (trayCount > 0) {
                        computeCollapsedTrayStickyOffsetPx().toFloat() + effectiveTrayWithGapPx(trayCount).toFloat()
                    } else {
                        computeHeaderStickyOffsetPx().toFloat()
                    }
                    if (clipTop > 0.5f) {
                        clip = true
                        shape = DynamicClippedRoundedRectShape(
                            topPx = clipTop,
                            bottomPx = size.height,
                            cornerRadiusPx = 0f
                        )
                    } else {
                        clip = false
                    }
                }
                .pointerInput(notifListState, hubGesturesEnabled) {
                    awaitEachGesture {
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        notifListTracker.onTouchDown(
                            isRestingAtTop = notifListState.firstVisibleItemIndex == 0 &&
                                notifListState.firstVisibleItemScrollOffset == 0 &&
                                !notifListState.isScrollInProgress,
                            isRestingAtBottom = !notifListState.canScrollForward &&
                                !notifListState.isScrollInProgress
                        )
                    }
                }
                .nestedScroll(notifListBoundarySwipe),
            verticalArrangement = Arrangement.spacedBy(containerSpacingDp),
            contentPadding = PaddingValues(bottom = floatingBottomPad)
        ) {
            var lazyItemIdx = 0
            scrollableSectionTokens.forEach { token ->
                when {
                    token == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                        lazyItemIdx++
                        item(key = "weather_calendar_combined") {
                            WeatherCalendarCombinedCard(
                                showWeather = showWeather,
                                weatherState = weatherState,
                                showCalendar = showCalendar,
                                hasCalendarPermission = hasCalendarPermission,
                                upcomingEvents = upcomingEvents,
                                onRefreshWeather = onRefreshWeather,
                                onConfigureWeather = onConfigureWeather,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onOpenWeatherDetails = onOpenWeatherDetails,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onOpenCalendarEvent = onOpenCalendarEvent,
                                onOpenCalendarApp = onOpenCalendarApp,
                                cardCornerRadius = innerRadius,
                                onLongPress = { onLongPressSection(SmartHubSectionKeys.WEATHER_CALENDAR) }
                            )
                        }
                    }

                    token == SmartHubSectionKeys.APP_DRAWER -> {
                        lazyItemIdx++
                        item(key = "smart_hub_builtin_app_drawer") {
                            val soleDrawerMaxH = if (scrollableSectionTokens.size == 1 && pinnedTopBlockTokens.isEmpty()) {
                                (availableInViewportDp - floatingBottomPad).coerceAtLeast(132.dp)
                            } else {
                                Dp.Unspecified
                            }
                            SmartHubEmbeddedAppDrawerSection(
                                hubId = item.id,
                                smartHub = smartHub,
                                heightDp = smartHubAppDrawerHeightDp,
                                cardCornerRadius = innerRadius,
                                isResizingHub = isResizing,
                                onLongPressSection = { onLongPressSection(SmartHubSectionKeys.APP_DRAWER) },
                                maxAvailableHeightDp = soleDrawerMaxH
                            )
                        }
                    }

                    token == SmartHubSectionKeys.NOTIFICATIONS -> {
                        val notifLazyIndex = lazyItemIdx++
                        item(key = "notifications_container_card") {
                            SmartHubScrollableNotificationsCard(
                                item = item,
                                notifListState = notifListState,
                                pageStickyIntoNotifListPx = { stickyTopInsetForIndex(notifLazyIndex) },
                                notifCardShape = notifCardShape,
                                highlightCollapsedNotifCard = highlightCollapsedNotifCard,
                                notifCardProvidesBlur = notifCardProvidesBlur,
                                notifContainerPadH = notifContainerPadH,
                                notifContainerPadV = notifContainerPadV,
                                notifContainerGapDp = notifContainerGapDp,
                                notifPadVPx = notifPadVPx,
                                showHeaderRow = showHeaderRow,
                                effectiveExpanded = effectiveExpanded,
                                hasNotificationAccess = hasNotificationAccess,
                                hasTopSections = hasTopSections,
                                containerNotifications = containerNotifications,
                                unseenContainerCount = unseenContainerCount,
                                clearableCount = clearableCount,
                                hiddenOngoingCount = hiddenOngoingCount,
                                groupedSlots = groupedSlots,
                                truncatedCount = truncatedCount,
                                behavior = behavior,
                                effectiveBehavior = effectiveBehavior,
                                smartHub = smartHub,
                                showCloseButton = showCloseButton,
                                closeButtonOnLeft = closeButtonOnLeft,
                                innerRadius = innerRadius,
                                itemSpacingDp = itemSpacingDp,
                                onToggleNotificationsExpanded = onToggleNotificationsExpanded,
                                onClearContainerNotifications = onClearContainerNotifications,
                                onRequestNotificationAccess = onRequestNotificationAccess,
                                onOpenNotificationWithAutoCollapse = onOpenNotificationWithAutoCollapse,
                                onTriggerAction = onTriggerAction,
                                onSendDirectReply = onSendDirectReply,
                                onDismissNotification = onDismissNotification,
                                onSelectMenuNotification = onSelectMenuNotification,
                                onLongPressSection = onLongPressSection
                            )
                        }
                    }

                    else -> {
                        SmartHubSectionKeys.containerIdFrom(token)?.let { cid ->
                        val container = visibleQuickContainersById[cid]
                        if (container != null) {
                            val quickKey = "quick_container_${container.id}"
                            val containerLazyIndex = lazyItemIdx++
                            item(key = quickKey) {
                                SmartHubContainerCard(
                                    container = container,
                                    bridge = smartHub,
                                    cardCornerRadius = innerRadius,
                                    cardId = item.id,
                                    onLongPressCard = { onLongPressSection(SmartHubSectionKeys.forContainer(container.id)) },
                                    preResolvedItems = resolvedQuickContainerItems[container.id],
                                    stickyScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                        {
                                            lazyItemScrolledPastPx(
                                                listState = notifListState,
                                                itemKey = quickKey,
                                                extraTopInsetPx = { stickyTopInsetForIndex(containerLazyIndex) }
                                            )
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                        }
                        SmartHubSectionKeys.widgetIdFrom(token)?.let { wid ->
                        val hubWidget = activeHubWidgetsById[wid]
                        if (hubWidget != null) {
                            val widgetKey = "hub_widget_${hubWidget.id}"
                            val widgetLazyIndex = lazyItemIdx++
                            item(key = widgetKey) {
                                val widgetStickyScroll: (() -> Float)? = if (behavior.stickyContainerHeaders) {
                                    {
                                        lazyItemScrolledPastPx(
                                            listState = notifListState,
                                            itemKey = widgetKey,
                                            extraTopInsetPx = { stickyTopInsetForIndex(widgetLazyIndex) }
                                        )
                                    }
                                } else {
                                    null
                                }
                                SmartHubCanvasSectionItem(
                                    hubWidget = hubWidget,
                                    cardId = item.id,
                                    smartHub = smartHub,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    cardCornerRadius = innerRadius,
                                    onLongPressSection = onLongPressSection,
                                    stickyScrollPastTopPx = widgetStickyScroll
                                )
                            }
                        }
                        }
                    }
                }
            }
        }

        if (scrolledCollapsedHeaders.isNotEmpty()) {
            SmartHubScrolledCollapsedHeadersTray(
                scrolledCollapsedHeaders = scrolledCollapsedHeaders,
                innerRadius = innerRadius,
                cardSpacingDp = containerSpacingDp,
                rowHeightDp = collapsedRowHeightDp,
                trayMaxHeightDp = trayMaxHeightDp,
                hubPalette = hubPalette,
                notificationsExpanded = notificationsExpanded,
                notifListState = notifListState,
                notifListScope = notifListScope,
                computeCollapsedTrayStickyOffsetPx = computeCollapsedTrayStickyOffsetPx,
                computeJumpTopInsetPx = ::effectiveTrayWithGapPx,
                onTrayHeightChange = { h ->
                    if (measuredTrayHeightPx != h) measuredTrayHeightPx = h
                },
                onToggleNotificationsExpanded = onToggleNotificationsExpanded,
                onLongPressSection = onLongPressSection,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
