package com.anu.launcher.feature.notifications
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.PickerStatusPlaceholder

import com.anu.launcher.ui.theme.PillShape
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun AppNotificationsPreviewDialog(
    app: AppInfo,
    notifications: List<ActiveNotificationItem>,
    iconShape: IconShapeOption,
    rowConfig: NotificationRowDisplayConfig,
    onDismiss: () -> Unit,
    onLaunchApp: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onSnoozeNotification: (String, Int) -> Unit,
    onClearAllForApp: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    var menuNotification by remember(app.packageName) { mutableStateOf<ActiveNotificationItem?>(null) }
    LaunchedEffect(notifications) {
        val currentMenu = menuNotification
        if (currentMenu != null && notifications.none { it.key == currentMenu.key }) {
            menuNotification = null
        }
    }
    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val rowCornerRadius = rowConfig.rowCornerRadius

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                            .clip(PillShape)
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

                CompactIconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            HorizontalDivider(color = palette.divider)

            if (notifications.isEmpty()) {
                PickerStatusPlaceholder(message = "All notifications cleared", height = 96.dp)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = notifications, key = { it.key }, contentType = { "app_notif" }) { notif ->
                        SwipeableNotificationRow(
                            notification = notif,
                            swipeLeftAction = rowConfig.swipeLeftAction,
                            swipeRightAction = rowConfig.swipeRightAction,
                            defaultSnoozeMinutes = rowConfig.defaultSnoozeMinutes,
                            showCloseButton = rowConfig.showCloseButton,
                            closeButtonOnLeft = rowConfig.closeButtonOnLeft,
                            cardCornerRadius = rowCornerRadius,
                            onOpen = {
                                onDismiss()
                                onOpenNotification(notif)
                            },
                            onTriggerAction = { action -> dispatch(LauncherCommand.TriggerNotificationAction(notif, action)) },
                            onSendDirectReply = { action, replyText, fromChoice ->
                                dispatch(LauncherCommand.SendDirectReply(notif, action, replyText, fromChoice))
                            },
                            onDismiss = { dispatch(LauncherCommand.DismissNotification(notif.key)) },
                            onSnooze = { mins -> onSnoozeNotification(notif.key, mins) },
                            onLongPress = { menuNotification = notif }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.divider)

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
                    shape = MaterialTheme.shapes.medium,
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
                dispatch(LauncherCommand.DismissNotification(liveSelected.key))
            },
            onCreateRule = {
                menuNotification = null
                onDismiss()
                dispatch(LauncherCommand.CreateRuleFromNotification(liveSelected))
            },
            onResizeWidget = null
        )
    }
}
