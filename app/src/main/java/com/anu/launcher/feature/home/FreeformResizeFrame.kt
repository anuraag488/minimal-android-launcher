package com.anu.launcher.feature.home

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig

import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.outerElevationShadow
import kotlin.math.roundToInt

internal enum class WidgetResizeHandle(
    val affectsLeft: Boolean,
    val affectsTop: Boolean,
    val affectsRight: Boolean,
    val affectsBottom: Boolean
) {
    TOP_LEFT(affectsLeft = true, affectsTop = true, affectsRight = false, affectsBottom = false),
    TOP(affectsLeft = false, affectsTop = true, affectsRight = false, affectsBottom = false),
    TOP_RIGHT(affectsLeft = false, affectsTop = true, affectsRight = true, affectsBottom = false),
    RIGHT(affectsLeft = false, affectsTop = false, affectsRight = true, affectsBottom = false),
    BOTTOM_RIGHT(affectsLeft = false, affectsTop = false, affectsRight = true, affectsBottom = true),
    BOTTOM(affectsLeft = false, affectsTop = false, affectsRight = false, affectsBottom = true),
    BOTTOM_LEFT(affectsLeft = true, affectsTop = false, affectsRight = false, affectsBottom = true),
    LEFT(affectsLeft = true, affectsTop = false, affectsRight = false, affectsBottom = false);

    val isCorner: Boolean get() = (affectsLeft || affectsRight) && (affectsTop || affectsBottom)
    val isHorizontalEdge: Boolean get() = !isCorner && (affectsTop || affectsBottom)
}

private class WidgetBarOffsetHolder {
    var coords: LayoutCoordinates? = null
}

private class ResizeHandleCoordsHolder {
    var coords: LayoutCoordinates? = null
}

@Composable
internal fun BoxScope.FreeformResizeFrame(
    itemId: String,
    currentBounds: FreeformBounds,
    minWFrac: Float,
    minHDp: Float,
    pageWidthDp: Float,
    maxBottomDp: Float,
    snapStepDp: Int,
    siblingBounds: List<FreeformBounds> = emptyList(),
    onFinishResize: () -> Unit,
    onResizeBounds: (FreeformBounds) -> Boolean,
    onCommitHistory: ((FreeformBounds) -> Unit)? = null,
    onStartDrag: (startRoot: Offset) -> Unit,
    onEndDrag: () -> Unit
) {
    val barPosHolder = remember(itemId) { WidgetBarOffsetHolder() }
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestEndDrag by rememberUpdatedState(onEndDrag)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .onPlaced { coords -> barPosHolder.coords = coords }
            .pointerInput(itemId) {
                detectDragGestures(
                    onDragStart = { localOffset ->
                        val startRoot = barPosHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: localOffset
                        latestStartDrag(startRoot)
                    },
                    onDrag = { change, _ -> change.consume() },
                    onDragEnd = { latestEndDrag() }
                )
            }
    )
    FreeformResizeHandlesOverlay(
        itemId = itemId,
        currentBounds = currentBounds,
        minWFrac = minWFrac,
        minHDp = minHDp,
        pageWidthDp = pageWidthDp,
        maxBottomDp = maxBottomDp,
        snapStepDp = snapStepDp,
        siblingBounds = siblingBounds,
        onResizeBounds = onResizeBounds,
        onCommitHistory = onCommitHistory
    )
    WidgetResizeFloatingDoneChip(
        spanLabel = FreeformConfig.formatBoundsSummary(currentBounds),
        onFinish = onFinishResize,
        modifier = Modifier.align(Alignment.Center)
    )
}

@Composable
private fun FreeformResizeHandlesOverlay(
    itemId: String,
    currentBounds: FreeformBounds,
    minWFrac: Float,
    minHDp: Float,
    pageWidthDp: Float,
    maxBottomDp: Float,
    snapStepDp: Int,
    siblingBounds: List<FreeformBounds>,
    onResizeBounds: (FreeformBounds) -> Boolean,
    onCommitHistory: ((FreeformBounds) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeHandle by remember(itemId) { mutableStateOf<WidgetResizeHandle?>(null) }
    val setHandleActive: (WidgetResizeHandle, Boolean) -> Unit = { handle, active ->
        if (active) {
            activeHandle = handle
        } else if (activeHandle == handle) {
            activeHandle = null
        }
    }

    val frameWidthDp = (currentBounds.wFrac * pageWidthDp).coerceAtLeast(0f).dp
    val frameHeightDp = currentBounds.hDp.coerceAtLeast(0f).dp
    Box(modifier = modifier.fillMaxSize()) {
        val compactCorners = frameWidthDp < 96.dp || frameHeightDp < 96.dp
        val showTopEdge = frameWidthDp >= 68.dp || activeHandle == WidgetResizeHandle.TOP
        val showBottomEdge = frameWidthDp >= 68.dp || activeHandle == WidgetResizeHandle.BOTTOM
        val showLeftEdge = frameHeightDp >= 68.dp || activeHandle == WidgetResizeHandle.LEFT
        val showRightEdge = frameHeightDp >= 68.dp || activeHandle == WidgetResizeHandle.RIGHT

        FreeformResizeHandleGrip(
            itemId = itemId, handle = WidgetResizeHandle.TOP_LEFT,
            currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
            pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
            siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.TOP_LEFT,
            compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.TOP_LEFT, it) },
            onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.TopStart)
        )
        FreeformResizeHandleGrip(
            itemId = itemId, handle = WidgetResizeHandle.TOP_RIGHT,
            currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
            pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
            siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.TOP_RIGHT,
            compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.TOP_RIGHT, it) },
            onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.TopEnd)
        )
        FreeformResizeHandleGrip(
            itemId = itemId, handle = WidgetResizeHandle.BOTTOM_LEFT,
            currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
            pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
            siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.BOTTOM_LEFT,
            compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.BOTTOM_LEFT, it) },
            onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.BottomStart)
        )
        FreeformResizeHandleGrip(
            itemId = itemId, handle = WidgetResizeHandle.BOTTOM_RIGHT,
            currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
            pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
            siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.BOTTOM_RIGHT,
            compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.BOTTOM_RIGHT, it) },
            onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.BottomEnd)
        )
        if (showTopEdge) {
            FreeformResizeHandleGrip(
                itemId = itemId, handle = WidgetResizeHandle.TOP,
                currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
                pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
                siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.TOP,
                compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.TOP, it) },
                onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        if (showBottomEdge) {
            FreeformResizeHandleGrip(
                itemId = itemId, handle = WidgetResizeHandle.BOTTOM,
                currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
                pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
                siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.BOTTOM,
                compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.BOTTOM, it) },
                onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (showLeftEdge) {
            FreeformResizeHandleGrip(
                itemId = itemId, handle = WidgetResizeHandle.LEFT,
                currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
                pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
                siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.LEFT,
                compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.LEFT, it) },
                onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        if (showRightEdge) {
            FreeformResizeHandleGrip(
                itemId = itemId, handle = WidgetResizeHandle.RIGHT,
                currentBounds = currentBounds, minWFrac = minWFrac, minHDp = minHDp,
                pageWidthDp = pageWidthDp, maxBottomDp = maxBottomDp, snapStepDp = snapStepDp,
                siblingBounds = siblingBounds, isActive = activeHandle == WidgetResizeHandle.RIGHT,
                compact = compactCorners, onActiveChange = { setHandleActive(WidgetResizeHandle.RIGHT, it) },
                onResizeBounds = onResizeBounds, onCommitHistory = onCommitHistory, modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

private fun snapEdgeValue(
    raw: Float,
    targets: List<Float>,
    threshold: Float,
    step: Float
): Float {
    var best = raw
    var bestDist = threshold
    for (t in targets) {
        val dist = kotlin.math.abs(raw - t)
        if (dist <= bestDist) {
            bestDist = dist
            best = t
        }
    }
    if (bestDist < threshold) return best
    return if (step > 0.5f) (raw / step).roundToInt() * step else raw
}

@Composable
private fun FreeformResizeHandleGrip(
    itemId: String,
    handle: WidgetResizeHandle,
    currentBounds: FreeformBounds,
    minWFrac: Float,
    minHDp: Float,
    pageWidthDp: Float,
    maxBottomDp: Float,
    snapStepDp: Int,
    siblingBounds: List<FreeformBounds>,
    isActive: Boolean,
    compact: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onResizeBounds: (FreeformBounds) -> Boolean,
    onCommitHistory: ((FreeformBounds) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density.coerceAtLeast(0.5f)
    val haptic = LocalHapticFeedback.current
    val handleCoordsHolder = remember(itemId, handle) { ResizeHandleCoordsHolder() }

    val latestBounds by rememberUpdatedState(currentBounds)
    val latestMinW by rememberUpdatedState(minWFrac)
    val latestMinH by rememberUpdatedState(minHDp)
    val latestPageW by rememberUpdatedState(pageWidthDp)
    val latestMaxBottom by rememberUpdatedState(maxBottomDp)
    val latestSnapDp by rememberUpdatedState(snapStepDp)
    val latestSiblings by rememberUpdatedState(siblingBounds)
    val latestOnActive by rememberUpdatedState(onActiveChange)
    val latestOnResize by rememberUpdatedState(onResizeBounds)
    val latestOnCommitHistory by rememberUpdatedState(onCommitHistory)

    DisposableEffect(itemId, handle) {
        onDispose { latestOnActive(false) }
    }

    val touchModifier = when {
        handle.isCorner -> Modifier.size(if (compact) 24.dp else 28.dp)
        handle.isHorizontalEdge -> Modifier.width(if (compact) 34.dp else 48.dp).height(20.dp)
        else -> Modifier.width(20.dp).height(if (compact) 34.dp else 48.dp)
    }

    val palette = LocalLauncherPalette.current
    val fillColor = if (isActive) palette.secondary else palette.primary
    val borderColor = if (isActive) palette.onSecondary else palette.onPrimary
    val borderWidth = if (isActive) 2.dp else 1.5.dp

    Box(
        modifier = modifier
            .then(touchModifier)
            .onPlaced { coords -> handleCoordsHolder.coords = coords }
            .pointerInput(itemId, handle, density) {
                var anchorRoot = Offset.Zero
                var startBounds = FreeformBounds()
                var lastDesired = FreeformBounds()
                var hasAnchor = false
                var didApplyResize = false

                detectDragGestures(
                    onDragStart = { localOffset ->
                        val coords = handleCoordsHolder.coords
                        if (coords != null && coords.isAttached) {
                            anchorRoot = coords.localToRoot(localOffset)
                            startBounds = latestBounds
                            lastDesired = latestBounds
                            hasAnchor = true
                            didApplyResize = false
                            latestOnActive(true)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            hasAnchor = false
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (!hasAnchor) return@detectDragGestures
                        val coords = handleCoordsHolder.coords
                        if (coords == null || !coords.isAttached) return@detectDragGestures

                        val currentRoot = coords.localToRoot(change.position)
                        val deltaXDp = (currentRoot.x - anchorRoot.x) / density
                        val deltaYDp = (currentRoot.y - anchorRoot.y) / density
                        val safePageW = latestPageW.coerceAtLeast(180f)
                        val safeMaxBottom = latestMaxBottom.coerceAtLeast(latestMinH)
                        val stepDp = latestSnapDp.toFloat().coerceAtLeast(1f)
                        val magnetDp = 5f

                        val startLeftDp = startBounds.xFrac * safePageW
                        val startRightDp = startBounds.rightFrac * safePageW
                        val startTopDp = startBounds.yDp
                        val startBottomDp = startBounds.bottomDp
                        val minWDp = latestMinW * safePageW

                        val xTargets = buildList {
                            add(0f)
                            add(safePageW * 0.5f)
                            add(safePageW)
                            latestSiblings.forEach { sib ->
                                add(sib.xFrac * safePageW)
                                add(sib.centerXFrac * safePageW)
                                add(sib.rightFrac * safePageW)
                            }
                        }
                        val yTargets = buildList {
                            add(0f)
                            latestSiblings.forEach { sib ->
                                add(sib.yDp)
                                add(sib.centerYDp)
                                add(sib.bottomDp)
                            }
                        }

                        var newLeftDp = startLeftDp
                        var newRightDp = startRightDp
                        var newTopDp = startTopDp
                        var newBottomDp = startBottomDp

                        if (handle.affectsLeft) {
                            val raw = (startLeftDp + deltaXDp).coerceIn(0f, (startRightDp - minWDp).coerceAtLeast(0f))
                            newLeftDp = snapEdgeValue(raw, xTargets, magnetDp, stepDp)
                                .coerceIn(0f, (startRightDp - minWDp).coerceAtLeast(0f))
                        }
                        if (handle.affectsRight) {
                            val raw = (startRightDp + deltaXDp).coerceIn((startLeftDp + minWDp).coerceAtMost(safePageW), safePageW)
                            newRightDp = snapEdgeValue(raw, xTargets, magnetDp, stepDp)
                                .coerceIn((startLeftDp + minWDp).coerceAtMost(safePageW), safePageW)
                        }
                        if (handle.affectsTop) {
                            val raw = (startTopDp + deltaYDp).coerceIn(0f, (startBottomDp - latestMinH).coerceAtLeast(0f))
                            newTopDp = snapEdgeValue(raw, yTargets, magnetDp, stepDp)
                                .coerceIn(0f, (startBottomDp - latestMinH).coerceAtLeast(0f))
                        }
                        if (handle.affectsBottom) {
                            val raw = (startBottomDp + deltaYDp).coerceIn((startTopDp + latestMinH).coerceAtMost(safeMaxBottom), safeMaxBottom)
                            newBottomDp = snapEdgeValue(raw, yTargets, magnetDp, stepDp)
                                .coerceIn((startTopDp + latestMinH).coerceAtMost(safeMaxBottom), safeMaxBottom)
                        }

                        val desired = FreeformBounds(
                            xFrac = (newLeftDp / safePageW).coerceIn(0f, 1f),
                            yDp = newTopDp.coerceAtLeast(0f),
                            wFrac = ((newRightDp - newLeftDp) / safePageW).coerceIn(latestMinW, 1f),
                            hDp = (newBottomDp - newTopDp).coerceIn(latestMinH, safeMaxBottom)
                        ).sanitized(
                            minWFrac = latestMinW,
                            minHDp = latestMinH,
                            maxBottomDp = safeMaxBottom
                        )

                        if (desired != lastDesired) {
                            lastDesired = desired
                            if (latestOnResize(desired)) {
                                didApplyResize = true
                            }
                        }
                    },
                    onDragEnd = {
                        if (hasAnchor && didApplyResize && lastDesired != startBounds) {
                            latestOnCommitHistory?.invoke(startBounds)
                        }
                        hasAnchor = false
                        didApplyResize = false
                        latestOnActive(false)
                    },
                    onDragCancel = {
                        if (hasAnchor && didApplyResize && lastDesired != startBounds) {
                            latestOnCommitHistory?.invoke(startBounds)
                        }
                        hasAnchor = false
                        didApplyResize = false
                        latestOnActive(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            handle.isCorner -> {
                val dotSize = when {
                    isActive -> 20.dp
                    compact -> 15.dp
                    else -> 18.dp
                }
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(fillColor)
                        .border(borderWidth, borderColor, CircleShape)
                )
            }
            handle.isHorizontalEdge -> {
                Box(
                    modifier = Modifier
                        .width(if (isActive) 38.dp else if (compact) 24.dp else 34.dp)
                        .height(if (isActive) 9.dp else 7.dp)
                        .clip(PillShape)
                        .background(fillColor)
                        .border(borderWidth, borderColor, PillShape)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .width(if (isActive) 9.dp else 7.dp)
                        .height(if (isActive) 38.dp else if (compact) 24.dp else 34.dp)
                        .clip(PillShape)
                        .background(fillColor)
                        .border(borderWidth, borderColor, PillShape)
                )
            }
        }
    }
}


@Composable
private fun WidgetResizeFloatingDoneChip(
    spanLabel: String,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val shape = PillShape
    val useOpaqueChipShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
    Surface(
        modifier = modifier.then(
            if (!useOpaqueChipShadow) {
                Modifier.outerElevationShadow(
                    elevation = 6.dp,
                    shape = shape,
                    isDark = palette.isDark,
                    isTransparentTheme = palette.isTransparentTheme
                )
            } else {
                Modifier
            }
        ),
        shape = shape,
        color = palette.dialogSurface,
        shadowElevation = if (useOpaqueChipShadow) 6.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .border(1.dp, palette.primary, shape)
                .clickable(onClick = onFinish)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_drag_handle),
                contentDescription = "Drag widget to move",
                tint = palette.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = spanLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Done resizing",
                tint = palette.secondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Dashed guide outline rendered over non-active widgets whenever any widget is being resized
 * or any item/widget is being dragged on Home, so borderless widgets (Empty, Notifications,
 * Dock, transparent widgets) have clearly visible boundaries.
 */
private val WidgetGuideDashPathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

@Composable
internal fun WidgetGuideOutlineOverlay(
    outerPad: Dp,
    cornerRadius: Dp,
    label: String? = null,
    centerLabel: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val outlineColor = palette.primary.copy(alpha = 0.72f)
    val fillColor = palette.primary.copy(alpha = if (centerLabel) 0.08f else 0.04f)
    val clickShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad)
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(clickShape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.5.dp.toPx()
            val inset = strokePx / 2f
            val r = cornerRadius.toPx()
            val rectSize = androidx.compose.ui.geometry.Size(
                width = (size.width - strokePx).coerceAtLeast(1f),
                height = (size.height - strokePx).coerceAtLeast(1f)
            )
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = CornerRadius(r, r)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = CornerRadius(r, r),
                style = Stroke(
                    width = strokePx,
                    pathEffect = WidgetGuideDashPathEffect
                )
            )
        }
        if (!label.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(if (centerLabel) Alignment.Center else Alignment.TopStart)
                    .padding(if (centerLabel) 4.dp else 6.dp)
                    .clip(PillShape)
                    .background(palette.dialogSurface.copy(alpha = 0.84f))
                    .border(0.75.dp, outlineColor, PillShape)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
