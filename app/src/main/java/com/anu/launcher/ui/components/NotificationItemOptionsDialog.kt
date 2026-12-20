package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle

internal fun copyNotificationTextToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String,
    isSensitive: Boolean = false,
    onToast: ((String) -> Unit)? = null
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, text).apply {
        if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
    }
    cm.setPrimaryClip(clip)
    if (onToast != null) {
        onToast(toastMessage)
    } else {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}

private fun shareNotificationText(
    context: Context,
    title: String,
    text: String,
    onErrorToast: ((String) -> Unit)? = null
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
    runCatching { context.startActivity(chooser) }.onFailure {
        if (onErrorToast != null) {
            onErrorToast("Unable to share")
        } else {
            Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun openNotificationChannelSettings(
    context: Context,
    packageName: String,
    channelId: String?
) {
    val cleanChannelId = channelId?.trim().orEmpty()
    if (cleanChannelId.isNotEmpty()) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, cleanChannelId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) {
            return
        }
    }
    openAppNotificationSettings(context, packageName)
}

internal fun openAppNotificationSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        openPackageAppInfo(context, packageName)
    }
}

internal fun openPackageAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
internal fun NotificationItemOptionsDialog(
    notification: ActiveNotificationItem,
    onDismiss: () -> Unit,
    onOpenNotification: () -> Unit,
    onDismissNotification: () -> Unit,
    onCreateRule: () -> Unit,
    onResizeWidget: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current

    val titleText = notification.title.trim()
    val bodyText = remember(notification.key, notification.text, notification.messages) {
        if (notification.messages.isNotEmpty()) {
            notification.messages.joinToString("\n") { msg ->
                val sender = if (msg.isFromSelf) "You" else msg.senderName.ifBlank { titleText }
                val content = msg.text.ifBlank { msg.attachmentLabel.orEmpty() }
                if (notification.isGroupConversation && sender.isNotBlank()) {
                    "$sender: $content"
                } else {
                    content
                }
            }.trim()
        } else {
            notification.text.trim()
        }
    }
    val latestMessageText = remember(notification.key, notification.messages) {
        notification.messages.lastOrNull()?.let { msg ->
            msg.text.ifBlank { msg.attachmentLabel.orEmpty() }.trim()
        }.orEmpty()
    }
    val detectedCode = remember(titleText, bodyText) {
        NotificationRuleEngine.extractOtpCode(titleText, bodyText)
    }
    val is24Hour = DateFormat.is24HourFormat(context)
    val timeLabel = remember(notification.postTime, is24Hour) {
        CalendarRepository.formatLocalTime(notification.postTime, is24Hour)
    }
    val borderAccent = remember(notification.accentColorArgb, notification.isMedia, palette.isDark, palette.primary, palette.borderSubtle) {
        resolveNotificationBorderColor(
            accentColorArgb = notification.accentColorArgb,
            isDarkTheme = palette.isDark,
            isMedia = notification.isMedia,
            fallbackColor = palette.borderSubtle
        )
    }

    NotificationOptionsSheetBase(
        titleText = titleText,
        appName = notification.appName,
        subtitle = "${notification.appName} • $timeLabel",
        bodyText = bodyText,
        bodyMaxLines = 3,
        packageName = notification.packageName,
        channelId = notification.channelId,
        channelName = notification.channelName,
        detectedCode = detectedCode,
        latestMessageText = latestMessageText,
        isMultiMessage = notification.messages.size > 1,
        primaryOpenLabel = "Open notification",
        borderColor = borderAccent,
        borderWidth = 1.25.dp,
        headerIcon = {
            if (notification.conversationAvatar != null) {
                Image(
                    bitmap = notification.conversationAvatar,
                    contentDescription = notification.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.dp, borderAccent, CircleShape)
                )
            } else if (notification.appIcon != null) {
                Image(
                    bitmap = notification.appIcon,
                    contentDescription = notification.appName,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
            } else {
                val fallbackLauncherIconShape = LocalLauncherIconShape.current
                val fallbackIconShape = remember(fallbackLauncherIconShape) {
                    iconComposeShape(fallbackLauncherIconShape)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(fallbackIconShape)
                        .background(palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        onDismiss = onDismiss,
        onPrimaryOpen = onOpenNotification,
        onCreateRule = onCreateRule,
        onResizeWidget = onResizeWidget,
        dismissActionLabel = if (notification.isClearable) "Dismiss notification" else null,
        dismissActionIconRes = R.drawable.ic_delete,
        onDismissNotification = if (notification.isClearable) onDismissNotification else null
    )
}

@Composable
internal fun NotificationOptionsSheetBase(
    titleText: String,
    appName: String,
    subtitle: String,
    bodyText: String,
    bodyMaxLines: Int = 3,
    packageName: String,
    channelId: String?,
    channelName: String?,
    detectedCode: String? = remember(titleText, bodyText) {
        NotificationRuleEngine.extractOtpCode(titleText, bodyText)
    },
    latestMessageText: String = "",
    isMultiMessage: Boolean = false,
    primaryOpenLabel: String,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    headerIcon: @Composable () -> Unit,
    extraBadge: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    onPrimaryOpen: () -> Unit,
    onCreateRule: () -> Unit,
    onResizeWidget: (() -> Unit)? = null,
    dismissActionLabel: String? = null,
    dismissActionIconRes: Int = R.drawable.ic_delete,
    onDismissNotification: (() -> Unit)? = null,
    deleteActionLabel: String? = null,
    onDeleteAction: (() -> Unit)? = null,
    onCopiedToast: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        borderColor = borderColor,
        borderWidth = borderWidth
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
                headerIcon()
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText.ifEmpty { appName },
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
                    maxLines = bodyMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(palette.cardSurfaceSubtle)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            extraBadge?.invoke()

            Spacer(modifier = Modifier.height(12.dp))

            if (detectedCode != null) {
                NotificationMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy code: $detectedCode",
                    tint = palette.primary
                ) {
                    copyNotificationTextToClipboard(
                        context = context,
                        label = "Verification code",
                        text = detectedCode,
                        toastMessage = "Verification code copied",
                        isSensitive = true,
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (titleText.isNotEmpty()) {
                NotificationMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy title"
                ) {
                    copyNotificationTextToClipboard(
                        context = context,
                        label = "Notification title",
                        text = titleText,
                        toastMessage = "Title copied",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (isMultiMessage && latestMessageText.isNotEmpty()) {
                NotificationMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy latest message"
                ) {
                    copyNotificationTextToClipboard(
                        context = context,
                        label = "Latest message",
                        text = latestMessageText,
                        toastMessage = "Latest message copied",
                        onToast = onCopiedToast
                    )
                    onDismiss()
                }
            }

            if (bodyText.isNotEmpty()) {
                NotificationMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = if (isMultiMessage) "Copy full conversation" else "Copy text"
                ) {
                    copyNotificationTextToClipboard(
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
                NotificationMenuRow(
                    iconRes = R.drawable.ic_copy,
                    label = "Copy title & text"
                ) {
                    copyNotificationTextToClipboard(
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
                NotificationMenuRow(
                    iconRes = R.drawable.ic_share,
                    label = "Share text"
                ) {
                    shareNotificationText(context, titleText, bodyText, onCopiedToast)
                    onDismiss()
                }
            }

            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            NotificationMenuRow(
                iconRes = R.drawable.ic_rule,
                label = "Create rule from this notification",
                tint = palette.primary
            ) {
                onCreateRule()
            }

            NotificationMenuRow(
                iconRes = R.drawable.ic_notifications,
                label = primaryOpenLabel
            ) {
                onPrimaryOpen()
            }

            if (!channelId.isNullOrBlank()) {
                val categoryLabel = channelName
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "Notification category: $it" }
                    ?: "Notification category"
                NotificationMenuRow(
                    iconRes = R.drawable.ic_filter_list,
                    label = categoryLabel
                ) {
                    openNotificationChannelSettings(
                        context = context,
                        packageName = packageName,
                        channelId = channelId
                    )
                    onDismiss()
                }
            }

            NotificationMenuRow(
                iconRes = R.drawable.ic_settings,
                label = "App notification settings"
            ) {
                openAppNotificationSettings(context, packageName)
                onDismiss()
            }

            NotificationMenuRow(
                iconRes = R.drawable.ic_info,
                label = "App info"
            ) {
                openPackageAppInfo(context, packageName)
                onDismiss()
            }

            if (onResizeWidget != null) {
                NotificationMenuRow(
                    iconRes = R.drawable.ic_resize,
                    label = "Resize / move widget"
                ) {
                    onResizeWidget()
                }
            }

            val safeDismissLabel = dismissActionLabel?.takeIf { it.isNotBlank() }
            val safeDeleteLabel = deleteActionLabel?.takeIf { it.isNotBlank() }
            val showDismissRow = safeDismissLabel != null && onDismissNotification != null
            val showDeleteRow = safeDeleteLabel != null && onDeleteAction != null
            if (showDismissRow || showDeleteRow) {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                if (safeDismissLabel != null && onDismissNotification != null) {
                    NotificationMenuRow(
                        iconRes = dismissActionIconRes,
                        label = safeDismissLabel,
                        tint = palette.danger,
                        onClick = onDismissNotification
                    )
                }
                if (safeDeleteLabel != null && onDeleteAction != null) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = safeDeleteLabel,
                        tint = palette.danger,
                        onClick = onDeleteAction
                    )
                }
            }
        }
    }
}

@Composable
internal fun NotificationMenuRow(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val launcherIconShape = LocalLauncherIconShape.current
    val menuIconShape = remember(launcherIconShape) { iconComposeShape(launcherIconShape) }
    val iconContainerBg = when (tint) {
        palette.danger -> palette.danger.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        palette.warning -> palette.warningContainer
        palette.primary -> palette.primaryContainer
        else -> palette.cardSurfaceElevated
    }
    val iconTint = when (tint) {
        palette.warning -> palette.onWarningContainer
        palette.primary -> palette.onPrimaryContainer
        else -> tint
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(menuIconShape)
                .background(iconContainerBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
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
