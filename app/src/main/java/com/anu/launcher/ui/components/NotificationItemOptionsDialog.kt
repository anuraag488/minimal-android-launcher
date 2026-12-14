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
import androidx.compose.runtime.key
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
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.os.Build

private val OTP_KEYWORD_REGEX = Regex(
    "(?i)(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time)"
)
private val OTP_DIGITS_REGEX = Regex("\\b(\\d{4,8})\\b")

private fun extractVerificationCode(title: String, body: String): String? {
    val combined = "$title\n$body"
    if (!OTP_KEYWORD_REGEX.containsMatchIn(combined)) return null
    return OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
}

private fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

private fun shareNotificationText(context: Context, title: String, text: String) {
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
        .onFailure { Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show() }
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

private fun openAppNotificationSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        openPackageAppInfo(context, packageName)
    }
}

private fun openPackageAppInfo(context: Context, packageName: String) {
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
        extractVerificationCode(titleText, bodyText)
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
                            .clip(RoundedCornerShape(12.dp))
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
                        copyToClipboard(context, "Verification code", detectedCode, "Copied $detectedCode")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title"
                    ) {
                        copyToClipboard(context, "Notification title", titleText, "Title copied")
                        onDismiss()
                    }
                }

                if (notification.messages.size > 1 && latestMessageText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy latest message"
                    ) {
                        copyToClipboard(context, "Latest message", latestMessageText, "Latest message copied")
                        onDismiss()
                    }
                }

                if (bodyText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = if (notification.messages.size > 1) "Copy full conversation" else "Copy text"
                    ) {
                        copyToClipboard(context, "Notification text", bodyText, "Text copied")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty() && bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title & text"
                    ) {
                        copyToClipboard(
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
private fun NotificationMenuRow(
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
