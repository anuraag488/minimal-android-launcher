package com.anu.launcher.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Parcelable
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import android.util.LruCache
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.components.NotificationSnoozeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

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

data class NotificationProgressSegment(
    val length: Int,
    val colorArgb: Int? = null
)

data class NotificationProgressInfo(
    val progress: Int,
    val max: Int,
    val indeterminate: Boolean,
    val segments: List<NotificationProgressSegment> = emptyList()
) {
    val fraction: Float
        get() = if (!indeterminate && max > 0) (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).roundToInt().coerceIn(0, 100)
}

data class NotificationChronometerInfo(
    val baseWhenMillis: Long,
    val isCountDown: Boolean
)

data class NotificationCallInfo(
    val isVideo: Boolean = false,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val hangUpIntent: PendingIntent? = null,
    val callerName: String? = null
)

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
    val channelName: String? = null
) {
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

    @Volatile
    internal var activeService: LauncherNotificationListenerService? = null

    @Volatile
    internal var rules: List<NotificationRule> = emptyList()

    @Volatile
    internal var rulesLoaded: Boolean = false

    @Volatile
    internal var historyEnabled: Boolean = true

    @Volatile
    internal var historyLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT

    @Volatile
    internal var hideOngoingNotifications: Boolean = false

    fun updateConfig(
        newRules: List<NotificationRule>,
        historyEnabled: Boolean,
        historyLimit: Int,
        hideOngoing: Boolean
    ) {
        rules = newRules
        this.historyEnabled = historyEnabled
        this.historyLimit = historyLimit
        this.hideOngoingNotifications = hideOngoing
        rulesLoaded = true
        LauncherLogger.d(
            "NotificationHub",
            "Config updated: rules=${newRules.size} enabled=${newRules.count { it.enabled }} history=$historyEnabled limit=$historyLimit hideOngoing=$hideOngoing"
        )
        activeService?.scheduleSync(0L)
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
        activeService?.scheduleSync(0L)
    }

    fun refreshIfNeeded() {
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

private data class ParsedConversation(
    val messages: List<NotificationMessageItem>,
    val isGroupConversation: Boolean,
    val fallbackTitle: String
)

private data class ActiveMediaSessionHandle(
    val token: MediaSession.Token,
    val controller: MediaController,
    val callback: MediaController.Callback
)

private class CachedBox<T>(val value: T)

private data class ParsedNotificationRecord(
    val item: ActiveNotificationItem,
    val skipHistory: Boolean,
    val ruleMatch: Pair<String, String>?,
    val isGroupSummary: Boolean,
    val groupId: Pair<String, String>?
)

private sealed interface SingleParseOutcome {
    data object Ignore : SingleParseOutcome
    data class Published(val record: ParsedNotificationRecord) : SingleParseOutcome
    data class RuleHandled(
        val historyItem: ActiveNotificationItem?,
        val ruleMatch: Pair<String, String>?
    ) : SingleParseOutcome
}

private sealed interface PendingNotifDelta {
    data class Posted(val sbn: StatusBarNotification) : PendingNotifDelta
    data object Removed : PendingNotifDelta
}

class LauncherNotificationListenerService : NotificationListenerService() {

    private val cacheLock = Any()
    private val appLabelCache = LruCache<String, String>(MAX_CACHED_ICONS)
    private val iconCache = LruCache<String, CachedBox<ImageBitmap?>>(MAX_CACHED_ICONS)
    private val actionResIconCache = LruCache<String, CachedBox<ImageBitmap?>>(MAX_CACHED_RESOURCE_ICONS)
    private val iconColorCache = LruCache<String, CachedBox<Int?>>(MAX_CACHED_ICONS)
    private val packageResourcesCache = LruCache<String, CachedBox<Resources?>>(MAX_CACHED_PACKAGE_RESOURCES)
    private val pendingCancelKeys = ConcurrentHashMap<String, Long>()
    private val processedOtpFingerprints = ConcurrentHashMap<String, Long>()
    private val processedAutoTapFingerprints = ConcurrentHashMap<String, Long>()
    private val processedSnoozeFingerprints = ConcurrentHashMap<String, Long>()
    private val mediaSessions = ConcurrentHashMap<String, ActiveMediaSessionHandle>()
    // Per-key live notification state maintained exclusively on NotificationSyncThread
    private val rawActiveByKey = LinkedHashMap<String, StatusBarNotification>()
    private val parsedByKey = LinkedHashMap<String, ParsedNotificationRecord>()
    @Volatile
    private var initialSyncDone: Boolean = false
    @Volatile
    internal var isHydrationInProgress: Boolean = false
    internal val isHydrated: Boolean get() = initialSyncDone
    // Coalesced per-key dirty queues populated by onNotificationPosted / onNotificationRemoved / MediaController
    private val pendingDeltas = ConcurrentHashMap<String, PendingNotifDelta>()
    private val pendingMediaKeys: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
    private val mainHandler = Handler(Looper.getMainLooper())
    private var syncThread: HandlerThread? = null
    @Volatile
    private var syncHandler: Handler? = null
    @Volatile
    private var isServiceDestroyed: Boolean = false
    @Volatile
    private var syncPending: Boolean = false
    @Volatile
    private var incrementalFlushPending: Boolean = false
    @Volatile
    private var lastSyncCompletedElapsedMs: Long = 0L
    @Volatile
    private var lastLoggedSyncSummary: String = ""
    private val syncRunnable = Runnable {
        syncPending = false
        try {
            syncActiveNotificationsInternal()
        } finally {
            lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
        }
    }
    private val incrementalFlushRunnable = Runnable {
        incrementalFlushPending = false
        try {
            flushIncrementalUpdatesInternal()
        } finally {
            lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    private fun ensureSyncHandler(): Handler? {
        if (isServiceDestroyed) return null
        syncHandler?.let { return it }
        synchronized(this) {
            if (isServiceDestroyed) return null
            syncHandler?.let { return it }
            val thread = HandlerThread("NotificationSyncThread").apply { start() }
            syncThread = thread
            return Handler(thread.looper).also { syncHandler = it }
        }
    }

    internal fun scheduleSync(delayMs: Long = 35L) {
        val handler = ensureSyncHandler() ?: return
        handler.removeCallbacks(incrementalFlushRunnable)
        incrementalFlushPending = false
        if (delayMs <= 0L) {
            handler.removeCallbacks(syncRunnable)
            syncPending = true
            handler.post(syncRunnable)
            return
        }
        if (syncPending) return
        syncPending = true
        val elapsed = SystemClock.elapsedRealtime() - lastSyncCompletedElapsedMs
        val effectiveDelay = if (elapsed in 0L until MIN_SYNC_INTERVAL_MS) {
            (MIN_SYNC_INTERVAL_MS - elapsed).coerceAtLeast(delayMs)
        } else {
            delayMs
        }
        handler.postDelayed(syncRunnable, effectiveDelay)
    }

    private fun scheduleIncrementalFlush(delayMs: Long = 35L) {
        val handler = ensureSyncHandler() ?: return
        if (syncPending || incrementalFlushPending || isHydrationInProgress) return
        incrementalFlushPending = true
        val elapsed = SystemClock.elapsedRealtime() - lastSyncCompletedElapsedMs
        val effectiveDelay = if (elapsed in 0L until MIN_SYNC_INTERVAL_MS) {
            (MIN_SYNC_INTERVAL_MS - elapsed).coerceAtLeast(delayMs)
        } else {
            delayMs
        }
        handler.postDelayed(incrementalFlushRunnable, effectiveDelay)
    }

    private fun scheduleMediaKeyUpdate(sbnKey: String, delayMs: Long = 120L) {
        pendingMediaKeys.add(sbnKey)
        scheduleIncrementalFlush(delayMs)
    }

    private fun clearCaches() {
        synchronized(cacheLock) {
            appLabelCache.evictAll()
            iconCache.evictAll()
            actionResIconCache.evictAll()
            iconColorCache.evictAll()
            packageResourcesCache.evictAll()
        }
    }

    private fun getCachedAppLabel(packageName: String): String {
        synchronized(cacheLock) {
            appLabelCache.get(packageName)?.let { return it }
        }
        val loaded = runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
        synchronized(cacheLock) {
            appLabelCache.put(packageName, loaded)
        }
        return loaded
    }

    private fun getCachedAppIcon(packageName: String, loader: () -> ImageBitmap?): ImageBitmap? {
        synchronized(cacheLock) {
            iconCache.get(packageName)?.let { return it.value }
        }
        val loaded = loader()
        synchronized(cacheLock) {
            iconCache.put(packageName, CachedBox(loaded))
        }
        return loaded
    }

    private fun getCachedResourceIcon(cacheKey: String, loader: () -> ImageBitmap?): ImageBitmap? {
        synchronized(cacheLock) {
            actionResIconCache.get(cacheKey)?.let { return it.value }
        }
        val loaded = loader()
        synchronized(cacheLock) {
            actionResIconCache.put(cacheKey, CachedBox(loaded))
        }
        return loaded
    }

    private fun getCachedIconColor(packageName: String, loader: () -> Int?): Int? {
        synchronized(cacheLock) {
            iconColorCache.get(packageName)?.let { return it.value }
        }
        val loaded = loader()
        synchronized(cacheLock) {
            iconColorCache.put(packageName, CachedBox(loaded))
        }
        return loaded
    }

    private fun getCachedPackageResources(packageName: String): Resources? {
        if (packageName.isBlank()) return null
        if (packageName == "android") return Resources.getSystem()
        synchronized(cacheLock) {
            packageResourcesCache.get(packageName)?.let { return it.value }
        }
        val loaded = runCatching {
            packageManager.getResourcesForApplication(packageName)
        }.getOrNull()
        synchronized(cacheLock) {
            packageResourcesCache.put(packageName, CachedBox(loaded))
        }
        return loaded
    }

    /**
     * Resolves notification [Icon]s against the posting app's package resources when
     * `Icon.TYPE_RESOURCE` has an empty `resPackage` (which Android's `Notification.Action.getIcon()`
     * creates for legacy integer drawable IDs), avoiding `Resources.NotFoundException` log spam
     * and restoring missing action/avatar icons.
     */
    private fun loadNotificationIconBitmap(
        icon: Icon?,
        sourcePackageName: String,
        sizePx: Int
    ): ImageBitmap? {
        if (icon == null) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val type = runCatching { icon.type }.getOrDefault(-1)
            if (type == Icon.TYPE_RESOURCE) {
                val resId = runCatching { icon.resId }.getOrDefault(0)
                if (resId == 0) return null
                val resPkg = runCatching { icon.resPackage }.getOrNull().orEmpty().ifBlank { sourcePackageName }
                if (resPkg.isBlank()) return null
                val cacheKey = "res:$resPkg:$resId:$sizePx"
                return getCachedResourceIcon(cacheKey) {
                    val res = getCachedPackageResources(resPkg) ?: return@getCachedResourceIcon null
                    runCatching {
                        res.getDrawable(resId, null)?.toImageBitmap(sizePx)
                    }.getOrNull()
                }
            }
            if (type == Icon.TYPE_URI || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && type == Icon.TYPE_URI_ADAPTIVE_BITMAP)) {
                val uri = runCatching { icon.uri }.getOrNull()
                if (uri != null) {
                    decodeSafeUriPreview(uri, sizePx)?.let { return it }
                }
            }
        }
        return runCatching {
            icon.loadDrawable(this@LauncherNotificationListenerService)?.toImageBitmap(sizePx)
        }.getOrNull()
    }

    private fun clearMediaSessions() {
        syncHandler?.removeCallbacks(syncRunnable)
        syncHandler?.removeCallbacks(incrementalFlushRunnable)
        syncPending = false
        incrementalFlushPending = false
        val keys = mediaSessions.keys.toList()
        keys.forEach { k ->
            mediaSessions.remove(k)?.let { handle ->
                runCatching { handle.controller.unregisterCallback(handle.callback) }
            }
        }
    }

    private fun clearIncrementalState() {
        pendingDeltas.clear()
        pendingMediaKeys.clear()
        val handler = syncHandler
        if (handler != null) {
            handler.post {
                rawActiveByKey.clear()
                parsedByKey.clear()
                initialSyncDone = false
            }
        } else {
            initialSyncDone = false
        }
    }

    internal fun seekMedia(key: String, positionMs: Long) {
        val handle = mediaSessions[key] ?: return
        runCatching {
            handle.controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        }
        scheduleMediaKeyUpdate(key, 160L)
    }

    override fun onCreate() {
        super.onCreate()
        isServiceDestroyed = false
        LauncherLogger.init(applicationContext)
        ensureSyncHandler()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        pendingCancelKeys.clear()
        NotificationHub.activeService = this
        LauncherLogger.i(TAG, "Notification listener connected")
        val handler = ensureSyncHandler() ?: return
        isHydrationInProgress = true
        handler.post {
            try {
                if (!NotificationHub.rulesLoaded) {
                    runCatching {
                        val savedState = LauncherStorage(applicationContext).load()
                        NotificationHub.rules = savedState.notificationRules
                        NotificationHub.historyEnabled = savedState.settings.notificationHistoryEnabled
                        NotificationHub.historyLimit = savedState.settings.notificationHistoryLimit
                        NotificationHub.hideOngoingNotifications = savedState.settings.hideOngoingNotifications
                        NotificationHub.rulesLoaded = true
                    }.onFailure { err ->
                        LauncherLogger.e(TAG, "Failed to load notification rules on listener connect", err)
                    }
                }
                syncActiveNotificationsInternal()
            } finally {
                isHydrationInProgress = false
                lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
                if (pendingDeltas.isNotEmpty() || pendingMediaKeys.isNotEmpty()) {
                    scheduleIncrementalFlush(35L)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        LauncherLogger.i(TAG, "Notification listener disconnected")
        pendingCancelKeys.clear()
        initialSyncDone = false
        isHydrationInProgress = false
        clearMediaSessions()
        clearIncrementalState()
        clearCaches()
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        NotificationHub.publish(emptyList())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) {
            scheduleSync(35L)
            return
        }
        val key = sbn.key
        pendingCancelKeys.remove(key)
        pendingDeltas[key] = PendingNotifDelta.Posted(sbn)
        scheduleIncrementalFlush(35L)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) {
            scheduleSync(35L)
            return
        }
        val key = sbn.key
        pendingCancelKeys.remove(key)
        pendingMediaKeys.remove(key)
        pendingDeltas[key] = PendingNotifDelta.Removed
        mediaSessions.remove(key)?.let { handle ->
            runCatching { handle.controller.unregisterCallback(handle.callback) }
        }
        scheduleIncrementalFlush(35L)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            clearCaches()
        }
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        clearCaches()
    }

    override fun onDestroy() {
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
            NotificationHub.publish(emptyList())
        }
        pendingCancelKeys.clear()
        clearMediaSessions()
        clearCaches()
        mainHandler.removeCallbacksAndMessages(null)
        syncPending = false
        incrementalFlushPending = false
        pendingDeltas.clear()
        pendingMediaKeys.clear()
        initialSyncDone = false
        isHydrationInProgress = false
        synchronized(this) {
            isServiceDestroyed = true
            val handlerToClear = syncHandler
            val threadToQuit = syncThread
            syncHandler = null
            syncThread = null
            handlerToClear?.removeCallbacksAndMessages(null)
            handlerToClear?.post {
                rawActiveByKey.clear()
                parsedByKey.clear()
            }
            threadToQuit?.quitSafely()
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

    private fun extractNotificationProgress(extras: Bundle?): NotificationProgressInfo? {
        if (extras == null) return null
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val segments = extractApi36ProgressSegments(extras)
        val segTotal = segments.sumOf { it.length }
        if (indeterminate) {
            return NotificationProgressInfo(progress = 0, max = 0, indeterminate = true, segments = segments)
        }
        val effectiveMax = if (max > 0) max else segTotal
        if (effectiveMax > 0 && progress >= 0) {
            return NotificationProgressInfo(
                progress = progress.coerceIn(0, effectiveMax),
                max = effectiveMax,
                indeterminate = false,
                segments = segments
            )
        }
        return null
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

    private fun extractChronometerInfo(notification: Notification, extras: Bundle?): NotificationChronometerInfo? {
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

    private fun extractCallInfo(notification: Notification, extras: Bundle?): Pair<NotificationCallInfo?, Icon?> {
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

    private fun hasSubstantiveSummaryContent(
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

    internal fun snoozeWithCleanup(key: String, durationMs: Long) {
        val safeDurationMs = durationMs.coerceIn(60_000L, 24L * 60L * 60L * 1000L)
        pendingCancelKeys[key] = System.currentTimeMillis()
        NotificationHub.removeKeys(setOf(key))
        ensureSyncHandler()?.post {
            runCatching { snoozeNotification(key, safeDurationMs) }.onFailure { err ->
                LauncherLogger.e(TAG, "Failed to snooze notification $key", err)
                pendingCancelKeys.remove(key)
                scheduleSync(150L)
            }
        }
    }

    internal fun unsnoozeNow(key: String) {
        pendingCancelKeys.remove(key)
        ensureSyncHandler()?.post {
            runCatching { snoozeNotification(key, 100L) }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to restore snoozed notification $key", err)
            }
            scheduleSync(250L)
        }
    }

    internal fun dismissWithGroupCleanup(key: String) {
        pendingCancelKeys[key] = System.currentTimeMillis()
        NotificationHub.removeKeys(setOf(key))
        ensureSyncHandler()?.post { dismissWithGroupCleanupInternal(key) }
    }

    private fun dismissWithGroupCleanupInternal(key: String) {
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
        ensureSyncHandler()?.post { clearAllClearableWithGroupCleanupInternal() }
    }

    private fun clearAllClearableWithGroupCleanupInternal() {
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

    private fun groupIdOf(sbn: StatusBarNotification): Pair<String, String>? =
        sbn.groupKey?.let { sbn.packageName to it }

    private fun hasActiveNonSummaryChild(groupId: Pair<String, String>): Boolean {
        return rawActiveByKey.values.any { sbn ->
            !pendingCancelKeys.containsKey(sbn.key) &&
                !isGroupSummary(sbn) &&
                groupIdOf(sbn) == groupId
        }
    }

    private fun unregisterMediaSession(key: String) {
        mediaSessions.remove(key)?.let { handle ->
            runCatching { handle.controller.unregisterCallback(handle.callback) }
        }
    }

    private fun parseSingleNotification(
        sbn: StatusBarNotification,
        hideOngoingForHistory: Boolean
    ): SingleParseOutcome {
        return runCatching {
            val notification = sbn.notification ?: return SingleParseOutcome.Ignore
            val extras = notification.extras
            val isSummary = isGroupSummary(sbn)
            val pm = packageManager
            val density = resources.displayMetrics.density
            val iconPx = (24 * density).toInt().coerceAtLeast(24)
            val avatarPx = (28 * density).toInt().coerceAtLeast(28)
            val senderAvatarPx = (22 * density).toInt().coerceAtLeast(22)
            val actionIconPx = (18 * density).toInt().coerceAtLeast(18)
            val attachmentPreviewMaxPx = (180 * density).toInt().coerceIn(140, 360)

            val parsedConversation = extractMessagingConversation(
                sbnKey = sbn.key,
                sourcePackageName = sbn.packageName,
                extras = extras,
                senderAvatarPx = senderAvatarPx,
                attachmentPreviewMaxPx = attachmentPreviewMaxPx
            )
            val messages = parsedConversation.messages

            val (callInfo, callPersonIcon) = extractCallInfo(notification, extras)
            val extractedTitle = extractNotificationTitle(extras)
            val resolvedTitle = extractedTitle
                .ifEmpty { callInfo?.callerName.orEmpty() }
                .ifEmpty { parsedConversation.fallbackTitle }
            val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)
                ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            val text = if (messages.isNotEmpty()) {
                buildPlainFallbackFromMessages(messages, resolvedTitle)
            } else {
                extractCompleteNotificationText(extras)
            }

            val isMedia = isMediaNotification(sbn)
            val progressInfo = if (!isMedia) extractNotificationProgress(extras) else null
            val chronometerInfo = if (!isMedia) extractChronometerInfo(notification, extras) else null

            @Suppress("DEPRECATION")
            val customContentView: RemoteViews? = notification.contentView
            @Suppress("DEPRECATION")
            val customBigContentView: RemoteViews? = notification.bigContentView
            val hasCustomView = customContentView != null || customBigContentView != null

            // Never display an empty/stub group summary notification
            if (isSummary && !hasSubstantiveSummaryContent(extras, messages, isMedia, hasCustomView, progressInfo != null)) {
                return SingleParseOutcome.Ignore
            }

            val hasBigPictureExtra = extras != null && (
                extras.containsKey(Notification.EXTRA_PICTURE) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras.containsKey(Notification.EXTRA_PICTURE_ICON))
                )
            if (
                resolvedTitle.isEmpty() &&
                text.isEmpty() &&
                messages.isEmpty() &&
                progressInfo == null &&
                !isMedia &&
                !hasCustomView &&
                !hasBigPictureExtra
            ) {
                return SingleParseOutcome.Ignore
            }

            val appName = getCachedAppLabel(sbn.packageName)

            val appIcon = getCachedAppIcon(sbn.packageName) {
                runCatching {
                    pm.getApplicationIcon(sbn.packageName).toImageBitmap(iconPx)
                }.getOrNull()
            }

            val conversationAvatar = if (messages.isNotEmpty()) {
                loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, avatarPx)
                    ?: messages.lastOrNull { !it.isFromSelf && it.senderAvatar != null }?.senderAvatar
            } else {
                null
            }
            val largeIconPx = (48 * density).toInt().coerceIn(48, 128)
            val largeIconBitmap = if (messages.isEmpty() && (isMedia || !hasCustomView)) {
                loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, largeIconPx)
                    ?: callPersonIcon?.let { loadNotificationIconBitmap(it, sbn.packageName, largeIconPx) }
            } else {
                null
            }

            val bigPicture = if (!isMedia && !hasCustomView && hasBigPictureExtra) {
                extractNotificationBigPicture(
                    extras = extras,
                    sourcePackageName = sbn.packageName,
                    maxDimPx = (360f * density).toInt().coerceIn(480, 720)
                )
            } else {
                null
            }
            val bigPictureDescription = if (bigPicture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                extras?.getCharSequence(Notification.EXTRA_PICTURE_CONTENT_DESCRIPTION)
                    ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }

            val callHandledIntents = buildSet<PendingIntent> {
                callInfo?.answerIntent?.let { add(it) }
                callInfo?.declineIntent?.let { add(it) }
                callInfo?.hangUpIntent?.let { add(it) }
            }
            val actions = notification.actions
                ?.mapNotNull { action ->
                    val pending = action.actionIntent ?: return@mapNotNull null
                    if (pending in callHandledIntents) return@mapNotNull null
                    val actionTitle = action.title?.toString()?.trim().orEmpty()
                    val actionIcon = loadNotificationIconBitmap(
                        icon = action.getIcon(),
                        sourcePackageName = sbn.packageName,
                        sizePx = actionIconPx
                    )

                    if (actionTitle.isEmpty() && actionIcon == null) {
                        return@mapNotNull null
                    }

                    val iconIsMonochrome = actionIcon?.let { bmp ->
                        runCatching { isActionBitmapMonochrome(bmp.asAndroidBitmap()) }.getOrDefault(true)
                    } ?: true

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
                        isIconMonochrome = iconIsMonochrome,
                        remoteInputs = remoteInputs,
                        replyPlaceholder = placeholder,
                        replyChoices = choices
                    )
                }
                .orEmpty()

            val isOngoing = isOngoingNotification(sbn)
            val mediaProgress = if (isMedia) {
                extractMediaProgress(sbn.key, extras)
            } else {
                null
            }

            val activeRules = NotificationHub.rules
            val matchedRules = if (activeRules.isNotEmpty()) {
                NotificationRuleEngine.matchingRules(
                    rules = activeRules,
                    packageName = sbn.packageName,
                    title = resolvedTitle.ifEmpty { appName },
                    text = text,
                    isOngoing = isOngoing,
                    isMedia = isMedia,
                    category = notification.category
                )
            } else {
                emptyList()
            }

            var skipHistory = false
            var ruleMatchSummary: Pair<String, String>? = null
            if (matchedRules.isNotEmpty()) {
                val nowRuleMs = System.currentTimeMillis()
                val effectiveTitle = resolvedTitle.ifEmpty { appName }
                val fingerprint = "${sbn.key}|${sbn.postTime}|${resolvedTitle.hashCode()}|${text.hashCode()}"
                skipHistory = matchedRules.any { it.actionSkipHistory }
                ruleMatchSummary = summarizeRuleMatches(matchedRules)

                // 1. Auto-copy OTP (runs before snooze/dismiss so code is copied first!)
                if (matchedRules.any { it.actionAutoCopyOtp }) {
                    if (processedOtpFingerprints.putIfAbsent(fingerprint, nowRuleMs) == null) {
                        pruneFingerprintMap(processedOtpFingerprints)
                        val code = NotificationRuleEngine.extractOtpCode(
                            title = resolvedTitle,
                            body = text,
                            allowBareDigitsFallback = true
                        )
                        if (!code.isNullOrBlank()) {
                            LauncherLogger.i(TAG, "Rule action: autoCopyOtp pkg=${sbn.packageName}")
                            val appCtx = applicationContext
                            mainHandler.post {
                                runCatching {
                                    val cm = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("OTP Code", code))
                                    Toast.makeText(appCtx, "Copied code: $code", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }

                // 2. Auto-tap matching action button (once per notification content fingerprint)
                val autoTapRule = matchedRules.firstOrNull {
                    it.actionAutoTap && it.autoTapActionQuery.isNotBlank()
                }
                if (autoTapRule != null && actions.isNotEmpty()) {
                    val query = autoTapRule.autoTapActionQuery.trim()
                    val targetAction = actions.firstOrNull { act ->
                        !act.hasRemoteInput && act.title.contains(query, ignoreCase = true)
                    }
                    if (targetAction != null) {
                        val tapKey = "$fingerprint|${autoTapRule.id}"
                        if (processedAutoTapFingerprints.putIfAbsent(tapKey, nowRuleMs) == null) {
                            pruneFingerprintMap(processedAutoTapFingerprints)
                            LauncherLogger.i(TAG, "Rule action: autoTap rule='${autoTapRule.name}' pkg=${sbn.packageName}")
                            triggerActionPendingIntent(targetAction.actionIntent)
                        }
                    }
                }

                // 3. Snooze (once per content fingerprint so re-posted notifications don't loop)
                val snoozeRule = matchedRules.firstOrNull { it.actionSnooze }
                if (snoozeRule != null && sbn.isClearable && !isOngoing) {
                    val snoozeKey = "$fingerprint|${snoozeRule.id}"
                    if (processedSnoozeFingerprints.putIfAbsent(snoozeKey, nowRuleMs) == null) {
                        pruneFingerprintMap(processedSnoozeFingerprints)
                        val durationMinutes = snoozeRule.snoozeDurationMinutes.coerceIn(5, 240)
                        val durationMs = durationMinutes * 60_000L
                        pendingCancelKeys[sbn.key] = nowRuleMs
                        val snoozedOk = runCatching { snoozeNotification(sbn.key, durationMs); true }.onFailure { err ->
                            pendingCancelKeys.remove(sbn.key)
                            LauncherLogger.e(TAG, "Failed to snooze notification ${sbn.packageName}", err)
                        }.getOrDefault(false)
                        if (snoozedOk) {
                            LauncherLogger.i(TAG, "Rule action: snooze rule='${snoozeRule.name}' mins=$durationMinutes pkg=${sbn.packageName}")
                            val appCtx = applicationContext
                            val keyCopy = sbn.key
                            val pkgCopy = sbn.packageName
                            mainHandler.post {
                                NotificationSnoozeStore.recordSnooze(
                                    key = keyCopy,
                                    packageName = pkgCopy,
                                    appName = appName,
                                    title = effectiveTitle,
                                    text = text,
                                    durationMinutes = durationMinutes,
                                    context = appCtx
                                )
                            }
                            val historyItem = if (!skipHistory) {
                                val (chId, chName) = resolveChannelInfo(sbn)
                                ActiveNotificationItem(
                                    key = sbn.key,
                                    packageName = sbn.packageName,
                                    appName = appName,
                                    title = effectiveTitle,
                                    text = text,
                                    postTime = sbn.postTime,
                                    isClearable = sbn.isClearable,
                                    isOngoing = isOngoing,
                                    isMedia = isMedia,
                                    appIcon = null,
                                    contentIntent = null,
                                    actions = emptyList(),
                                    channelId = chId,
                                    channelName = chName
                                )
                            } else {
                                null
                            }
                            return SingleParseOutcome.RuleHandled(historyItem, ruleMatchSummary)
                        }
                    }
                }

                // 4. Auto-dismiss
                if (matchedRules.any { it.actionAutoDismiss }) {
                    LauncherLogger.i(TAG, "Rule action: autoDismiss pkg=${sbn.packageName} clearable=${sbn.isClearable}")
                    if (sbn.isClearable) {
                        pendingCancelKeys[sbn.key] = nowRuleMs
                        runCatching { cancelNotification(sbn.key) }
                    }
                    val historyItem = if (!skipHistory && !(hideOngoingForHistory && (isOngoing || !sbn.isClearable))) {
                        val (chId, chName) = resolveChannelInfo(sbn)
                        ActiveNotificationItem(
                            key = sbn.key,
                            packageName = sbn.packageName,
                            appName = appName,
                            title = effectiveTitle,
                            text = text,
                            postTime = sbn.postTime,
                            isClearable = sbn.isClearable,
                            isOngoing = isOngoing,
                            isMedia = isMedia,
                            appIcon = null,
                            contentIntent = null,
                            actions = emptyList(),
                            channelId = chId,
                            channelName = chName
                        )
                    } else {
                        null
                    }
                    return SingleParseOutcome.RuleHandled(historyItem, ruleMatchSummary)
                }
            }

            val ruleForceIncluded = matchedRules.any { it.actionIncludeInCard }
            val rulePinned = matchedRules.any { it.actionPinToTop }
            val ruleHighlightColor = matchedRules.firstOrNull { it.actionHighlight }?.highlightColorArgb

            val rawNotifColor = notification.color
            val accentColorArgb: Int? = if (
                rawNotifColor != Notification.COLOR_DEFAULT &&
                AndroidColor.alpha(rawNotifColor) > 0
            ) {
                (0xFF000000.toInt() or (rawNotifColor and 0x00FFFFFF))
            } else {
                val mediaArtColor = if (isMedia) {
                    runCatching {
                        (largeIconBitmap ?: loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, iconPx))
                            ?.asAndroidBitmap()
                            ?.let { extractDominantColorFromBitmap(it) }
                    }.getOrNull()
                } else {
                    null
                }
                mediaArtColor ?: getCachedIconColor(sbn.packageName) {
                    runCatching {
                        appIcon?.asAndroidBitmap()?.let { extractDominantColorFromBitmap(it) }
                    }.getOrNull()
                }
            }

            val (channelId, channelName) = resolveChannelInfo(sbn)
            val item = ActiveNotificationItem(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                subText = subText,
                title = resolvedTitle.ifEmpty { appName },
                text = text,
                postTime = sbn.postTime,
                isClearable = sbn.isClearable,
                isOngoing = isOngoing,
                isMedia = isMedia,
                category = notification.category,
                appIcon = appIcon,
                largeIcon = largeIconBitmap,
                contentIntent = notification.contentIntent,
                actions = actions,
                isGroupConversation = parsedConversation.isGroupConversation,
                conversationAvatar = conversationAvatar,
                bigPicture = bigPicture,
                bigPictureDescription = bigPictureDescription,
                messages = messages,
                chronometer = chronometerInfo,
                callInfo = callInfo,
                progress = progressInfo,
                mediaProgress = mediaProgress,
                accentColorArgb = accentColorArgb,
                isRulePinned = rulePinned,
                ruleHighlightColorArgb = ruleHighlightColor,
                isRuleForceIncluded = ruleForceIncluded,
                customContentView = customContentView,
                customBigContentView = customBigContentView,
                channelId = channelId,
                channelName = channelName
            )
            SingleParseOutcome.Published(
                ParsedNotificationRecord(
                    item = item,
                    skipHistory = skipHistory,
                    ruleMatch = ruleMatchSummary,
                    isGroupSummary = isSummary,
                    groupId = groupIdOf(sbn)
                )
            )
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to parse notification from ${sbn.packageName}", err)
        }.getOrDefault(SingleParseOutcome.Ignore)
    }

    private fun publishParsedSnapshot(): List<ActiveNotificationItem> {
        val sorted = parsedByKey.values
            .asSequence()
            .filterNot { pendingCancelKeys.containsKey(it.item.key) }
            .map { it.item }
            .sortedWith(
                compareByDescending<ActiveNotificationItem> { it.isRulePinned }
                    .thenByDescending { it.isMedia }
                    .thenByDescending { it.postTime }
            )
            .toList()
        NotificationHub.publish(sorted)
        return sorted
    }

    private fun flushIncrementalUpdatesInternal() {
        if (!initialSyncDone) {
            syncActiveNotificationsInternal()
            return
        }
        pruneExpiredPendingCancels()

        val drainedPosted = LinkedHashMap<String, StatusBarNotification>()
        val drainedRemoved = LinkedHashSet<String>()
        pendingDeltas.keys.toList().forEach { key ->
            when (val delta = pendingDeltas.remove(key)) {
                is PendingNotifDelta.Posted -> {
                    if (!pendingCancelKeys.containsKey(key)) {
                        drainedPosted[key] = delta.sbn
                    }
                }
                PendingNotifDelta.Removed -> drainedRemoved.add(key)
                null -> Unit
            }
        }
        val drainedMedia = LinkedHashSet<String>()
        pendingMediaKeys.toList().forEach { key ->
            if (pendingMediaKeys.remove(key)) {
                drainedMedia.add(key)
            }
        }

        if (drainedPosted.isEmpty() && drainedRemoved.isEmpty() && drainedMedia.isEmpty()) {
            return
        }

        val hideOngoingForHistory = NotificationHub.hideOngoingNotifications
        val changedHistoryEligible = mutableListOf<ActiveNotificationItem>()
        val ruleHandledForHistory = mutableListOf<ActiveNotificationItem>()
        val changedRuleMatches = HashMap<String, Pair<String, String>>()
        val affectedGroups = LinkedHashSet<Pair<String, String>>()
        var stateChanged = false

        // 1. Apply removals (O(1) per removed key)
        drainedRemoved.forEach { key ->
            val oldRaw = rawActiveByKey.remove(key)
            val oldParsed = parsedByKey.remove(key)
            unregisterMediaSession(key)
            if (oldRaw != null || oldParsed != null) {
                stateChanged = true
            }
            if (oldRaw != null && !isGroupSummary(oldRaw)) {
                groupIdOf(oldRaw)?.let { affectedGroups.add(it) }
            }
        }

        // 2a. Pre-populate rawActiveByKey with the entire batch first so summaries arriving
        // in the same batch before their children see the children and skip rule/history side effects
        drainedPosted.values.forEach { sbn ->
            val prevRaw = rawActiveByKey.put(sbn.key, sbn)
            if (prevRaw != null && !isGroupSummary(prevRaw)) {
                val prevGid = groupIdOf(prevRaw)
                if (prevGid != null && prevGid != groupIdOf(sbn)) {
                    affectedGroups.add(prevGid)
                }
            }
            if (!isGroupSummary(sbn)) {
                groupIdOf(sbn)?.let { affectedGroups.add(it) }
            }
        }

        // 2b. Parse posted/updated notifications
        drainedPosted.values.forEach { sbn ->
            val key = sbn.key
            val isSummary = isGroupSummary(sbn)
            val gid = groupIdOf(sbn)
            if (isSummary && gid != null && hasActiveNonSummaryChild(gid)) {
                if (parsedByKey.remove(key) != null) {
                    stateChanged = true
                }
                unregisterMediaSession(key)
                return@forEach
            }
            when (val outcome = parseSingleNotification(sbn, hideOngoingForHistory)) {
                is SingleParseOutcome.Published -> {
                    val rec = outcome.record
                    parsedByKey[key] = rec
                    if (!rec.item.isMedia) {
                        unregisterMediaSession(key)
                    }
                    rec.ruleMatch?.let { changedRuleMatches[key] = it }
                    if (!rec.skipHistory && !(hideOngoingForHistory && (rec.item.isOngoing || !rec.item.isClearable))) {
                        changedHistoryEligible.add(rec.item)
                    }
                    stateChanged = true
                }
                is SingleParseOutcome.RuleHandled -> {
                    rawActiveByKey.remove(key)
                    if (parsedByKey.remove(key) != null) {
                        stateChanged = true
                    }
                    unregisterMediaSession(key)
                    outcome.ruleMatch?.let { changedRuleMatches[key] = it }
                    outcome.historyItem?.let { ruleHandledForHistory.add(it) }
                }
                SingleParseOutcome.Ignore -> {
                    if (parsedByKey.remove(key) != null) {
                        stateChanged = true
                    }
                    unregisterMediaSession(key)
                }
            }
        }

        // 3. Reconcile group summaries ONLY for groups whose child membership changed
        affectedGroups.forEach { gid ->
            if (hasActiveNonSummaryChild(gid)) {
                val summaryKeysToHide = parsedByKey.entries
                    .filter { (_, rec) -> rec.isGroupSummary && rec.groupId == gid }
                    .map { it.key }
                summaryKeysToHide.forEach { k ->
                    if (parsedByKey.remove(k) != null) {
                        stateChanged = true
                    }
                    unregisterMediaSession(k)
                }
            } else {
                val unmaskedSummaries = rawActiveByKey.values.filter { sbn ->
                    !pendingCancelKeys.containsKey(sbn.key) &&
                        isGroupSummary(sbn) &&
                        groupIdOf(sbn) == gid &&
                        sbn.key !in parsedByKey
                }
                unmaskedSummaries.forEach { summarySbn ->
                    when (val outcome = parseSingleNotification(summarySbn, hideOngoingForHistory)) {
                        is SingleParseOutcome.Published -> {
                            val rec = outcome.record
                            parsedByKey[summarySbn.key] = rec
                            rec.ruleMatch?.let { changedRuleMatches[summarySbn.key] = it }
                            if (!rec.skipHistory && !(hideOngoingForHistory && (rec.item.isOngoing || !rec.item.isClearable))) {
                                changedHistoryEligible.add(rec.item)
                            }
                            stateChanged = true
                        }
                        is SingleParseOutcome.RuleHandled -> {
                            rawActiveByKey.remove(summarySbn.key)
                            outcome.ruleMatch?.let { changedRuleMatches[summarySbn.key] = it }
                            outcome.historyItem?.let { ruleHandledForHistory.add(it) }
                        }
                        SingleParseOutcome.Ignore -> Unit
                    }
                }
            }
        }

        // 4. Refresh MediaProgressInfo ONLY for changed media session keys
        drainedMedia.forEach { key ->
            if (key in drainedPosted || key in drainedRemoved) return@forEach
            val existing = parsedByKey[key] ?: return@forEach
            val rawSbn = rawActiveByKey[key] ?: return@forEach
            if (!existing.item.isMedia) return@forEach
            val updatedProgress = extractMediaProgress(key, rawSbn.notification?.extras)
            if (updatedProgress != existing.item.mediaProgress) {
                parsedByKey[key] = existing.copy(item = existing.item.copy(mediaProgress = updatedProgress))
                stateChanged = true
            }
        }

        val published = if (stateChanged) publishParsedSnapshot() else null

        if (published != null || ruleHandledForHistory.isNotEmpty() || drainedRemoved.isNotEmpty()) {
            val activeKeySet = parsedByKey.keys
                .asSequence()
                .filterNot { pendingCancelKeys.containsKey(it) }
                .toCollection(HashSet())
            val mediaCount = published?.count { it.isMedia } ?: parsedByKey.values.count { it.item.isMedia }
            val syncSummary = "inc: raw=${rawActiveByKey.size} published=${activeKeySet.size} media=$mediaCount ruleHandled=${ruleHandledForHistory.size}"
            if (syncSummary != lastLoggedSyncSummary) {
                lastLoggedSyncSummary = syncSummary
                LauncherLogger.d(TAG, syncSummary)
            }

            if (changedHistoryEligible.isNotEmpty() || ruleHandledForHistory.isNotEmpty() || drainedRemoved.isNotEmpty()) {
                NotificationHistoryStore.syncActiveNotifications(
                    context = applicationContext,
                    activeItems = changedHistoryEligible,
                    enabled = NotificationHub.historyEnabled,
                    maxEntries = NotificationHub.historyLimit,
                    allActiveKeys = activeKeySet,
                    ruleMatchesByKey = changedRuleMatches,
                    dismissedItems = ruleHandledForHistory
                )
            }

            if (drainedPosted.isNotEmpty()) {
                val appCtx = applicationContext
                val nowSyncMs = System.currentTimeMillis()
                NotificationSnoozeStore.preloadFromBackground(appCtx)
                NotificationSnoozeStore.pruneExpiredOrReappeared(activeKeySet, nowSyncMs, appCtx)
            }
        }
    }

    private fun syncActiveNotificationsInternal() {
        pruneExpiredPendingCancels()
        // Clear any queued incremental deltas before taking a full snapshot so deltas arriving
        // concurrently during this sync remain queued for a follow-up incremental flush.
        pendingDeltas.clear()
        pendingMediaKeys.clear()

        var fetchFailed = false
        val rawList = runCatching { activeNotifications?.toList().orEmpty() }
            .onFailure { err ->
                fetchFailed = true
                LauncherLogger.e(TAG, "Failed to fetch activeNotifications", err)
            }
            .getOrDefault(emptyList())
            .filterNot { pendingCancelKeys.containsKey(it.key) }

        if (fetchFailed) {
            if (!isServiceDestroyed) {
                scheduleSync(500L)
            }
            return
        }

        rawActiveByKey.clear()
        parsedByKey.clear()
        rawList.forEach { sbn -> rawActiveByKey[sbn.key] = sbn }

        val activeMediaKeys = HashSet<String>()
        val hideOngoingForHistory = NotificationHub.hideOngoingNotifications
        val ruleHandledForHistory = mutableListOf<ActiveNotificationItem>()
        val ruleMatchesByKey = HashMap<String, Pair<String, String>>()

        // Identify groups that already have non-summary children so we hide redundant group headers
        val groupsWithChildren = rawList
            .asSequence()
            .filter { !isGroupSummary(it) }
            .mapNotNull { groupIdOf(it) }
            .toSet()

        rawList.forEach { sbn ->
            val isSummary = isGroupSummary(sbn)
            val groupId = groupIdOf(sbn)
            if (isSummary && groupId != null && groupId in groupsWithChildren) {
                return@forEach
            }
            when (val outcome = parseSingleNotification(sbn, hideOngoingForHistory)) {
                is SingleParseOutcome.Published -> {
                    val rec = outcome.record
                    parsedByKey[sbn.key] = rec
                    if (rec.item.isMedia) activeMediaKeys.add(sbn.key)
                    rec.ruleMatch?.let { ruleMatchesByKey[sbn.key] = it }
                }
                is SingleParseOutcome.RuleHandled -> {
                    rawActiveByKey.remove(sbn.key)
                    outcome.ruleMatch?.let { ruleMatchesByKey[sbn.key] = it }
                    outcome.historyItem?.let { ruleHandledForHistory.add(it) }
                }
                SingleParseOutcome.Ignore -> Unit
            }
        }

        if (!fetchFailed) {
            initialSyncDone = true
        }

        // Unregister callbacks for media sessions whose notifications are gone
        mediaSessions.keys.toList().forEach { key ->
            if (key !in activeMediaKeys) {
                unregisterMediaSession(key)
            }
        }

        val mapped = publishParsedSnapshot()
        val syncSummary = "sync: raw=${rawList.size} published=${mapped.size} media=${activeMediaKeys.size} ruleHandled=${ruleHandledForHistory.size}"
        if (syncSummary != lastLoggedSyncSummary) {
            lastLoggedSyncSummary = syncSummary
            LauncherLogger.d(TAG, syncSummary)
        }

        val activeKeySet = mapped.mapTo(HashSet()) { it.key }
        val historyEligible = parsedByKey.values
            .asSequence()
            .filterNot { pendingCancelKeys.containsKey(it.item.key) }
            .filter { rec ->
                !rec.skipHistory && !(hideOngoingForHistory && (rec.item.isOngoing || !rec.item.isClearable))
            }
            .map { it.item }
            .toList()
        NotificationHistoryStore.syncActiveNotifications(
            context = applicationContext,
            activeItems = historyEligible,
            enabled = NotificationHub.historyEnabled,
            maxEntries = NotificationHub.historyLimit,
            allActiveKeys = activeKeySet,
            ruleMatchesByKey = ruleMatchesByKey,
            dismissedItems = ruleHandledForHistory
        )
        val appCtx = applicationContext
        val nowSyncMs = System.currentTimeMillis()
        NotificationSnoozeStore.preloadFromBackground(appCtx)
        NotificationSnoozeStore.pruneExpiredOrReappeared(activeKeySet, nowSyncMs, appCtx)
    }

    private fun resolveChannelInfo(sbn: StatusBarNotification): Pair<String?, String?> {
        val channelId = runCatching {
            sbn.notification?.channelId?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val channelName = runCatching {
            val ranking = NotificationListenerService.Ranking()
            if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                ranking.channel?.name?.toString()?.trim()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }.getOrNull()
        return channelId to channelName
    }

    private fun summarizeRuleMatches(matchedRules: List<NotificationRule>): Pair<String, String>? {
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
            if (rule.actionIncludeInCard) actions.add("Show")
        }
        return names.joinToString(", ") to actions.joinToString(", ")
    }

    @Suppress("DEPRECATION")
    private fun getMediaTokenFromBundle(extras: Bundle?): MediaSession.Token? {
        if (extras == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
        }
    }

    private fun extractMediaProgress(
        sbnKey: String,
        extras: Bundle?
    ): MediaProgressInfo? {
        val token = getMediaTokenFromBundle(extras)
        if (token != null) {
            val handle = ensureMediaSessionHandle(sbnKey, token)
            if (handle != null) {
                val duration = runCatching {
                    handle.controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                }.getOrDefault(0L).coerceAtLeast(0L)
                val pbState = runCatching { handle.controller.playbackState }.getOrNull()
                if (pbState != null) {
                    val isPlaying = pbState.state == PlaybackState.STATE_PLAYING
                    val hasDuration = duration > 0L && pbState.position >= 0L
                    val speed = if (hasDuration && isPlaying) {
                        pbState.playbackSpeed.takeIf { it > 0f } ?: 1f
                    } else {
                        0f
                    }
                    val updateTime = pbState.lastPositionUpdateTime
                        .takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
                    val canSeek = hasDuration && (pbState.actions and PlaybackState.ACTION_SEEK_TO) != 0L
                    return MediaProgressInfo(
                        positionMs = if (hasDuration) pbState.position.coerceIn(0L, duration) else 0L,
                        durationMs = if (hasDuration) duration else 0L,
                        playbackSpeed = speed,
                        updateTimeElapsedMs = updateTime,
                        isPlaying = isPlaying,
                        canSeek = canSeek,
                        isTimeBased = hasDuration
                    )
                }
            }
        }

        // Fallback for media notifications reporting progress via standard notification extras
        if (extras != null) {
            val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
            if (!indeterminate && max > 0 && progress in 0..max) {
                return MediaProgressInfo(
                    positionMs = progress.toLong(),
                    durationMs = max.toLong(),
                    playbackSpeed = 0f,
                    updateTimeElapsedMs = SystemClock.elapsedRealtime(),
                    isPlaying = false,
                    canSeek = false,
                    isTimeBased = false
                )
            }
        }
        return null
    }

    private fun ensureMediaSessionHandle(
        sbnKey: String,
        token: MediaSession.Token
    ): ActiveMediaSessionHandle? {
        val existing = mediaSessions[sbnKey]
        if (existing != null && existing.token == token) {
            return existing
        }
        if (existing != null) {
            mediaSessions.remove(sbnKey)
            runCatching { existing.controller.unregisterCallback(existing.callback) }
        }
        return runCatching {
            val controller = MediaController(applicationContext, token)
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    scheduleMediaKeyUpdate(sbnKey, 120L)
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    scheduleMediaKeyUpdate(sbnKey, 120L)
                }

                override fun onSessionDestroyed() {
                    unregisterMediaSession(sbnKey)
                    scheduleMediaKeyUpdate(sbnKey, 120L)
                }
            }
            controller.registerCallback(callback, mainHandler)
            val created = ActiveMediaSessionHandle(token, controller, callback)
            mediaSessions[sbnKey] = created
            created
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to attach MediaController for $sbnKey", err)
        }.getOrNull()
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

    private fun extractMessagingConversation(
        sbnKey: String,
        sourcePackageName: String,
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

    private fun extractNotificationBigPicture(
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

    private fun loadIconPreservingAspect(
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
            icon.loadDrawable(this@LauncherNotificationListenerService)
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
            drawable.setBounds(0, 0, dstW, dstH)
            drawable.draw(canvas)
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
                val scaled = Bitmap.createScaledBitmap(src, dstW, dstH, true)
                if (copiedFromHardware && scaled !== src) src.recycle()
                scaled
            } else {
                src
            }
            finalBmp.asImageBitmap()
        }.getOrNull()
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
            while ((maxOf(rawW, rawH) / (sample * 2)) >= maxDimPx) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val finalBmp = if (bitmap.width > maxDimPx || bitmap.height > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                val dstW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val dstH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
                if (scaled !== bitmap) bitmap.recycle()
                scaled
            } else {
                bitmap
            }
            finalBmp.asImageBitmap()
        }.getOrNull()
    }

    private fun pruneFingerprintMap(map: ConcurrentHashMap<String, Long>) {
        if (map.size <= 200) return
        val cutoff = System.currentTimeMillis() - 6 * 60 * 60 * 1000L
        val it = map.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value < cutoff) it.remove()
        }
    }

    private fun triggerActionPendingIntent(pendingIntent: PendingIntent) {
        runCatching {
            PendingIntentCompat.send(pendingIntent)
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Auto-tap notification PendingIntent failed", err)
        }
    }

    companion object {
        private const val TAG = "NotifListenerService"
        private const val MAX_PARSED_MESSAGES = 20
        private const val PENDING_CANCEL_TTL_MS = 3_000L
        private const val MIN_SYNC_INTERVAL_MS = 120L
        private const val MAX_CACHED_ICONS = 96
        private const val MAX_CACHED_RESOURCE_ICONS = 96
        private const val MAX_CACHED_PACKAGE_RESOURCES = 24
    }
}

/**
 * Extracts a vibrant representative color from a small notification/app icon bitmap
 * using 24 HSV hue buckets (zero external dependencies, fast on small icon bitmaps).
 */
private fun extractDominantColorFromBitmap(bitmap: Bitmap): Int? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null

    val pixels = IntArray(w * h)
    runCatching { bitmap.getPixels(pixels, 0, w, 0, 0, w, h) }.onFailure { return null }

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
private fun isActionBitmapMonochrome(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return true
    val pixels = IntArray(w * h)
    runCatching { bitmap.getPixels(pixels, 0, w, 0, 0, w, h) }.onFailure { return true }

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
