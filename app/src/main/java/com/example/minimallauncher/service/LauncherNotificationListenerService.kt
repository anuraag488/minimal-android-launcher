package com.example.minimallauncher.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.minimallauncher.data.toImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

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

data class NotificationMessageItem(
    val id: String,
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val isFromSelf: Boolean,
    val senderAvatar: ImageBitmap?,
    val attachmentLabel: String?,
    val attachmentPreview: ImageBitmap?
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
    val isMedia: Boolean,
    val appIcon: ImageBitmap?,
    val contentIntent: PendingIntent?,
    val actions: List<NotificationActionItem>,
    val isGroupConversation: Boolean = false,
    val conversationAvatar: ImageBitmap? = null,
    val messages: List<NotificationMessageItem> = emptyList()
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
        val service = activeService
        if (service != null) {
            service.dismissWithGroupCleanup(key)
        } else {
            _notifications.value = _notifications.value.filterNot { it.key == key }
        }
    }

    fun clearAllClearable() {
        val service = activeService ?: return
        service.clearAllClearableWithGroupCleanup()
    }

    internal fun removeKeys(keys: Set<String>) {
        if (keys.isEmpty()) return
        _notifications.value = _notifications.value.filterNot { it.key in keys }
    }

    internal fun publish(items: List<ActiveNotificationItem>) {
        _notifications.value = items
    }
}

private data class ParsedConversation(
    val messages: List<NotificationMessageItem>,
    val isGroupConversation: Boolean,
    val fallbackTitle: String
)

class LauncherNotificationListenerService : NotificationListenerService() {

    private val iconCache = HashMap<String, ImageBitmap?>()
    private val pendingCancelKeys = ConcurrentHashMap<String, Long>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        pendingCancelKeys.clear()
        NotificationHub.activeService = this
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        pendingCancelKeys.clear()
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        NotificationHub.publish(emptyList())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.key?.let { pendingCancelKeys.remove(it) }
        syncActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { pendingCancelKeys.remove(it) }
        syncActiveNotifications()
    }

    override fun onDestroy() {
        pendingCancelKeys.clear()
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        super.onDestroy()
    }

    private fun pruneExpiredPendingCancels(nowMillis: Long = System.currentTimeMillis()) {
        val iterator = pendingCancelKeys.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMillis - entry.value > PENDING_CANCEL_TTL_MS) {
                iterator.remove()
            }
        }
    }

    private fun isGroupSummary(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return false
        return (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
    }

    private fun isOngoingNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return sbn.isOngoing
        return sbn.isOngoing ||
            (notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
    }

    private fun isMediaNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return false
        val extras = notification.extras
        val template = extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        return (extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) ||
            notification.category == Notification.CATEGORY_TRANSPORT ||
            template.contains("MediaStyle", ignoreCase = true)
    }

    private fun hasSubstantiveSummaryContent(
        extras: Bundle?,
        messages: List<NotificationMessageItem>,
        isMedia: Boolean
    ): Boolean {
        if (isMedia || messages.isNotEmpty()) return true
        if (extras == null) return false
        val hasTextLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.any { !it.isNullOrBlank() } == true
        if (hasTextLines) return true
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        return bigText.isNotEmpty() || normalText.isNotEmpty()
    }

    internal fun dismissWithGroupCleanup(key: String) {
        val now = System.currentTimeMillis()
        pruneExpiredPendingCancels(now)
        val rawList = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val target = rawList.firstOrNull { it.key == key }

        val keysToCancel = linkedSetOf(key)
        pendingCancelKeys[key] = now

        if (target != null && !isGroupSummary(target)) {
            val groupKey = target.groupKey
            if (!groupKey.isNullOrEmpty()) {
                val hasRemainingChild = rawList.any { sbn ->
                    !pendingCancelKeys.containsKey(sbn.key) &&
                        sbn.packageName == target.packageName &&
                        sbn.groupKey == groupKey &&
                        !isGroupSummary(sbn)
                }
                if (!hasRemainingChild) {
                    rawList
                        .filter { sbn ->
                            !pendingCancelKeys.containsKey(sbn.key) &&
                                sbn.packageName == target.packageName &&
                                sbn.groupKey == groupKey &&
                                isGroupSummary(sbn) &&
                                sbn.isClearable &&
                                !isOngoingNotification(sbn)
                        }
                        .forEach { summarySbn ->
                            pendingCancelKeys[summarySbn.key] = now
                            keysToCancel.add(summarySbn.key)
                        }
                }
            }
        }

        keysToCancel.forEach { k ->
            runCatching { cancelNotification(k) }
        }
        NotificationHub.removeKeys(keysToCancel)
    }

    internal fun clearAllClearableWithGroupCleanup() {
        val now = System.currentTimeMillis()
        pruneExpiredPendingCancels(now)
        val rawList = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())

        val keysToCancel = linkedSetOf<String>()

        // 1. Cancel all clearable non-summary, non-media, non-ongoing notifications
        rawList.forEach { sbn ->
            if (
                !isGroupSummary(sbn) &&
                sbn.isClearable &&
                !isMediaNotification(sbn) &&
                !isOngoingNotification(sbn)
            ) {
                keysToCancel.add(sbn.key)
                pendingCancelKeys[sbn.key] = now
            }
        }

        // 2. Cancel any clearable group summary whose group has no remaining non-summary children
        val groupsWithSurvivingChildren = rawList
            .asSequence()
            .filter { sbn -> !isGroupSummary(sbn) && !pendingCancelKeys.containsKey(sbn.key) }
            .mapNotNull { sbn -> sbn.groupKey?.let { sbn.packageName to it } }
            .toSet()

        rawList.forEach { sbn ->
            if (
                isGroupSummary(sbn) &&
                sbn.isClearable &&
                !isMediaNotification(sbn) &&
                !isOngoingNotification(sbn)
            ) {
                val groupId = sbn.groupKey?.let { sbn.packageName to it }
                if (groupId == null || groupId !in groupsWithSurvivingChildren) {
                    keysToCancel.add(sbn.key)
                    pendingCancelKeys[sbn.key] = now
                }
            }
        }

        keysToCancel.forEach { k ->
            runCatching { cancelNotification(k) }
        }
        NotificationHub.removeKeys(keysToCancel)
    }

    internal fun syncActiveNotifications() {
        pruneExpiredPendingCancels()
        val rawList = runCatching { activeNotifications?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .filterNot { pendingCancelKeys.containsKey(it.key) }
        val pm = packageManager
        val density = resources.displayMetrics.density
        val iconPx = (24 * density).toInt().coerceAtLeast(24)
        val avatarPx = (28 * density).toInt().coerceAtLeast(28)
        val senderAvatarPx = (22 * density).toInt().coerceAtLeast(22)
        val actionIconPx = (18 * density).toInt().coerceAtLeast(18)
        val attachmentPreviewMaxPx = (180 * density).toInt().coerceIn(140, 360)

        // Identify groups that already have non-summary children so we hide redundant group headers
        val groupsWithChildren = rawList
            .asSequence()
            .filter { !isGroupSummary(it) }
            .mapNotNull { sbn -> sbn.groupKey?.let { sbn.packageName to it } }
            .toSet()

        val mapped = rawList
            .asSequence()
            .filter { sbn ->
                val isSummary = isGroupSummary(sbn)
                val groupId = sbn.groupKey?.let { sbn.packageName to it }
                !(isSummary && groupId != null && groupId in groupsWithChildren)
            }
            .mapNotNull { sbn ->
                runCatching {
                    val notification = sbn.notification ?: return@mapNotNull null
                    val extras = notification.extras
                    val isSummary = isGroupSummary(sbn)

                    val parsedConversation = extractMessagingConversation(
                        sbnKey = sbn.key,
                        extras = extras,
                        senderAvatarPx = senderAvatarPx,
                        attachmentPreviewMaxPx = attachmentPreviewMaxPx
                    )
                    val messages = parsedConversation.messages

                    val extractedTitle = extractNotificationTitle(extras)
                    val resolvedTitle = extractedTitle.ifEmpty { parsedConversation.fallbackTitle }
                    val text = if (messages.isNotEmpty()) {
                        buildPlainFallbackFromMessages(messages, resolvedTitle)
                    } else {
                        extractCompleteNotificationText(extras)
                    }

                    val isMedia = isMediaNotification(sbn)

                    // Never display an empty/stub group summary notification
                    if (isSummary && !hasSubstantiveSummaryContent(extras, messages, isMedia)) {
                        return@mapNotNull null
                    }

                    if (resolvedTitle.isEmpty() && text.isEmpty() && messages.isEmpty() && !isMedia) {
                        return@mapNotNull null
                    }

                    val appName = runCatching {
                        val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    }.getOrDefault(sbn.packageName)

                    val appIcon = iconCache.getOrPut(sbn.packageName) {
                        runCatching {
                            pm.getApplicationIcon(sbn.packageName).toImageBitmap(iconPx)
                        }.getOrNull()
                    }

                    val conversationAvatar = if (messages.isNotEmpty()) {
                        runCatching {
                            notification.getLargeIcon()
                                ?.loadDrawable(this@LauncherNotificationListenerService)
                                ?.toImageBitmap(avatarPx)
                        }.getOrNull()
                            ?: messages.lastOrNull { !it.isFromSelf && it.senderAvatar != null }?.senderAvatar
                    } else {
                        null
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

                    val isOngoing = isOngoingNotification(sbn)

                    ActiveNotificationItem(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appName = appName,
                        title = resolvedTitle.ifEmpty { appName },
                        text = text,
                        postTime = sbn.postTime,
                        isClearable = sbn.isClearable,
                        isOngoing = isOngoing,
                        isMedia = isMedia,
                        appIcon = appIcon,
                        contentIntent = notification.contentIntent,
                        actions = actions,
                        isGroupConversation = parsedConversation.isGroupConversation,
                        conversationAvatar = conversationAvatar,
                        messages = messages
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

    private fun extractCompleteNotificationText(extras: Bundle?): String {
        if (extras == null) return ""

        // 1. InboxStyle multi-line text
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .orEmpty()
        if (textLines.isNotEmpty()) {
            return textLines.joinToString("\n")
        }

        // 2. BigTextStyle vs standard text (prefer the fuller body)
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
    private fun getBundleParcelableArray(extras: Bundle, key: String): Array<out Parcelable>? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(key, Parcelable::class.java)
        } else {
            extras.getParcelableArray(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getPersonFromBundle(bundle: Bundle, key: String): Person? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bundle.getParcelable(key, Person::class.java)
        } else {
            bundle.getParcelable(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getUriFromBundle(bundle: Bundle, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bundle.getParcelable(key, Uri::class.java)
        } else {
            bundle.getParcelable(key)
        }
    }

    private fun isSamePerson(a: Person, b: Person): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (!a.key.isNullOrBlank() && a.key == b.key) return true
        if (!a.uri.isNullOrBlank() && a.uri == b.uri) return true
        val nameA = a.name?.toString()?.trim().orEmpty()
        val nameB = b.name?.toString()?.trim().orEmpty()
        return nameA.isNotEmpty() && nameA.equals(nameB, ignoreCase = true)
    }

    private fun extractMessagingConversation(
        sbnKey: String,
        extras: Bundle?,
        senderAvatarPx: Int,
        attachmentPreviewMaxPx: Int
    ): ParsedConversation {
        if (extras == null) return ParsedConversation(emptyList(), false, "")

        val primaryRaw = getBundleParcelableArray(extras, Notification.EXTRA_MESSAGES)
        val rawParcelables = if (!primaryRaw.isNullOrEmpty()) {
            primaryRaw
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getBundleParcelableArray(extras, Notification.EXTRA_HISTORIC_MESSAGES)
        } else {
            null
        }
        if (rawParcelables.isNullOrEmpty()) {
            return ParsedConversation(emptyList(), false, "")
        }

        val selfPerson = getPersonFromBundle(extras, Notification.EXTRA_MESSAGING_PERSON)
        val selfDisplayName = extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)
            ?.toString()?.trim().orEmpty()
            .ifEmpty {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    selfPerson?.name?.toString()?.trim().orEmpty()
                } else {
                    ""
                }
            }

        val senderAvatarCache = HashMap<String, ImageBitmap?>()

        val parsedMessages = rawParcelables
            .mapNotNull { it as? Bundle }
            .takeLast(MAX_PARSED_MESSAGES)
            .mapIndexedNotNull { index, msgBundle ->
                val body = msgBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                val timestamp = msgBundle.getLong("time", 0L).coerceAtLeast(0L)
                val mimeType = msgBundle.getString("type")?.trim().orEmpty()
                val dataUri = getUriFromBundle(msgBundle, "uri")
                val attachmentLabel = formatAttachmentLabel(mimeType, dataUri)

                if (body.isEmpty() && attachmentLabel == null) return@mapIndexedNotNull null

                val msgPerson = getPersonFromBundle(msgBundle, "sender_person")
                val rawSenderName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    msgPerson?.name?.toString()?.trim()
                        ?: msgBundle.getCharSequence("sender")?.toString()?.trim()
                } else {
                    msgBundle.getCharSequence("sender")?.toString()?.trim()
                }.orEmpty()

                val isFromSelf = when {
                    // Android MessagingStyle convention: null sender means local device user
                    msgPerson == null && rawSenderName.isEmpty() -> true
                    selfPerson != null && msgPerson != null && isSamePerson(selfPerson, msgPerson) -> true
                    selfDisplayName.isNotEmpty() && rawSenderName.equals(selfDisplayName, ignoreCase = true) -> true
                    else -> false
                }

                val displaySender = if (isFromSelf) "You" else rawSenderName

                val senderAvatar = if (!isFromSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val icon = msgPerson?.icon
                    if (icon != null) {
                        val cacheKey = msgPerson.key ?: msgPerson.uri ?: rawSenderName
                        if (cacheKey.isNotEmpty()) {
                            senderAvatarCache.getOrPut(cacheKey) {
                                runCatching {
                                    icon.loadDrawable(this@LauncherNotificationListenerService)
                                        ?.toImageBitmap(senderAvatarPx)
                                }.getOrNull()
                            }
                        } else {
                            runCatching {
                                icon.loadDrawable(this@LauncherNotificationListenerService)
                                    ?.toImageBitmap(senderAvatarPx)
                            }.getOrNull()
                        }
                    } else {
                        null
                    }
                } else {
                    null
                }

                val attachmentPreview = if (
                    dataUri != null && mimeType.startsWith("image/", ignoreCase = true)
                ) {
                    decodeSafeUriPreview(dataUri, attachmentPreviewMaxPx)
                } else {
                    null
                }

                NotificationMessageItem(
                    id = "${sbnKey}_${index}_${timestamp}_${displaySender.hashCode()}_${body.hashCode()}",
                    senderName = displaySender,
                    text = body,
                    timestamp = timestamp,
                    isFromSelf = isFromSelf,
                    senderAvatar = senderAvatar,
                    attachmentLabel = attachmentLabel,
                    attachmentPreview = attachmentPreview
                )
            }

        if (parsedMessages.isEmpty()) {
            return ParsedConversation(emptyList(), false, "")
        }

        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.toString()?.trim().orEmpty()
        val distinctNonSelfSenders = parsedMessages
            .asSequence()
            .filter { !it.isFromSelf && it.senderName.isNotEmpty() }
            .map { it.senderName }
            .distinctBy { it.lowercase() }
            .toList()

        val isGroup = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION)
        ) {
            extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        } else {
            distinctNonSelfSenders.size > 1 ||
                (convTitle.isNotEmpty() && distinctNonSelfSenders.any { !it.equals(convTitle, ignoreCase = true) })
        }

        val fallbackTitle = distinctNonSelfSenders.lastOrNull().orEmpty()
        return ParsedConversation(
            messages = parsedMessages,
            isGroupConversation = isGroup,
            fallbackTitle = fallbackTitle
        )
    }

    private fun buildPlainFallbackFromMessages(
        messages: List<NotificationMessageItem>,
        title: String
    ): String {
        return messages.takeLast(6).joinToString("\n") { msg ->
            val content = when {
                msg.text.isNotEmpty() && msg.attachmentLabel != null -> "[${msg.attachmentLabel}] ${msg.text}"
                msg.text.isNotEmpty() -> msg.text
                msg.attachmentLabel != null -> "[${msg.attachmentLabel}]"
                else -> ""
            }
            if (msg.senderName.isNotEmpty() && !msg.senderName.equals(title, ignoreCase = true)) {
                "${msg.senderName}: $content"
            } else {
                content
            }
        }
    }

    private fun formatAttachmentLabel(mimeType: String, uri: Uri?): String? {
        val lower = mimeType.lowercase()
        return when {
            lower.startsWith("image/") -> "Photo"
            lower.startsWith("video/") -> "Video"
            lower.startsWith("audio/") -> "Audio"
            lower == "application/pdf" -> "PDF"
            lower.isNotEmpty() || uri != null -> "Attachment"
            else -> null
        }
    }

    private fun decodeSafeUriPreview(uri: Uri, maxDimPx: Int): ImageBitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@runCatching null

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return@runCatching null

            var sample = 1
            while ((rawW / (sample * 2)) >= maxDimPx && (rawH / (sample * 2)) >= maxDimPx) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            bitmap.asImageBitmap()
        }.getOrNull()
    }

    companion object {
        private const val MAX_PARSED_MESSAGES = 20
        private const val PENDING_CANCEL_TTL_MS = 3_000L
    }
}
