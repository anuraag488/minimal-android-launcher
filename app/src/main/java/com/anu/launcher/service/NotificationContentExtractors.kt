package com.anu.launcher.service

import android.content.ContentResolver
import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.model.NotificationRule

internal data class ParsedConversation(
    val messages: List<NotificationMessageItem>,
    val isGroupConversation: Boolean,
    val fallbackTitle: String
)

internal fun isGroupSummary(sbn: StatusBarNotification): Boolean {
    val notification = sbn.notification ?: return false
    return (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
}

internal fun isOngoingNotification(sbn: StatusBarNotification): Boolean {
    val notification = sbn.notification ?: return sbn.isOngoing
    return sbn.isOngoing ||
        (notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
}

internal fun isMediaNotification(sbn: StatusBarNotification): Boolean {
    val notification = sbn.notification ?: return false
    val extras = notification.extras
    val template = extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
    return (extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) ||
        notification.category == Notification.CATEGORY_TRANSPORT ||
        template.contains("MediaStyle", ignoreCase = true)
}

private val DOWNLOAD_PROGRESS_REGEX = Regex(
    "(?i)\\b(download(ing|s)?|fetching|saving\\s+file|receiving\\s+file)\\b"
)

internal fun isDownloadProgressNotification(
    packageName: String,
    title: String,
    text: String,
    subText: String?,
    channelId: String?,
    channelName: String?,
    category: String?,
    template: String?,
    hasProgress: Boolean
): Boolean {
    val isProgress = hasProgress ||
        category == Notification.CATEGORY_PROGRESS ||
        template?.contains("ProgressStyle", ignoreCase = true) == true
    if (!isProgress) return false
    if (
        packageName.equals("com.android.providers.downloads", ignoreCase = true) ||
        packageName.equals("com.android.providers.downloads.ui", ignoreCase = true)
    ) {
        return true
    }
    val combined = buildString {
        append(title)
        append(' ')
        append(text)
        if (!subText.isNullOrBlank()) {
            append(' ')
            append(subText)
        }
        if (!channelId.isNullOrBlank()) {
            append(' ')
            append(channelId)
        }
        if (!channelName.isNullOrBlank()) {
            append(' ')
            append(channelName)
        }
    }
    return DOWNLOAD_PROGRESS_REGEX.containsMatchIn(combined)
}

internal fun extractNotificationSubText(extras: Bundle?, bodyText: String): String? {
    if (extras == null) return null
    extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
        ?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    extras.getCharSequence("android.shortCriticalText")
        ?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        extras.getCharSequence(Notification.EXTRA_VERIFICATION_TEXT)
            ?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    val summary = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)
        ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    if (summary != null && !summary.equals(bodyText, ignoreCase = true)) {
        return summary
    }
    @Suppress("DEPRECATION")
    return extras.getCharSequence(Notification.EXTRA_INFO_TEXT)
        ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun LauncherNotificationListenerService.extractNotificationProgress(
    extras: Bundle?,
    sourcePackageName: String,
    iconSizePx: Int,
    includeVisuals: Boolean = true
): NotificationProgressInfo? {
    if (extras == null) return null
    val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
    val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
    val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
    val segments = extractApi36ProgressSegments(extras)
    val points = extractApi36ProgressPoints(extras)
    val segTotal = segments.sumOf { it.length }
    val effectiveMax = if (max > 0) max else segTotal
    if (!indeterminate && (effectiveMax <= 0 || progress < 0)) {
        return null
    }
    val trackerIcon = if (includeVisuals) extractApi36ProgressIcon(extras, "android.progressTrackerIcon", sourcePackageName, iconSizePx) else null
    val startIcon = if (includeVisuals) extractApi36ProgressIcon(extras, "android.progressStartIcon", sourcePackageName, iconSizePx) else null
    val endIcon = if (includeVisuals) extractApi36ProgressIcon(extras, "android.progressEndIcon", sourcePackageName, iconSizePx) else null
    if (indeterminate) {
        return NotificationProgressInfo(
            progress = 0,
            max = 0,
            indeterminate = true,
            segments = segments,
            points = points,
            trackerIcon = trackerIcon,
            startIcon = startIcon,
            endIcon = endIcon
        )
    }
    return NotificationProgressInfo(
        progress = progress.coerceIn(0, effectiveMax),
        max = effectiveMax,
        indeterminate = false,
        segments = segments,
        points = points,
        trackerIcon = trackerIcon,
        startIcon = startIcon,
        endIcon = endIcon
    )
}

private fun extractApi36ProgressSegments(extras: Bundle): List<NotificationProgressSegment> {
    if (Build.VERSION.SDK_INT < 36) return emptyList()
    return runCatching {
        @Suppress("DEPRECATION")
        val raw = extras.getParcelableArrayList<Parcelable>("android.progressSegments")
            ?: return@runCatching emptyList()
        buildList {
            raw.forEach { seg ->
                val len = (seg.javaClass.getMethod("getLength").invoke(seg) as? Int) ?: 0
                val rawColor = (seg.javaClass.getMethod("getColor").invoke(seg) as? Int) ?: 0
                if (len > 0) {
                    add(
                        NotificationProgressSegment(
                            length = len,
                            colorArgb = rawColor.takeIf { it != 0 && AndroidColor.alpha(it) > 0 }
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

private fun extractApi36ProgressPoints(extras: Bundle): List<NotificationProgressPoint> {
    if (Build.VERSION.SDK_INT < 36) return emptyList()
    return runCatching {
        @Suppress("DEPRECATION")
        val raw = extras.getParcelableArrayList<Parcelable>("android.progressPoints")
            ?: return@runCatching emptyList()
        buildList {
            raw.forEach { pt ->
                val pos = (pt.javaClass.getMethod("getPosition").invoke(pt) as? Int) ?: -1
                val rawColor = (pt.javaClass.getMethod("getColor").invoke(pt) as? Int) ?: 0
                if (pos >= 0) {
                    add(
                        NotificationProgressPoint(
                            position = pos,
                            colorArgb = rawColor.takeIf { it != 0 && AndroidColor.alpha(it) > 0 }
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

private fun LauncherNotificationListenerService.extractApi36ProgressIcon(
    extras: Bundle,
    key: String,
    sourcePackageName: String,
    iconSizePx: Int
): ImageBitmap? {
    if (Build.VERSION.SDK_INT < 36) return null
    val icon = runCatching {
        extras.getParcelable(key, Icon::class.java)
    }.getOrNull() ?: return null
    return loadNotificationIconBitmap(icon, sourcePackageName, iconSizePx)
}

internal fun extractChronometerInfo(notification: Notification, extras: Bundle?): NotificationChronometerInfo? {
    if (extras == null) return null
    if (!extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)) return null
    val baseWhen = notification.`when`
    if (baseWhen <= 0L) return null
    val isCountDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
    return NotificationChronometerInfo(
        baseWhenMillis = baseWhen,
        isCountDown = isCountDown
    )
}

@Suppress("DEPRECATION")
private fun getPendingIntentFromBundle(extras: Bundle, key: String): PendingIntent? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(key, PendingIntent::class.java)
        } else {
            extras.getParcelable(key) as? PendingIntent
        }
    }.getOrNull()
}

internal fun extractCallInfo(notification: Notification, extras: Bundle?): Pair<NotificationCallInfo?, Icon?> {
    if (extras == null) return null to null
    val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
    val isCallStyle = template.contains("CallStyle", ignoreCase = true)
    val isCallCategory = notification.category == Notification.CATEGORY_CALL
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val answer = getPendingIntentFromBundle(extras, Notification.EXTRA_ANSWER_INTENT)
        val decline = getPendingIntentFromBundle(extras, Notification.EXTRA_DECLINE_INTENT)
        val hangUp = getPendingIntentFromBundle(extras, Notification.EXTRA_HANG_UP_INTENT)
        val callPerson = getPersonFromBundle(extras, Notification.EXTRA_CALL_PERSON)
        val isVideo = extras.getBoolean(Notification.EXTRA_CALL_IS_VIDEO, false)
        val hasCallIntents = answer != null || decline != null || hangUp != null
        if (isCallStyle || hasCallIntents || isCallCategory) {
            val info = NotificationCallInfo(
                isVideo = isVideo,
                answerIntent = answer,
                declineIntent = decline,
                hangUpIntent = hangUp,
                callerName = callPerson?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            )
            return info to callPerson?.icon
        }
    } else if (isCallCategory || isCallStyle) {
        return NotificationCallInfo() to null
    }
    return null to null
}

internal fun hasSubstantiveSummaryContent(
    extras: Bundle?,
    messages: List<NotificationMessageItem>,
    isMedia: Boolean,
    hasCustomView: Boolean,
    hasProgress: Boolean
): Boolean {
    if (isMedia || messages.isNotEmpty() || hasCustomView || hasProgress) return true
    if (extras == null) return false
    val hasTextLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        ?.any { !it.isNullOrBlank() } == true
    if (hasTextLines) return true
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
    val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    if (bigText.isNotEmpty() || normalText.isNotEmpty()) return true
    return extras.containsKey(Notification.EXTRA_PICTURE) ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras.containsKey(Notification.EXTRA_PICTURE_ICON))
}

internal fun summarizeRuleMatches(matchedRules: List<NotificationRule>): Pair<String, String>? {
    if (matchedRules.isEmpty()) return null
    val names = matchedRules.map { it.name }.distinct()
    val actions = LinkedHashSet<String>()
    matchedRules.forEach { rule ->
        if (rule.actionPinToTop) actions.add("Pin")
        if (rule.actionHighlight) actions.add("Highlight")
        if (rule.actionAutoCopyOtp) actions.add("OTP")
        if (rule.actionAutoTap) actions.add("Auto-tap")
        if (rule.actionSnooze) actions.add("Snooze")
        if (rule.actionAutoDismiss) actions.add("Dismiss")
        if (rule.actionIncludeInNotificationsWidget) actions.add("Show")
    }
    return names.joinToString(", ") to actions.joinToString(", ")
}

@Suppress("DEPRECATION")
internal fun getMediaTokenFromBundle(extras: Bundle?): MediaSession.Token? {
    if (extras == null) return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
    } else {
        extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
    }
}

internal fun extractNotificationTitle(extras: Bundle?): String {
    if (extras == null) return ""
    val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
    val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim().orEmpty()
    val normalTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    return listOf(convTitle, bigTitle, normalTitle).firstOrNull { it.isNotEmpty() }.orEmpty()
}

internal fun extractCompleteNotificationText(extras: Bundle?): String {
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

    return primary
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

internal fun LauncherNotificationListenerService.extractMessagingConversation(
    sbnKey: String,
    sourcePackageName: String,
    extras: Bundle?,
    senderAvatarPx: Int,
    attachmentPreviewMaxPx: Int,
    includeVisuals: Boolean = true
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
    val selfDisplayName = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        selfPerson?.name?.toString()?.trim().orEmpty()
    } else {
        ""
    }).ifEmpty {
        @Suppress("DEPRECATION")
        extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim().orEmpty()
    }

    val senderAvatarCache = HashMap<String, ImageBitmap?>()

    val parsedMessages = rawParcelables
        .mapNotNull { it as? Bundle }
        .takeLast(LauncherNotificationListenerService.MAX_PARSED_MESSAGES)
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

            val senderAvatar = if (includeVisuals && !isFromSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val icon = msgPerson?.icon
                if (icon != null) {
                    val cacheKey = msgPerson.key ?: msgPerson.uri ?: rawSenderName
                    if (cacheKey.isNotEmpty()) {
                        senderAvatarCache.getOrPut(cacheKey) {
                            loadNotificationIconBitmap(icon, sourcePackageName, senderAvatarPx)
                        }
                    } else {
                        loadNotificationIconBitmap(icon, sourcePackageName, senderAvatarPx)
                    }
                } else {
                    null
                }
            } else {
                null
            }

            val attachmentPreview = if (
                includeVisuals && dataUri != null && mimeType.startsWith("image/", ignoreCase = true)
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

internal fun buildPlainFallbackFromMessages(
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

internal fun LauncherNotificationListenerService.extractNotificationBigPicture(
    extras: Bundle?,
    sourcePackageName: String,
    maxDimPx: Int
): ImageBitmap? {
    if (extras == null) return null

    // 1. Android 12+ EXTRA_PICTURE_ICON (Icon: URI, Bitmap, Data, or Resource)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val pictureIcon: Icon? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE_ICON, Icon::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_PICTURE_ICON) as? Icon
            }
        }.getOrNull()
        if (pictureIcon != null) {
            loadIconPreservingAspect(pictureIcon, sourcePackageName, maxDimPx)?.let { return it }
        }
    }

    // 2. Classic EXTRA_PICTURE (Bitmap, or occasionally Icon/Uri on third-party apps)
    val rawPicture: Any? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
                ?: extras.getParcelable(Notification.EXTRA_PICTURE, Icon::class.java)
                ?: extras.getParcelable(Notification.EXTRA_PICTURE, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.get(Notification.EXTRA_PICTURE)
        }
    }.getOrNull()

    return when (rawPicture) {
        is Bitmap -> scaleBitmapPreservingAspect(rawPicture, maxDimPx)
        is Icon -> loadIconPreservingAspect(rawPicture, sourcePackageName, maxDimPx)
        is Uri -> decodeSafeUriPreview(rawPicture, maxDimPx)
        else -> null
    }
}

private fun LauncherNotificationListenerService.loadIconPreservingAspect(
    icon: Icon,
    sourcePackageName: String,
    maxDimPx: Int
): ImageBitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val type = runCatching { icon.type }.getOrDefault(-1)
        if (type == Icon.TYPE_URI || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && type == Icon.TYPE_URI_ADAPTIVE_BITMAP)) {
            val uri = runCatching { icon.uri }.getOrNull()
            if (uri != null) {
                decodeSafeUriPreview(uri, maxDimPx)?.let { return it }
            }
        }
        if (type == Icon.TYPE_RESOURCE) {
            val resId = runCatching { icon.resId }.getOrDefault(0)
            val resPkg = runCatching { icon.resPackage }.getOrNull().orEmpty().ifBlank { sourcePackageName }
            if (resId != 0 && resPkg.isNotBlank()) {
                val res = getCachedPackageResources(resPkg)
                val drawable = runCatching { res?.getDrawable(resId, null) }.getOrNull()
                if (drawable != null) {
                    drawableToImageBitmapPreservingAspect(drawable, maxDimPx)?.let { return it }
                }
            }
        }
    }
    val drawable = runCatching {
        icon.loadDrawable(applicationContext)
    }.getOrNull() ?: return null
    return drawableToImageBitmapPreservingAspect(drawable, maxDimPx)
}

private fun drawableToImageBitmapPreservingAspect(
    drawable: Drawable,
    maxDimPx: Int
): ImageBitmap? {
    if (drawable is BitmapDrawable) {
        val bmp = drawable.bitmap
        if (bmp != null && !bmp.isRecycled) {
            return scaleBitmapPreservingAspect(bmp, maxDimPx)
        }
    }
    val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxDimPx
    val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: (maxDimPx * 9 / 16)
    val scale = if (rawW > maxDimPx || rawH > maxDimPx) {
        maxDimPx.toFloat() / maxOf(rawW, rawH).toFloat()
    } else {
        1f
    }
    val dstW = (rawW * scale).toInt().coerceAtLeast(1)
    val dstH = (rawH * scale).toInt().coerceAtLeast(1)
    return runCatching {
        val bmp = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val prevBounds = android.graphics.Rect(drawable.bounds)
        try {
            drawable.setBounds(0, 0, dstW, dstH)
            drawable.draw(canvas)
        } catch (t: Throwable) {
            bmp.recycle()
            throw t
        } finally {
            drawable.bounds = prevBounds
        }
        bmp.asImageBitmap()
    }.getOrNull()
}

private fun scaleBitmapPreservingAspect(
    bitmap: Bitmap,
    maxDimPx: Int
): ImageBitmap? {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    return runCatching {
        val copiedFromHardware = bitmap.config == Bitmap.Config.HARDWARE
        val src = if (copiedFromHardware) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
        } else {
            bitmap
        }
        val w = src.width
        val h = src.height
        val finalBmp = if (w > maxDimPx || h > maxDimPx) {
            val scale = maxDimPx.toFloat() / maxOf(w, h).toFloat()
            val dstW = (w * scale).toInt().coerceAtLeast(1)
            val dstH = (h * scale).toInt().coerceAtLeast(1)
            val scaled = try {
                Bitmap.createScaledBitmap(src, dstW, dstH, true)
            } catch (t: Throwable) {
                if (copiedFromHardware && !src.isRecycled) src.recycle()
                throw t
            }
            if (copiedFromHardware && scaled !== src) src.recycle()
            scaled
        } else {
            src
        }
        finalBmp.asImageBitmap()
    }.getOrNull()
}

private const val MAX_NOTIF_URI_PREVIEW_BYTES = 4 * 1024 * 1024

private val BLOCKED_PREVIEW_AUTHORITIES = setOf(
    "com.android.contacts",
    "contacts",
    "com.android.calendar",
    "calendar",
    "com.android.providers.downloads",
    "downloads",
    "com.android.providers.downloads.documents",
    "com.android.externalstorage.documents",
    "com.android.providers.media.documents",
    "settings",
    "com.android.settings",
    "call_log",
    "telephony",
    "sms",
    "mms",
    "mms-sms",
    "user_dictionary",
    "com.android.voicemail",
    "browser"
)

internal fun LauncherNotificationListenerService.decodeSafeUriPreview(uri: Uri, maxDimPx: Int): ImageBitmap? {
    val scheme = uri.scheme
    if (scheme != ContentResolver.SCHEME_CONTENT && scheme != ContentResolver.SCHEME_ANDROID_RESOURCE) {
        return null
    }
    if (scheme == ContentResolver.SCHEME_CONTENT) {
        val authority = uri.authority?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (authority.isEmpty() || authority in BLOCKED_PREVIEW_AUTHORITIES || authority.endsWith(".documents")) {
            return null
        }
        val mime = runCatching { contentResolver.getType(uri) }.getOrNull()
        if (mime != null && !mime.startsWith("image/", ignoreCase = true)) {
            return null
        }
    }
    return runCatching {
        val bytes = contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                if (total > MAX_NOTIF_URI_PREVIEW_BYTES) return@use null
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: return@runCatching null
        if (bytes.isEmpty()) return@runCatching null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        var sample = 1
        while ((maxOf(rawW, rawH) / (sample * 2)) >= maxDimPx) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return@runCatching null

        val finalBmp = if (bitmap.width > maxDimPx || bitmap.height > maxDimPx) {
            val scale = maxDimPx.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            val dstW = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val dstH = (bitmap.height * scale).toInt().coerceAtLeast(1)
            val scaled = try {
                Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
            } catch (t: Throwable) {
                if (!bitmap.isRecycled) bitmap.recycle()
                throw t
            }
            if (scaled !== bitmap) bitmap.recycle()
            scaled
        } else {
            bitmap
        }
        finalBmp.asImageBitmap()
    }.getOrNull()
}

internal fun triggerActionPendingIntent(pendingIntent: PendingIntent) {
    try {
        PendingIntentCompat.send(pendingIntent)
    } catch (err: Throwable) {
        if (err is kotlin.coroutines.cancellation.CancellationException) throw err
        LauncherLogger.e(LauncherNotificationListenerService.TAG, "Auto-tap notification PendingIntent failed", err)
    }
}
