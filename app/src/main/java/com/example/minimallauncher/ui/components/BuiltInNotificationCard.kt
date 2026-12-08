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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.service.ActiveNotificationItem
import com.example.minimallauncher.service.NotificationActionItem
import com.example.minimallauncher.service.NotificationMessageItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Built-in Home Screen Notification Widget component.
 * - Shows complete notification text, media controls pinned at top, and inline Direct Reply.
 * - Supports dynamic height (up to a configurable max height) or fixed sub-grid sizing.
 * - Supports toggling swipe-to-dismiss and placing the close button on either left or right.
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
    dynamicHeight: Boolean,
    maxHeightDp: Dp,
    swipeToCancelEnabled: Boolean,
    closeButtonOnLeft: Boolean,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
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

    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val useDynamicSizing = dynamicHeight && !isResizing

    val cardSizeModifier = if (useDynamicSizing) {
        modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp)
    } else {
        modifier.fillMaxSize()
    }

    Box(
        modifier = cardSizeModifier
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
        Column(
            modifier = if (useDynamicSizing) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
        ) {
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
                        modifier = if (useDynamicSizing) {
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        }.combinedClickable(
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
                        modifier = if (useDynamicSizing) {
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        }.combinedClickable(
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

                useDynamicSizing -> {
                    // Dynamic wrap-content height up to maxHeightDp, scrolling cleanly once capped
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        notifications.forEach { notif ->
                            key(notif.key) {
                                SwipeableNotificationRow(
                                    notification = notif,
                                    swipeToCancelEnabled = swipeToCancelEnabled,
                                    closeButtonOnLeft = closeButtonOnLeft,
                                    onOpen = { onOpenNotification(notif) },
                                    onTriggerAction = { action -> onTriggerAction(notif, action) },
                                    onSendDirectReply = { action, replyText, fromChoice ->
                                        onSendDirectReply(notif, action, replyText, fromChoice)
                                    },
                                    onDismiss = { onDismissNotification(notif.key) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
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
                                swipeToCancelEnabled = swipeToCancelEnabled,
                                closeButtonOnLeft = closeButtonOnLeft,
                                onOpen = { onOpenNotification(notif) },
                                onTriggerAction = { action -> onTriggerAction(notif, action) },
                                onSendDirectReply = { action, replyText, fromChoice ->
                                    onSendDirectReply(notif, action, replyText, fromChoice)
                                },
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
    swipeToCancelEnabled: Boolean,
    closeButtonOnLeft: Boolean,
    onOpen: () -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit,
    onSendDirectReply: (NotificationActionItem, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember(notification.key) { Animatable(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(300f) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    var activeReplyActionIndex by remember(notification.key) { mutableStateOf<Int?>(null) }
    var replyDraft by remember(notification.key) { mutableStateOf("") }

    val timeLabel = remember(notification.postTime) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notification.postTime))
    }

    val allowSwipe = swipeToCancelEnabled && notification.isClearable
    val swipeProgress = if (allowSwipe) {
        (abs(offsetX.value) / (rowWidthPx * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    val rowBackground = if (notification.isMedia) Color(0xCC172554) else Color(0xB81E293B)
    val rowBorder = if (notification.isMedia) Color(0x6693C5FD) else Color(0x28FFFFFF)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (allowSwipe && abs(offsetX.value) > 4f) {
                    Color(0xCCDC2626).copy(alpha = 0.25f + 0.65f * swipeProgress)
                } else {
                    Color.Transparent
                }
            )
    ) {
        if (allowSwipe && abs(offsetX.value) > 12f) {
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
                .offset { IntOffset(if (allowSwipe) offsetX.value.roundToInt() else 0, 0) }
                .alpha(1f - 0.35f * swipeProgress)
                .clip(RoundedCornerShape(14.dp))
                .background(rowBackground)
                .border(0.75.dp, rowBorder, RoundedCornerShape(14.dp))
                .then(
                    if (allowSwipe) {
                        Modifier.pointerInput(notification.key, allowSwipe) {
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
                if (notification.isClearable && closeButtonOnLeft) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Cancel notification",
                            tint = Color(0xBBFFFFFF),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (notification.conversationAvatar != null) {
                    Box(modifier = Modifier.size(26.dp)) {
                        Image(
                            bitmap = notification.conversationAvatar,
                            contentDescription = notification.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(0.75.dp, Color(0x44FFFFFF), CircleShape)
                        )
                        if (notification.appIcon != null) {
                            Image(
                                bitmap = notification.appIcon,
                                contentDescription = notification.appName,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0F172A))
                                    .border(0.75.dp, Color(0xFF0F172A), CircleShape)
                            )
                        }
                    }
                } else if (notification.appIcon != null) {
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

                if (notification.isMedia) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x552563EB))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Media",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFBFDBFE)
                        )
                    }
                } else if (notification.messages.isNotEmpty()) {
                    val countBadge = when {
                        notification.isGroupConversation && notification.messages.size > 1 ->
                            "Group • ${notification.messages.size}"
                        notification.isGroupConversation -> "Group"
                        notification.messages.size > 1 -> "${notification.messages.size} msgs"
                        else -> null
                    }
                    if (countBadge != null) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x442563EB))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = countBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBFDBFE)
                            )
                        }
                    }
                }

                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0x80FFFFFF)
                )

                if (notification.isClearable && !closeButtonOnLeft) {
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

            // Complete title & either structured MessagingStyle thread or plain text body
            Text(
                text = notification.title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )

            if (notification.messages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(5.dp))
                MessagingConversationSection(
                    notificationKey = notification.key,
                    conversationTitle = notification.title,
                    isGroupConversation = notification.isGroupConversation,
                    messages = notification.messages
                )
            } else if (notification.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xDDFFFFFF)
                )
            }

            if (notification.actions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    notification.actions.forEachIndexed { idx, action ->
                        val isReplyOpen = activeReplyActionIndex == idx
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isReplyOpen) Color(0x992563EB) else Color(0x442563EB))
                                .border(
                                    0.75.dp,
                                    if (isReplyOpen) Color.White else Color(0x8893C5FD),
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    if (action.hasRemoteInput) {
                                        activeReplyActionIndex = if (isReplyOpen) null else idx
                                    } else {
                                        onTriggerAction(action)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (action.icon != null) {
                                Image(
                                    bitmap = action.icon,
                                    contentDescription = action.title.ifEmpty { "Action" },
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (action.title.isNotEmpty()) {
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

            // Inline Direct Reply composer when user taps a reply action
            val replyAction = activeReplyActionIndex?.let { notification.actions.getOrNull(it) }
            if (replyAction != null && replyAction.hasRemoteInput) {
                Spacer(modifier = Modifier.height(8.dp))

                if (replyAction.replyChoices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        replyAction.replyChoices.forEach { choice ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x55334155))
                                    .border(0.75.dp, Color(0x6693C5FD), RoundedCornerShape(999.dp))
                                    .clickable {
                                        activeReplyActionIndex = null
                                        replyDraft = ""
                                        onSendDirectReply(replyAction, choice, true)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = choice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val submitReply = {
                    val trimmed = replyDraft.trim()
                    if (trimmed.isNotEmpty()) {
                        activeReplyActionIndex = null
                        replyDraft = ""
                        onSendDirectReply(replyAction, trimmed, false)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(
                                text = replyAction.replyPlaceholder ?: "Write a reply…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0x88FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitReply() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0x660F172A),
                            unfocusedContainerColor = Color(0x440F172A),
                            focusedBorderColor = Color(0xFF93C5FD),
                            unfocusedBorderColor = Color(0x44FFFFFF),
                            cursorColor = Color.White
                        )
                    )

                    IconButton(
                        onClick = submitReply,
                        enabled = replyDraft.isNotBlank(),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (replyDraft.isNotBlank()) Color(0xFF2563EB) else Color(0x33FFFFFF))
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_send),
                            contentDescription = "Send reply",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            activeReplyActionIndex = null
                            replyDraft = ""
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Cancel reply",
                            tint = Color(0xBBFFFFFF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
private const val COLLAPSED_MESSAGE_LIMIT = 4

private val SenderAccentPalette = listOf(
    Color(0xFF93C5FD),
    Color(0xFF6EE7B7),
    Color(0xFFFCD34D),
    Color(0xFFC4B5FD),
    Color(0xFFFDA4AF),
    Color(0xFF67E8F9),
    Color(0xFFFDBA74)
)

private fun senderAccentColor(senderName: String): Color {
    if (senderName.isBlank()) return Color(0xFF93C5FD)
    val idx = (senderName.lowercase().hashCode() and 0x7fffffff) % SenderAccentPalette.size
    return SenderAccentPalette[idx]
}

@Composable
private fun MessagingConversationSection(
    notificationKey: String,
    conversationTitle: String,
    isGroupConversation: Boolean,
    messages: List<NotificationMessageItem>
) {
    var expanded by remember(notificationKey) { mutableStateOf(false) }
    val hiddenCount = (messages.size - COLLAPSED_MESSAGE_LIMIT).coerceAtLeast(0)
    val visibleMessages = if (expanded || hiddenCount == 0) {
        messages
    } else {
        messages.takeLast(COLLAPSED_MESSAGE_LIMIT)
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (hiddenCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x44334155))
                    .border(0.75.dp, Color(0x4493C5FD), RoundedCornerShape(999.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (expanded) {
                        "Show fewer messages"
                    } else {
                        "Show $hiddenCount earlier message${if (hiddenCount == 1) "" else "s"}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFBFDBFE)
                )
            }
        }

        visibleMessages.forEachIndexed { index, msg ->
            key(msg.id) {
                val prev = visibleMessages.getOrNull(index - 1)
                val next = visibleMessages.getOrNull(index + 1)

                val isContinuation = prev != null &&
                    prev.isFromSelf == msg.isFromSelf &&
                    prev.senderName.equals(msg.senderName, ignoreCase = true)

                val isLastInRun = next == null ||
                    next.isFromSelf != msg.isFromSelf ||
                    !next.senderName.equals(msg.senderName, ignoreCase = true)

                val msgTimeText = remember(msg.timestamp) {
                    if (msg.timestamp > 0L) timeFormatter.format(Date(msg.timestamp)) else ""
                }
                val nextTimeText = remember(next?.timestamp) {
                    val ts = next?.timestamp ?: 0L
                    if (ts > 0L) timeFormatter.format(Date(ts)) else ""
                }
                val showTimestamp = msgTimeText.isNotEmpty() && (isLastInRun || msgTimeText != nextTimeText)

                val showSenderHeader = !isContinuation && when {
                    msg.isFromSelf -> true
                    isGroupConversation -> msg.senderName.isNotEmpty()
                    else -> msg.senderName.isNotEmpty() &&
                        !msg.senderName.equals(conversationTitle, ignoreCase = true)
                }

                if (msg.isFromSelf) {
                    // Outgoing / self message bubble (right-aligned)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 12.dp,
                                        topEnd = if (isContinuation) 6.dp else 12.dp,
                                        bottomStart = 12.dp,
                                        bottomEnd = 4.dp
                                    )
                                )
                                .background(Color(0x551D4ED8))
                                .border(
                                    0.75.dp,
                                    Color(0x5593C5FD),
                                    RoundedCornerShape(
                                        topStart = 12.dp,
                                        topEnd = if (isContinuation) 6.dp else 12.dp,
                                        bottomStart = 12.dp,
                                        bottomEnd = 4.dp
                                    )
                                )
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            if (showSenderHeader) {
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBFDBFE),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                            MessageBubbleBody(
                                message = msg,
                                timestampText = if (showTimestamp) msgTimeText else null,
                                alignEnd = true
                            )
                        }
                    }
                } else {
                    // Incoming message bubble (left-aligned, optional sender avatar in group chats)
                    val accent = remember(msg.senderName) { senderAccentColor(msg.senderName) }
                    val bubbleShape = RoundedCornerShape(
                        topStart = if (isContinuation) 6.dp else 4.dp,
                        topEnd = 12.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (isGroupConversation) {
                            if (!isContinuation) {
                                if (msg.senderAvatar != null) {
                                    Image(
                                        bitmap = msg.senderAvatar,
                                        contentDescription = msg.senderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.25f))
                                            .border(0.75.dp, accent.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = msg.senderName.take(1).uppercase().ifEmpty { "?" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Column(
                            modifier = Modifier
                                .clip(bubbleShape)
                                .background(Color(0x660F172A))
                                .border(0.75.dp, Color(0x24FFFFFF), bubbleShape)
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            if (showSenderHeader) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                            MessageBubbleBody(
                                message = msg,
                                timestampText = if (showTimestamp) msgTimeText else null,
                                alignEnd = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleBody(
    message: NotificationMessageItem,
    timestampText: String?,
    alignEnd: Boolean
) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        if (message.attachmentPreview != null) {
            Image(
                bitmap = message.attachmentPreview,
                contentDescription = message.attachmentLabel ?: "Attachment",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp, max = 128.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            if (message.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        } else if (message.attachmentLabel != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x3393C5FD))
                    .border(0.5.dp, Color(0x5593C5FD), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = message.attachmentLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFDBEAFE)
                )
            }
            if (message.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
            }
        }

        if (message.text.isNotEmpty()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xEEFFFFFF)
            )
        }

        if (!timestampText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x73FFFFFF)
            )
        }
    }
}
