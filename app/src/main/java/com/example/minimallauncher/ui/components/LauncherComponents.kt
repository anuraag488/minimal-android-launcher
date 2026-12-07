package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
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
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d") }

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
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Light,
            color = Color.White
        )
        Text(
            text = now.format(dateFormatter),
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xCCFFFFFF)
        )
    }
}

@Composable
fun AppIconImage(
    app: AppInfo,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    if (app.icon != null) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x55374151)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                color = Color.White,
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
    modifier: Modifier = Modifier
) {
    val previewApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }.take(4)
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x66111827))
                .border(
                    width = 1.dp,
                    color = if (isLinked) Color(0xAA93C5FD) else Color(0x44FFFFFF),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewApps.isEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = folder.name,
                    tint = Color(0xCCFFFFFF),
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        MiniFolderCell(previewApps.getOrNull(0))
                        MiniFolderCell(previewApps.getOrNull(1))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        MiniFolderCell(previewApps.getOrNull(2))
                        MiniFolderCell(previewApps.getOrNull(3))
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
                    .background(Color(0xFF2563EB))
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_link),
                    contentDescription = "Linked folder",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniFolderCell(app: AppInfo?) {
    if (app != null) {
        AppIconImage(app = app, size = 19.dp)
    } else {
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0x22FFFFFF))
        )
    }
}

@Composable
fun GridTileLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Widget card with long-press activated resize & management frame (no top edit button needed).
 * Users long-press a widget to show inline controls + a draggable bottom resize handle.
 */
@Composable
fun WidgetHostCard(
    widgetItem: HomeItem.Widget,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isResizing: Boolean,
    pageCount: Int,
    onLongPressWidget: () -> Unit,
    onFinishResize: () -> Unit,
    onSetHeightDp: (Int) -> Unit,
    onResizeDeltaDp: (Int) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMovePageClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val providerInfo = remember(widgetItem.appWidgetId) {
        appWidgetManager.getAppWidgetInfo(widgetItem.appWidgetId)
    }
    val density = LocalDensity.current
    var liveDragHeightDp by remember(widgetItem.id, widgetItem.heightDp) {
        mutableFloatStateOf(widgetItem.heightDp.toFloat())
    }
    val effectiveHeightDp = if (isResizing) {
        liveDragHeightDp.roundToInt().coerceIn(90, 560)
    } else {
        widgetItem.heightDp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isResizing) Color(0x88111827) else Color(0x24000000))
            .border(
                width = if (isResizing) 2.dp else 0.5.dp,
                color = if (isResizing) Color(0xFF93C5FD) else Color(0x22FFFFFF),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(6.dp)
    ) {
        if (isResizing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${effectiveHeightDp}dp",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF93C5FD),
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onResizeDeltaDp(-36) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Shorter",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onResizeDeltaDp(+36) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Taller",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Move up",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_down),
                            contentDescription = "Move down",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (pageCount > 1) {
                        IconButton(onClick = onMovePageClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_page_add),
                                contentDescription = "Move to page",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove widget",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onFinishResize, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = "Done resizing",
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (providerInfo == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Widget unavailable",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xCCFFFFFF)
                    )
                    IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(effectiveHeightDp.dp)
            ) {
                val widthDp = maxWidth.value.toInt().coerceAtLeast(100)

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        appWidgetHost.createView(ctx, widgetItem.appWidgetId, providerInfo).apply {
                            setAppWidget(widgetItem.appWidgetId, providerInfo)
                            if (this is LauncherAppWidgetHostView) {
                                onWidgetLongPress = onLongPressWidget
                            }
                        }
                    },
                    update = { hostView ->
                        if (hostView is LauncherAppWidgetHostView) {
                            hostView.onWidgetLongPress = onLongPressWidget
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            hostView.updateAppWidgetSize(
                                Bundle(),
                                listOf(SizeF(widthDp.toFloat(), effectiveHeightDp.toFloat()))
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            hostView.updateAppWidgetSize(
                                Bundle(),
                                widthDp,
                                effectiveHeightDp,
                                widthDp,
                                effectiveHeightDp
                            )
                        }
                    }
                )
            }
        }

        if (isResizing) {
            // Draggable bottom handle for smooth direct resizing
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(widgetItem.id, density) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaDp = dragAmount / density.density
                                liveDragHeightDp = (liveDragHeightDp + deltaDp).coerceIn(90f, 560f)
                            },
                            onDragEnd = {
                                onSetHeightDp(liveDragHeightDp.roundToInt())
                            },
                            onDragCancel = {
                                onSetHeightDp(liveDragHeightDp.roundToInt())
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC93C5FD))
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_resize),
                        contentDescription = "Drag to resize",
                        tint = Color(0xCC93C5FD),
                        modifier = Modifier.size(15.dp)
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
            "Drop to add to $name"
        }
        HoverTarget.TopHomeDropZone -> "Release or move onto Home"
        HoverTarget.TopRemoveZone -> "Release to remove"
        HoverTarget.TopUninstallZone -> "Release to uninstall"
        HoverTarget.BottomCancelZone -> "Release to cancel"
        null -> when (payload) {
            is DragPayload.DrawerFolder -> "Drop on Home to link"
            is DragPayload.DrawerApp -> "Drop on app to fold, or drag up for Home"
            is DragPayload.HomeApp -> "Drop on app to fold, or drag to edges/top"
            is DragPayload.HomeFolder -> "Drag to edges for pages, or top to remove"
        }
    }

    val accentColor = when (hoverTarget) {
        HoverTarget.TopRemoveZone, HoverTarget.TopUninstallZone, HoverTarget.BottomCancelZone -> Color(0xFFFCA5A5)
        is HoverTarget.DrawerApp, is HoverTarget.HomeApp, is HoverTarget.DrawerFolder, is HoverTarget.HomeFolder -> Color(0xFF6EE7B7)
        else -> Color(0xFF93C5FD)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEB111827),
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
                        FolderPreviewIcon(folder, appsByKey, isLinked = true, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = false, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragPreviewLabels(title: String, subtitle: String, accentColor: Color) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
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
