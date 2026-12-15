package com.anu.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * In-window contextual popup container that measures its popup child and anchors it right
 * beside [anchorRect] (above or below the icon/folder, horizontally tracking the icon)
 * inside status/navigation bar safe insets — avoiding rigid center-of-screen placement.
 *
 * When [anchorRect] is null, docks cleanly in the thumb-friendly lower zone.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AnchoredOverlayBox(
    anchorRect: Rect?,
    isPointerStillDown: Boolean = false,
    centerOnTouch: Boolean = false,
    touchPosition: Offset? = null,
    isHiddenForDrag: Boolean = false,
    maxPopupWidth: Dp = 312.dp,
    maxPopupHeightFraction: Float = 0.72f,
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val bottomInsetPx = maxOf(navBottomPx, imeBottomPx)
    val sideMarginPx = with(density) { 14.dp.roundToPx() }
    val verticalMarginPx = with(density) { 12.dp.roundToPx() }
    val anchorGapPx = with(density) { 10.dp.roundToPx() }
    val maxPopupWidthPx = with(density) { maxPopupWidth.roundToPx() }

    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val scaleProgress = remember { Animatable(0f) }
    val alphaProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scaleProgress.animateTo(1f, animationSpec = spatialSpec) }
        launch { alphaProgress.animateTo(1f, animationSpec = effectsSpec) }
    }

    // Use a single consistent scrim across hold and release so lifting the finger
    // never snaps in a second darker backdrop layer.
    val scrimColor = palette.scrimOverlayLight

    // Keep modifier chain structurally identical across drag states so active pointerInput is never cancelled
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isHiddenForDrag) 0f else 1f)
            .drawBehind {
                val a = scrimColor.alpha * alphaProgress.value.coerceIn(0f, 1f)
                if (a > 0.001f) {
                    drawRect(scrimColor.copy(alpha = a))
                }
            }
            .clickable(
                enabled = !isPointerStillDown && !isHiddenForDrag,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Layout(
            content = {
                val popupClickableModifier = Modifier.clickable(
                    enabled = !isPointerStillDown && !isHiddenForDrag,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                content(popupClickableModifier)
            },
            modifier = Modifier.fillMaxSize()
        ) { measurables, constraints ->
            val containerW = constraints.maxWidth.coerceAtLeast(1)
            val containerH = constraints.maxHeight.coerceAtLeast(1)

            val safeTop = (statusTopPx + verticalMarginPx).coerceIn(0, containerH)
            val safeBottom = (containerH - bottomInsetPx - verticalMarginPx).coerceIn(safeTop + 1, containerH)
            val availW = (containerW - sideMarginPx * 2).coerceAtLeast(1)
            val availH = ((safeBottom - safeTop) * maxPopupHeightFraction).roundToInt()
                .coerceIn(1, (safeBottom - safeTop).coerceAtLeast(1))

            val childMaxW = availW.coerceAtMost(maxPopupWidthPx)
            val childConstraints = Constraints(
                minWidth = 0,
                maxWidth = childMaxW,
                minHeight = 0,
                maxHeight = availH
            )
            val placeable = measurables.first().measure(childConstraints)
            val popW = placeable.width
            val popH = placeable.height

            val minX = sideMarginPx
            val maxX = (containerW - sideMarginPx - popW).coerceAtLeast(minX)
            val minY = safeTop
            val maxY = (safeBottom - popH).coerceAtLeast(minY)

            val placeX: Int
            val placeY: Int
            val pivotX: Float
            val pivotY: Float

            if (centerOnTouch) {
                val targetCenter = touchPosition ?: anchorRect?.center
                if (targetCenter != null) {
                    // Center popup directly on the touch position; only shift inward when near screen edges
                    val desiredX = (targetCenter.x - popW / 2f).roundToInt()
                    val desiredY = (targetCenter.y - popH / 2f).roundToInt()
                    placeX = desiredX.coerceIn(minX, maxX)
                    placeY = desiredY.coerceIn(minY, maxY)
                    pivotX = ((targetCenter.x - placeX) / popW.coerceAtLeast(1)).coerceIn(0.10f, 0.90f)
                    pivotY = ((targetCenter.y - placeY) / popH.coerceAtLeast(1)).coerceIn(0.10f, 0.90f)
                } else {
                    placeX = ((containerW - popW) / 2).coerceIn(minX, maxX)
                    placeY = ((safeTop + safeBottom - popH) / 2).coerceIn(minY, maxY)
                    pivotX = 0.5f
                    pivotY = 0.5f
                }
            } else if (anchorRect != null) {
                val desiredX = (anchorRect.center.x - popW / 2f).roundToInt()
                placeX = desiredX.coerceIn(minX, maxX)

                val aboveSpace = anchorRect.top - safeTop - anchorGapPx
                val belowSpace = safeBottom - anchorRect.bottom - anchorGapPx

                // Icon long-press menus: prefer above the icon so the user's thumb doesn't cover items
                val placeAbove = when {
                    aboveSpace >= popH -> true
                    belowSpace >= popH -> false
                    else -> aboveSpace >= belowSpace
                }

                val rawY = if (placeAbove) {
                    (anchorRect.top - anchorGapPx - popH).roundToInt()
                } else {
                    (anchorRect.bottom + anchorGapPx).roundToInt()
                }
                placeY = rawY.coerceIn(minY, maxY)

                pivotX = ((anchorRect.center.x - placeX) / popW.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
                pivotY = if (placeAbove) 0.92f else 0.08f
            } else {
                // Fallback when no anchor is known: thumb-friendly lower-center sheet
                placeX = ((containerW - popW) / 2).coerceIn(minX, maxX)
                placeY = maxY
                pivotX = 0.5f
                pivotY = 1.0f
            }

            layout(containerW, containerH) {
                placeable.placeWithLayer(placeX, placeY) {
                    val sAnim = scaleProgress.value
                    val aAnim = alphaProgress.value.coerceIn(0f, 1f)
                    val scale = if (centerOnTouch) 0.90f + 0.10f * sAnim else 0.92f + 0.08f * sAnim
                    val slideOffset = if (centerOnTouch) 0f else ((1f - sAnim) * (if (pivotY > 0.5f) 14f else -14f))
                    scaleX = scale
                    scaleY = scale
                    alpha = aAnim
                    translationY = slideOffset
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                }
            }
        }
    }
}

/**
 * Floating frosted-glass bottom sheet dialog docked neatly above the navigation bar and IME
 * keyboard — replaces centered modal dialogs for comfortable one-handed reach.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LauncherBottomSheetDialog(
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.86f,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    showHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLauncherPalette.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val maxSheetHeight = (config.screenHeightDp * maxHeightFraction).dp.coerceIn(280.dp, 740.dp)
    val sheetShape = MaterialTheme.shapes.extraLarge

    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val slideProgress = remember { Animatable(0f) }
    val alphaProgress = remember { Animatable(0f) }
    val slideDistancePx = with(density) { 26.dp.toPx() }
    LaunchedEffect(Unit) {
        launch { slideProgress.animateTo(1f, animationSpec = spatialSpec) }
        launch { alphaProgress.animateTo(1f, animationSpec = effectsSpec) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .graphicsLayer {
                        alpha = alphaProgress.value.coerceIn(0f, 1f)
                        translationY = slideDistancePx * (1f - slideProgress.value)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = sheetShape,
                color = Color.Transparent,
                shadowElevation = if (palette.isTransparentTheme) 0.dp else 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wallpaperBlurBackdrop(shape = sheetShape, ignoreParentBlur = true)
                        .frostedGlassSurface(
                            palette = palette,
                            shape = sheetShape,
                            surfaceColor = palette.dialogSurface,
                            borderWidth = if (borderColor != null) 0.dp else borderWidth,
                            elevatedSheen = true
                        )
                        .then(
                            if (borderColor != null && borderWidth > 0.dp) {
                                Modifier.border(borderWidth, borderColor, sheetShape)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    if (showHandle) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(palette.borderStrong.copy(alpha = 0.55f))
                            )
                        }
                    }
                    CompositionLocalProvider(LocalParentHasWallpaperBlur provides true) {
                        content()
                    }
                }
            }
        }
    }
}
