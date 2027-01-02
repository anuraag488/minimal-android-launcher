package com.anu.launcher.service
import java.util.concurrent.atomic.AtomicBoolean
import com.anu.launcher.core.runQuietly

import android.content.pm.LauncherApps
import android.os.UserManager
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import com.anu.launcher.core.SerializedIoQueue
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.LauncherContainer
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.needsNotificationMonitoring
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.NotificationSnoozeStore
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

private class CachedBox<T>(val value: T)

private sealed interface PendingNotifDelta {
    data class Posted(val sbn: StatusBarNotification) : PendingNotifDelta
    data class Removed(val groupId: Pair<String, String>? = null) : PendingNotifDelta
}

class LauncherNotificationListenerService : NotificationListenerService() {

    private val cacheLock = Any()
    private val appLabelCache = LruCache<String, String>(MAX_CACHED_ICONS)
    private val iconCache = object : LruCache<String, CachedBox<ImageBitmap?>>(MAX_ICON_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedBox<ImageBitmap?>): Int {
            val bmp = value.value ?: return 1
            return ((bmp.width.toLong() * bmp.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }
    private val actionResIconCache = object : LruCache<String, CachedBox<ImageBitmap?>>(MAX_ACTION_RES_ICON_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedBox<ImageBitmap?>): Int {
            val bmp = value.value ?: return 1
            return ((bmp.width.toLong() * bmp.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }
    private val iconColorCache = LruCache<String, CachedBox<Int?>>(MAX_CACHED_ICONS)
    private val packageResourcesCache = LruCache<String, CachedBox<Resources?>>(MAX_CACHED_PACKAGE_RESOURCES)
    internal val pendingCancelKeys = ConcurrentHashMap<String, Long>()
    internal val processedOtpFingerprints = ConcurrentHashMap<RuleActionFingerprint, Long>()
    internal val processedAutoTapFingerprints = ConcurrentHashMap<RuleActionFingerprint, Long>()
    internal val processedSnoozeFingerprints = ConcurrentHashMap<RuleActionFingerprint, Long>()
    internal val mediaSessions = ConcurrentHashMap<String, ActiveMediaSessionHandle>()
    internal val connectionEpoch = AtomicLong(0L)
    // Cached system services and reusable Ranking accessed exclusively on syncQueue
    internal val cachedLauncherApps: LauncherApps? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        getSystemService(LauncherApps::class.java)
    }
    internal val cachedUserManager: UserManager? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        getSystemService(UserManager::class.java)
    }
    internal val reusableRanking = Ranking()

    // Per-key live notification state maintained exclusively on syncQueue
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
    internal val mainHandler = Handler(Looper.getMainLooper())
    internal var pendingOtpClearRunnable: Runnable? = null
    private val syncQueue = SerializedIoQueue()
    @Volatile
    internal var isServiceDestroyed: Boolean = false

    @Volatile
    internal var isConnected: Boolean = false
    private val syncPending = AtomicBoolean(false)
    private val incrementalFlushPending = AtomicBoolean(false)
    @Volatile
    private var lastSyncCompletedElapsedMs: Long = 0L
    @Volatile
    private var lastLoggedSyncSummary: String = ""
    @Volatile
    private var consecutiveFetchFailures: Int = 0

    private val syncTask: () -> Unit = {
        if (syncPending.compareAndSet(true, false) && isConnected && !isServiceDestroyed) {
            try {
                syncActiveNotificationsInternal()
            } finally {
                lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
            }
        }
    }

    private val syncTriggerRunnable = Runnable {
        if (!isConnected || isServiceDestroyed) {
            syncPending.set(false)
            return@Runnable
        }
        syncQueue.execute(syncTask)
    }

    private val incrementalFlushTask: () -> Unit = {
        if (incrementalFlushPending.compareAndSet(true, false) && isConnected && !isServiceDestroyed) {
            if (!syncPending.get() && !isHydrationInProgress) {
                try {
                    flushIncrementalUpdatesInternal()
                } finally {
                    lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
                }
            }
        }
    }

    private val incrementalFlushTriggerRunnable = Runnable {
        if (!isConnected || isServiceDestroyed) {
            incrementalFlushPending.set(false)
            return@Runnable
        }
        syncQueue.execute(incrementalFlushTask)
    }

    private fun postSyncTask(block: () -> Unit) {
        if (isServiceDestroyed) return
        syncQueue.execute {
            if (!isServiceDestroyed) {
                block()
            }
        }
    }

    internal fun scheduleSync(delayMs: Long = 35L) {
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
        mainHandler.removeCallbacks(incrementalFlushTriggerRunnable)
        incrementalFlushPending.set(false)
        if (delayMs <= 0L) {
            mainHandler.removeCallbacks(syncTriggerRunnable)
            syncPending.set(true)
            syncQueue.execute(syncTask)
            return
        }
        if (!syncPending.compareAndSet(false, true)) return
        val elapsed = SystemClock.elapsedRealtime() - lastSyncCompletedElapsedMs
        val effectiveDelay = if (elapsed in 0L until MIN_SYNC_INTERVAL_MS) {
            (MIN_SYNC_INTERVAL_MS - elapsed).coerceAtLeast(delayMs)
        } else {
            delayMs
        }
        mainHandler.postDelayed(syncTriggerRunnable, effectiveDelay)
    }

    private fun scheduleIncrementalFlush(delayMs: Long = 35L) {
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
        if (syncPending.get() || isHydrationInProgress) return
        if (!incrementalFlushPending.compareAndSet(false, true)) return
        val elapsed = SystemClock.elapsedRealtime() - lastSyncCompletedElapsedMs
        val effectiveDelay = if (elapsed in 0L until MIN_SYNC_INTERVAL_MS) {
            (MIN_SYNC_INTERVAL_MS - elapsed).coerceAtLeast(delayMs)
        } else {
            delayMs
        }
        mainHandler.postDelayed(incrementalFlushTriggerRunnable, effectiveDelay)
    }

    internal fun scheduleMediaKeyUpdate(sbnKey: String, delayMs: Long = 120L) {
        if (!NotificationHub.shouldTrackMediaSessions) return
        pendingMediaKeys.add(sbnKey)
        scheduleIncrementalFlush(delayMs)
    }

    private fun clearDisposableCaches() {
        synchronized(cacheLock) {
            appLabelCache.evictAll()
            iconCache.evictAll()
            actionResIconCache.evictAll()
            iconColorCache.evictAll()
            packageResourcesCache.evictAll()
        }
    }

    private fun clearRuleFingerprints() {
        processedOtpFingerprints.clear()
        processedAutoTapFingerprints.clear()
        processedSnoozeFingerprints.clear()
    }

    internal fun evictPackageCaches(packageName: String) {
        if (packageName.isBlank()) return
        val resPrefix = "res:$packageName:"
        val profilePrefix = "$packageName#u"
        synchronized(cacheLock) {
            appLabelCache.remove(packageName)
            iconCache.remove(packageName)
            iconColorCache.remove(packageName)
            packageResourcesCache.remove(packageName)
            iconCache.snapshot().keys.forEach { key ->
                if (key.startsWith(profilePrefix)) iconCache.remove(key)
            }
            iconColorCache.snapshot().keys.forEach { key ->
                if (key.startsWith(profilePrefix)) iconColorCache.remove(key)
            }
            actionResIconCache.snapshot().keys.forEach { key ->
                if (key.startsWith(resPrefix)) {
                    actionResIconCache.remove(key)
                }
            }
        }
    }

    internal fun getCachedAppLabel(packageName: String): String {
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

    internal fun getCachedAppIcon(packageName: String, loader: () -> ImageBitmap?): ImageBitmap? {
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

    internal fun getCachedIconColor(packageName: String, loader: () -> Int?): Int? {
        synchronized(cacheLock) {
            iconColorCache.get(packageName)?.let { return it.value }
        }
        val loaded = loader()
        synchronized(cacheLock) {
            iconColorCache.put(packageName, CachedBox(loaded))
        }
        return loaded
    }

    internal fun getCachedPackageResources(packageName: String): Resources? {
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
    internal fun loadNotificationIconBitmap(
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
            icon.loadDrawable(applicationContext)?.toImageBitmap(sizePx)
        }.getOrNull()
    }

    private fun clearMediaSessions() {
        connectionEpoch.incrementAndGet()
        mainHandler.removeCallbacks(syncTriggerRunnable)
        mainHandler.removeCallbacks(incrementalFlushTriggerRunnable)
        syncPending.set(false)
        incrementalFlushPending.set(false)
        val keys = mediaSessions.keys.toList()
        keys.forEach { k ->
            mediaSessions.remove(k)?.let { handle ->
                runQuietly { handle.controller.unregisterCallback(handle.callback) }
            }
        }
    }

    private fun clearIncrementalState() {
        pendingDeltas.clear()
        pendingMediaKeys.clear()
        initialSyncDone = false
        syncQueue.execute {
            rawActiveByKey.clear()
            parsedByKey.clear()
            initialSyncDone = false
        }
    }

    internal fun suspendMediaSessionsForBackground() {
        pendingMediaKeys.clear()
        val keys = mediaSessions.keys.toList()
        keys.forEach { k ->
            mediaSessions.remove(k)?.let { handle ->
                runQuietly { handle.controller.unregisterCallback(handle.callback) }
            }
        }
    }

    internal fun resumeMediaSessionsForForeground() {
        if (!isConnected || isServiceDestroyed || !NotificationHub.shouldTrackMediaSessions) return
        if (!initialSyncDone) {
            scheduleSync(0L)
            return
        }
        postSyncTask {
            if (!isConnected || isServiceDestroyed || !NotificationHub.shouldTrackMediaSessions) return@postSyncTask
            val hideOngoingForHistory = NotificationHub.hideOngoingNotifications
            var hydratedAny = false
            var anyMedia = false
            parsedByKey.keys.toList().forEach { key ->
                val rec = parsedByKey[key] ?: return@forEach
                if (!rec.visualsHydrated) {
                    val rawSbn = rawActiveByKey[key]
                    if (rawSbn != null) {
                        val hydrated = parseSingleNotification(
                            sbn = rawSbn,
                            hideOngoingForHistory = hideOngoingForHistory,
                            includeVisuals = true,
                            evaluateRuleActions = false
                        )
                        if (hydrated is SingleParseOutcome.Published) {
                            parsedByKey[key] = hydrated.record
                            hydratedAny = true
                        }
                    }
                } else if (rec.item.isMedia) {
                    pendingMediaKeys.add(key)
                    anyMedia = true
                }
            }
            if (hydratedAny) {
                publishParsedSnapshot()
            }
            if (anyMedia) {
                scheduleIncrementalFlush(20L)
            }
        }
    }

    internal fun enterStandbyMode() {
        consecutiveFetchFailures = 0
        clearMediaSessions()
        clearIncrementalState()
        clearDisposableCaches()
        clearRuleFingerprints()
        pendingCancelKeys.clear()
        lastLoggedSyncSummary = ""
        if (NotificationHub.activeService === this) {
            NotificationHub.publish(emptyList())
        }
        LauncherLogger.d(TAG, "Entered notification standby (no active consumers)")
    }

    internal fun seekMedia(key: String, positionMs: Long) {
        val handle = mediaSessions[key] ?: return
        runQuietly {
            handle.controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        }
        scheduleMediaKeyUpdate(key, 160L)
    }

    private var lastConfigNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
    private var lastConfigDensityDpi: Int = 0
    private var lastConfigLocaleTags: String = ""

    private fun captureConfigurationFingerprint(config: Configuration) {
        lastConfigNightMode = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        lastConfigDensityDpi = config.densityDpi
        lastConfigLocaleTags = config.locales.toLanguageTags()
    }

    override fun onCreate() {
        super.onCreate()
        isServiceDestroyed = false
        captureConfigurationFingerprint(resources.configuration)
        LauncherLogger.init(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
        consecutiveFetchFailures = 0
        pendingCancelKeys.clear()
        NotificationHub.activeService = this
        LauncherLogger.i(TAG, "Notification listener connected")
        val epochAtConnect = connectionEpoch.get()
        if (isServiceDestroyed) return
        isHydrationInProgress = true
        postSyncTask {
            try {
                if (!NotificationHub.rulesLoaded) {
                    try {
                        val savedState = LauncherContainer.from(applicationContext).loadedStateOrNull()
                            ?: LauncherStorage(applicationContext).load()
                        NotificationHub.applyInitialConfigIfUnloaded(
                            initialRules = savedState.notificationRules,
                            historyEnabled = savedState.settings.notificationHistoryEnabled,
                            historyLimit = savedState.settings.notificationHistoryLimit,
                            hideOngoing = savedState.settings.hideOngoingNotifications,
                            monitoringEnabled = savedState.needsNotificationMonitoring()
                        )
                    } catch (err: Throwable) {
                        if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                        LauncherLogger.e(TAG, "Failed to load notification rules on listener connect", err)
                    }
                }
                if (isConnected && !isServiceDestroyed && connectionEpoch.get() == epochAtConnect) {
                    if (NotificationHub.isMonitoringActive) {
                        syncActiveNotificationsInternal()
                    } else {
                        enterStandbyMode()
                    }
                }
            } finally {
                isHydrationInProgress = false
                lastSyncCompletedElapsedMs = SystemClock.elapsedRealtime()
                if (
                    isConnected &&
                    !isServiceDestroyed &&
                    NotificationHub.isMonitoringActive &&
                    connectionEpoch.get() == epochAtConnect &&
                    (pendingDeltas.isNotEmpty() || pendingMediaKeys.isNotEmpty())
                ) {
                    scheduleIncrementalFlush(35L)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        LauncherLogger.i(TAG, "Notification listener disconnected")
        isConnected = false
        consecutiveFetchFailures = 0
        pendingCancelKeys.clear()
        initialSyncDone = false
        isHydrationInProgress = false
        clearMediaSessions()
        clearIncrementalState()
        clearDisposableCaches()
        clearRuleFingerprints()
        pendingOtpClearRunnable = null
        mainHandler.removeCallbacksAndMessages(null)
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
        }
        NotificationHub.publish(emptyList())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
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
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
        if (sbn == null) {
            scheduleSync(35L)
            return
        }
        val key = sbn.key
        val removedGroupId = if (!isGroupSummary(sbn)) groupIdOf(sbn) else null
        pendingCancelKeys.remove(key)
        pendingMediaKeys.remove(key)
        pendingDeltas[key] = PendingNotifDelta.Removed(removedGroupId)
        mediaSessions.remove(key)?.let { handle ->
            runQuietly { handle.controller.unregisterCallback(handle.callback) }
        }
        scheduleIncrementalFlush(35L)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val newDensityDpi = newConfig.densityDpi
        val newLocaleTags = newConfig.locales.toLanguageTags()
        val nightChanged = newNightMode != lastConfigNightMode
        val densityChanged = newDensityDpi != lastConfigDensityDpi
        val localeChanged = newLocaleTags != lastConfigLocaleTags
        if (!nightChanged && !densityChanged && !localeChanged) {
            return
        }
        lastConfigNightMode = newNightMode
        lastConfigDensityDpi = newDensityDpi
        lastConfigLocaleTags = newLocaleTags
        synchronized(cacheLock) {
            if (localeChanged) {
                appLabelCache.evictAll()
            }
            iconCache.evictAll()
            actionResIconCache.evictAll()
            iconColorCache.evictAll()
            packageResourcesCache.evictAll()
        }
        if (initialSyncDone && !isServiceDestroyed && NotificationHub.isMonitoringActive) {
            scheduleSync(120L)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            clearDisposableCaches()
        }
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        clearDisposableCaches()
    }

    override fun onDestroy() {
        isServiceDestroyed = true
        if (NotificationHub.activeService === this) {
            NotificationHub.activeService = null
            NotificationHub.publish(emptyList())
        }
        pendingCancelKeys.clear()
        clearMediaSessions()
        clearDisposableCaches()
        clearRuleFingerprints()
        pendingOtpClearRunnable = null
        mainHandler.removeCallbacksAndMessages(null)
        syncPending.set(false)
        incrementalFlushPending.set(false)
        pendingDeltas.clear()
        pendingMediaKeys.clear()
        initialSyncDone = false
        isHydrationInProgress = false
        syncQueue.execute {
            rawActiveByKey.clear()
            parsedByKey.clear()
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

    internal fun snoozeWithCleanup(key: String, durationMs: Long) {
        val safeDurationMs = durationMs.coerceIn(60_000L, 24L * 60L * 60L * 1000L)
        pendingCancelKeys[key] = System.currentTimeMillis()
        NotificationHub.removeKeys(setOf(key))
        postSyncTask {
            val snoozed = runCatching {
                snoozeNotification(key, safeDurationMs)
                true
            }.onFailure { err ->
                LauncherLogger.e(TAG, "Failed to snooze notification $key", err)
                pendingCancelKeys.remove(key)
                scheduleSync(150L)
            }.getOrDefault(false)
            if (snoozed) {
                rawActiveByKey.remove(key)
                parsedByKey.remove(key)
                unregisterMediaSession(key)
            }
        }
    }

    internal fun unsnoozeNow(key: String) {
        pendingCancelKeys.remove(key)
        postSyncTask {
            try { snoozeNotification(key, 100L) } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to restore snoozed notification $key", err)
            }
            scheduleSync(250L)
        }
    }

    internal fun dismissWithGroupCleanup(key: String) {
        pendingCancelKeys[key] = System.currentTimeMillis()
        NotificationHub.removeKeys(setOf(key))
        postSyncTask { dismissWithGroupCleanupInternal(key) }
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
            runQuietly { cancelNotification(k) }
            rawActiveByKey.remove(k)
            parsedByKey.remove(k)
            unregisterMediaSession(k)
        }
        NotificationHub.removeKeys(keysToCancel)
    }

    internal fun clearAllClearableWithGroupCleanup() {
        postSyncTask { clearAllClearableWithGroupCleanupInternal() }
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
            runQuietly { cancelNotification(k) }
            rawActiveByKey.remove(k)
            parsedByKey.remove(k)
            unregisterMediaSession(k)
        }
        NotificationHub.removeKeys(keysToCancel)
    }

    internal fun groupIdOf(sbn: StatusBarNotification): Pair<String, String>? =
        sbn.groupKey?.let { sbn.packageName to it }

    private fun hasActiveNonSummaryChild(groupId: Pair<String, String>): Boolean {
        return rawActiveByKey.values.any { sbn ->
            !pendingCancelKeys.containsKey(sbn.key) &&
                !isGroupSummary(sbn) &&
                groupIdOf(sbn) == groupId
        }
    }

    internal fun unregisterMediaSession(key: String) {
        mediaSessions.remove(key)?.let { handle ->
            runQuietly { handle.controller.unregisterCallback(handle.callback) }
        }
    }

    private fun publishParsedSnapshot(): List<ActiveNotificationItem> {
        if (!isConnected || isServiceDestroyed || NotificationHub.activeService !== this) return emptyList()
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
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
        val epochAtStart = connectionEpoch.get()
        if (!initialSyncDone) {
            syncActiveNotificationsInternal()
            return
        }
        pruneExpiredPendingCancels()

        val drainedPosted = LinkedHashMap<String, StatusBarNotification>()
        val drainedRemoved = LinkedHashMap<String, Pair<String, String>?>()
        pendingDeltas.keys.toList().forEach { key ->
            when (val delta = pendingDeltas.remove(key)) {
                is PendingNotifDelta.Posted -> {
                    if (!pendingCancelKeys.containsKey(key)) {
                        drainedPosted[key] = delta.sbn
                    }
                }
                is PendingNotifDelta.Removed -> drainedRemoved[key] = delta.groupId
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
        val includeVisuals = NotificationHub.shouldTrackMediaSessions
        val changedHistoryEligible = mutableListOf<ActiveNotificationItem>()
        val ruleHandledForHistory = mutableListOf<ActiveNotificationItem>()
        val changedRuleMatches = HashMap<String, Pair<String, String>>()
        val affectedGroups = LinkedHashSet<Pair<String, String>>()
        var stateChanged = false

        // 1. Apply removals (O(1) per removed key)
        drainedRemoved.forEach { (key, removedGroupId) ->
            val oldRaw = rawActiveByKey.remove(key)
            val oldParsed = parsedByKey.remove(key)
            unregisterMediaSession(key)
            if (oldRaw != null || oldParsed != null) {
                stateChanged = true
            }
            val gid = removedGroupId ?: oldRaw?.takeIf { !isGroupSummary(it) }?.let { groupIdOf(it) }
            if (gid != null) {
                affectedGroups.add(gid)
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
            when (val outcome = parseSingleNotification(sbn, hideOngoingForHistory, includeVisuals = includeVisuals)) {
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
                    when (val outcome = parseSingleNotification(summarySbn, hideOngoingForHistory, includeVisuals = includeVisuals)) {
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

        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive || connectionEpoch.get() != epochAtStart) return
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
        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive) return
        val epochAtStart = connectionEpoch.get()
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
            val backoffMs = SYNC_FAILURE_BACKOFF_MS.getOrNull(consecutiveFetchFailures)
            if (backoffMs != null && isConnected && !isServiceDestroyed) {
                consecutiveFetchFailures++
                LauncherLogger.w(TAG, "Scheduling notification sync retry #$consecutiveFetchFailures in ${backoffMs}ms")
                scheduleSync(backoffMs)
            } else {
                LauncherLogger.w(TAG, "Stopped notification sync retries after $consecutiveFetchFailures consecutive failures")
            }
            return
        }
        consecutiveFetchFailures = 0

        rawActiveByKey.clear()
        parsedByKey.clear()
        rawList.forEach { sbn -> rawActiveByKey[sbn.key] = sbn }

        val activeMediaKeys = HashSet<String>()
        val hideOngoingForHistory = NotificationHub.hideOngoingNotifications
        val includeVisuals = NotificationHub.shouldTrackMediaSessions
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
            when (val outcome = parseSingleNotification(sbn, hideOngoingForHistory, includeVisuals = includeVisuals)) {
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

        initialSyncDone = true

        // Unregister callbacks for media sessions whose notifications are gone
        mediaSessions.keys.toList().forEach { key ->
            if (key !in activeMediaKeys) {
                unregisterMediaSession(key)
            }
        }

        if (!isConnected || isServiceDestroyed || !NotificationHub.isMonitoringActive || connectionEpoch.get() != epochAtStart) return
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

    companion object {
        internal const val TAG = "NotifListenerService"
        internal const val MAX_PARSED_MESSAGES = 20
        private const val PENDING_CANCEL_TTL_MS = 3_000L
        private const val MIN_SYNC_INTERVAL_MS = 120L
        private val SYNC_FAILURE_BACKOFF_MS = longArrayOf(500L, 2_000L, 5_000L, 15_000L)
        private const val MAX_CACHED_ICONS = 96
        private const val MAX_ICON_CACHE_KB = 4 * 1024
        private const val MAX_ACTION_RES_ICON_CACHE_KB = 2 * 1024
        private const val MAX_CACHED_PACKAGE_RESOURCES = 24
    }
}
