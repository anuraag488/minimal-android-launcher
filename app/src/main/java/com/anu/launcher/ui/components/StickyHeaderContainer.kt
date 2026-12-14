package com.anu.launcher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

internal class StickyCoordsHolder {
    var coords: LayoutCoordinates? = null
}

private class StickyCardMetrics {
    var containerHeightPx: Int = 0
    var headerBandHeightPx: Int = 0
}

private data class TopClippedRectShape(
    val topClipPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val clampedTop = topClipPx.coerceIn(0f, size.height)
        return Outline.Rectangle(Rect(0f, clampedTop, size.width, size.height))
    }
}

private data class TopClippedRoundedShape(
    val topClipPx: Float,
    val cornerRadiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val clampedTop = topClipPx.coerceIn(0f, size.height)
        val remainingH = (size.height - clampedTop).coerceAtLeast(0f)
        val r = cornerRadiusPx.coerceAtMost(minOf(size.width, remainingH) * 0.5f)
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = clampedTop,
                right = size.width,
                bottom = size.height,
                cornerRadius = CornerRadius(r, r)
            )
        )
    }
}

/**
 * Returns how many pixels the [LazyColumn] item identified by [itemKey] has scrolled past the
 * effective sticky top edge (including any [extraTopInsetPx] from an outer scrollable Home page
 * or pinned Smart Hub header band). Reads [LazyListState.layoutInfo] synchronously for zero-lag
 * placement and draw updates.
 */
internal fun lazyItemScrolledPastPx(
    listState: LazyListState,
    itemKey: Any,
    extraTopInsetPx: () -> Float = { 0f }
): Float {
    val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
        ?: return 0f
    return (extraTopInsetPx() - itemInfo.offset.toFloat()).coerceAtLeast(0f)
}

/**
 * Computes how many pixels a child item inside a vertical [Column] has scrolled past the visible
 * top of that column, given the parent's [parentScrollPastTopPx]. Because [localPositionOf]
 * measures relative offset within the column, it remains invariant while the outer scroll moves.
 */
internal fun childScrolledPastInParentPx(
    parentCoordsHolder: StickyCoordsHolder,
    childCoordsHolder: StickyCoordsHolder,
    parentScrollPastTopPx: () -> Float
): Float {
    val parentScroll = parentScrollPastTopPx()
    if (parentScroll <= 0.5f) return 0f
    val parentCoords = parentCoordsHolder.coords
    val childCoords = childCoordsHolder.coords
    if (parentCoords == null || !parentCoords.isAttached || childCoords == null || !childCoords.isAttached) {
        return 0f
    }
    val childTopInParent = parentCoords.localPositionOf(childCoords, Offset.Zero).y
    return (parentScroll - childTopInParent).coerceAtLeast(0f)
}

/**
 * Card wrapper whose [header] sticks at the top of the visible scroll area while its [body]
 * scrolls cleanly underneath, then pushes off smoothly once the card is completely scrolled.
 *
 * Uses placement-phase shifting and RenderNode [graphicsLayer] clipping (zero re-measurement
 * during scroll), so both Compose items and hosted Android AppWidgets clip cleanly.
 */
@Composable
internal fun StickyHeaderCard(
    stickyEnabled: Boolean,
    scrollPastTopPx: () -> Float,
    cornerRadius: Dp,
    surfaceModifier: Modifier,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    headerGap: Dp,
    topBorderColor: Color = LocalLauncherPalette.current.borderSubtle,
    topBorderWidth: Dp = 0.75.dp,
    header: @Composable () -> Unit,
    body: @Composable (bodyScrollPastTopPx: () -> Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { cornerRadius.toPx().coerceAtLeast(0f) }
    val dividerColor = palette.divider
    val metrics = remember { StickyCardMetrics() }

    val computeMaxShiftPx: () -> Int = {
        (metrics.containerHeightPx - metrics.headerBandHeightPx).coerceAtLeast(0)
    }
    val computeShiftPx: () -> Int = {
        if (!stickyEnabled || metrics.containerHeightPx <= 0 || metrics.headerBandHeightPx <= 0) {
            0
        } else {
            val raw = scrollPastTopPx().roundToInt()
            raw.coerceIn(0, computeMaxShiftPx())
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                metrics.containerHeightPx = placeable.height
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .graphicsLayer {
                val topClip = computeShiftPx().toFloat()
                if (topClip > 0.5f) {
                    clip = true
                    shape = TopClippedRoundedShape(
                        topClipPx = topClip,
                        cornerRadiusPx = cornerRadiusPx
                    )
                }
            }
            .then(surfaceModifier)
            .drawWithContent {
                drawContent()
                val topClip = computeShiftPx().toFloat()
                if (topClip > 0.5f && topBorderColor.alpha > 0.001f && topBorderWidth > 0.dp) {
                    val remainingH = (size.height - topClip).coerceAtLeast(0f)
                    if (remainingH > 1f) {
                        val strokePx = topBorderWidth.toPx()
                        val half = strokePx * 0.5f
                        val r = cornerRadiusPx.coerceAtMost(minOf(size.width, remainingH) * 0.5f)
                        clipRect(
                            left = 0f,
                            top = topClip,
                            right = size.width,
                            bottom = (topClip + r + strokePx).coerceAtMost(size.height)
                        ) {
                            drawRoundRect(
                                color = topBorderColor,
                                topLeft = Offset(half, topClip + half),
                                size = Size(
                                    (size.width - strokePx).coerceAtLeast(0f),
                                    (remainingH - strokePx).coerceAtLeast(0f)
                                ),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = strokePx)
                            )
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(2f)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        metrics.headerBandHeightPx = placeable.height
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, computeShiftPx())
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .drawBehind {
                        val shift = computeShiftPx()
                        if (shift > 0 && shift < computeMaxShiftPx()) {
                            val strokePx = 0.75.dp.toPx()
                            val y = size.height - strokePx * 0.5f
                            drawLine(
                                color = dividerColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = strokePx
                            )
                        }
                    }
                    .padding(top = verticalPadding, bottom = headerGap)
            ) {
                header()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .graphicsLayer {
                        val topClip = computeShiftPx().toFloat()
                        if (topClip > 0.5f) {
                            clip = true
                            shape = TopClippedRectShape(topClipPx = topClip)
                        }
                    }
                    .padding(bottom = verticalPadding)
            ) {
                body { computeShiftPx().toFloat() }
            }
        }
    }
}
