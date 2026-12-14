package com.anu.launcher.ui.components

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ScrollView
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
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
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.widget.LauncherAppWidgetHostView
import kotlin.math.roundToInt
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.DisposableEffect
import com.anu.launcher.model.SmartHubWidgetSlot
import com.anu.launcher.model.SmartHubWidgetSlotConfig

val LocalWidgetThemeEpoch = compositionLocalOf { 0 }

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
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestSuppressLongPress by rememberUpdatedState(suppressLongPress)
    val touchGuard = remember(appWidgetId) { WidgetLongPressTouchGuard() }
    val touchSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val systemNightMode = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK
    val widgetThemeEpoch = LocalWidgetThemeEpoch.current
    val appliedState = remember(appWidgetId, systemNightMode, widgetThemeEpoch) {
        WidgetViewAppliedState()
    }
    val wInt = widthDp.roundToInt()
    val hInt = heightDp.roundToInt()

    val applyWidgetSize: (AppWidgetHostView, Float, Float, Int, Int) -> Unit = { hostView, wF, hF, wi, hi ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hostView.updateAppWidgetSize(
                Bundle(),
                arrayListOf(SizeF(wF, hF))
            )
        } else {
            @Suppress("DEPRECATION")
            hostView.updateAppWidgetSize(null, wi, hi, wi, hi)
        }
        appliedState.lastWidthInt = wi
        appliedState.lastHeightInt = hi
    }

    LaunchedEffect(appWidgetId, systemNightMode, widgetThemeEpoch, wInt, hInt) {
        val hostView = appliedState.lastView as? AppWidgetHostView ?: return@LaunchedEffect
        if (appliedState.lastWidthInt == wInt && appliedState.lastHeightInt == hInt) return@LaunchedEffect
        if (appliedState.lastWidthInt >= 0 && appliedState.lastHeightInt >= 0) {
            kotlinx.coroutines.delay(180L)
        }
        if (appliedState.lastView === hostView && (appliedState.lastWidthInt != wInt || appliedState.lastHeightInt != hInt)) {
            applyWidgetSize(hostView, widthDp, heightDp, wInt, hInt)
        }
    }

    val guardedLongPress: () -> Unit = {
        if (!touchGuard.movedBeyondSlop && !touchGuard.startedWhileSuppressed && !latestSuppressLongPress()) {
            latestOnLongPress()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(appWidgetId, touchSlopPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downPos = down.position
                    touchGuard.movedBeyondSlop = false
                    touchGuard.startedWhileSuppressed = latestSuppressLongPress()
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
                        if ((primary.position - downPos).getDistance() > touchSlopPx) {
                            touchGuard.movedBeyondSlop = true
                        }
                    }
                }
            }
    ) {
    key(appWidgetId, systemNightMode, widgetThemeEpoch) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                appWidgetHost.createView(
                    ctx,
                    appWidgetId,
                    providerInfo
                ).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setPadding(0, 0, 0, 0)
                    enableWidgetNestedScroll(this)
                    if (this is LauncherAppWidgetHostView) {
                        onWidgetLongPress = guardedLongPress
                    }
                }
            },
            update = { hostView ->
                if (appliedState.lastView !== hostView) {
                    hostView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    hostView.setPadding(0, 0, 0, 0)
                    enableWidgetNestedScroll(hostView)
                    if (hostView is LauncherAppWidgetHostView) {
                        hostView.onWidgetLongPress = guardedLongPress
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
                    hostView.onWidgetLongPress = null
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
    onWidgetDragDelta: (Offset) -> Unit,
    onEndWidgetDrag: () -> Unit,
    onCancelWidgetDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val providerInfo = remember(widgetItem.appWidgetId) {
        if (widgetItem.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            null
        } else {
            appWidgetManager.getAppWidgetInfo(widgetItem.appWidgetId)
        }
    }
    val spanLabel = "${HomeGridConfig.formatSubSpan(widgetItem.colSpan)}×${HomeGridConfig.formatSubSpan(widgetItem.rowSpan)}"
    val barPosHolder = remember(widgetItem.id) { WidgetBarOffsetHolder() }
    val latestWidget by rememberUpdatedState(widgetItem)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartWidgetDrag)
    val latestDragDelta by rememberUpdatedState(onWidgetDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndWidgetDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelWidgetDrag)

    val safePadDp = paddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    )
    val cardShape = RoundedCornerShape(18.dp)
    val outerPad = if (isResizing) 9.dp else safePadDp.dp

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .then(
                    if (isResizing) {
                        Modifier
                            .clip(cardShape)
                            .background(palette.cardSurface.copy(alpha = 0.24f))
                            .border(2.dp, palette.primary, cardShape)
                    } else {
                        Modifier
                    }
                )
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
                        .clip(RoundedCornerShape(12.dp))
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

        // Pure Option 2 resize overlay: drag anywhere inside to move, drag 8 border handles to resize, tap ✓ or outside to finish
        if (isResizing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .onGloballyPositioned { coords ->
                        barPosHolder.coords = coords
                        barPosHolder.rootPos = coords.positionInRoot()
                    }
                    .pointerInput(widgetItem.id) {
                        var lastRootPos = Offset.Zero
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                val w = latestWidget
                                val startRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (barPosHolder.rootPos + localOffset)
                                lastRootPos = startRoot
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
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                latestDragDelta(rootDelta)
                            },
                            onDragEnd = { latestEndDrag() },
                            onDragCancel = { latestCancelDrag() }
                        )
                    }
            )
            WidgetResizeHandlesOverlay(
                itemId = widgetItem.id,
                currentRect = widgetItem.gridRect(),
                minColSpan = 1,
                minRowSpan = 1,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
            WidgetResizeFloatingDoneChip(
                spanLabel = spanLabel,
                onFinish = onFinishResize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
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
    val providerInfo = remember(folderWidget.appWidgetId) {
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
    val folderWidgetShape = RoundedCornerShape(16.dp)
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                    .clip(RoundedCornerShape(12.dp))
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
fun SmartHubAppWidgetCard(
    hubWidget: SmartHubWidget,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    cardCornerRadius: Dp,
    cardId: String = "",
    editingSlotToken: String? = null,
    onSetEditingSlotToken: (String?) -> Unit = {},
    defaultPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    onLongPressCard: () -> Unit,
    onAddWidgetToContainer: () -> Unit = {},
    onResizeSlotDeltaDp: (slotId: String, deltaDp: Int) -> Unit = { _, _ -> },
    onCycleSlotWidth: (slotId: String, nextWidthSpan: Int) -> Unit = { _, _ -> },
    onWidgetSettingsClick: (appWidgetId: Int) -> Unit = {},
    onToggleSlotRemovePadding: (slotId: String) -> Unit = {},
    onRebindSlotClick: (SmartHubWidgetSlot) -> Unit = {},
    onRemoveSlot: (slotId: String) -> Unit = {},
    stickyScrollPastTopPx: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    if (hubWidget.slots.isEmpty()) return

    var expanded by remember(hubWidget.id, hubWidget.autoCollapse, hubWidget.showHeader) {
        mutableStateOf(!(hubWidget.autoCollapse && hubWidget.showHeader))
    }

    val editingPrefix = "${hubWidget.id}:"
    val activeEditingSlotId = editingSlotToken?.takeIf { it.startsWith(editingPrefix) }?.removePrefix(editingPrefix)
    val activeEditingSlot = activeEditingSlotId?.let { sid -> hubWidget.slots.firstOrNull { it.id == sid } }
    val isAnySlotEditing = activeEditingSlot != null

    LaunchedEffect(isLauncherStarted, hubWidget.autoCollapse, hubWidget.showHeader) {
        if (!isLauncherStarted && hubWidget.autoCollapse && hubWidget.showHeader) {
            expanded = false
            if (isAnySlotEditing) onSetEditingSlotToken(null)
        }
    }

    DisposableEffect(cardId, hubWidget.id, hubWidget.autoCollapse, hubWidget.showHeader) {
        val regKey = "$cardId:hub_widget:${hubWidget.id}"
        if (cardId.isNotEmpty() && hubWidget.autoCollapse && hubWidget.showHeader) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { expanded },
                collapse = {
                    expanded = false
                    onSetEditingSlotToken(null)
                }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
    }

    val packedRows = remember(hubWidget.slots) {
        val rows = mutableListOf<List<SmartHubWidgetSlot>>()
        var currentRow = mutableListOf<SmartHubWidgetSlot>()
        var rowSpanSum = 0
        hubWidget.slots.forEach { slot ->
            val span = SmartHubWidgetSlotConfig.sanitizeWidthSpan(slot.widthSpan)
            if (currentRow.isNotEmpty() && rowSpanSum + span > SmartHubWidgetSlotConfig.ROW_UNITS) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                rowSpanSum = 0
            }
            currentRow.add(slot)
            rowSpanSum += span
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }
        rows
    }

    val containerPadDp = when (hubWidget.removePadding) {
        true -> 0
        false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
        null -> defaultPaddingDp
    }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
    val isContainerZeroPad = containerPadDp == 0
    val cardShape = RoundedCornerShape(cardCornerRadius)
    val hasCardFrame = hubWidget.showHeader || isAnySlotEditing || !isContainerZeroPad

    val useStickyWidgetHeader = hubWidget.showHeader && expanded && !isAnySlotEditing && stickyScrollPastTopPx != null
    val widgetCardSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = cardShape, enabled = hasCardFrame && !isAnySlotEditing)
        .then(
            when {
                isAnySlotEditing -> Modifier
                    .clip(cardShape)
                    .background(palette.cardSurfaceElevated)
                    .border(1.5.dp, palette.primary, cardShape)
                hasCardFrame && palette.isTransparentTheme -> Modifier
                    .frostedGlassSurface(
                        palette = palette,
                        shape = cardShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                hasCardFrame -> Modifier
                    .clip(cardShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, cardShape)
                else -> Modifier.clip(cardShape)
            }
        )

    val renderWidgetHeader: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { expanded = !expanded },
                        onLongClick = onLongPressCard
                    )
                    .padding(horizontal = if (isContainerZeroPad) 8.dp else 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widgets),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hubWidget.slots.size > 1) {
                            "${hubWidget.title} (${hubWidget.slots.size})"
                        } else {
                            hubWidget.title
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = if (expanded) "Collapse widget container" else "Expand widget container",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
    }

    val renderWidgetBody: @Composable () -> Unit = {
            if (hubWidget.showHeader && !isContainerZeroPad && !useStickyWidgetHeader) {
                Spacer(modifier = Modifier.height(6.dp))
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                packedRows.forEach { rowSlots ->
                    val rowSum = rowSlots.sumOf { SmartHubWidgetSlotConfig.sanitizeWidthSpan(it.widthSpan) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowSlots.forEach { slot ->
                            val spanWeight = SmartHubWidgetSlotConfig.sanitizeWidthSpan(slot.widthSpan).toFloat()
                            val slotProvider = remember(slot.appWidgetId) {
                                if (slot.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                                    null
                                } else {
                                    appWidgetManager.getAppWidgetInfo(slot.appWidgetId)
                                }
                            }
                            val slotPadDp = when (slot.removePadding ?: hubWidget.removePadding) {
                                true -> 0
                                false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                                null -> defaultPaddingDp
                            }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
                            val isThisSlotEditing = activeEditingSlotId == slot.id
                            val slotToken = "${hubWidget.id}:${slot.id}"

                            Box(
                                modifier = Modifier
                                    .weight(spanWeight)
                                    .then(
                                        if (isThisSlotEditing) {
                                            Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(1.5.dp, palette.primary, RoundedCornerShape(12.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                if (slotProvider == null) {
                                    val canRestore = !slot.providerComponent.isNullOrBlank()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(76.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (canRestore) palette.pillBackground else Color.Transparent)
                                            .combinedClickable(
                                                onClick = { if (canRestore) onRebindSlotClick(slot) },
                                                onLongClick = onLongPressCard
                                            )
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (canRestore) "Restore '${slot.label}'" else "Unavailable",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (canRestore) palette.primary else palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            IconButton(
                                                onClick = { onRemoveSlot(slot.id) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_delete),
                                                    contentDescription = "Remove",
                                                    tint = palette.danger,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(slot.heightDp.dp)
                                            .padding(if (slotPadDp == 0) 0.dp else slotPadDp.dp)
                                    ) {
                                        AppWidgetHostContent(
                                            appWidgetId = slot.appWidgetId,
                                            providerInfo = slotProvider,
                                            appWidgetHost = appWidgetHost,
                                            widthDp = maxWidth.value.coerceAtLeast(60f),
                                            heightDp = slot.heightDp.toFloat().coerceAtLeast(60f),
                                            isDark = palette.isDark,
                                            onLongPress = {
                                                expanded = true
                                                onSetEditingSlotToken(if (isThisSlotEditing) null else slotToken)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        val leftover = SmartHubWidgetSlotConfig.ROW_UNITS - rowSum
                        if (leftover > 0) {
                            Spacer(modifier = Modifier.weight(leftover.toFloat()))
                        }
                    }
                }
            }
    }

    if (useStickyWidgetHeader) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = stickyScrollPastTopPx!!,
            cornerRadius = cardCornerRadius,
            surfaceModifier = widgetCardSurfaceMod,
            horizontalPadding = if (isContainerZeroPad) 0.dp else 8.dp,
            verticalPadding = 6.dp,
            headerGap = if (isContainerZeroPad) 0.dp else 6.dp,
            topBorderColor = palette.borderSubtle,
            header = renderWidgetHeader,
            body = { renderWidgetBody() },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(widgetCardSurfaceMod)
                .then(
                    when {
                        isAnySlotEditing -> Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        hasCardFrame -> Modifier.padding(
                            horizontal = if (isContainerZeroPad) 0.dp else 8.dp,
                            vertical = if (isContainerZeroPad && !hubWidget.showHeader) 0.dp else 6.dp
                        )
                        else -> Modifier
                    }
                )
        ) {
            if (hubWidget.showHeader) {
                renderWidgetHeader()
            }
        if (activeEditingSlot != null) {
            val editSlotProvider = remember(activeEditingSlot.appWidgetId) {
                if (activeEditingSlot.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                else appWidgetManager.getAppWidgetInfo(activeEditingSlot.appWidgetId)
            }
            val slotPadDp = when (activeEditingSlot.removePadding ?: hubWidget.removePadding) {
                true -> 0
                false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                null -> defaultPaddingDp
            }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
            val isSlotZeroPad = slotPadDp == 0
            val widthLabel = SmartHubWidgetSlotConfig.formatWidthLabel(activeEditingSlot.widthSpan)

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${activeEditingSlot.label} • ${activeEditingSlot.heightDp}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubGridNudgePill(
                        label = "W:$widthLabel",
                        highlighted = activeEditingSlot.widthSpan < SmartHubWidgetSlotConfig.ROW_UNITS,
                        onClick = {
                            onCycleSlotWidth(
                                activeEditingSlot.id,
                                SmartHubWidgetSlotConfig.nextWidthSpan(activeEditingSlot.widthSpan)
                            )
                        }
                    )
                    SubGridNudgePill(
                        label = if (isSlotZeroPad) "0dp" else "${slotPadDp}dp",
                        highlighted = isSlotZeroPad,
                        onClick = { onToggleSlotRemovePadding(activeEditingSlot.id) }
                    )
                    SubGridNudgePill(
                        label = "+ Add",
                        highlighted = false,
                        onClick = {
                            onSetEditingSlotToken(null)
                            onAddWidgetToContainer()
                        }
                    )
                    IconButton(
                        onClick = { onResizeSlotDeltaDp(activeEditingSlot.id, -32) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Shorter",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onResizeSlotDeltaDp(activeEditingSlot.id, +32) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Taller",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (editSlotProvider?.configure != null) {
                        IconButton(
                            onClick = { onWidgetSettingsClick(activeEditingSlot.appWidgetId) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = "Widget settings",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onSetEditingSlotToken(null)
                            onRemoveSlot(activeEditingSlot.id)
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove widget",
                            tint = palette.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSetEditingSlotToken(null) },
                        modifier = Modifier.size(28.dp)
                    ) {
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

            if (expanded || !hubWidget.showHeader) {
                renderWidgetBody()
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
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(8.dp))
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactCorners = maxWidth < 96.dp || maxHeight < 96.dp
        val showHorizontalEdges = maxWidth >= 78.dp
        val showVerticalEdges = maxHeight >= 78.dp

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
            onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.TOP_LEFT else null },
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
            onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.TOP_RIGHT else null },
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
            onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.BOTTOM_LEFT else null },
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
            onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.BOTTOM_RIGHT else null },
            onResizeRect = onResizeRect,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        // Top & Bottom Edge Handles
        if (showHorizontalEdges) {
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
                onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.TOP else null },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.TopCenter)
            )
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
                onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.BOTTOM else null },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Left & Right Edge Handles
        if (showVerticalEdges) {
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
                onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.LEFT else null },
                onResizeRect = onResizeRect,
                modifier = Modifier.align(Alignment.CenterStart)
            )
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
                onActiveChange = { active -> activeHandle = if (active) WidgetResizeHandle.RIGHT else null },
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

    val touchModifier = when {
        handle.isCorner -> Modifier.size(if (compact) 24.dp else 28.dp)
        handle.isHorizontalEdge -> Modifier.width(if (compact) 38.dp else 48.dp).height(20.dp)
        else -> Modifier.width(20.dp).height(if (compact) 38.dp else 48.dp)
    }

    val palette = LocalLauncherPalette.current
    val fillColor = if (isActive) palette.secondary else palette.primary
    val borderColor = palette.onPrimary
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
                            newLeft = (startLeft + stepsX).coerceIn(0, startRight - latestMinCol)
                        }
                        if (handle.affectsRight) {
                            newRight = (startRight + stepsX).coerceIn(startLeft + latestMinCol, latestMaxCols)
                        }
                        if (handle.affectsTop) {
                            newTop = (startTop + stepsY).coerceIn(0, startBottom - latestMinRow)
                        }
                        if (handle.affectsBottom) {
                            newBottom = (startBottom + stepsY).coerceIn(startTop + latestMinRow, latestMaxRows)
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
                        .clip(RoundedCornerShape(999.dp))
                        .background(fillColor)
                        .border(borderWidth, borderColor, RoundedCornerShape(999.dp))
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .width(if (isActive) 9.dp else 7.dp)
                        .height(if (isActive) 38.dp else if (compact) 26.dp else 34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(fillColor)
                        .border(borderWidth, borderColor, RoundedCornerShape(999.dp))
                )
            }
        }
    }
}



private fun enableWidgetNestedScroll(view: View) {
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            enableWidgetNestedScroll(view.getChildAt(i))
        }
    }
    if (view is AbsListView || view is ScrollView) {
        view.isNestedScrollingEnabled = true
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
internal fun WidgetResizeFloatingDoneChip(
    spanLabel: String,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(999.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.dialogSurface,
        shadowElevation = 6.dp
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
