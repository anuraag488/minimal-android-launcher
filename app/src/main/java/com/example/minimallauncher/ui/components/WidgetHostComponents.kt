package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.ScrollView
import android.os.Build
import android.os.Bundle
import android.util.Log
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.minimallauncher.R
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import com.example.minimallauncher.widget.LauncherAppWidgetHostView
import com.example.minimallauncher.widget.WidgetColorResources
import kotlin.math.roundToInt
import android.appwidget.AppWidgetProviderInfo

@Composable
private fun AppWidgetHostContent(
    appWidgetId: Int,
    providerInfo: AppWidgetProviderInfo,
    appWidgetHost: LauncherAppWidgetHost,
    widthDp: Float,
    heightDp: Float,
    isDark: Boolean,
    isAmoled: Boolean,
    themeThirdPartyWidgets: Boolean,
    removePadding: Boolean,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val appliedState = remember(appWidgetId) { WidgetViewAppliedState() }
    val wInt = widthDp.roundToInt()
    val hInt = heightDp.roundToInt()

    val primaryArgb = palette.primary.toArgb()
    val secondaryArgb = palette.secondary.toArgb()
    val tertiaryArgb = palette.tertiary.toArgb()
    val surfaceArgb = palette.cardSurface.toArgb()
    val systemIsDark = WidgetColorResources.isSystemInDarkMode(context)

    val colorCacheKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && themeThirdPartyWidgets) {
        WidgetColorResources.buildCacheKey(
            primaryArgb = primaryArgb,
            secondaryArgb = secondaryArgb,
            tertiaryArgb = tertiaryArgb,
            surfaceArgb = surfaceArgb,
            isDark = isDark,
            isAmoled = isAmoled,
            systemIsDark = systemIsDark
        )
    } else {
        null
    }

    val colorResources = remember(colorCacheKey) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && colorCacheKey != null) {
            WidgetColorResources.buildColorResources(
                primaryArgb = primaryArgb,
                secondaryArgb = secondaryArgb,
                tertiaryArgb = tertiaryArgb,
                surfaceArgb = surfaceArgb,
                isDark = isDark,
                isAmoled = isAmoled,
                systemIsDark = systemIsDark
            )
        } else {
            null
        }
    }

    key(appWidgetId) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                appWidgetHost.createView(
                    ctx,
                    appWidgetId,
                    providerInfo
                ).apply {
                    enableWidgetNestedScroll(this)
                    if (this is LauncherAppWidgetHostView) {
                        onWidgetLongPress = { latestOnLongPress() }
                    }
                    appliedState.resetFor(this)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        setOnLightBackground(!isDark)
                        appliedState.lastIsDark = isDark
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && colorResources != null && colorCacheKey != null) {
                        runCatching {
                            setColorResources(colorResources)
                            Log.d("WidgetTheme", "factory setColorResources(${colorResources.size()}) ok for widget $appWidgetId (${providerInfo.provider.shortClassName})")
                        }.onFailure { err ->
                            Log.w("WidgetTheme", "factory setColorResources failed for widget $appWidgetId", err)
                        }
                        appliedState.lastColorKey = colorCacheKey
                        appliedState.hasCustomColorResources = true
                    }
                }
            },
            update = { hostView ->
                if (appliedState.lastView !== hostView) {
                    enableWidgetNestedScroll(hostView)
                    if (hostView is LauncherAppWidgetHostView) {
                        hostView.onWidgetLongPress = { latestOnLongPress() }
                    }
                    appliedState.resetFor(hostView)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && appliedState.lastIsDark != isDark) {
                    hostView.setOnLightBackground(!isDark)
                    appliedState.lastIsDark = isDark
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (colorResources != null && colorCacheKey != null) {
                        if (appliedState.lastColorKey != colorCacheKey) {
                            runCatching {
                                hostView.setColorResources(colorResources)
                                Log.d("WidgetTheme", "update setColorResources(${colorResources.size()}) ok for widget $appWidgetId (${providerInfo.provider.shortClassName})")
                            }.onFailure { err ->
                                Log.w("WidgetTheme", "update setColorResources failed for widget $appWidgetId", err)
                            }
                            appliedState.lastColorKey = colorCacheKey
                            appliedState.hasCustomColorResources = true
                        }
                    } else if (appliedState.hasCustomColorResources) {
                        runCatching {
                            hostView.resetColorResources()
                            Log.d("WidgetTheme", "resetColorResources ok for widget $appWidgetId")
                        }.onFailure { err ->
                            Log.w("WidgetTheme", "resetColorResources failed for widget $appWidgetId", err)
                        }
                        appliedState.lastColorKey = null
                        appliedState.hasCustomColorResources = false
                    }
                }
                if (appliedState.lastWidthInt != wInt || appliedState.lastHeightInt != hInt) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        hostView.updateAppWidgetSize(
                            Bundle(),
                            arrayListOf(SizeF(widthDp, heightDp))
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        hostView.updateAppWidgetSize(null, wInt, hInt, wInt, hInt)
                    }
                    appliedState.lastWidthInt = wInt
                    appliedState.lastHeightInt = hInt
                }
                if (appliedState.lastRemovePadding != removePadding) {
                    if (removePadding) {
                        hostView.setPadding(0, 0, 0, 0)
                    } else {
                        val defaultPad = AppWidgetHostView.getDefaultPaddingForWidget(
                            hostView.context,
                            providerInfo.provider,
                            null
                        )
                        hostView.setPadding(
                            defaultPad.left,
                            defaultPad.top,
                            defaultPad.right,
                            defaultPad.bottom
                        )
                    }
                    appliedState.lastRemovePadding = removePadding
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
    removePadding: Boolean,
    themeThirdPartyWidgets: Boolean = true,
    isAmoled: Boolean = false,
    hasFolders: Boolean,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onLongPressWidget: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newSubColSpan: Int, newSubRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onWidgetSettingsClick: () -> Unit,
    onToggleRemovePadding: () -> Unit,
    onMoveToFolderClick: () -> Unit,
    onRebindWidgetClick: () -> Unit,
    onRemove: () -> Unit,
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
    val hasWidgetSettings = providerInfo?.configure != null
    val spanLabel = "${HomeGridConfig.formatSubSpan(widgetItem.colSpan)}×${HomeGridConfig.formatSubSpan(widgetItem.rowSpan)}"
    val barPosHolder = remember(widgetItem.id) { WidgetBarOffsetHolder() }
    val latestWidget by rememberUpdatedState(widgetItem)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartWidgetDrag)
    val latestDragDelta by rememberUpdatedState(onWidgetDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndWidgetDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelWidgetDrag)

    val cardShape = RoundedCornerShape(18.dp)
    val outerPad = when {
        isResizing -> 9.dp
        removePadding -> 0.dp
        else -> 4.dp
    }
    val cardBg = when {
        isResizing -> palette.cardSurface
        removePadding -> Color.Transparent
        else -> palette.widgetIdleSurface
    }
    val cardBorderWidth = when {
        isResizing -> 2.dp
        removePadding -> 0.dp
        else -> 0.5.dp
    }
    val cardBorderColor = if (isResizing) palette.primary else palette.widgetIdleBorder

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .then(
                    if (isResizing || !removePadding) {
                        Modifier
                            .clip(cardShape)
                            .background(cardBg)
                            .then(
                                if (cardBorderWidth > 0.dp) {
                                    Modifier.border(cardBorderWidth, cardBorderColor, cardShape)
                                } else {
                                    Modifier
                                }
                            )
                    } else {
                        Modifier
                    }
                )
                .padding(
                    start = if (isResizing) 8.dp else if (removePadding) 0.dp else 4.dp,
                    end = if (isResizing) 8.dp else if (removePadding) 0.dp else 4.dp,
                    top = if (isResizing) 10.dp else if (removePadding) 0.dp else 4.dp,
                    bottom = if (isResizing) 8.dp else if (removePadding) 0.dp else 4.dp
                )
        ) {
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            barPosHolder.rootPos = coords.positionInRoot()
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceElevated)
                        .pointerInput(widgetItem.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val w = latestWidget
                                    latestStartDrag(
                                        DragPayload.HomeWidget(
                                            itemId = w.id,
                                            appWidgetId = w.appWidgetId,
                                            colSpan = w.colSpan,
                                            rowSpan = w.rowSpan,
                                            sourcePageIndex = latestPage
                                        ),
                                        barPosHolder.rootPos + localOffset
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestDragDelta(dragAmount)
                                },
                                onDragEnd = { latestEndDrag() },
                                onDragCancel = { latestCancelDrag() }
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move widget",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = spanLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(widgetItem.colSpan - 1, widgetItem.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(widgetItem.colSpan + 1, widgetItem.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(widgetItem.colSpan, widgetItem.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(widgetItem.colSpan, widgetItem.rowSpan + 1) }
                        SubGridNudgePill(
                            label = if (removePadding) "0dp" else "Pad",
                            highlighted = removePadding,
                            onClick = onToggleRemovePadding
                        )
                        if (hasWidgetSettings) {
                            IconButton(
                                onClick = onWidgetSettingsClick,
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
                        if (hasFolders) {
                            IconButton(
                                onClick = onMoveToFolderClick,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_drive_file_move),
                                    contentDescription = "Move to folder",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove widget",
                                tint = palette.danger,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = onFinishResize,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = palette.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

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
                        isAmoled = isAmoled,
                        themeThirdPartyWidgets = themeThirdPartyWidgets,
                        removePadding = removePadding,
                        onLongPress = onLongPressWidget
                    )
                }
            }
        }

        // 8-direction resize handles (all 4 corners + all 4 edges) straddling the active frame
        if (isResizing) {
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
    removePadding: Boolean,
    themeThirdPartyWidgets: Boolean = true,
    isAmoled: Boolean = false,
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

    val folderWidgetShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isEditing || !removePadding) {
                    Modifier
                        .clip(folderWidgetShape)
                        .background(if (isEditing) palette.cardSurfaceElevated else palette.cardSurfaceSubtle)
                        .border(
                            width = if (isEditing) 1.5.dp else 0.5.dp,
                            color = if (isEditing) palette.primary else palette.borderSubtle,
                            shape = folderWidgetShape
                        )
                        .padding(6.dp)
                } else {
                    Modifier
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
                        label = if (removePadding) "0dp" else "Pad",
                        highlighted = removePadding,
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
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove widget",
                            tint = palette.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove",
                            tint = palette.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
                    isAmoled = isAmoled,
                    themeThirdPartyWidgets = themeThirdPartyWidgets,
                    removePadding = removePadding,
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
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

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
            .onGloballyPositioned { coords -> handleCoords = coords }
            .pointerInput(itemId, handle) {
                var anchorRoot = Offset.Zero
                var startRect = GridRect(0, 0, 1, 1)
                var lastDesiredRect = GridRect(0, 0, 1, 1)
                var hasAnchor = false

                detectDragGestures(
                    onDragStart = { localOffset ->
                        val coords = handleCoords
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
                        val coords = handleCoords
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
    if (view is ListView || view is ScrollView) {
        view.isNestedScrollingEnabled = true
    }
}

private class WidgetBarOffsetHolder {
    var rootPos: Offset = Offset.Zero
}

private class WidgetViewAppliedState {
    var lastView: View? = null
    var lastWidthInt: Int = -1
    var lastHeightInt: Int = -1
    var lastIsDark: Boolean? = null
    var lastRemovePadding: Boolean? = null
    var lastColorKey: String? = null
    var hasCustomColorResources: Boolean = false

    fun resetFor(view: View?) {
        lastView = view
        lastWidthInt = -1
        lastHeightInt = -1
        lastIsDark = null
        lastRemovePadding = null
        lastColorKey = null
        hasCustomColorResources = false
    }
}
