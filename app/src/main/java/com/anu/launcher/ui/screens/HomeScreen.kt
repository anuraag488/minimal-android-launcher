package com.anu.launcher.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.BuiltInAppDrawerCard
import com.anu.launcher.ui.components.BuiltInNotificationCard
import com.anu.launcher.ui.components.BuiltInNotificationsWidgetCard
import com.anu.launcher.ui.components.BuiltInWeatherCalendarWidgetCard
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.GridWidgetCard
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.ui.components.LocalNotificationCardQuickHubBridge
import com.anu.launcher.ui.components.NotificationCardFloatingSearchCluster

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: LauncherState,
    pagerState: PagerState,
    allApps: List<AppInfo> = emptyList(),
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    weatherState: WeatherUiState,
    hasCalendarPermission: Boolean,
    upcomingCalendarEvents: List<UpcomingCalendarEvent>,
    resizingWidgetId: String?,
    isEditingSmartHubCanvas: Boolean = false,
    draggedHomeItemId: String?,
    hoverTarget: HoverTarget?,
    isDropTargetActive: Boolean,
    isDragActive: Boolean,
    dragPositionY: Float? = null,
    onRegisterGridBounds: (pageIndex: Int, rect: Rect) -> Unit,
    onRegisterPageScrollY: (pageIndex: Int, scrollY: Float) -> Unit = { _, _ -> },
    onRegisterPageScrollController: (pageId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit = { _, _, _ -> },
    onUnregisterPageScrollController: (pageId: String) -> Unit = {},
    onRegisterTileBounds: (pageIndex: Int, itemId: String, rect: Rect) -> Unit,
    onUnregisterTileBounds: (pageIndex: Int, itemId: String) -> Unit,
    onDoubleTapEmptySpace: () -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onSwipeUpHome: () -> Unit,
    onSwipeDownHome: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartHomeDrag: (DragPayload, Offset) -> Unit,
    onHomeDragDelta: (Offset) -> Unit,
    onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelHomeDrag: () -> Unit,
    onLongPressWidget: (String) -> Unit,
    onFinishResizeWidget: () -> Unit,
    onResizeWidgetRect: (itemId: String, newRect: GridRect) -> Boolean,
    onRebindHomeWidgetClick: (HomeItem.Widget) -> Unit,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearableNotifications: () -> Unit,
    onClickFolderInWidget: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    onOpenPagesOverview: () -> Unit = {}
) {
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val palette = LocalLauncherPalette.current
    val notifiedAppKeys = LocalNotifiedAppKeys.current
    val appIconByPackage = remember(appsByKey) {
        appsByKey.values.associate { it.packageName to it.icon }
    }
    val isDoubleTapEnabled = state.settings.doubleTapHomeAction != HomeGestureAction.NONE
    val isSwipeUpEnabled = state.settings.swipeUpHomeAction != HomeGestureAction.NONE
    val isSwipeDownEnabled = state.settings.swipeDownHomeAction != HomeGestureAction.NONE
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTapEmptySpace)
    val latestOnLongPressEmpty by rememberUpdatedState(onLongPressEmptySpace)
    val latestOnFinishResize by rememberUpdatedState(onFinishResizeWidget)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUpHome)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDownHome)
    val latestOnOpenPagesOverview by rememberUpdatedState(onOpenPagesOverview)
    val latestDragPosY by rememberUpdatedState(dragPositionY)
    val pinchHaptic = LocalHapticFeedback.current
    var lastPagerScrollEndMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) {
            lastPagerScrollEndMs = SystemClock.uptimeMillis()
        }
    }
    val isWidgetLongPressSuppressed: () -> Boolean = {
        pagerState.isScrollInProgress || (SystemClock.uptimeMillis() - lastPagerScrollEndMs) < 250L
    }
    val guardedOnLongPressWidget: (String) -> Unit = { widgetId ->
        if (!isWidgetLongPressSuppressed()) {
            onLongPressWidget(widgetId)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to palette.homeScrimTop,
                        0.28f to palette.homeScrimCenter,
                        0.76f to palette.homeScrimCenter,
                        1.0f to palette.homeScrimBottom
                    )
                )
            )
            .then(
                if (isDropTargetActive) {
                    Modifier.border(
                        width = 3.dp,
                        color = palette.primary.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(24.dp)
                    )
                } else {
                    Modifier
                }
            )
            .pointerInput(resizingWidgetId, isDragActive, isEditingSmartHubCanvas, density) {
                val minPinchDeltaPx = with(density) { 46.dp.toPx() }
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var initialSpan = -1f
                    var triggered = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (!triggered &&
                            pressed.size >= 2 &&
                            !isDragActive &&
                            resizingWidgetId == null &&
                            !isEditingSmartHubCanvas
                        ) {
                            val span = (pressed[0].position - pressed[1].position).getDistance()
                            if (initialSpan < 0f) {
                                if (span > minPinchDeltaPx) {
                                    initialSpan = span
                                }
                            } else if (span < initialSpan * 0.72f && (initialSpan - span) >= minPinchDeltaPx) {
                                triggered = true
                                pressed.forEach { it.consume() }
                                pinchHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnOpenPagesOverview()
                            }
                        } else if (pressed.size < 2) {
                            initialSpan = -1f
                        }
                    }
                }
            }
            .pointerInput(resizingWidgetId, isDragActive, isDoubleTapEnabled) {
                detectTapGestures(
                    onDoubleTap = if (isDoubleTapEnabled && resizingWidgetId == null && !isDragActive) {
                        { latestOnDoubleTap() }
                    } else {
                        null
                    },
                    onTap = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (resizingWidgetId != null) {
                            latestOnFinishResize()
                        }
                    },
                    onLongPress = {
                        if (resizingWidgetId != null) {
                            latestOnFinishResize()
                        } else if (!isDragActive) {
                            latestOnLongPressEmpty()
                        }
                    }
                )
            }
            .pointerInput(isDragActive, resizingWidgetId, isSwipeUpEnabled, isSwipeDownEnabled, density) {
                if (!isSwipeUpEnabled && !isSwipeDownEnabled) return@pointerInput
                val swipeThresholdPx = with(density) { 48.dp.toPx() }
                var accumulatedUp = 0f
                var accumulatedDown = 0f
                var triggeredInGesture = false
                detectVerticalDragGestures(
                    onDragStart = {
                        accumulatedUp = 0f
                        accumulatedDown = 0f
                        triggeredInGesture = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (triggeredInGesture || isDragActive || resizingWidgetId != null) {
                            return@detectVerticalDragGestures
                        }
                        if (dragAmount < 0f && isSwipeUpEnabled) {
                            accumulatedDown = 0f
                            accumulatedUp += -dragAmount
                            if (accumulatedUp >= swipeThresholdPx) {
                                triggeredInGesture = true
                                accumulatedUp = 0f
                                latestOnSwipeUp()
                            }
                        } else if (dragAmount > 0f && isSwipeDownEnabled) {
                            accumulatedUp = 0f
                            accumulatedDown += dragAmount
                            if (accumulatedDown >= swipeThresholdPx) {
                                triggeredInGesture = true
                                accumulatedDown = 0f
                                latestOnSwipeDown()
                            }
                        }
                    }
                )
            }
            .systemBarsPadding()
    ) {
        val pagerHorizMarginPx = with(density) { state.settings.homeHorizontalMarginDp.dp.toPx() }
        val pagerVertMarginPx = with(density) { state.settings.homeVerticalMarginDp.dp.toPx() }
        val pagerHasIndicator = state.settings.showPageIndicator && state.pages.size > 1
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                key = { index -> state.pages.getOrNull(index)?.id ?: index },
                beyondViewportPageCount = when {
                    isDragActive -> state.pages.size.coerceAtLeast(1)
                    state.pages.size <= 3 -> (state.pages.size - 1).coerceAtLeast(1)
                    else -> 1
                },
                userScrollEnabled = state.pages.size > 1 && !isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val pb = coords.boundsInRoot()
                        val gridRect = Rect(
                            left = pb.left + pagerHorizMarginPx,
                            top = pb.top + pagerVertMarginPx,
                            right = (pb.right - pagerHorizMarginPx).coerceAtLeast(pb.left + pagerHorizMarginPx + 1f),
                            bottom = (pb.bottom - if (pagerHasIndicator) 0f else pagerVertMarginPx).coerceAtLeast(pb.top + pagerVertMarginPx + 1f)
                        )
                        onRegisterGridBounds(-1, gridRect)
                    }
            ) { pageIndex ->
                val page = state.pages.getOrNull(pageIndex) ?: return@HorizontalPager

                val homeHorizontalMargin = state.settings.homeHorizontalMarginDp.dp
                val homeVerticalMargin = state.settings.homeVerticalMarginDp.dp
                val tilePadding = state.settings.iconTilePaddingDp.dp
                val tileLabelGap = (tilePadding * 0.6f + 2.dp).coerceIn(2.dp, 7.dp)
                val showIndicatorRow = state.settings.showPageIndicator && state.pages.size > 1

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = homeHorizontalMargin,
                            end = homeHorizontalMargin,
                            top = homeVerticalMargin,
                            bottom = if (showIndicatorRow) 0.dp else homeVerticalMargin
                        )
                ) {
                    val pageScrollState = key(page.id) { rememberScrollState() }
                    val pageScope = rememberCoroutineScope()
                    val viewportHolder = remember(page.id) { HomeViewportBoundsHolder() }
                    val pageBoundaryTracker = remember(page.id) { HomePageBoundarySwipeTracker() }
                    val pageSwipeThresholdPx = with(density) { 48.dp.toPx() }
                    val edgeScrollZonePx = with(density) { 64.dp.toPx() }
                    val edgeScrollStepPx = with(density) { 14.dp.toPx() }

                    LaunchedEffect(
                        page.verticalScrollEnabled,
                        isDropTargetActive,
                        pagerState.currentPage == pageIndex
                    ) {
                        if (!page.verticalScrollEnabled || !isDropTargetActive || pagerState.currentPage != pageIndex) {
                            return@LaunchedEffect
                        }
                        while (true) {
                            val y = latestDragPosY
                            val vp = viewportHolder.rect
                            if (y != null && vp != null) {
                                when {
                                    y > vp.bottom - edgeScrollZonePx && pageScrollState.canScrollForward ->
                                        pageScrollState.scrollBy(edgeScrollStepPx)
                                    y < vp.top + edgeScrollZonePx && pageScrollState.canScrollBackward ->
                                        pageScrollState.scrollBy(-edgeScrollStepPx)
                                }
                            }
                            delay(16L)
                        }
                    }

                    val pageBoundaryNestedScroll = remember(
                        page.id,
                        pageScrollState,
                        pageBoundaryTracker,
                        isSwipeUpEnabled,
                        isSwipeDownEnabled,
                        isDragActive,
                        resizingWidgetId,
                        pageSwipeThresholdPx
                    ) {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                if (source != NestedScrollSource.UserInput || isDragActive || resizingWidgetId != null) {
                                    pageBoundaryTracker.invalidate()
                                    return Offset.Zero
                                }
                                if (available.y < -2f) {
                                    pageBoundaryTracker.movedUpDuringDown = true
                                    pageBoundaryTracker.pullDownAtTop = 0f
                                } else if (available.y > 2f) {
                                    pageBoundaryTracker.movedDownDuringUp = true
                                    pageBoundaryTracker.pullUpAtBottom = 0f
                                }
                                return Offset.Zero
                            }

                            override fun onPostScroll(
                                consumed: Offset,
                                available: Offset,
                                source: NestedScrollSource
                            ): Offset {
                                if (source != NestedScrollSource.UserInput || isDragActive || resizingWidgetId != null) {
                                    pageBoundaryTracker.invalidate()
                                    return Offset.Zero
                                }
                                if (consumed.y != 0f) {
                                    pageBoundaryTracker.consumedScroll = true
                                    pageBoundaryTracker.resetAccumulators()
                                    return Offset.Zero
                                }
                                if (pageBoundaryTracker.canTriggerDown() && available.y > 0f && isSwipeDownEnabled && pageScrollState.value == 0) {
                                    pageBoundaryTracker.pullDownAtTop += available.y
                                    if (pageBoundaryTracker.pullDownAtTop >= pageSwipeThresholdPx) {
                                        pageBoundaryTracker.invalidate()
                                        latestOnSwipeDown()
                                    }
                                } else if (pageBoundaryTracker.canTriggerUp() && available.y < 0f && isSwipeUpEnabled && !pageScrollState.canScrollForward) {
                                    pageBoundaryTracker.pullUpAtBottom += -available.y
                                    if (pageBoundaryTracker.pullUpAtBottom >= pageSwipeThresholdPx) {
                                        pageBoundaryTracker.invalidate()
                                        latestOnSwipeUp()
                                    }
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPreFling(available: Velocity): Velocity {
                                if (available.y <= 0f) {
                                    pageBoundaryTracker.movedUpDuringDown = true
                                    pageBoundaryTracker.pullDownAtTop = 0f
                                }
                                if (available.y >= 0f) {
                                    pageBoundaryTracker.movedDownDuringUp = true
                                    pageBoundaryTracker.pullUpAtBottom = 0f
                                }
                                return Velocity.Zero
                            }

                            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                                if (consumed.y == 0f && !isDragActive && resizingWidgetId == null) {
                                    val flingThresholdPx = pageSwipeThresholdPx * 11f
                                    val triggerDown = pageBoundaryTracker.canTriggerDown() &&
                                        isSwipeDownEnabled &&
                                        pageScrollState.value == 0 &&
                                        available.y > flingThresholdPx
                                    val triggerUp = !triggerDown &&
                                        pageBoundaryTracker.canTriggerUp() &&
                                        isSwipeUpEnabled &&
                                        !pageScrollState.canScrollForward &&
                                        available.y < -flingThresholdPx
                                    pageBoundaryTracker.invalidate()
                                    if (triggerDown) {
                                        latestOnSwipeDown()
                                    } else if (triggerUp) {
                                        latestOnSwipeUp()
                                    }
                                } else {
                                    pageBoundaryTracker.invalidate()
                                }
                                return Velocity.Zero
                            }
                        }
                    }

                    // Free-placement configurable grid with 0.5-cell sub-grid precision
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                viewportHolder.rect = bounds
                                onRegisterGridBounds(pageIndex, bounds)
                            }
                    ) {
                        val gridViewportHeightDp = maxHeight
                        val fullCols = state.settings.homeColumns
                        val fullRows = state.settings.homeRows
                        val showEditBuffer = !state.settings.lockLayoutEditing && (
                            (isDropTargetActive && pagerState.currentPage == pageIndex) ||
                                (resizingWidgetId != null && page.items.any { it.id == resizingWidgetId })
                            )
                        val canvasSubRows = state.pageCanvasSubRows(page, includeEditBuffer = showEditBuffer)
                        val canvasFullRows = (canvasSubRows / HomeGridConfig.SUBGRID_SCALE).coerceAtLeast(fullRows)
                        val cellWidthDp = maxWidth / fullCols
                        val cellHeightDp = maxHeight / fullRows
                        val subCellWidthDp = maxWidth / state.subColumns
                        val subCellHeightDp = maxHeight / state.subRows
                        val baseCanvasHeightDp = subCellHeightDp * canvasSubRows
                        val subCellWidthPx = with(density) { subCellWidthDp.toPx() }
                        val subCellHeightPx = with(density) { subCellHeightDp.toPx() }
                        val measuredNotifHeightsPx = remember(page.id) { mutableStateMapOf<String, Int>() }
                        val pushBelowActive = state.settings.notificationDynamicHeight &&
                            state.settings.notificationPushContentBelow &&
                            !isDragActive &&
                            resizingWidgetId == null
                        val notifCardsOnPage = remember(page.items) {
                            page.items.filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
                        }
                        fun computePushOffsetDp(target: HomeItem): Dp {
                            if (!pushBelowActive || notifCardsOnPage.isEmpty()) return 0.dp
                            var maxPushDownPx = 0f
                            var pullUpPx = 0f
                            var closestPullCardBottomRow = -1
                            notifCardsOnPage.forEach { card ->
                                if (card.id == target.id) return@forEach
                                val cardBottomRow = card.row + card.rowSpan
                                val horizOverlaps = target.col < (card.col + card.colSpan) &&
                                    (target.col + target.colSpan) > card.col
                                if (target.row >= cardBottomRow && horizOverlaps) {
                                    val measuredPx = measuredNotifHeightsPx[card.id]?.toFloat() ?: 0f
                                    if (measuredPx <= 0f) return@forEach
                                    // Find the closest item below this card in overlapping columns so an intentional
                                    // empty grid gap absorbs small expansion without pushing, while shrinking below
                                    // the card's nominal grid height pulls content below up to eliminate dead gaps.
                                    val firstRowBelow = page.items
                                        .asSequence()
                                        .filter { other ->
                                            other.id != card.id &&
                                                other.row >= cardBottomRow &&
                                                other.col < (card.col + card.colSpan) &&
                                                (other.col + other.colSpan) > card.col
                                        }
                                        .minOfOrNull { it.row }
                                        ?: cardBottomRow
                                    val nominalPx = subCellHeightPx * card.rowSpan
                                    val availableBeforePushPx = subCellHeightPx * (firstRowBelow - card.row)
                                    if (measuredPx > availableBeforePushPx) {
                                        val extra = measuredPx - availableBeforePushPx
                                        if (extra > maxPushDownPx) maxPushDownPx = extra
                                    } else if (measuredPx < nominalPx && cardBottomRow >= closestPullCardBottomRow) {
                                        closestPullCardBottomRow = cardBottomRow
                                        pullUpPx = measuredPx - nominalPx // negative: pulls below-content flush up
                                    }
                                }
                            }
                            val resolvedPx = if (maxPushDownPx > 0f) maxPushDownPx else pullUpPx
                            return with(density) { resolvedPx.toDp() }
                        }
                        val expandCanvasForDynamicNotif = state.settings.notificationDynamicHeight &&
                            !isDragActive &&
                            resizingWidgetId == null &&
                            (state.settings.notificationPushContentBelow || page.verticalScrollEnabled)
                        val extraCanvasPushDp = if (!expandCanvasForDynamicNotif || notifCardsOnPage.isEmpty()) {
                            0.dp
                        } else {
                            var maxBottomDp = baseCanvasHeightDp
                            page.items.forEach { itItem ->
                                val itemBottom = if (itItem is HomeItem.NotificationCard || itItem is HomeItem.NotificationsWidget) {
                                    val mPx = measuredNotifHeightsPx[itItem.id]?.toFloat() ?: 0f
                                    val hDp = if (mPx > 0f) with(density) { mPx.toDp() } else subCellHeightDp * itItem.rowSpan
                                    subCellHeightDp * itItem.row + hDp
                                } else {
                                    subCellHeightDp * (itItem.row + itItem.rowSpan) + computePushOffsetDp(itItem).coerceAtLeast(0.dp)
                                }
                                if (itemBottom > maxBottomDp) maxBottomDp = itemBottom
                            }
                            (maxBottomDp - baseCanvasHeightDp).coerceAtLeast(0.dp)
                        }
                        val animatedExtraCanvasDp by animateDpAsState(
                            targetValue = extraCanvasPushDp,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "home_push_canvas"
                        )
                        val canvasHeightDp = baseCanvasHeightDp + animatedExtraCanvasDp
                        val effectiveVerticalScroll = page.verticalScrollEnabled || animatedExtraCanvasDp > 2.dp
                        LaunchedEffect(effectiveVerticalScroll) {
                            if (!effectiveVerticalScroll && pageScrollState.value > 0) {
                                pageScrollState.scrollTo(0)
                            }
                        }
                        LaunchedEffect(pageIndex, effectiveVerticalScroll, pageScrollState.value) {
                            onRegisterPageScrollY(
                                pageIndex,
                                if (effectiveVerticalScroll) pageScrollState.value.toFloat() else 0f
                            )
                        }
                        DisposableEffect(pageIndex) {
                            onDispose { onRegisterPageScrollY(pageIndex, 0f) }
                        }
                        DisposableEffect(page.id, effectiveVerticalScroll, pageScrollState, pageScope) {
                            if (effectiveVerticalScroll) {
                                onRegisterPageScrollController(
                                    page.id,
                                    { pageScrollState.value > 0 },
                                    { pageScope.launch { pageScrollState.animateScrollTo(0) } }
                                )
                            } else {
                                onUnregisterPageScrollController(page.id)
                            }
                            onDispose {
                                onUnregisterPageScrollController(page.id)
                            }
                        }
                        val baseIconSize = (minOf(cellWidthDp, cellHeightDp) * 0.64f).coerceIn(32.dp, 60.dp)
                        val maxSafeIconSize = minOf(
                            cellWidthDp - (tilePadding * 2),
                            cellHeightDp - (tilePadding * 2 + tileLabelGap + 16.dp)
                        ).coerceAtLeast(24.dp)
                        val adaptiveIconSize = (baseIconSize * (state.settings.iconSizePercent / 100f))
                            .coerceIn(24.dp, minOf(96.dp, maxSafeIconSize))
                        val iconShape = state.settings.iconShape

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (effectiveVerticalScroll) {
                                        Modifier
                                            .pointerInput(pageBoundaryTracker, pageScrollState) {
                                                awaitEachGesture {
                                                    awaitFirstDown(
                                                        requireUnconsumed = false,
                                                        pass = PointerEventPass.Initial
                                                    )
                                                    pageBoundaryTracker.onTouchDown(
                                                        isRestingAtTop = pageScrollState.value == 0 && !pageScrollState.isScrollInProgress,
                                                        isRestingAtBottom = !pageScrollState.canScrollForward && !pageScrollState.isScrollInProgress
                                                    )
                                                }
                                            }
                                            .nestedScroll(pageBoundaryNestedScroll)
                                            .verticalScroll(
                                                state = pageScrollState,
                                                enabled = !isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(canvasHeightDp)
                        ) {
                        // Subtle grid cell guides while dragging over this page
                        if (isDropTargetActive && pagerState.currentPage == pageIndex) {
                            for (r in 0 until canvasFullRows) {
                                for (c in 0 until fullCols) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = cellWidthDp * c, y = cellHeightDp * r)
                                            .width(cellWidthDp)
                                            .height(cellHeightDp)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(0.5.dp, palette.homeTextPrimary.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (state.settings.subGridPositioning) {
                                            Box(
                                                modifier = Modifier
                                                    .size(3.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.homeTextPrimary.copy(alpha = 0.24f))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlighted target drop ghost snapped to sub-grid / grid cells
                        if (pagerState.currentPage == pageIndex && hoverTarget is HoverTarget.HomeGridSlot) {
                            val slot = hoverTarget.rect
                            val ghostColor = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.28f) else Color(0x44EF4444)
                            val ghostBorder = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.85f) else palette.danger
                            Box(
                                modifier = Modifier
                                    .offset(x = subCellWidthDp * slot.col, y = subCellHeightDp * slot.row)
                                    .width(subCellWidthDp * slot.colSpan)
                                    .height(subCellHeightDp * slot.rowSpan)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(ghostColor)
                                    .border(2.dp, ghostBorder, RoundedCornerShape(18.dp))
                            )
                        }

                        // Empty page hint
                        if (page.items.isEmpty() && !isDragActive) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (pageIndex == state.safePrimaryPageIndex) {
                                            "Long-press wallpaper for widgets, folders & settings"
                                        } else {
                                            "Page ${pageIndex + 1} is empty"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.homeTextPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = buildList {
                                            if (state.settings.swipeUpHomeAction != HomeGestureAction.NONE) {
                                                add("Swipe up: ${state.settings.swipeUpHomeAction.label}")
                                            }
                                            if (state.settings.swipeDownHomeAction != HomeGestureAction.NONE) {
                                                add("Swipe down: ${state.settings.swipeDownHomeAction.label}")
                                            }
                                            if (state.settings.doubleTapHomeAction != HomeGestureAction.NONE) {
                                                add("Double-tap: ${state.settings.doubleTapHomeAction.label}")
                                            }
                                            if (isEmpty()) add("Long-press icons for options")
                                        }.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.homeTextMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }

                        // Render all placed items at their exact (col, row, colSpan, rowSpan) plus any dynamic push offset
                        page.items.forEach { item ->
                            key(item.id) {
                                val targetPushDp = computePushOffsetDp(item)
                                val animatedPushDp by animateDpAsState(
                                    targetValue = targetPushDp,
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    label = "item_push_${item.id}"
                                )
                                val itemModifier = Modifier
                                    .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row + animatedPushDp)
                                    .width(subCellWidthDp * item.colSpan)
                                    .height(subCellHeightDp * item.rowSpan)

                                when (item) {
                                    is HomeItem.Widget -> {
                                        val isWidgetResizing = resizingWidgetId == item.id
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = itemModifier
                                                .zIndex(if (isWidgetResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            GridWidgetCard(
                                                widgetItem = item,
                                                pageIndex = pageIndex,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                isResizing = isWidgetResizing,
                                                paddingDp = when (item.removePadding) {
                                                    true -> 0
                                                    false -> state.settings.widgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                                                    null -> state.settings.widgetPaddingDp
                                                },
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = canvasSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                suppressLongPress = isWidgetLongPressSuppressed,
                                                onLongPressWidget = { guardedOnLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onRebindWidgetClick = { onRebindHomeWidgetClick(item) },
                                                onStartWidgetDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onWidgetDragDelta = onHomeDragDelta,
                                                onEndWidgetDrag = { onEndHomeDrag(false) },
                                                onCancelWidgetDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.AppShortcut -> {
                                        val app = appsByKey[item.appKey]
                                        if (app != null) {
                                            val isHighlighted =
                                                hoverTarget is HoverTarget.HomeApp && hoverTarget.itemId == item.id
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeApp(
                                                        itemId = item.id,
                                                        appKey = item.appKey,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    dragKey = item.id,
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = isHighlighted,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onLaunchApp(app)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    AppIconImage(app = app, size = adaptiveIconSize, iconShape = iconShape, showNotificationBadge = true)
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(app.label, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.FolderRef -> {
                                        val folder = state.resolveFolder(
                                            folderId = item.folderId,
                                            availableAppKeys = appsByKey.keys,
                                            notifiedAppKeys = notifiedAppKeys
                                        )
                                        if (folder != null) {
                                            val isHighlighted =
                                                hoverTarget is HoverTarget.HomeFolder && hoverTarget.itemId == item.id
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeFolder(
                                                        itemId = item.id,
                                                        folderId = folder.id,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    dragKey = item.id,
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = isHighlighted,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onFolderClick(folder)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    FolderPreviewIcon(
                                                        folder = folder,
                                                        appsByKey = appsByKey,
                                                        isLinked = state.isFolderLinked(folder.id),
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape,
                                                        pinnedShortcuts = state.pinnedShortcuts,
                                                        shortcutIcons = shortcutIcons,
                                                        cachedContacts = state.cachedContacts,
                                                        cachedContactPhotos = cachedContactPhotos,
                                                        showNotificationBadge = true
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(folder.name, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.NotificationCard -> {
                                        val isCardResizing = resizingWidgetId == item.id
                                        val useDynamic = state.settings.notificationDynamicHeight && !isCardResizing
                                        val isAutoMaxHeight = state.settings.notificationMaxHeightDp <= NotificationWidgetConfig.MAX_HEIGHT_AUTO
                                        val canExpandVertically = page.verticalScrollEnabled || state.settings.notificationPushContentBelow
                                        val pageMaxHeightDp = subCellHeightDp * state.pageMaxSubRows(page)
                                        val availableBelowDp = if (canExpandVertically) {
                                            if (isAutoMaxHeight) {
                                                maxOf(baseCanvasHeightDp, pageMaxHeightDp, 2400.dp)
                                            } else {
                                                state.settings.notificationMaxHeightDp.dp
                                            }
                                        } else {
                                            (baseCanvasHeightDp - (subCellHeightDp * item.row)).coerceAtLeast(120.dp)
                                        }
                                        val effectiveMaxHeightDp = if (isAutoMaxHeight) {
                                            availableBelowDp
                                        } else {
                                            minOf(state.settings.notificationMaxHeightDp.dp, availableBelowDp)
                                        }
                                        val allowUnboundedDynamic = useDynamic && canExpandVertically
                                        val cardTopPx = with(density) { (subCellHeightDp * item.row + animatedPushDp).toPx() }
                                        val cardContainerModifier = if (useDynamic) {
                                            Modifier
                                                .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row + animatedPushDp)
                                                .width(subCellWidthDp * item.colSpan)
                                                .wrapContentHeight(
                                                    align = Alignment.Top,
                                                    unbounded = allowUnboundedDynamic
                                                )
                                        } else {
                                            itemModifier
                                        }
                                        DisposableEffect(item.id) {
                                            onDispose {
                                                measuredNotifHeightsPx.remove(item.id)
                                            }
                                        }
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose {
                                                onUnregisterTileBounds(pageIndex, item.id)
                                            }
                                        }
                                        Box(
                                            modifier = cardContainerModifier
                                                .zIndex(if (isCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            BuiltInNotificationCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                notifications = notifications,
                                                hiddenOngoingCount = hiddenOngoingCount,
                                                hasNotificationAccess = hasNotificationAccess,
                                                isResizing = isCardResizing,
                                                isOnScrollableHomePage = effectiveVerticalScroll,
                                                visibleViewportHeightDp = gridViewportHeightDp,
                                                pageScrollOffsetFromCardTopPx = {
                                                    if (effectiveVerticalScroll) {
                                                        pageScrollState.value.toFloat() - cardTopPx
                                                    } else {
                                                        0f
                                                    }
                                                },
                                                showFloatingSearchInsideCard = false,
                                                dynamicHeight = state.settings.notificationDynamicHeight,
                                                maxHeightDp = effectiveMaxHeightDp,
                                                showCloseButton = state.settings.showNotificationCloseButton,
                                                closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                outerPaddingDp = state.settings.widgetPaddingDp,
                                                showWeather = state.settings.showWeatherInNotificationCard,
                                                weatherState = weatherState,
                                                showCalendar = state.settings.showCalendarInNotificationCard,
                                                hasCalendarPermission = hasCalendarPermission,
                                                upcomingEvents = upcomingCalendarEvents,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = canvasSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onRefreshWeather = onRefreshWeather,
                                                onConfigureWeather = onConfigureWeather,
                                                onRequestLocationPermission = onRequestLocationPermission,
                                                onOpenWeatherDetails = onOpenWeatherDetails,
                                                onRequestCalendarPermission = onRequestCalendarPermission,
                                                onOpenCalendarEvent = onOpenCalendarEvent,
                                                onOpenCalendarApp = onOpenCalendarApp,
                                                onRequestNotificationAccess = onRequestNotificationAccess,
                                                onOpenNotification = onOpenNotification,
                                                onTriggerAction = onTriggerNotificationAction,
                                                onSendDirectReply = onSendDirectReply,
                                                onDismissNotification = onDismissNotification,
                                                onCreateRuleFromNotification = onCreateRuleFromNotification,
                                                onClearAllClearable = onClearAllClearableNotifications,
                                                onLongPressCard = { guardedOnLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag,
                                                modifier = Modifier
                                                    .onSizeChanged { sz ->
                                                        if (useDynamic && sz.height > 0 && measuredNotifHeightsPx[item.id] != sz.height) {
                                                            measuredNotifHeightsPx[item.id] = sz.height
                                                        }
                                                    }
                                                    .onPlaced { coords ->
                                                        val h = coords.size.height
                                                        if (useDynamic && h > 0 && measuredNotifHeightsPx[item.id] != h) {
                                                            measuredNotifHeightsPx[item.id] = h
                                                        }
                                                    }
                                            )
                                        }
                                    }

                                    is HomeItem.WeatherCalendarWidget -> {
                                        val isWcResizing = resizingWidgetId == item.id
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = itemModifier
                                                .zIndex(if (isWcResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            BuiltInWeatherCalendarWidgetCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                showWeather = state.settings.showWeatherInNotificationCard,
                                                weatherState = weatherState,
                                                showCalendar = state.settings.showCalendarInNotificationCard,
                                                hasCalendarPermission = hasCalendarPermission,
                                                upcomingEvents = upcomingCalendarEvents,
                                                isResizing = isWcResizing,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                outerPaddingDp = state.settings.widgetPaddingDp,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = canvasSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onRefreshWeather = onRefreshWeather,
                                                onConfigureWeather = onConfigureWeather,
                                                onRequestLocationPermission = onRequestLocationPermission,
                                                onOpenWeatherDetails = onOpenWeatherDetails,
                                                onRequestCalendarPermission = onRequestCalendarPermission,
                                                onOpenCalendarEvent = onOpenCalendarEvent,
                                                onOpenCalendarApp = onOpenCalendarApp,
                                                onLongPressCard = { guardedOnLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.NotificationsWidget -> {
                                        val isCardResizing = resizingWidgetId == item.id
                                        val useDynamic = state.settings.notificationDynamicHeight && !isCardResizing
                                        val isAutoMaxHeight = state.settings.notificationMaxHeightDp <= NotificationWidgetConfig.MAX_HEIGHT_AUTO
                                        val canExpandVertically = page.verticalScrollEnabled || state.settings.notificationPushContentBelow
                                        val pageMaxHeightDp = subCellHeightDp * state.pageMaxSubRows(page)
                                        val availableBelowDp = if (canExpandVertically) {
                                            if (isAutoMaxHeight) {
                                                maxOf(baseCanvasHeightDp, pageMaxHeightDp, 2400.dp)
                                            } else {
                                                state.settings.notificationMaxHeightDp.dp
                                            }
                                        } else {
                                            (baseCanvasHeightDp - (subCellHeightDp * item.row)).coerceAtLeast(120.dp)
                                        }
                                        val effectiveMaxHeightDp = if (isAutoMaxHeight) {
                                            availableBelowDp
                                        } else {
                                            minOf(state.settings.notificationMaxHeightDp.dp, availableBelowDp)
                                        }
                                        val allowUnboundedDynamic = useDynamic && canExpandVertically
                                        val cardContainerModifier = if (useDynamic) {
                                            Modifier
                                                .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row + animatedPushDp)
                                                .width(subCellWidthDp * item.colSpan)
                                                .wrapContentHeight(
                                                    align = Alignment.Top,
                                                    unbounded = allowUnboundedDynamic
                                                )
                                        } else {
                                            itemModifier
                                        }
                                        DisposableEffect(item.id) {
                                            onDispose { measuredNotifHeightsPx.remove(item.id) }
                                        }
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = cardContainerModifier
                                                .zIndex(if (isCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            BuiltInNotificationsWidgetCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                notifications = notifications,
                                                hiddenOngoingCount = hiddenOngoingCount,
                                                hasNotificationAccess = hasNotificationAccess,
                                                isResizing = isCardResizing,
                                                isOnScrollableHomePage = effectiveVerticalScroll,
                                                dynamicHeight = state.settings.notificationDynamicHeight,
                                                maxHeightDp = effectiveMaxHeightDp,
                                                showCloseButton = state.settings.showNotificationCloseButton,
                                                closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                outerPaddingDp = state.settings.widgetPaddingDp,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = canvasSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onRequestNotificationAccess = onRequestNotificationAccess,
                                                onOpenNotification = onOpenNotification,
                                                onTriggerAction = onTriggerNotificationAction,
                                                onSendDirectReply = onSendDirectReply,
                                                onDismissNotification = onDismissNotification,
                                                onCreateRuleFromNotification = onCreateRuleFromNotification,
                                                onClearAllClearable = onClearAllClearableNotifications,
                                                onLongPressCard = { guardedOnLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag,
                                                modifier = Modifier
                                                    .onSizeChanged { sz ->
                                                        if (useDynamic && sz.height > 0 && measuredNotifHeightsPx[item.id] != sz.height) {
                                                            measuredNotifHeightsPx[item.id] = sz.height
                                                        }
                                                    }
                                                    .onPlaced { coords ->
                                                        val h = coords.size.height
                                                        if (useDynamic && h > 0 && measuredNotifHeightsPx[item.id] != h) {
                                                            measuredNotifHeightsPx[item.id] = h
                                                        }
                                                    }
                                            )
                                        }
                                    }

                                    is HomeItem.AppDrawerWidget -> {
                                        val isDrawerCardResizing = resizingWidgetId == item.id
                                        val canExpandIntoPulledGap = remember(page.items, item.id, item.row, item.rowSpan, item.col, item.colSpan) {
                                            page.items.none { other ->
                                                other.id != item.id &&
                                                    other.row >= (item.row + item.rowSpan) &&
                                                    other.col < (item.col + item.colSpan) &&
                                                    (other.col + other.colSpan) > item.col
                                            }
                                        }
                                        val drawerExtraHeightDp = if (canExpandIntoPulledGap && animatedPushDp < 0.dp) {
                                            -animatedPushDp
                                        } else {
                                            0.dp
                                        }
                                        val drawerWidgetModifier = Modifier
                                            .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row + animatedPushDp)
                                            .width(subCellWidthDp * item.colSpan)
                                            .height(subCellHeightDp * item.rowSpan + drawerExtraHeightDp)
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = drawerWidgetModifier
                                                .zIndex(if (isDrawerCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            BuiltInAppDrawerCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                state = state,
                                                allApps = allApps,
                                                appsByKey = appsByKey,
                                                shortcutIcons = shortcutIcons,
                                                cachedContactPhotos = cachedContactPhotos,
                                                notifications = notifications,
                                                isResizing = isDrawerCardResizing,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                outerPaddingDp = state.settings.widgetPaddingDp,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = canvasSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onLaunchApp = { app ->
                                                    if (resizingWidgetId != null) {
                                                        onFinishResizeWidget()
                                                    } else {
                                                        onLaunchApp(app)
                                                    }
                                                },
                                                onFolderClick = onClickFolderInWidget,
                                                onLongPressCard = { guardedOnLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.PinnedShortcutRef -> {
                                        val sc = state.pinnedShortcuts[item.shortcutId]
                                        if (sc != null) {
                                            val parentIcon = appIconByPackage[sc.packageName]
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomePinnedShortcut(
                                                        itemId = item.id,
                                                        shortcutId = sc.id,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    dragKey = item.id,
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = false,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onLaunchPinnedShortcut(sc)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    PinnedShortcutIcon(
                                                        shortcut = sc,
                                                        icon = shortcutIcons[sc.id],
                                                        parentAppIcon = parentIcon,
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(sc.label, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.ContactRef -> {
                                        val contact = state.cachedContacts[item.lookupKey]
                                        if (contact != null) {
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeContact(
                                                        itemId = item.id,
                                                        lookupKey = contact.lookupKey,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    dragKey = item.id,
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = false,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onOpenContact(contact)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    ContactAvatarIcon(
                                                        displayName = contact.displayName,
                                                        photo = cachedContactPhotos[contact.lookupKey],
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(contact.displayName, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                        }

                        // Viewport-pinned Floating Search cluster: always stays fixed at bottom of screen
                        if (!isDragActive && resizingWidgetId == null && notifCardsOnPage.isNotEmpty()) {
                            val quickHub = LocalNotificationCardQuickHubBridge.current
                            val pinnedSearchCards = remember(notifCardsOnPage, quickHub.searchPosition) {
                                val seenPos = LinkedHashSet<NotificationCardSearchPosition>()
                                notifCardsOnPage.filterIsInstance<HomeItem.NotificationCard>().mapNotNull { card ->
                                    val pos = card.searchPositionOverride ?: quickHub.searchPosition
                                    if (pos != NotificationCardSearchPosition.OFF && seenPos.add(pos)) {
                                        card to pos
                                    } else {
                                        null
                                    }
                                }
                            }
                            pinnedSearchCards.forEach { (card, pos) ->
                                val searchAlign = when (pos) {
                                    NotificationCardSearchPosition.BOTTOM_LEFT -> Alignment.BottomStart
                                    NotificationCardSearchPosition.BOTTOM_CENTER -> Alignment.BottomCenter
                                    NotificationCardSearchPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                                    NotificationCardSearchPosition.OFF -> Alignment.BottomEnd
                                }
                                NotificationCardFloatingSearchCluster(
                                    bridge = quickHub,
                                    position = pos,
                                    onWidgetOptionsClick = { guardedOnLongPressWidget(card.id) },
                                    modifier = Modifier
                                        .align(searchAlign)
                                        .zIndex(20f)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Optional multi-page dot indicator (completely hidden & reclaimed when toggled off)
            if (state.settings.showPageIndicator && state.pages.size > 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clickable { latestOnOpenPagesOverview() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(state.pages.size) { index ->
                            val active = pagerState.currentPage == index
                            val isPrimary = index == state.safePrimaryPageIndex
                            val dotWidth by animateDpAsState(
                                targetValue = if (isPrimary) (if (active) 16.dp else 10.dp) else (if (active) 10.dp else 6.dp),
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                label = "home_dot_w_$index"
                            )
                            val dotHeight by animateDpAsState(
                                targetValue = if (active) 8.dp else 6.dp,
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                label = "home_dot_h_$index"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (active) palette.homeDotActive else palette.homeDotInactive,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "home_dot_c_$index"
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(width = dotWidth, height = dotHeight)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }
            }
        }

    }
}


private class HomeViewportBoundsHolder {
    var rect: Rect? = null
}

private class HomePageBoundarySwipeTracker {
    var startedAtTop: Boolean = false
    var startedAtBottom: Boolean = false
    var consumedScroll: Boolean = false
    var movedUpDuringDown: Boolean = false
    var movedDownDuringUp: Boolean = false
    var pullDownAtTop: Float = 0f
    var pullUpAtBottom: Float = 0f
    var triggered: Boolean = false

    fun onTouchDown(isRestingAtTop: Boolean, isRestingAtBottom: Boolean) {
        startedAtTop = isRestingAtTop
        startedAtBottom = isRestingAtBottom
        consumedScroll = false
        movedUpDuringDown = false
        movedDownDuringUp = false
        pullDownAtTop = 0f
        pullUpAtBottom = 0f
        triggered = false
    }

    fun canTriggerDown(): Boolean =
        startedAtTop && !consumedScroll && !movedUpDuringDown && !triggered

    fun canTriggerUp(): Boolean =
        startedAtBottom && !consumedScroll && !movedDownDuringUp && !triggered

    fun resetAccumulators() {
        pullDownAtTop = 0f
        pullUpAtBottom = 0f
    }

    fun invalidate() {
        startedAtTop = false
        startedAtBottom = false
        consumedScroll = true
        pullDownAtTop = 0f
        pullUpAtBottom = 0f
        triggered = true
    }
}

private class HomeTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var tileCoords: LayoutCoordinates? = null
    var lastBounds: Rect? = null
}

@Composable
private fun DraggableHomeTile(
    payload: DragPayload,
    dragKey: String,
    boundsKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val posHolder = remember(dragKey) { HomeTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val latestDisposeBounds by rememberUpdatedState(onDisposeBounds)

    DisposableEffect(boundsKey) {
        posHolder.lastBounds = null
        posHolder.tileCoords?.takeIf { it.isAttached }?.boundsInRoot()?.let { bounds ->
            posHolder.lastBounds = bounds
            latestBoundsChanged(bounds)
        }
        onDispose { latestDisposeBounds() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.tileCoords = coords
                posHolder.rootPosition = coords.positionInRoot()
                val bounds = coords.boundsInRoot()
                if (bounds != posHolder.lastBounds) {
                    posHolder.lastBounds = bounds
                    latestBoundsChanged(bounds)
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                        .border(2.dp, LocalLauncherPalette.current.secondary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .pointerInput(dragKey) {
                var movedDistance = 0f
                var lastRootPos = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = posHolder.tileCoords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (posHolder.rootPosition + localOffset)
                        lastRootPos = startRoot
                        latestStart(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val curRoot = posHolder.tileCoords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(change.position)
                        val rootDelta = if (curRoot != null) {
                            val d = curRoot - lastRootPos
                            lastRootPos = curRoot
                            d
                        } else {
                            dragAmount
                        }
                        movedDistance += rootDelta.getDistance()
                        latestDelta(rootDelta)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
    }
}
