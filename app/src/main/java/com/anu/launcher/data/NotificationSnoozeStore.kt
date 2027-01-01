package com.anu.launcher.data

import android.content.Context
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.SharedMainHandler
import com.anu.launcher.service.ActiveNotificationItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

@Serializable
data class SnoozedNotificationEntry(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val wakeAtMillis: Long
)

object NotificationSnoozeStore {
    private const val FILE_NAME = "notification_snooze.json"
    private const val BACKUP_FILE_NAME = "notification_snooze.json.bak"
    private const val TEMP_FILE_NAME = "notification_snooze.json.tmp"
    private val fileLock = Any()

    private const val TAG = "SnoozedNotificationStore"

    @Volatile
    private var loadedFromPrefs = false
    @Volatile
    private var pendingPersistAfterLoad = false
    private val preloadStarted = AtomicBoolean(false)
    private val removedKeysBeforeLoad = ConcurrentHashMap.newKeySet<String>()
    private val persistWriter = CoalescingDiskWriter<Pair<Context, List<SnoozedNotificationEntry>>>(
        onWrite = { (appCtx, snapshot) -> writeSnapshotToPrefs(appCtx, snapshot) }
    )
    private val _entries = MutableStateFlow<List<SnoozedNotificationEntry>>(emptyList())
    val entriesFlow: StateFlow<List<SnoozedNotificationEntry>> = _entries.asStateFlow()
    val entries: List<SnoozedNotificationEntry> get() = _entries.value

    // Single lifecycle-aware foreground expiry scheduler (main-thread confined)
    private var expirySchedulerActive = false
    private var expirySchedulerContext: Context? = null
    private var expiryActiveKeysProvider: (() -> Set<String>)? = null
    private val expiryRunnable = Runnable { onExpiryTimerFired() }

    fun setExpirySchedulerActive(
        active: Boolean,
        context: Context? = null,
        activeKeysProvider: (() -> Set<String>)? = null
    ) {
        val appCtx = context?.applicationContext
        runOnMain {
            expirySchedulerActive = active
            if (active) {
                if (appCtx != null) expirySchedulerContext = appCtx
                if (activeKeysProvider != null) expiryActiveKeysProvider = activeKeysProvider
                if (appCtx != null) triggerAsyncPreloadIfNeeded(appCtx)
                pruneExpiredOnMain(
                    activeKeys = expiryActiveKeysProvider?.invoke().orEmpty(),
                    nowMillis = System.currentTimeMillis(),
                    appCtx = expirySchedulerContext
                )
                rescheduleExpiryTimerOnMain()
            } else {
                SharedMainHandler.removeCallbacks(expiryRunnable)
                expiryActiveKeysProvider = null
            }
        }
    }

    private fun onExpiryTimerFired() {
        if (!expirySchedulerActive) return
        pruneExpiredOnMain(
            activeKeys = expiryActiveKeysProvider?.invoke().orEmpty(),
            nowMillis = System.currentTimeMillis(),
            appCtx = expirySchedulerContext
        )
        rescheduleExpiryTimerOnMain()
    }

    private fun rescheduleExpiryTimerOnMain() {
        SharedMainHandler.removeCallbacks(expiryRunnable)
        if (!expirySchedulerActive) return
        val nextWakeMs = _entries.value.minOfOrNull { it.wakeAtMillis } ?: return
        val delayMs = (nextWakeMs - System.currentTimeMillis() + 500L).coerceIn(1_000L, 60L * 60L * 1000L)
        SharedMainHandler.postDelayed(expiryRunnable, delayMs)
    }

    private fun pruneExpiredOnMain(
        activeKeys: Set<String>,
        nowMillis: Long,
        appCtx: Context?
    ) {
        val current = _entries.value
        if (current.isEmpty()) return
        val next = current.filterNot { it.wakeAtMillis <= nowMillis || it.key in activeKeys }
        if (next.size != current.size) {
            _entries.value = next
            persist(appCtx)
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            SharedMainHandler.post(block)
        }
    }

    private fun parseEntriesFromPrefs(appCtx: Context): Pair<List<SnoozedNotificationEntry>, Boolean> {
        val now = System.currentTimeMillis()
        return synchronized(fileLock) {
            AtomicJsonFileStore.readParsedWithBackup(
                primaryFile = File(appCtx.filesDir, FILE_NAME),
                backupFile = File(appCtx.filesDir, BACKUP_FILE_NAME),
                maxBytes = 2L * 1024L * 1024L,
                onPrimaryError = { err -> LauncherLogger.w(TAG, "Failed to parse notification_snooze.json; trying backup", err) },
                onBackupError = { err -> LauncherLogger.w(TAG, "Failed to parse notification_snooze.json.bak", err) }
            ) { raw ->
                val decoded = LauncherJson.decodeFromString<List<SnoozedNotificationEntry>>(raw)
                val valid = decoded.filter { it.key.isNotBlank() && it.wakeAtMillis > now }
                valid to (valid.size != decoded.size)
            } ?: (emptyList<SnoozedNotificationEntry>() to false)
        }
    }

    private fun applyLoadedEntriesOnMain(
        appCtx: Context,
        parsed: List<SnoozedNotificationEntry>,
        prunedExpired: Boolean
    ) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        var needsPersist = prunedExpired
        if (parsed.isNotEmpty()) {
            val current = _entries.value
            val existingKeys = current.mapTo(HashSet()) { it.key }
            val additions = ArrayList<SnoozedNotificationEntry>()
            parsed.forEach { entry ->
                if (entry.key in removedKeysBeforeLoad) {
                    needsPersist = true
                } else if (entry.key !in existingKeys) {
                    additions.add(entry)
                }
            }
            if (additions.isNotEmpty()) {
                _entries.value = current + additions
            }
        }
        removedKeysBeforeLoad.clear()
        val shouldPersist = needsPersist || pendingPersistAfterLoad
        pendingPersistAfterLoad = false
        if (shouldPersist) {
            persist(appCtx)
        }
        rescheduleExpiryTimerOnMain()
    }

    private fun triggerAsyncPreloadIfNeeded(context: Context) {
        if (loadedFromPrefs) return
        if (preloadStarted.compareAndSet(false, true)) {
            val appCtx = context.applicationContext
            AtomicJsonFileStore.ioScope.launch {
                preloadFromBackground(appCtx)
            }
        }
    }

    suspend fun ensureLoadedAsync(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val (parsed, prunedExpired) = withContext(Dispatchers.IO) {
            parseEntriesFromPrefs(appCtx)
        }
        withContext(Dispatchers.Main.immediate) {
            applyLoadedEntriesOnMain(appCtx, parsed, prunedExpired)
        }
    }

    fun preloadFromBackground(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val (parsed, prunedExpired) = parseEntriesFromPrefs(appCtx)
        runOnMain {
            applyLoadedEntriesOnMain(appCtx, parsed, prunedExpired)
        }
    }

    private fun writeSnapshotToPrefs(appCtx: Context, snapshot: List<SnoozedNotificationEntry>) {
        synchronized(fileLock) {
            try {
                AtomicJsonFileStore.writeAtomicUtf8(
                    targetFile = File(appCtx.filesDir, FILE_NAME),
                    tempFile = File(appCtx.filesDir, TEMP_FILE_NAME),
                    payload = LauncherJson.encodeToString(snapshot),
                    backupFile = File(appCtx.filesDir, BACKUP_FILE_NAME)
                )
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to persist snoozed notifications", err)
            }
        }
    }

    fun flushPendingSave(awaitCompletion: Boolean = false) {
        persistWriter.flush(awaitCompletion = awaitCompletion)
    }

    private fun persist(context: Context?) {
        val appCtx = context?.applicationContext ?: return
        if (!loadedFromPrefs) {
            pendingPersistAfterLoad = true
            return
        }
        persistWriter.enqueue(appCtx to entries.toList())
    }

    fun recordSnooze(item: ActiveNotificationItem, durationMinutes: Int, context: Context? = null) {
        recordSnooze(
            key = item.key,
            packageName = item.packageName,
            appName = item.appName,
            title = item.title,
            text = item.text,
            durationMinutes = durationMinutes,
            context = context
        )
    }

    fun recordSnooze(
        key: String,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        durationMinutes: Int,
        context: Context? = null
    ) {
        val appCtx = context?.applicationContext
        val now = System.currentTimeMillis()
        val wakeAt = now + durationMinutes.toLong().coerceAtLeast(1L) * 60_000L
        val entry = SnoozedNotificationEntry(
            key = key,
            packageName = packageName,
            appName = appName.ifBlank { packageName },
            title = title.trim(),
            text = text.trim(),
            wakeAtMillis = wakeAt
        )
        runOnMain {
            if (appCtx != null) triggerAsyncPreloadIfNeeded(appCtx)
            removedKeysBeforeLoad.remove(key)
            _entries.value = listOf(entry) + _entries.value.filterNot { it.key == key }
            persist(appCtx)
            rescheduleExpiryTimerOnMain()
        }
    }

    fun removeByKey(key: String, context: Context? = null) {
        val appCtx = context?.applicationContext
        runOnMain {
            if (appCtx != null) triggerAsyncPreloadIfNeeded(appCtx)
            if (!loadedFromPrefs) removedKeysBeforeLoad.add(key)
            val current = _entries.value
            val next = current.filterNot { it.key == key }
            if (next.size != current.size) {
                _entries.value = next
                persist(appCtx)
                rescheduleExpiryTimerOnMain()
            }
        }
    }

    fun pruneExpiredOrReappeared(
        activeKeys: Set<String>,
        nowMillis: Long = System.currentTimeMillis(),
        context: Context? = null
    ) {
        val appCtx = context?.applicationContext
        val activeCopy = if (activeKeys.isEmpty()) emptySet() else HashSet(activeKeys)
        runOnMain {
            if (appCtx != null) triggerAsyncPreloadIfNeeded(appCtx)
            if (!loadedFromPrefs && activeCopy.isNotEmpty()) {
                removedKeysBeforeLoad.addAll(activeCopy)
            }
            pruneExpiredOnMain(activeCopy, nowMillis, appCtx)
            rescheduleExpiryTimerOnMain()
        }
    }
}

