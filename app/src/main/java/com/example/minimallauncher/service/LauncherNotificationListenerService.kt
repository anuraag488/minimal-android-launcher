package com.example.minimallauncher.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import com.example.minimallauncher.data.toImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationActionItem(
    val title: String,
    val actionIntent: PendingIntent,
    val icon: ImageBitmap?,
    val remoteInputs: List<RemoteInput>,
    val replyPlaceholder: String?,
    val replyChoices: List<String>
) {
    val hasRemoteInput: Boolean get() = remoteInputs.isNotEmpty()
}

data class ActiveNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean,
    val isMedia: Boolean,
    val appIcon: ImageBitmap?,
    val contentIntent: PendingIntent?,
    val actions: List<NotificationActionItem>
)

object NotificationHub {
    private val _notifications = MutableStateFlow<List<ActiveNotificationItem>>(emptyList())
    val notifications: StateFlow<List<ActiveNotificationItem>> = _notifications.asStateFlow()

    @Volatile
    internal var activeService: LauncherNotificationListenerService? = null

    fun hasNotificationAccess(context: Context): Boolean {
        if (activeService != null) return true
        val enabled = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )
        }.getOrNull().orEmpty()
        if (enabled.isBlank()) return false
        val expected = ComponentName(context, LauncherNotificationListenerService::class.java)
        val flatFull = expected.flattenToString()
        val flatShort = expected.flattenToShortString()
        return enabled.split(':').any { token ->
            token.equals(flatFull, ignoreCase = true) ||
                token.equals(flatShort, ignoreCase = true) ||
                token.startsWith("${context.packageName}/")
        }
    }

    fun refresh() {
        activeService?.syncActiveNotifications()
    }

    fun dismiss(key: String) {
        val service = activeService ?: return
        runCatching { service.cancelNotification(key) }
        _notifications.value = _notifications.value.filterNot { it.key == key }
    }

    fun clearAllClearable() {
        val service = activeService ?: return
        // Keep active media controls and ongoing notifications untouched when clearing all
        val clearableKeys = _notifications.value
            .filter { it.isClearable && !it.isMedia && !it.isOngoing }
            .map { it.key }
        clearableKeys.forEach { key ->
            runCatching { service.cancelNotification(key) }
        }
        val removedSet = clearableKeys.toSet()
        _notifications.value = _notifications.value.filterNot { it.key in removedSet }
    }

    internal fun publish(items: List<ActiveNotificationItem>) {
        _notifications.value = items
    }
}

class LauncherNotificationListenerService : NotificationListenerService() {

    private val iconCache = HashMap<String, ImageBitmap?>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationHub.activeService = this
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        NotificationHub.publish(emptyList())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        syncActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        syncActiveNotifications()
    }

    override fun onDestroy() {
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        super.onDestroy()
    }

    internal fun syncActiveNotifications() {
        val rawList = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val pm = packageManager
        val density = resources.displayMetrics.density
        val iconPx = (24 * density).toInt().coerceAtLeast(24)
        val actionIconPx = (18 * density).toInt().coerceAtLeast(18)

        // Identify groups that already have non-summary children so we hide redundant group headers
        val groupsWithChildren = rawList
            .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
            .mapNotNull { it.groupKey }
            .toSet()

        val mapped = rawList
            .asSequence()
            .filter { sbn ->
                val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                !(isSummary && sbn.groupKey != null && sbn.groupKey in groupsWithChildren)
            }
            .mapNotNull { sbn ->
                runCatching {
                    val notification = sbn.notification ?: return@mapNotNull null
                    val extras = notification.extras

                    val title = extractNotificationTitle(extras)
                    val text = extractCompleteNotificationText(extras, title)

                    val template = extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
                    val isMedia = (extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) ||
                        notification.category == Notification.CATEGORY_TRANSPORT ||
                        template.contains("MediaStyle", ignoreCase = true)

                    if (title.isEmpty() && text.isEmpty() && !isMedia) return@mapNotNull null

                    val appName = runCatching {
                        val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    }.getOrDefault(sbn.packageName)

                    val appIcon = iconCache.getOrPut(sbn.packageName) {
                        runCatching {
                            pm.getApplicationIcon(sbn.packageName).toImageBitmap(iconPx)
                        }.getOrNull()
                    }

                    val actions = notification.actions
                        ?.mapNotNull { action ->
                            val pending = action.actionIntent ?: return@mapNotNull null
                            val actionTitle = action.title?.toString()?.trim().orEmpty()
                            val actionIcon = runCatching {
                                action.getIcon()?.loadDrawable(this@LauncherNotificationListenerService)
                                    ?.toImageBitmap(actionIconPx)
                            }.getOrNull()

                            if (actionTitle.isEmpty() && actionIcon == null) {
                                return@mapNotNull null
                            }

                            val remoteInputs = action.remoteInputs?.toList().orEmpty()
                            val primaryInput = remoteInputs.firstOrNull()
                            val placeholder = primaryInput?.label?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                            val choices = primaryInput?.choices
                                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
                                .orEmpty()

                            NotificationActionItem(
                                title = actionTitle,
                                actionIntent = pending,
                                icon = actionIcon,
                                remoteInputs = remoteInputs,
                                replyPlaceholder = placeholder,
                                replyChoices = choices
                            )
                        }
                        .orEmpty()

                    val isOngoing = sbn.isOngoing ||
                        (notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0

                    ActiveNotificationItem(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appName = appName,
                        title = title.ifEmpty { appName },
                        text = text,
                        postTime = sbn.postTime,
                        isClearable = sbn.isClearable,
                        isOngoing = isOngoing,
                        isMedia = isMedia,
                        appIcon = appIcon,
                        contentIntent = notification.contentIntent,
                        actions = actions
                    )
                }.getOrNull()
            }
            .sortedWith(
                compareByDescending<ActiveNotificationItem> { it.isMedia }
                    .thenByDescending { it.postTime }
            )
            .toList()

        NotificationHub.publish(mapped)
    }

    private fun extractNotificationTitle(extras: Bundle?): String {
        if (extras == null) return ""
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim().orEmpty()
        val normalTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        return listOf(convTitle, bigTitle, normalTitle).firstOrNull { it.isNotEmpty() }.orEmpty()
    }

    private fun extractCompleteNotificationText(extras: Bundle?, title: String): String {
        if (extras == null) return ""

        // 1. MessagingStyle conversation history
        val messagingText = extractMessagingStyleLines(extras, title)
        if (messagingText.isNotEmpty()) return messagingText

        // 2. InboxStyle multi-line text
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .orEmpty()
        if (textLines.isNotEmpty()) {
            return textLines.joinToString("\n")
        }

        // 3. BigTextStyle vs standard text (prefer the fuller body)
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim().orEmpty()

        val primary = when {
            bigText.length >= normalText.length && bigText.isNotEmpty() -> bigText
            normalText.isNotEmpty() -> normalText
            subText.isNotEmpty() -> subText
            else -> summaryText
        }

        return if (subText.isNotEmpty() && primary.isNotEmpty() && !primary.contains(subText)) {
            "$primary\n$subText"
        } else {
            primary
        }
    }

    @Suppress("DEPRECATION")
    private fun extractMessagingStyleLines(extras: Bundle, title: String): String {
        val rawParcelables: Array<out Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
        } else {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        if (rawParcelables.isNullOrEmpty()) return ""

        val formatted = rawParcelables
            .mapNotNull { it as? Bundle }
            .takeLast(6)
            .mapNotNull { msgBundle ->
                val body = msgBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (body.isEmpty()) return@mapNotNull null

                val senderName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        msgBundle.getParcelable("sender_person", Person::class.java)
                    } else {
                        msgBundle.getParcelable("sender_person")
                    }
                    person?.name?.toString()?.trim()
                        ?: msgBundle.getCharSequence("sender")?.toString()?.trim()
                } else {
                    msgBundle.getCharSequence("sender")?.toString()?.trim()
                }.orEmpty()

                if (senderName.isNotEmpty() && !senderName.equals(title, ignoreCase = true)) {
                    "$senderName: $body"
                } else {
                    body
                }
            }

        return formatted.joinToString("\n")
    }
}
