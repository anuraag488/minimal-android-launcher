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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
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
 * Uses a dedicated resizing [matchParentSize] background layer (preserving full rounded top
 * corners, top border, frosted glass sheen, and wallpaper blur) plus an opaque/frosted sticky
 * header bar fill while sticking and dual body clipping (Canvas [clipRect] + RenderNode
 * [graphicsLayer]) so both Compose items and hosted Android AppWidgets clip cleanly.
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
    stickyHeaderSurfaceColor: Color? = null,
    header: @Composable () -> Unit,
    body: @Composable (bodyScrollPastTopPx: () -> Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { cornerRadius.toPx().coerceAtLeast(0f) }
    val dividerColor = palette.divider
    val resolvedHeaderSurface = stickyHeaderSurfaceColor ?: if (palette.isTransparentTheme) {
        palette.cardSurfaceElevated.copy(
            alpha = maxOf(palette.cardSurfaceElevated.alpha, 0.72f)
        )
    } else {
        palette.cardSurfaceElevated.copy(
            alpha = maxOf(palette.cardSurfaceElevated.alpha, 0.96f)
        )
    }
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

    Box(modifier = modifier.fillMaxWidth()) {
        // Dedicated shrinking card background: keeps native rounded corners, top border,
        // frosted glass top sheen, and aligned wallpaper blur intact while sticking.
        Box(
            modifier = Modifier
                .matchParentSize()
                .layout { measurable, constraints ->
                    val totalH = constraints.maxHeight
                    val shift = computeShiftPx().coerceIn(0, totalH)
                    val visH = (totalH - shift).coerceAtLeast(0)
                    if (shift == 0) {
                        val placeable = measurable.measure(constraints)
                        layout(constraints.maxWidth, totalH) {
                            placeable.placeRelative(0, 0)
                        }
                    } else if (visH <= 0) {
                        layout(constraints.maxWidth, totalH) {}
                    } else {
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = visH, maxHeight = visH)
                        )
                        layout(constraints.maxWidth, totalH) {
                            placeable.placeRelative(0, shift)
                        }
                    }
                }
                .then(surfaceModifier)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    metrics.containerHeightPx = placeable.height
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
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
                        if (shift > 0) {
                            val maxShift = computeMaxShiftPx()
                            val inset = if (topBorderColor.alpha > 0.001f && topBorderWidth > 0.dp) {
                                topBorderWidth.toPx()
                            } else {
                                0f
                            }
                            val fillW = (size.width - inset * 2f).coerceAtLeast(0f)
                            val fillH = (size.height - inset).coerceAtLeast(0f)
                            if (fillW > 0f && fillH > 0f) {
                                val topR = (cornerRadiusPx - inset)
                                    .coerceIn(0f, minOf(fillW, fillH) * 0.5f)
                                val remBelow = (maxShift - shift).coerceAtLeast(0).toFloat()
                                val botR = (topR - remBelow).coerceIn(0f, topR)
                                val bottomInset = if (remBelow <= inset) inset else 0f
                                val headerPath = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            left = inset,
                                            top = inset,
                                            right = size.width - inset,
                                            bottom = (size.height - bottomInset).coerceAtLeast(inset),
                                            topLeftCornerRadius = CornerRadius(topR, topR),
                                            topRightCornerRadius = CornerRadius(topR, topR),
                                            bottomLeftCornerRadius = CornerRadius(botR, botR),
                                            bottomRightCornerRadius = CornerRadius(botR, botR)
                                        )
                                    )
                                }
                                drawPath(path = headerPath, color = resolvedHeaderSurface)
                            }
                            if (shift < maxShift) {
                                val strokePx = 0.75.dp.toPx()
                                val y = size.height - strokePx * 0.5f
                                drawLine(
                                    color = dividerColor,
                                    start = Offset(inset, y),
                                    end = Offset((size.width - inset).coerceAtLeast(inset), y),
                                    strokeWidth = strokePx
                                )
                            }
                        }
                    }
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = verticalPadding,
                        bottom = headerGap
                    )
            ) {
                header()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        bottom = verticalPadding
                    )
                    .drawWithContent {
                        val topClip = computeShiftPx().toFloat()
                        if (topClip > 0.5f) {
                            clipRect(top = topClip) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
                    .graphicsLayer {
                        val topClip = computeShiftPx().toFloat()
                        if (topClip > 0.5f) {
                            clip = true
                            shape = TopClippedRectShape(topClipPx = topClip)
                        }
                    }
            ) {
                body { computeShiftPx().toFloat() }
            }
        }
    }
}
