package com.anu.launcher.feature.notifications
import com.anu.launcher.data.SnoozedNotificationEntry
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.PickerStatusPlaceholder
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.core.ui.rememberLauncherIconShape
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.data.NotificationSnoozeStore

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.NotificationWidgetConfig

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.service.NotificationHub

private enum class NotificationHistoryFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DISMISSED("Dismissed"),
    RULE_MATCHED("Rules")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotificationHistoryDialog(
    entries: List<NotificationHistoryEntry>,
    historyEnabled: Boolean,
    appIconByPackage: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onOpenAppPackage: (String) -> Unit,
    onCreateRuleFromEntry: (NotificationHistoryEntry) -> Unit = {},
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onCopiedToast: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val searchState = rememberTextFieldState()
    val search = searchState.text.toString()
    var filter by remember { mutableStateOf(NotificationHistoryFilter.ALL) }
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(search) { confirmClear = false }
    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3_000L)
            confirmClear = false
        }
    }
    var menuEntry by remember { mutableStateOf<NotificationHistoryEntry?>(null) }

    val filterCounts = remember(entries) {
        var active = 0
        var dismissed = 0
        var ruleMatched = 0
        entries.forEach { e ->
            if (e.dismissed) dismissed++ else active++
            if (!e.matchedRuleName.isNullOrBlank()) ruleMatched++
        }
        mapOf(
            NotificationHistoryFilter.ALL to entries.size,
            NotificationHistoryFilter.ACTIVE to active,
            NotificationHistoryFilter.DISMISSED to dismissed,
            NotificationHistoryFilter.RULE_MATCHED to ruleMatched
        )
    }

    val filteredEntries = remember(entries, search, filter) {
        val q = search.trim()
        entries.filter { entry ->
            val matchesStatus = when (filter) {
                NotificationHistoryFilter.ALL -> true
                NotificationHistoryFilter.ACTIVE -> !entry.dismissed
                NotificationHistoryFilter.DISMISSED -> entry.dismissed
                NotificationHistoryFilter.RULE_MATCHED -> !entry.matchedRuleName.isNullOrBlank()
            }
            if (!matchesStatus) return@filter false
            if (q.isEmpty()) true
            else entry.appName.contains(q, ignoreCase = true) ||
                entry.title.contains(q, ignoreCase = true) ||
                entry.text.contains(q, ignoreCase = true) ||
                (entry.matchedRuleName?.contains(q, ignoreCase = true) == true) ||
                (entry.matchedRuleActions?.contains(q, ignoreCase = true) == true)
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            NotificationSheetIconHeader(
                iconRes = R.drawable.ic_history,
                title = "Notification History",
                subtitle = if (historyEnabled) {
                    "${entries.size} saved • Hold for options"
                } else {
                    "Recording paused in Settings"
                },
                subtitleColor = if (historyEnabled) palette.textMuted else palette.warning,
                trailingActions = if (entries.isNotEmpty()) {
                    {
                        TextButton(
                            onClick = {
                                if (confirmClear) {
                                    confirmClear = false
                                    onClearAll()
                                } else {
                                    confirmClear = true
                                }
                            }
                        ) {
                            Text(
                                text = if (confirmClear) "Confirm clear?" else "Clear all",
                                color = palette.danger,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                } else {
                    null
                },
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                state = searchState,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.medium,
                colors = launcherOutlinedTextFieldColors(),
                placeholder = { Text("Search app, title, or message…") },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchState.clearText() }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationHistoryFilter.entries.forEach { option ->
                    val selected = filter == option
                    val count = filterCounts[option] ?: 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.primary else palette.borderSubtle,
                                shape = MaterialTheme.shapes.medium
                            )
                            .clickable {
                                filter = option
                                confirmClear = false
                            }
                            .padding(vertical = 7.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${option.label} ($count)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            entries.isEmpty() && !historyEnabled -> "Notification history recording is turned off in Settings."
                            entries.isEmpty() -> "No notification history recorded yet."
                            else -> "No matching notifications."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                val dialogNowMillis = remember(filteredEntries) { System.currentTimeMillis() }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = filteredEntries,
                        key = { it.id },
                        contentType = { "history_entry" }
                    ) { entry ->
                        val relTime = remember(entry.postTime, dialogNowMillis) {
                            if (entry.postTime > 0L) {
                                DateUtils.getRelativeTimeSpanString(
                                    entry.postTime,
                                    dialogNowMillis,
                                    DateUtils.MINUTE_IN_MILLIS,
                                    DateUtils.FORMAT_ABBREV_RELATIVE
                                ).toString()
                            } else {
                                ""
                            }
                        }
                        val appIcon = appIconByPackage[entry.packageName]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                                .combinedClickable(
                                    onClick = {
                                        onDismiss()
                                        onOpenAppPackage(entry.packageName)
                                    },
                                    onLongClick = {
                                        confirmClear = false
                                        menuEntry = entry
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon,
                                        contentDescription = entry.appName,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(rememberLauncherIconShape())
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_notifications),
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = entry.appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (relTime.isNotEmpty()) {
                                    Text(
                                        text = relTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textHint
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(if (entry.dismissed) palette.cardSurfaceElevated else palette.primaryContainer)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (entry.dismissed) "Dismissed" else "Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (entry.dismissed) palette.textMuted else palette.onPrimaryContainer
                                    )
                                }
                            }
                            if (entry.title.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                            }
                            if (entry.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (!entry.matchedRuleName.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .background(palette.primaryContainer.copy(alpha = 0.6f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_rule),
                                        contentDescription = null,
                                        tint = palette.onPrimaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    val ruleTag = if (!entry.matchedRuleActions.isNullOrBlank()) {
                                        "${entry.matchedRuleName} • ${entry.matchedRuleActions}"
                                    } else {
                                        entry.matchedRuleName
                                    }
                                    Text(
                                        text = ruleTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.done), fontWeight = FontWeight.SemiBold, color = palette.primary)
                }
            }
        }
    }

    menuEntry?.let { selected ->
        NotificationHistoryEntryOptionsDialog(
            entry = selected,
            appIcon = appIconByPackage[selected.packageName],
            onDismiss = { menuEntry = null },
            onOpenApp = {
                menuEntry = null
                onDismiss()
                onOpenAppPackage(selected.packageName)
            },
            onCreateRule = {
                menuEntry = null
                onDismiss()
                onCreateRuleFromEntry(selected)
            },
            onDeleteEntry = {
                menuEntry = null
                onDeleteEntry(selected.id)
            },
            onCopiedToast = onCopiedToast
        )
    }
}

@Composable
private fun NotificationHistoryEntryOptionsDialog(
    entry: NotificationHistoryEntry,
    appIcon: ImageBitmap?,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onCreateRule: () -> Unit,
    onDeleteEntry: () -> Unit,
    onCopiedToast: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val is24Hour = LocalIs24HourFormat.current
    val timeLabel = remember(entry.postTime, is24Hour) {
        if (entry.postTime > 0L) {
            CalendarRepository.formatLocalMonthDayTime(entry.postTime, is24Hour)
        } else {
            ""
        }
    }
    val statusLabel = remember(entry.dismissed, entry.dismissedAtMillis, is24Hour) {
        if (!entry.dismissed) {
            "Active"
        } else {
            val ts = entry.dismissedAtMillis
            if (ts != null && ts > 0L) {
                "Dismissed ${CalendarRepository.formatLocalTime(ts, is24Hour)}"
            } else {
                "Dismissed"
            }
        }
    }
    val subtitle = buildList {
        add(entry.appName)
        if (timeLabel.isNotEmpty()) add(timeLabel)
        add(statusLabel)
    }.joinToString(" • ")

    NotificationOptionsSheetBase(
        titleText = entry.title.trim(),
        appName = entry.appName,
        subtitle = subtitle,
        bodyText = entry.text.trim(),
        bodyMaxLines = 4,
        packageName = entry.packageName,
        channelId = entry.channelId,
        channelName = entry.channelName,
        primaryOpenLabel = "Open app",
        headerIcon = {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = entry.appName,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(rememberLauncherIconShape())
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        extraBadge = if (!entry.matchedRuleName.isNullOrBlank()) {
            {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(palette.primaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_rule),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    val ruleTag = if (!entry.matchedRuleActions.isNullOrBlank()) {
                        "${entry.matchedRuleName} • ${entry.matchedRuleActions}"
                    } else {
                        entry.matchedRuleName
                    }
                    Text(
                        text = ruleTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            null
        },
        onDismiss = onDismiss,
        onPrimaryOpen = onOpenApp,
        onCreateRule = onCreateRule,
        dismissActionLabel = if (!entry.dismissed) "Dismiss active notification" else null,
        dismissActionIconRes = R.drawable.ic_close,
        onDismissNotification = if (!entry.dismissed) {
            {
                NotificationHub.dismiss(entry.notificationKey)
                onDismiss()
            }
        } else {
            null
        },
        deleteActionLabel = "Delete from history",
        onDeleteAction = onDeleteEntry,
        onCopiedToast = onCopiedToast
    )
}

/**
 * Full All-Notifications preview sheet with live swipe actions, direct reply, Clear all,
 * Rules, and a quick History button in the header.
 */
@Composable
fun AllNotificationsSheetDialog(
    notifications: List<ActiveNotificationItem>,
    hasNotificationAccess: Boolean,
    rowConfig: NotificationRowDisplayConfig,
    onDismiss: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onSnoozeNotification: (String, Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3_000L)
            confirmClear = false
        }
    }
    var menuNotification by remember { mutableStateOf<ActiveNotificationItem?>(null) }
    LaunchedEffect(notifications) {
        if (notifications.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(notifications)
        }
    }

    val cardRadius = rowConfig.rowCornerRadius
    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    fun dismissAndDispatch(cmd: LauncherCommand) {
        confirmClear = false
        onDismiss()
        dispatch(cmd)
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            NotificationSheetIconHeader(
                iconRes = R.drawable.ic_notifications,
                title = if (notifications.isNotEmpty()) {
                    "${stringResource(R.string.notifications_title)} (${notifications.size})"
                } else {
                    stringResource(R.string.notifications_title)
                },
                subtitle = if (hasNotificationAccess) {
                    if (notifications.isEmpty()) "All caught up" else "Live active notifications"
                } else {
                    "Notification access required"
                },
                trailingActions = {
                    IconButton(
                        onClick = { dismissAndDispatch(LauncherCommand.OpenNotificationRules) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_filter_list),
                            contentDescription = "Notification filters & rules",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { dismissAndDispatch(LauncherCommand.OpenSettings(LauncherSettingsSection.NOTIFICATIONS)) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = "Notification settings",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            when {
                !hasNotificationAccess -> {
                    PickerStatusPlaceholder(
                        message = "Grant Notification Access to preview live notifications.",
                        height = 140.dp,
                        actionLabel = "Enable Notification Access",
                        onAction = { dismissAndDispatch(LauncherCommand.RequestNotificationAccess) }
                    )
                }
                notifications.isEmpty() -> {
                    PickerStatusPlaceholder(
                        message = "No active notifications",
                        height = 160.dp,
                        actionLabel = "Open Notification History",
                        onAction = { dismissAndDispatch(LauncherCommand.OpenNotificationHistory) }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notifications, key = { it.key }, contentType = { "notif_row" }) { notif ->
                            SwipeableNotificationRow(
                                notification = notif,
                                swipeLeftAction = rowConfig.swipeLeftAction,
                                swipeRightAction = rowConfig.swipeRightAction,
                                defaultSnoozeMinutes = rowConfig.defaultSnoozeMinutes,
                                showCloseButton = rowConfig.showCloseButton,
                                closeButtonOnLeft = rowConfig.closeButtonOnLeft,
                                cardCornerRadius = cardRadius,
                                onOpen = {
                                    NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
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
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { dismissAndDispatch(LauncherCommand.OpenNotificationHistory) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_history),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "History",
                            color = palette.primary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (clearableCount > 0) {
                        TextButton(
                            onClick = {
                                if (confirmClear) {
                                    confirmClear = false
                                    dispatch(LauncherCommand.ClearAllClearableNotifications)
                                } else {
                                    confirmClear = true
                                }
                            }
                        ) {
                            Text(
                                text = if (confirmClear) "Confirm?" else "Clear all",
                                color = if (confirmClear) palette.danger else palette.primary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.done), fontWeight = FontWeight.SemiBold, color = palette.primary)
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
                onOpenNotification(liveSelected)
            },
            onDismissNotification = {
                menuNotification = null
                dispatch(LauncherCommand.DismissNotification(liveSelected.key))
            },
            onCreateRule = {
                menuNotification = null
                dismissAndDispatch(LauncherCommand.CreateRuleFromNotification(liveSelected))
            },
            onResizeWidget = null
        )
    }
}

@Composable
fun SnoozedNotificationsSheetDialog(
    entries: List<SnoozedNotificationEntry>,
    appIconByPackage: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onRestoreNow: (SnoozedNotificationEntry) -> Unit,
    onOpenAppPackage: (String) -> Unit,
    onRemoveEntry: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isLauncherStarted, entries) {
        if (!isLauncherStarted || entries.isEmpty()) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                activeKeys = emptySet(),
                nowMillis = now,
                context = context.applicationContext
            )
            val nextWakeMs = entries.minOfOrNull { it.wakeAtMillis } ?: break
            val remMs = (nextWakeMs - now).coerceAtLeast(0L)
            if (remMs <= 0L) {
                delay(1_000L)
            } else {
                val remModMin = remMs % 60_000L
                val untilNextMinTick = if (remModMin == 0L) 60_000L else remModMin
                val waitMs = minOf(remMs, untilNextMinTick).coerceIn(1_000L, 60_000L)
                delay(waitMs + 250L)
            }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            NotificationSheetIconHeader(
                iconRes = R.drawable.ic_snooze,
                title = "Snoozed Queue (${entries.size})",
                subtitle = "Tap Restore to wake a snoozed notification early",
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (entries.isEmpty()) {
                PickerStatusPlaceholder(message = "No snoozed notifications right now", height = 140.dp)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.key }, contentType = { "snooze_row" }) { entry ->
                        val remMs = (entry.wakeAtMillis - nowMillis).coerceAtLeast(0L)
                        val remMin = ((remMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                        val remainingLabel = if (remMs <= 0L) "Waking…" else "${NotificationWidgetConfig.formatSnoozeLabel(remMin)} left"
                        val icon = appIconByPackage[entry.packageName]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                                .clickable {
                                    onDismiss()
                                    onOpenAppPackage(entry.packageName)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = entry.appName,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(rememberLauncherIconShape())
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_snooze),
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = entry.appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(palette.primaryContainer)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = remainingLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.onPrimaryContainer
                                    )
                                }
                            }
                            if (entry.title.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (entry.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(palette.primaryContainer)
                                        .clickable { onRestoreNow(entry) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_refresh),
                                        contentDescription = "Restore now",
                                        tint = palette.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Restore now",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onPrimaryContainer
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveEntry(entry.key) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Remove from queue",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.done), fontWeight = FontWeight.SemiBold, color = palette.primary)
                }
            }
        }
    }
}
