package com.anu.launcher.ui.screens

import com.anu.launcher.ui.theme.WallpaperBlurScrollContext
import com.anu.launcher.ui.theme.LocalWallpaperBlurScrollContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.ui.components.BoundaryOverscrollTracker
import com.anu.launcher.ui.components.rememberBoundaryOverscrollConnection
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.CompositionLocalProvider
import com.anu.launcher.ui.components.LocalIsCurrentHomePage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: LauncherState,
    pagerState: PagerState,
    data: HomeScreenData,
    drag: HomeScreenDragState,
    bounds: HomeScreenBoundsCallbacks,
    interactions: HomeScreenInteractionCallbacks,
    feeds: HomeScreenFeedCallbacks
) {
    val allApps = data.allApps
    val appsByKey = data.appsByKey
    val resizingWidgetId = drag.resizingWidgetId
    val isEditingSmartHubCanvas = drag.isEditingSmartHubCanvas
    val isMovingFloatingSearch = drag.isMovingFloatingSearch
    val draggedHomeItemId = drag.draggedHomeItemId
    val hoverTarget = drag.hoverTarget
    val isDropTargetActive = drag.isDropTargetActive
    val isDragActive = drag.isDragActive
    val getDragPositionY = drag.getDragPositionY
    val onRegisterGridBounds = bounds.onRegisterGridBounds
    val onRegisterPageScrollProvider = bounds.onRegisterPageScrollProvider
    val onRegisterPageScrollController = bounds.onRegisterPageScrollController
    val onUnregisterPageScrollController = bounds.onUnregisterPageScrollController
    val onDoubleTapEmptySpace = interactions.onDoubleTapEmptySpace
    val onLongPressEmptySpace = interactions.onLongPressEmptySpace
    val onSwipeUpHome = interactions.onSwipeUpHome
    val onSwipeDownHome = interactions.onSwipeDownHome
    val onLongPressWidget = interactions.onLongPressWidget
    val onFinishResizeWidget = interactions.onFinishResizeWidget
    val onOpenPagesOverview = interactions.onOpenPagesOverview
    val onOpenFloatingSearchSettings = interactions.onOpenFloatingSearchSettings
    val onEnterMoveFloatingSearch = interactions.onEnterMoveFloatingSearch
    val onMoveFloatingSearchFraction = interactions.onMoveFloatingSearchFraction
    val onFinishMoveFloatingSearch = interactions.onFinishMoveFloatingSearch
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val palette = LocalLauncherPalette.current
    val appIconByPackage = remember(data.appIconByPackage, allApps) {
        data.appIconByPackage.ifEmpty { allApps.associate { it.packageName to it.icon } }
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
    val latestOnFinishMoveFloatingSearch by rememberUpdatedState(onFinishMoveFloatingSearch)
    val latestGetDragPosY by rememberUpdatedState(getDragPositionY)
    val pinchHaptic = LocalHapticFeedback.current
    var lastPagerScrollEndMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) {
            lastPagerScrollEndMs = SystemClock.uptimeMillis()
        }
    }
    val latestOnLongPressWidget by rememberUpdatedState(onLongPressWidget)
    val isWidgetLongPressSuppressed: () -> Boolean = remember(pagerState) {
        { pagerState.isScrollInProgress || (SystemClock.uptimeMillis() - lastPagerScrollEndMs) < 250L }
    }
    val guardedOnLongPressWidget: (String) -> Unit = remember(isWidgetLongPressSuppressed) {
        { widgetId ->
            if (!isWidgetLongPressSuppressed()) {
                latestOnLongPressWidget(widgetId)
            }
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
            .pointerInput(resizingWidgetId, isDragActive, isEditingSmartHubCanvas, isMovingFloatingSearch, isDoubleTapEnabled) {
                detectTapGestures(
                    onDoubleTap = if (isDoubleTapEnabled && resizingWidgetId == null && !isDragActive && !isEditingSmartHubCanvas && !isMovingFloatingSearch) {
                        { latestOnDoubleTap() }
                    } else {
                        null
                    },
                    onTap = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isMovingFloatingSearch) {
                            latestOnFinishMoveFloatingSearch()
                        } else if (resizingWidgetId != null) {
                            latestOnFinishResize()
                        }
                    },
                    onLongPress = {
                        if (isMovingFloatingSearch) {
                            latestOnFinishMoveFloatingSearch()
                        } else if (resizingWidgetId != null) {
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
            val anyVerticalScrollPage = remember(state.pages) {
                state.pages.any { it.verticalScrollEnabled }
            }
            HorizontalPager(
                state = pagerState,
                key = { index -> state.pages.getOrNull(index)?.id ?: index },
                beyondViewportPageCount = when {
                    anyVerticalScrollPage -> 0
                    state.pages.size > 1 -> 1
                    else -> 0
                },
                userScrollEnabled = state.pages.size > 1 && !isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas && !isMovingFloatingSearch,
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
                CompositionLocalProvider(LocalIsCurrentHomePage provides (pagerState.currentPage == pageIndex)) {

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
                    val pageView = LocalView.current
                    val windowOriginLoc = remember(page.id) { IntArray(2) }
                    val pageBlurScrollContext = remember(page.id, pageScrollState, pagerState, page.verticalScrollEnabled) {
                        WallpaperBlurScrollContext(
                            windowOrigin = { Offset(windowOriginLoc[0].toFloat(), windowOriginLoc[1].toFloat()) },
                            scrollOffsetYPx = { if (page.verticalScrollEnabled) pageScrollState.value.toFloat() else 0f },
                            pagerOffsetPx = { pagerState.currentPageOffsetFraction },
                            isScrolling = {
                                (page.verticalScrollEnabled && pageScrollState.isScrollInProgress) ||
                                    pagerState.isScrollInProgress
                            }
                        )
                    }
                    val pageBoundaryTracker = remember(page.id) { BoundaryOverscrollTracker() }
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

                    val pageGesturesAllowed = !isDragActive && resizingWidgetId == null && !isEditingSmartHubCanvas
                    val pageBoundaryNestedScroll = rememberBoundaryOverscrollConnection(
                        tracker = pageBoundaryTracker,
                        enableDown = pageGesturesAllowed && isSwipeDownEnabled,
                        enableUp = pageGesturesAllowed && isSwipeUpEnabled,
                        dragThresholdPx = pageSwipeThresholdPx,
                        flingThresholdPx = pageSwipeThresholdPx * 11f,
                        isAtTop = { pageScrollState.value == 0 },
                        isAtBottom = { !pageScrollState.canScrollForward },
                        onSwipeDown = { latestOnSwipeDown() },
                        onSwipeUp = { latestOnSwipeUp() }
                    )

                    // Free-placement configurable grid with 0.5-cell sub-grid precision
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .onGloballyPositioned { coords ->
                                pageView.getLocationOnScreen(windowOriginLoc)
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
                            page.items.filterIsInstance<HomeItem.SmartHub>()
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
                        DisposableEffect(pageIndex, effectiveVerticalScroll, pageScrollState) {
                            onRegisterPageScrollProvider(
                                pageIndex,
                                if (effectiveVerticalScroll) {
                                    { pageScrollState.value.toFloat() }
                                } else {
                                    { 0f }
                                }
                            )
                            onDispose {
                                onRegisterPageScrollProvider(pageIndex, null)
                            }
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
                        // Subtle grid cell guides while dragging over this page (hidden while targeting a Smart Hub container/card)
                        val isTargetingSmartHub = hoverTarget is HoverTarget.SmartHubContainer ||
                            hoverTarget is HoverTarget.HomeSmartHubCard
                        if (isDropTargetActive && !isTargetingSmartHub && pagerState.currentPage == pageIndex) {
                            val showSubDots = state.settings.subGridPositioning
                            val guideBorderColor = palette.homeTextPrimary.copy(alpha = 0.18f)
                            val guideDotColor = palette.homeTextPrimary.copy(alpha = 0.24f)
                            val viewportHeightPx = with(density) { gridViewportHeightDp.toPx() }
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
                                        val maxRowIdx = (canvasFullRows - 1).coerceAtLeast(0)
                                        val firstVisRow = if (effectiveVerticalScroll && cellH > 1f) {
                                            ((pageScrollState.value - cellH) / cellH).toInt().coerceIn(0, maxRowIdx)
                                        } else {
                                            0
                                        }
                                        val lastVisRow = if (effectiveVerticalScroll && cellH > 1f) {
                                            ((pageScrollState.value + viewportHeightPx + cellH) / cellH).toInt().coerceIn(firstVisRow, maxRowIdx)
                                        } else {
                                            maxRowIdx
                                        }
                                        for (r in firstVisRow..lastVisRow) {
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

                        CompositionLocalProvider(LocalWallpaperBlurScrollContext provides pageBlurScrollContext) {
                        val hoveredKeepAliveItemId = when (hoverTarget) {
                            is HoverTarget.HomeApp -> hoverTarget.itemId
                            is HoverTarget.HomeFolder -> hoverTarget.itemId
                            is HoverTarget.HomeSmartHubCard -> hoverTarget.cardId
                            is HoverTarget.SmartHubContainer -> hoverTarget.cardId
                            is HoverTarget.HomeAppDrawerCard -> hoverTarget.widgetId
                            else -> null
                        }
                        val pageRenderMetrics = remember(
                            pageIndex,
                            canvasSubRows,
                            gridViewportHeightDp,
                            subCellWidthDp,
                            subCellHeightDp,
                            subCellWidthPx,
                            subCellHeightPx,
                            adaptiveIconSize,
                            tilePadding,
                            tileLabelGap,
                            effectiveVerticalScroll
                        ) {
                            HomePageRenderMetrics(
                                pageIndex = pageIndex,
                                canvasSubRows = canvasSubRows,
                                gridViewportHeightDp = gridViewportHeightDp,
                                subCellWidthDp = subCellWidthDp,
                                subCellHeightDp = subCellHeightDp,
                                subCellWidthPx = subCellWidthPx,
                                subCellHeightPx = subCellHeightPx,
                                adaptiveIconSize = adaptiveIconSize,
                                tilePadding = tilePadding,
                                tileLabelGap = tileLabelGap,
                                effectiveVerticalScroll = effectiveVerticalScroll
                            )
                        }
                        // Render placed items at their exact (col, row, colSpan, rowSpan),
                        // virtualized to a row-quantized viewport buffer on tall scrolling pages
                        HomeVirtualizedItemsHost(
                            items = page.items,
                            effectiveVerticalScroll = effectiveVerticalScroll,
                            canvasSubRows = canvasSubRows,
                            viewportSubRows = state.subRows,
                            subCellHeightPx = subCellHeightPx,
                            pageScrollState = pageScrollState,
                            keepAliveItemId = hoveredKeepAliveItemId,
                            resizingWidgetId = resizingWidgetId,
                            draggedHomeItemId = draggedHomeItemId,
                            isEditingSmartHubCanvas = isEditingSmartHubCanvas
                        ) { item ->
                            HomePlacedItem(
                                item = item,
                                state = state,
                                data = data,
                                drag = drag,
                                interactions = interactions,
                                feeds = feeds,
                                metrics = pageRenderMetrics,
                                pageScrollState = pageScrollState,
                                appIconByPackage = appIconByPackage,
                                pageSmartHubs = smartHubCardsOnPage,
                                isPageWidgetLongPressSuppressed = isPageWidgetLongPressSuppressed,
                                guardedOnLongPressWidget = guardedOnLongPressWidget
                            )
                        }
                        }
                        }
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

        // Standalone Floating Search overlay pinned across pages & freely draggable in Move Mode
        if (
            state.settings.floatingSearchEnabled &&
            !isDragActive &&
            resizingWidgetId == null &&
            !isEditingSmartHubCanvas &&
            (isMovingFloatingSearch || state.isFloatingSearchVisibleOnPage(pagerState.currentPage))
        ) {
            HomeStandaloneFloatingSearchOverlay(
                posXFraction = state.settings.floatingSearchPosXFraction,
                posYFraction = state.settings.floatingSearchPosYFraction,
                isMoveMode = isMovingFloatingSearch,
                onEnterMoveMode = onEnterMoveFloatingSearch,
                onCommitPositionFraction = onMoveFloatingSearchFraction,
                onOpenSettings = onOpenFloatingSearchSettings,
                onFinishMoveMode = onFinishMoveFloatingSearch
            )
        }
    }
}

