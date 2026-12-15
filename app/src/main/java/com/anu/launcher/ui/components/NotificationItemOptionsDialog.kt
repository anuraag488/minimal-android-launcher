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
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.os.Build

internal fun copyNotificationTextToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String,
    onToast: ((String) -> Unit)? = null
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    if (onToast != null) {
        onToast(toastMessage)
    } else {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}

internal fun shareNotificationText(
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

internal fun openNotificationChannelSettings(
    context: Context,
    packageName: String,
    channelId: String?
) {
    val cleanChannelId = channelId?.trim().orEmpty()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cleanChannelId.isNotEmpty()) {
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
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(notification.postTime))
    }
    val borderAccent = remember(notification.accentColorArgb, notification.isMedia, palette.isDark, palette.primary, palette.borderSubtle) {
        resolveNotificationBorderColor(
            accentColorArgb = notification.accentColorArgb,
            isDarkTheme = palette.isDark,
            isMedia = notification.isMedia,
            fallbackColor = palette.borderSubtle
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.78f,
        borderColor = borderAccent,
        borderWidth = 1.25.dp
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
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText.ifEmpty { notification.appName },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${notification.appName} • $timeLabel",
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
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(palette.cardSurfaceSubtle)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (detectedCode != null) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy code: $detectedCode",
                        tint = palette.primary
                    ) {
                        copyNotificationTextToClipboard(context, "Verification code", detectedCode, "Copied $detectedCode")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title"
                    ) {
                        copyNotificationTextToClipboard(context, "Notification title", titleText, "Title copied")
                        onDismiss()
                    }
                }

                if (notification.messages.size > 1 && latestMessageText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy latest message"
                    ) {
                        copyNotificationTextToClipboard(context, "Latest message", latestMessageText, "Latest message copied")
                        onDismiss()
                    }
                }

                if (bodyText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = if (notification.messages.size > 1) "Copy full conversation" else "Copy text"
                    ) {
                        copyNotificationTextToClipboard(context, "Notification text", bodyText, "Text copied")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty() && bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title & text"
                    ) {
                        copyNotificationTextToClipboard(
                            context,
                            "Notification",
                            "$titleText\n$bodyText",
                            "Title & text copied"
                        )
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty() || bodyText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_share,
                        label = "Share text"
                    ) {
                        shareNotificationText(context, titleText, bodyText)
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
                    label = "Open notification"
                ) {
                    onOpenNotification()
                }

                if (!notification.channelId.isNullOrBlank()) {
                    val categoryLabel = notification.channelName
                        ?.takeIf { it.isNotBlank() }
                        ?.let { "Notification category: $it" }
                        ?: "Notification category"
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_filter_list,
                        label = categoryLabel
                    ) {
                        openNotificationChannelSettings(
                            context = context,
                            packageName = notification.packageName,
                            channelId = notification.channelId
                        )
                        onDismiss()
                    }
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_settings,
                    label = "App notification settings"
                ) {
                    openAppNotificationSettings(context, notification.packageName)
                    onDismiss()
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_info,
                    label = "App info"
                ) {
                    openPackageAppInfo(context, notification.packageName)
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

                if (notification.isClearable) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Dismiss notification",
                        tint = palette.danger
                    ) {
                        onDismissNotification()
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
        palette.primary -> palette.primaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.85f)
        else -> palette.cardSurfaceElevated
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
                tint = tint,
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
