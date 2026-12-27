package com.anu.launcher.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.ui.components.launcherLongPressDrag
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions

internal class HomeViewportBoundsHolder {
    var rect: Rect? = null
}

private val DefaultHomeTileClipShape = RoundedCornerShape(16.dp)

private class HomeTilePositionHolder {
    var tileCoords: LayoutCoordinates? = null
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
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val transitions = LocalLauncherTransitions.current
    val mergeScaleState = animateFloatAsState(
        targetValue = if (isMergeHighlighted) 1.09f else 1f,
        animationSpec = transitions.spatialSpec(0.80f),
        label = "aosp_merge_ring_scale"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillMaxHeight) Modifier.fillMaxHeight() else Modifier)
            .alpha(if (isBeingDragged) 0.14f else 1f)
            .graphicsLayer {
                scaleX = mergeScaleState.value
                scaleY = mergeScaleState.value
            }
            .clip(if (isMergeHighlighted) CircleShape else DefaultHomeTileClipShape)
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.primaryContainer.copy(alpha = 0.42f))
                        .border(2.5.dp, LocalLauncherPalette.current.primary, CircleShape)
                } else {
                    Modifier
                }
            )
            .homeTileClickAndDrag(
                dragKey = dragKey,
                payload = payload,
                onClick = onClick,
                onStartDrag = onStartDrag,
                onEndDrag = onEndDrag
            )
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
    onEndDrag: (wasShortLongPress: Boolean) -> Unit
): Modifier {
    val posHolder = remember(dragKey) { HomeTilePositionHolder() }
    return this
        .onPlaced { coords -> posHolder.tileCoords = coords }
        .clickable(onClick = onClick)
        .launcherLongPressDrag(
            dragKey = dragKey,
            resolveStartRoot = { localOffset ->
                posHolder.tileCoords
                    ?.takeIf { it.isAttached }
                    ?.localToRoot(localOffset)
                    ?: localOffset
            },
            onDragStart = { startRoot -> onStartDrag(payload, startRoot) },
            onDragEnd = onEndDrag
        )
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
        draggedHomeItemId: String?
    ): Boolean {
        if (item.id == resizingWidgetId || item.id == draggedHomeItemId || item.id == keepAliveItemId) {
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
                draggedHomeItemId = draggedHomeItemId
            )
        ) {
            renderItem(item)
        }
    }
}


