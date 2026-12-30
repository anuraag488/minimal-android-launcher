package com.anu.launcher

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HoverTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos

internal const val DRAG_WORKSPACE_SCALE = 0.86f
internal val DRAG_WORKSPACE_OFFSET_Y_DP = 26.dp

internal fun transformGridBoundsForDragZoom(
    unscaled: Rect?,
    isZoomedOut: Boolean,
    offsetYPx: Float
): Rect? {
    if (unscaled == null || !isZoomedOut) return unscaled
    val cx = (unscaled.left + unscaled.right) * 0.5f
    val cy = (unscaled.top + unscaled.bottom) * 0.5f
    val halfW = unscaled.width * 0.5f * DRAG_WORKSPACE_SCALE
    val halfH = unscaled.height * 0.5f * DRAG_WORKSPACE_SCALE
    return Rect(
        left = cx - halfW,
        top = cy - halfH + offsetYPx,
        right = cx + halfW,
        bottom = cy + halfH + offsetYPx
    )
}

internal data class ActiveDragDerivedFlags(
    val isDragActive: Boolean = false,
    val isOverHomeCanvas: Boolean = false,
    val isDraggingInDrawer: Boolean = false,
    val draggedHomeItemId: String? = null,
    val draggedDrawerAppKey: String? = null,
    val draggedDrawerShortcutId: String? = null,
    val draggedDrawerContactLookupKey: String? = null
)

@Stable
internal class LauncherDragSession(
    val isDragSessionActive: Boolean,
    val dragEdgeDirection: Int,
    val hoverTarget: HoverTarget?,
    val previewReflowPositions: Map<String, GridRect>,
    val flags: ActiveDragDerivedFlags,
    val onEndDragAction: (Boolean) -> Unit
)

@Composable
internal fun rememberLauncherDragSession(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
): LauncherDragSession {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val topZoneHeightPx = with(density) { 96.dp.toPx() }
    val topRemoveExtraPx = with(density) { 6.dp.toPx() }
    val minTopChromeBlockPx = with(density) { 148.dp.toPx() }
    val workspaceOffsetYPx = with(density) { DRAG_WORKSPACE_OFFSET_Y_DP.toPx() }
    val resolveTopRemoveBottomY: () -> Float = {
        val measured = ui.layout.topActionRowBottomY
        if (measured > 0f) measured + topRemoveExtraPx else topZoneHeightPx
    }

    val isDragSessionActive by remember(ui) {
        derivedStateOf { ui.activeDrag != null }
    }
    LaunchedEffect(isDragSessionActive) {
        if (!isDragSessionActive) {
            ui.layout.topPagePillBounds.clear()
            ui.layout.topActionRowBottomY = 0f
            ui.layout.hoveredFolderDropId = null
        }
    }

    // Edge-hover auto page switching while dragging over the spring-loaded Home workspace.
    val edgeMarginPx = with(density) { 44.dp.toPx() }
    val deepBezelPx = with(density) { 24.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection by remember(ui, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topZoneHeightPx, topRemoveExtraPx, minTopChromeBlockPx) {
        derivedStateOf {
            @Suppress("UNUSED_VARIABLE")
            val layoutTick = ui.layout.dragLayoutVersion
            val drag = ui.activeDrag
            val width = ui.rootSize.width.toFloat()
            val topChromeBlockY = maxOf(resolveTopRemoveBottomY(), minTopChromeBlockPx)
            if (drag == null || !drag.isOverHomeCanvas || width <= 0f || drag.currentPosition.y < topChromeBlockY) {
                0
            } else if (drag.currentPosition.x < edgeMarginPx) {
                val startedInLeftEdge = drag.startPosition.x < edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x <= deepBezelPx ||
                    (drag.startPosition.x - drag.currentPosition.x) >= edgePushDeltaPx
                if (!startedInLeftEdge || pushedIntentionally) -1 else 0
            } else if (drag.currentPosition.x > width - edgeMarginPx) {
                val startedInRightEdge = drag.startPosition.x > width - edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x >= width - deepBezelPx ||
                    (drag.currentPosition.x - drag.startPosition.x) >= edgePushDeltaPx
                if (!startedInRightEdge || pushedIntentionally) +1 else 0
            } else {
                0
            }
        }
    }

    val latestPages by rememberUpdatedState(stateHolder.pagesSlice)
    LaunchedEffect(dragEdgeDirection) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        while (true) {
            val pagesNow = latestPages
            val pageCount = pagesNow.size.coerceAtLeast(1)
            val current = pagerState.settledPage.coerceIn(0, pageCount - 1)
            val currentPageObj = pagesNow.getOrNull(current)
            val currentHasContent = currentPageObj != null && currentPageObj.items.isNotEmpty()
            val isCreatingNewPage = (dragEdgeDirection < 0 && current == 0) ||
                (dragEdgeDirection > 0 && current >= pageCount - 1)
            if (isCreatingNewPage && !currentHasContent) {
                break
            }
            delay(if (isCreatingNewPage) 650L else 300L)
            val livePages = latestPages
            val liveCount = livePages.size.coerceAtLeast(1)
            val liveCurrent = pagerState.settledPage.coerceIn(0, liveCount - 1)
            val firstHasContent = livePages.getOrNull(0)?.items?.isNotEmpty() == true
            val liveCurHasContent = livePages.getOrNull(liveCurrent)?.items?.isNotEmpty() == true
            if (dragEdgeDirection < 0) {
                if (liveCurrent > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent - 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && firstHasContent) {
                    if (stateHolder.addHomePageAtLeft()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        ui.activeDrag = ui.activeDrag?.let { active ->
                            active.copy(payload = active.payload.shiftSourcePageIndex(+1))
                        }
                        callbacks.onShowToast("Added page on left")
                        withFrameNanos { }
                        pagerState.animateScrollToPage(0)
                    }
                    break
                } else {
                    break
                }
            } else if (dragEdgeDirection > 0) {
                if (liveCurrent < liveCount - 1) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent + 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && liveCurHasContent) {
                    val prevCount = stateHolder.state.pages.size
                    val newIdx = stateHolder.addHomePage()
                    if (stateHolder.state.pages.size > prevCount) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        withFrameNanos { }
                        pagerState.animateScrollToPage(newIdx)
                    }
                    break
                } else {
                    break
                }
            }
        }
    }

    val drawerDropExtraPx = with(density) { 88.dp.toPx() }
    val getDrawerHomeDropY: () -> Float = {
        val topRemoveY = resolveTopRemoveBottomY()
        if (ui.isDrawerOpen) {
            maxOf(topRemoveY, ui.layout.fullDrawerTopY + drawerDropExtraPx)
        } else {
            topRemoveY
        }
    }

    val hoverTarget by remember(
        ui,
        stateHolder,
        currentPageIndex,
        topZoneHeightPx,
        topRemoveExtraPx,
        drawerDropExtraPx,
        workspaceOffsetYPx
    ) {
        derivedStateOf {
            @Suppress("UNUSED_VARIABLE")
            val layoutTick = ui.layout.dragLayoutVersion
            val drag = ui.activeDrag
            if (drag == null || !drag.hasEnteredDragMode) {
                null
            } else {
                val topRemoveY = resolveTopRemoveBottomY()
                val dropY = if (ui.isDrawerOpen) {
                    maxOf(topRemoveY, ui.layout.fullDrawerTopY + drawerDropExtraPx)
                } else {
                    topRemoveY
                }
                val rawGridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex]
                val zoomedGridBounds = transformGridBoundsForDragZoom(
                    unscaled = rawGridBounds,
                    isZoomedOut = drag.isOverHomeCanvas,
                    offsetYPx = workspaceOffsetYPx
                )
                computeHoverTarget(
                    drag = drag,
                    state = stateHolder.state,
                    currentPageIndex = currentPageIndex,
                    rootSize = ui.rootSize,
                    topZoneHeightPx = topRemoveY,
                    drawerHomeDropY = dropY,
                    gridBounds = zoomedGridBounds,
                    pageScrollY = ui.layout.getPageScrollY(currentPageIndex),
                    drawerTileBounds = ui.layout.drawerTileBounds,
                    widgetFolderBounds = ui.layout.widgetFolderBounds,
                    isFullDrawerOpen = ui.isDrawerOpen,
                    topPagePillBounds = ui.layout.topPagePillBounds,
                    densityScale = density.density
                )
            }
        }
    }

    // AOSP Launcher3 dwell-debounced live push-aside reflow preview (130ms) so fast sweeps
    // across the screen never jitter neighboring icons, while pausing smoothly parts them.
    var previewReflowPositions by remember { mutableStateOf<Map<String, GridRect>>(emptyMap()) }
    val slotHover = hoverTarget as? HoverTarget.HomeGridSlot
    LaunchedEffect(slotHover?.rect, slotHover?.canPlace, slotHover?.reflowPositions, currentPageIndex) {
        val nextReflow = slotHover?.takeIf { it.canPlace }?.reflowPositions.orEmpty()
        if (nextReflow.isEmpty()) {
            if (previewReflowPositions.isNotEmpty()) {
                previewReflowPositions = emptyMap()
            }
            return@LaunchedEffect
        }
        delay(130L)
        if (previewReflowPositions != nextReflow) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            previewReflowPositions = nextReflow
        }
    }

    // Tactile tick when entering folder-merge rings or Remove/Uninstall danger pills
    val hapticHoverKey = when (val h = hoverTarget) {
        is HoverTarget.HomeApp -> "merge_app:${h.itemId}"
        is HoverTarget.HomeFolder -> "merge_folder:${h.itemId}"
        HoverTarget.TopRemoveZone -> "top_remove"
        HoverTarget.TopUninstallZone -> "top_uninstall"
        is HoverTarget.TopPageDropZone -> "page_pill:${h.pageIndex}"
        else -> null
    }
    LaunchedEffect(hapticHoverKey) {
        if (hapticHoverKey != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val hoveredDropFolderId = when (val h = hoverTarget) {
        is HoverTarget.DrawerFolder -> h.folderId
        is HoverTarget.HomeFolder -> h.folderId
        else -> null
    }
    LaunchedEffect(hoveredDropFolderId) {
        ui.layout.hoveredFolderDropId = hoveredDropFolderId
    }

    val hoveredTopPageIndex = (hoverTarget as? HoverTarget.TopPageDropZone)?.pageIndex
    LaunchedEffect(hoveredTopPageIndex) {
        val targetIdx = hoveredTopPageIndex ?: return@LaunchedEffect
        if (targetIdx == pagerState.currentPage) return@LaunchedEffect
        delay(280L)
        if (targetIdx in latestPages.indices && targetIdx != pagerState.currentPage) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val activeDragFlags by remember(ui) {
        derivedStateOf {
            val drag = ui.activeDrag
            val entered = drag?.hasEnteredDragMode == true
            val payload = if (entered) drag.payload else null
            val homeId = payload?.homeItemIdOrNull
            val inDrawer = drag != null && entered && drag.isDrawerSide
            ActiveDragDerivedFlags(
                isDragActive = entered,
                isOverHomeCanvas = drag?.isOverHomeCanvas == true,
                isDraggingInDrawer = inDrawer,
                draggedHomeItemId = homeId,
                draggedDrawerAppKey = (payload as? DragPayload.DrawerApp)?.appKey,
                draggedDrawerShortcutId = (payload as? DragPayload.DrawerShortcut)?.shortcutId,
                draggedDrawerContactLookupKey = (payload as? DragPayload.DrawerContact)?.lookupKey
            )
        }
    }

    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestResolveTopRemoveY by rememberUpdatedState(resolveTopRemoveBottomY)
    val latestGetDrawerDropY by rememberUpdatedState(getDrawerHomeDropY)
    val onEndDragAction: (Boolean) -> Unit = remember(
        ui,
        context,
        stateHolder,
        pagerState,
        scope,
        workspaceOffsetYPx
    ) {
        { wasShortLongPress ->
            handleLauncherDragEnd(
                wasShortLongPress = wasShortLongPress,
                ui = ui,
                context = context,
                stateHolder = stateHolder,
                pagerState = pagerState,
                scope = scope,
                appsByKey = latestAppsByKey,
                topZoneHeightPx = latestResolveTopRemoveY(),
                drawerHomeDropY = latestGetDrawerDropY(),
                workspaceOffsetYPx = workspaceOffsetYPx,
                densityScale = density.density,
                callbacks = latestCallbacks
            )
        }
    }

    return remember(
        isDragSessionActive,
        dragEdgeDirection,
        hoverTarget,
        previewReflowPositions,
        activeDragFlags,
        onEndDragAction
    ) {
        LauncherDragSession(
            isDragSessionActive = isDragSessionActive,
            dragEdgeDirection = dragEdgeDirection,
            hoverTarget = hoverTarget,
            previewReflowPositions = previewReflowPositions,
            flags = activeDragFlags,
            onEndDragAction = onEndDragAction
        )
    }
}
