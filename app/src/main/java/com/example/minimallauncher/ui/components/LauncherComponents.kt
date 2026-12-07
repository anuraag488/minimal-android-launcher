package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ClockHeader(modifier: Modifier = Modifier) {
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

    Column(modifier = modifier) {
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

@Composable
fun WidgetHostCard(
    widgetItem: HomeItem.Widget,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isEditMode: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDecreaseHeight: () -> Unit,
    onIncreaseHeight: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val providerInfo = remember(widgetItem.appWidgetId) {
        appWidgetManager.getAppWidgetInfo(widgetItem.appWidgetId)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isEditMode) Color(0x66111827) else Color(0x2E000000))
            .border(
                width = if (isEditMode) 1.dp else 0.5.dp,
                color = if (isEditMode) Color(0xAA93C5FD) else Color(0x26FFFFFF),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(6.dp)
    ) {
        if (isEditMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Widget (${widgetItem.heightDp}dp)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFE5E7EB)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecreaseHeight, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Shorter",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onIncreaseHeight, modifier = Modifier.size(32.dp)) {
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
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remove widget",
                            tint = Color(0xFFFCA5A5),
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
                    .height(96.dp),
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
                    .height(widgetItem.heightDp.dp)
            ) {
                val widthDp = maxWidth.value.toInt().coerceAtLeast(100)
                val heightDp = widgetItem.heightDp

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        appWidgetHost.createView(ctx, widgetItem.appWidgetId, providerInfo).apply {
                            setAppWidget(widgetItem.appWidgetId, providerInfo)
                        }
                    },
                    update = { hostView ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            hostView.updateAppWidgetSize(
                                Bundle(),
                                listOf(SizeF(widthDp.toFloat(), heightDp.toFloat()))
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            hostView.updateAppWidgetSize(
                                Bundle(),
                                widthDp,
                                heightDp,
                                widthDp,
                                heightDp
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun DragFloatingPreview(
    payload: DragPayload,
    folders: Map<String, LauncherFolder>,
    appsByKey: Map<String, AppInfo>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE61F2937),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.5.dp, Color(0xFF93C5FD), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (payload) {
                is DragPayload.DrawerFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = true,
                            size = 42.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Drop on Home to link",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
                is DragPayload.DrawerApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Drop on Home to pin",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }
        }
    }
}
