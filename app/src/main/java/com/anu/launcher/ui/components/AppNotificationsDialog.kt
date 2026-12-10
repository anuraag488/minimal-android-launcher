package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

@Composable
fun AppNotificationsPreviewDialog(
    app: AppInfo,
    notifications: List<ActiveNotificationItem>,
    iconShape: IconShapeOption,
    swipeLeftAction: NotificationSwipeAction,
    swipeRightAction: NotificationSwipeAction,
    defaultSnoozeMinutes: Int,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    onDismiss: () -> Unit,
    onLaunchApp: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSnoozeNotification: (String, Int) -> Unit,
    onClearAllForApp: () -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var menuNotification by remember(app.packageName) { mutableStateOf<ActiveNotificationItem?>(null) }
    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val safeRadius = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val rowCornerRadius = (safeRadius * 0.72f).roundToInt().coerceIn(0, safeRadius).dp

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.82f
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    AppIconImage(
                        app = app,
                        size = 38.dp,
                        iconShape = iconShape,
                        showNotificationBadge = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (notifications.isEmpty()) {
                                "No active notifications"
                            } else {
                                "${notifications.size} active notification${if (notifications.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                if (clearableCount > 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.primaryContainer)
                            .clickable(onClick = onClearAllForApp)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Clear all",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            HorizontalDivider(color = palette.divider)

            // Notifications list
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All notifications cleared",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 440.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = notifications,
                        key = { it.key }
                    ) { notif ->
                        SwipeableNotificationRow(
                            notification = notif,
                            swipeLeftAction = swipeLeftAction,
                            swipeRightAction = swipeRightAction,
                            defaultSnoozeMinutes = defaultSnoozeMinutes,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            cardCornerRadius = rowCornerRadius,
                            onOpen = {
                                onDismiss()
                                onOpenNotification(notif)
                            },
                            onTriggerAction = { action -> onTriggerAction(notif, action) },
                            onSendDirectReply = { action, replyText, fromChoice ->
                                onSendDirectReply(notif, action, replyText, fromChoice)
                            },
                            onDismiss = { onDismissNotification(notif.key) },
                            onSnooze = { mins -> onSnoozeNotification(notif.key, mins) },
                            onLongPress = { menuNotification = notif }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.divider)

            // Sticky bottom Launch App button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onLaunchApp()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text(
                        text = "Launch ${app.label}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    menuNotification?.let { selected ->
        val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
        NotificationItemOptionsDialog(
            notification = liveSelected,
            onDismiss = { menuNotification = null },
            onOpenNotification = {
                menuNotification = null
                onDismiss()
                onOpenNotification(liveSelected)
            },
            onDismissNotification = {
                menuNotification = null
                onDismissNotification(liveSelected.key)
            },
            onCreateRule = {
                menuNotification = null
                onDismiss()
                onCreateRuleFromNotification(liveSelected)
            },
            onResizeWidget = null
        )
    }
}

@Composable
fun AllNotificationsPreviewDialog(
    notifications: List<ActiveNotificationItem>,
    hasNotificationAccess: Boolean,
    swipeLeftAction: NotificationSwipeAction,
    swipeRightAction: NotificationSwipeAction,
    defaultSnoozeMinutes: Int,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int,
    onDismiss: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSnoozeNotification: (String, Int) -> Unit,
    onClearAllClearable: () -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit,
    onOpenNotificationRules: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    var menuNotification by remember { mutableStateOf<ActiveNotificationItem?>(null) }
    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val safeRadius = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val rowCornerRadius = (safeRadius * 0.72f).roundToInt().coerceIn(0, safeRadius).dp

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.85f
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !hasNotificationAccess -> "Notification access required"
                                notifications.isEmpty() -> "No active notifications"
                                else -> "${notifications.size} active notification${if (notifications.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                if (clearableCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.primaryContainer)
                            .clickable(onClick = onClearAllClearable)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Clear all",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            HorizontalDivider(color = palette.divider)

            if (!hasNotificationAccess) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Grant Notification Access to preview and manage all notifications here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRequestNotificationAccess,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        )
                    ) {
                        Text("Enable Notification Access")
                    }
                }
            } else if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No active notifications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = notifications,
                        key = { it.key }
                    ) { notif ->
                        SwipeableNotificationRow(
                            notification = notif,
                            swipeLeftAction = swipeLeftAction,
                            swipeRightAction = swipeRightAction,
                            defaultSnoozeMinutes = defaultSnoozeMinutes,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            cardCornerRadius = rowCornerRadius,
                            onOpen = {
                                onDismiss()
                                onOpenNotification(notif)
                            },
                            onTriggerAction = { action -> onTriggerAction(notif, action) },
                            onSendDirectReply = { action, replyText, fromChoice ->
                                onSendDirectReply(notif, action, replyText, fromChoice)
                            },
                            onDismiss = { onDismissNotification(notif.key) },
                            onSnooze = { mins -> onSnoozeNotification(notif.key, mins) },
                            onLongPress = { menuNotification = notif }
                        )
                    }
                }
            }

            if (onOpenNotificationRules != null) {
                HorizontalDivider(color = palette.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpenNotificationRules) {
                        Icon(
                            painter = painterResource(R.drawable.ic_rule),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notification rules", color = palette.primary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Done", color = palette.textSecondary)
                    }
                }
            }
        }
    }

    menuNotification?.let { selected ->
        val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
        NotificationItemOptionsDialog(
            notification = liveSelected,
            onDismiss = { menuNotification = null },
            onOpenNotification = {
                menuNotification = null
                onDismiss()
                onOpenNotification(liveSelected)
            },
            onDismissNotification = {
                menuNotification = null
                onDismissNotification(liveSelected.key)
            },
            onCreateRule = {
                menuNotification = null
                onDismiss()
                onCreateRuleFromNotification(liveSelected)
            },
            onResizeWidget = null
        )
    }
}
