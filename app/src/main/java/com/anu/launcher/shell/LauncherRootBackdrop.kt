package com.anu.launcher.shell

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.feature.drawer.ActiveAzPadOverlayState
import com.anu.launcher.feature.drawer.DrawerAzPadOverlay
import com.anu.launcher.feature.home.HomeScreen
import com.anu.launcher.feature.home.HomeScreenBoundsCallbacks
import com.anu.launcher.feature.home.HomeScreenData
import com.anu.launcher.feature.home.HomeScreenDragState
import com.anu.launcher.feature.home.HomeScreenInteractionCallbacks
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun LauncherWidgetAzPadOverlayHost(
    ui: LauncherUiState,
    dimBackground: Boolean,
    widthPercent: Int
) {
    val transitions = LocalLauncherTransitions.current
    val livePad = ui.activeWidgetAzPadOverlay?.takeIf { !ui.isDrawerOpen }
    val lastPadHolder = remember { arrayOfNulls<ActiveAzPadOverlayState>(1) }
    if (livePad != null) lastPadHolder[0] = livePad
    AnimatedVisibility(
        visible = livePad != null,
        enter = EnterTransition.None,
        exit = transitions.azPadExit()
    ) {
        DisposableEffect(Unit) {
            onDispose {
                if (ui.activeWidgetAzPadOverlay == null || ui.isDrawerOpen) {
                    lastPadHolder[0] = null
                }
            }
        }
        val padState = livePad ?: lastPadHolder[0] ?: return@AnimatedVisibility
        DrawerAzPadOverlay(
            rows = padState.rows,
            activeAzLetter = padState.activeAzLetter,
            anchorButtonRect = padState.anchorButtonRect,
            boundsHolder = padState.boundsHolder,
            dimBackground = dimBackground,
            widthPercent = widthPercent,
            hoveredLabelProvider = { ui.activeWidgetAzPadOverlay?.hoveredLabel },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun LauncherGlassBlurContainer(
    ui: LauncherUiState,
    glassBlurEnabled: Boolean,
    glassBlurRadiusDp: Int,
    blurBehindFolder: Boolean,
    blurBehindAppDrawer: Boolean,
    widgetBlurEnabled: Boolean,
    hasExternalPinOverlay: Boolean,
    isDraggingOverHome: Boolean,
    onUpdateWindowBackdropBlur: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    if (!glassBlurEnabled) {
        LaunchedEffect(Unit) {
            onUpdateWindowBackdropBlur(0)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
        return
    }
    val density = LocalDensity.current
    val targetGlassBlurDp = if (
        !isDraggingOverHome &&
        (hasExternalPinOverlay || ui.shouldBlurHomeBackdrop(blurBehindFolder, blurBehindAppDrawer))
    ) {
        glassBlurRadiusDp.dp
    } else {
        0.dp
    }
    val transitions = LocalLauncherTransitions.current
    val animatedHomeBlurDpState = animateDpAsState(
        targetValue = targetGlassBlurDp,
        animationSpec = transitions.effectsSpec(0.85f),
        label = "transparent_home_blur"
    )
    val isCardBlurActive = widgetBlurEnabled && LocalWallpaperBlurRenderState.current.isEnabled
    val targetWindowBlurPx = if (isCardBlurActive) {
        0
    } else {
        with(density) { (targetGlassBlurDp * 1.35f).toPx().roundToInt() }
    }
    LaunchedEffect(targetWindowBlurPx) {
        onUpdateWindowBackdropBlur(targetWindowBlurPx)
    }

    val blurEffectCache = remember { CachedBlurEffectHolder() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val blurPx = animatedHomeBlurDpState.value.toPx()
                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
                    if (blurEffectCache.effect == null || abs(blurEffectCache.radiusPx - blurPx) > 0.25f) {
                        blurEffectCache.radiusPx = blurPx
                        blurEffectCache.effect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                    }
                    blurEffectCache.effect
                } else {
                    blurEffectCache.radiusPx = -1f
                    blurEffectCache.effect = null
                    null
                }
            }
    ) {
        content()
    }
}

@Composable
internal fun LauncherHomeScreenHost(
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    data: HomeScreenData,
    drag: HomeScreenDragState,
    bounds: HomeScreenBoundsCallbacks,
    interactions: HomeScreenInteractionCallbacks
) {
    HomeScreen(
        state = stateHolder.state,
        pagerState = pagerState,
        data = data,
        drag = drag,
        bounds = bounds,
        interactions = interactions
    )
}

private class CachedBlurEffectHolder {
    var radiusPx: Float = -1f
    var effect: RenderEffect? = null
}

