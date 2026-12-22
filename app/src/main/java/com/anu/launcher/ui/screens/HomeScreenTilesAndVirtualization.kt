package com.anu.launcher.ui.screens

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.SmartHubSearchPosition
import com.anu.launcher.ui.components.LocalSmartHubBridge
import com.anu.launcher.ui.components.SmartHubFloatingSearchCluster
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight

internal class HomeViewportBoundsHolder {
    var rect: Rect? = null
}

private class HomeTilePositionHolder {
    var tileCoords: LayoutCoordinates? = null /* clean_tile_pos_holder */
}

@Composable
internal fun DraggableHomeTile(
    payload: DragPayload,
    dragKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    fillMaxHeight: Boolean = false,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val posHolder = remember(dragKey) { HomeTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)
    // Bounds are resolved mathematically from gridBounds + pageScrollY on demand,
    // so DraggableHomeTile only tracks its LayoutCoordinates via onPlaced (zero scroll hot-path callbacks).
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillMaxHeight) Modifier.fillMaxHeight() else Modifier)
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onPlaced { coords ->
                posHolder.tileCoords = coords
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
                            ?: localOffset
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

@Composable
internal fun Modifier.homeTileClickAndDrag(
    dragKey: String,
    payload: DragPayload,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val posHolder = remember(dragKey) { HomeTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)

    return this
        .onPlaced { coords -> /* tile_click_drag_on_placed */
            posHolder.tileCoords = coords
        }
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
                        ?: localOffset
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
}

@Composable
internal fun BoxScope.HomePageFloatingSearchOverlay(
    smartHubCardsOnPage: List<HomeItem.SmartHub>,
    isCurrentPage: Boolean,
    onWidgetOptionsClick: (String) -> Unit
) {
    val smartHubBridge = LocalSmartHubBridge.current
    val pinnedSearchCards = remember(smartHubCardsOnPage, smartHubBridge.searchPosition) {
        val seenPos = LinkedHashSet<SmartHubSearchPosition>()
        smartHubCardsOnPage.mapNotNull { card ->
            val pos = card.searchPositionOverride ?: smartHubBridge.searchPosition
            if (pos != SmartHubSearchPosition.OFF && seenPos.add(pos)) {
                card to pos
            } else {
                null
            }
        }
    }
    pinnedSearchCards.forEach { (card, pos) ->
        val searchAlign = when (pos) {
            SmartHubSearchPosition.BOTTOM_LEFT -> Alignment.BottomStart
            SmartHubSearchPosition.BOTTOM_CENTER -> Alignment.BottomCenter
            SmartHubSearchPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            SmartHubSearchPosition.OFF -> Alignment.BottomEnd
        }
        SmartHubFloatingSearchCluster(
            bridge = smartHubBridge,
            position = pos,
            onWidgetOptionsClick = { onWidgetOptionsClick(card.id) },
            isCurrentPage = isCurrentPage,
            modifier = Modifier
                .align(searchAlign)
                .zIndex(20f)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Immutable
private data class HomeVisibleSubRowWindow(
    val standardMinSubRow: Int,
    val standardMaxSubRow: Int,
    val heavyMinSubRow: Int,
    val heavyMaxSubRow: Int
) {
    fun isItemVisible(
        item: HomeItem,
        keepAliveItemId: String?,
        resizingWidgetId: String?,
        draggedHomeItemId: String?,
        isEditingSmartHubCanvas: Boolean
    ): Boolean {
        if (item.id == resizingWidgetId || item.id == draggedHomeItemId || item.id == keepAliveItemId) {
            return true
        }
        if (item is HomeItem.SmartHub && isEditingSmartHubCanvas) {
            return true
        }
        val itemTop = item.row
        val itemBottom = item.row + item.rowSpan
        return if (item is HomeItem.Resizable) {
            itemBottom > heavyMinSubRow && itemTop < heavyMaxSubRow
        } else {
            itemBottom > standardMinSubRow && itemTop < standardMaxSubRow
        }
    }
}

/**
 * Isolates row-quantized scroll window observation into its own recomposition scope so the outer
 * Home page BoxWithConstraints never recomposes during vertical scrolling, and this host only
 * recomposes when crossing a 2-full-row scroll band boundary.
 */
@Composable
internal fun HomeVirtualizedItemsHost(
    items: List<HomeItem>,
    effectiveVerticalScroll: Boolean,
    canvasSubRows: Int,
    viewportSubRows: Int,
    subCellHeightPx: Float,
    pageScrollState: ScrollState,
    keepAliveItemId: String?,
    resizingWidgetId: String?,
    draggedHomeItemId: String?,
    isEditingSmartHubCanvas: Boolean,
    renderItem: @Composable (HomeItem) -> Unit
) {
    val safeViewportSubRows = viewportSubRows.coerceAtLeast(HomeGridConfig.SUBGRID_SCALE)
    if (!effectiveVerticalScroll || canvasSubRows <= safeViewportSubRows || subCellHeightPx <= 1f) {
        items.forEach { item -> renderItem(item) }
        return
    }

    val visibleWindow by remember(
        pageScrollState,
        canvasSubRows,
        safeViewportSubRows,
        subCellHeightPx
    ) {
        val bandStep = (2 * HomeGridConfig.SUBGRID_SCALE).coerceAtLeast(2)
        val stdBuffer = ((safeViewportSubRows * 3) / 4).coerceAtLeast(bandStep)
        val heavyBuffer = ((safeViewportSubRows * 3) / 2).coerceAtLeast(bandStep * 2)
        derivedStateOf {
            val scrollSubRow = (pageScrollState.value / subCellHeightPx).toInt().coerceAtLeast(0)
            val quantizedTop = (scrollSubRow / bandStep) * bandStep
            HomeVisibleSubRowWindow(
                standardMinSubRow = (quantizedTop - stdBuffer).coerceAtLeast(0),
                standardMaxSubRow = (quantizedTop + safeViewportSubRows + stdBuffer + bandStep).coerceAtMost(canvasSubRows),
                heavyMinSubRow = (quantizedTop - heavyBuffer).coerceAtLeast(0),
                heavyMaxSubRow = (quantizedTop + safeViewportSubRows + heavyBuffer + bandStep).coerceAtMost(canvasSubRows)
            )
        }
    }

    items.forEach { item ->
        if (
            visibleWindow.isItemVisible(
                item = item,
                keepAliveItemId = keepAliveItemId,
                resizingWidgetId = resizingWidgetId,
                draggedHomeItemId = draggedHomeItemId,
                isEditingSmartHubCanvas = isEditingSmartHubCanvas
            )
        ) {
            renderItem(item)
        }
    }
}
