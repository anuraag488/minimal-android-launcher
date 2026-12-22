package com.anu.launcher.ui.components

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.anu.launcher.R
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt

@Composable
internal fun ColumnScope.SmartHubPinnedTopSectionsBlock(
    item: HomeItem.SmartHub,
    pinnedTopBlockTokens: List<String>,
    hasLazyListItems: Boolean,
    hasPinnedBottomItems: Boolean = false,
    containerSpacingDp: Dp,
    itemSpacingDp: Dp,
    floatingBottomPad: Dp,
    innerRadius: Dp,
    notifCardShape: RoundedCornerShape,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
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
    visibleBuiltinsById: Map<String, SmartHubBuiltinWidget>,
    resolvedNotifsById: Map<String, SmartHubResolvedNotifBuiltin>,
    mediaNotifications: List<ActiveNotificationItem> = emptyList(),
    visibleQuickContainersById: Map<String, SmartHubItemContainer>,
    resolvedQuickContainerItems: Map<String, List<SmartHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    smartHub: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    smartHubAppDrawerHeightDp: Int,
    effectiveViewportDp: Dp,
    hasNotificationAccess: Boolean,
    hasWeatherCalendarInHub: Boolean,
    hiddenOngoingCount: Int,
    behavior: SmartHubBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    isResizing: Boolean,
    isEditingSmartHubCanvas: Boolean,
    hubGesturesEnabled: Boolean,
    hubSwipeDragThresholdPx: Float,
    hubSwipeFlingThresholdPx: Float,
    pinnedNotifMaxHeightDp: Dp,
    pinnedScrollStates: MutableMap<String, LazyListState>,
    otherPinnedHeightsPx: MutableMap<String, Int>,
    pinnedNotifHeaderHeightsPx: MutableMap<String, Int>,
    computeHeaderStickyOffsetPx: () -> Int,
    onPinnedBlockHeightChange: (Int) -> Unit,
    isNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Boolean,
    onToggleNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Unit,
    onSwipeDownHome: () -> Unit,
    onSwipeUpHome: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotificationForBuiltin: (SmartHubResolvedNotifBuiltin, ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val pinnedNotifTokens = remember(pinnedTopBlockTokens, resolvedNotifsById) {
        pinnedTopBlockTokens.filter { tok ->
            val bid = SmartHubSectionKeys.builtinIdFrom(tok)
            bid != null && bid in resolvedNotifsById
        }
    }
    val pinnedNotifCount = pinnedNotifTokens.size.coerceAtLeast(1)
    val perPinnedNotifMaxHeightDp = (pinnedNotifMaxHeightDp / pinnedNotifCount).coerceAtLeast(64.dp)

    val pinnedColumnModifier = if (!hasLazyListItems && !hasPinnedBottomItems) {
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
            .onSizeChanged { sz -> onPinnedBlockHeightChange(sz.height) }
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
            val bid = SmartHubSectionKeys.builtinIdFrom(pinnedTok)
            val bw = bid?.let { visibleBuiltinsById[it] }
            when {
                bw != null && bw.type == BuiltinWidgetType.NOTIFICATIONS -> {
                    val resolved = resolvedNotifsById[bw.id]
                    if (resolved != null) {
                        val expanded = isNotifExpanded(resolved)
                        val fillSpace = !hasLazyListItems && pinnedNotifTokens.size == 1
                        SmartHubPinnedNotificationsBuiltinCard(
                            hubId = item.id,
                            resolved = resolved,
                            isExpanded = expanded,
                            fillRemainingSpace = fillSpace,
                            hasLazyListItems = hasLazyListItems,
                            maxBodyHeightDp = perPinnedNotifMaxHeightDp,
                            floatingBottomPad = floatingBottomPad,
                            innerRadius = innerRadius,
                            itemSpacingDp = itemSpacingDp,
                            notifCardShape = notifCardShape,
                            notifContainerPadH = notifContainerPadH,
                            notifContainerPadV = notifContainerPadV,
                            notifContainerGapDp = notifContainerGapDp,
                            notifCardProvidesBlur = notifCardProvidesBlur,
                            hubPalette = hubPalette,
                            hasNotificationAccess = hasNotificationAccess,
                            hasWeatherCalendarInHub = hasWeatherCalendarInHub,
                            hiddenOngoingCount = hiddenOngoingCount,
                            behavior = behavior,
                            smartHub = smartHub,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            isResizing = isResizing,
                            isEditingSmartHubCanvas = isEditingSmartHubCanvas,
                            hubGesturesEnabled = hubGesturesEnabled,
                            hubSwipeDragThresholdPx = hubSwipeDragThresholdPx,
                            hubSwipeFlingThresholdPx = hubSwipeFlingThresholdPx,
                            pinnedScrollStates = pinnedScrollStates,
                            onSwipeDownHome = onSwipeDownHome,
                            onSwipeUpHome = onSwipeUpHome,
                            onHeaderHeightChange = { h ->
                                if (pinnedNotifHeaderHeightsPx[bw.id] != h) {
                                    pinnedNotifHeaderHeightsPx[bw.id] = h
                                }
                            },
                            onToggleExpanded = { onToggleNotifExpanded(resolved) },
                            onRequestNotificationAccess = onRequestNotificationAccess,
                            onOpenNotification = { notif -> onOpenNotificationForBuiltin(resolved, notif) },
                            onTriggerAction = onTriggerAction,
                            onSendDirectReply = onSendDirectReply,
                            onDismissNotification = onDismissNotification,
                            onSelectMenuNotification = onSelectMenuNotification,
                            onLongPressSection = onLongPressSection
                        )
                    }
                }

                bw != null && bw.type == BuiltinWidgetType.WEATHER_CALENDAR -> {
                    val wcCfg = bw.config as? BuiltinWidgetConfig.WeatherCalendar
                        ?: BuiltinWidgetConfig.WeatherCalendar()
                    val effShowW = wcCfg.showWeatherOverride ?: showWeather
                    val effShowC = wcCfg.showCalendarOverride ?: showCalendar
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
                            showWeather = effShowW,
                            weatherState = weatherState,
                            showCalendar = effShowC,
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
                            onLongPress = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) }
                        )
                    }
                }

                bw != null && bw.type == BuiltinWidgetType.MEDIA_PLAYER -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                    otherPinnedHeightsPx[pinnedTok] = sz.height
                                }
                            }
                    ) {
                        SmartHubMediaPlayerCard(
                            title = bw.title,
                            showHeader = bw.showHeader,
                            mediaNotifications = mediaNotifications,
                            cardCornerRadius = innerRadius,
                            itemSpacingDp = itemSpacingDp,
                            behavior = behavior,
                            hubPalette = hubPalette,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            onOpenNotification = { n ->
                                NotificationUiRuntimeStore.markNotificationsSeen(listOf(n))
                                onOpenNotificationForBuiltin(
                                    SmartHubResolvedNotifBuiltin(
                                        widget = bw,
                                        sectionToken = SmartHubSectionKeys.forBuiltin(bw.id),
                                        runtimeKey = "${item.id}:${bw.id}",
                                        showHeader = bw.showHeader,
                                        autoCollapse = false,
                                        effectiveBehavior = behavior,
                                        containerNotifications = mediaNotifications,
                                        groupedSlots = emptyList(),
                                        truncatedCount = 0,
                                        clearableCount = 0,
                                        unseenCount = 0,
                                        onClear = {}
                                    ),
                                    n
                                )
                            },
                            onTriggerAction = onTriggerAction,
                            onSendDirectReply = onSendDirectReply,
                            onDismissNotification = onDismissNotification,
                            onSelectMenuNotification = onSelectMenuNotification,
                            onLongPressSection = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) }
                        )
                    }
                }

                bw != null && bw.type == BuiltinWidgetType.APP_DRAWER -> {
                    val dCfg = bw.config as? BuiltinWidgetConfig.AppDrawer
                        ?: BuiltinWidgetConfig.AppDrawer()
                    val effectiveDrawerCfg = if (item.hideHomeItems && dCfg.hideHomeAppsOverride == null) {
                        dCfg.copy(hideHomeAppsOverride = true)
                    } else {
                        dCfg
                    }
                    val drawerH = effectiveDrawerCfg.heightDpOverride ?: smartHubAppDrawerHeightDp
                    val maxPinnedDrawerH = if (!hasLazyListItems && pinnedTopBlockTokens.size == 1) {
                        (effectiveViewportDp - floatingBottomPad).coerceAtLeast(132.dp)
                    } else {
                        (effectiveViewportDp * 0.55f).coerceAtLeast(140.dp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                    otherPinnedHeightsPx[pinnedTok] = sz.height
                                }
                            }
                    ) {
                        SmartHubEmbeddedAppDrawerSection(
                            hubId = item.id,
                            smartHub = smartHub,
                            heightDp = drawerH,
                            cardCornerRadius = innerRadius,
                            isResizingHub = isResizing,
                            onLongPressSection = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) },
                            maxAvailableHeightDp = maxPinnedDrawerH,
                            sectionKey = "hub_drawer_${item.id}_${bw.id}",
                            title = bw.title,
                            showHeader = bw.showHeader,
                            autoCollapse = bw.autoCollapse,
                            drawerConfig = effectiveDrawerCfg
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
    visibleBuiltinsById: Map<String, SmartHubBuiltinWidget>,
    resolvedNotifsById: Map<String, SmartHubResolvedNotifBuiltin>,
    mediaNotifications: List<ActiveNotificationItem> = emptyList(),
    visibleQuickContainersById: Map<String, SmartHubItemContainer>,
    resolvedQuickContainerItems: Map<String, List<SmartHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    smartHub: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifListState: LazyListState,
    notifListScope: CoroutineScope,
    hubPalette: LauncherPalette,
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
    hasNotificationAccess: Boolean,
    hasWeatherCalendarInHub: Boolean,
    hiddenOngoingCount: Int,
    behavior: SmartHubBehaviorConfig,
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
    isNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Boolean,
    onToggleNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Unit,
    onExpandSectionIfCollapsed: (String) -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotificationForBuiltin: (SmartHubResolvedNotifBuiltin, ActiveNotificationItem) -> Unit,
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
        .weight(1f, fill = false)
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
        visibleBuiltinsById,
        resolvedNotifsById,
        visibleQuickContainersById,
        activeHubWidgetsById,
        resolvedQuickContainerItems,
        hasNotificationAccess
    ) {
        buildList {
            var idx = 0
            scrollableSectionTokens.forEach { tok ->
                val bid = SmartHubSectionKeys.builtinIdFrom(tok)
                val bw = bid?.let { visibleBuiltinsById[it] }
                when {
                    bw != null -> {
                        when (bw.type) {
                            BuiltinWidgetType.WEATHER_CALENDAR -> {
                                idx++
                            }
                            BuiltinWidgetType.MEDIA_PLAYER -> {
                                if (bw.showHeader) {
                                    add(
                                        SmartHubScrolledCollapsedHeader(
                                            lazyIndex = idx,
                                            sectionToken = tok,
                                            title = bw.title.ifBlank { "Media Player" },
                                            iconRes = R.drawable.ic_media_play,
                                            iconSizeDp = 14
                                        )
                                    )
                                }
                                idx++
                            }
                            BuiltinWidgetType.APP_DRAWER -> {
                                if (bw.showHeader) {
                                    add(
                                        SmartHubScrolledCollapsedHeader(
                                            lazyIndex = idx,
                                            sectionToken = tok,
                                            title = bw.title.ifBlank { "App Drawer" },
                                            iconRes = R.drawable.ic_apps,
                                            iconSizeDp = 13,
                                            useSecondarySmallStyle = true
                                        )
                                    )
                                }
                                idx++
                            }
                            BuiltinWidgetType.NOTIFICATIONS -> {
                                val resolved = resolvedNotifsById[bw.id]
                                if (resolved != null) {
                                    if (resolved.showHeader) {
                                        val baseTitle = bw.title.ifBlank { "Notifications" }
                                        val hdrTitle = if (hasNotificationAccess && resolved.containerNotifications.isNotEmpty()) {
                                            "$baseTitle (${resolved.containerNotifications.size})"
                                        } else {
                                            baseTitle
                                        }
                                        add(
                                            SmartHubScrolledCollapsedHeader(
                                                lazyIndex = idx,
                                                sectionToken = tok,
                                                title = hdrTitle,
                                                iconRes = R.drawable.ic_notifications,
                                                iconSizeDp = 15,
                                                unseenCount = if (hasNotificationAccess) resolved.unseenCount else 0
                                            )
                                        )
                                    }
                                    idx++
                                }
                            }
                        }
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

    val listTopClipCache = remember(item.id) { DynamicClipShapeCache() }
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
                        shape = listTopClipCache.get(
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
                val bid = SmartHubSectionKeys.builtinIdFrom(token)
                val bw = bid?.let { visibleBuiltinsById[it] }
                when {
                    bw != null && bw.type == BuiltinWidgetType.WEATHER_CALENDAR -> {
                        val wcCfg = bw.config as? BuiltinWidgetConfig.WeatherCalendar
                            ?: BuiltinWidgetConfig.WeatherCalendar()
                        val effShowW = wcCfg.showWeatherOverride ?: showWeather
                        val effShowC = wcCfg.showCalendarOverride ?: showCalendar
                        lazyItemIdx++
                        item(key = "builtin_wc_${bw.id}") {
                            WeatherCalendarCombinedCard(
                                showWeather = effShowW,
                                weatherState = weatherState,
                                showCalendar = effShowC,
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
                                onLongPress = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) }
                            )
                        }
                    }

                    bw != null && bw.type == BuiltinWidgetType.MEDIA_PLAYER -> {
                        lazyItemIdx++
                        item(key = "builtin_media_${bw.id}") {
                            SmartHubMediaPlayerCard(
                                title = bw.title,
                                showHeader = bw.showHeader,
                                mediaNotifications = mediaNotifications,
                                cardCornerRadius = innerRadius,
                                itemSpacingDp = itemSpacingDp,
                                behavior = behavior,
                                hubPalette = hubPalette,
                                showCloseButton = showCloseButton,
                                closeButtonOnLeft = closeButtonOnLeft,
                                onOpenNotification = { n ->
                                    NotificationUiRuntimeStore.markNotificationsSeen(listOf(n))
                                    onOpenNotificationForBuiltin(
                                        SmartHubResolvedNotifBuiltin(
                                            widget = bw,
                                            sectionToken = SmartHubSectionKeys.forBuiltin(bw.id),
                                            runtimeKey = "${item.id}:${bw.id}",
                                            showHeader = bw.showHeader,
                                            autoCollapse = false,
                                            effectiveBehavior = behavior,
                                            containerNotifications = mediaNotifications,
                                            groupedSlots = emptyList(),
                                            truncatedCount = 0,
                                            clearableCount = 0,
                                            unseenCount = 0,
                                            onClear = {}
                                        ),
                                        n
                                    )
                                },
                                onTriggerAction = onTriggerAction,
                                onSendDirectReply = onSendDirectReply,
                                onDismissNotification = onDismissNotification,
                                onSelectMenuNotification = onSelectMenuNotification,
                                onLongPressSection = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) }
                            )
                        }
                    }

                    bw != null && bw.type == BuiltinWidgetType.APP_DRAWER -> {
                        val dCfg = bw.config as? BuiltinWidgetConfig.AppDrawer
                            ?: BuiltinWidgetConfig.AppDrawer()
                        val effectiveDrawerCfg = if (item.hideHomeItems && dCfg.hideHomeAppsOverride == null) {
                            dCfg.copy(hideHomeAppsOverride = true)
                        } else {
                            dCfg
                        }
                        val drawerH = effectiveDrawerCfg.heightDpOverride ?: smartHubAppDrawerHeightDp
                        lazyItemIdx++
                        item(key = "builtin_drawer_${bw.id}") {
                            val soleDrawerMaxH = if (scrollableSectionTokens.size == 1 && pinnedTopBlockTokens.isEmpty()) {
                                (availableInViewportDp - floatingBottomPad).coerceAtLeast(132.dp)
                            } else {
                                Dp.Unspecified
                            }
                            SmartHubEmbeddedAppDrawerSection(
                                hubId = item.id,
                                smartHub = smartHub,
                                heightDp = drawerH,
                                cardCornerRadius = innerRadius,
                                isResizingHub = isResizing,
                                onLongPressSection = { onLongPressSection(SmartHubSectionKeys.forBuiltin(bw.id)) },
                                maxAvailableHeightDp = soleDrawerMaxH,
                                sectionKey = "hub_drawer_${item.id}_${bw.id}",
                                title = bw.title,
                                showHeader = bw.showHeader,
                                autoCollapse = bw.autoCollapse,
                                drawerConfig = effectiveDrawerCfg
                            )
                        }
                    }

                    bw != null && bw.type == BuiltinWidgetType.NOTIFICATIONS -> {
                        val resolved = resolvedNotifsById[bw.id]
                        if (resolved != null) {
                            val notifLazyIndex = lazyItemIdx++
                            val lazyKey = "builtin_notif_${bw.id}"
                            item(key = lazyKey) {
                                SmartHubScrollableNotificationsBuiltinCard(
                                    hubId = item.id,
                                    lazyItemKey = lazyKey,
                                    resolved = resolved,
                                    isExpanded = isNotifExpanded(resolved),
                                    notifListState = notifListState,
                                    pageStickyIntoNotifListPx = { stickyTopInsetForIndex(notifLazyIndex) },
                                    notifCardShape = notifCardShape,
                                    notifCardProvidesBlur = notifCardProvidesBlur,
                                    notifContainerPadH = notifContainerPadH,
                                    notifContainerPadV = notifContainerPadV,
                                    notifContainerGapDp = notifContainerGapDp,
                                    notifPadVPx = notifPadVPx,
                                    hasNotificationAccess = hasNotificationAccess,
                                    hasWeatherCalendarInHub = hasWeatherCalendarInHub,
                                    hiddenOngoingCount = hiddenOngoingCount,
                                    behavior = behavior,
                                    smartHub = smartHub,
                                    showCloseButton = showCloseButton,
                                    closeButtonOnLeft = closeButtonOnLeft,
                                    innerRadius = innerRadius,
                                    itemSpacingDp = itemSpacingDp,
                                    onToggleExpanded = { onToggleNotifExpanded(resolved) },
                                    onRequestNotificationAccess = onRequestNotificationAccess,
                                    onOpenNotification = { notif -> onOpenNotificationForBuiltin(resolved, notif) },
                                    onTriggerAction = onTriggerAction,
                                    onSendDirectReply = onSendDirectReply,
                                    onDismissNotification = onDismissNotification,
                                    onSelectMenuNotification = onSelectMenuNotification,
                                    onLongPressSection = onLongPressSection
                                )
                            }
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
                notifListState = notifListState,
                notifListScope = notifListScope,
                computeCollapsedTrayStickyOffsetPx = computeCollapsedTrayStickyOffsetPx,
                computeJumpTopInsetPx = ::effectiveTrayWithGapPx,
                onTrayHeightChange = { h ->
                    if (measuredTrayHeightPx != h) measuredTrayHeightPx = h
                },
                onExpandSectionIfCollapsed = onExpandSectionIfCollapsed,
                onLongPressSection = onLongPressSection,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
internal fun ColumnScope.SmartHubPinnedBottomSectionsBlock(
    item: HomeItem.SmartHub,
    pinnedBottomBlockTokens: List<String>,
    hasSectionsAbove: Boolean,
    containerSpacingDp: Dp,
    innerRadius: Dp,
    visibleQuickContainersById: Map<String, SmartHubItemContainer>,
    resolvedQuickContainerItems: Map<String, List<SmartHubTileItem>>,
    smartHub: SmartHubBridge,
    onPinnedBottomHeightChange: (Int) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    if (hasSectionsAbove) {
        Spacer(modifier = Modifier.height(containerSpacingDp))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(4f)
            .onSizeChanged { sz -> onPinnedBottomHeightChange(sz.height) },
        verticalArrangement = Arrangement.spacedBy(containerSpacingDp)
    ) {
        pinnedBottomBlockTokens.forEach { tok ->
            SmartHubSectionKeys.containerIdFrom(tok)?.let { cid ->
                visibleQuickContainersById[cid]?.let { container ->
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
    }
}
