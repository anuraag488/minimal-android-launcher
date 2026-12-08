package com.example.minimallauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.service.ActiveNotificationItem
import com.example.minimallauncher.service.NotificationActionItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Built-in Home Screen Notification Widget component.
 * - Shows active notifications with app icon, title, message, timestamp, and action buttons.
 * - Swipe left or right on any clearable notification to dismiss it.
 * - Long-press the header to move across the grid/pages or drag the bottom-right corner handle to resize.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInNotificationCard(
    item: HomeItem.NotificationCard,
    pageIndex: Int,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeNotificationCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    var barRootPos by remember { mutableStateOf(Offset.Zero) }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)
    val latestResizeSpan by rememberUpdatedState(onResizeSpan)

    val clearableCount = remember(notifications) { notifications.count { it.isClearable } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isResizing) Color(0xCC0F172A) else Color(0x990F172A))
            .border(
                width = if (isResizing) 2.dp else 1.dp,
                color = if (isResizing) Color(0xFF93C5FD) else Color(0x33FFFFFF),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Card Header (long-press to resize/move; drag grip when in resize mode)
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { barRootPos = it.positionInRoot() }
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x991F2937))
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val cur = latestItem
                                    latestStartDrag(
                                        DragPayload.HomeNotificationCard(
                                            itemId = cur.id,
                                            colSpan = cur.colSpan,
                                            rowSpan = cur.rowSpan,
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
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(item.colSpan - 1, item.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(item.colSpan + 1, item.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(item.colSpan, item.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(item.colSpan, item.rowSpan + 1) }
                        IconButton(onClick = onRemoveCard, modifier = Modifier.size(26.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove notification widget",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onFinishResize, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = Color(0xFF6EE7B7),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = onLongPressCard
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasNotificationAccess && notifications.isNotEmpty()) {
                                "${stringResource(R.string.notifications_title)} (${notifications.size})"
                            } else {
                                stringResource(R.string.notifications_title)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (hasNotificationAccess && clearableCount > 0) {
                        TextButton(
                            onClick = onClearAllClearable,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text(
                                text = "Clear all",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Card Body
            when {
                !hasNotificationAccess -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = onRequestNotificationAccess,
                                onLongClick = onLongPressCard
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "Grant Notification Access to show live notifications here",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xCCFFFFFF)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onRequestNotificationAccess,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF2563EB),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Enable Access", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                notifications.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = onLongPressCard
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (hiddenOngoingCount > 0) {
                                "No clearable notifications ($hiddenOngoingCount ongoing hidden)"
                            } else {
                                "No active notifications"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0x99FFFFFF)
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(
                            items = notifications,
                            key = { it.key }
                        ) { notif ->
                            SwipeableNotificationRow(
                                notification = notif,
                                onOpen = { onOpenNotification(notif) },
                                onTriggerAction = { action -> onTriggerAction(notif, action) },
                                onDismiss = { onDismissNotification(notif.key) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom-right corner resize handle when resizing is active
        if (isResizing) {
            var accumX by remember(item.id) { mutableFloatStateOf(0f) }
            var accumY by remember(item.id) { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xEE2563EB))
                    .border(1.5.dp, Color.White, CircleShape)
                    .pointerInput(item.id, subCellWidthPx, subCellHeightPx) {
                        detectDragGestures(
                            onDragStart = {
                                accumX = 0f
                                accumY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                accumX += dragAmount.x
                                accumY += dragAmount.y
                                val stepX = (subCellWidthPx * 0.85f).coerceAtLeast(24f)
                                val stepY = (subCellHeightPx * 0.85f).coerceAtLeast(24f)

                                var dCol = 0
                                var dRow = 0
                                if (accumX >= stepX) {
                                    dCol = 1
                                    accumX = 0f
                                } else if (accumX <= -stepX) {
                                    dCol = -1
                                    accumX = 0f
                                }
                                if (accumY >= stepY) {
                                    dRow = 1
                                    accumY = 0f
                                } else if (accumY <= -stepY) {
                                    dRow = -1
                                    accumY = 0f
                                }

                                if (dCol != 0 || dRow != 0) {
                                    val cur = latestItem
                                    latestResizeSpan(cur.colSpan + dCol, cur.rowSpan + dRow)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_resize),
                    contentDescription = "Drag to resize",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SwipeableNotificationRow(
    notification: ActiveNotificationItem,
    onOpen: () -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember(notification.key) { Animatable(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(300f) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    val timeLabel = remember(notification.postTime) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notification.postTime))
    }

    val swipeProgress = (abs(offsetX.value) / (rowWidthPx * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (notification.isClearable && abs(offsetX.value) > 4f) {
                    Color(0xCCDC2626).copy(alpha = 0.25f + 0.65f * swipeProgress)
                } else {
                    Color.Transparent
                }
            )
    ) {
        if (notification.isClearable && abs(offsetX.value) > 12f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (offsetX.value > 0f) Arrangement.Start else Arrangement.End
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "Dismiss",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .alpha(1f - 0.35f * swipeProgress)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xB81E293B))
                .border(0.5.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                .then(
                    if (notification.isClearable) {
                        Modifier.pointerInput(notification.key) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        offsetX.snapTo(offsetX.value + dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    val threshold = (rowWidthPx * 0.32f).coerceAtLeast(90f)
                                    if (abs(offsetX.value) >= threshold) {
                                        scope.launch {
                                            val target = if (offsetX.value > 0f) rowWidthPx else -rowWidthPx
                                            offsetX.animateTo(target, tween(140))
                                            latestOnDismiss()
                                        }
                                    } else {
                                        scope.launch {
                                            offsetX.animateTo(0f, tween(160))
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetX.animateTo(0f, tween(160)) }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onOpen)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (notification.appIcon != null) {
                    Image(
                        bitmap = notification.appIcon,
                        contentDescription = notification.appName,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = notification.appName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xB3FFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0x80FFFFFF)
                )

                if (notification.isClearable) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Cancel notification",
                            tint = Color(0x99FFFFFF),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = notification.title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (notification.text.isNotEmpty()) {
                Text(
                    text = notification.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xCCFFFFFF),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (notification.actions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    notification.actions.forEach { action ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x442563EB))
                                .border(0.75.dp, Color(0x8893C5FD), RoundedCornerShape(999.dp))
                                .clickable { onTriggerAction(action) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE0F2FE),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
