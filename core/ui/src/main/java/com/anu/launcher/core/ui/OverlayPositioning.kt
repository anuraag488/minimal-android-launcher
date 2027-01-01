package com.anu.launcher.core.ui

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.outerElevationShadow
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
@Composable
fun AnchoredOverlayBox(
    anchorRect: Rect?,
    isPointerStillDown: Boolean = false,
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
    val maxPopupWidthPx = with(density) { maxPopupWidth.roundToPx() }

    val transitions = LocalLauncherTransitions.current
    val initialProgress = if (transitions.enabled) 0f else 1f
    val scaleProgress = remember { Animatable(initialProgress) }
    val alphaProgress = remember { Animatable(initialProgress) }
    LaunchedEffect(Unit) {
        if (transitions.enabled) {
            launch { scaleProgress.animateTo(1f, animationSpec = transitions.enterSpec(0.90f)) }
            launch { alphaProgress.animateTo(1f, animationSpec = transitions.effectsSpec(0.80f)) }
        } else {
            scaleProgress.snapTo(1f)
            alphaProgress.snapTo(1f)
        }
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

            val safeTop = (statusTopPx + verticalMarginPx).coerceIn(0, (containerH - 1).coerceAtLeast(0))
            val safeBottom = (containerH - bottomInsetPx - verticalMarginPx)
                .coerceIn((safeTop + 1).coerceAtMost(containerH), containerH)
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
            val placeable = measurables.firstOrNull()?.measure(childConstraints)
                ?: return@Layout layout(containerW, containerH) {}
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

            layout(containerW, containerH) {
                placeable.placeWithLayer(placeX, placeY) {
                    val scale = 0.90f + 0.10f * scaleProgress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = alphaProgress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.DialogSystemBarScrims(
    config: SystemBarTransparencyConfig
) {
    if (!config.transparentStatusBar) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Color.Black)
        )
    }
    if (!config.transparentNavigationBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(Color.Black)
        )
    }
}

/**
 * Floating frosted-glass bottom sheet dialog docked neatly above the navigation bar and IME
 * keyboard — replaces centered modal dialogs for comfortable one-handed reach.
 */
@Composable
fun LauncherBottomSheetDialog(
    onDismiss: () -> Unit,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val density = LocalDensity.current
    val defaultSheetShape = MaterialTheme.shapes.extraLarge
    val sheetShape = remember(menuOverride.cornerRadiusDp, defaultSheetShape) {
        menuOverride.cornerRadiusDp?.let {
            androidx.compose.foundation.shape.RoundedCornerShape(it.coerceIn(0, 32).dp)
        } ?: defaultSheetShape
    }

    val transitions = LocalLauncherTransitions.current
    val initialProgress = if (transitions.enabled) 0f else 1f
    val slideProgress = remember { Animatable(initialProgress) }
    val alphaProgress = remember { Animatable(initialProgress) }
    val slideDistancePx = with(density) { 28.dp.toPx() }
    LaunchedEffect(Unit) {
        if (transitions.enabled) {
            launch { slideProgress.animateTo(1f, animationSpec = transitions.enterSpec(0.95f)) }
            launch { alphaProgress.animateTo(1f, animationSpec = transitions.effectsSpec(0.80f)) }
        } else {
            slideProgress.snapTo(1f)
            alphaProgress.snapTo(1f)
        }
    }

    val barTransparency = LocalSystemBarTransparency.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
            val maxSheetHeight = maxHeight.coerceAtLeast(180.dp)
            val useOpaqueNativeShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = maxSheetHeight)
                    .graphicsLayer {
                        if (useOpaqueNativeShadow) {
                            alpha = alphaProgress.value.coerceIn(0f, 1f)
                        }
                        translationY = slideDistancePx * (1f - slideProgress.value)
                    }
                    .then(
                        if (!useOpaqueNativeShadow) {
                            Modifier.outerElevationShadow(
                                elevation = 16.dp,
                                shape = sheetShape,
                                isDark = palette.isDark,
                                isTransparentTheme = palette.isTransparentTheme,
                                alphaProvider = { alphaProgress.value }
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = sheetShape,
                color = if (useOpaqueNativeShadow) palette.dialogSurface else Color.Transparent,
                shadowElevation = if (useOpaqueNativeShadow) 18.dp else 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!useOpaqueNativeShadow) {
                                Modifier.graphicsLayer { alpha = alphaProgress.value.coerceIn(0f, 1f) }
                            } else {
                                Modifier
                            }
                        )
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
                    ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                        com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                            CompositionLocalProvider(LocalParentHasWallpaperBlur provides true) {
                                content()
                            }
                        }
                    }
                }
            }
            }
            DialogSystemBarScrims(barTransparency)
        }
    }
}

/**
 * Shared centered frosted-glass modal dialog honoring [LauncherSurfaceTarget.MENUS_AND_SHEETS]
 * palette, corner radius, text scale, elevation, and tap-outside dismissal.
 */
@Composable
fun LauncherCenteredDialog(
    onDismiss: () -> Unit,
    maxWidth: Dp = 480.dp,
    maxHeight: Dp = Dp.Unspecified,
    widthFraction: Float = 1f,
    outerHorizontalPadding: Dp = 20.dp,
    outerVerticalPadding: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    shadowElevation: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        androidx.compose.foundation.shape.RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge

    val barTransparency = LocalSystemBarTransparency.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .systemBarsPadding()
                    .imePadding()
                    .padding(horizontal = outerHorizontalPadding, vertical = outerVerticalPadding),
                contentAlignment = Alignment.Center
            ) {
            val useOpaqueNativeShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
            Surface(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .widthIn(max = maxWidth)
                    .then(if (maxHeight != Dp.Unspecified) Modifier.heightIn(max = maxHeight) else Modifier)
                    .then(
                        if (!useOpaqueNativeShadow) {
                            Modifier.outerElevationShadow(
                                elevation = shadowElevation,
                                shape = dialogShape,
                                isDark = palette.isDark,
                                isTransparentTheme = palette.isTransparentTheme
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = dialogShape,
                color = if (useOpaqueNativeShadow) palette.dialogSurface else Color.Transparent,
                shadowElevation = if (useOpaqueNativeShadow) shadowElevation else 0.dp
            ) {
                ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                    com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                        CompositionLocalProvider(LocalParentHasWallpaperBlur provides true) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                                    .frostedGlassSurface(
                                        palette = palette,
                                        shape = dialogShape,
                                        surfaceColor = palette.dialogSurface,
                                        borderWidth = 1.dp,
                                        elevatedSheen = true
                                    )
                                    .padding(contentPadding),
                                verticalArrangement = verticalArrangement,
                                content = content
                            )
                        }
                    }
                }
            }
            }
            DialogSystemBarScrims(barTransparency)
        }
    }
}

/**
 * Shared frosted/glass scrollable popup card anchored beside an item or touch point.
 */
@Composable
fun AnchoredFrostedPopupCard(
    anchorRect: Rect?,
    isPointerStillDown: Boolean = false,
    touchPosition: Offset? = null,
    maxPopupWidth: Dp = 304.dp,
    maxPopupHeightFraction: Float = 0.96f,
    contentPadding: Dp = 14.dp,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val popupShape = menuOverride.cornerRadiusDp?.let {
        androidx.compose.foundation.shape.RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.large
    val scrollState = rememberScrollState()
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        touchPosition = touchPosition,
        maxPopupWidth = maxPopupWidth,
        maxPopupHeightFraction = maxPopupHeightFraction,
        onDismiss = onDismiss
    ) { popupModifier ->
        val useOpaqueNativeShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .then(
                    if (!useOpaqueNativeShadow) {
                        Modifier.outerElevationShadow(
                            elevation = 14.dp,
                            shape = popupShape,
                            isDark = palette.isDark,
                            isTransparentTheme = palette.isTransparentTheme
                        )
                    } else {
                        Modifier
                    }
                ),
            shape = popupShape,
            color = if (useOpaqueNativeShadow) palette.dialogSurface else Color.Transparent,
            shadowElevation = if (useOpaqueNativeShadow) 16.dp else 0.dp
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                    Column(
                        modifier = Modifier
                            .wallpaperBlurBackdrop(shape = popupShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = palette,
                                shape = popupShape,
                                surfaceColor = palette.dialogSurface,
                                borderWidth = 1.dp,
                                elevatedSheen = true
                            )
                            .verticalScroll(scrollState, enabled = scrollState.maxValue > 0)
                            .padding(contentPadding),
                        content = content
                    )
                }
            }
        }
    }
}
