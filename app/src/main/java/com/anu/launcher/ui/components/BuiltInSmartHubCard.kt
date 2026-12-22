package com.anu.launcher.ui.components

import com.anu.launcher.model.SmartHubPinPosition

import androidx.compose.runtime.SideEffect

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.Box

import com.anu.launcher.ui.theme.WallpaperBlurScrollContext

import com.anu.launcher.ui.theme.LocalWallpaperBlurScrollContext

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.WallpaperBlurRenderState
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Built-in Home Screen Smart Hub container component.
 * Hosts deletable, multi-instance built-in widgets (Weather & Calendar, Notifications, App Drawer),
 * Quick Containers, and 3rd-party Free-Grid Canvas widgets inside a single resizable Home card.
 */
@Composable
fun BuiltInSmartHubCard(
    item: HomeItem.SmartHub,
    pageIndex: Int,
    pageSmartHubs: List<HomeItem.SmartHub> = emptyList(),
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean = false,
    visibleViewportHeightDp: Dp = Dp.Unspecified,
    pageScrollOffsetFromCardTopPx: () -> Float = { 0f },
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    showWeather: Boolean = true,
    weatherState: WeatherUiState = WeatherUiState.MissingApiKey,
    showCalendar: Boolean = true,
    hasCalendarPermission: Boolean = false,
    upcomingEvents: List<UpcomingCalendarEvent> = emptyList(),
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRefreshWeather: () -> Unit = {},
    onConfigureWeather: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    onOpenWeatherDetails: () -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit = {},
    onOpenCalendarApp: () -> Unit = {},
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
    onStartDrag: (DragPayload.HomeSmartHub, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalSmartHubBehavior.current
    val smartHub = LocalSmartHubBridge.current
    val smartHubAppDrawerHeightDp = smartHub.launcherState.settings.smartHubAppDrawerHeightDp
    val effectiveHideOuterBackground = item.hideBackgroundOverride ?: behavior.hideBackground
    val effectiveBlurBackground = item.blurBackgroundOverride ?: behavior.blurBackground

    val effectiveBehavior = remember(
        behavior,
        effectiveHideOuterBackground,
        effectiveBlurBackground
    ) {
        behavior.copy(
            hideBackground = effectiveHideOuterBackground,
            blurBackground = effectiveBlurBackground
        )
    }

    val activeHubBuiltins = remember(
        smartHub.smartHubBuiltins,
        item.enabledBuiltinIdsOverride,
        item.disabledSectionTokens
    ) {
        val overrideIds = item.enabledBuiltinIdsOverride
        val base = if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHub.smartHubBuiltins.filter { it.id in idSet }
        } else {
            smartHub.smartHubBuiltins.filter { it.enabled }
        }
        if (item.disabledSectionTokens.isEmpty()) base
        else base.filterNot { SmartHubSectionKeys.forBuiltin(it.id) in item.disabledSectionTokens }
    }
    val mediaNotifications = remember(notifications) {
        notifications.filter { it.isMedia }
    }
    val hasActiveMediaPlayerOnPage = remember(activeHubBuiltins, smartHub.launcherState.pages, pageIndex) {
        activeHubBuiltins.any { it.type == BuiltinWidgetType.MEDIA_PLAYER } ||
            smartHub.launcherState.pages.getOrNull(pageIndex)?.items?.any {
                it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.MEDIA_PLAYER
            } == true
    }
    val visibleBuiltins = remember(activeHubBuiltins, showWeather, showCalendar, mediaNotifications.isNotEmpty(), isResizing) {
        activeHubBuiltins.filter { bw ->
            when (bw.type) {
                BuiltinWidgetType.WEATHER_CALENDAR -> {
                    val cfg = bw.config as? BuiltinWidgetConfig.WeatherCalendar
                        ?: BuiltinWidgetConfig.WeatherCalendar()
                    (cfg.showWeatherOverride ?: showWeather) || (cfg.showCalendarOverride ?: showCalendar)
                }
                BuiltinWidgetType.NOTIFICATIONS -> true
                BuiltinWidgetType.APP_DRAWER -> true
                BuiltinWidgetType.MEDIA_PLAYER -> {
                    val cfg = bw.config as? BuiltinWidgetConfig.MediaPlayer
                        ?: BuiltinWidgetConfig.MediaPlayer()
                    mediaNotifications.isNotEmpty() || cfg.showWhenIdle || isResizing
                }
            }
        }
    }
    val visibleBuiltinsById = remember(visibleBuiltins) {
        visibleBuiltins.associateBy { it.id }
    }
    val hasWeatherCalendarInHub = remember(visibleBuiltins) {
        visibleBuiltins.any { it.type == BuiltinWidgetType.WEATHER_CALENDAR }
    }

    val activeHubWidgets = remember(
        smartHub.smartHubWidgets,
        item.enabledHubWidgetIdsOverride,
        item.disabledSectionTokens
    ) {
        val overrideIds = item.enabledHubWidgetIdsOverride
        val base = if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHub.smartHubWidgets.filter { it.id in idSet }
        } else {
            smartHub.smartHubWidgets.filter { it.enabled }
        }
        if (item.disabledSectionTokens.isEmpty()) base
        else base.filterNot { SmartHubSectionKeys.forWidget(it.id) in item.disabledSectionTokens }
    }
    val rawActiveQuickContainers = remember(
        smartHub.containers,
        item.enabledContainerIdsOverride,
        item.disabledSectionTokens
    ) {
        val overrideIds = item.enabledContainerIdsOverride
        val base = if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHub.containers.filter { it.id in idSet }
        } else {
            smartHub.containers.filter { it.enabled }
        }
        if (item.disabledSectionTokens.isEmpty()) base
        else base.filterNot { SmartHubSectionKeys.forContainer(it.id) in item.disabledSectionTokens }
    }
    val rawSectionOrder = item.sectionOrderOverride ?: smartHub.launcherState.settings.smartHubSectionOrder
    val orderedHubSectionTokens = remember(
        rawSectionOrder,
        rawActiveQuickContainers,
        activeHubWidgets,
        visibleBuiltins
    ) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = rawSectionOrder,
            containerIds = rawActiveQuickContainers.map { it.id },
            widgetIds = activeHubWidgets.map { it.id },
            builtinIds = visibleBuiltins.map { it.id }
        )
    }
    val activeQuickContainers = remember(rawActiveQuickContainers, orderedHubSectionTokens) {
        val byId = rawActiveQuickContainers.associateBy { it.id }
        orderedHubSectionTokens.mapNotNull { tok ->
            SmartHubSectionKeys.containerIdFrom(tok)?.let { byId[it] }
        }
    }
    val isHubStarted = LocalIsLauncherStarted.current
    var smartHubNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isHubStarted, activeQuickContainers.isNotEmpty()) {
        if (activeQuickContainers.isEmpty()) return@LaunchedEffect
        smartHubNowMillis = System.currentTimeMillis()
        if (!isHubStarted) return@LaunchedEffect
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay()
            val waitMs = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(waitMs + 500L)
            smartHubNowMillis = System.currentTimeMillis()
        }
    }
    val earlierHubExcludedKeys = remember(
        item,
        pageIndex,
        pageSmartHubs,
        smartHub.containers,
        smartHub.smartHubWidgets,
        smartHub.smartHubBuiltins,
        smartHub.launcherState,
        smartHub.allApps,
        smartHub.notifiedAppKeys,
        smartHubNowMillis
    ) {
        resolveEarlierHubExcludedTokens(
            targetHub = item,
            pageSmartHubs = pageSmartHubs,
            bridge = smartHub,
            nowMillis = smartHubNowMillis,
            allPages = smartHub.launcherState.pages,
            targetPageIndex = pageIndex
        )
    }
    val resolvedQuickContainerItems = remember(
        activeQuickContainers,
        smartHub.containers,
        smartHub.launcherState,
        smartHub.allApps,
        smartHub.notifiedAppKeys,
        earlierHubExcludedKeys,
        item.hideHomeItems,
        smartHubNowMillis
    ) {
        resolveAllSmartHubContainers(
            activeContainers = activeQuickContainers,
            bridge = smartHub,
            nowMillis = smartHubNowMillis,
            baseExcludedKeys = earlierHubExcludedKeys,
            alwaysExcludeHomeItems = item.hideHomeItems
        )
    }
    val visibleQuickContainersById = remember(activeQuickContainers, resolvedQuickContainerItems) {
        activeQuickContainers
            .filter { !resolvedQuickContainerItems[it.id].isNullOrEmpty() }
            .associateBy { it.id }
    }
    val activeHubWidgetsById = remember(activeHubWidgets) {
        activeHubWidgets.associateBy { it.id }
    }

    val resolvedNotifsList = remember(
        item.id,
        visibleBuiltins,
        effectiveBehavior,
        notifications,
        hasActiveMediaPlayerOnPage,
        onDismissNotification,
        onClearAllClearable
    ) {
        visibleBuiltins
            .filter { it.type == BuiltinWidgetType.NOTIFICATIONS }
            .map { bw ->
                resolveSmartHubNotifBuiltin(
                    cardId = item.id,
                    widget = bw,
                    baseBehavior = effectiveBehavior,
                    notifications = notifications,
                    hasSiblingMediaPlayer = hasActiveMediaPlayerOnPage,
                    onDismissNotification = onDismissNotification,
                    onClearAllClearable = onClearAllClearable
                )
            }
    }
    val resolvedNotifsById = remember(resolvedNotifsList) {
        resolvedNotifsList.associateBy { it.widget.id }
    }

    val onLongPressSection: (String) -> Unit = { sectionToken ->
        smartHub.onLongPressSmartHubContainer(item.id, sectionToken)
    }
    val hasFloatingSearch = false
    val floatingBottomPad = 4.dp
    val hideOuterBackground = effectiveHideOuterBackground
    val showFrostedFrame = !hideOuterBackground && palette.isTransparentTheme && behavior.showWidgetBorders
    val showWidgetBorder = !hideOuterBackground &&
        behavior.showWidgetBorders &&
        !palette.isTransparentTheme &&
        palette.cardSurface.alpha > 0.02f
    val hubPalette = remember(palette, hideOuterBackground, behavior.showWidgetBorders) {
        resolveSmartHubContentPalette(
            palette = palette,
            hideOuterBackground = hideOuterBackground,
            showWidgetBorders = behavior.showWidgetBorders
        )
    }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    val outerSizeModifier = modifier.fillMaxSize()
    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, behavior.textScalePercent) {
        val factor = behavior.textScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ) / 100f
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }
    val innerPadDp = if (hideOuterBackground) {
        0.dp
    } else {
        behavior.cardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ).dp
    }
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val containerSpacingDp = behavior.containerSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
        NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
    ).dp

    val hubSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val hubSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val isEditingSmartHubCanvas = !smartHub.editingSmartHubWidgetId.isNullOrBlank()
    val hubGesturesEnabled = !isResizing &&
        !isEditingSmartHubCanvas &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)

    val parentBlurRenderState = LocalWallpaperBlurRenderState.current
    val smartHubBlurRenderState = remember(effectiveBlurBackground, parentBlurRenderState) {
        if (effectiveBlurBackground) {
            parentBlurRenderState
        } else {
            WallpaperBlurRenderState(progressProvider = { 1f })
        }
    }
    val outerCardHasFrame = !isResizing && !hideOuterBackground && (
        showFrostedFrame ||
            (palette.isTransparentTheme && effectiveBlurBackground && smartHubBlurRenderState.isEnabled) ||
            (!palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f)
    )
    val showOuterFrameBox = isResizing || outerCardHasFrame
    val outerCardBlurred = outerCardHasFrame && effectiveBlurBackground && smartHubBlurRenderState.current != null
    var cardInnerHeightPx by remember(item.id) { mutableIntStateOf(0) }
    var pinnedBlockHeightPx by remember(item.id) { mutableIntStateOf(0) }
    var pinnedBottomBlockHeightPx by remember(item.id) { mutableIntStateOf(0) }
    var emptyPlaceholderHeightPx by remember(item.id) { mutableIntStateOf(0) }
    val fitOuterHeightPxState = remember(item.id) { mutableIntStateOf(Int.MAX_VALUE) }
    val latestPageScrollOffsetFromCardTopPx by rememberUpdatedState(pageScrollOffsetFromCardTopPx)

    BoxWithConstraints(modifier = outerSizeModifier) {
        val cardMaxHeightDp = maxHeight
        val resolvedViewportHeightDp = if (visibleViewportHeightDp != Dp.Unspecified) {
            visibleViewportHeightDp
        } else {
            LocalConfiguration.current.screenHeightDp.dp
        }
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalNotificationTextDensityApplied provides true,
            LocalWallpaperBlurRenderState provides smartHubBlurRenderState,
            LocalParentHasWallpaperBlur provides outerCardBlurred,
            LocalLauncherPalette provides hubPalette,
            LocalSmartHubBehavior provides effectiveBehavior
        ) {
            val stickyFrameVpPx = with(baseDensity) { resolvedViewportHeightDp.toPx() }
            val outerRadiusPx = with(baseDensity) { outerRadius.toPx() }
            val stickyFrameOuterPadPx = with(baseDensity) {
                (if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                    LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                    LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                ).dp).toPx()
            }
            if (showOuterFrameBox) {
                SmartHubOuterFrameBox(
                    palette = palette,
                    outerShape = outerShape,
                    isResizing = isResizing,
                    isOnScrollableHomePage = isOnScrollableHomePage,
                    outerPaddingDp = outerPaddingDp,
                    outerCardHasFrame = outerCardHasFrame,
                    showFrostedFrame = showFrostedFrame,
                    showWidgetBorder = showWidgetBorder,
                    hubGesturesEnabled = hubGesturesEnabled,
                    hubSwipeDragThresholdPx = hubSwipeDragThresholdPx,
                    stickyFrameVpPx = stickyFrameVpPx,
                    stickyFrameOuterPadPx = stickyFrameOuterPadPx,
                    baseDensity = baseDensity,
                    pageScrollOffsetFromCardTopPx = pageScrollOffsetFromCardTopPx,
                    contentHeightPxProvider = { fitOuterHeightPxState.intValue },
                    onSwipeUpHome = behavior.onSwipeUpHome,
                    onSwipeDownHome = behavior.onSwipeDownHome
                )
            }
            val outerClipCache = remember(item.id) { DynamicClipShapeCache() }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                        ).dp
                    )
                    .graphicsLayer {
                        if (!showOuterFrameBox) {
                            clip = false
                        } else {
                            val slotTotalH = size.height + stickyFrameOuterPadPx * 2f
                            val fitH = if (isResizing) slotTotalH else fitOuterHeightPxState.intValue.toFloat()
                            val effectiveTotalH = if (fitH > 0f && fitH < slotTotalH) fitH else slotTotalH
                            val effectiveContentBottom = (effectiveTotalH - stickyFrameOuterPadPx * 2f).coerceIn(0f, size.height)
                            if (!isOnScrollableHomePage || isResizing || effectiveTotalH <= stickyFrameVpPx) {
                                clip = true
                                shape = if (effectiveContentBottom >= size.height - 0.5f) {
                                    outerShape
                                } else {
                                    outerClipCache.get(
                                        topPx = 0f,
                                        bottomPx = effectiveContentBottom,
                                        cornerRadiusPx = outerRadiusPx
                                    )
                                }
                            } else {
                                val scrollPast = latestPageScrollOffsetFromCardTopPx()
                                val visTop = scrollPast.coerceIn(0f, effectiveTotalH)
                                val visBottom = (scrollPast + stickyFrameVpPx).coerceIn(visTop, effectiveTotalH)
                                val clipTop = visTop.coerceIn(0f, effectiveContentBottom)
                                val clipBottom = (visBottom - stickyFrameOuterPadPx * 2f).coerceIn(clipTop, effectiveContentBottom)
                                clip = true
                                shape = if (clipTop <= 0.5f && clipBottom >= size.height - 0.5f) {
                                    outerShape
                                } else {
                                    outerClipCache.get(
                                        topPx = clipTop,
                                        bottomPx = clipBottom,
                                        cornerRadiusPx = outerRadiusPx
                                    )
                                }
                            }
                        }
                    }
                    .padding(innerPadDp)
                    .onSizeChanged { sz ->
                        if (cardInnerHeightPx != sz.height) cardInnerHeightPx = sz.height
                    }
            ) {
                val cardContext = LocalContext.current
                val isLauncherStarted = LocalIsLauncherStarted.current
                val autoCollapseExpandedByBuiltinId = remember(item.id) { mutableStateMapOf<String, Boolean>() }

                fun isNotifExpanded(resolved: SmartHubResolvedNotifBuiltin): Boolean = when {
                    !resolved.showHeader -> true
                    resolved.autoCollapse -> autoCollapseExpandedByBuiltinId[resolved.widget.id] == true
                    else -> NotificationUiRuntimeStore.isCardExpanded(cardContext, resolved.runtimeKey)
                }

                SmartHubBuiltinNotifRuntimeEffects(
                    hubId = item.id,
                    resolvedNotifs = resolvedNotifsList,
                    isLauncherStarted = isLauncherStarted,
                    hasNotificationAccess = hasNotificationAccess,
                    autoCollapseExpandedByBuiltinId = autoCollapseExpandedByBuiltinId,
                    isNotifExpanded = ::isNotifExpanded
                )

                LaunchedEffect(notifications, item.id) {
                    NotificationUiRuntimeStore.pruneInactiveConversations(notifications.mapTo(HashSet()) { it.key })
                    NotificationUiRuntimeStore.pruneInactiveAppGroups(item.id, notifications.mapTo(HashSet()) { it.packageName })
                }

                var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }

                val pinnedTopBlockTokens = remember(
                    orderedHubSectionTokens,
                    visibleBuiltinsById,
                    visibleQuickContainersById,
                    activeHubWidgetsById
                ) {
                    orderedHubSectionTokens.filter { tok ->
                        when {
                            SmartHubSectionKeys.builtinIdFrom(tok) != null ->
                                visibleBuiltinsById[SmartHubSectionKeys.builtinIdFrom(tok)]?.pinnedAtTop == true
                            SmartHubSectionKeys.containerIdFrom(tok) != null ->
                                visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.effectivePinPosition == SmartHubPinPosition.TOP
                            SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                                activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.pinnedAtTop == true
                            else -> false
                        }
                    }
                }

                val pinnedBottomBlockTokens = remember(
                    orderedHubSectionTokens,
                    visibleQuickContainersById
                ) {
                    orderedHubSectionTokens.filter { tok ->
                        SmartHubSectionKeys.containerIdFrom(tok)?.let { cid ->
                            visibleQuickContainersById[cid]?.effectivePinPosition == SmartHubPinPosition.BOTTOM
                        } == true
                    }
                }

                val scrollableSectionTokens = remember(
                    orderedHubSectionTokens,
                    visibleBuiltinsById,
                    visibleQuickContainersById,
                    activeHubWidgetsById
                ) {
                    orderedHubSectionTokens.filter { tok ->
                        when {
                            SmartHubSectionKeys.builtinIdFrom(tok) != null ->
                                visibleBuiltinsById[SmartHubSectionKeys.builtinIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                            SmartHubSectionKeys.containerIdFrom(tok) != null ->
                                visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.effectivePinPosition == SmartHubPinPosition.NONE
                            SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                                activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                            else -> false
                        }
                    }
                }

                val hasLazyListItems = scrollableSectionTokens.isNotEmpty()
                val notifListState = rememberLazyListState()
                val pinnedScrollStates = remember(item.id) { mutableStateMapOf<String, LazyListState>() }
                val notifListScope = rememberCoroutineScope()

                val lazyIndexBySectionToken = remember(
                    scrollableSectionTokens,
                    visibleBuiltinsById,
                    resolvedNotifsById,
                    visibleQuickContainersById,
                    activeHubWidgetsById
                ) {
                    val map = HashMap<String, Int>()
                    var idx = 0
                    scrollableSectionTokens.forEach { tok ->
                        val bid = SmartHubSectionKeys.builtinIdFrom(tok)
                        val emitsItem = when {
                            bid != null -> {
                                val bw = visibleBuiltinsById[bid]
                                bw != null && (bw.type != BuiltinWidgetType.NOTIFICATIONS || bid in resolvedNotifsById)
                            }
                            SmartHubSectionKeys.containerIdFrom(tok) != null ->
                                visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)] != null
                            SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                                activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)] != null
                            else -> false
                        }
                        if (emitsItem) {
                            map[tok] = idx
                            idx++
                        }
                    }
                    map
                }

                val onToggleNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Unit = { resolved ->
                    val expanding = !isNotifExpanded(resolved)
                    if (expanding) {
                        NotificationUiRuntimeStore.markNotificationsSeen(resolved.containerNotifications)
                    }
                    if (resolved.autoCollapse) {
                        autoCollapseExpandedByBuiltinId[resolved.widget.id] = expanding
                    } else {
                        NotificationUiRuntimeStore.setCardExpanded(cardContext, resolved.runtimeKey, expanding)
                    }
                    if (expanding && !resolved.widget.pinnedAtTop) {
                        val targetIdx = lazyIndexBySectionToken[resolved.sectionToken]
                        if (targetIdx != null) {
                            notifListScope.launch {
                                withFrameNanos { }
                                withFrameNanos { }
                                notifListState.animateScrollToItem(targetIdx)
                            }
                        }
                    }
                }

                val onExpandSectionIfCollapsed: (String) -> Unit = { sectionToken ->
                    val bid = SmartHubSectionKeys.builtinIdFrom(sectionToken)
                    val resolved = bid?.let { resolvedNotifsById[it] }
                    if (resolved != null && !isNotifExpanded(resolved)) {
                        onToggleNotifExpanded(resolved)
                    }
                }

                val onOpenNotificationForBuiltin: (SmartHubResolvedNotifBuiltin, ActiveNotificationItem) -> Unit = { resolved, notif ->
                    if (resolved.autoCollapse) {
                        autoCollapseExpandedByBuiltinId[resolved.widget.id] = false
                    }
                    onOpenNotification(notif)
                }

                val pinnedNotifsExpanded = resolvedNotifsList.any { it.widget.pinnedAtTop && isNotifExpanded(it) }
                val hasAnyScrollableList = hasLazyListItems || pinnedNotifsExpanded
                DisposableEffect(
                    item.id,
                    hasAnyScrollableList,
                    notifListState,
                    notifListScope,
                    behavior.onRegisterScrollController,
                    behavior.onUnregisterScrollController
                ) {
                    if (hasAnyScrollableList) {
                        behavior.onRegisterScrollController?.invoke(
                            item.id,
                            {
                                notifListState.firstVisibleItemIndex > 0 ||
                                    notifListState.firstVisibleItemScrollOffset > 0 ||
                                    pinnedScrollStates.values.any { st ->
                                        st.firstVisibleItemIndex > 0 || st.firstVisibleItemScrollOffset > 0
                                    }
                            },
                            {
                                notifListScope.launch {
                                    if (notifListState.firstVisibleItemIndex > 0 || notifListState.firstVisibleItemScrollOffset > 0) {
                                        notifListState.animateScrollToItem(0)
                                    }
                                    pinnedScrollStates.values.forEach { st ->
                                        if (st.firstVisibleItemIndex > 0 || st.firstVisibleItemScrollOffset > 0) {
                                            st.animateScrollToItem(0)
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        behavior.onUnregisterScrollController?.invoke(item.id)
                    }
                    onDispose {
                        behavior.onUnregisterScrollController?.invoke(item.id)
                    }
                }

                val otherPinnedHeightsPx = remember(item.id) { mutableStateMapOf<String, Int>() }
                val pinnedNotifHeaderHeightsPx = remember(item.id) { mutableStateMapOf<String, Int>() }
                val bottomNaturalHeightPx by remember(notifListState) {
                    derivedStateOf {
                        val info = notifListState.layoutInfo
                        if (info.totalItemsCount == 0) {
                            0
                        } else if (info.visibleItemsInfo.isEmpty()) {
                            Int.MAX_VALUE
                        } else if (
                            !notifListState.canScrollForward &&
                            notifListState.firstVisibleItemIndex == 0 &&
                            notifListState.firstVisibleItemScrollOffset == 0
                        ) {
                            val last = info.visibleItemsInfo.last()
                            last.offset + last.size + info.afterContentPadding
                        } else {
                            Int.MAX_VALUE
                        }
                    }
                }

                val outerPadDpVal = if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                    LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                    LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                ).dp
                val notifContainerPadH = 6.dp
                val notifContainerPadV = 5.dp
                val notifContainerGapDp = maxOf(itemSpacingDp, 4.dp)

                val pinnedNotifBuiltins = remember(pinnedTopBlockTokens, resolvedNotifsById) {
                    pinnedTopBlockTokens.mapNotNull { tok ->
                        SmartHubSectionKeys.builtinIdFrom(tok)?.let { resolvedNotifsById[it] }
                    }
                }
                var otherPinnedSumPx = 0
                for (tok in pinnedTopBlockTokens) {
                    val bid = SmartHubSectionKeys.builtinIdFrom(tok)
                    if (bid == null || bid !in resolvedNotifsById) {
                        otherPinnedSumPx += otherPinnedHeightsPx[tok] ?: 0
                    }
                }
                val pinnedNotifHeaderSumPx = pinnedNotifBuiltins.sumOf { r ->
                    if (r.showHeader) pinnedNotifHeaderHeightsPx[r.widget.id] ?: 0 else 0
                }
                val pinnedSpacingCount = (pinnedTopBlockTokens.size - 1).coerceAtLeast(0) +
                    (if (hasLazyListItems) 1 else 0)
                val notifCardExtraChromeDp = pinnedNotifBuiltins.fold(0.dp) { acc, r ->
                    acc + (notifContainerPadV * 2) +
                        (if (r.showHeader && isNotifExpanded(r)) notifContainerGapDp else 0.dp)
                }
                val pinnedBottomReserveDp = if (pinnedBottomBlockTokens.isNotEmpty() && pinnedBottomBlockHeightPx > 0) {
                    with(baseDensity) { pinnedBottomBlockHeightPx.toDp() } +
                        if (hasLazyListItems || pinnedTopBlockTokens.isNotEmpty()) containerSpacingDp else 0.dp
                } else {
                    0.dp
                }
                val fixedAboveListsDp = (outerPadDpVal * 2) + (innerPadDp * 2) +
                    notifCardExtraChromeDp +
                    with(baseDensity) { (otherPinnedSumPx + pinnedNotifHeaderSumPx).toDp() } +
                    (containerSpacingDp * pinnedSpacingCount) +
                    pinnedBottomReserveDp
                val effectiveViewportDp = minOf(cardMaxHeightDp, resolvedViewportHeightDp)
                val availableInViewportDp = (effectiveViewportDp - fixedAboveListsDp).coerceAtLeast(0.dp)
                val pinnedNotifMaxHeightDp = if (!hasLazyListItems) {
                    availableInViewportDp
                } else {
                    val defaultBottomReserve = minOf(
                        (availableInViewportDp * 0.30f).coerceAtLeast(minOf(108.dp, availableInViewportDp * 0.45f)),
                        availableInViewportDp
                    )
                    val bottomNeededDp = if (bottomNaturalHeightPx == Int.MAX_VALUE) {
                        defaultBottomReserve
                    } else {
                        with(baseDensity) { bottomNaturalHeightPx.toDp() } + 4.dp
                    }
                    val effectiveBottomReserve = minOf(bottomNeededDp, defaultBottomReserve)
                    (availableInViewportDp - effectiveBottomReserve).coerceAtLeast(0.dp)
                }

                val outerPadPxInt = with(baseDensity) { outerPadDpVal.toPx() }.roundToInt()
                val innerPadPxInt = with(baseDensity) { innerPadDp.toPx() }.roundToInt()
                val containerSpacingPxInt = with(baseDensity) { containerSpacingDp.toPx() }.roundToInt()
                val pinnedBottomExtraPx = if (pinnedBottomBlockTokens.isNotEmpty()) {
                    if (pinnedBottomBlockHeightPx <= 0) -1
                    else pinnedBottomBlockHeightPx + if (hasLazyListItems || pinnedTopBlockTokens.isNotEmpty()) containerSpacingPxInt else 0
                } else {
                    0
                }
                val rawFitFrameHeightPx = when {
                    isResizing || !outerCardHasFrame || pinnedBottomBlockTokens.isNotEmpty() || pinnedBottomExtraPx < 0 -> Int.MAX_VALUE
                    visibleBuiltins.isEmpty() && visibleQuickContainersById.isEmpty() && activeHubWidgetsById.isEmpty() -> {
                        if (emptyPlaceholderHeightPx > 0) {
                            (outerPadPxInt * 2) + (innerPadPxInt * 2) + emptyPlaceholderHeightPx
                        } else {
                            Int.MAX_VALUE
                        }
                    }
                    hasLazyListItems -> {
                        if (bottomNaturalHeightPx == Int.MAX_VALUE || bottomNaturalHeightPx <= 0) {
                            Int.MAX_VALUE
                        } else if (pinnedTopBlockTokens.isNotEmpty()) {
                            if (pinnedBlockHeightPx <= 0) {
                                Int.MAX_VALUE
                            } else {
                                (outerPadPxInt * 2) + (innerPadPxInt * 2) +
                                    pinnedBlockHeightPx + containerSpacingPxInt + bottomNaturalHeightPx + pinnedBottomExtraPx
                            }
                        } else {
                            (outerPadPxInt * 2) + (innerPadPxInt * 2) + bottomNaturalHeightPx + pinnedBottomExtraPx
                        }
                    }
                    pinnedTopBlockTokens.isNotEmpty() -> {
                        val hasExpandedPinnedNotif = pinnedNotifBuiltins.any { isNotifExpanded(it) }
                        val hasPinnedAppDrawer = pinnedTopBlockTokens.any { tok ->
                            SmartHubSectionKeys.builtinIdFrom(tok)?.let {
                                visibleBuiltinsById[it]?.type == BuiltinWidgetType.APP_DRAWER
                            } == true
                        }
                        if (hasExpandedPinnedNotif || hasPinnedAppDrawer) {
                            Int.MAX_VALUE
                        } else {
                            val measuredSum = otherPinnedSumPx + pinnedNotifHeaderSumPx
                            if (measuredSum > 0) {
                                with(baseDensity) { fixedAboveListsDp.toPx() }.roundToInt()
                            } else {
                                Int.MAX_VALUE
                            }
                        }
                    }
                    pinnedBottomBlockTokens.isNotEmpty() -> {
                        (outerPadPxInt * 2) + (innerPadPxInt * 2) + pinnedBottomBlockHeightPx
                    }
                    else -> Int.MAX_VALUE
                }
                SideEffect {
                    if (fitOuterHeightPxState.intValue != rawFitFrameHeightPx) {
                        fitOuterHeightPxState.intValue = rawFitFrameHeightPx
                    }
                }

                val notifCardShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
                val notifCardProvidesBlur = LocalParentHasWallpaperBlur.current || LocalWallpaperBlurRenderState.current.current != null
                val notifPadVPx = with(baseDensity) { notifContainerPadV.toPx() }.roundToInt()

                val computeHeaderStickyOffsetPx: () -> Int = {
                    if (!isOnScrollableHomePage || isResizing || pinnedTopBlockTokens.isEmpty()) {
                        0
                    } else {
                        val scrolledPast = latestPageScrollOffsetFromCardTopPx()
                        if (scrolledPast <= 0f) {
                            0
                        } else {
                            val maxTravel = (cardInnerHeightPx - pinnedBlockHeightPx).coerceAtLeast(0)
                            scrolledPast.roundToInt().coerceIn(0, maxTravel)
                        }
                    }
                }

                if (pinnedTopBlockTokens.isNotEmpty()) {
                    SmartHubPinnedTopSectionsBlock(
                        item = item,
                        pinnedTopBlockTokens = pinnedTopBlockTokens,
                        hasLazyListItems = hasLazyListItems,
                        hasPinnedBottomItems = pinnedBottomBlockTokens.isNotEmpty(),
                        containerSpacingDp = containerSpacingDp,
                        itemSpacingDp = itemSpacingDp,
                        floatingBottomPad = floatingBottomPad,
                        innerRadius = innerRadius,
                        notifCardShape = notifCardShape,
                        notifContainerPadH = notifContainerPadH,
                        notifContainerPadV = notifContainerPadV,
                        notifContainerGapDp = notifContainerGapDp,
                        notifCardProvidesBlur = notifCardProvidesBlur,
                        hubPalette = hubPalette,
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
                        visibleBuiltinsById = visibleBuiltinsById,
                        resolvedNotifsById = resolvedNotifsById,
                        mediaNotifications = mediaNotifications,
                        visibleQuickContainersById = visibleQuickContainersById,
                        resolvedQuickContainerItems = resolvedQuickContainerItems,
                        activeHubWidgetsById = activeHubWidgetsById,
                        smartHub = smartHub,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        smartHubAppDrawerHeightDp = smartHubAppDrawerHeightDp,
                        effectiveViewportDp = effectiveViewportDp,
                        hasNotificationAccess = hasNotificationAccess,
                        hasWeatherCalendarInHub = hasWeatherCalendarInHub,
                        hiddenOngoingCount = hiddenOngoingCount,
                        behavior = behavior,
                        showCloseButton = showCloseButton,
                        closeButtonOnLeft = closeButtonOnLeft,
                        isResizing = isResizing,
                        isEditingSmartHubCanvas = isEditingSmartHubCanvas,
                        hubGesturesEnabled = hubGesturesEnabled,
                        hubSwipeDragThresholdPx = hubSwipeDragThresholdPx,
                        hubSwipeFlingThresholdPx = hubSwipeFlingThresholdPx,
                        pinnedNotifMaxHeightDp = pinnedNotifMaxHeightDp,
                        pinnedScrollStates = pinnedScrollStates,
                        otherPinnedHeightsPx = otherPinnedHeightsPx,
                        pinnedNotifHeaderHeightsPx = pinnedNotifHeaderHeightsPx,
                        computeHeaderStickyOffsetPx = computeHeaderStickyOffsetPx,
                        onPinnedBlockHeightChange = { h ->
                            if (pinnedBlockHeightPx != h) pinnedBlockHeightPx = h
                        },
                        isNotifExpanded = ::isNotifExpanded,
                        onToggleNotifExpanded = onToggleNotifExpanded,
                        onSwipeDownHome = { latestSwipeDownHome?.invoke() },
                        onSwipeUpHome = { latestSwipeUpHome?.invoke() },
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenNotificationForBuiltin = onOpenNotificationForBuiltin,
                        onTriggerAction = onTriggerAction,
                        onSendDirectReply = onSendDirectReply,
                        onDismissNotification = onDismissNotification,
                        onSelectMenuNotification = { menuNotification = it },
                        onLongPressSection = onLongPressSection
                    )
                }

                if (hasLazyListItems) {
                    val parentBlurScrollCtx = LocalWallpaperBlurScrollContext.current
                    val hubListBlurScrollCtx = remember(parentBlurScrollCtx, notifListState, hideOuterBackground) {
                        if (parentBlurScrollCtx != null && hideOuterBackground) {
                            WallpaperBlurScrollContext(
                                windowOrigin = parentBlurScrollCtx.windowOrigin,
                                scrollOffsetYPx = {
                                    parentBlurScrollCtx.scrollOffsetYPx() +
                                        notifListState.firstVisibleItemIndex * 10_000f +
                                        notifListState.firstVisibleItemScrollOffset.toFloat()
                                },
                                pagerOffsetPx = parentBlurScrollCtx.pagerOffsetPx,
                                isScrolling = {
                                    parentBlurScrollCtx.isScrolling() || notifListState.isScrollInProgress
                                }
                            )
                        } else {
                            parentBlurScrollCtx
                        }
                    }
                    CompositionLocalProvider(LocalWallpaperBlurScrollContext provides hubListBlurScrollCtx) {
                    SmartHubScrollableSectionsColumn(
                        item = item,
                        scrollableSectionTokens = scrollableSectionTokens,
                        pinnedTopBlockTokens = pinnedTopBlockTokens,
                        visibleBuiltinsById = visibleBuiltinsById,
                        resolvedNotifsById = resolvedNotifsById,
                        mediaNotifications = mediaNotifications,
                        visibleQuickContainersById = visibleQuickContainersById,
                        resolvedQuickContainerItems = resolvedQuickContainerItems,
                        activeHubWidgetsById = activeHubWidgetsById,
                        smartHub = smartHub,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        notifListState = notifListState,
                        notifListScope = notifListScope,
                        hubPalette = hubPalette,
                        cardInnerHeightPx = cardInnerHeightPx,
                        effectiveViewportDp = effectiveViewportDp,
                        availableInViewportDp = availableInViewportDp,
                        smartHubAppDrawerHeightDp = smartHubAppDrawerHeightDp,
                        containerSpacingDp = containerSpacingDp,
                        itemSpacingDp = itemSpacingDp,
                        floatingBottomPad = floatingBottomPad,
                        innerRadius = innerRadius,
                        notifCardShape = notifCardShape,
                        notifContainerPadH = notifContainerPadH,
                        notifContainerPadV = notifContainerPadV,
                        notifContainerGapDp = notifContainerGapDp,
                        notifPadVPx = notifPadVPx,
                        notifCardProvidesBlur = notifCardProvidesBlur,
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
                        hasNotificationAccess = hasNotificationAccess,
                        hasWeatherCalendarInHub = hasWeatherCalendarInHub,
                        hiddenOngoingCount = hiddenOngoingCount,
                        behavior = behavior,
                        showCloseButton = showCloseButton,
                        closeButtonOnLeft = closeButtonOnLeft,
                        isResizing = isResizing,
                        isOnScrollableHomePage = isOnScrollableHomePage,
                        isEditingSmartHubCanvas = isEditingSmartHubCanvas,
                        hubGesturesEnabled = hubGesturesEnabled,
                        hubSwipeDragThresholdPx = hubSwipeDragThresholdPx,
                        hubSwipeFlingThresholdPx = hubSwipeFlingThresholdPx,
                        computeHeaderStickyOffsetPx = computeHeaderStickyOffsetPx,
                        pageScrollOffsetFromCardTopPx = pageScrollOffsetFromCardTopPx,
                        onSwipeUpHome = behavior.onSwipeUpHome,
                        onSwipeDownHome = behavior.onSwipeDownHome,
                        isNotifExpanded = ::isNotifExpanded,
                        onToggleNotifExpanded = onToggleNotifExpanded,
                        onExpandSectionIfCollapsed = onExpandSectionIfCollapsed,
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenNotificationForBuiltin = onOpenNotificationForBuiltin,
                        onTriggerAction = onTriggerAction,
                        onSendDirectReply = onSendDirectReply,
                        onDismissNotification = onDismissNotification,
                        onSelectMenuNotification = { menuNotification = it },
                        onLongPressSection = onLongPressSection
                    )
                    }
                } else if (visibleBuiltins.isEmpty() && visibleQuickContainersById.isEmpty() && activeHubWidgetsById.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (emptyPlaceholderHeightPx != sz.height) emptyPlaceholderHeightPx = sz.height
                            }
                    ) {
                        SmartHubEmptyPlaceholderCard(
                            innerRadius = innerRadius,
                            hideOuterBackground = hideOuterBackground,
                            hasFloatingSearch = hasFloatingSearch,
                            palette = palette,
                            hubPalette = hubPalette,
                            onLongPressCard = onLongPressCard
                        )
                    }
                }

                if (pinnedBottomBlockTokens.isNotEmpty()) {
                    SmartHubPinnedBottomSectionsBlock(
                        item = item,
                        pinnedBottomBlockTokens = pinnedBottomBlockTokens,
                        hasSectionsAbove = hasLazyListItems || pinnedTopBlockTokens.isNotEmpty(),
                        containerSpacingDp = containerSpacingDp,
                        innerRadius = innerRadius,
                        visibleQuickContainersById = visibleQuickContainersById,
                        resolvedQuickContainerItems = resolvedQuickContainerItems,
                        smartHub = smartHub,
                        onPinnedBottomHeightChange = { h ->
                            if (pinnedBottomBlockHeightPx != h) pinnedBottomBlockHeightPx = h
                        },
                        onLongPressSection = onLongPressSection
                    )
                }

                menuNotification?.let { selected ->
                    val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
                    CompositionLocalProvider(LocalLauncherPalette provides palette) {
                        NotificationItemOptionsDialog(
                            notification = liveSelected,
                            onDismiss = { menuNotification = null },
                            onOpenNotification = {
                                menuNotification = null
                                onOpenNotification(liveSelected)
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
                        DragPayload.HomeSmartHub(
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
