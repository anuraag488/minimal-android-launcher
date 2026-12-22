package com.anu.launcher

import androidx.compose.foundation.pager.PagerState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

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
    val flags: ActiveDragDerivedFlags,
    val getDrawerHomeDropY: () -> Float,
    val onEndDragAction: (Boolean) -> Unit
)

@Composable
internal fun rememberLauncherDragSession(
    ui: LauncherUiState,
    launcherState: LauncherState,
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
            ui.layout.hoveredSmartHubContainerKey = null
            ui.layout.hoveredSmartHubCardId = null
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen.
    // Generous 42dp edge strip so thumbs don't fight system back gesture or phone case edges.
    val edgeMarginPx = with(density) { 42.dp.toPx() }
    val deepBezelPx = with(density) { 22.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection by remember(ui, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topZoneHeightPx, topRemoveExtraPx, minTopChromeBlockPx) {
        derivedStateOf {
            @Suppress("UNUSED_VARIABLE")
            val layoutTick = ui.layout.dragLayoutVersion
            val drag = ui.activeDrag
            val width = ui.rootSize.width.toFloat()
            val topChromeBlockY = maxOf(resolveTopRemoveBottomY(), minTopChromeBlockPx)
            val hoveringSmartHubTarget = ui.layout.hoveredSmartHubContainerKey != null ||
                ui.layout.hoveredSmartHubCardId != null
            if (drag == null || !drag.isOverHomeCanvas || hoveringSmartHubTarget || width <= 0f || drag.currentPosition.y < topChromeBlockY) {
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

    val latestPages by rememberUpdatedState(launcherState.pages)
    LaunchedEffect(dragEdgeDirection) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        while (true) {
            val pagesNow = latestPages
            val pageCount = pagesNow.size.coerceAtLeast(1)
            val current = pagerState.settledPage.coerceIn(0, pageCount - 1)
            val isCreatingNewPage = (dragEdgeDirection < 0 && current == 0) ||
                (dragEdgeDirection > 0 && current >= pageCount - 1)
            if (isCreatingNewPage && pagesNow.getOrNull(current)?.items.isNullOrEmpty()) {
                break
            }
            delay(if (isCreatingNewPage) 750L else 360L)
            val livePages = latestPages
            val liveCount = livePages.size.coerceAtLeast(1)
            val liveCurrent = pagerState.settledPage.coerceIn(0, liveCount - 1)
            if (dragEdgeDirection < 0) {
                if (liveCurrent > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent - 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(0)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    stateHolder.addHomePageAtLeft()
                    ui.activeDrag = ui.activeDrag?.let { active ->
                        active.copy(payload = shiftHomePayloadPageIndex(active.payload, +1))
                    }
                    callbacks.onShowToast("Added page on left")
                    // Let keyed HorizontalPager shift old Page 1 to index 1, then glide onto the new Page 0
                    delay(16L)
                    pagerState.animateScrollToPage(0)
                    break
                } else {
                    break
                }
            } else if (dragEdgeDirection > 0) {
                if (liveCurrent < liveCount - 1) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent + 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(liveCurrent)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val newIdx = stateHolder.addHomePage()
                    pagerState.animateScrollToPage(newIdx)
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
            maxOf(topRemoveY, ui.layout.embeddedDrawerTopY)
        }
    }

    val hoverTarget by remember(
        ui,
        launcherState,
        stateHolder,
        currentPageIndex,
        topZoneHeightPx,
        topRemoveExtraPx,
        drawerDropExtraPx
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
                    maxOf(topRemoveY, ui.layout.embeddedDrawerTopY)
                }
                computeHoverTarget(
                    drag = drag,
                    state = launcherState,
                    stateHolder = stateHolder,
                    currentPageIndex = currentPageIndex,
                    rootSize = ui.rootSize,
                    topZoneHeightPx = topRemoveY,
                    drawerHomeDropY = dropY,
                    gridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex],
                    pageScrollY = ui.layout.getPageScrollY(currentPageIndex),
                    drawerTileBounds = ui.layout.drawerTileBounds,
                    smartHubFolderBounds = ui.layout.smartHubFolderBounds,
                    smartHubContainerBounds = ui.layout.smartHubContainerBounds,
                    isFullDrawerOpen = ui.isDrawerOpen,
                    topPagePillBounds = ui.layout.topPagePillBounds
                )
            }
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
    val hoveredDropContainerKey = (hoverTarget as? HoverTarget.SmartHubContainer)?.let {
        "${it.cardId}:${it.containerId}"
    }
    LaunchedEffect(hoveredDropContainerKey) {
        ui.layout.hoveredSmartHubContainerKey = hoveredDropContainerKey
    }
    val hoveredDropHubCardId = (hoverTarget as? HoverTarget.HomeSmartHubCard)?.cardId
    LaunchedEffect(hoveredDropHubCardId) {
        ui.layout.hoveredSmartHubCardId = hoveredDropHubCardId
    }

    // Hovering briefly over a page pill in the Top Page Drop Bar switches to that page
    // so the user can either release immediately (quick move) or drop onto an exact cell.
    val hoveredTopPageIndex = (hoverTarget as? HoverTarget.TopPageDropZone)?.pageIndex
    LaunchedEffect(hoveredTopPageIndex) {
        val targetIdx = hoveredTopPageIndex ?: return@LaunchedEffect
        if (targetIdx == pagerState.currentPage) return@LaunchedEffect
        delay(320L)
        if (targetIdx in latestPages.indices && targetIdx != pagerState.currentPage) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val activeDragFlags by remember(ui) {
        derivedStateOf {
            val drag = ui.activeDrag
            val entered = drag?.hasEnteredDragMode == true
            val payload = if (entered) drag?.payload else null
            val homeId = when (payload) {
                is DragPayload.HomeApp -> payload.itemId
                is DragPayload.HomeFolder -> payload.itemId
                is DragPayload.HomeResizable -> payload.itemId
                is DragPayload.HomePinnedShortcut -> payload.itemId
                is DragPayload.HomeContact -> payload.itemId
                else -> null
            }
            val inDrawer = drag != null && entered && !drag.promotedToHome && (
                payload is DragPayload.DrawerFolder ||
                    payload is DragPayload.DrawerApp ||
                    payload is DragPayload.DrawerShortcut ||
                    payload is DragPayload.DrawerContact ||
                    payload is DragPayload.SearchAppShortcut ||
                    payload is DragPayload.SearchContact ||
                    (payload is DragPayload.FolderApp && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderShortcut && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderContact && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderSubfolder && payload.fromLocation == FolderLocation.DRAWER)
                )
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

    val onEndDragAction: (Boolean) -> Unit = { wasShortLongPress ->
        handleLauncherDragEnd(
            wasShortLongPress = wasShortLongPress,
            ui = ui,
            context = context,
            stateHolder = stateHolder,
            pagerState = pagerState,
            scope = scope,
            appsByKey = appsByKey,
            topZoneHeightPx = resolveTopRemoveBottomY(),
            drawerHomeDropY = getDrawerHomeDropY(),
            callbacks = callbacks
        )
    }

    return LauncherDragSession(
        isDragSessionActive = isDragSessionActive,
        dragEdgeDirection = dragEdgeDirection,
        hoverTarget = hoverTarget,
        flags = activeDragFlags,
        getDrawerHomeDropY = getDrawerHomeDropY,
        onEndDragAction = onEndDragAction
    )
}
