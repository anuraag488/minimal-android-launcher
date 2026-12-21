package com.anu.launcher.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.SmartHubSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import kotlin.math.roundToInt
import android.appwidget.AppWidgetManager
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.ui.graphics.graphicsLayer
import com.anu.launcher.ui.theme.WallpaperBlurRenderState

/**
 * Built-in Home Screen Smart Hub container component.
 * Hosts Weather & Calendar, Notifications, embedded App Drawer, Quick Containers,
 * and 3rd-party Free-Grid Canvas widgets inside a single resizable Home card.
 */
@Composable
fun BuiltInSmartHubCard(
    item: HomeItem.SmartHub,
    pageIndex: Int,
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
    val effectiveShowNotifications = item.showNotificationsOverride ?: behavior.showNotifications
    val effectivePinNotifications = item.pinNotificationsOverride ?: behavior.pinNotificationsAtTop
    val effectiveShowHeader = item.showHeaderOverride ?: behavior.showNotificationsHeader
    val effectiveShowWeatherCalendar = item.showWeatherCalendarOverride ?: behavior.showWeatherCalendarInSmartHub
    val effectiveShowAppDrawer = item.showAppDrawerOverride ?: smartHub.launcherState.settings.showAppDrawerInSmartHub
    val smartHubAppDrawerHeightDp = smartHub.launcherState.settings.smartHubAppDrawerHeightDp
    val effectivePinWeatherCalendar = item.pinWeatherCalendarOverride ?: behavior.pinWeatherCalendarAtTop
    val effectiveHideOuterBackground = item.hideBackgroundOverride ?: behavior.hideBackground
    val effectiveBlurBackground = item.blurBackgroundOverride ?: behavior.blurBackground
    val effectiveSearchPosition = item.searchPositionOverride ?: smartHub.searchPosition
    val effectiveIncludePackages = item.notificationIncludePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = item.notificationExcludePackagesOverride ?: behavior.excludePackages
    val effectiveGroupByApp = item.groupNotificationsOverride ?: behavior.groupNotificationsByApp
    val effectiveMaxVisibleCount = item.maxVisibleCountOverride ?: behavior.maxVisibleCount
    val effectiveBehavior = remember(
        behavior,
        effectiveShowNotifications,
        effectivePinNotifications,
        effectiveShowHeader,
        effectiveShowWeatherCalendar,
        effectivePinWeatherCalendar,
        effectiveHideOuterBackground,
        effectiveBlurBackground,
        effectiveIncludePackages,
        effectiveExcludePackages,
        effectiveGroupByApp,
        effectiveMaxVisibleCount
    ) {
        behavior.copy(
            showNotifications = effectiveShowNotifications,
            pinNotificationsAtTop = effectivePinNotifications,
            showNotificationsHeader = effectiveShowHeader,
            showWeatherCalendarInSmartHub = effectiveShowWeatherCalendar,
            pinWeatherCalendarAtTop = effectivePinWeatherCalendar,
            hideBackground = effectiveHideOuterBackground,
            blurBackground = effectiveBlurBackground,
            includePackages = effectiveIncludePackages,
            excludePackages = effectiveExcludePackages,
            groupNotificationsByApp = effectiveGroupByApp,
            maxVisibleCount = effectiveMaxVisibleCount
        )
    }
    val activeHubWidgets = remember(smartHub.smartHubWidgets, item.enabledHubWidgetIdsOverride) {
        val overrideIds = item.enabledHubWidgetIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHub.smartHubWidgets.filter { it.id in idSet }
        } else {
            smartHub.smartHubWidgets.filter { it.enabled }
        }
    }
    val rawActiveQuickContainers = remember(smartHub.containers, item.enabledContainerIdsOverride) {
        val overrideIds = item.enabledContainerIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHub.containers.filter { it.id in idSet }
        } else {
            smartHub.containers.filter { it.enabled }
        }
    }
    val rawSectionOrder = item.sectionOrderOverride ?: smartHub.launcherState.settings.smartHubSectionOrder
    val orderedHubSectionTokens = remember(
        rawSectionOrder,
        rawActiveQuickContainers,
        activeHubWidgets
    ) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = rawSectionOrder,
            containerIds = rawActiveQuickContainers.map { it.id },
            widgetIds = activeHubWidgets.map { it.id }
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
    val resolvedQuickContainerItems = remember(
        activeQuickContainers,
        smartHub.containers,
        smartHub.launcherState,
        smartHub.allApps,
        smartHub.notifiedAppKeys,
        smartHubNowMillis
    ) {
        resolveAllSmartHubContainers(activeQuickContainers, smartHub, nowMillis = smartHubNowMillis)
    }
    val visibleQuickContainersById = remember(activeQuickContainers, resolvedQuickContainerItems) {
        activeQuickContainers
            .filter { !resolvedQuickContainerItems[it.id].isNullOrEmpty() }
            .associateBy { it.id }
    }
    val activeHubWidgetsById = remember(activeHubWidgets) {
        activeHubWidgets.associateBy { it.id }
    }
    val onLongPressSection: (String) -> Unit = { sectionToken ->
        smartHub.onLongPressSmartHubContainer(item.id, sectionToken)
    }
    val hasFloatingSearch = effectiveSearchPosition != SmartHubSearchPosition.OFF && !isResizing
    val floatingBottomPad = if (hasFloatingSearch) 54.dp else 4.dp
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
    val onClearContainerNotifications: () -> Unit = {
        if (hasPackageFilter) {
            clearableKeys.forEach(onDismissNotification)
        } else {
            onClearAllClearable()
        }
    }
    val unseenContainerCount = containerNotifications.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val outerSizeModifier = modifier.fillMaxSize()

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = RoundedCornerShape(outerRadius)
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
    val maxVisibleCap = effectiveBehavior.maxVisibleCount.coerceIn(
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
    val groupedSlots = remember(displayedNotifications, effectiveBehavior.groupNotificationsByApp) {
        if (!effectiveBehavior.groupNotificationsByApp) {
            displayedNotifications.map { NotificationDisplaySlot.Single(it) }
        } else {
            buildNotificationDisplaySlots(displayedNotifications)
        }
    }
    val truncatedCount = (containerNotifications.size - displayedNotifications.size).coerceAtLeast(0)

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
                onSwipeUpHome = behavior.onSwipeUpHome,
                onSwipeDownHome = behavior.onSwipeDownHome
            )
        }
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
                .graphicsLayer {
                    if (!showOuterFrameBox) {
                        clip = false
                    } else if (!isOnScrollableHomePage || isResizing || (size.height + stickyFrameOuterPadPx * 2f) <= stickyFrameVpPx) {
                        clip = true
                        shape = outerShape
                    } else {
                        val totalCardH = size.height + stickyFrameOuterPadPx * 2f
                        val scrollPast = latestPageScrollOffsetFromCardTopPx()
                        val visTop = scrollPast.coerceIn(0f, totalCardH)
                        val visBottom = (scrollPast + stickyFrameVpPx).coerceIn(visTop, totalCardH)
                        val clipTop = visTop.coerceIn(0f, size.height)
                        val clipBottom = (visBottom - stickyFrameOuterPadPx * 2f).coerceIn(clipTop, size.height)
                        clip = true
                        shape = DynamicClippedRoundedRectShape(
                            topPx = clipTop,
                            bottomPx = clipBottom,
                            cornerRadiusPx = outerRadiusPx
                        )
                    }
                }
                .padding(innerPadDp)
                .onSizeChanged { sz ->
                    if (cardInnerHeightPx != sz.height) cardInnerHeightPx = sz.height
                }
        ) {
            val cardContext = LocalContext.current
            val showNotificationsSection = effectiveShowNotifications
            val pinWeatherCalendar = effectivePinWeatherCalendar
            val showHeaderRow = effectiveShowHeader
            val autoCollapseNotifications = behavior.autoCollapseWhenEmpty && showHeaderRow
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
            var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }
            val hasTopSections = effectiveShowWeatherCalendar && (showWeather || showCalendar)

            val effectiveExpanded = showNotificationsSection && notificationsExpanded
            LaunchedEffect(
                isLauncherStarted,
                effectiveExpanded,
                hasNotificationAccess,
                groupedSlots
            ) {
                if (isLauncherStarted && effectiveExpanded && hasNotificationAccess) {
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
            val pinNotificationsAtTop = effectivePinNotifications
            val showPinnedNotificationsBlock = showNotificationsSection &&
                pinNotificationsAtTop &&
                (showHeaderRow || effectiveExpanded)

            val pinnedTopBlockTokens = remember(
                orderedHubSectionTokens,
                hasTopSections,
                pinWeatherCalendar,
                showPinnedNotificationsBlock,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                orderedHubSectionTokens.filter { tok ->
                    when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> hasTopSections && pinWeatherCalendar
                        tok == SmartHubSectionKeys.NOTIFICATIONS -> showPinnedNotificationsBlock
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.pinnedAtTop == true
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.pinnedAtTop == true
                        else -> false
                    }
                }
            }

            val scrollableSectionTokens = remember(
                orderedHubSectionTokens,
                hasTopSections,
                effectiveShowAppDrawer,
                pinWeatherCalendar,
                pinNotificationsAtTop,
                showNotificationsSection,
                showHeaderRow,
                effectiveExpanded,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                orderedHubSectionTokens.filter { tok ->
                    when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> hasTopSections && !pinWeatherCalendar
                        tok == SmartHubSectionKeys.NOTIFICATIONS ->
                            showNotificationsSection && !pinNotificationsAtTop && (showHeaderRow || effectiveExpanded)
                        tok == SmartHubSectionKeys.APP_DRAWER -> effectiveShowAppDrawer
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                        else -> false
                    }
                }
            }

            val hasLazyListItems = scrollableSectionTokens.isNotEmpty()
            val notifListState = rememberLazyListState()
            val pinnedNotifListState = rememberLazyListState()
            val notifListScope = rememberCoroutineScope()
            val notifHeaderLazyIndex = remember(
                scrollableSectionTokens,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                var idx = 0
                for (tok in scrollableSectionTokens) {
                    if (tok == SmartHubSectionKeys.NOTIFICATIONS) {
                        return@remember idx
                    }
                    val emitsItem = when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> true
                        tok == SmartHubSectionKeys.APP_DRAWER -> true
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)] != null
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)] != null
                        else -> false
                    }
                    if (emitsItem) idx++
                }
                -1
            }
            val onToggleNotificationsExpanded: () -> Unit = {
                val expanding = !notificationsExpanded
                if (expanding) {
                    NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications)
                }
                if (autoCollapseNotifications) {
                    autoCollapseNotifExpanded = expanding
                } else {
                    NotificationUiRuntimeStore.setCardExpanded(cardContext, item.id, expanding)
                }
                if (expanding && !pinNotificationsAtTop && notifHeaderLazyIndex >= 0) {
                    notifListScope.launch {
                        withFrameNanos { }
                        withFrameNanos { }
                        notifListState.animateScrollToItem(notifHeaderLazyIndex)
                    }
                }
            }

            val hasAnyScrollableList = hasLazyListItems || (showPinnedNotificationsBlock && effectiveExpanded)
            DisposableEffect(
                item.id,
                hasAnyScrollableList,
                notifListState,
                pinnedNotifListState,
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
                                pinnedNotifListState.firstVisibleItemIndex > 0 ||
                                pinnedNotifListState.firstVisibleItemScrollOffset > 0
                        },
                        {
                            notifListScope.launch {
                                if (notifListState.firstVisibleItemIndex > 0 || notifListState.firstVisibleItemScrollOffset > 0) {
                                    notifListState.animateScrollToItem(0)
                                }
                                if (pinnedNotifListState.firstVisibleItemIndex > 0 || pinnedNotifListState.firstVisibleItemScrollOffset > 0) {
                                    pinnedNotifListState.animateScrollToItem(0)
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

            val pinnedNotifTracker = remember { BoundaryOverscrollTracker() }
            val pinnedNotifBoundarySwipe = rememberBoundaryOverscrollConnection(
                tracker = pinnedNotifTracker,
                enableDown = hubGesturesEnabled,
                dragThresholdPx = hubSwipeDragThresholdPx,
                flingThresholdPx = hubSwipeFlingThresholdPx,
                isAtTop = {
                    pinnedNotifListState.firstVisibleItemIndex == 0 &&
                        pinnedNotifListState.firstVisibleItemScrollOffset == 0
                },
                isAtBottom = { !hasLazyListItems && !pinnedNotifListState.canScrollForward },
                onSwipeDown = { latestSwipeDownHome?.invoke() },
                onSwipeUp = { if (!hasLazyListItems) latestSwipeUpHome?.invoke() }
            )
            val otherPinnedHeightsPx = remember(item.id) { mutableStateMapOf<String, Int>() }
            var notifHeaderHeightPx by remember(item.id) { mutableIntStateOf(0) }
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
            val otherPinnedSumPx = pinnedTopBlockTokens
                .filter { it != SmartHubSectionKeys.NOTIFICATIONS }
                .sumOf { otherPinnedHeightsPx[it] ?: 0 }
            val pinnedSpacingCount = (pinnedTopBlockTokens.size - 1).coerceAtLeast(0) +
                (if (hasLazyListItems) 1 else 0)
            val notifCardExtraChromeDp = if (showPinnedNotificationsBlock) {
                (notifContainerPadV * 2) + (if (showHeaderRow && effectiveExpanded) notifContainerGapDp else 0.dp)
            } else {
                0.dp
            }
            val fixedAboveListsDp = (outerPadDpVal * 2) + (innerPadDp * 2) +
                notifCardExtraChromeDp +
                with(baseDensity) { (otherPinnedSumPx + if (showHeaderRow) notifHeaderHeightPx else 0).toDp() } +
                (containerSpacingDp * pinnedSpacingCount)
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

            // Unified Notifications container card styling (matches Quick Containers & Weather/Calendar)
            val notifCardShape = RoundedCornerShape(innerRadius)
            val highlightCollapsedNotifCard = hasNotificationAccess && unseenContainerCount > 0 && !effectiveExpanded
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
                    containerSpacingDp = containerSpacingDp,
                    itemSpacingDp = itemSpacingDp,
                    floatingBottomPad = floatingBottomPad,
                    innerRadius = innerRadius,
                    notifCardShape = notifCardShape,
                    notifContainerPadH = notifContainerPadH,
                    notifContainerPadV = notifContainerPadV,
                    notifContainerGapDp = notifContainerGapDp,
                    highlightCollapsedNotifCard = highlightCollapsedNotifCard,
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
                    visibleQuickContainersById = visibleQuickContainersById,
                    resolvedQuickContainerItems = resolvedQuickContainerItems,
                    activeHubWidgetsById = activeHubWidgetsById,
                    smartHub = smartHub,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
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
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    isResizing = isResizing,
                    isEditingSmartHubCanvas = isEditingSmartHubCanvas,
                    hubGesturesEnabled = hubGesturesEnabled,
                    pinnedNotifMaxHeightDp = pinnedNotifMaxHeightDp,
                    pinnedNotifListState = pinnedNotifListState,
                    pinnedNotifTracker = pinnedNotifTracker,
                    pinnedNotifBoundarySwipe = pinnedNotifBoundarySwipe,
                    otherPinnedHeightsPx = otherPinnedHeightsPx,
                    computeHeaderStickyOffsetPx = computeHeaderStickyOffsetPx,
                    onPinnedBlockHeightChange = { h ->
                        if (pinnedBlockHeightPx != h) pinnedBlockHeightPx = h
                    },
                    onNotifHeaderHeightChange = { h ->
                        if (notifHeaderHeightPx != h) notifHeaderHeightPx = h
                    },
                    onToggleNotificationsExpanded = onToggleNotificationsExpanded,
                    onClearContainerNotifications = onClearContainerNotifications,
                    onRequestNotificationAccess = onRequestNotificationAccess,
                    onOpenNotificationWithAutoCollapse = onOpenNotificationWithAutoCollapse,
                    onTriggerAction = onTriggerAction,
                    onSendDirectReply = onSendDirectReply,
                    onDismissNotification = onDismissNotification,
                    onSelectMenuNotification = { menuNotification = it },
                    onLongPressSection = onLongPressSection
                )
            }

            if (hasLazyListItems) {
                SmartHubScrollableSectionsColumn(
                    item = item,
                    scrollableSectionTokens = scrollableSectionTokens,
                    pinnedTopBlockTokens = pinnedTopBlockTokens,
                    visibleQuickContainersById = visibleQuickContainersById,
                    resolvedQuickContainerItems = resolvedQuickContainerItems,
                    activeHubWidgetsById = activeHubWidgetsById,
                    smartHub = smartHub,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    notifListState = notifListState,
                    notifListScope = notifListScope,
                    hubPalette = hubPalette,
                    baseDensity = baseDensity,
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
                    highlightCollapsedNotifCard = highlightCollapsedNotifCard,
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
                    showHeaderRow = showHeaderRow,
                    notificationsExpanded = notificationsExpanded,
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
                    onToggleNotificationsExpanded = onToggleNotificationsExpanded,
                    onClearContainerNotifications = onClearContainerNotifications,
                    onRequestNotificationAccess = onRequestNotificationAccess,
                    onOpenNotificationWithAutoCollapse = onOpenNotificationWithAutoCollapse,
                    onTriggerAction = onTriggerAction,
                    onSendDirectReply = onSendDirectReply,
                    onDismissNotification = onDismissNotification,
                    onSelectMenuNotification = { menuNotification = it },
                    onLongPressSection = onLongPressSection
                )
            } else if (!showNotificationsSection && !hasTopSections && !effectiveShowAppDrawer && visibleQuickContainersById.isEmpty() && activeHubWidgetsById.isEmpty()) {
                SmartHubEmptyPlaceholderCard(
                    innerRadius = innerRadius,
                    hideOuterBackground = hideOuterBackground,
                    hasFloatingSearch = hasFloatingSearch,
                    palette = palette,
                    hubPalette = hubPalette,
                    onLongPressCard = onLongPressCard
                )
            } else if (hasFloatingSearch && !(showPinnedNotificationsBlock && effectiveExpanded)) {
                Spacer(modifier = Modifier.height(50.dp))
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

        // Inline resize overlay: drag anywhere inside to move, drag 8 border handles to resize, tap ✓ or outside to finish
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
