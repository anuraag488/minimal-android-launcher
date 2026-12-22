package com.anu.launcher.ui.screens

import kotlin.math.roundToInt

import com.anu.launcher.ui.theme.wallpaperBlurBackdrop

import com.anu.launcher.ui.theme.frostedGlassSurface

import com.anu.launcher.R

import androidx.compose.ui.unit.IntSize

import androidx.compose.ui.unit.IntOffset

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.runtime.setValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.mutableFloatStateOf

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.material3.TextButton

import androidx.compose.material3.Text

import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Icon

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.offset

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.Box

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
import com.anu.launcher.ui.components.LocalSmartHubBridge
import com.anu.launcher.ui.components.SmartHubFloatingSearchCluster
import androidx.compose.ui.geometry.Rect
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
internal fun HomeStandaloneFloatingSearchOverlay(
    posXFraction: Float,
    posYFraction: Float,
    isMoveMode: Boolean,
    onEnterMoveMode: () -> Unit,
    onCommitPositionFraction: (xFraction: Float, yFraction: Float) -> Unit,
    onOpenSettings: () -> Unit,
    onFinishMoveMode: () -> Unit,
    modifier: Modifier = Modifier
) { /* standalone_home_floating_search */
    val smartHubBridge = LocalSmartHubBridge.current
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    var liveXFrac by remember { mutableFloatStateOf(posXFraction.coerceIn(0f, 1f)) }
    var liveYFrac by remember { mutableFloatStateOf(posYFraction.coerceIn(0f, 1f)) }
    LaunchedEffect(posXFraction, posYFraction, isMoveMode) {
        if (!isMoveMode) {
            liveXFrac = posXFraction.coerceIn(0f, 1f)
            liveYFrac = posYFraction.coerceIn(0f, 1f)
        }
    }
    var clusterSizePx by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val safePadXPx = with(density) { 10.dp.toPx() }
        val safePadYPx = with(density) { 8.dp.toPx() }
        val btnSizePx = with(density) { 44.dp.toPx() }
        val availW = (maxWPx - safePadXPx * 2f - btnSizePx).coerceAtLeast(1f)
        val availH = (maxHPx - safePadYPx * 2f - btnSizePx).coerceAtLeast(1f)

        val effectiveXFrac = if (isMoveMode) liveXFrac else posXFraction.coerceIn(0f, 1f)
        val effectiveYFrac = if (isMoveMode) liveYFrac else posYFraction.coerceIn(0f, 1f)
        val expandLeft = effectiveXFrac > 0.5f
        val isNearTop = effectiveYFrac < 0.35f

        val anchorLeftPx = safePadXPx + effectiveXFrac * availW
        val anchorTopPx = safePadYPx + effectiveYFrac * availH
        val cW = if (clusterSizePx.width > 0) clusterSizePx.width.toFloat() else btnSizePx
        val cH = if (clusterSizePx.height > 0) clusterSizePx.height.toFloat() else btnSizePx
        val maxLeftPx = (maxWPx - safePadXPx - cW).coerceAtLeast(safePadXPx)
        val maxTopPx = (maxHPx - safePadYPx - cH).coerceAtLeast(safePadYPx)

        val offsetXPx = if (expandLeft) {
            (anchorLeftPx + btnSizePx - cW).coerceIn(safePadXPx, maxLeftPx)
        } else {
            anchorLeftPx.coerceIn(safePadXPx, maxLeftPx)
        }
        val offsetYPx = anchorTopPx.coerceIn(safePadYPx, maxTopPx)

        if (isMoveMode) {
            val pillShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .align(if (isNearTop) Alignment.BottomCenter else Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .zIndex(25f)
                    .wallpaperBlurBackdrop(shape = pillShape, enabled = true, ignoreParentBlur = true)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = pillShape,
                        surfaceColor = palette.dialogSurface.copy(alpha = 0.94f),
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "Drag button anywhere",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                TextButton(
                    onClick = {
                        liveXFrac = 0.50f
                        liveYFrac = 0.95f
                        onCommitPositionFraction(0.50f, 0.95f)
                    }
                ) {
                    Text("Center", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
                TextButton(onClick = onOpenSettings) {
                    Text("Settings", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
                TextButton(onClick = onFinishMoveMode) {
                    Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = palette.primary)
                }
            }
        }

        SmartHubFloatingSearchCluster(
            bridge = smartHubBridge,
            expandLeft = expandLeft,
            isNearTop = isNearTop,
            isMoveMode = isMoveMode,
            onMoveDrag = { delta ->
                liveXFrac = (liveXFrac + delta.x / availW).coerceIn(0f, 1f)
                liveYFrac = (liveYFrac + delta.y / availH).coerceIn(0f, 1f)
            },
            onMoveDragEnd = {
                onCommitPositionFraction(liveXFrac, liveYFrac)
            },
            onWidgetOptionsClick = onEnterMoveMode,
            isCurrentPage = true,
            modifier = Modifier
                .offset { IntOffset(offsetXPx.roundToInt(), offsetYPx.roundToInt()) }
                .zIndex(22f)
                .onSizeChanged { sz ->
                    if (clusterSizePx != sz) clusterSizePx = sz
                }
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
