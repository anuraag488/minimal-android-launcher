package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.util.SparseIntArray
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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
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
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.model.WidgetColorEffect
import com.example.minimallauncher.ui.theme.LauncherPalette
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import com.example.minimallauncher.widget.LauncherAppWidgetHostView
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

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
    colorEffect: WidgetColorEffect = WidgetColorEffect.NONE,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    appIconBitmap: ImageBitmap? = null,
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
    onCycleColorEffect: () -> Unit = {},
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
    var barRootPos by remember { mutableStateOf(Offset.Zero) }
    val latestWidget by rememberUpdatedState(widgetItem)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartWidgetDrag)
    val latestDragDelta by rememberUpdatedState(onWidgetDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndWidgetDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelWidgetDrag)

    val usesNotificationSurface = colorEffect.usesNotificationSurface
    val safeCornerDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    ).dp
    val cardShape = RoundedCornerShape(if (usesNotificationSurface) safeCornerDp else 18.dp)
    val appAccentBorder = remember(appIconBitmap, palette.isDark, palette.primary, colorEffect) {
        if (colorEffect == WidgetColorEffect.APP_BORDER) {
            extractWidgetAppAccentBorder(
                iconBitmap = appIconBitmap,
                isDarkTheme = palette.isDark,
                fallback = palette.primary.copy(alpha = 0.72f)
            )
        } else {
            palette.borderSubtle
        }
    }

    val outerPad = when {
        isResizing -> 9.dp
        removePadding -> 0.dp
        else -> 4.dp
    }
    val cardBg = when {
        isResizing -> palette.dialogSurface
        usesNotificationSurface -> palette.cardSurface
        removePadding -> Color.Transparent
        else -> palette.widgetIdleSurface
    }
    val cardBorderWidth = when {
        isResizing -> 2.dp
        colorEffect == WidgetColorEffect.APP_BORDER -> 1.25.dp
        usesNotificationSurface -> 1.dp
        removePadding -> 0.dp
        else -> 0.5.dp
    }
    val cardBorderColor = when {
        isResizing -> palette.primary
        colorEffect == WidgetColorEffect.APP_BORDER -> appAccentBorder
        usesNotificationSurface -> palette.borderSubtle
        else -> palette.widgetIdleBorder
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .then(
                    if (isResizing || usesNotificationSurface || !removePadding) {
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
                            barRootPos = coords.positionInRoot()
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
                                        barRootPos + localOffset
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
                        SubGridNudgePill(
                            label = colorEffect.shortLabel,
                            highlighted = colorEffect != WidgetColorEffect.NONE,
                            onClick = onCycleColorEffect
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
                val colorScheme = MaterialTheme.colorScheme
                val colorMapping = remember(colorScheme, palette.isAmoled, colorEffect.usesNotificationSurface) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && colorEffect.usesNotificationSurface) {
                        buildWidgetColorMapping(colorScheme, palette.isAmoled)
                    } else {
                        null
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val widthDp = maxWidth.value.coerceAtLeast(64f)
                    val heightDp = maxHeight.value.coerceAtLeast(64f)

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
                                        onWidgetLongPress = onLongPressWidget
                                    }
                                }
                            },
                            update = { hostView ->
                                enableWidgetNestedScroll(hostView)
                                if (hostView is LauncherAppWidgetHostView) {
                                    hostView.onWidgetLongPress = onLongPressWidget
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    hostView.setOnLightBackground(!palette.isDark)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    if (colorMapping != null) {
                                        runCatching { hostView.setColorResources(colorMapping) }
                                    } else {
                                        runCatching { hostView.resetColorResources() }
                                    }
                                    hostView.updateAppWidgetSize(
                                        Bundle(),
                                        arrayListOf(SizeF(widthDp, heightDp))
                                    )
                                } else {
                                    val wInt = widthDp.roundToInt()
                                    val hInt = heightDp.roundToInt()
                                    @Suppress("DEPRECATION")
                                    hostView.updateAppWidgetSize(
                                        null,
                                        wInt,
                                        hInt,
                                        wInt,
                                        hInt
                                    )
                                    hostView.updateAppWidgetOptions(Bundle())
                                }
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
                                applyWidgetColorFilterLayer(hostView, colorEffect, palette)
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
    colorEffect: WidgetColorEffect = WidgetColorEffect.NONE,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    appIconBitmap: ImageBitmap? = null,
    onLongPress: () -> Unit,
    onFinishEdit: () -> Unit,
    onResizeDeltaDp: (Int) -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onToggleRemovePadding: () -> Unit,
    onCycleColorEffect: () -> Unit = {},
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

    val usesNotificationSurface = colorEffect.usesNotificationSurface
    val safeCornerDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    ).dp
    val folderWidgetShape = RoundedCornerShape(if (usesNotificationSurface) safeCornerDp else 16.dp)
    val appAccentBorder = remember(appIconBitmap, palette.isDark, palette.primary, colorEffect) {
        if (colorEffect == WidgetColorEffect.APP_BORDER) {
            extractWidgetAppAccentBorder(
                iconBitmap = appIconBitmap,
                isDarkTheme = palette.isDark,
                fallback = palette.primary.copy(alpha = 0.72f)
            )
        } else {
            palette.borderSubtle
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isEditing || usesNotificationSurface || !removePadding) {
                    Modifier
                        .clip(folderWidgetShape)
                        .background(
                            when {
                                isEditing -> palette.cardSurfaceElevated
                                usesNotificationSurface -> palette.cardSurface
                                else -> palette.cardSurfaceSubtle
                            }
                        )
                        .border(
                            width = when {
                                isEditing -> 1.5.dp
                                colorEffect == WidgetColorEffect.APP_BORDER -> 1.25.dp
                                usesNotificationSurface -> 1.dp
                                else -> 0.5.dp
                            },
                            color = when {
                                isEditing -> palette.primary
                                colorEffect == WidgetColorEffect.APP_BORDER -> appAccentBorder
                                else -> palette.borderSubtle
                            },
                            shape = folderWidgetShape
                        )
                        .padding(if (removePadding && !isEditing) 0.dp else 6.dp)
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
                    SubGridNudgePill(
                        label = colorEffect.shortLabel,
                        highlighted = colorEffect != WidgetColorEffect.NONE,
                        onClick = onCycleColorEffect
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
            val colorScheme = MaterialTheme.colorScheme
            val colorMapping = remember(colorScheme, palette.isAmoled, colorEffect.usesNotificationSurface) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && colorEffect.usesNotificationSurface) {
                    buildWidgetColorMapping(colorScheme, palette.isAmoled)
                } else {
                    null
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(folderWidget.heightDp.dp)
            ) {
                val widthDp = maxWidth.value.coerceAtLeast(100f)
                val heightDp = folderWidget.heightDp.toFloat().coerceAtLeast(64f)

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
                                    onWidgetLongPress = onLongPress
                                }
                            }
                        },
                        update = { hostView ->
                            enableWidgetNestedScroll(hostView)
                            if (hostView is LauncherAppWidgetHostView) {
                                hostView.onWidgetLongPress = onLongPress
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                hostView.setOnLightBackground(!palette.isDark)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                if (colorMapping != null) {
                                    runCatching { hostView.setColorResources(colorMapping) }
                                } else {
                                    runCatching { hostView.resetColorResources() }
                                }
                                hostView.updateAppWidgetSize(
                                    Bundle(),
                                    arrayListOf(SizeF(widthDp, heightDp))
                                )
                            } else {
                                val wInt = widthDp.roundToInt()
                                val hInt = heightDp.roundToInt()
                                @Suppress("DEPRECATION")
                                hostView.updateAppWidgetSize(
                                    null,
                                    wInt,
                                    hInt,
                                    wInt,
                                    hInt
                                )
                                hostView.updateAppWidgetOptions(Bundle())
                            }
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
                            applyWidgetColorFilterLayer(hostView, colorEffect, palette)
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

private fun extractWidgetAppAccentBorder(
    iconBitmap: ImageBitmap?,
    isDarkTheme: Boolean,
    fallback: Color
): Color {
    if (iconBitmap == null) return fallback
    val bmp = runCatching { iconBitmap.asAndroidBitmap() }.getOrNull() ?: return fallback
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return fallback

    val stepX = (w / 14).coerceAtLeast(1)
    val stepY = (h / 14).coerceAtLeast(1)
    val hsv = FloatArray(3)
    var bestArgb: Int? = null
    var bestScore = -1f

    var y = stepY / 2
    while (y < h) {
        var x = stepX / 2
        while (x < w) {
            val px = bmp.getPixel(x, y)
            val alpha = AndroidColor.alpha(px)
            if (alpha >= 180) {
                AndroidColor.colorToHSV(px, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                if (sat > 0.18f && valB > 0.15f && !(sat < 0.25f && valB > 0.90f)) {
                    val score = sat * 1.4f + (1f - kotlin.math.abs(valB - 0.62f))
                    if (score > bestScore) {
                        bestScore = score
                        bestArgb = px
                    }
                }
            }
            x += stepX
        }
        y += stepY
    }

    val chosen = bestArgb ?: return fallback
    AndroidColor.colorToHSV(chosen, hsv)
    if (isDarkTheme) {
        if (hsv[2] < 0.56f) hsv[2] = 0.56f
        if (hsv[1] > 0.08f && hsv[1] < 0.35f) hsv[1] = 0.35f
    } else {
        if (hsv[2] > 0.72f) hsv[2] = 0.72f
    }
    return Color(AndroidColor.HSVToColor(hsv)).copy(alpha = 0.78f)
}

/**
 * Self-contained perceptual CIE L*C*h tonal palette matching Material 3's tone(0..100) scale
 * without requiring an external color-utilities dependency. Always produces opaque 0xFFRRGGBB colors
 * required by Android 12+ [AppWidgetHostView.setColorResources].
 */
private class WidgetTonalPalette(
    private val hueRad: Double,
    private val chroma: Double
) {
    fun tone(tone: Int): Int {
        if (tone <= 0) return AndroidColor.BLACK
        if (tone >= 100) return AndroidColor.WHITE
        val targetL = tone.toDouble()
        val cosH = cos(hueRad)
        val sinH = sin(hueRad)

        if (chroma <= 0.01) {
            val rgb = labToLinearRgb(targetL, 0.0, 0.0)
            return AndroidColor.rgb(
                linearToSrgbChannel(rgb[0]),
                linearToSrgbChannel(rgb[1]),
                linearToSrgbChannel(rgb[2])
            )
        }

        var lo = 0.0
        var hi = chroma
        val full = labToLinearRgb(targetL, chroma * cosH, chroma * sinH)
        if (isInSrgbGamut(full)) {
            return AndroidColor.rgb(
                linearToSrgbChannel(full[0]),
                linearToSrgbChannel(full[1]),
                linearToSrgbChannel(full[2])
            )
        }
        repeat(14) {
            val mid = 0.5 * (lo + hi)
            val probe = labToLinearRgb(targetL, mid * cosH, mid * sinH)
            if (isInSrgbGamut(probe)) {
                lo = mid
            } else {
                hi = mid
            }
        }
        val best = labToLinearRgb(targetL, lo * cosH, lo * sinH)
        return AndroidColor.rgb(
            linearToSrgbChannel(best[0]),
            linearToSrgbChannel(best[1]),
            linearToSrgbChannel(best[2])
        )
    }

    companion object {
        fun fromColor(
            color: Color,
            maxChroma: Double = 48.0,
            fallbackHueSource: Color? = null
        ): WidgetTonalPalette {
            val argb = color.copy(alpha = 1f).toArgb()
            val lab = argbToLab(argb)
            var hue = atan2(lab[2], lab[1])
            var c = hypot(lab[1], lab[2])
            if (c < 2.0 && fallbackHueSource != null) {
                val fbLab = argbToLab(fallbackHueSource.copy(alpha = 1f).toArgb())
                val fbChroma = hypot(fbLab[1], fbLab[2])
                if (fbChroma >= 2.0) {
                    hue = atan2(fbLab[2], fbLab[1])
                    c = fbChroma
                }
            }
            return WidgetTonalPalette(hueRad = hue, chroma = c.coerceAtMost(maxChroma))
        }

        private fun srgbChannelToLinear(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }

        private fun linearToSrgbChannel(v: Double): Int {
            val clamped = v.coerceIn(0.0, 1.0)
            val srgb = if (clamped <= 0.0031308) {
                12.92 * clamped
            } else {
                1.055 * clamped.pow(1.0 / 2.4) - 0.055
            }
            return (srgb.coerceIn(0.0, 1.0) * 255.0).roundToInt()
        }

        private fun argbToLab(argb: Int): DoubleArray {
            val rl = srgbChannelToLinear(AndroidColor.red(argb))
            val gl = srgbChannelToLinear(AndroidColor.green(argb))
            val bl = srgbChannelToLinear(AndroidColor.blue(argb))
            val x = (0.4124564 * rl + 0.3575761 * gl + 0.1804375 * bl) / 0.95047
            val y = (0.2126729 * rl + 0.7151522 * gl + 0.0721750 * bl) / 1.00000
            val z = (0.0193339 * rl + 0.1191920 * gl + 0.9503041 * bl) / 1.08883
            fun f(t: Double): Double = if (t > 0.008856) t.pow(1.0 / 3.0) else (7.787 * t + 16.0 / 116.0)
            val fx = f(x)
            val fy = f(y)
            val fz = f(z)
            return doubleArrayOf(
                116.0 * fy - 16.0,
                500.0 * (fx - fy),
                200.0 * (fy - fz)
            )
        }

        private fun labToLinearRgb(l: Double, a: Double, b: Double): DoubleArray {
            val fy = (l + 16.0) / 116.0
            val fx = a / 500.0 + fy
            val fz = fy - b / 200.0
            fun finv(t: Double): Double {
                val t3 = t * t * t
                return if (t3 > 0.008856) t3 else (t - 16.0 / 116.0) / 7.787
            }
            val x = 0.95047 * finv(fx)
            val y = 1.00000 * finv(fy)
            val z = 1.08883 * finv(fz)
            return doubleArrayOf(
                3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
                -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
                0.0556434 * x - 0.2040259 * y + 1.0572252 * z
            )
        }

        private fun isInSrgbGamut(rgb: DoubleArray): Boolean {
            return rgb[0] >= -0.0001 && rgb[0] <= 1.0001 &&
                rgb[1] >= -0.0001 && rgb[1] <= 1.0001 &&
                rgb[2] >= -0.0001 && rgb[2] <= 1.0001
        }
    }
}

/**
 * Builds the strict 65-entry Android 12+ Material You color resource mapping
 * (`system_accent1_0`..`system_accent3_1000` and `system_neutral1_0`..`system_neutral2_1000`)
 * from [MaterialTheme.colorScheme], keeping every entry inside AOSP's accepted
 * `FIRST_RESOURCE_COLOR_ID..LAST_RESOURCE_COLOR_ID` range with opaque tonal values.
 */
private fun buildWidgetColorMapping(
    colorScheme: ColorScheme,
    isAmoled: Boolean
): SparseIntArray {
    val map = SparseIntArray(65)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return map

    val p = WidgetTonalPalette.fromColor(colorScheme.primary, maxChroma = 48.0)
    val s = WidgetTonalPalette.fromColor(colorScheme.secondary, maxChroma = 32.0, fallbackHueSource = colorScheme.primary)
    val t = WidgetTonalPalette.fromColor(colorScheme.tertiary, maxChroma = 48.0, fallbackHueSource = colorScheme.primary)
    val n = WidgetTonalPalette.fromColor(colorScheme.surface, maxChroma = 6.0, fallbackHueSource = colorScheme.primary)
    val nv = WidgetTonalPalette.fromColor(colorScheme.surfaceVariant, maxChroma = 10.0, fallbackHueSource = colorScheme.primary)

    map.put(android.R.color.system_accent1_0, p.tone(100))
    map.put(android.R.color.system_accent1_10, p.tone(99))
    map.put(android.R.color.system_accent1_50, p.tone(95))
    map.put(android.R.color.system_accent1_100, p.tone(90))
    map.put(android.R.color.system_accent1_200, p.tone(80))
    map.put(android.R.color.system_accent1_300, p.tone(70))
    map.put(android.R.color.system_accent1_400, p.tone(60))
    map.put(android.R.color.system_accent1_500, p.tone(50))
    map.put(android.R.color.system_accent1_600, p.tone(40))
    map.put(android.R.color.system_accent1_700, p.tone(30))
    map.put(android.R.color.system_accent1_800, p.tone(20))
    map.put(android.R.color.system_accent1_900, p.tone(10))
    map.put(android.R.color.system_accent1_1000, p.tone(0))

    map.put(android.R.color.system_accent2_0, s.tone(100))
    map.put(android.R.color.system_accent2_10, s.tone(99))
    map.put(android.R.color.system_accent2_50, s.tone(95))
    map.put(android.R.color.system_accent2_100, s.tone(90))
    map.put(android.R.color.system_accent2_200, s.tone(80))
    map.put(android.R.color.system_accent2_300, s.tone(70))
    map.put(android.R.color.system_accent2_400, s.tone(60))
    map.put(android.R.color.system_accent2_500, s.tone(50))
    map.put(android.R.color.system_accent2_600, s.tone(40))
    map.put(android.R.color.system_accent2_700, s.tone(30))
    map.put(android.R.color.system_accent2_800, s.tone(20))
    map.put(android.R.color.system_accent2_900, s.tone(10))
    map.put(android.R.color.system_accent2_1000, s.tone(0))

    map.put(android.R.color.system_accent3_0, t.tone(100))
    map.put(android.R.color.system_accent3_10, t.tone(99))
    map.put(android.R.color.system_accent3_50, t.tone(95))
    map.put(android.R.color.system_accent3_100, t.tone(90))
    map.put(android.R.color.system_accent3_200, t.tone(80))
    map.put(android.R.color.system_accent3_300, t.tone(70))
    map.put(android.R.color.system_accent3_400, t.tone(60))
    map.put(android.R.color.system_accent3_500, t.tone(50))
    map.put(android.R.color.system_accent3_600, t.tone(40))
    map.put(android.R.color.system_accent3_700, t.tone(30))
    map.put(android.R.color.system_accent3_800, t.tone(20))
    map.put(android.R.color.system_accent3_900, t.tone(10))
    map.put(android.R.color.system_accent3_1000, t.tone(0))

    map.put(android.R.color.system_neutral1_0, n.tone(100))
    map.put(android.R.color.system_neutral1_10, n.tone(99))
    map.put(android.R.color.system_neutral1_50, n.tone(95))
    map.put(android.R.color.system_neutral1_100, n.tone(90))
    map.put(android.R.color.system_neutral1_200, n.tone(80))
    map.put(android.R.color.system_neutral1_300, n.tone(70))
    map.put(android.R.color.system_neutral1_400, n.tone(60))
    map.put(android.R.color.system_neutral1_500, n.tone(50))
    map.put(android.R.color.system_neutral1_600, n.tone(40))
    map.put(android.R.color.system_neutral1_700, n.tone(30))
    map.put(android.R.color.system_neutral1_800, if (isAmoled) 0xFF14171F.toInt() else n.tone(20))
    map.put(android.R.color.system_neutral1_900, if (isAmoled) 0xFF000000.toInt() else n.tone(10))
    map.put(android.R.color.system_neutral1_1000, n.tone(0))

    map.put(android.R.color.system_neutral2_0, nv.tone(100))
    map.put(android.R.color.system_neutral2_10, nv.tone(99))
    map.put(android.R.color.system_neutral2_50, nv.tone(95))
    map.put(android.R.color.system_neutral2_100, nv.tone(90))
    map.put(android.R.color.system_neutral2_200, nv.tone(80))
    map.put(android.R.color.system_neutral2_300, nv.tone(70))
    map.put(android.R.color.system_neutral2_400, nv.tone(60))
    map.put(android.R.color.system_neutral2_500, nv.tone(50))
    map.put(android.R.color.system_neutral2_600, nv.tone(40))
    map.put(android.R.color.system_neutral2_700, nv.tone(30))
    map.put(android.R.color.system_neutral2_800, if (isAmoled) 0xFF181C24.toInt() else nv.tone(20))
    map.put(android.R.color.system_neutral2_900, if (isAmoled) 0xFF0A0C10.toInt() else nv.tone(10))
    map.put(android.R.color.system_neutral2_1000, nv.tone(0))

    return map
}

private fun applyWidgetColorFilterLayer(
    hostView: AppWidgetHostView,
    effect: WidgetColorEffect,
    palette: LauncherPalette
) {
    if (effect == WidgetColorEffect.NONE || effect == WidgetColorEffect.THEME_MATCH || effect == WidgetColorEffect.APP_BORDER) {
        if (hostView.layerType != View.LAYER_TYPE_NONE) {
            hostView.setLayerType(View.LAYER_TYPE_NONE, null)
        }
        return
    }

    val matrix = ColorMatrix()
    when (effect) {
        WidgetColorEffect.NONE,
        WidgetColorEffect.THEME_MATCH,
        WidgetColorEffect.APP_BORDER -> Unit
        WidgetColorEffect.THEME_TINT -> {
            val tintTarget = lerp(palette.primary, Color.White, if (palette.isDark) 0.58f else 0.70f)
            val sat = ColorMatrix().apply { setSaturation(0.76f) }
            val scale = ColorMatrix().apply {
                val gain = if (palette.isDark) 0.90f else 0.96f
                setScale(
                    (tintTarget.red * gain).coerceIn(0.68f, 1.0f),
                    (tintTarget.green * gain).coerceIn(0.68f, 1.0f),
                    (tintTarget.blue * gain).coerceIn(0.68f, 1.0f),
                    1f
                )
            }
            matrix.setConcat(scale, sat)
        }
        WidgetColorEffect.GRAYSCALE -> {
            matrix.setSaturation(0f)
        }
        WidgetColorEffect.ACCENT_TINT -> {
            val tinted = lerp(palette.primary, Color.White, 0.24f)
            val tr = tinted.red.coerceIn(0.25f, 1f)
            val tg = tinted.green.coerceIn(0.25f, 1f)
            val tb = tinted.blue.coerceIn(0.25f, 1f)
            matrix.set(
                floatArrayOf(
                    0.213f * tr, 0.715f * tr, 0.072f * tr, 0f, 0f,
                    0.213f * tg, 0.715f * tg, 0.072f * tg, 0f, 0f,
                    0.213f * tb, 0.715f * tb, 0.072f * tb, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        WidgetColorEffect.MUTED -> {
            matrix.setSaturation(0.38f)
        }
        WidgetColorEffect.DIM -> {
            val dim = 0.72f
            matrix.setScale(dim, dim, dim, 1f)
        }
        WidgetColorEffect.DARK_INVERT -> {
            matrix.set(
                floatArrayOf(
                    0.5051f, -1.2584f, -0.1267f, 0f, 242.4f,
                    -0.3749f, -0.3784f, -0.1267f, 0f, 242.4f,
                    -0.3749f, -1.2584f, 0.7533f, 0f, 242.4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        WidgetColorEffect.WARM -> {
            matrix.set(
                floatArrayOf(
                    0.96f, 0.14f, 0.04f, 0f, 6f,
                    0.06f, 0.90f, 0.04f, 0f, 0f,
                    0.02f, 0.08f, 0.72f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
    }

    val paint = Paint().apply {
        colorFilter = ColorMatrixColorFilter(matrix)
    }
    hostView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
}
