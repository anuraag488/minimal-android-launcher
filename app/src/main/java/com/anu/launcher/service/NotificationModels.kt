package com.anu.launcher.service

import android.app.PendingIntent
import androidx.compose.runtime.Immutable
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.provider.Settings
import android.widget.RemoteViews
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt
import com.anu.launcher.model.AppProfileType

@Immutable
data class NotificationActionItem(
    val title: String,
    val actionIntent: PendingIntent,
    val icon: ImageBitmap?,
    val isIconMonochrome: Boolean = true,
    val remoteInputs: List<RemoteInput>,
    val replyPlaceholder: String?,
    val replyChoices: List<String>
) {
    val hasRemoteInput: Boolean get() = remoteInputs.isNotEmpty()
}

@Immutable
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

@Immutable
data class NotificationProgressSegment(
    val length: Int,
    val colorArgb: Int? = null
)

@Immutable
data class NotificationProgressPoint(
    val position: Int,
    val colorArgb: Int? = null
)

@Immutable
data class NotificationProgressInfo(
    val progress: Int,
    val max: Int,
    val indeterminate: Boolean,
    val segments: List<NotificationProgressSegment> = emptyList(),
    val points: List<NotificationProgressPoint> = emptyList(),
    val trackerIcon: ImageBitmap? = null,
    val startIcon: ImageBitmap? = null,
    val endIcon: ImageBitmap? = null
) {
    val fraction: Float
        get() = if (!indeterminate && max > 0) (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).roundToInt().coerceIn(0, 100)
}

@Immutable
data class NotificationChronometerInfo(
    val baseWhenMillis: Long,
    val isCountDown: Boolean
)

@Immutable
data class NotificationCallInfo(
    val isVideo: Boolean = false,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val hangUpIntent: PendingIntent? = null,
    val callerName: String? = null
)

@Immutable
data class MediaProgressInfo(
    val positionMs: Long,
    val durationMs: Long,
    val playbackSpeed: Float,
    val updateTimeElapsedMs: Long,
    val isPlaying: Boolean,
    val canSeek: Boolean,
    val isTimeBased: Boolean = true
) {
    fun currentPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (durationMs <= 0L) return positionMs.coerceAtLeast(0L)
        val delta = if (isTimeBased && isPlaying && playbackSpeed > 0f && updateTimeElapsedMs > 0L) {
            ((nowElapsedMs - updateTimeElapsedMs).coerceAtLeast(0L) * playbackSpeed).toLong()
        } else {
            0L
        }
        return (positionMs + delta).coerceIn(0L, durationMs)
    }
}

@Immutable
data class ActiveNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val subText: String? = null,
    val title: String,
    val text: String,
    val postTime: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean,
    val isMedia: Boolean,
    val category: String? = null,
    val appIcon: ImageBitmap?,
    val largeIcon: ImageBitmap? = null,
    val contentIntent: PendingIntent?,
    val actions: List<NotificationActionItem>,
    val isGroupConversation: Boolean = false,
    val conversationAvatar: ImageBitmap? = null,
    val bigPicture: ImageBitmap? = null,
    val bigPictureDescription: String? = null,
    val messages: List<NotificationMessageItem> = emptyList(),
    val chronometer: NotificationChronometerInfo? = null,
    val callInfo: NotificationCallInfo? = null,
    val progress: NotificationProgressInfo? = null,
    val mediaProgress: MediaProgressInfo? = null,
    val accentColorArgb: Int? = null,
    val isRulePinned: Boolean = false,
    val ruleHighlightColorArgb: Int? = null,
    val isRuleForceIncluded: Boolean = false,
    val customContentView: RemoteViews? = null,
    val customBigContentView: RemoteViews? = null,
    val channelId: String? = null,
    val channelName: String? = null,
    val userSerialNumber: Long = -1L,
    val profileType: AppProfileType = AppProfileType.PERSONAL
) {
    val notificationBadgeKey: String
        get() = if (profileType == AppProfileType.PERSONAL || userSerialNumber < 0L) {
            packageName
        } else {
            "$packageName#u$userSerialNumber"
        }

    val primaryCustomView: RemoteViews?
        get() = customBigContentView ?: customContentView

    val fallbackCustomView: RemoteViews?
        get() = if (customBigContentView != null && customContentView != null && customBigContentView !== customContentView) {
            customContentView
        } else {
            null
        }
}

object NotificationHub {
    private val _notifications = MutableStateFlow<List<ActiveNotificationItem>>(emptyList())
    val notifications: StateFlow<List<ActiveNotificationItem>> = _notifications.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile
    internal var activeService: LauncherNotificationListenerService? = null
        set(value) {
            field = value
            _isConnected.value = value != null
        }

    private val configLock = Any()

    @Volatile
    internal var rules: List<NotificationRule> = emptyList()
        private set

    @Volatile
    internal var rulesLoaded: Boolean = false
        private set

    @Volatile
    internal var historyEnabled: Boolean = true
        private set

    @Volatile
    internal var historyLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT
        private set

    @Volatile
    internal var hideOngoingNotifications: Boolean = false
        private set

    @Volatile
    internal var monitoringEnabled: Boolean = true
        private set

    @Volatile
    private var hasEnabledRules: Boolean = false

    @Volatile
    internal var isLauncherForeground: Boolean = false
        private set

    private var temporaryConsumerCount: Int = 0

    @Volatile
    private var hasTemporaryConsumer: Boolean = false

    private fun computeMonitoringActiveLocked(): Boolean =
        (monitoringEnabled && (isLauncherForeground || historyEnabled || hasEnabledRules)) || hasTemporaryConsumer

    private fun computeMediaTrackingActiveLocked(): Boolean =
        computeMonitoringActiveLocked() && (isLauncherForeground || hasTemporaryConsumer)

    val isMonitoringActive: Boolean
        get() = (monitoringEnabled && (isLauncherForeground || historyEnabled || hasEnabledRules)) || hasTemporaryConsumer

    val shouldTrackMediaSessions: Boolean
        get() = isMonitoringActive && (isLauncherForeground || hasTemporaryConsumer)

    internal fun applyInitialConfigIfUnloaded(
        initialRules: List<NotificationRule>,
        historyEnabled: Boolean,
        historyLimit: Int,
        hideOngoing: Boolean,
        monitoringEnabled: Boolean = true
    ) {
        synchronized(configLock) {
            if (rulesLoaded) return
            rules = initialRules
            hasEnabledRules = initialRules.any { it.enabled }
            this.historyEnabled = historyEnabled
            this.historyLimit = historyLimit
            this.hideOngoingNotifications = hideOngoing
            this.monitoringEnabled = monitoringEnabled
            rulesLoaded = true
        }
    }

    fun updateConfig(
        newRules: List<NotificationRule>,
        historyEnabled: Boolean,
        historyLimit: Int,
        hideOngoing: Boolean,
        monitoringEnabled: Boolean = true
    ) {
        val shouldSync: Boolean
        val shouldEnterStandby: Boolean
        val isActiveNow: Boolean
        synchronized(configLock) {
            val wasLoaded = rulesLoaded
            val wasActive = computeMonitoringActiveLocked()
            val prevActiveRules = rules.filter { it.enabled }
            val nextActiveRules = newRules.filter { it.enabled }
            val prevHistoryEnabled = this.historyEnabled
            val prevHideOngoing = this.hideOngoingNotifications

            rules = newRules
            hasEnabledRules = nextActiveRules.isNotEmpty()
            this.historyEnabled = historyEnabled
            this.historyLimit = historyLimit
            this.hideOngoingNotifications = hideOngoing
            this.monitoringEnabled = monitoringEnabled
            rulesLoaded = true

            isActiveNow = computeMonitoringActiveLocked()
            val activeRulesChanged = prevActiveRules != nextActiveRules
            val historyCaptureExpanded =
                (!prevHistoryEnabled && historyEnabled) ||
                    (historyEnabled && prevHideOngoing && !hideOngoing)
            shouldEnterStandby = !isActiveNow && (wasActive || !wasLoaded || _notifications.value.isNotEmpty())
            shouldSync = isActiveNow && (!wasActive || !wasLoaded || activeRulesChanged || historyCaptureExpanded)
        }
        LauncherLogger.d(
            "NotificationHub",
            "Config updated: rules=${newRules.size} enabled=${newRules.count { it.enabled }} history=$historyEnabled limit=$historyLimit hideOngoing=$hideOngoing monitoring=$monitoringEnabled fg=$isLauncherForeground active=$isActiveNow standby=$shouldEnterStandby sync=$shouldSync"
        )
        if (shouldEnterStandby) {
            val service = activeService
            if (service != null) {
                service.enterStandbyMode()
            } else {
                publish(emptyList())
            }
        } else if (shouldSync) {
            activeService?.scheduleSync(0L)
        }
    }

    fun setLauncherForeground(foreground: Boolean) {
        val shouldSync: Boolean
        val shouldEnterStandby: Boolean
        val shouldSuspendMedia: Boolean
        val shouldResumeMedia: Boolean
        synchronized(configLock) {
            if (isLauncherForeground == foreground) return
            val wasActive = computeMonitoringActiveLocked()
            val wasTrackingMedia = computeMediaTrackingActiveLocked()
            isLauncherForeground = foreground
            val isActiveNow = computeMonitoringActiveLocked()
            val isTrackingMediaNow = computeMediaTrackingActiveLocked()

            shouldEnterStandby = wasActive && !isActiveNow
            shouldSync = !wasActive && isActiveNow
            shouldSuspendMedia = !shouldEnterStandby && wasTrackingMedia && !isTrackingMediaNow
            shouldResumeMedia = !shouldSync && !wasTrackingMedia && isTrackingMediaNow
        }
        val service = activeService
        when {
            shouldEnterStandby -> {
                LauncherLogger.d("NotificationHub", "Launcher backgrounded (no bg rules/history) -> entering standby")
                if (service != null) {
                    service.enterStandbyMode()
                } else {
                    publish(emptyList())
                }
            }
            shouldSync -> {
                LauncherLogger.d("NotificationHub", "Launcher foregrounded -> waking listener")
                service?.scheduleSync(0L)
            }
            shouldSuspendMedia -> {
                service?.suspendMediaSessionsForBackground()
            }
            shouldResumeMedia -> {
                service?.resumeMediaSessionsForForeground()
            }
        }
    }

    fun acquireTemporaryConsumer() {
        val wokeUp: Boolean
        val resumeMedia: Boolean
        val countNow: Int
        synchronized(configLock) {
            val wasActive = computeMonitoringActiveLocked()
            val wasTrackingMedia = computeMediaTrackingActiveLocked()
            temporaryConsumerCount++
            countNow = temporaryConsumerCount
            hasTemporaryConsumer = true
            val isActiveNow = computeMonitoringActiveLocked()
            val isTrackingMediaNow = computeMediaTrackingActiveLocked()
            wokeUp = !wasActive && isActiveNow
            resumeMedia = !wokeUp && !wasTrackingMedia && isTrackingMediaNow
        }
        if (wokeUp) {
            LauncherLogger.d("NotificationHub", "Temporary consumer acquired (count=$countNow) -> waking listener")
            activeService?.scheduleSync(0L)
        } else if (resumeMedia) {
            activeService?.resumeMediaSessionsForForeground()
        }
    }

    fun releaseTemporaryConsumer() {
        val shouldStandby: Boolean
        val shouldSuspendMedia: Boolean
        synchronized(configLock) {
            val wasActive = computeMonitoringActiveLocked()
            val wasTrackingMedia = computeMediaTrackingActiveLocked()
            temporaryConsumerCount = (temporaryConsumerCount - 1).coerceAtLeast(0)
            hasTemporaryConsumer = temporaryConsumerCount > 0
            val isActiveNow = computeMonitoringActiveLocked()
            val isTrackingMediaNow = computeMediaTrackingActiveLocked()
            shouldStandby = wasActive && !isActiveNow
            shouldSuspendMedia = !shouldStandby && wasTrackingMedia && !isTrackingMediaNow
        }
        if (shouldStandby) {
            LauncherLogger.d("NotificationHub", "Temporary consumer released -> entering standby")
            val service = activeService
            if (service != null) {
                service.enterStandbyMode()
            } else {
                publish(emptyList())
            }
        } else if (shouldSuspendMedia) {
            activeService?.suspendMediaSessionsForBackground()
        }
    }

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
        if (!isMonitoringActive) return
        activeService?.scheduleSync(0L)
    }

    fun evictPackageCaches(packageName: String) {
        if (packageName.isBlank()) return
        activeService?.evictPackageCaches(packageName)
    }

    fun refreshIfNeeded() {
        if (!isMonitoringActive) return
        val service = activeService ?: return
        if (!service.isHydrated && !service.isHydrationInProgress) {
            service.scheduleSync(0L)
        }
    }

    fun dismiss(key: String) {
        val service = activeService
        if (service != null) {
            service.dismissWithGroupCleanup(key)
        } else {
            _notifications.value = _notifications.value.filterNot { it.key == key }
        }
    }

    fun snooze(key: String, durationMs: Long): Boolean {
        val service = activeService ?: return false
        service.snoozeWithCleanup(key, durationMs)
        return true
    }

    fun unsnoozeNow(key: String): Boolean {
        val service = activeService ?: return false
        service.unsnoozeNow(key)
        return true
    }

    fun clearAllClearable() {
        val service = activeService ?: return
        service.clearAllClearableWithGroupCleanup()
    }

    fun seekMedia(key: String, positionMs: Long) {
        activeService?.seekMedia(key, positionMs)
    }

    internal fun removeKeys(keys: Set<String>) {
        if (keys.isEmpty()) return
        _notifications.value = _notifications.value.filterNot { it.key in keys }
    }

    internal fun publish(items: List<ActiveNotificationItem>) {
        _notifications.value = items
    }
}

/**
 * Extracts a vibrant representative color from a small notification/app icon bitmap
 * using 24 HSV hue buckets (zero external dependencies, fast on small icon bitmaps).
 */
internal fun extractDominantColorFromBitmap(bitmap: Bitmap): Int? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null

    val pixels = IntArray(w * h)
    try { bitmap.getPixels(pixels, 0, w, 0, 0, w, h) } catch (t: Throwable) { if (t is kotlin.coroutines.cancellation.CancellationException) throw t; return null }

    val bucketCount = 24
    val bucketWeight = FloatArray(bucketCount)
    val bucketR = FloatArray(bucketCount)
    val bucketG = FloatArray(bucketCount)
    val bucketB = FloatArray(bucketCount)

    var fallbackCount = 0
    var fallbackR = 0L
    var fallbackG = 0L
    var fallbackB = 0L

    val hsv = FloatArray(3)
    val step = if (pixels.size > 4096) 2 else 1

    var i = 0
    while (i < pixels.size) {
        val px = pixels[i]
        i += step
        if (AndroidColor.alpha(px) < 128) continue

        val r = AndroidColor.red(px)
        val g = AndroidColor.green(px)
        val b = AndroidColor.blue(px)

        AndroidColor.RGBToHSV(r, g, b, hsv)
        val sat = hsv[1]
        val value = hsv[2]

        if (sat >= 0.22f && value in 0.14f..0.96f) {
            val bucket = ((hsv[0] / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
            val weight = (sat * sat) * (1f - abs(value - 0.58f) * 0.7f)
            bucketWeight[bucket] += weight
            bucketR[bucket] += r * weight
            bucketG[bucket] += g * weight
            bucketB[bucket] += b * weight
        } else if (value in 0.12f..0.90f) {
            fallbackCount++
            fallbackR += r
            fallbackG += g
            fallbackB += b
        }
    }

    var bestBucket = -1
    var bestWeight = 0f
    for (bIdx in 0 until bucketCount) {
        if (bucketWeight[bIdx] > bestWeight) {
            bestWeight = bucketWeight[bIdx]
            bestBucket = bIdx
        }
    }

    if (bestBucket >= 0 && bestWeight > 0.05f) {
        val r = (bucketR[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val g = (bucketG[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val b = (bucketB[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        return AndroidColor.rgb(r, g, b)
    }

    if (fallbackCount > 0) {
        val r = (fallbackR / fallbackCount).toInt().coerceIn(0, 255)
        val g = (fallbackG / fallbackCount).toInt().coerceIn(0, 255)
        val b = (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
        return AndroidColor.rgb(r, g, b)
    }

    return null
}

/**
 * Detects whether a notification action icon bitmap is effectively monochrome/grayscale
 * (such as standard white Material action vectors) versus a multicolored icon.
 * Only monochrome icons should be tinted to match light/dark theme foreground colors;
 * multicolored icons keep their original colors untouched.
 */
internal fun isActionBitmapMonochrome(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return true
    val pixels = IntArray(w * h)
    try { bitmap.getPixels(pixels, 0, w, 0, 0, w, h) } catch (t: Throwable) { if (t is kotlin.coroutines.cancellation.CancellationException) throw t; return true }

    var opaqueCount = 0
    var coloredCount = 0
    val step = if (pixels.size > 1024) 2 else 1
    var i = 0
    while (i < pixels.size) {
        val px = pixels[i]
        i += step
        if (AndroidColor.alpha(px) < 64) continue
        opaqueCount++
        val r = AndroidColor.red(px)
        val g = AndroidColor.green(px)
        val b = AndroidColor.blue(px)
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        if ((maxC - minC) > 28) {
            coloredCount++
        }
    }
    if (opaqueCount == 0) return true
    return (coloredCount.toFloat() / opaqueCount.toFloat()) < 0.12f
}
