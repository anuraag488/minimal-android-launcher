package com.anu.launcher.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import com.anu.launcher.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.abs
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LauncherPalette
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun BoxScope.SmartHubOuterFrameBox(
    palette: LauncherPalette,
    outerShape: RoundedCornerShape,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    outerPaddingDp: Int,
    outerCardHasFrame: Boolean,
    hideOuterBackground: Boolean,
    showFrostedFrame: Boolean,
    showWidgetBorder: Boolean,
    hubGesturesEnabled: Boolean,
    hubSwipeDragThresholdPx: Float,
    stickyFrameVpPx: Float,
    stickyFrameOuterPadPx: Float,
    baseDensity: Density,
    pageScrollOffsetFromCardTopPx: () -> Float,
    onSwipeUpHome: (() -> Unit)?,
    onSwipeDownHome: (() -> Unit)?
) {
    val latestPageScrollOffsetFromCardTopPx by rememberUpdatedState(pageScrollOffsetFromCardTopPx)
    val latestSwipeUpHome by rememberUpdatedState(onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(onSwipeDownHome)
    val vpPxInt = stickyFrameVpPx.roundToInt()
    val minFrameHeightPx = (stickyFrameOuterPadPx * 2f + with(baseDensity) { 2.dp.toPx() }).roundToInt()
    Box(
        modifier = Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
                val totalH = constraints.maxHeight
                if (!isOnScrollableHomePage || isResizing || totalH <= vpPxInt) {
                    val placeable = measurable.measure(constraints)
                    layout(constraints.maxWidth, totalH) {
                        placeable.placeRelative(0, 0)
                    }
                } else {
                    val scrollPast = latestPageScrollOffsetFromCardTopPx()
                    val visTop = scrollPast.roundToInt().coerceIn(0, totalH)
                    val visBottom = (scrollPast + vpPxInt).roundToInt().coerceIn(visTop, totalH)
                    val visH = (visBottom - visTop).coerceAtLeast(0)
                    if (visH <= minFrameHeightPx) {
                        layout(constraints.maxWidth, totalH) {}
                    } else {
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = visH, maxHeight = visH)
                        )
                        layout(constraints.maxWidth, totalH) {
                            placeable.placeRelative(0, visTop)
                        }
                    }
                }
            }
            .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
            .wallpaperBlurBackdrop(
                shape = outerShape,
                enabled = outerCardHasFrame,
                ignoreParentBlur = true
            )
            .then(
                when {
                    isResizing -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                        .border(2.dp, palette.primary, outerShape)
                    hideOuterBackground -> Modifier
                        .clip(outerShape)
                    showFrostedFrame -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = outerShape,
                        surfaceColor = palette.cardSurfaceSubtle.copy(
                            alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
                        ),
                        borderWidth = 1.dp,
                        elevatedSheen = false
                    )
                    showWidgetBorder -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                        .border(1.dp, palette.borderSubtle, outerShape)
                    else -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                }
            )
            .then(
                if (hubGesturesEnabled) {
                    Modifier.pointerInput(hubGesturesEnabled, hubSwipeDragThresholdPx) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var triggered = false
                            var lockedHorizontal = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                if (change.isConsumed) break
                                if (triggered || lockedHorizontal) continue
                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                val absX = abs(dx)
                                val absY = abs(dy)
                                if (absX > touchSlop && absX >= absY) {
                                    lockedHorizontal = true
                                    continue
                                }
                                if (absY >= hubSwipeDragThresholdPx && absY > absX * 1.2f) {
                                    if (dy < 0f) {
                                        val action = latestSwipeUpHome
                                        if (action != null) {
                                            change.consume()
                                            triggered = true
                                            action()
                                        }
                                    } else {
                                        val action = latestSwipeDownHome
                                        if (action != null) {
                                            change.consume()
                                            triggered = true
                                            action()
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    )
}

@Composable
internal fun SmartHubCanvasSectionItem(
    hubWidget: SmartHubWidget,
    cardId: String,
    quickHub: NotificationCardQuickHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    cardCornerRadius: Dp,
    onLongPressSection: (String) -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null
) {
    SmartHubCanvasCard(
        hubWidget = hubWidget,
        bridge = quickHub,
        appWidgetHost = appWidgetHost,
        appWidgetManager = appWidgetManager,
        cardCornerRadius = cardCornerRadius,
        cardId = cardId,
        editingSlotToken = quickHub.editingSmartHubWidgetId,
        onSetEditingSlotToken = { tok -> quickHub.onSetEditingSmartHubWidgetId(tok) },
        defaultPaddingDp = quickHub.launcherState.settings.widgetPaddingDp,
        onLongPressCard = { onLongPressSection(SmartHubSectionKeys.forWidget(hubWidget.id)) },
        onAddWidgetToContainer = {
            quickHub.onAddWidgetToSmartHubContainer(hubWidget.id)
        },
        onAddIconsToCanvas = {
            quickHub.onAddIconsToSmartHubCanvas(hubWidget.id)
        },
        onMoveOrResizeCanvasWidget = { slotId, newRect ->
            quickHub.onMoveOrResizeSmartHubCanvasWidget(hubWidget.id, slotId, newRect)
        },
        onMoveCanvasIcon = { iconId, targetCol, targetRow ->
            quickHub.onMoveSmartHubCanvasIcon(hubWidget.id, iconId, targetCol, targetRow)
        },
        onDeleteCanvasIcon = { iconId ->
            quickHub.onDeleteSmartHubCanvasIcon(hubWidget.id, iconId)
        },
        onUpdateCanvasGridSize = { cols, rows ->
            quickHub.onUpdateSmartHubCanvasGridSize(hubWidget.id, cols, rows)
        },
        onSetDynamicHeight = { dynamic ->
            quickHub.onSetSmartHubCanvasDynamicHeight(hubWidget.id, dynamic)
        },
        onLongPressIcon = { iconId, tile, anchor ->
            quickHub.onLongPressCanvasIcon(hubWidget.id, iconId, tile, anchor)
        },
        onLongPressWidget = { slotId, anchor ->
            quickHub.onLongPressCanvasWidget(hubWidget.id, slotId, anchor)
        },
        onWidgetSettingsClick = { appWidgetId ->
            quickHub.onOpenSmartHubWidgetSettings(appWidgetId)
        },
        onToggleSlotRemovePadding = { slotId ->
            quickHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
        },
        onRebindSlotClick = { slot ->
            quickHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
        },
        onRemoveSlot = { slotId ->
            quickHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
        },
        stickyScrollPastTopPx = stickyScrollPastTopPx
    )
}

@Composable
internal fun ColumnScope.SmartHubPinnedTopSectionsBlock(
    item: HomeItem.NotificationCard,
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
    visibleQuickContainersById: Map<String, NotificationCardItemContainer>,
    resolvedQuickContainerItems: Map<String, List<QuickHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    quickHub: NotificationCardQuickHubBridge,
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
    behavior: NotificationCardBehaviorConfig,
    effectiveBehavior: NotificationCardBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    isResizing: Boolean,
    isEditingSmartHubCanvas: Boolean,
    hubGesturesEnabled: Boolean,
    pinnedNotifMaxHeightDp: Dp,
    pinnedNotifListState: LazyListState,
    pinnedNotifTracker: NotifHubBoundarySwipeTracker,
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
                        NotificationCardQuickContainerCard(
                            container = container,
                            bridge = quickHub,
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
                                quickHub = quickHub,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubScrolledCollapsedHeadersTray(
    scrolledCollapsedHeaders: List<SmartHubScrolledCollapsedHeader>,
    innerRadius: Dp,
    effectiveViewportDp: Dp,
    hubPalette: LauncherPalette,
    notificationsExpanded: Boolean,
    notifListState: LazyListState,
    notifListScope: CoroutineScope,
    computeCollapsedTrayStickyOffsetPx: () -> Int,
    onTrayHeightChange: (Int) -> Unit,
    onToggleNotificationsExpanded: () -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val collapsedTrayShape = RoundedCornerShape(innerRadius)
    val trayMaxHeightDp = (effectiveViewportDp * 0.34f).coerceIn(84.dp, 180.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(3.5f)
            .offset { IntOffset(0, computeCollapsedTrayStickyOffsetPx()) }
            .onSizeChanged { sz ->
                onTrayHeightChange(sz.height)
            }
            .heightIn(max = trayMaxHeightDp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        scrolledCollapsedHeaders.forEach { headerSpec ->
            val showUnseen = headerSpec.sectionToken == SmartHubSectionKeys.NOTIFICATIONS &&
                headerSpec.unseenCount > 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .wallpaperBlurBackdrop(shape = collapsedTrayShape)
                    .then(
                        if (hubPalette.isTransparentTheme) {
                            Modifier.frostedGlassSurface(
                                palette = hubPalette,
                                shape = collapsedTrayShape,
                                surfaceColor = hubPalette.cardSurfaceSubtle,
                                borderWidth = if (showUnseen) 1.25.dp else 0.75.dp,
                                elevatedSheen = false
                            ).then(
                                if (showUnseen) {
                                    Modifier.border(
                                        1.25.dp,
                                        hubPalette.success.copy(alpha = 0.75f),
                                        collapsedTrayShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                        } else {
                            Modifier
                                .clip(collapsedTrayShape)
                                .background(hubPalette.cardSurfaceSubtle)
                                .border(
                                    width = if (showUnseen) 1.25.dp else 0.75.dp,
                                    color = if (showUnseen) {
                                        hubPalette.success.copy(alpha = 0.75f)
                                    } else {
                                        hubPalette.borderSubtle
                                    },
                                    shape = collapsedTrayShape
                                )
                        }
                    )
                    .combinedClickable(
                        onClick = {
                            if (headerSpec.sectionToken == SmartHubSectionKeys.NOTIFICATIONS && !notificationsExpanded) {
                                onToggleNotificationsExpanded()
                            } else {
                                notifListScope.launch {
                                    notifListState.animateScrollToItem(headerSpec.lazyIndex)
                                }
                            }
                        },
                        onLongClick = { onLongPressSection(headerSpec.sectionToken) }
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(headerSpec.iconRes),
                        contentDescription = null,
                        tint = hubPalette.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = headerSpec.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = hubPalette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showUnseen) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(hubPalette.successContainer)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+${headerSpec.unseenCount} new",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = hubPalette.onSuccessContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down),
                    contentDescription = "Jump to ${headerSpec.title}",
                    tint = hubPalette.textMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
internal fun SmartHubScrollableNotificationsCard(
    item: HomeItem.NotificationCard,
    notifListState: LazyListState,
    pageStickyIntoNotifListPx: () -> Float,
    notifCardShape: RoundedCornerShape,
    highlightCollapsedNotifCard: Boolean,
    notifCardProvidesBlur: Boolean,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    notifPadVPx: Int,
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
    behavior: NotificationCardBehaviorConfig,
    effectiveBehavior: NotificationCardBehaviorConfig,
    quickHub: NotificationCardQuickHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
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
    val activeNotifPalette = LocalLauncherPalette.current
    val notifSurfaceMod = Modifier.unifiedNotifContainerSurface(
        palette = activeNotifPalette,
        shape = notifCardShape,
        highlightUnseen = highlightCollapsedNotifCard
    )
    val notifScrollPastPx: () -> Float = {
        lazyItemScrolledPastPx(
            listState = notifListState,
            itemKey = "notifications_container_card",
            extraTopInsetPx = pageStickyIntoNotifListPx
        )
    }
    val renderNotifHeader: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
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
    val renderNotifBody: @Composable ((() -> Float)?) -> Unit = { bodyScroll ->
        CompositionLocalProvider(
            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
        ) {
            NotificationSectionColumnContent(
                cardId = item.id,
                hasNotificationAccess = hasNotificationAccess,
                hasTopSections = hasTopSections,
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
                onSelectMenuNotification = onSelectMenuNotification,
                onLongPressCard = { onLongPressSection(SmartHubSectionKeys.NOTIFICATIONS) },
                embeddedInContainer = true,
                bodyScrollPastTopPx = bodyScroll
            )
        }
    }
    if (behavior.stickyContainerHeaders && showHeaderRow && effectiveExpanded) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = notifScrollPastPx,
            surfaceModifier = notifSurfaceMod,
            horizontalPadding = notifContainerPadH,
            verticalPadding = notifContainerPadV,
            headerGap = notifContainerGapDp,
            topBorderColor = if (highlightCollapsedNotifCard) activeNotifPalette.success.copy(alpha = 0.75f) else activeNotifPalette.borderSubtle,
            topBorderWidth = if (highlightCollapsedNotifCard) 1.25.dp else 0.75.dp,
            header = renderNotifHeader,
            body = { bodyScroll -> renderNotifBody(bodyScroll) }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(notifSurfaceMod)
                .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
        ) {
            if (showHeaderRow) {
                renderNotifHeader()
            }
            if (effectiveExpanded) {
                if (showHeaderRow) {
                    Spacer(modifier = Modifier.height(notifContainerGapDp))
                }
                renderNotifBody(
                    if (behavior.stickyContainerHeaders) {
                        { (notifScrollPastPx() - notifPadVPx.toFloat()).coerceAtLeast(0f) }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.SmartHubScrollableSectionsColumn(
    item: HomeItem.NotificationCard,
    scrollableSectionTokens: List<String>,
    pinnedTopBlockTokens: List<String>,
    visibleQuickContainersById: Map<String, NotificationCardItemContainer>,
    resolvedQuickContainerItems: Map<String, List<QuickHubTileItem>>,
    activeHubWidgetsById: Map<String, SmartHubWidget>,
    quickHub: NotificationCardQuickHubBridge,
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
    behavior: NotificationCardBehaviorConfig,
    effectiveBehavior: NotificationCardBehaviorConfig,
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
    val notifListTracker = remember { NotifHubBoundarySwipeTracker() }
    val notifListBoundarySwipe = rememberNotifHubBoundarySwipeConnection(
        tracker = notifListTracker,
        enabled = hubGesturesEnabled,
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
                                iconRes = R.drawable.ic_apps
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
                                            iconRes = R.drawable.ic_apps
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
                                            iconRes = R.drawable.ic_widgets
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

    val headerPinTriggerPx = with(baseDensity) { 36.dp.toPx() }.roundToInt()
    var collapsedTrayHeightPx by remember(item.id) { mutableIntStateOf(0) }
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
                val maxTravel = (cardInnerHeightPx - collapsedTrayHeightPx).coerceAtLeast(0)
                scrolledPast.roundToInt().coerceIn(0, maxTravel)
            }
        }
    }
    val scrolledCollapsedHeaders by remember(
        behavior.pinCollapsedScrolledHeaders,
        behavior.stickyContainerHeaders,
        scrollableHeaderSpecs,
        notifListState,
        isOnScrollableHomePage,
        isResizing,
        headerPinTriggerPx
    ) {
        derivedStateOf {
            if (!behavior.pinCollapsedScrolledHeaders || isResizing || scrollableHeaderSpecs.isEmpty()) {
                emptyList()
            } else {
                val firstIdx = notifListState.firstVisibleItemIndex
                val firstOffset = notifListState.firstVisibleItemScrollOffset
                val visibleByIndex = if (isOnScrollableHomePage) {
                    notifListState.layoutInfo.visibleItemsInfo.associateBy { it.index }
                } else {
                    emptyMap()
                }
                val pageStickyPx = if (isOnScrollableHomePage) {
                    pageStickyIntoNotifListPx().roundToInt()
                } else {
                    0
                }
                scrollableHeaderSpecs.filter { spec ->
                    val scrolledInLazy = spec.lazyIndex < firstIdx || (
                        !behavior.stickyContainerHeaders &&
                            spec.lazyIndex == firstIdx &&
                            firstOffset > headerPinTriggerPx
                        )
                    val scrolledByHomePage = isOnScrollableHomePage &&
                        pageStickyPx > 0 &&
                        visibleByIndex[spec.lazyIndex]?.let { vis ->
                            if (behavior.stickyContainerHeaders) {
                                (vis.offset + vis.size) <= pageStickyPx
                            } else {
                                vis.offset + headerPinTriggerPx < pageStickyPx
                            }
                        } == true
                    scrolledInLazy || scrolledByHomePage
                }
            }
        }
    }

    if (scrolledCollapsedHeaders.isNotEmpty()) {
        SmartHubScrolledCollapsedHeadersTray(
            scrolledCollapsedHeaders = scrolledCollapsedHeaders,
            innerRadius = innerRadius,
            effectiveViewportDp = effectiveViewportDp,
            hubPalette = hubPalette,
            notificationsExpanded = notificationsExpanded,
            notifListState = notifListState,
            notifListScope = notifListScope,
            computeCollapsedTrayStickyOffsetPx = computeCollapsedTrayStickyOffsetPx,
            onTrayHeightChange = { h ->
                if (collapsedTrayHeightPx != h) collapsedTrayHeightPx = h
            },
            onToggleNotificationsExpanded = onToggleNotificationsExpanded,
            onLongPressSection = onLongPressSection
        )
    }

    LazyColumn(
        state = notifListState,
        userScrollEnabled = !isResizing && !isEditingSmartHubCanvas,
        modifier = listModifier
            .graphicsLayer {
                val clipTop = computeHeaderStickyOffsetPx().toFloat()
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
        scrollableSectionTokens.forEach { token ->
            when {
                token == SmartHubSectionKeys.WEATHER_CALENDAR -> {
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
                    item(key = "smart_hub_builtin_app_drawer") {
                        val soleDrawerMaxH = if (scrollableSectionTokens.size == 1 && pinnedTopBlockTokens.isEmpty()) {
                            (availableInViewportDp - floatingBottomPad).coerceAtLeast(132.dp)
                        } else {
                            Dp.Unspecified
                        }
                        SmartHubEmbeddedAppDrawerSection(
                            hubCardId = item.id,
                            quickHub = quickHub,
                            heightDp = smartHubAppDrawerHeightDp,
                            cardCornerRadius = innerRadius,
                            isResizingHub = isResizing,
                            onLongPressSection = { onLongPressSection(SmartHubSectionKeys.APP_DRAWER) },
                            maxAvailableHeightDp = soleDrawerMaxH
                        )
                    }
                }

                token == SmartHubSectionKeys.NOTIFICATIONS -> {
                    item(key = "notifications_container_card") {
                        SmartHubScrollableNotificationsCard(
                            item = item,
                            notifListState = notifListState,
                            pageStickyIntoNotifListPx = pageStickyIntoNotifListPx,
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
                            quickHub = quickHub,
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
                        item(key = quickKey) {
                            NotificationCardQuickContainerCard(
                                container = container,
                                bridge = quickHub,
                                cardCornerRadius = innerRadius,
                                cardId = item.id,
                                onLongPressCard = { onLongPressSection(SmartHubSectionKeys.forContainer(container.id)) },
                                preResolvedItems = resolvedQuickContainerItems[container.id],
                                stickyScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                    {
                                        lazyItemScrolledPastPx(
                                            listState = notifListState,
                                            itemKey = quickKey,
                                            extraTopInsetPx = pageStickyIntoNotifListPx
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
                        item(key = widgetKey) {
                            val widgetStickyScroll: (() -> Float)? = if (behavior.stickyContainerHeaders) {
                                {
                                    lazyItemScrolledPastPx(
                                        listState = notifListState,
                                        itemKey = widgetKey,
                                        extraTopInsetPx = pageStickyIntoNotifListPx
                                    )
                                }
                            } else {
                                null
                            }
                            SmartHubCanvasSectionItem(
                                hubWidget = hubWidget,
                                cardId = item.id,
                                quickHub = quickHub,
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubEmptyPlaceholderCard(
    innerRadius: Dp,
    hideOuterBackground: Boolean,
    hasFloatingSearch: Boolean,
    palette: LauncherPalette,
    hubPalette: LauncherPalette,
    onLongPressCard: () -> Unit
) {
    val emptyHubShape = RoundedCornerShape(innerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = emptyHubShape, enabled = hideOuterBackground)
            .then(
                when {
                    hideOuterBackground && hubPalette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = hubPalette,
                        shape = emptyHubShape,
                        surfaceColor = hubPalette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                    hideOuterBackground -> Modifier
                        .clip(emptyHubShape)
                        .background(hubPalette.cardSurfaceSubtle)
                        .border(0.75.dp, hubPalette.borderSubtle, emptyHubShape)
                    else -> Modifier
                }
            )
            .combinedClickable(onClick = onLongPressCard, onLongClick = onLongPressCard)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .padding(bottom = if (hasFloatingSearch) 40.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Empty Smart Hub • Tap or hold to customize & add sections",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
    }
}

internal data class SmartHubScrolledCollapsedHeader(
    val lazyIndex: Int,
    val sectionToken: String,
    val title: String,
    val iconRes: Int,
    val unseenCount: Int = 0
)

internal data class DynamicClippedRoundedRectShape(
    val topPx: Float,
    val bottomPx: Float,
    val cornerRadiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val clampedTop = topPx.coerceIn(0f, size.height)
        val clampedBottom = bottomPx.coerceIn(clampedTop, size.height)
        if (clampedBottom <= clampedTop + 0.5f) {
            return Outline.Rectangle(Rect.Zero)
        }
        val r = cornerRadiusPx.coerceAtLeast(0f)
        return if (r > 0.5f) {
            Outline.Rounded(
                RoundRect(
                    left = 0f,
                    top = clampedTop,
                    right = size.width,
                    bottom = clampedBottom,
                    cornerRadius = CornerRadius(r, r)
                )
            )
        } else {
            Outline.Rectangle(Rect(0f, clampedTop, size.width, clampedBottom))
        }
    }
}
