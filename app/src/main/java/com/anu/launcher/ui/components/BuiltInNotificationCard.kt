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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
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
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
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

/**
 * Built-in Home Screen Smart Hub container component.
 * Hosts Weather & Calendar, Notifications, embedded App Drawer, Quick Containers,
 * and 3rd-party Free-Grid Canvas widgets inside a single resizable Home card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInNotificationCard(
    item: HomeItem.NotificationCard,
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
    onStartDrag: (DragPayload.HomeNotificationCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationCardBehavior.current
    val quickHub = LocalNotificationCardQuickHubBridge.current
    val effectiveShowNotifications = item.showNotificationsOverride ?: behavior.showNotifications
    val effectivePinNotifications = item.pinNotificationsOverride ?: behavior.pinNotificationsAtTop
    val effectiveShowCardHeader = item.showCardHeaderOverride ?: behavior.showCardHeader
    val effectiveShowWeatherCalendar = item.showWeatherCalendarOverride ?: behavior.showWeatherCalendarCard
    val effectiveShowAppDrawer = item.showAppDrawerOverride ?: quickHub.launcherState.settings.showAppDrawerInSmartHub
    val smartHubAppDrawerHeightDp = quickHub.launcherState.settings.smartHubAppDrawerHeightDp
    val effectivePinWeatherCalendar = item.pinWeatherCalendarOverride ?: behavior.pinWeatherCalendarAtTop
    val effectiveHideOuterBackground = item.hideCardBackgroundOverride ?: behavior.hideCardBackground
    val effectiveSearchPosition = item.searchPositionOverride ?: quickHub.searchPosition
    val effectiveIncludePackages = item.notificationIncludePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = item.notificationExcludePackagesOverride ?: behavior.excludePackages
    val effectiveGroupByApp = item.groupNotificationsOverride ?: behavior.groupNotificationsByApp
    val effectiveMaxVisibleCount = item.maxVisibleCountOverride ?: behavior.maxVisibleCount
    val effectiveBehavior = remember(
        behavior,
        effectiveShowNotifications,
        effectivePinNotifications,
        effectiveShowCardHeader,
        effectiveShowWeatherCalendar,
        effectivePinWeatherCalendar,
        effectiveHideOuterBackground,
        effectiveIncludePackages,
        effectiveExcludePackages,
        effectiveGroupByApp,
        effectiveMaxVisibleCount
    ) {
        behavior.copy(
            showNotifications = effectiveShowNotifications,
            pinNotificationsAtTop = effectivePinNotifications,
            showCardHeader = effectiveShowCardHeader,
            showWeatherCalendarCard = effectiveShowWeatherCalendar,
            pinWeatherCalendarAtTop = effectivePinWeatherCalendar,
            hideCardBackground = effectiveHideOuterBackground,
            includePackages = effectiveIncludePackages,
            excludePackages = effectiveExcludePackages,
            groupNotificationsByApp = effectiveGroupByApp,
            maxVisibleCount = effectiveMaxVisibleCount
        )
    }
    val activeHubWidgets = remember(quickHub.smartHubWidgets, item.enabledHubWidgetIdsOverride) {
        val overrideIds = item.enabledHubWidgetIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            quickHub.smartHubWidgets.filter { it.id in idSet }
        } else {
            quickHub.smartHubWidgets.filter { it.enabled }
        }
    }
    val rawActiveQuickContainers = remember(quickHub.containers, item.enabledContainerIdsOverride) {
        val overrideIds = item.enabledContainerIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            quickHub.containers.filter { it.id in idSet }
        } else {
            quickHub.containers.filter { it.enabled }
        }
    }
    val rawSectionOrder = item.sectionOrderOverride ?: quickHub.launcherState.settings.smartHubSectionOrder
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
    var quickHubNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isHubStarted, activeQuickContainers.isNotEmpty()) {
        if (activeQuickContainers.isEmpty()) return@LaunchedEffect
        quickHubNowMillis = System.currentTimeMillis()
        if (!isHubStarted) return@LaunchedEffect
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay()
            val waitMs = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(waitMs + 500L)
            quickHubNowMillis = System.currentTimeMillis()
        }
    }
    val resolvedQuickContainerItems = remember(
        activeQuickContainers,
        quickHub.containers,
        quickHub.launcherState,
        quickHub.allApps,
        quickHub.notifiedAppKeys,
        quickHubNowMillis
    ) {
        resolveAllQuickHubContainers(activeQuickContainers, quickHub, nowMillis = quickHubNowMillis)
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
        quickHub.onLongPressSmartHubContainer(item.id, sectionToken)
    }
    val hasFloatingSearch = effectiveSearchPosition != NotificationCardSearchPosition.OFF && !isResizing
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
    val isEditingSmartHubCanvas = !quickHub.editingSmartHubWidgetId.isNullOrBlank()
    val hubGesturesEnabled = !isResizing &&
        !isEditingSmartHubCanvas &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)

    val outerCardHasFrame = !isResizing && !hideOuterBackground && (
        showFrostedFrame || (!palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f)
    )
    val showOuterFrameBox = isResizing || outerCardHasFrame
    val outerCardBlurred = outerCardHasFrame && LocalWallpaperBlurRenderState.current.current != null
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
            LocalParentHasWallpaperBlur provides outerCardBlurred,
            LocalLauncherPalette provides hubPalette,
            LocalNotificationCardBehavior provides effectiveBehavior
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
            val showHeaderRow = effectiveShowCardHeader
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

            val pinnedNotifTracker = remember { NotifHubBoundarySwipeTracker() }
            val pinnedNotifBoundarySwipe = rememberNotifHubBoundarySwipeConnection(
                tracker = pinnedNotifTracker,
                enabled = hubGesturesEnabled,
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
                                    SmartHubCanvasCard(
                                        hubWidget = hubWidget,
                                        bridge = quickHub,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        cardCornerRadius = innerRadius,
                                        cardId = item.id,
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
                                        }
                                    )
                            }
                        }
                        }
                    }
                }
            }

            // Unified layout: pinned Smart Hub sections stay sticky at the top of the visible viewport
            // (both when scrolling inside Smart Hub and when scrolling vertically on a scrollable Home page).
            if (pinnedTopBlockTokens.isNotEmpty()) {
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
                            if (pinnedBlockHeightPx != sz.height) pinnedBlockHeightPx = sz.height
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
                                                    if (notifHeaderHeightPx != sz.height) {
                                                        notifHeaderHeightPx = sz.height
                                                    }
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
                                                onSelectMenuNotification = { menuNotification = it },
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

            if (hasLazyListItems) {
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
                    val collapsedTrayShape = RoundedCornerShape(innerRadius)
                    val trayMaxHeightDp = (effectiveViewportDp * 0.34f).coerceIn(84.dp, 180.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(3.5f)
                            .offset { IntOffset(0, computeCollapsedTrayStickyOffsetPx()) }
                            .onSizeChanged { sz ->
                                if (collapsedTrayHeightPx != sz.height) collapsedTrayHeightPx = sz.height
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
                                                onSelectMenuNotification = { menuNotification = it },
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
                                            SmartHubCanvasCard(
                                                hubWidget = hubWidget,
                                                bridge = quickHub,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                cardCornerRadius = innerRadius,
                                                cardId = item.id,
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
                                                stickyScrollPastTopPx = widgetStickyScroll
                                            )
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            } else if (!showNotificationsSection && !hasTopSections && !effectiveShowAppDrawer && visibleQuickContainersById.isEmpty() && activeHubWidgetsById.isEmpty()) {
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

        // Pure Option 2 resize overlay: drag anywhere inside to move, drag 8 border handles to resize, tap ✓ or outside to finish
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
                        DragPayload.HomeNotificationCard(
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

private data class SmartHubScrolledCollapsedHeader(
    val lazyIndex: Int,
    val sectionToken: String,
    val title: String,
    val iconRes: Int,
    val unseenCount: Int = 0
)

private data class DynamicClippedRoundedRectShape(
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
