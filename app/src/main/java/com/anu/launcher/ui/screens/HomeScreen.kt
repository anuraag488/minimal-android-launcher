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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.BuiltInAppDrawerCard
import com.anu.launcher.ui.components.BuiltInNotificationCard
import com.anu.launcher.ui.components.BuiltInNotificationsWidgetCard
import com.anu.launcher.ui.components.BuiltInWeatherCalendarWidgetCard
import com.anu.launcher.ui.components.LocalLauncherNotificationState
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
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    weatherState: WeatherUiState,
    hasCalendarPermission: Boolean,
    upcomingCalendarEvents: List<UpcomingCalendarEvent>,
    resizingWidgetId: String?,
    isEditingSmartHubCanvas: Boolean = false,
    draggedHomeItemId: String?,
    hoverTarget: HoverTarget?,
    isDropTargetActive: Boolean,
    isDragActive: Boolean,
    getDragPositionY: () -> Float? = { null },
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
    val isDoubleTapEnabled = state.settings.doubleTapHomeAction != HomeGestureAction.NONE
    val isSwipeUpEnabled = state.settings.swipeUpHomeAction != HomeGestureAction.NONE
    val isSwipeDownEnabled = state.settings.swipeDownHomeAction != HomeGestureAction.NONE
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTapEmptySpace)
    val latestOnLongPressEmpty by rememberUpdatedState(onLongPressEmptySpace)
    val latestOnFinishResize by rememberUpdatedState(onFinishResizeWidget)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUpHome)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDownHome)
    val latestOnOpenPagesOverview by rememberUpdatedState(onOpenPagesOverview)
    val latestGetDragPosY by rememberUpdatedState(getDragPositionY)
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
            .pointerInput(resizingWidgetId, isDragActive, isEditingSmartHubCanvas, isDoubleTapEnabled) {
                detectTapGestures(
                    onDoubleTap = if (isDoubleTapEnabled && resizingWidgetId == null && !isDragActive && !isEditingSmartHubCanvas) {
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
                        } else if (!isDragActive && !isEditingSmartHubCanvas) {
                            latestOnLongPressEmpty()
                        }
                    }
                )
            }
            .pointerInput(isDragActive, resizingWidgetId, isEditingSmartHubCanvas, isSwipeUpEnabled, isSwipeDownEnabled, density) {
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
                        if (triggeredInGesture || isDragActive || resizingWidgetId != null || isEditingSmartHubCanvas) {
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
                beyondViewportPageCount = if (state.pages.size <= 3) {
                    (state.pages.size - 1).coerceAtLeast(1)
                } else {
                    1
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
                            val y = latestGetDragPosY()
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
                        isEditingSmartHubCanvas,
                        pageSwipeThresholdPx
                    ) {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                if (source != NestedScrollSource.UserInput || isDragActive || resizingWidgetId != null || isEditingSmartHubCanvas) {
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
                                if (source != NestedScrollSource.UserInput || isDragActive || resizingWidgetId != null || isEditingSmartHubCanvas) {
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
                                if (consumed.y == 0f && !isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas) {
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
                        val smartHubCardsOnPage = remember(page.items) {
                            page.items.filterIsInstance<HomeItem.NotificationCard>()
                        }
                        val effectiveVerticalScroll = page.verticalScrollEnabled
                        val lastPageScrollEndMs = remember(page.id) { longArrayOf(0L) }
                        LaunchedEffect(pageScrollState) {
                            var wasScrolling = false
                            snapshotFlow { pageScrollState.isScrollInProgress }
                                .collect { scrolling ->
                                    if (wasScrolling && !scrolling) {
                                        lastPageScrollEndMs[0] = SystemClock.uptimeMillis()
                                    }
                                    wasScrolling = scrolling
                                }
                        }
                        val isPageWidgetLongPressSuppressed: () -> Boolean = {
                            isWidgetLongPressSuppressed() ||
                                (effectiveVerticalScroll && (
                                    pageScrollState.isScrollInProgress ||
                                        (SystemClock.uptimeMillis() - lastPageScrollEndMs[0]) < 250L
                                    ))
                        }
                        LaunchedEffect(effectiveVerticalScroll) {
                            if (!effectiveVerticalScroll && pageScrollState.value > 0) {
                                pageScrollState.scrollTo(0)
                            }
                        }
                        LaunchedEffect(pageIndex, effectiveVerticalScroll, pageScrollState) {
                            if (!effectiveVerticalScroll) {
                                onRegisterPageScrollY(pageIndex, 0f)
                            } else {
                                snapshotFlow { pageScrollState.value.toFloat() }
                                    .collect { scrollY -> onRegisterPageScrollY(pageIndex, scrollY) }
                            }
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
                                .height(baseCanvasHeightDp)
                        ) {
                        // Subtle grid cell guides while dragging over this page
                        if (isDropTargetActive && pagerState.currentPage == pageIndex) {
                            val showSubDots = state.settings.subGridPositioning
                            val guideBorderColor = palette.homeTextPrimary.copy(alpha = 0.18f)
                            val guideDotColor = palette.homeTextPrimary.copy(alpha = 0.24f)
                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        val cellW = size.width / fullCols
                                        val cellH = size.height / canvasFullRows
                                        val padPx = 4.dp.toPx()
                                        val cornerPx = 14.dp.toPx()
                                        val cornerRadius = CornerRadius(cornerPx, cornerPx)
                                        val stroke = Stroke(width = 0.5.dp.toPx())
                                        val dotRadius = 1.5.dp.toPx()
                                        val boxSize = Size(
                                            (cellW - padPx * 2f).coerceAtLeast(1f),
                                            (cellH - padPx * 2f).coerceAtLeast(1f)
                                        )
                                        for (r in 0 until canvasFullRows) {
                                            val topY = r * cellH
                                            for (c in 0 until fullCols) {
                                                val leftX = c * cellW
                                                drawRoundRect(
                                                    color = guideBorderColor,
                                                    topLeft = Offset(leftX + padPx, topY + padPx),
                                                    size = boxSize,
                                                    cornerRadius = cornerRadius,
                                                    style = stroke
                                                )
                                                if (showSubDots) {
                                                    drawCircle(
                                                        color = guideDotColor,
                                                        radius = dotRadius,
                                                        center = Offset(leftX + cellW * 0.5f, topY + cellH * 0.5f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                            )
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
                                            fun resolveGestureLabel(act: HomeGestureAction, target: String): String = when (act) {
                                                HomeGestureAction.LAUNCH_APP -> appsByKey[target]?.label ?: "App"
                                                HomeGestureAction.LAUNCH_SHORTCUT -> state.pinnedShortcuts[target]?.label ?: "Shortcut"
                                                else -> act.label
                                            }
                                            if (state.settings.swipeUpHomeAction != HomeGestureAction.NONE) {
                                                add("Swipe up: ${resolveGestureLabel(state.settings.swipeUpHomeAction, state.settings.swipeUpHomeTarget)}")
                                            }
                                            if (state.settings.swipeDownHomeAction != HomeGestureAction.NONE) {
                                                add("Swipe down: ${resolveGestureLabel(state.settings.swipeDownHomeAction, state.settings.swipeDownHomeTarget)}")
                                            }
                                            if (state.settings.doubleTapHomeAction != HomeGestureAction.NONE) {
                                                add("Double-tap: ${resolveGestureLabel(state.settings.doubleTapHomeAction, state.settings.doubleTapHomeTarget)}")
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

                        // Render all placed items at their exact (col, row, colSpan, rowSpan)
                        page.items.forEach { item ->
                            key(item.id) {
                                val itemModifier = Modifier
                                    .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row)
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
                                                suppressLongPress = isPageWidgetLongPressSuppressed,
                                                onLongPressWidget = {
                                                    if (!isPageWidgetLongPressSuppressed()) {
                                                        onLongPressWidget(item.id)
                                                    }
                                                },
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
                                        HomeFolderRefSlot(
                                            item = item,
                                            pageIndex = pageIndex,
                                            state = state,
                                            appsByKey = appsByKey,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos,
                                            resizingWidgetId = resizingWidgetId,
                                            draggedHomeItemId = draggedHomeItemId,
                                            hoverTarget = hoverTarget,
                                            tilePadding = tilePadding,
                                            tileLabelGap = tileLabelGap,
                                            adaptiveIconSize = adaptiveIconSize,
                                            iconShape = iconShape,
                                            onRegisterTileBounds = onRegisterTileBounds,
                                            onUnregisterTileBounds = onUnregisterTileBounds,
                                            onFinishResizeWidget = onFinishResizeWidget,
                                            onFolderClick = onFolderClick,
                                            onStartHomeDrag = onStartHomeDrag,
                                            onHomeDragDelta = onHomeDragDelta,
                                            onEndHomeDrag = onEndHomeDrag,
                                            onCancelHomeDrag = onCancelHomeDrag,
                                            modifier = itemModifier
                                        )
                                    }

                                    is HomeItem.NotificationCard -> {
                                        val isCardResizing = resizingWidgetId == item.id
                                        val cardTopPx = with(density) { (subCellHeightDp * item.row).toPx() }
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose {
                                                onUnregisterTileBounds(pageIndex, item.id)
                                            }
                                        }
                                        Box(
                                            modifier = itemModifier
                                                .zIndex(if (isCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            HomeNotificationCardSlot(
                                                item = item,
                                                pageIndex = pageIndex,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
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
                                                onCancelDrag = onCancelHomeDrag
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
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = itemModifier
                                                .zIndex(if (isCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                                .onGloballyPositioned { coords ->
                                                    onRegisterTileBounds(pageIndex, item.id, coords.boundsInRoot())
                                                }
                                        ) {
                                            HomeNotificationsWidgetSlot(
                                                item = item,
                                                pageIndex = pageIndex,
                                                isResizing = isCardResizing,
                                                isOnScrollableHomePage = effectiveVerticalScroll,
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
                                                onCancelDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.AppDrawerWidget -> {
                                        val isDrawerCardResizing = resizingWidgetId == item.id
                                        DisposableEffect(pageIndex, item.id) {
                                            onDispose { onUnregisterTileBounds(pageIndex, item.id) }
                                        }
                                        Box(
                                            modifier = itemModifier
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
                                                notifications = emptyList(),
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

                        // Viewport-pinned Floating Search cluster: isolated so quickHubBridge updates don't recompose HomeScreen
                        if (!isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas && smartHubCardsOnPage.isNotEmpty()) {
                            HomeFloatingSearchClustersSlot(
                                smartHubCardsOnPage = smartHubCardsOnPage,
                                isCurrentPage = pagerState.currentPage == pageIndex,
                                onLongPressCard = guardedOnLongPressWidget
                            )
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


@Composable
private fun HomeFolderRefSlot(
    item: HomeItem.FolderRef,
    pageIndex: Int,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    resizingWidgetId: String?,
    draggedHomeItemId: String?,
    hoverTarget: HoverTarget?,
    tilePadding: Dp,
    tileLabelGap: Dp,
    adaptiveIconSize: Dp,
    iconShape: IconShapeOption,
    onRegisterTileBounds: (pageIndex: Int, itemId: String, rect: Rect) -> Unit,
    onUnregisterTileBounds: (pageIndex: Int, itemId: String) -> Unit,
    onFinishResizeWidget: () -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartHomeDrag: (DragPayload, Offset) -> Unit,
    onHomeDragDelta: (Offset) -> Unit,
    onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelHomeDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val notifiedAppKeys = if (item.folderId == SmartFolders.NOTIFICATIONS_ID) {
        LocalNotifiedAppKeys.current
    } else {
        emptyList()
    }
    val folder = state.resolveFolder(
        folderId = item.folderId,
        availableAppKeys = appsByKey.keys,
        notifiedAppKeys = notifiedAppKeys
    ) ?: return
    val isHighlighted = hoverTarget is HoverTarget.HomeFolder && hoverTarget.itemId == item.id
    Box(
        modifier = modifier,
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
            onBoundsChanged = { rect -> onRegisterTileBounds(pageIndex, item.id, rect) },
            onDisposeBounds = { onUnregisterTileBounds(pageIndex, item.id) },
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

@Composable
private fun HomeNotificationCardSlot(
    item: HomeItem.NotificationCard,
    pageIndex: Int,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    visibleViewportHeightDp: Dp,
    pageScrollOffsetFromCardTopPx: () -> Float,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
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
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit,
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeNotificationCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    val notifState = LocalLauncherNotificationState.current
    BuiltInNotificationCard(
        item = item,
        pageIndex = pageIndex,
        appWidgetHost = appWidgetHost,
        appWidgetManager = appWidgetManager,
        notifications = notifState.visible,
        hiddenOngoingCount = notifState.hiddenOngoingCount,
        hasNotificationAccess = notifState.hasNotificationAccess,
        isResizing = isResizing,
        isOnScrollableHomePage = isOnScrollableHomePage,
        visibleViewportHeightDp = visibleViewportHeightDp,
        pageScrollOffsetFromCardTopPx = pageScrollOffsetFromCardTopPx,
        showCloseButton = showCloseButton,
        closeButtonOnLeft = closeButtonOnLeft,
        cornerRadiusDp = cornerRadiusDp,
        outerPaddingDp = outerPaddingDp,
        showWeather = showWeather,
        weatherState = weatherState,
        showCalendar = showCalendar,
        hasCalendarPermission = hasCalendarPermission,
        upcomingEvents = upcomingEvents,
        maxSubColumns = maxSubColumns,
        maxSubRows = maxSubRows,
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
        onTriggerAction = onTriggerAction,
        onSendDirectReply = onSendDirectReply,
        onDismissNotification = onDismissNotification,
        onCreateRuleFromNotification = onCreateRuleFromNotification,
        onClearAllClearable = onClearAllClearable,
        onLongPressCard = onLongPressCard,
        onFinishResize = onFinishResize,
        onResizeRect = onResizeRect,
        onStartDrag = onStartDrag,
        onDragDelta = onDragDelta,
        onEndDrag = onEndDrag,
        onCancelDrag = onCancelDrag
    )
}

@Composable
private fun HomeNotificationsWidgetSlot(
    item: HomeItem.NotificationsWidget,
    pageIndex: Int,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit,
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeNotificationsWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    val notifState = LocalLauncherNotificationState.current
    BuiltInNotificationsWidgetCard(
        item = item,
        pageIndex = pageIndex,
        notifications = notifState.visible,
        hiddenOngoingCount = notifState.hiddenOngoingCount,
        hasNotificationAccess = notifState.hasNotificationAccess,
        isResizing = isResizing,
        isOnScrollableHomePage = isOnScrollableHomePage,
        showCloseButton = showCloseButton,
        closeButtonOnLeft = closeButtonOnLeft,
        cornerRadiusDp = cornerRadiusDp,
        outerPaddingDp = outerPaddingDp,
        maxSubColumns = maxSubColumns,
        maxSubRows = maxSubRows,
        subCellWidthPx = subCellWidthPx,
        subCellHeightPx = subCellHeightPx,
        onRequestNotificationAccess = onRequestNotificationAccess,
        onOpenNotification = onOpenNotification,
        onTriggerAction = onTriggerAction,
        onSendDirectReply = onSendDirectReply,
        onDismissNotification = onDismissNotification,
        onCreateRuleFromNotification = onCreateRuleFromNotification,
        onClearAllClearable = onClearAllClearable,
        onLongPressCard = onLongPressCard,
        onFinishResize = onFinishResize,
        onResizeRect = onResizeRect,
        onStartDrag = onStartDrag,
        onDragDelta = onDragDelta,
        onEndDrag = onEndDrag,
        onCancelDrag = onCancelDrag
    )
}

@Composable
private fun BoxScope.HomeFloatingSearchClustersSlot(
    smartHubCardsOnPage: List<HomeItem.NotificationCard>,
    isCurrentPage: Boolean,
    onLongPressCard: (String) -> Unit
) {
    val quickHubBridge = LocalNotificationCardQuickHubBridge.current
    val pinnedSearchCards = remember(smartHubCardsOnPage, quickHubBridge.searchPosition) {
        val seenPos = LinkedHashSet<NotificationCardSearchPosition>()
        smartHubCardsOnPage.mapNotNull { card ->
            val pos = card.searchPositionOverride ?: quickHubBridge.searchPosition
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
            bridge = quickHubBridge,
            position = pos,
            onWidgetOptionsClick = { onLongPressCard(card.id) },
            isCurrentPage = isCurrentPage,
            modifier = Modifier
                .align(searchAlign)
                .zIndex(20f)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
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
