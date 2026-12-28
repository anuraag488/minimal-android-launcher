package com.anu.launcher.feature.drawer

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LauncherTransitionConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Encapsulates one-handed App Drawer sheet physics, draw-phase offset/clip tracking,
 * and nested-scroll expansion so [AppDrawerOverlay] stays focused on drawer content.
 */
@Stable
internal class OneHandedDrawerSheetState(
    val oneHandedEnabled: Boolean,
    private val scope: CoroutineScope,
    private val transitionsProvider: () -> LauncherTransitionConfig
) {
    var isExpanded by mutableStateOf(false)

    // Non-delegated MutableFloatState: read ONLY inside Draw, Offset, and Gesture lambdas
    // so drag & scroll expansion run at 120fps with zero recompositions and zero grid re-measures.
    val sheetTopPxState = mutableFloatStateOf(0f)
    private var initialized: Boolean = false
    private var animJob: Job? = null
    var collapsedTopPx: Float = 0f
    var rootTopY: Float = 0f

    fun currentTopPx(forceFullHeight: Boolean): Float =
        if (!initialized && oneHandedEnabled && !forceFullHeight && !isExpanded) {
            collapsedTopPx
        } else {
            sheetTopPxState.floatValue
        }

    fun cancelAnimation() {
        animJob?.cancel()
    }

    fun animateTo(targetPx: Float) {
        animJob?.cancel()
        val start = sheetTopPxState.floatValue
        if (abs(start - targetPx) < 0.5f) {
            sheetTopPxState.floatValue = targetPx
            return
        }
        animJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = targetPx,
                animationSpec = transitionsProvider().enterSpec(0.80f)
            ) { value, _ ->
                sheetTopPxState.floatValue = value
            }
        }
    }

    fun syncTarget(forceFullHeight: Boolean, onRegisterTopY: (Float) -> Unit) {
        val targetPx = if (forceFullHeight || isExpanded) 0f else collapsedTopPx
        if (!initialized) {
            initialized = true
            sheetTopPxState.floatValue = targetPx
        } else {
            animateTo(targetPx)
        }
        onRegisterTopY(rootTopY + targetPx)
    }

    fun createScrollExpandConnection(
        gridState: LazyGridState,
        expandOnScrollProvider: () -> Boolean,
        anyDragActiveProvider: () -> Boolean,
        forceFullHeightProvider: () -> Boolean
    ): NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (
                source != NestedScrollSource.UserInput ||
                !oneHandedEnabled ||
                !expandOnScrollProvider() ||
                anyDragActiveProvider() ||
                forceFullHeightProvider()
            ) {
                return Offset.Zero
            }
            val maxTop = collapsedTopPx
            if (maxTop <= 1f) return Offset.Zero
            val cur = sheetTopPxState.floatValue
            if (available.y < 0f && cur > 0.5f) {
                cancelAnimation()
                val next = (cur + available.y).coerceIn(0f, maxTop)
                sheetTopPxState.floatValue = next
                if (next <= 0.5f && !isExpanded) {
                    isExpanded = true
                }
                return Offset(0f, next - cur)
            }
            if (
                available.y > 0f &&
                cur > 0.5f &&
                cur < maxTop - 0.5f &&
                gridState.firstVisibleItemIndex == 0 &&
                gridState.firstVisibleItemScrollOffset == 0
            ) {
                cancelAnimation()
                val next = (cur + available.y).coerceIn(0f, maxTop)
                sheetTopPxState.floatValue = next
                return Offset(0f, next - cur)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (
                !oneHandedEnabled ||
                !expandOnScrollProvider() ||
                anyDragActiveProvider() ||
                forceFullHeightProvider()
            ) {
                return Velocity.Zero
            }
            val maxTop = collapsedTopPx
            val cur = sheetTopPxState.floatValue
            if (maxTop > 1f && cur > 0.5f && cur < maxTop - 0.5f) {
                val shouldExpand = available.y < -240f || (available.y <= 240f && cur < maxTop * 0.82f)
                isExpanded = shouldExpand
                animateTo(if (shouldExpand) 0f else maxTop)
                return available
            }
            return Velocity.Zero
        }
    }
}

@Composable
internal fun rememberOneHandedDrawerSheetState(
    oneHandedEnabled: Boolean,
    scope: CoroutineScope
): OneHandedDrawerSheetState {
    val transitions = LocalLauncherTransitions.current
    val latestTransitions by rememberUpdatedState(transitions)
    return remember(oneHandedEnabled, scope) {
        OneHandedDrawerSheetState(
            oneHandedEnabled = oneHandedEnabled,
            scope = scope,
            transitionsProvider = { latestTransitions }
        )
    }
}

@Composable
internal fun OneHandedDrawerBackdropScrim(
    sheetState: OneHandedDrawerSheetState,
    forceFullHeight: Boolean,
    scrimColor: Color,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val top = sheetState.currentTopPx(forceFullHeight)
                if (top > 1f) {
                    val maxTop = sheetState.collapsedTopPx.coerceAtLeast(1f)
                    val frac = (top / maxTop).coerceIn(0f, 1f)
                    val scrimAlpha = (frac * 0.38f).coerceIn(0f, 0.42f)
                    if (scrimAlpha > 0.001f) {
                        drawRect(scrimColor.copy(alpha = scrimAlpha))
                    }
                }
            }
            .clickable(
                enabled = !sheetState.isExpanded && !forceFullHeight,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    )
}

@Composable
internal fun OneHandedDrawerBackdropSurface(
    sheetState: OneHandedDrawerSheetState,
    forceFullHeight: Boolean,
    collapsedTopPx: Float,
    sheetCornerDp: Int,
    sheetShape: Shape,
    palette: LauncherPalette,
    drawerHasExplicitBorder: Boolean,
    drawSheetTopRim: Boolean,
    sheetTopRimColor: Color,
    onRegisterTopY: (Float) -> Unit
) {
    val sheetClipPath = remember { Path() }
    LaunchedEffect(sheetState.oneHandedEnabled, sheetState.isExpanded, forceFullHeight, collapsedTopPx) {
        sheetState.syncTarget(forceFullHeight, onRegisterTopY)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val y = coords.positionInRoot().y
                if (sheetState.rootTopY != y) {
                    sheetState.rootTopY = y
                    val settledTarget = if (forceFullHeight || sheetState.isExpanded) 0f else collapsedTopPx
                    onRegisterTopY(y + settledTarget)
                }
            }
            .drawWithContent {
                val top = sheetState.currentTopPx(forceFullHeight).coerceIn(0f, size.height)
                if (top <= 0.5f) {
                    drawContent()
                } else {
                    val cornerPx = sheetCornerDp.dp.toPx()
                        .coerceAtMost((size.height - top).coerceAtLeast(0f) * 0.5f)
                    if (cornerPx > 0.5f) {
                        sheetClipPath.reset()
                        sheetClipPath.addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = top,
                                right = size.width,
                                bottom = size.height,
                                topLeftCornerRadius = CornerRadius(cornerPx, cornerPx),
                                topRightCornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        )
                        clipPath(sheetClipPath) { this@drawWithContent.drawContent() }
                    } else {
                        clipRect(top = top) { this@drawWithContent.drawContent() }
                    }
                    if (drawSheetTopRim) {
                        val rimY = top + 0.5.dp.toPx()
                        drawLine(
                            color = sheetTopRimColor,
                            start = Offset(cornerPx, rimY),
                            end = Offset(size.width - cornerPx, rimY),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
            .wallpaperBlurBackdrop(shape = sheetShape, enabled = true, ignoreParentBlur = true)
            .frostedGlassSurface(
                palette = palette,
                shape = sheetShape,
                surfaceColor = palette.drawerBackground,
                borderWidth = if (drawerHasExplicitBorder) 1.dp else 0.dp,
                elevatedSheen = false
            )
    )
}

@Composable
internal fun OneHandedDrawerDragHandle(
    sheetState: OneHandedDrawerSheetState,
    collapsedTopPx: Float,
    forceFullHeight: Boolean,
    swipeCloseEnabled: Boolean,
    onClearSearchFocus: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val latestForceFullHeight by rememberUpdatedState(forceFullHeight)
    val latestSwipeCloseEnabled by rememberUpdatedState(swipeCloseEnabled)
    val latestClearSearchFocus by rememberUpdatedState(onClearSearchFocus)
    val latestOnClose by rememberUpdatedState(onClose)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(sheetState, collapsedTopPx) {
                detectVerticalDragGestures(
                    onDragStart = { sheetState.cancelAnimation() },
                    onVerticalDrag = { _, dragAmount ->
                        val maxDrag = (collapsedTopPx * 1.45f).coerceAtLeast(160f)
                        sheetState.sheetTopPxState.floatValue = (sheetState.sheetTopPxState.floatValue + dragAmount)
                            .coerceIn(0f, maxDrag)
                    },
                    onDragEnd = {
                        val cur = sheetState.sheetTopPxState.floatValue
                        val maxTop = sheetState.collapsedTopPx.coerceAtLeast(1f)
                        if (sheetState.isExpanded) {
                            if (cur > maxTop * 1.25f && latestSwipeCloseEnabled) {
                                latestClearSearchFocus()
                                latestOnClose()
                            } else if (cur > maxTop * 0.22f) {
                                latestClearSearchFocus()
                                sheetState.isExpanded = false
                                sheetState.animateTo(maxTop)
                            } else {
                                sheetState.animateTo(0f)
                            }
                        } else {
                            if (cur < maxTop * 0.78f) {
                                sheetState.isExpanded = true
                                sheetState.animateTo(0f)
                            } else if (cur > maxTop * 1.22f) {
                                latestClearSearchFocus()
                                latestOnClose()
                            } else {
                                sheetState.animateTo(maxTop)
                            }
                        }
                    },
                    onDragCancel = {
                        val target = if (sheetState.isExpanded || latestForceFullHeight) 0f else sheetState.collapsedTopPx
                        sheetState.animateTo(target)
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (sheetState.isExpanded) onClearSearchFocus()
                sheetState.isExpanded = !sheetState.isExpanded
            }
            .padding(top = 8.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(PillShape)
                .background(palette.textMuted.copy(alpha = 0.42f))
        )
    }
}
