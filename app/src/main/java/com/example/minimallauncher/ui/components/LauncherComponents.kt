package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.ScrollView
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import com.example.minimallauncher.widget.LauncherAppWidgetHostView
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClockHeader(
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d") }
    val textShadow = remember(palette.homeTextShadow) {
        Shadow(color = palette.homeTextShadow, offset = Offset(0f, 1.5f), blurRadius = 5f)
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            val millisToNextMinute = (60 - now.second) * 1000L
            delay(millisToNextMinute.coerceAtLeast(1000L))
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = now.format(timeFormatter),
            style = MaterialTheme.typography.displaySmall.copy(shadow = textShadow),
            fontWeight = FontWeight.Light,
            color = palette.homeTextPrimary
        )
        Text(
            text = now.format(dateFormatter),
            style = MaterialTheme.typography.labelLarge.copy(shadow = textShadow),
            color = palette.homeTextSecondary
        )
    }
}

@Composable
fun AppIconImage(
    app: AppInfo,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val fallbackShape = remember(iconShape) { iconComposeShape(iconShape) }
    if (app.icon != null) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = modifier.size(size)
        )
    } else {
        val palette = LocalLauncherPalette.current
        Box(
            modifier = modifier
                .size(size)
                .clip(fallbackShape)
                .background(palette.cardSurfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                color = palette.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun FolderPreviewIcon(
    folder: LauncherFolder,
    appsByKey: Map<String, AppInfo>,
    isLinked: Boolean,
    size: Dp = 54.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val previewBitmaps = remember(
        folder.appKeys,
        folder.shortcutIds,
        folder.contactLookupKeys,
        appsByKey,
        pinnedShortcuts,
        shortcutIcons,
        cachedContacts,
        cachedContactPhotos
    ) {
        buildList<Pair<ImageBitmap?, String>> {
            folder.appKeys.mapNotNull { appsByKey[it] }.forEach { app ->
                add(app.icon to app.label)
            }
            folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }.forEach { sc ->
                add(shortcutIcons[sc.id] to sc.label)
            }
            folder.contactLookupKeys.mapNotNull { cachedContacts[it] }.forEach { c ->
                add(cachedContactPhotos[c.lookupKey] to c.displayName)
            }
        }.take(4)
    }
    val palette = LocalLauncherPalette.current
    val hasWidgets = folder.widgets.isNotEmpty()
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val folderShape = remember(iconShape) { iconComposeShape(iconShape) }
    val innerPadding = (size * 0.13f).coerceIn(4.dp, 9.dp)
    val cellGap = (size * 0.055f).coerceIn(2.dp, 4.dp)
    val miniCellSize = ((size - innerPadding * 2 - cellGap) / 2f).coerceAtLeast(10.dp)
    val emptyIconSize = (size * 0.48f).coerceIn(18.dp, 32.dp)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(folderShape)
                .background(palette.folderIconSurface)
                .border(
                    width = 1.dp,
                    color = when {
                        isSmart -> palette.tertiary.copy(alpha = 0.85f)
                        isLinked -> palette.primary.copy(alpha = 0.8f)
                        else -> palette.folderIconBorder
                    },
                    shape = folderShape
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmaps.isEmpty() && hasWidgets) {
                Icon(
                    painter = painterResource(R.drawable.ic_widgets),
                    contentDescription = folder.name,
                    tint = palette.secondary,
                    modifier = Modifier.size(emptyIconSize)
                )
            } else if (previewBitmaps.isEmpty()) {
                Icon(
                    painter = painterResource(if (isSmart) R.drawable.ic_star else R.drawable.ic_folder),
                    contentDescription = folder.name,
                    tint = if (isSmart) palette.tertiary else palette.textSecondary,
                    modifier = Modifier.size(emptyIconSize)
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(cellGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        MiniFolderCell(previewBitmaps.getOrNull(0), miniCellSize, iconShape)
                        MiniFolderCell(previewBitmaps.getOrNull(1), miniCellSize, iconShape)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        MiniFolderCell(previewBitmaps.getOrNull(2), miniCellSize, iconShape)
                        MiniFolderCell(previewBitmaps.getOrNull(3), miniCellSize, iconShape)
                    }
                }
            }
        }

        if (isLinked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(palette.primary)
                    .border(1.dp, palette.onPrimary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_link),
                    contentDescription = "Linked folder",
                    tint = palette.onPrimary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        if (isSmart) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD97706))
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_star),
                    contentDescription = "Most used folder",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        } else if (hasWidgets) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF059669))
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widgets),
                    contentDescription = "Contains widgets",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniFolderCell(
    item: Pair<ImageBitmap?, String>?,
    cellSize: Dp,
    iconShape: IconShapeOption
) {
    val cellShape = remember(iconShape) { iconComposeShape(iconShape) }
    if (item != null) {
        val (bmp, label) = item
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = label,
                modifier = Modifier.size(cellSize)
            )
        } else {
            val palette = LocalLauncherPalette.current
            Box(
                modifier = Modifier
                    .size(cellSize)
                    .clip(cellShape)
                    .background(palette.cardSurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label.take(1).uppercase(),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    } else {
        val palette = LocalLauncherPalette.current
        Box(
            modifier = Modifier
                .size(cellSize)
                .clip(cellShape)
                .background(palette.divider)
        )
    }
}

@Composable
fun PinnedShortcutIcon(
    shortcut: PinnedShortcut,
    icon: ImageBitmap?,
    parentAppIcon: ImageBitmap? = null,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val badgeSize = (size * 0.36f).coerceIn(14.dp, 22.dp)

    Box(modifier = modifier.size(size)) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = shortcut.label,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
                    .background(Color(0xAA1E293B))
                    .border(1.dp, Color(0x6693C5FD), containerShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shortcut),
                    contentDescription = shortcut.label,
                    tint = Color(0xFF93C5FD),
                    modifier = Modifier.size(size * 0.48f)
                )
            }
        }

        // Small bottom-right badge so pinned shortcuts are clearly distinguishable
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xEE0F172A))
                .border(1.dp, Color(0xCCFFFFFF), CircleShape)
                .padding(1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            if (parentAppIcon != null) {
                Image(
                    bitmap = parentAppIcon,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_shortcut),
                    contentDescription = null,
                    tint = Color(0xFF93C5FD),
                    modifier = Modifier.fillMaxSize(0.75f)
                )
            }
        }
    }
}

private val ContactAvatarPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFF059669),
    Color(0xFFD97706),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFF0891B2),
    Color(0xFFEA580C),
    Color(0xFF4F46E5)
)

@Composable
fun ContactAvatarIcon(
    displayName: String,
    photo: ImageBitmap?,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    showBadge: Boolean = true,
    modifier: Modifier = Modifier
) {
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts.first().take(1)}${parts.last().take(1)}".uppercase()
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "?"
        }
    }
    val accentBg = remember(displayName) {
        val idx = (displayName.lowercase().hashCode() and 0x7fffffff) % ContactAvatarPalette.size
        ContactAvatarPalette[idx]
    }
    val badgeSize = (size * 0.34f).coerceIn(13.dp, 20.dp)

    Box(modifier = modifier.size(size)) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = displayName,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    style = if (size >= 44.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(Color(0xEE0F172A))
                    .border(1.dp, Color(0xCCFFFFFF), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_person),
                    contentDescription = null,
                    tint = Color(0xFF6EE7B7),
                    modifier = Modifier.fillMaxSize(0.85f)
                )
            }
        }
    }
}

@Composable
fun LockScreenShortcutIcon(
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .background(palette.cardSurfaceElevated)
            .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_lock),
            contentDescription = "Lock screen",
            tint = palette.primary,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun GridTileLabel(
    text: String,
    onWallpaper: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val labelStyle = if (onWallpaper) {
        MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = palette.homeTextShadow,
                offset = Offset(0f, 1.2f),
                blurRadius = 3.5f
            )
        )
    } else {
        MaterialTheme.typography.labelSmall
    }
    Text(
        text = text,
        style = labelStyle,
        color = if (onWallpaper) palette.homeTextPrimary else palette.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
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
                    val widthDp = maxWidth.value.coerceAtLeast(64f)
                    val heightDp = maxHeight.value.coerceAtLeast(64f)

                    val latestOnLongPressWidget by rememberUpdatedState(onLongPressWidget)
                    val appliedState = remember(widgetItem.appWidgetId) { WidgetViewAppliedState() }
                    val wInt = widthDp.roundToInt()
                    val hInt = heightDp.roundToInt()

                    key(widgetItem.appWidgetId) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                appWidgetHost.createView(
                                    ctx.applicationContext,
                                    widgetItem.appWidgetId,
                                    providerInfo
                                ).apply {
                                    enableWidgetNestedScroll(this)
                                    if (this is LauncherAppWidgetHostView) {
                                        onWidgetLongPress = { latestOnLongPressWidget() }
                                    }
                                }
                            },
                            update = { hostView ->
                                if (appliedState.lastView !== hostView) {
                                    enableWidgetNestedScroll(hostView)
                                    if (hostView is LauncherAppWidgetHostView) {
                                        hostView.onWidgetLongPress = { latestOnLongPressWidget() }
                                    }
                                    appliedState.resetFor(hostView)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && appliedState.lastIsDark != palette.isDark) {
                                    hostView.setOnLightBackground(!palette.isDark)
                                    appliedState.lastIsDark = palette.isDark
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
                val widthDp = maxWidth.value.coerceAtLeast(100f)
                val heightDp = folderWidget.heightDp.toFloat().coerceAtLeast(64f)

                val latestOnLongPress by rememberUpdatedState(onLongPress)
                val appliedState = remember(folderWidget.appWidgetId) { WidgetViewAppliedState() }
                val wInt = widthDp.roundToInt()
                val hInt = heightDp.roundToInt()

                key(folderWidget.appWidgetId) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            appWidgetHost.createView(
                                ctx.applicationContext,
                                folderWidget.appWidgetId,
                                providerInfo
                            ).apply {
                                enableWidgetNestedScroll(this)
                                if (this is LauncherAppWidgetHostView) {
                                    onWidgetLongPress = { latestOnLongPress() }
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
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && appliedState.lastIsDark != palette.isDark) {
                                hostView.setOnLightBackground(!palette.isDark)
                                appliedState.lastIsDark = palette.isDark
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
        }
    }
}

@Composable
fun DragFloatingPreview(
    payload: DragPayload,
    hoverTarget: HoverTarget?,
    folders: Map<String, LauncherFolder>,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val subtitle = when (hoverTarget) {
        is HoverTarget.DrawerApp -> "Drop to create drawer folder"
        is HoverTarget.HomeApp -> "Drop to create folder"
        is HoverTarget.DrawerFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            "Drop to add to $name"
        }
        is HoverTarget.HomeFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            if (payload is DragPayload.HomeWidget) {
                "Drop to place widget in $name"
            } else {
                "Drop to add to $name"
            }
        }
        is HoverTarget.HomeGridSlot -> {
            if (hoverTarget.canPlace) "Drop to place here" else "Space occupied"
        }
        HoverTarget.TopHomeDropZone -> "Release or move onto Home"
        HoverTarget.TopRemoveZone -> "Release to remove"
        HoverTarget.TopUninstallZone -> "Release to uninstall"
        HoverTarget.BottomCancelZone -> "Release to cancel"
        null -> when (payload) {
            is DragPayload.DrawerFolder -> "Drop anywhere on Home to link"
            is DragPayload.DrawerApp -> "Drop on app to fold, or drag up for Home"
            is DragPayload.DrawerShortcut -> "Drop on folder, or drag up for Home"
            is DragPayload.HomeApp -> "Drop anywhere on grid, on app to fold, or top to remove"
            is DragPayload.HomeFolder -> "Drop anywhere on grid, or top to remove"
            is DragPayload.HomeWidget -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.HomeNotificationCard -> "Drop on grid, or top to remove"
            is DragPayload.HomeLockShortcut -> "Drop on grid, or top to remove"
            is DragPayload.HomePinnedShortcut -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.DrawerContact -> "Drop on folder, or drag up for Home"
            is DragPayload.HomeContact -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.FolderApp -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderShortcut -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderContact -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
        }
    }

    val palette = LocalLauncherPalette.current
    val accentColor = when (hoverTarget) {
        HoverTarget.TopRemoveZone, HoverTarget.TopUninstallZone, HoverTarget.BottomCancelZone -> palette.danger
        is HoverTarget.HomeGridSlot -> if (hoverTarget.canPlace) palette.primary else palette.danger
        is HoverTarget.DrawerApp, is HoverTarget.HomeApp, is HoverTarget.DrawerFolder, is HoverTarget.HomeFolder -> palette.secondary
        else -> palette.primary
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = palette.dialogSurface,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.5.dp, accentColor, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (payload) {
                is DragPayload.DrawerFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = true, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = false, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Widget (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeNotificationCard -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Notifications (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeLockShortcut -> {
                    LockScreenShortcutIcon(size = 38.dp, iconShape = iconShape)
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Lock Screen", subtitle, accentColor)
                }
                is DragPayload.DrawerShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomePinnedShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragPreviewLabels(title: String, subtitle: String, accentColor: Color) {
    val palette = LocalLauncherPalette.current
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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

    fun resetFor(view: View?) {
        lastView = view
        lastWidthInt = -1
        lastHeightInt = -1
        lastIsDark = null
        lastRemovePadding = null
    }
}
