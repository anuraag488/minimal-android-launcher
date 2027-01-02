package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.ConfirmableDangerIconButton

import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.res.Configuration
import android.view.View
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.anu.launcher.R
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NotificationWidgetConfig
import androidx.compose.ui.graphics.toArgb
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import com.anu.launcher.core.ui.LocalHomeGestureTouchGuard
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.widget.LauncherAppWidgetHostView
import kotlin.math.roundToInt
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.core.LauncherLogger
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize

@Stable
data class WidgetRefreshState(
    val themeEpoch: Int = 0,
    val packageRefreshEpoch: Int = 0,
    val packageEpochs: Map<String, Int> = emptyMap()
)

val LocalWidgetRefreshState = compositionLocalOf { WidgetRefreshState() }

private class WidgetLongPressTouchGuard {
    var movedBeyondSlop: Boolean = false
    var startedWhileSuppressed: Boolean = false
}

@Composable
internal fun AppWidgetHostContent(
    appWidgetId: Int,
    providerInfo: AppWidgetProviderInfo,
    appWidgetHost: LauncherAppWidgetHost,
    widthDp: Float,
    heightDp: Float,
    isDark: Boolean,
    suppressLongPress: () -> Boolean = { false },
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val cornerRadiusDp = LocalLauncherCornerRadiusDp.current
    val errorBgArgb = palette.cardSurfaceElevated.toArgb()
    val errorTextArgb = palette.textPrimary.toArgb()
    val errorBorderArgb = palette.borderSubtle.toArgb()
    val errorRadiusDp = cornerRadiusDp.toFloat()
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestSuppressLongPress by rememberUpdatedState(suppressLongPress)
    val touchGuard = remember(appWidgetId) { WidgetLongPressTouchGuard() }
    val touchSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val systemNightMode = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK
    val widgetThemeEpoch = LocalWidgetRefreshState.current.themeEpoch
    val providerPackageEpoch = LocalWidgetRefreshState.current.packageEpochs[providerInfo.provider.packageName] ?: 0
    val appliedState = remember(appWidgetId, systemNightMode, widgetThemeEpoch, providerPackageEpoch) {
        WidgetViewAppliedState()
    }
    val wInt = widthDp.roundToInt()
    val hInt = heightDp.roundToInt()

    val applyWidgetSize: (AppWidgetHostView, Float, Float, Int, Int) -> Unit = { hostView, wF, hF, wi, hi ->
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(
                    Bundle(),
                    arrayListOf(SizeF(wF, hF))
                )
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(null, wi, hi, wi, hi)
            }
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w("AppWidgetHostContent", "updateAppWidgetSize failed for id=$appWidgetId", err)
        }
        appliedState.lastWidthInt = wi
        appliedState.lastHeightInt = hi
    }

    LaunchedEffect(appWidgetId, systemNightMode, widgetThemeEpoch, providerPackageEpoch, wInt, hInt) {
        val hostView = appliedState.lastView as? AppWidgetHostView ?: return@LaunchedEffect
        if (appliedState.lastWidthInt == wInt && appliedState.lastHeightInt == hInt) return@LaunchedEffect
        if (appliedState.lastWidthInt >= 0 && appliedState.lastHeightInt >= 0) {
            kotlinx.coroutines.delay(180L)
        }
        if (appliedState.lastView === hostView && (appliedState.lastWidthInt != wInt || appliedState.lastHeightInt != hInt)) {
            applyWidgetSize(hostView, widthDp, heightDp, wInt, hInt)
        }
    }

    val isLongPressSuppressed: () -> Boolean = remember(appWidgetId, touchGuard) {
        { touchGuard.movedBeyondSlop || touchGuard.startedWhileSuppressed || latestSuppressLongPress() }
    }
    val homeGestureGuard = LocalHomeGestureTouchGuard.current
    val onWidgetVerticalScrollCb: () -> Unit = remember(homeGestureGuard) {
        { homeGestureGuard?.markWidgetScrolled() }
    }
    val widgetNestedScrollObserver = remember(homeGestureGuard) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) {
                    homeGestureGuard?.markWidgetScrolled()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (consumed.y != 0f) {
                    homeGestureGuard?.markWidgetScrolled()
                }
                return Velocity.Zero
            }
        }
    }
    val guardedLongPress: () -> Unit = remember(appWidgetId, touchGuard) {
        {
            if (!isLongPressSuppressed()) {
                latestOnLongPress()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(appWidgetId, touchSlopPx, homeGestureGuard) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downPos = down.position
                    touchGuard.movedBeyondSlop = false
                    touchGuard.startedWhileSuppressed = latestSuppressLongPress()
                    homeGestureGuard?.suppressDoubleTap()
                    val hostView = appliedState.lastView as? LauncherAppWidgetHostView
                    val canScrollBackward = hostView?.canAnyChildScrollVertically(-1) == true
                    val canScrollForward = hostView?.canAnyChildScrollVertically(1) == true
                    if (canScrollBackward) {
                        homeGestureGuard?.blockSwipeDownForGesture()
                    }
                    if (canScrollForward) {
                        homeGestureGuard?.blockSwipeUpForGesture()
                    }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val activeChanges = event.changes
                        if (activeChanges.size > 1) {
                            touchGuard.movedBeyondSlop = true
                        }
                        val primary = activeChanges.firstOrNull { it.id == down.id }
                        if (primary == null || !primary.pressed) {
                            break
                        }
                        val delta = primary.position - downPos
                        if (delta.getDistance() > touchSlopPx) {
                            touchGuard.movedBeyondSlop = true
                            if (kotlin.math.abs(delta.y) > kotlin.math.abs(delta.x)) {
                                if ((delta.y > 0f && canScrollBackward) || (delta.y < 0f && canScrollForward)) {
                                    homeGestureGuard?.markWidgetScrolled()
                                }
                            }
                        }
                    }
                }
            }
            .nestedScroll(widgetNestedScrollObserver)
    ) {
    key(appWidgetId, systemNightMode, widgetThemeEpoch, providerPackageEpoch) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                runCatching {
                    appWidgetHost.createView(
                        ctx,
                        appWidgetId,
                        providerInfo
                    )
                }.onFailure { err ->
                    LauncherLogger.w("AppWidgetHostContent", "createView failed for id=$appWidgetId", err)
                }.getOrElse {
                    LauncherAppWidgetHostView(ctx).apply {
                        this.errorBgArgb = errorBgArgb
                        this.errorTextArgb = errorTextArgb
                        this.errorBorderArgb = errorBorderArgb
                        this.errorCornerRadiusDp = errorRadiusDp
                        showErrorPlaceholder()
                    }
                }.apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setPadding(0, 0, 0, 0)
                    if (this is LauncherAppWidgetHostView) {
                        this.errorBgArgb = errorBgArgb
                        this.errorTextArgb = errorTextArgb
                        this.errorBorderArgb = errorBorderArgb
                        this.errorCornerRadiusDp = errorRadiusDp
                        onWidgetLongPress = guardedLongPress
                        shouldSuppressLongPress = isLongPressSuppressed
                        onWidgetVerticalScroll = onWidgetVerticalScrollCb
                    }
                }
            },
            update = { hostView ->
                if (hostView is LauncherAppWidgetHostView) {
                    hostView.errorBgArgb = errorBgArgb
                    hostView.errorTextArgb = errorTextArgb
                    hostView.errorBorderArgb = errorBorderArgb
                    hostView.errorCornerRadiusDp = errorRadiusDp
                    hostView.onWidgetVerticalScroll = onWidgetVerticalScrollCb
                }
                if (appliedState.lastView !== hostView) {
                    hostView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    hostView.setPadding(0, 0, 0, 0)
                    if (hostView is LauncherAppWidgetHostView) {
                        hostView.onWidgetLongPress = guardedLongPress
                        hostView.shouldSuppressLongPress = isLongPressSuppressed
                        hostView.onWidgetVerticalScroll = onWidgetVerticalScrollCb
                    }
                    appliedState.resetFor(hostView)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && appliedState.lastIsDark != isDark) {
                    hostView.setOnLightBackground(!isDark)
                    appliedState.lastIsDark = isDark
                }
                if (appliedState.lastWidthInt < 0 || appliedState.lastHeightInt < 0) {
                    applyWidgetSize(hostView, widthDp, heightDp, wInt, hInt)
                }
            },
            onRelease = { hostView ->
                if (hostView is LauncherAppWidgetHostView) {
                    hostView.cancelLongPress()
                    hostView.onWidgetLongPress = null
                    hostView.shouldSuppressLongPress = null
                    hostView.onWidgetVerticalScroll = null
                }
                appliedState.resetFor(null)
            }
        )
    }
    }
}

/**
 * Free-grid Home Screen widget card.
 * Long-press the widget to reveal its inline resize & move frame:
 *  - Drag the top grip bar to freely move the widget across the grid, across pages, or into a folder.
 *  - Drag the bottom-right corner handle (or tap W/H buttons) to resize colSpan x rowSpan.
 *  - Tap the Move-to-Folder button or Remove button.
 */
@Composable
fun GridWidgetCard(
    widgetItem: HomeItem.Widget,
    pageIndex: Int,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isResizing: Boolean,
    showOutlineHighlight: Boolean = false,
    onTapSelectForResize: (() -> Unit)? = null,
    paddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    suppressLongPress: () -> Boolean = { false },
    onLongPressWidget: () -> Unit,
    onFinishResize: () -> Unit,
    onRebindWidgetClick: () -> Unit,
    onStartWidgetDrag: (DragPayload.HomeWidget, Offset) -> Unit,
    onEndWidgetDrag: () -> Unit,
    freeformBounds: FreeformBounds? = null,
    pageWidthDp: Float = 360f,
    maxBottomDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP,
    snapStepDp: Int = FreeformConfig.DEFAULT_SNAP_DP,
    siblingBounds: List<FreeformBounds> = emptyList(),
    onResizeFreeform: ((FreeformBounds) -> Boolean)? = null,
    onCommitFreeformHistory: ((FreeformBounds) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val packageRefreshEpoch = LocalWidgetRefreshState.current.packageRefreshEpoch
    val providerInfo = remember(widgetItem.appWidgetId, packageRefreshEpoch) {
        if (widgetItem.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            null
        } else {
            appWidgetManager.getAppWidgetInfo(widgetItem.appWidgetId)
        }
    }
    val latestWidget by rememberUpdatedState(widgetItem)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartWidgetDrag)

    val safePadDp = paddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    )
    val cardShape = MaterialTheme.shapes.large
    val outerPad = safePadDp.dp

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
        ) {
            if (providerInfo == null) {
                val canRestore = !widgetItem.providerComponent.isNullOrBlank()
                val shortProvider = widgetItem.providerComponent
                    ?.substringAfterLast('/')
                    ?.substringAfterLast('.')
                    .orEmpty()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (canRestore) palette.pillBackground else Color.Transparent)
                        .combinedClickable(
                            onClick = { if (canRestore) onRebindWidgetClick() },
                            onLongClick = onLongPressWidget
                        )
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (canRestore) "Tap to restore widget" else "Widget unavailable",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canRestore) palette.primary else palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (shortProvider.isNotEmpty()) {
                            Text(
                                text = shortProvider,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                val hostDensity = LocalDensity.current
                var hostSizePx by remember(widgetItem.id) { mutableStateOf(IntSize.Zero) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { if (it != hostSizePx) hostSizePx = it }
                ) {
                    val hostW = if (hostSizePx.width > 0) {
                        with(hostDensity) { hostSizePx.width.toDp().value }
                    } else {
                        (widgetItem.freeform.wFrac * pageWidthDp).coerceAtLeast(64f)
                    }
                    val hostH = if (hostSizePx.height > 0) {
                        with(hostDensity) { hostSizePx.height.toDp().value }
                    } else {
                        widgetItem.freeform.hDp.coerceAtLeast(64f)
                    }
                    AppWidgetHostContent(
                        appWidgetId = widgetItem.appWidgetId,
                        providerInfo = providerInfo,
                        appWidgetHost = appWidgetHost,
                        widthDp = hostW.coerceAtLeast(64f),
                        heightDp = hostH.coerceAtLeast(64f),
                        isDark = palette.isDark,
                        suppressLongPress = suppressLongPress,
                        onLongPress = onLongPressWidget
                    )
                }
            }
        }

        if (!isResizing && showOutlineHighlight) {
            val guideCornerRadiusDp = LocalLauncherCornerRadiusDp.current.coerceIn(
                NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
            ).dp
            WidgetGuideOutlineOverlay(
                outerPad = outerPad,
                cornerRadius = guideCornerRadiusDp,
                label = null,
                onClick = onTapSelectForResize
            )
        }

        if (isResizing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outerPad)
                    .clip(cardShape)
                    .border(2.dp, palette.primary, cardShape)
            )
            val widgetDragStart: (Offset) -> Unit = { startRoot ->
                val w = latestWidget
                latestStartDrag(
                    DragPayload.HomeWidget(
                        itemId = w.id,
                        appWidgetId = w.appWidgetId,
                        sourcePageIndex = latestPage
                    ),
                    startRoot
                )
            }
            if (freeformBounds != null && onResizeFreeform != null) {
                FreeformResizeFrame(
                    itemId = widgetItem.id,
                    currentBounds = freeformBounds,
                    minWFrac = widgetItem.minFreeformWFrac(),
                    minHDp = widgetItem.minFreeformHDp(),
                    pageWidthDp = pageWidthDp,
                    maxBottomDp = maxBottomDp,
                    snapStepDp = snapStepDp,
                    siblingBounds = siblingBounds,
                    onFinishResize = onFinishResize,
                    onResizeBounds = onResizeFreeform,
                    onCommitHistory = onCommitFreeformHistory,
                    onStartDrag = widgetDragStart,
                    onEndDrag = onEndWidgetDrag
                )
            }
        }
    }
}

/**
 * Live widget card hosted inside a Folder popup.
 * Long-press the widget inside the folder to resize height, move back to Home, or remove.
 */
@Composable
fun FolderWidgetCard(
    folderWidget: FolderWidget,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isEditing: Boolean,
    paddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    onLongPress: () -> Unit,
    onFinishEdit: () -> Unit,
    onResizeDeltaDp: (Int) -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onToggleRemovePadding: () -> Unit,
    onMoveToHome: () -> Unit,
    onRebindWidgetClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val packageRefreshEpoch = LocalWidgetRefreshState.current.packageRefreshEpoch
    val providerInfo = remember(folderWidget.appWidgetId, packageRefreshEpoch) {
        if (folderWidget.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            null
        } else {
            appWidgetManager.getAppWidgetInfo(folderWidget.appWidgetId)
        }
    }
    val hasWidgetSettings = providerInfo?.configure != null

    val safePadDp = paddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    )
    val isZeroPadding = safePadDp == 0
    val folderWidgetShape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isEditing) {
                    Modifier
                        .clip(folderWidgetShape)
                        .background(palette.cardSurfaceElevated)
                        .border(1.5.dp, palette.primary, folderWidgetShape)
                        .padding(6.dp)
                } else {
                    Modifier.padding(safePadDp.dp)
                }
            )
    ) {
        if (isEditing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${folderWidget.heightDp}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubGridNudgePill(
                        label = if (isZeroPadding) "0dp" else "${safePadDp}dp",
                        highlighted = isZeroPadding,
                        onClick = onToggleRemovePadding
                    )
                    CompactIconButton(onClick = { onResizeDeltaDp(-32) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Shorter",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    CompactIconButton(onClick = { onResizeDeltaDp(+32) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Taller",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (hasWidgetSettings) {
                        CompactIconButton(onClick = onWidgetSettingsClick, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = "Widget settings",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    CompactIconButton(onClick = onMoveToHome, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = "Move to Home",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    ConfirmableDangerIconButton(
                        contentDescription = "Remove widget",
                        iconSize = 16.dp,
                        buttonSize = 28.dp,
                        onConfirm = onRemove
                    )
                    CompactIconButton(onClick = onFinishEdit, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = "Done",
                            tint = palette.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (providerInfo == null) {
            val canRestore = !folderWidget.providerComponent.isNullOrBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (canRestore) palette.pillBackground else Color.Transparent)
                    .clickable(enabled = canRestore, onClick = onRebindWidgetClick)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (canRestore) "Tap to restore widget" else "Widget unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (canRestore) palette.primary else palette.textSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ConfirmableDangerIconButton(
                        contentDescription = "Remove widget",
                        iconSize = 16.dp,
                        buttonSize = 28.dp,
                        onConfirm = onRemove
                    )
                }
            }
        } else {
            val fwDensity = LocalDensity.current
            val fwScreenCfg = LocalConfiguration.current
            var fwWidthPx by remember(folderWidget.id) { mutableIntStateOf(0) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(folderWidget.heightDp.dp)
                    .onSizeChanged { if (it.width > 0 && it.width != fwWidthPx) fwWidthPx = it.width }
            ) {
                val fwWidthDp = if (fwWidthPx > 0) {
                    with(fwDensity) { fwWidthPx.toDp().value }
                } else {
                    (fwScreenCfg.screenWidthDp - 64).coerceAtLeast(100).toFloat()
                }
                AppWidgetHostContent(
                    appWidgetId = folderWidget.appWidgetId,
                    providerInfo = providerInfo,
                    appWidgetHost = appWidgetHost,
                    widthDp = fwWidthDp.coerceAtLeast(100f),
                    heightDp = folderWidget.heightDp.toFloat().coerceAtLeast(64f),
                    isDark = palette.isDark,
                    onLongPress = onLongPress
                )
            }
        }
    }
}

@Composable
internal fun SubGridNudgePill(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val bg = if (highlighted) palette.primary else palette.pillBackground
    val fg = if (highlighted) palette.onPrimary else palette.textPrimary
    val borderColor = if (highlighted) palette.primary else palette.primary.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .border(0.75.dp, borderColor, MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Medium
        )
    }
}

private class WidgetViewAppliedState {
    var lastView: View? = null
    var lastWidthInt: Int = -1
    var lastHeightInt: Int = -1
    var lastIsDark: Boolean? = null

    fun resetFor(view: View?) {
        lastView = view
        lastWidthInt = -1
        lastHeightInt = -1
        lastIsDark = null
    }
}

