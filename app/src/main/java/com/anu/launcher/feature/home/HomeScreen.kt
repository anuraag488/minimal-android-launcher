package com.anu.launcher.feature.home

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import android.os.SystemClock
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.anu.launcher.DRAG_WORKSPACE_OFFSET_Y_DP
import com.anu.launcher.DRAG_WORKSPACE_SCALE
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.font.FontWeight
import com.anu.launcher.model.FreeformGuides
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.ui.theme.PillShape
import kotlin.math.roundToInt
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.core.ui.BoundaryOverscrollTracker
import com.anu.launcher.core.ui.HomeGestureTouchGuard
import com.anu.launcher.core.ui.LocalHomeGestureTouchGuard
import com.anu.launcher.core.ui.rememberBoundaryOverscrollConnection
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.CompositionLocalProvider
import com.anu.launcher.core.ui.LocalIsCurrentHomePage

@Composable
fun HomeScreen(
    state: LauncherState,
    pagerState: PagerState,
    data: HomeScreenData,
    drag: HomeScreenDragState,
    bounds: HomeScreenBoundsCallbacks,
    interactions: HomeScreenInteractionCallbacks
) {
    val allApps = data.allApps
    val appsByKey = data.appsByKey
    val resizingWidgetId = drag.resizingWidgetId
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
    val dispatch = LocalLauncherDispatch.current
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
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUpHome)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDownHome)
    val latestGetDragPosY by rememberUpdatedState(getDragPositionY)
    val latestIsDragActive by rememberUpdatedState(isDragActive)
    val latestResizingWidgetId by rememberUpdatedState(resizingWidgetId)
    val pinchHaptic = LocalHapticFeedback.current
    val lastPagerScrollEndMs = remember(pagerState) { longArrayOf(0L) }
    LaunchedEffect(pagerState) {
        var wasScrolling = false
        snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
            if (wasScrolling && !scrolling) {
                lastPagerScrollEndMs[0] = SystemClock.uptimeMillis()
            }
            wasScrolling = scrolling
        }
    }
    val isWidgetLongPressSuppressed: () -> Boolean = remember(pagerState, lastPagerScrollEndMs) {
        { pagerState.isScrollInProgress || (SystemClock.uptimeMillis() - lastPagerScrollEndMs[0]) < 250L }
    }
    val guardedOnLongPressWidget: (String) -> Unit = remember(isWidgetLongPressSuppressed, dispatch) {
        { widgetId ->
            if (!isWidgetLongPressSuppressed()) {
                dispatch(LauncherCommand.LongPressWidget(widgetId))
            }
        }
    }

    val homeScrimBrush = remember(palette.homeScrimTop, palette.homeScrimCenter, palette.homeScrimBottom) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to palette.homeScrimTop,
                0.28f to palette.homeScrimCenter,
                0.76f to palette.homeScrimCenter,
                1.0f to palette.homeScrimBottom
            )
        )
    }

    val homeGestureGuard = remember { HomeGestureTouchGuard() }

    CompositionLocalProvider(LocalHomeGestureTouchGuard provides homeGestureGuard) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(homeScrimBrush)
            .clipToBounds()
            .pointerInput(homeGestureGuard) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    homeGestureGuard.onHomeTouchDown()
                }
            }
            .pointerInput(density) {
                val minPinchDeltaPx = with(density) { 46.dp.toPx() }
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var initialSpan = -1f
                    var triggered = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val changes = event.changes
                        var pressedCount = 0
                        var firstPos = Offset.Zero
                        var secondPos = Offset.Zero
                        for (i in changes.indices) {
                            val c = changes[i]
                            if (c.pressed) {
                                if (pressedCount == 0) firstPos = c.position
                                else if (pressedCount == 1) secondPos = c.position
                                pressedCount++
                            }
                        }
                        if (pressedCount == 0) break
                        if (!triggered &&
                            pressedCount >= 2 &&
                            !latestIsDragActive &&
                            latestResizingWidgetId == null
                        ) {
                            val span = (firstPos - secondPos).getDistance()
                            if (initialSpan < 0f) {
                                if (span > minPinchDeltaPx) {
                                    initialSpan = span
                                }
                            } else if (span < initialSpan * 0.72f && (initialSpan - span) >= minPinchDeltaPx) {
                                triggered = true
                                for (i in changes.indices) {
                                    val c = changes[i]
                                    if (c.pressed) c.consume()
                                }
                                pinchHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dispatch(LauncherCommand.OpenPagesOverview)
                            }
                        } else if (pressedCount < 2) {
                            initialSpan = -1f
                        }
                    }
                }
            }
            .pointerInput(resizingWidgetId, isDragActive, isDoubleTapEnabled, homeGestureGuard) {
                detectTapGestures(
                    onDoubleTap = if (isDoubleTapEnabled && resizingWidgetId == null && !isDragActive) {
                        {
                            if (!homeGestureGuard.suppressDoubleTapForGesture) {
                                latestOnDoubleTap()
                            }
                        }
                    } else {
                        null
                    },
                    onTap = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (resizingWidgetId != null) {
                            dispatch(LauncherCommand.FinishResizeWidget)
                        }
                    },
                    onLongPress = {
                        if (resizingWidgetId != null) {
                            dispatch(LauncherCommand.FinishResizeWidget)
                        } else if (!isDragActive) {
                            latestOnLongPressEmpty()
                        }
                    }
                )
            }
            .pointerInput(isSwipeUpEnabled, isSwipeDownEnabled, density, homeGestureGuard) {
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
                        if (triggeredInGesture || latestIsDragActive || latestResizingWidgetId != null) {
                            return@detectVerticalDragGestures
                        }
                        if (dragAmount < 0f && isSwipeUpEnabled) {
                            if (homeGestureGuard.isSwipeUpBlocked()) {
                                accumulatedUp = 0f
                                return@detectVerticalDragGestures
                            }
                            accumulatedDown = 0f
                            accumulatedUp += -dragAmount
                            if (accumulatedUp >= swipeThresholdPx) {
                                triggeredInGesture = true
                                accumulatedUp = 0f
                                if (homeGestureGuard.tryClaimVerticalSwipe()) {
                                    latestOnSwipeUp()
                                }
                            }
                        } else if (dragAmount > 0f && isSwipeDownEnabled) {
                            if (homeGestureGuard.isSwipeDownBlocked()) {
                                accumulatedDown = 0f
                                return@detectVerticalDragGestures
                            }
                            accumulatedUp = 0f
                            accumulatedDown += dragAmount
                            if (accumulatedDown >= swipeThresholdPx) {
                                triggeredInGesture = true
                                accumulatedDown = 0f
                                if (homeGestureGuard.tryClaimVerticalSwipe()) {
                                    latestOnSwipeDown()
                                }
                            }
                        }
                    }
                )
            }
            .systemBarsPadding()
    ) {
        val activePageRemovePadding by remember(state.pages, pagerState) {
            derivedStateOf { state.pages.getOrNull(pagerState.currentPage)?.removePadding == true }
        }
        val pagerHorizMarginPx = if (activePageRemovePadding) 0f else with(density) { state.settings.homeHorizontalMarginDp.dp.toPx() }
        val pagerVertMarginPx = if (activePageRemovePadding) 0f else with(density) { state.settings.homeVerticalMarginDp.dp.toPx() }
        val pagerHasIndicator = state.settings.showPageIndicator && state.pages.size > 1
        val allPagesPinnedEntries = remember(state.pages) {
            buildList<Pair<Int, HomeItem>> {
                state.pages.forEachIndexed { idx, p ->
                    p.items.forEach { item ->
                        if (item.pinMode == HomeItemPinMode.ALL_PAGES) {
                            add(idx to item)
                        }
                    }
                }
            }
        }
        val homeHorizontalMargin = state.settings.homeHorizontalMarginDp.dp
        val homeVerticalMargin = state.settings.homeVerticalMarginDp.dp
        val tilePadding = state.settings.iconTilePaddingDp.dp
        val tileLabelGap = (tilePadding * 0.6f + 2.dp).coerceIn(2.dp, 7.dp)
        val showIndicatorRow = state.settings.showPageIndicator && state.pages.size > 1

        LaunchedEffect(density.density) {
            bounds.onRegisterDensityScale(density.density)
        }
        var activeResizeGuides by remember { mutableStateOf(FreeformGuides()) }
        LaunchedEffect(resizingWidgetId) {
            if (resizingWidgetId == null && !activeResizeGuides.isEmpty) {
                activeResizeGuides = FreeformGuides()
            }
        }
        val transitions = LocalLauncherTransitions.current
        val workspaceScaleState = animateFloatAsState(
            targetValue = if (isDropTargetActive) DRAG_WORKSPACE_SCALE else 1f,
            animationSpec = transitions.spatialSpec(0.95f),
            label = "aosp_workspace_scale"
        )
        val workspaceOffsetYPxState = animateFloatAsState(
            targetValue = if (isDropTargetActive) with(density) { DRAG_WORKSPACE_OFFSET_Y_DP.toPx() } else 0f,
            animationSpec = transitions.spatialSpec(0.95f),
            label = "aosp_workspace_offset_y"
        )

        Column(modifier = Modifier.fillMaxSize()) {
            fun resolveItemDragState(item: HomeItem, isCurrentPage: Boolean): HomePlacedItemDragState {
                val mergeHit = isCurrentPage && when (val h = hoverTarget) {
                    is HoverTarget.HomeApp -> h.itemId == item.id
                    is HoverTarget.HomeFolder -> h.itemId == item.id
                    else -> false
                }
                return HomePlacedItemDragState(
                    effectiveRect = if (isCurrentPage) {
                        drag.previewReflowPositions[item.id] ?: item.gridRect()
                    } else {
                        item.gridRect()
                    },
                    isResizing = resizingWidgetId == item.id,
                    anyWidgetResizing = resizingWidgetId != null,
                    isBeingDragged = draggedHomeItemId == item.id,
                    isMergeHighlighted = mergeHit,
                    showOtherWidgetGuides = resizingWidgetId != null || isDragActive || drag.highlightWidgetBorders
                )
            }
            Box(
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
            ) {
            // Subtle AOSP peeking neighbor-page edge silhouettes during spring-loaded drag
            if (isDropTargetActive) {
                val curIdx = pagerState.currentPage
                val peekCornerDp = LocalLauncherCornerRadiusDp.current.coerceIn(0, 24).dp
                val peekShapeLeft = remember(peekCornerDp) { RoundedCornerShape(topEnd = peekCornerDp, bottomEnd = peekCornerDp) }
                val peekShapeRight = remember(peekCornerDp) { RoundedCornerShape(topStart = peekCornerDp, bottomStart = peekCornerDp) }
                if (curIdx > 0 || state.pages.size < HomeGridConfig.MAX_PAGES) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(16.dp)
                            .fillMaxSize(0.76f)
                            .graphicsLayer { translationY = workspaceOffsetYPxState.value }
                            .clip(peekShapeLeft)
                            .background(palette.homeTextPrimary.copy(alpha = if (curIdx > 0) 0.14f else 0.08f))
                            .border(1.dp, palette.homeTextPrimary.copy(alpha = 0.24f), peekShapeLeft)
                    )
                }
                if (curIdx < state.pages.lastIndex || state.pages.size < HomeGridConfig.MAX_PAGES) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(16.dp)
                            .fillMaxSize(0.76f)
                            .graphicsLayer { translationY = workspaceOffsetYPxState.value }
                            .clip(peekShapeRight)
                            .background(palette.homeTextPrimary.copy(alpha = if (curIdx < state.pages.lastIndex) 0.14f else 0.08f))
                            .border(1.dp, palette.homeTextPrimary.copy(alpha = 0.24f), peekShapeRight)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = workspaceScaleState.value
                        scaleY = workspaceScaleState.value
                        translationY = workspaceOffsetYPxState.value
                    }
            ) {
            HorizontalPager(
                state = pagerState,
                key = { index -> state.pages.getOrNull(index)?.id ?: index },
                beyondViewportPageCount = if (state.pages.size > 1) 1 else 0,
                userScrollEnabled = state.pages.size > 1 && !isDragActive && resizingWidgetId == null,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val page = state.pages.getOrNull(pageIndex) ?: return@HorizontalPager
                val isCurrentPage by remember(pagerState, pageIndex) {
                    derivedStateOf { pagerState.currentPage == pageIndex }
                }
                CompositionLocalProvider(LocalIsCurrentHomePage provides isCurrentPage) {

                val pageCardShape = MaterialTheme.shapes.extraLarge
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isDropTargetActive) {
                                Modifier
                                    .clip(pageCardShape)
                                    .background(palette.homeTextPrimary.copy(alpha = if (isCurrentPage) 0.07f else 0.03f))
                                    .border(
                                        width = if (isCurrentPage) 1.5.dp else 1.dp,
                                        color = if (isCurrentPage) palette.primary.copy(alpha = 0.62f) else palette.homeTextPrimary.copy(alpha = 0.2f),
                                        shape = pageCardShape
                                    )
                            } else {
                                Modifier
                            }
                        )
                        .padding(
                            start = if (page.removePadding) 0.dp else homeHorizontalMargin,
                            end = if (page.removePadding) 0.dp else homeHorizontalMargin,
                            top = if (page.removePadding) 0.dp else homeVerticalMargin,
                            bottom = if (showIndicatorRow || page.removePadding) 0.dp else homeVerticalMargin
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
                    val edgeScrollPxPerSec = with(density) { 840.dp.toPx() }

                    LaunchedEffect(
                        page.verticalScrollEnabled,
                        isDropTargetActive,
                        isCurrentPage
                    ) {
                        if (!page.verticalScrollEnabled || !isDropTargetActive || !isCurrentPage) {
                            return@LaunchedEffect
                        }
                        snapshotFlow {
                            val y = latestGetDragPosY()
                            val vp = viewportHolder.rect
                            when {
                                y == null || vp == null -> 0
                                y > vp.bottom - edgeScrollZonePx && pageScrollState.canScrollForward -> 1
                                y < vp.top + edgeScrollZonePx && pageScrollState.canScrollBackward -> -1
                                else -> 0
                            }
                        }
                            .distinctUntilChanged()
                            .collectLatest { dir ->
                                if (dir == 0) return@collectLatest
                                var lastFrameNanos = 0L
                                while (true) {
                                    val frameNanos = withFrameNanos { it }
                                    val dtSec = if (lastFrameNanos == 0L) {
                                        0.016f
                                    } else {
                                        ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                                    }
                                    lastFrameNanos = frameNanos
                                    pageScrollState.scrollBy(edgeScrollPxPerSec * dtSec * dir)
                                }
                            }
                    }

                    val pageGesturesAllowed = !isDragActive && resizingWidgetId == null
                    val pageBoundaryNestedScroll = rememberBoundaryOverscrollConnection(
                        tracker = pageBoundaryTracker,
                        enableDown = pageGesturesAllowed && isSwipeDownEnabled,
                        enableUp = pageGesturesAllowed && isSwipeUpEnabled,
                        dragThresholdPx = pageSwipeThresholdPx,
                        flingThresholdPx = pageSwipeThresholdPx * 11f,
                        isAtTop = { !page.verticalScrollEnabled || pageScrollState.value == 0 },
                        isAtBottom = { !page.verticalScrollEnabled || !pageScrollState.canScrollForward },
                        isDownAllowed = { !homeGestureGuard.isSwipeDownBlocked() },
                        isUpAllowed = { !homeGestureGuard.isSwipeUpBlocked() },
                        onSwipeDown = {
                            if (homeGestureGuard.tryClaimVerticalSwipe()) {
                                latestOnSwipeDown()
                            }
                        },
                        onSwipeUp = {
                            if (homeGestureGuard.tryClaimVerticalSwipe()) {
                                latestOnSwipeUp()
                            }
                        }
                    )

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
                        val gridViewportWidthDp = maxWidth
                        val gridViewportHeightDp = maxHeight
                        val viewportWidthPx = with(density) { maxWidth.toPx() }
                        val fullCols = state.settings.homeColumns
                        val fullRows = state.settings.homeRows
                        val showEditBuffer = !state.settings.lockLayoutEditing && (
                            (isDropTargetActive && isCurrentPage) ||
                                (resizingWidgetId != null && page.items.any { it.id == resizingWidgetId })
                            )
                        val canvasSubRows = state.pageCanvasSubRows(page, includeEditBuffer = showEditBuffer)
                        val cellWidthDp = maxWidth / fullCols
                        val cellHeightDp = maxHeight / fullRows
                        val subCellWidthDp = maxWidth / state.subColumns
                        val subCellHeightDp = maxHeight / state.subRows
                        val baseCanvasHeightDp = state.pageCanvasHeightDp(page, gridViewportHeightDp.value, includeEditBuffer = showEditBuffer).dp
                        val subCellWidthPx = with(density) { subCellWidthDp.toPx() }
                        val subCellHeightPx = with(density) { subCellHeightDp.toPx() }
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
                        val isPageWidgetLongPressSuppressed: () -> Boolean = remember(
                            isWidgetLongPressSuppressed,
                            effectiveVerticalScroll,
                            pageScrollState,
                            lastPageScrollEndMs
                        ) {
                            {
                                isWidgetLongPressSuppressed() ||
                                    (effectiveVerticalScroll && (
                                        pageScrollState.isScrollInProgress ||
                                            (SystemClock.uptimeMillis() - lastPageScrollEndMs[0]) < 250L
                                        ))
                            }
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
                                .pointerInput(pageBoundaryTracker, pageScrollState, effectiveVerticalScroll) {
                                    awaitEachGesture {
                                        awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Initial
                                        )
                                        pageBoundaryTracker.onTouchDown(
                                            isRestingAtTop = if (effectiveVerticalScroll) {
                                                pageScrollState.value == 0 && !pageScrollState.isScrollInProgress
                                            } else {
                                                true
                                            },
                                            isRestingAtBottom = if (effectiveVerticalScroll) {
                                                !pageScrollState.canScrollForward && !pageScrollState.isScrollInProgress
                                            } else {
                                                true
                                            }
                                        )
                                    }
                                }
                                .nestedScroll(pageBoundaryNestedScroll)
                                .then(
                                    if (effectiveVerticalScroll) {
                                        Modifier.verticalScroll(
                                            state = pageScrollState,
                                            enabled = !isDragActive && resizingWidgetId == null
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
                        // Subtle freeform canvas guide frame + center axis while dragging or resizing
                        val showFreeformCanvasChrome = isCurrentPage && (isDropTargetActive || (resizingWidgetId != null && page.items.any { it.id == resizingWidgetId }))
                        if (showFreeformCanvasChrome) {
                            val borderColor = palette.homeTextPrimary.copy(alpha = 0.16f)
                            val centerColor = palette.homeTextPrimary.copy(alpha = 0.14f)
                            val dotColor = palette.homeTextPrimary.copy(alpha = 0.22f)
                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        val strokePx = 0.75.dp.toPx()
                                        drawRect(color = borderColor, style = Stroke(width = strokePx))
                                        drawLine(
                                            color = centerColor,
                                            start = Offset(size.width * 0.5f, 0f),
                                            end = Offset(size.width * 0.5f, size.height),
                                            strokeWidth = strokePx
                                        )
                                        val stepX = size.width / 10f
                                        val stepY = 32.dp.toPx()
                                        val rPx = 1.dp.toPx()
                                        var y = stepY
                                        while (y < size.height) {
                                            for (cx in 1 until 10) {
                                                drawCircle(dotColor, rPx, Offset(cx * stepX, y))
                                            }
                                            y += stepY
                                        }
                                    }
                            )
                        }

                        // Highlighted freeform drop ghost with live X/Y & W×H badge
                        if (isCurrentPage && hoverTarget is HoverTarget.HomeGridSlot) {
                            val ff = hoverTarget.freeformRect
                            val ghostX = if (ff != null) gridViewportWidthDp * (ff.xPct / 100f) else subCellWidthDp * hoverTarget.rect.col
                            val ghostY = if (ff != null) ff.yDp.dp else subCellHeightDp * hoverTarget.rect.row
                            val ghostW = if (ff != null) gridViewportWidthDp * (ff.widthPct / 100f) else subCellWidthDp * hoverTarget.rect.colSpan
                            val ghostH = if (ff != null) ff.heightDp.dp else subCellHeightDp * hoverTarget.rect.rowSpan
                            val ghostColor = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.26f) else palette.danger.copy(alpha = 0.26f)
                            val ghostBorder = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.90f) else palette.danger
                            Box(
                                modifier = Modifier
                                    .offset(x = ghostX, y = ghostY)
                                    .width(ghostW)
                                    .height(ghostH)
                                    .padding(2.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .background(ghostColor)
                                    .border(2.dp, ghostBorder, MaterialTheme.shapes.large),
                                contentAlignment = Alignment.Center
                            ) {
                                if (ff != null) {
                                    Text(
                                        text = "${ff.xPct.roundToInt()}%, ${ff.yDp.roundToInt()}dp • ${ff.widthPct.roundToInt()}%×${ff.heightDp.roundToInt()}dp",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(PillShape)
                                            .background(palette.primaryContainer.copy(alpha = 0.92f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Live magnetic alignment guide lines (during both drag and 8-handle resize)
                        val activeCanvasGuides = when {
                            isCurrentPage && hoverTarget is HoverTarget.HomeGridSlot && !hoverTarget.guides.isEmpty -> hoverTarget.guides
                            isCurrentPage && resizingWidgetId != null && !activeResizeGuides.isEmpty -> activeResizeGuides
                            else -> null
                        }
                        if (activeCanvasGuides != null) {
                            val guideColor = palette.primary
                            val glowColor = palette.primary.copy(alpha = 0.28f)
                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        val lineW = 1.25.dp.toPx()
                                        val glowW = 3.5.dp.toPx()
                                        activeCanvasGuides.verticalPct.forEach { xPct ->
                                            val x = (xPct / 100f) * size.width
                                            drawLine(glowColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = glowW)
                                            drawLine(guideColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = lineW)
                                        }
                                        activeCanvasGuides.horizontalDp.forEach { yDp ->
                                            val y = yDp.dp.toPx()
                                            drawLine(glowColor, Offset(0f, y), Offset(size.width, y), strokeWidth = glowW)
                                            drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = lineW)
                                        }
                                    }
                            )
                        }

                        // Empty page hint
                        if (page.items.isEmpty() && allPagesPinnedEntries.isEmpty() && !isDragActive) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val emptyHintShadow = remember(palette.homeTextShadow) {
                                        Shadow(color = palette.homeTextShadow, offset = Offset(0f, 1.4f), blurRadius = 5.0f)
                                    }
                                    Text(
                                        text = if (pageIndex == state.safePrimaryPageIndex) {
                                            "Long-press wallpaper for widgets, folders & settings"
                                        } else {
                                            "Page ${pageIndex + 1} is empty"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(shadow = emptyHintShadow),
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
                                        style = MaterialTheme.typography.bodySmall.copy(shadow = emptyHintShadow),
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
                            else -> null
                        }
                        val pageRenderMetrics = remember(
                            pageIndex,
                            canvasSubRows,
                            gridViewportWidthDp,
                            gridViewportHeightDp,
                            viewportWidthPx,
                            density.density,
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
                                viewportWidthDp = gridViewportWidthDp,
                                gridViewportHeightDp = gridViewportHeightDp,
                                viewportWidthPx = viewportWidthPx,
                                densityScale = density.density,
                                subCellWidthDp = subCellWidthDp,
                                subCellHeightDp = subCellHeightDp,
                                subCellWidthPx = subCellWidthPx,
                                subCellHeightPx = subCellHeightPx,
                                adaptiveIconSize = adaptiveIconSize,
                                tilePadding = tilePadding,
                                tileLabelGap = tileLabelGap,
                                effectiveVerticalScroll = effectiveVerticalScroll,
                                onActiveResizeGuidesChange = { activeResizeGuides = it }
                            )
                        }
                        val scrollingItems = remember(page.items) {
                            page.items.filter { it.pinMode == HomeItemPinMode.NONE }
                        }
                        // Render unpinned items inside the scrollable canvas
                        HomeVirtualizedItemsHost(
                            items = scrollingItems,
                            effectiveVerticalScroll = effectiveVerticalScroll,
                            subColumns = state.subColumns,
                            subRows = state.subRows,
                            canvasHeightDp = baseCanvasHeightDp.value,
                            viewportHeightDp = gridViewportHeightDp.value,
                            densityScale = density.density,
                            pageScrollState = pageScrollState,
                            keepAliveItemId = hoveredKeepAliveItemId,
                            resizingWidgetId = resizingWidgetId,
                            draggedHomeItemId = draggedHomeItemId
                        ) { item ->
                            HomePlacedItem(
                                item = item,
                                state = state,
                                data = data,
                                itemDrag = resolveItemDragState(item, isCurrentPage),
                                interactions = interactions,
                                metrics = pageRenderMetrics,
                                appIconByPackage = appIconByPackage,
                                isPageWidgetLongPressSuppressed = isPageWidgetLongPressSuppressed,
                                guardedOnLongPressWidget = guardedOnLongPressWidget
                            )
                        }
                        }
                        }
                        }

                        // Pinned-on-this-page widgets stay fixed above vertical scrolling content
                        val pagePinnedItems = remember(page.items) {
                            page.items.filter { it.pinMode == HomeItemPinMode.THIS_PAGE }
                        }
                        if (pagePinnedItems.isNotEmpty()) {
                            val pinnedPageMetrics = remember(
                                pageIndex,
                                state.subRows,
                                gridViewportWidthDp,
                                gridViewportHeightDp,
                                viewportWidthPx,
                                density.density,
                                subCellWidthDp,
                                subCellHeightDp,
                                subCellWidthPx,
                                subCellHeightPx,
                                adaptiveIconSize,
                                tilePadding,
                                tileLabelGap
                            ) {
                                HomePageRenderMetrics(
                                    pageIndex = pageIndex,
                                    canvasSubRows = state.subRows,
                                    viewportWidthDp = gridViewportWidthDp,
                                    gridViewportHeightDp = gridViewportHeightDp,
                                    viewportWidthPx = viewportWidthPx,
                                    densityScale = density.density,
                                    subCellWidthDp = subCellWidthDp,
                                    subCellHeightDp = subCellHeightDp,
                                    subCellWidthPx = subCellWidthPx,
                                    subCellHeightPx = subCellHeightPx,
                                    adaptiveIconSize = adaptiveIconSize,
                                    tilePadding = tilePadding,
                                    tileLabelGap = tileLabelGap,
                                    effectiveVerticalScroll = false,
                                    onActiveResizeGuidesChange = { activeResizeGuides = it }
                                )
                            }
                            CompositionLocalProvider(LocalWallpaperBlurScrollContext provides pageBlurScrollContext) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    pagePinnedItems.forEach { pinnedItem ->
                                        HomePlacedItem(
                                            item = pinnedItem,
                                            state = state,
                                            data = data,
                                            itemDrag = resolveItemDragState(pinnedItem, isCurrentPage),
                                            interactions = interactions,
                                            metrics = pinnedPageMetrics,
                                            appIconByPackage = appIconByPackage,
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

            // Pinned-on-all-pages widgets stay fixed across horizontal page swipes & vertical scrolls
            if (allPagesPinnedEntries.isNotEmpty()) {
                val overlayView = LocalView.current
                val overlayOriginLoc = remember { IntArray(2) }
                val allPagesBlurCtx = remember(pagerState) {
                    WallpaperBlurScrollContext(
                        windowOrigin = { Offset(overlayOriginLoc[0].toFloat(), overlayOriginLoc[1].toFloat()) },
                        scrollOffsetYPx = { 0f },
                        pagerOffsetPx = { 0f },
                        isScrolling = { pagerState.isScrollInProgress }
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = if (activePageRemovePadding) 0.dp else homeHorizontalMargin,
                            end = if (activePageRemovePadding) 0.dp else homeHorizontalMargin,
                            top = if (activePageRemovePadding) 0.dp else homeVerticalMargin,
                            bottom = if (showIndicatorRow || activePageRemovePadding) 0.dp else homeVerticalMargin
                        )
                        .onGloballyPositioned {
                            overlayView.getLocationOnScreen(overlayOriginLoc)
                        }
                ) {
                    val fullCols = state.settings.homeColumns
                    val fullRows = state.settings.homeRows
                    val cellWidthDp = maxWidth / fullCols
                    val cellHeightDp = maxHeight / fullRows
                    val subCellWidthDp = maxWidth / state.subColumns
                    val subCellHeightDp = maxHeight / state.subRows
                    val subCellWidthPx = with(density) { subCellWidthDp.toPx() }
                    val subCellHeightPx = with(density) { subCellHeightDp.toPx() }
                    val baseIconSize = (minOf(cellWidthDp, cellHeightDp) * 0.64f).coerceIn(32.dp, 60.dp)
                    val maxSafeIconSize = minOf(
                        cellWidthDp - (tilePadding * 2),
                        cellHeightDp - (tilePadding * 2 + tileLabelGap + 16.dp)
                    ).coerceAtLeast(24.dp)
                    val adaptiveIconSize = (baseIconSize * (state.settings.iconSizePercent / 100f))
                        .coerceIn(24.dp, minOf(96.dp, maxSafeIconSize))
                    val viewportW = maxWidth
                    val viewportH = maxHeight
                    val allPagesViewportWidthPx = with(density) { maxWidth.toPx() }
                    CompositionLocalProvider(
                        LocalIsCurrentHomePage provides true,
                        LocalWallpaperBlurScrollContext provides allPagesBlurCtx
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            allPagesPinnedEntries.forEach { (ownerPageIdx, pinnedItem) ->
                                key(pinnedItem.id) {
                                val ownerMetrics = remember(
                                    ownerPageIdx,
                                    state.subRows,
                                    viewportW,
                                    viewportH,
                                    allPagesViewportWidthPx,
                                    density.density,
                                    subCellWidthDp,
                                    subCellHeightDp,
                                    subCellWidthPx,
                                    subCellHeightPx,
                                    adaptiveIconSize,
                                    tilePadding,
                                    tileLabelGap
                                ) {
                                    HomePageRenderMetrics(
                                        pageIndex = ownerPageIdx,
                                        canvasSubRows = state.subRows,
                                        viewportWidthDp = viewportW,
                                        gridViewportHeightDp = viewportH,
                                        viewportWidthPx = allPagesViewportWidthPx,
                                        densityScale = density.density,
                                        subCellWidthDp = subCellWidthDp,
                                        subCellHeightDp = subCellHeightDp,
                                        subCellWidthPx = subCellWidthPx,
                                        subCellHeightPx = subCellHeightPx,
                                        adaptiveIconSize = adaptiveIconSize,
                                        tilePadding = tilePadding,
                                        tileLabelGap = tileLabelGap,
                                        effectiveVerticalScroll = false,
                                        onActiveResizeGuidesChange = { activeResizeGuides = it }
                                    )
                                }
                                HomePlacedItem(
                                    item = pinnedItem,
                                    state = state,
                                    data = data,
                                    itemDrag = resolveItemDragState(pinnedItem, true),
                                    interactions = interactions,
                                    metrics = ownerMetrics,
                                    appIconByPackage = appIconByPackage,
                                    isPageWidgetLongPressSuppressed = isWidgetLongPressSuppressed,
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

            // Optional multi-page dot indicator (isolated scope avoids recomposing HomeScreen on swipes)
            if (state.settings.showPageIndicator && state.pages.size > 1) {
                HomePageIndicator(
                    pageCount = state.pages.size,
                    primaryPageIndex = state.safePrimaryPageIndex,
                    pagerState = pagerState,
                    onClick = { dispatch(LauncherCommand.OpenPagesOverview) }
                )
            }
        }

    }
    }
}




@Composable
private fun HomePageIndicator(
    pageCount: Int,
    primaryPageIndex: Int,
    pagerState: PagerState,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val currentPage = pagerState.currentPage
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pageCount) { index ->
                val active = currentPage == index
                val isPrimary = index == primaryPageIndex
                val dotWidth by animateDpAsState(
                    targetValue = if (isPrimary) (if (active) 16.dp else 10.dp) else (if (active) 10.dp else 6.dp),
                    animationSpec = transitions.spatialSpec(0.80f),
                    label = "home_dot_w_$index"
                )
                val dotHeight by animateDpAsState(
                    targetValue = if (active) 8.dp else 6.dp,
                    animationSpec = transitions.spatialSpec(0.80f),
                    label = "home_dot_h_$index"
                )
                val dotColor by animateColorAsState(
                    targetValue = if (active) palette.homeDotActive else palette.homeDotInactive,
                    animationSpec = transitions.effectsSpec(0.75f),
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
