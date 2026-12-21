package com.anu.launcher.ui.components

import androidx.activity.compose.BackHandler
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.anu.launcher.R
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.model.SmartHubWidgetSlot
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlin.math.roundToInt
import com.anu.launcher.model.HomeGridConfig
import androidx.compose.ui.layout.positionInRoot

private class CanvasItemBoundsHolder {
    var bounds: Rect? = null
    var coords: LayoutCoordinates? = null
    var dragCoords: LayoutCoordinates? = null
}

private data class CanvasDragState(
    val isWidget: Boolean,
    val itemId: String,
    val startRect: GridRect,
    val dragOffsetPx: Offset,
    val previewRect: GridRect,
    val isValid: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubCanvasCard(
    hubWidget: SmartHubWidget,
    bridge: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    cardCornerRadius: Dp,
    cardId: String = "",
    editingSlotToken: String? = null,
    onSetEditingSlotToken: (String?) -> Unit = {},
    defaultPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    onLongPressCard: () -> Unit,
    onAddWidgetToContainer: () -> Unit = {},
    onAddIconsToCanvas: () -> Unit = {},
    onMoveOrResizeCanvasWidget: (slotId: String, newRect: GridRect) -> Boolean = { _, _ -> false },
    onMoveCanvasIcon: (iconId: String, targetCol: Int, targetRow: Int) -> Boolean = { _, _, _ -> false },
    onDeleteCanvasIcon: (iconId: String) -> Unit = {},
    onUpdateCanvasGridSize: (gridColumns: Int?, gridRows: Int?) -> Boolean = { _, _ -> false },
    onSetDynamicHeight: (Boolean) -> Unit = {},
    onLongPressIcon: (iconId: String, tile: SmartHubTileItem, anchorRect: Rect?) -> Unit = { _, _, _ -> },
    onLongPressWidget: (slotId: String, anchorRect: Rect?) -> Unit = { _, _ -> },
    onWidgetSettingsClick: (appWidgetId: Int) -> Unit = {},
    onToggleSlotRemovePadding: (slotId: String) -> Unit = {},
    onRebindSlotClick: (SmartHubWidgetSlot) -> Unit = {},
    onRemoveSlot: (slotId: String) -> Unit = {},
    stickyScrollPastTopPx: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    val settings = bridge.launcherState.settings
    val isEditLocked = settings.lockLayoutEditing

    var expanded by remember(hubWidget.id, hubWidget.autoCollapse, hubWidget.showHeader) {
        mutableStateOf(!(hubWidget.autoCollapse && hubWidget.showHeader))
    }

    val canvasEditPrefix = "${hubWidget.id}:"
    val isCanvasEditing = !isEditLocked && editingSlotToken != null &&
        (editingSlotToken == "canvas:${hubWidget.id}" || editingSlotToken.startsWith(canvasEditPrefix))

    val selectedWidgetId = editingSlotToken
        ?.takeIf { it.startsWith("${hubWidget.id}:slot:") }
        ?.removePrefix("${hubWidget.id}:slot:")

    val selectedIconId = editingSlotToken
        ?.takeIf { it.startsWith("${hubWidget.id}:icon:") }
        ?.removePrefix("${hubWidget.id}:icon:")

    val selectedWidget = selectedWidgetId?.let { sid -> hubWidget.slots.firstOrNull { it.id == sid } }
    val selectedIcon = selectedIconId?.let { iid -> hubWidget.canvasIcons.firstOrNull { it.id == iid } }

    var activeDrag by remember(hubWidget.id, isCanvasEditing) { mutableStateOf<CanvasDragState?>(null) }

    BackHandler(enabled = isCanvasEditing) {
        activeDrag = null
        onSetEditingSlotToken(null)
    }

    LaunchedEffect(isLauncherStarted, hubWidget.autoCollapse, hubWidget.showHeader) {
        if (!isLauncherStarted && hubWidget.autoCollapse && hubWidget.showHeader) {
            expanded = false
            if (isCanvasEditing) onSetEditingSlotToken(null)
        }
    }

    DisposableEffect(cardId, hubWidget.id, hubWidget.autoCollapse, hubWidget.showHeader) {
        val regKey = "$cardId:widget:${hubWidget.id}"
        if (cardId.isNotEmpty() && hubWidget.autoCollapse && hubWidget.showHeader) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { expanded },
                collapse = {
                    expanded = false
                    if (isCanvasEditing) onSetEditingSlotToken(null)
                }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
    }

    val containerPadDp = when (hubWidget.removePadding) {
        true -> 0
        false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
        null -> defaultPaddingDp
    }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
    val isContainerZeroPad = containerPadDp == 0
    val cardShape = RoundedCornerShape(cardCornerRadius)
    val hasCardFrame = hubWidget.showHeader || isCanvasEditing || !isContainerZeroPad
    val totalItemCount = hubWidget.slots.size + hubWidget.canvasIcons.size

    val canUseStickyWrapper = hubWidget.showHeader && stickyScrollPastTopPx != null
    val cardSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = cardShape, enabled = hasCardFrame && !isCanvasEditing)
        .then(
            when {
                isCanvasEditing -> Modifier
                    .clip(cardShape)
                    .background(palette.cardSurfaceSubtle)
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

    val renderHeader: @Composable () -> Unit = {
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
                    painter = painterResource(R.drawable.ic_apps),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (totalItemCount > 0) "${hubWidget.title} ($totalItemCount)" else hubWidget.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isEditLocked) {
                    IconButton(
                        onClick = {
                            if (isCanvasEditing) {
                                onSetEditingSlotToken(null)
                            } else {
                                expanded = true
                                onSetEditingSlotToken("canvas:${hubWidget.id}")
                            }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            painter = painterResource(if (isCanvasEditing) R.drawable.ic_check else R.drawable.ic_edit),
                            contentDescription = if (isCanvasEditing) "Done editing canvas" else "Edit canvas",
                            tint = if (isCanvasEditing) palette.primary else palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Icon(
                    painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = if (expanded) "Collapse canvas" else "Expand canvas",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    val renderEditToolbar: @Composable () -> Unit = {
        val gridCols = hubWidget.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
        val gridRows = hubWidget.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isContainerZeroPad) 6.dp else 0.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SubGridNudgePill(label = "+ Widget", highlighted = true, onClick = onAddWidgetToContainer)
                SubGridNudgePill(label = "+ Icons", highlighted = true, onClick = onAddIconsToCanvas)
                SubGridNudgePill(
                    label = "Auto H",
                    highlighted = hubWidget.dynamicCanvasHeight,
                    onClick = { onSetDynamicHeight(!hubWidget.dynamicCanvasHeight) }
                )
                SubGridNudgePill(
                    label = "C-",
                    highlighted = false,
                    onClick = { onUpdateCanvasGridSize(gridCols - 1, null) }
                )
                Text(
                    text = if (hubWidget.dynamicCanvasHeight) "${gridCols}c" else "${gridCols}×${gridRows}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                SubGridNudgePill(
                    label = "C+",
                    highlighted = false,
                    onClick = { onUpdateCanvasGridSize(gridCols + 1, null) }
                )
                if (!hubWidget.dynamicCanvasHeight) {
                    SubGridNudgePill(
                        label = "R-",
                        highlighted = false,
                        onClick = { onUpdateCanvasGridSize(null, gridRows - 1) }
                    )
                    SubGridNudgePill(
                        label = "R+",
                        highlighted = false,
                        onClick = { onUpdateCanvasGridSize(null, gridRows + 1) }
                    )
                }
                SubGridNudgePill(
                    label = "Done",
                    highlighted = true,
                    onClick = { onSetEditingSlotToken(null) }
                )
            }

            val packageRefreshEpoch = LocalAppPackageRefreshEpoch.current
            if (selectedWidget != null) {
                val editSlotProvider = remember(selectedWidget.appWidgetId, packageRefreshEpoch) {
                    if (selectedWidget.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                    else appWidgetManager.getAppWidgetInfo(selectedWidget.appWidgetId)
                }
                val slotPadDp = when (selectedWidget.removePadding ?: hubWidget.removePadding) {
                    true -> 0
                    false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                    null -> defaultPaddingDp
                }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
                val isSlotZeroPad = slotPadDp == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardSurfaceElevated.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${selectedWidget.label} • ${HomeGridConfig.formatSubSpan(selectedWidget.colSpan)}×${HomeGridConfig.formatSubSpan(selectedWidget.rowSpan)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SubGridNudgePill(
                            label = if (isSlotZeroPad) "0dp" else "${slotPadDp}dp",
                            highlighted = isSlotZeroPad,
                            onClick = { onToggleSlotRemovePadding(selectedWidget.id) }
                        )
                        if (editSlotProvider?.configure != null) {
                            IconButton(
                                onClick = { onWidgetSettingsClick(selectedWidget.appWidgetId) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Widget settings",
                                    tint = palette.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        ConfirmableDangerIconButton(
                            contentDescription = "Remove widget",
                            iconSize = 15.dp,
                            buttonSize = 26.dp,
                            onConfirm = {
                                onSetEditingSlotToken("canvas:${hubWidget.id}")
                                onRemoveSlot(selectedWidget.id)
                            }
                        )
                    }
                }
            } else if (selectedIcon != null) {
                val resolvedLabel = resolveSmartHubTileForToken(selectedIcon.token, bridge)?.label ?: "Icon"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardSurfaceElevated.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$resolvedLabel (drag to move)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ConfirmableDangerIconButton(
                        contentDescription = "Remove icon",
                        iconSize = 15.dp,
                        buttonSize = 26.dp,
                        onConfirm = {
                            onSetEditingSlotToken("canvas:${hubWidget.id}")
                            onDeleteCanvasIcon(selectedIcon.id)
                        }
                    )
                }
            } else {
                Text(
                    text = "Drag any widget or icon to move • Tap a widget to resize edges/corners",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textHint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    val renderCanvasBody: @Composable () -> Unit = {
        val gridCols = hubWidget.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
        val gridRows = hubWidget.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
        val subCols = gridCols * SmartHubCanvasConfig.SUBGRID_SCALE
        val occupiedSubRows = remember(hubWidget.slots, hubWidget.canvasIcons) {
            hubWidget.occupiedSubRows
        }
        val subRows = if (!hubWidget.dynamicCanvasHeight) {
            gridRows * SmartHubCanvasConfig.SUBGRID_SCALE
        } else if (isCanvasEditing) {
            (occupiedSubRows + SmartHubCanvasConfig.SUBGRID_SCALE * 2).coerceIn(
                SmartHubCanvasConfig.MIN_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE,
                SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
            )
        } else {
            occupiedSubRows.coerceAtLeast(SmartHubCanvasConfig.SUBGRID_SCALE)
        }
        val snapStep = if (settings.subGridPositioning) 1 else SmartHubCanvasConfig.SUBGRID_SCALE
        val onWallpaper = !hasCardFrame && (palette.isTransparentTheme || palette.cardSurface.alpha < 0.05f)
        val iconShape = settings.iconShape

        val latestHubWidget by rememberUpdatedState(hubWidget)
        val latestOnMoveOrResizeWidget by rememberUpdatedState(onMoveOrResizeCanvasWidget)
        val latestOnMoveIcon by rememberUpdatedState(onMoveCanvasIcon)

        if (hubWidget.slots.isEmpty() && hubWidget.canvasIcons.isEmpty() && !isCanvasEditing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (hubWidget.dynamicCanvasHeight) {
                        "Free-Grid Canvas (${gridCols} cols • Auto height)"
                    } else {
                        "Free-Grid Canvas (${gridCols}×${gridRows})"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Mix widgets & icons freely, drag to move, and resize with corner handles",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                if (!isEditLocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubGridNudgePill(label = "+ Add Widget", highlighted = true, onClick = onAddWidgetToContainer)
                        SubGridNudgePill(label = "+ Add Icons", highlighted = true, onClick = onAddIconsToCanvas)
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val subCellWidthDp = maxWidth / subCols
                val autoCellHeightDp = ((maxWidth / gridCols) * 1.05f).coerceIn(56.dp, 108.dp)
                val subCellHeightDp = autoCellHeightDp / SmartHubCanvasConfig.SUBGRID_SCALE
                val totalCanvasHeightDp = subCellHeightDp * subRows
                val subCellWidthPx = with(density) { subCellWidthDp.toPx() }.coerceAtLeast(12f)
                val subCellHeightPx = with(density) { subCellHeightDp.toPx() }.coerceAtLeast(12f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalCanvasHeightDp)
                        .pointerInput(hubWidget.id, isCanvasEditing) {
                            if (isCanvasEditing) {
                                detectTapGestures(
                                    onTap = { onSetEditingSlotToken("canvas:${hubWidget.id}") }
                                )
                            } else {
                                detectTapGestures(
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressCard()
                                    }
                                )
                            }
                        }
                        .drawBehind {
                            if (isCanvasEditing) {
                                val subW = size.width / subCols.toFloat()
                                val subH = size.height / subRows.toFloat()
                                val majorColor = palette.borderSubtle.copy(alpha = 0.45f)
                                val minorColor = palette.borderSubtle.copy(alpha = 0.18f)
                                for (c in 1 until subCols) {
                                    val x = c * subW
                                    val isMajor = c % SmartHubCanvasConfig.SUBGRID_SCALE == 0
                                    drawLine(
                                        color = if (isMajor) majorColor else minorColor,
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = if (isMajor) 1.dp.toPx() else 0.5.dp.toPx()
                                    )
                                }
                                for (r in 1 until subRows) {
                                    val y = r * subH
                                    val isMajor = r % SmartHubCanvasConfig.SUBGRID_SCALE == 0
                                    drawLine(
                                        color = if (isMajor) majorColor else minorColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = if (isMajor) 1.dp.toPx() else 0.5.dp.toPx()
                                    )
                                }
                                activeDrag?.let { drag ->
                                    val rect = drag.previewRect
                                    val fill = (if (drag.isValid) palette.primary else palette.danger).copy(alpha = 0.22f)
                                    val stroke = (if (drag.isValid) palette.primary else palette.danger).copy(alpha = 0.85f)
                                    val topLeft = Offset(rect.col * subW + 2f, rect.row * subH + 2f)
                                    val boxSize = Size(
                                        (rect.colSpan * subW - 4f).coerceAtLeast(4f),
                                        (rect.rowSpan * subH - 4f).coerceAtLeast(4f)
                                    )
                                    drawRoundRect(
                                        color = fill,
                                        topLeft = topLeft,
                                        size = boxSize,
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = stroke,
                                        topLeft = topLeft,
                                        size = boxSize,
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }
                        }
                ) {

                // Render hosted widgets
                hubWidget.slots.forEach { slot ->
                    androidx.compose.runtime.key("canvas_slot_${slot.id}") {
                        val slotRefreshEpoch = LocalAppPackageRefreshEpoch.current
                        val slotProvider = remember(slot.appWidgetId, slotRefreshEpoch) {
                            if (slot.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                            else appWidgetManager.getAppWidgetInfo(slot.appWidgetId)
                        }
                        val slotPadDp = when (slot.removePadding ?: hubWidget.removePadding) {
                            true -> 0
                            false -> defaultPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                            null -> defaultPaddingDp
                        }.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
                        val isThisSelected = isCanvasEditing && selectedWidgetId == slot.id
                        val dragNow = activeDrag
                        val isThisDragging = dragNow?.isWidget == true && dragNow.itemId == slot.id
                        val dragShift = if (isThisDragging && dragNow != null) dragNow.dragOffsetPx else Offset.Zero
                        val xPx = (slot.col * subCellWidthPx).roundToInt()
                        val yPx = (slot.row * subCellHeightPx).roundToInt()
                        val wDp = subCellWidthDp * slot.colSpan
                        val hDp = subCellHeightDp * slot.rowSpan
                        val slotPosHolder = remember(slot.id) { CanvasItemBoundsHolder() }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(xPx, yPx) }
                                .width(wDp)
                                .height(hDp)
                                .onGloballyPositioned { coords ->
                                    slotPosHolder.coords = coords
                                    slotPosHolder.bounds = coords.boundsInRoot()
                                }
                                .zIndex(when {
                                    isThisDragging -> 6f
                                    isThisSelected -> 4f
                                    else -> 1f
                                })
                                .graphicsLayer {
                                    translationX = dragShift.x
                                    translationY = dragShift.y
                                    if (isThisDragging) {
                                        alpha = 0.88f
                                        scaleX = 1.015f
                                        scaleY = 1.015f
                                    }
                                }
                                .then(
                                    when {
                                        isThisSelected -> Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.5.dp, palette.primary, RoundedCornerShape(12.dp))
                                        isCanvasEditing -> Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(0.75.dp, palette.borderStrong.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                        else -> Modifier
                                    }
                                )
                        ) {
                            if (slotProvider == null) {
                                val canRestore = !slot.providerComponent.isNullOrBlank()
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (slotPadDp == 0) 2.dp else slotPadDp.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.pillBackground)
                                        .combinedClickable(
                                            onClick = {
                                                if (isCanvasEditing) {
                                                    onSetEditingSlotToken("${hubWidget.id}:slot:${slot.id}")
                                                } else if (canRestore) {
                                                    onRebindSlotClick(slot)
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                if (isCanvasEditing) {
                                                    onSetEditingSlotToken("${hubWidget.id}:slot:${slot.id}")
                                                } else {
                                                    onLongPressWidget(slot.id, slotPosHolder.bounds)
                                                }
                                            }
                                        )
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (canRestore) "Restore '${slot.label}'" else "Unavailable",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (canRestore) palette.primary else palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (slotPadDp == 0) 0.dp else slotPadDp.dp)
                                ) {
                                    val contentW = (wDp.value - slotPadDp * 2f).coerceAtLeast(48f)
                                    val contentH = (hDp.value - slotPadDp * 2f).coerceAtLeast(48f)
                                    AppWidgetHostContent(
                                        appWidgetId = slot.appWidgetId,
                                        providerInfo = slotProvider,
                                        appWidgetHost = appWidgetHost,
                                        widthDp = contentW,
                                        heightDp = contentH,
                                        isDark = palette.isDark,
                                        suppressLongPress = { isCanvasEditing },
                                        onLongPress = {
                                            onLongPressWidget(slot.id, slotPosHolder.bounds)
                                        }
                                    )
                                }
                            }

                            // Interactive drag/select shield in edit mode
                            if (isCanvasEditing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onGloballyPositioned { slotPosHolder.dragCoords = it }
                                        .pointerInput(slot.id, subCols, subRows, subCellWidthPx, subCellHeightPx, snapStep) {
                                            detectTapGestures(
                                                onTap = {
                                                    onSetEditingSlotToken("${hubWidget.id}:slot:${slot.id}")
                                                }
                                            )
                                        }
                                        .pointerInput(slot.id, subCols, subRows, subCellWidthPx, subCellHeightPx, snapStep) {
                                            var acc = Offset.Zero
                                            var startRoot = Offset.Zero
                                            var hasRootAnchor = false
                                            var startRect = GridRect(0, 0, 2, 2)
                                            detectDragGestures(
                                                onDragStart = { localOffset ->
                                                    val cur = latestHubWidget.slots.firstOrNull { it.id == slot.id }
                                                        ?: return@detectDragGestures
                                                    startRect = cur.gridRect()
                                                    acc = Offset.Zero
                                                    val coords = (slotPosHolder.dragCoords ?: slotPosHolder.coords)?.takeIf { it.isAttached }
                                                    if (coords != null) {
                                                        startRoot = coords.localToRoot(localOffset)
                                                        hasRootAnchor = true
                                                    } else {
                                                        hasRootAnchor = false
                                                    }
                                                    onSetEditingSlotToken("${hubWidget.id}:slot:${slot.id}")
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    activeDrag = CanvasDragState(
                                                        isWidget = true,
                                                        itemId = slot.id,
                                                        startRect = startRect,
                                                        dragOffsetPx = Offset.Zero,
                                                        previewRect = startRect,
                                                        isValid = true
                                                    )
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val coords = (slotPosHolder.dragCoords ?: slotPosHolder.coords)?.takeIf { it.isAttached }
                                                    acc = if (hasRootAnchor && coords != null) {
                                                        coords.localToRoot(change.position) - startRoot
                                                    } else {
                                                        acc + dragAmount
                                                    }
                                                    val rawCol = startRect.col + (acc.x / subCellWidthPx)
                                                    val rawRow = startRect.row + (acc.y / subCellHeightPx)
                                                    val snappedCol = ((rawCol / snapStep).roundToInt() * snapStep)
                                                        .coerceIn(0, (subCols - startRect.colSpan).coerceAtLeast(0))
                                                    val snappedRow = ((rawRow / snapStep).roundToInt() * snapStep)
                                                        .coerceIn(0, (subRows - startRect.rowSpan).coerceAtLeast(0))
                                                    val cand = GridRect(snappedCol, snappedRow, startRect.colSpan, startRect.rowSpan)
                                                    val hwNow = latestHubWidget
                                                    val blocked = hwNow.slots.any { it.id != slot.id && it.gridRect().overlaps(cand) } ||
                                                        hwNow.canvasIcons.any { it.gridRect().overlaps(cand) }
                                                    activeDrag = CanvasDragState(
                                                        isWidget = true,
                                                        itemId = slot.id,
                                                        startRect = startRect,
                                                        dragOffsetPx = acc,
                                                        previewRect = cand,
                                                        isValid = !blocked
                                                    )
                                                },
                                                onDragEnd = {
                                                    val finished = activeDrag
                                                    activeDrag = null
                                                    if (finished != null && finished.isValid && finished.previewRect != finished.startRect) {
                                                        latestOnMoveOrResizeWidget(slot.id, finished.previewRect)
                                                    }
                                                },
                                                onDragCancel = {
                                                    activeDrag = null
                                                }
                                            )
                                        }
                                )

                                if (isThisSelected && !isThisDragging) {
                                    WidgetResizeHandlesOverlay(
                                        itemId = "${hubWidget.id}_${slot.id}",
                                        currentRect = slot.gridRect(),
                                        minColSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN,
                                        minRowSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN,
                                        maxSubColumns = subCols,
                                        maxSubRows = subRows,
                                        subCellWidthPx = subCellWidthPx,
                                        subCellHeightPx = subCellHeightPx,
                                        onResizeRect = { nextRect ->
                                            latestOnMoveOrResizeWidget(slot.id, nextRect)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Render mixed icons (apps, shortcuts, contacts, folders)
                hubWidget.canvasIcons.forEach { iconItem ->
                    androidx.compose.runtime.key("canvas_icon_${iconItem.id}") {
                        val resolvedTile = resolveSmartHubTileForToken(iconItem.token, bridge)
                        if (resolvedTile != null) {
                            val isThisSelected = isCanvasEditing && selectedIconId == iconItem.id
                            val dragNow = activeDrag
                            val isThisDragging = dragNow?.isWidget == false && dragNow.itemId == iconItem.id
                            val dragShift = if (isThisDragging && dragNow != null) dragNow.dragOffsetPx else Offset.Zero
                            val xPx = (iconItem.col * subCellWidthPx).roundToInt()
                            val yPx = (iconItem.row * subCellHeightPx).roundToInt()
                            val wDp = subCellWidthDp * iconItem.colSpan
                            val hDp = subCellHeightDp * iconItem.rowSpan
                            val minSideDp = minOf(wDp, hDp)
                            val iconSizeDp = ((minSideDp - 24.dp).coerceIn(26.dp, 50.dp) * (settings.iconSizePercent / 100f))
                                .coerceIn(24.dp, (minSideDp - 18.dp).coerceAtLeast(24.dp))
                            val iconPosHolder = remember(iconItem.id) { CanvasItemBoundsHolder() }

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx, yPx) }
                                    .width(wDp)
                                    .height(hDp)
                                    .onGloballyPositioned { coords ->
                                        iconPosHolder.coords = coords
                                        iconPosHolder.bounds = coords.boundsInRoot()
                                    }
                                    .zIndex(when {
                                        isThisDragging -> 7f
                                        isThisSelected -> 5f
                                        else -> 2f
                                    })
                                    .graphicsLayer {
                                        translationX = dragShift.x
                                        translationY = dragShift.y
                                        if (isThisDragging) {
                                            alpha = 0.90f
                                            scaleX = 1.06f
                                            scaleY = 1.06f
                                        }
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (isCanvasEditing) {
                                            Modifier
                                                .background(
                                                    if (isThisSelected) palette.primaryContainer.copy(alpha = 0.35f)
                                                    else Color.Transparent
                                                )
                                                .border(
                                                    width = if (isThisSelected) 1.5.dp else 0.75.dp,
                                                    color = if (isThisSelected) palette.primary else palette.borderSubtle.copy(alpha = 0.65f),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (isCanvasEditing) {
                                            Modifier
                                                .onGloballyPositioned { iconPosHolder.dragCoords = it }
                                                .pointerInput(iconItem.id, subCols, subRows, subCellWidthPx, subCellHeightPx, snapStep) {
                                                    detectTapGestures(
                                                        onTap = {
                                                            onSetEditingSlotToken("${hubWidget.id}:icon:${iconItem.id}")
                                                        }
                                                    )
                                                }
                                                .pointerInput(iconItem.id, subCols, subRows, subCellWidthPx, subCellHeightPx, snapStep) {
                                                    var acc = Offset.Zero
                                                    var startRoot = Offset.Zero
                                                    var hasRootAnchor = false
                                                    var startRect = GridRect(0, 0, 2, 2)
                                                    detectDragGestures(
                                                        onDragStart = { localOffset ->
                                                            val cur = latestHubWidget.canvasIcons.firstOrNull { it.id == iconItem.id }
                                                                ?: return@detectDragGestures
                                                            startRect = cur.gridRect()
                                                            acc = Offset.Zero
                                                            val coords = (iconPosHolder.dragCoords ?: iconPosHolder.coords)?.takeIf { it.isAttached }
                                                            if (coords != null) {
                                                                startRoot = coords.localToRoot(localOffset)
                                                                hasRootAnchor = true
                                                            } else {
                                                                hasRootAnchor = false
                                                            }
                                                            onSetEditingSlotToken("${hubWidget.id}:icon:${iconItem.id}")
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            activeDrag = CanvasDragState(
                                                                isWidget = false,
                                                                itemId = iconItem.id,
                                                                startRect = startRect,
                                                                dragOffsetPx = Offset.Zero,
                                                                previewRect = startRect,
                                                                isValid = true
                                                            )
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            val coords = (iconPosHolder.dragCoords ?: iconPosHolder.coords)?.takeIf { it.isAttached }
                                                            acc = if (hasRootAnchor && coords != null) {
                                                                coords.localToRoot(change.position) - startRoot
                                                            } else {
                                                                acc + dragAmount
                                                            }
                                                            val rawCol = startRect.col + (acc.x / subCellWidthPx)
                                                            val rawRow = startRect.row + (acc.y / subCellHeightPx)
                                                            val snappedCol = ((rawCol / snapStep).roundToInt() * snapStep)
                                                                .coerceIn(0, (subCols - startRect.colSpan).coerceAtLeast(0))
                                                            val snappedRow = ((rawRow / snapStep).roundToInt() * snapStep)
                                                                .coerceIn(0, (subRows - startRect.rowSpan).coerceAtLeast(0))
                                                            val cand = GridRect(snappedCol, snappedRow, startRect.colSpan, startRect.rowSpan)
                                                            val hwNow = latestHubWidget
                                                            val hitWidget = hwNow.slots.any { it.gridRect().overlaps(cand) }
                                                            val hitIcons = hwNow.canvasIcons.filter { it.id != iconItem.id && it.gridRect().overlaps(cand) }
                                                            val (previewRect, valid) = when {
                                                                hitWidget || hitIcons.size > 1 -> cand to false
                                                                hitIcons.isEmpty() -> cand to true
                                                                else -> {
                                                                    val swapWith = hitIcons.first()
                                                                    val nextTarget = GridRect(swapWith.col, swapWith.row, startRect.colSpan, startRect.rowSpan)
                                                                    val swapDest = GridRect(startRect.col, startRect.row, swapWith.colSpan, swapWith.rowSpan)
                                                                    val swapValid = nextTarget.isWithinGrid(subCols, subRows) &&
                                                                        swapDest.isWithinGrid(subCols, subRows) &&
                                                                        !nextTarget.overlaps(swapDest) &&
                                                                        hwNow.slots.none { it.gridRect().overlaps(nextTarget) || it.gridRect().overlaps(swapDest) } &&
                                                                        hwNow.canvasIcons.none {
                                                                            it.id != iconItem.id && it.id != swapWith.id &&
                                                                                (it.gridRect().overlaps(nextTarget) || it.gridRect().overlaps(swapDest))
                                                                        }
                                                                    nextTarget to swapValid
                                                                }
                                                            }
                                                            activeDrag = CanvasDragState(
                                                                isWidget = false,
                                                                itemId = iconItem.id,
                                                                startRect = startRect,
                                                                dragOffsetPx = acc,
                                                                previewRect = previewRect,
                                                                isValid = valid
                                                            )
                                                        },
                                                        onDragEnd = {
                                                            val finished = activeDrag
                                                            activeDrag = null
                                                            if (finished != null && finished.isValid && finished.previewRect != finished.startRect) {
                                                                latestOnMoveIcon(iconItem.id, finished.previewRect.col, finished.previewRect.row)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            activeDrag = null
                                                        }
                                                    )
                                                }
                                        } else {
                                            val canvasDragBounds = remember(iconItem.id) { SmartHubBoundsHolder() }
                                            Modifier
                                                .onGloballyPositioned { coords ->
                                                    canvasDragBounds.coords = coords
                                                    canvasDragBounds.rootPosition = coords.positionInRoot()
                                                    canvasDragBounds.rect = coords.boundsInRoot()
                                                }
                                                .smartHubTileClickAndDrag(
                                                    tileKey = "canvas_${hubWidget.id}_${iconItem.id}",
                                                    tile = resolvedTile,
                                                    bridge = bridge,
                                                    boundsHolder = canvasDragBounds,
                                                    onClick = {
                                                        if (hubWidget.autoCollapse && hubWidget.showHeader) {
                                                            expanded = false
                                                        }
                                                        triggerSmartHubTileClick(resolvedTile, iconPosHolder.bounds, bridge)
                                                    },
                                                    onFallbackLongPress = {
                                                        onLongPressIcon(iconItem.id, resolvedTile, iconPosHolder.bounds)
                                                    },
                                                    overrideShortLongPress = {
                                                        onLongPressIcon(iconItem.id, resolvedTile, iconPosHolder.bounds)
                                                    }
                                                )
                                        }
                                    )
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    SmartHubTileIcon(
                                        tile = resolvedTile,
                                        size = iconSizeDp,
                                        bridge = bridge,
                                        iconShape = iconShape,
                                        showBadges = true
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    GridTileLabel(resolvedTile.label, onWallpaper = onWallpaper)
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (canUseStickyWrapper && stickyScrollPastTopPx != null) {
        val bodyVisible = expanded || isCanvasEditing
        StickyHeaderCard(
            stickyEnabled = expanded && !isCanvasEditing,
            scrollPastTopPx = stickyScrollPastTopPx,
            surfaceModifier = cardSurfaceMod,
            horizontalPadding = if (isCanvasEditing) 8.dp else if (isContainerZeroPad) 0.dp else 8.dp,
            verticalPadding = 6.dp,
            headerGap = when {
                !bodyVisible -> 0.dp
                isCanvasEditing -> 4.dp
                isContainerZeroPad -> 0.dp
                else -> 6.dp
            },
            topBorderColor = palette.borderSubtle,
            header = renderHeader,
            body = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isCanvasEditing) {
                        renderEditToolbar()
                    }
                    if (expanded) {
                        renderCanvasBody()
                    }
                }
            },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(cardSurfaceMod)
                .then(
                    when {
                        isCanvasEditing -> Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        hasCardFrame -> Modifier.padding(
                            horizontal = if (isContainerZeroPad) 0.dp else 8.dp,
                            vertical = if (isContainerZeroPad && !hubWidget.showHeader) 0.dp else 6.dp
                        )
                        else -> Modifier
                    }
                )
        ) {
            if (hubWidget.showHeader) {
                renderHeader()
            }
            if (isCanvasEditing) {
                renderEditToolbar()
            }
            if (expanded || !hubWidget.showHeader) {
                if (hubWidget.showHeader && !isContainerZeroPad && !isCanvasEditing) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                renderCanvasBody()
            }
        }
    }
}
