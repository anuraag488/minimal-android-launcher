package com.anu.launcher.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(NotificationHistoryFilter.ALL) }
    var confirmClear by remember { mutableStateOf(false) }
    var menuEntry by remember { mutableStateOf<NotificationHistoryEntry?>(null) }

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
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_history),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notification History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (historyEnabled) {
                                "${entries.size} saved • Hold for options"
                            } else {
                                "Recording paused in Settings"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (historyEnabled) palette.textMuted else palette.warning
                        )
                    }
                }
                if (entries.isNotEmpty()) {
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
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = {
                    search = it
                    confirmClear = false
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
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
                        IconButton(onClick = { search = "" }, modifier = Modifier.size(28.dp)) {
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
                    val count = when (option) {
                        NotificationHistoryFilter.ALL -> entries.size
                        NotificationHistoryFilter.ACTIVE -> entries.count { !it.dismissed }
                        NotificationHistoryFilter.DISMISSED -> entries.count { it.dismissed }
                        NotificationHistoryFilter.RULE_MATCHED -> entries.count { !it.matchedRuleName.isNullOrBlank() }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.primary else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val relTime = remember(entry.postTime) {
                            if (entry.postTime > 0L) {
                                DateUtils.getRelativeTimeSpanString(
                                    entry.postTime,
                                    System.currentTimeMillis(),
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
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
                                            .clip(RoundedCornerShape(5.dp))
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
                                        .clip(RoundedCornerShape(999.dp))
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
                                        .clip(RoundedCornerShape(8.dp))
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
                    Text(stringResource(R.string.done))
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

private val HISTORY_OTP_KEYWORD_REGEX = Regex(
    "(?i)(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time)"
)
private val HISTORY_OTP_DIGITS_REGEX = Regex("\\b(\\d{4,8})\\b")

private fun extractHistoryVerificationCode(title: String, body: String): String? {
    val combined = "$title\n$body"
    if (!HISTORY_OTP_KEYWORD_REGEX.containsMatchIn(combined)) return null
    return HISTORY_OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
}

private fun copyHistoryTextToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String,
    onToast: (String) -> Unit
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    onToast(toastMessage)
}

private fun shareHistoryEntryText(
    context: Context,
    title: String,
    text: String,
    onToast: (String) -> Unit
) {
    val combined = when {
        title.isNotBlank() && text.isNotBlank() && !text.equals(title, ignoreCase = true) -> "$title\n$text"
        text.isNotBlank() -> text
        else -> title
    }
    if (combined.isBlank()) return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, combined)
    }
    val chooser = Intent.createChooser(sendIntent, "Share notification").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
        .onFailure { onToast("Unable to share") }
}

private fun openHistoryAppNotificationSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        openHistoryPackageAppInfo(context, packageName)
    }
}

private fun openHistoryPackageAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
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
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current

    val titleText = entry.title.trim()
    val bodyText = entry.text.trim()
    val detectedCode = remember(titleText, bodyText) {
        extractHistoryVerificationCode(titleText, bodyText)
    }
    val is24Hour = DateFormat.is24HourFormat(context)
    val timeLabel = remember(entry.postTime, is24Hour) {
        if (entry.postTime > 0L) {
            SimpleDateFormat(
                if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a",
                Locale.getDefault()
            ).format(Date(entry.postTime))
        } else {
            ""
        }
    }
    val subtitle = buildList {
        add(entry.appName)
        if (timeLabel.isNotEmpty()) add(timeLabel)
        add(if (entry.dismissed) "Dismissed" else "Active")
    }.joinToString(" • ")

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.78f
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText.ifEmpty { entry.appName },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (!entry.matchedRuleName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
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

            Spacer(modifier = Modifier.height(12.dp))

            if (detectedCode != null) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy code: $detectedCode",
                    tint = palette.primary
                ) {
                    copyHistoryTextToClipboard(
                        context = context,
                        label = "Verification code",
                        text = detectedCode,
                        toastMessage = "Copied $detectedCode",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (titleText.isNotEmpty()) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy title"
                ) {
                    copyHistoryTextToClipboard(
                        context = context,
                        label = "Notification title",
                        text = titleText,
                        toastMessage = "Title copied",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (bodyText.isNotEmpty()) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy text"
                ) {
                    copyHistoryTextToClipboard(
                        context = context,
                        label = "Notification text",
                        text = bodyText,
                        toastMessage = "Text copied",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (titleText.isNotEmpty() && bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy title & text"
                ) {
                    copyHistoryTextToClipboard(
                        context = context,
                        label = "Notification",
                        text = "$titleText\n$bodyText",
                        toastMessage = "Title & text copied",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (titleText.isNotEmpty() || bodyText.isNotEmpty()) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_share,
                    label = "Share text"
                ) {
                    shareHistoryEntryText(context, titleText, bodyText, onCopiedToast)
                    onDismiss()
                }
            }

            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            HistoryEntryMenuRow(
                iconRes = R.drawable.ic_rule,
                label = "Create rule from this notification",
                tint = palette.primary
            ) {
                onCreateRule()
            }

            HistoryEntryMenuRow(
                iconRes = R.drawable.ic_notifications,
                label = "Open app"
            ) {
                onOpenApp()
            }

            if (!entry.channelId.isNullOrBlank()) {
                val categoryLabel = entry.channelName
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "Notification category: $it" }
                    ?: "Notification category"
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_filter_list,
                    label = categoryLabel
                ) {
                    openNotificationChannelSettings(
                        context = context,
                        packageName = entry.packageName,
                        channelId = entry.channelId
                    )
                    onDismiss()
                }
            }

            HistoryEntryMenuRow(
                iconRes = R.drawable.ic_settings,
                label = "App notification settings"
            ) {
                openHistoryAppNotificationSettings(context, entry.packageName)
                onDismiss()
            }

            HistoryEntryMenuRow(
                iconRes = R.drawable.ic_info,
                label = "App info"
            ) {
                openHistoryPackageAppInfo(context, entry.packageName)
                onDismiss()
            }

            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            if (!entry.dismissed) {
                HistoryEntryMenuRow(
                    iconRes = R.drawable.ic_close,
                    label = "Dismiss active notification",
                    tint = palette.danger
                ) {
                    NotificationHub.dismiss(entry.notificationKey)
                    onDismiss()
                }
            }

            HistoryEntryMenuRow(
                iconRes = R.drawable.ic_delete,
                label = "Delete from history",
                tint = palette.danger
            ) {
                onDeleteEntry()
            }
        }
    }
}

@Composable
private fun HistoryEntryMenuRow(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full All-Notifications preview sheet with live swipe actions, direct reply, Clear all,
 * Rules, and a quick History button in the header.
 */
@Composable
fun AllNotificationsSheetDialog(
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
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var confirmClear by remember { mutableStateOf(false) }
    var menuNotification by remember { mutableStateOf<ActiveNotificationItem?>(null) }

    val safeRadius = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val cardRadius = (safeRadius * 0.72f).toInt().coerceIn(0, safeRadius).dp
    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (notifications.isNotEmpty()) {
                                "${stringResource(R.string.notifications_title)} (${notifications.size})"
                            } else {
                                stringResource(R.string.notifications_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (hasNotificationAccess) {
                                if (notifications.isEmpty()) "All caught up" else "Live active notifications"
                            } else {
                                "Notification access required"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            confirmClear = false
                            onOpenNotificationRules()
                        },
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
                        onClick = {
                            confirmClear = false
                            onOpenNotificationSettings()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = "Notification settings",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.done),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            when {
                !hasNotificationAccess -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Grant Notification Access to preview live notifications.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(onClick = onRequestNotificationAccess) {
                                Text("Enable Notification Access", color = palette.primary)
                            }
                        }
                    }
                }
                notifications.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No active notifications",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onOpenNotificationHistory) {
                                Text("Open Notification History", color = palette.primary)
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 460.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notifications, key = { it.key }) { notif ->
                            SwipeableNotificationRow(
                                notification = notif,
                                swipeLeftAction = swipeLeftAction,
                                swipeRightAction = swipeRightAction,
                                defaultSnoozeMinutes = defaultSnoozeMinutes,
                                showCloseButton = showCloseButton,
                                closeButtonOnLeft = closeButtonOnLeft,
                                cardCornerRadius = cardRadius,
                                onOpen = { onOpenNotification(notif) },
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
                    TextButton(
                        onClick = {
                            confirmClear = false
                            onOpenNotificationHistory()
                        }
                    ) {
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
                                    onClearAllClearable()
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
                    Text(stringResource(R.string.done))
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
                onDismissNotification(liveSelected.key)
            },
            onCreateRule = {
                menuNotification = null
                onCreateRuleFromNotification(liveSelected)
            },
            onResizeWidget = { menuNotification = null }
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
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(entries.size) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.80f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_snooze),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Snoozed Queue (${entries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Tap Restore to wake a snoozed notification early",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No snoozed notifications right now",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.key }) { entry ->
                        val remMs = (entry.wakeAtMillis - nowMillis).coerceAtLeast(0L)
                        val remMin = ((remMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                        val remainingLabel = if (remMs <= 0L) "Waking…" else "${NotificationWidgetConfig.formatSnoozeLabel(remMin)} left"
                        val icon = appIconByPackage[entry.packageName]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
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
                                            .clip(RoundedCornerShape(5.dp))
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
                                        .clip(RoundedCornerShape(999.dp))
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
                                        .clip(RoundedCornerShape(999.dp))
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
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}
