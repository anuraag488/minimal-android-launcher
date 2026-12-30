package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.ConfirmableDangerIconButton

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeGridConfig

import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.anu.launcher.R
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.GridRect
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
    paddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    suppressLongPress: () -> Boolean = { false },
    onLongPressWidget: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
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
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AppWidgetHostContent(
                        appWidgetId = widgetItem.appWidgetId,
                        providerInfo = providerInfo,
                        appWidgetHost = appWidgetHost,
                        widthDp = maxWidth.value.coerceAtLeast(64f),
                        heightDp = maxHeight.value.coerceAtLeast(64f),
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
                label = null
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
                        colSpan = w.colSpan,
                        rowSpan = w.rowSpan,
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
            } else {
                HomeWidgetResizeFrame(
                    itemId = widgetItem.id,
                    currentRect = widgetItem.gridRect(),
                    minColSpan = 1,
                    minRowSpan = 1,
                    maxSubColumns = maxSubColumns,
                    maxSubRows = maxSubRows,
                    subCellWidthPx = subCellWidthPx,
                    subCellHeightPx = subCellHeightPx,
                    onFinishResize = onFinishResize,
                    onResizeRect = onResizeRect,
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
                    IconButton(onClick = { onResizeDeltaDp(-32) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Shorter",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = { onResizeDeltaDp(+32) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Taller",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (hasWidgetSettings) {
                        IconButton(onClick = onWidgetSettingsClick, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = "Widget settings",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(onClick = onMoveToHome, modifier = Modifier.size(28.dp)) {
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
                    IconButton(onClick = onFinishEdit, modifier = Modifier.size(28.dp)) {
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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(folderWidget.heightDp.dp)
            ) {
                AppWidgetHostContent(
                    appWidgetId = folderWidget.appWidgetId,
                    providerInfo = providerInfo,
                    appWidgetHost = appWidgetHost,
                    widthDp = maxWidth.value.coerceAtLeast(100f),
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

/**
 * Interactive 8-handle resize overlay (all 4 corners + all 4 edges) for Home Screen widgets
 * and built-in cards. Uses root-space pointer tracking via [LayoutCoordinates.localToRoot]
 * so dragging Top or Left handles never suffers local-coordinate feedback jitter.
 */
@Composable
internal fun WidgetResizeHandlesOverlay(
    itemId: String,
    currentRect: GridRect,
    minColSpan: Int,
    minRowSpan: Int,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onResizeRect: (GridRect) -> Boolean,
    modifier: Modifier = Modifier
) {
    var activeHandle by remember(itemId) { mutableStateOf<WidgetResizeHandle?>(null) }

    fun setHandleActive(handle: WidgetResizeHandle, active: Boolean) {
        if (active) {
            activeHandle = handle
        } else if (activeHandle == handle) {
            activeHandle = null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactCorners = maxWidth < 96.dp || maxHeight < 96.dp
        val showTopEdge = maxWidth >= 78.dp || activeHandle == WidgetResizeHandle.TOP
        val showBottomEdge = maxWidth >= 78.dp || activeHandle == WidgetResizeHandle.BOTTOM
        val showLeftEdge = maxHeight >= 78.dp || activeHandle == WidgetResizeHandle.LEFT
        val showRightEdge = maxHeight >= 78.dp || activeHandle == WidgetResizeHandle.RIGHT

        // 4 Corners (always available)
        ResizeHandleGrip(
            itemId = itemId,
            handle = WidgetResizeHandle.TOP_LEFT,
            currentRect = currentRect,
            minColSpan = minColSpan,
            minRowSpan = minRowSpan,
            maxSubColumns = maxSubColumns,
            maxSubRows = maxSubRows,
            subCellWidthPx = subCellWidthPx,
            subCellHeightPx = subCellHeightPx,
            isActive = activeHandle == WidgetResizeHandle.TOP_LEFT,
            compact = compactCorners,
            onActiveChange = { active -> setHandleActive(WidgetResizeHandle.TOP_LEFT, active) },
            onResizeRect = onResizeRect,
            modifier = Modifier.align(Alignment.TopStart)
        )
        ResizeHandleGrip(
            itemId = itemId,
            handle = WidgetResizeHandle.TOP_RIGHT,
            currentRect = currentRect,
            minColSpan = minColSpan,
            minRowSpan = minRowSpan,
            maxSubColumns = maxSubColumns,
            maxSubRows = maxSubRows,
            subCellWidthPx = subCellWidthPx,
            subCellHeightPx = subCellHeightPx,
            isActive = activeHandle == WidgetResizeHandle.TOP_RIGHT,
            compact = compactCorners,
            onActiveChange = { active -> setHandleActive(WidgetResizeHandle.TOP_RIGHT, active) },
            onResizeRect = onResizeRect,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        ResizeHandleGrip(
            itemId = itemId,
            handle = WidgetResizeHandle.BOTTOM_LEFT,
            currentRect = currentRect,
            minColSpan = minColSpan,
            minRowSpan = minRowSpan,
            maxSubColumns = maxSubColumns,
            maxSubRows = maxSubRows,
            subCellWidthPx = subCellWidthPx,
            subCellHeightPx = subCellHeightPx,
            isActive = activeHandle == WidgetResizeHandle.BOTTOM_LEFT,
            compact = compactCorners,
            onActiveChange = { active -> setHandleActive(WidgetResizeHandle.BOTTOM_LEFT, active) },
            onResizeRect = onResizeRect,
            modifier = Modifier.align(Alignment.BottomStart)
        )
        ResizeHandleGrip(
            itemId = itemId,
            handle = WidgetResizeHandle.BOTTOM_RIGHT,
            currentRect = currentRect,
            minColSpan = minColSpan,
            minRowSpan = minRowSpan,
            maxSubColumns = maxSubColumns,
            maxSubRows = maxSubRows,
            subCellWidthPx = subCellWidthPx,
            subCellHeightPx = subCellHeightPx,
            isActive = activeHandle == WidgetResizeHandle.BOTTOM_RIGHT,
            compact = compactCorners,
            onActiveChange = { active -> setHandleActive(WidgetResizeHandle.BOTTOM_RIGHT, active) },
            onResizeRect = onResizeRect,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        // Top & Bottom Edge Handles
        if (showTopEdge) {
            ResizeHandleGrip(
                itemId = itemId,
                handle = WidgetResizeHandle.TOP,
                currentRect = currentRect,
                minColSpan = minColSpan,
                minRowSpan = minRowSpan,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                isActive = activeHandle == WidgetResizeHandle.TOP,
                compact = compactCorners,
                onActiveChange = { active -> setHandleActive(WidgetResizeHandle.TOP, active) },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        if (showBottomEdge) {
            ResizeHandleGrip(
                itemId = itemId,
                handle = WidgetResizeHandle.BOTTOM,
                currentRect = currentRect,
                minColSpan = minColSpan,
                minRowSpan = minRowSpan,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                isActive = activeHandle == WidgetResizeHandle.BOTTOM,
                compact = compactCorners,
                onActiveChange = { active -> setHandleActive(WidgetResizeHandle.BOTTOM, active) },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Left & Right Edge Handles
        if (showLeftEdge) {
            ResizeHandleGrip(
                itemId = itemId,
                handle = WidgetResizeHandle.LEFT,
                currentRect = currentRect,
                minColSpan = minColSpan,
                minRowSpan = minRowSpan,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                isActive = activeHandle == WidgetResizeHandle.LEFT,
                compact = compactCorners,
                onActiveChange = { active -> setHandleActive(WidgetResizeHandle.LEFT, active) },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        if (showRightEdge) {
            ResizeHandleGrip(
                itemId = itemId,
                handle = WidgetResizeHandle.RIGHT,
                currentRect = currentRect,
                minColSpan = minColSpan,
                minRowSpan = minRowSpan,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                isActive = activeHandle == WidgetResizeHandle.RIGHT,
                compact = compactCorners,
                onActiveChange = { active -> setHandleActive(WidgetResizeHandle.RIGHT, active) },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun ResizeHandleGrip(
    itemId: String,
    handle: WidgetResizeHandle,
    currentRect: GridRect,
    minColSpan: Int,
    minRowSpan: Int,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    isActive: Boolean,
    compact: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val handleCoordsHolder = remember(itemId, handle) { ResizeHandleCoordsHolder() }

    val latestRect by rememberUpdatedState(currentRect)
    val latestMinCol by rememberUpdatedState(minColSpan)
    val latestMinRow by rememberUpdatedState(minRowSpan)
    val latestMaxCols by rememberUpdatedState(maxSubColumns)
    val latestMaxRows by rememberUpdatedState(maxSubRows)
    val latestSubW by rememberUpdatedState(subCellWidthPx)
    val latestSubH by rememberUpdatedState(subCellHeightPx)
    val latestOnActive by rememberUpdatedState(onActiveChange)
    val latestOnResizeRect by rememberUpdatedState(onResizeRect)

    DisposableEffect(itemId, handle) {
        onDispose { latestOnActive(false) }
    }

    val touchModifier = when {
        handle.isCorner -> Modifier.size(if (compact) 24.dp else 28.dp)
        handle.isHorizontalEdge -> Modifier.width(if (compact) 38.dp else 48.dp).height(20.dp)
        else -> Modifier.width(20.dp).height(if (compact) 38.dp else 48.dp)
    }

    val palette = LocalLauncherPalette.current
    val fillColor = if (isActive) palette.secondary else palette.primary
    val borderColor = if (isActive) palette.onSecondary else palette.onPrimary
    val borderWidth = if (isActive) 2.dp else 1.5.dp

    Box(
        modifier = modifier
            .then(touchModifier)
            .onGloballyPositioned { coords -> handleCoordsHolder.coords = coords }
            .pointerInput(itemId, handle) {
                var anchorRoot = Offset.Zero
                var startRect = GridRect(0, 0, 1, 1)
                var lastDesiredRect = GridRect(0, 0, 1, 1)
                var hasAnchor = false

                detectDragGestures(
                    onDragStart = { localOffset ->
                        val coords = handleCoordsHolder.coords
                        if (coords != null && coords.isAttached) {
                            anchorRoot = coords.localToRoot(localOffset)
                            startRect = latestRect
                            lastDesiredRect = latestRect
                            hasAnchor = true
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
                        val deltaX = currentRoot.x - anchorRoot.x
                        val deltaY = currentRoot.y - anchorRoot.y

                        val cellW = latestSubW.coerceAtLeast(12f)
                        val cellH = latestSubH.coerceAtLeast(12f)
                        val stepsX = (deltaX / cellW).roundToInt()
                        val stepsY = (deltaY / cellH).roundToInt()

                        val startLeft = startRect.col
                        val startRight = startRect.col + startRect.colSpan
                        val startTop = startRect.row
                        val startBottom = startRect.row + startRect.rowSpan

                        var newLeft = startLeft
                        var newRight = startRight
                        var newTop = startTop
                        var newBottom = startBottom

                        if (handle.affectsLeft) {
                            newLeft = (startLeft + stepsX).coerceIn(0, (startRight - latestMinCol).coerceAtLeast(0))
                        }
                        if (handle.affectsRight) {
                            val minRight = (startLeft + latestMinCol).coerceAtMost(latestMaxCols)
                            newRight = (startRight + stepsX).coerceIn(minRight, latestMaxCols)
                        }
                        if (handle.affectsTop) {
                            newTop = (startTop + stepsY).coerceIn(0, (startBottom - latestMinRow).coerceAtLeast(0))
                        }
                        if (handle.affectsBottom) {
                            val minBottom = (startTop + latestMinRow).coerceAtMost(latestMaxRows)
                            newBottom = (startBottom + stepsY).coerceIn(minBottom, latestMaxRows)
                        }

                        val desired = GridRect(
                            col = newLeft,
                            row = newTop,
                            colSpan = (newRight - newLeft).coerceAtLeast(latestMinCol),
                            rowSpan = (newBottom - newTop).coerceAtLeast(latestMinRow)
                        )

                        if (desired != lastDesiredRect) {
                            lastDesiredRect = desired
                            if (latestOnResizeRect(desired)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        hasAnchor = false
                        latestOnActive(false)
                    },
                    onDragCancel = {
                        hasAnchor = false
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
                        .width(if (isActive) 38.dp else if (compact) 26.dp else 34.dp)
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
                        .height(if (isActive) 38.dp else if (compact) 26.dp else 34.dp)
                        .clip(PillShape)
                        .background(fillColor)
                        .border(borderWidth, borderColor, PillShape)
                )
            }
        }
    }
}

private class WidgetBarOffsetHolder {
    var coords: LayoutCoordinates? = null
    var rootPos: Offset = Offset.Zero
}

private class ResizeHandleCoordsHolder {
    var coords: LayoutCoordinates? = null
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

@Composable
internal fun BoxScope.HomeWidgetResizeFrame(
    itemId: String,
    currentRect: GridRect,
    minColSpan: Int,
    minRowSpan: Int,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (startRoot: Offset) -> Unit,
    onEndDrag: () -> Unit
) {
    val barPosHolder = remember(itemId) { WidgetBarOffsetHolder() }
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestEndDrag by rememberUpdatedState(onEndDrag)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
            .onGloballyPositioned { coords ->
                barPosHolder.coords = coords
                barPosHolder.rootPos = coords.positionInRoot()
            }
            .pointerInput(itemId) {
                detectDragGestures(
                    onDragStart = { localOffset ->
                        val startRoot = barPosHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (barPosHolder.rootPos + localOffset)
                        latestStartDrag(startRoot)
                    },
                    onDrag = { change, _ -> change.consume() },
                    onDragEnd = { latestEndDrag() }
                )
            }
    )
    WidgetResizeHandlesOverlay(
        itemId = itemId,
        currentRect = currentRect,
        minColSpan = minColSpan,
        minRowSpan = minRowSpan,
        maxSubColumns = maxSubColumns,
        maxSubRows = maxSubRows,
        subCellWidthPx = subCellWidthPx,
        subCellHeightPx = subCellHeightPx,
        onResizeRect = onResizeRect
    )
    WidgetResizeFloatingDoneChip(
        spanLabel = "${HomeGridConfig.formatSubSpan(currentRect.colSpan)}×${HomeGridConfig.formatSubSpan(currentRect.rowSpan)}",
        onFinish = onFinishResize,
        modifier = Modifier.align(Alignment.Center)
    )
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
            .onGloballyPositioned { coords ->
                barPosHolder.coords = coords
                barPosHolder.rootPos = coords.positionInRoot()
            }
            .pointerInput(itemId) {
                detectDragGestures(
                    onDragStart = { localOffset ->
                        val startRoot = barPosHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (barPosHolder.rootPos + localOffset)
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactCorners = maxWidth < 96.dp || maxHeight < 96.dp
        val showTopEdge = maxWidth >= 68.dp || activeHandle == WidgetResizeHandle.TOP
        val showBottomEdge = maxWidth >= 68.dp || activeHandle == WidgetResizeHandle.BOTTOM
        val showLeftEdge = maxHeight >= 68.dp || activeHandle == WidgetResizeHandle.LEFT
        val showRightEdge = maxHeight >= 68.dp || activeHandle == WidgetResizeHandle.RIGHT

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
            .onGloballyPositioned { coords -> handleCoordsHolder.coords = coords }
            .pointerInput(itemId, handle, density) {
                var anchorRoot = Offset.Zero
                var startBounds = FreeformBounds()
                var lastDesired = FreeformBounds()
                var hasAnchor = false

                detectDragGestures(
                    onDragStart = { localOffset ->
                        val coords = handleCoordsHolder.coords
                        if (coords != null && coords.isAttached) {
                            anchorRoot = coords.localToRoot(localOffset)
                            startBounds = latestBounds
                            lastDesired = latestBounds
                            hasAnchor = true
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
                            latestOnResize(desired)
                        }
                    },
                    onDragEnd = {
                        if (hasAnchor && lastDesired != startBounds) {
                            latestOnCommitHistory?.invoke(startBounds)
                        }
                        hasAnchor = false
                        latestOnActive(false)
                    },
                    onDragCancel = {
                        if (hasAnchor && lastDesired != startBounds) {
                            latestOnCommitHistory?.invoke(startBounds)
                        }
                        hasAnchor = false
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
    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.dialogSurface,
        shadowElevation = if (palette.isTransparentTheme) 0.dp else 6.dp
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
    centerLabel: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val outlineColor = palette.primary.copy(alpha = 0.72f)
    val fillColor = palette.primary.copy(alpha = if (centerLabel) 0.08f else 0.04f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad)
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
