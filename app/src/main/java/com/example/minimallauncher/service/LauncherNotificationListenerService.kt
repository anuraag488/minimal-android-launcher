package com.example.minimallauncher.service

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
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
    val hasRemoteInput: Boolean
)

data class ActiveNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean,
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
        val clearableKeys = _notifications.value.filter { it.isClearable }.map { it.key }
        clearableKeys.forEach { key ->
            runCatching { service.cancelNotification(key) }
        }
        _notifications.value = _notifications.value.filterNot { it.isClearable }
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
        val iconPx = (24 * resources.displayMetrics.density).toInt().coerceAtLeast(24)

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

                    val title = (
                        extras?.getCharSequence(Notification.EXTRA_TITLE)
                            ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)
                        )?.toString()?.trim().orEmpty()

                    val text = (
                        extras?.getCharSequence(Notification.EXTRA_TEXT)
                            ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                            ?: extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)
                        )?.toString()?.trim().orEmpty()

                    if (title.isEmpty() && text.isEmpty()) return@mapNotNull null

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
                            val actionTitle = action.title?.toString()?.trim().orEmpty()
                            val pending = action.actionIntent
                            if (actionTitle.isEmpty() || pending == null) {
                                null
                            } else {
                                NotificationActionItem(
                                    title = actionTitle,
                                    actionIntent = pending,
                                    hasRemoteInput = !action.remoteInputs.isNullOrEmpty()
                                )
                            }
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
                        appIcon = appIcon,
                        contentIntent = notification.contentIntent,
                        actions = actions
                    )
                }.getOrNull()
            }
            .sortedByDescending { it.postTime }
            .toList()

        NotificationHub.publish(mapped)
    }
}
