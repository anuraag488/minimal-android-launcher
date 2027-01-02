package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger

import android.app.PendingIntent
import android.content.Context
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.isDownloadProgressNotification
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class NotificationHistoryEntry(
    val id: String,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val dismissed: Boolean = false,
    val dismissedAtMillis: Long? = null,
    val matchedRuleName: String? = null,
    val matchedRuleActions: String? = null,
    val channelId: String? = null,
    val channelName: String? = null,
    val userSerialNumber: Long = -1L
)

private data class HistoryDedupKey(
    val notificationKey: String,
    val postTime: Long,
    val title: String,
    val text: String
)

private fun NotificationHistoryEntry.dedupKey(): HistoryDedupKey =
    HistoryDedupKey(notificationKey, postTime, title, text)

object NotificationHistoryStore {
    private const val FILE_NAME = "notification_history.json"
    private const val TEMP_FILE_NAME = "notification_history.json.tmp"
    private const val TAG = "NotificationHistory"

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _entries = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())
    val entries: StateFlow<List<NotificationHistoryEntry>> = _entries.asStateFlow()

    // In-memory cache of notification contentIntents (PendingIntent cannot be serialized to JSON).
    // Remains valid across dismissal while the process is alive unless cancelled / FLAG_ONE_SHOT by the source app.
    private val contentIntentsByEntryId = ConcurrentHashMap<String, PendingIntent>()

    fun resolveContentIntent(entry: NotificationHistoryEntry): PendingIntent? {
        contentIntentsByEntryId[entry.id]?.let { return it }
        if (!entry.dismissed) {
            NotificationHub.notifications.value
                .firstOrNull { it.key == entry.notificationKey }
                ?.contentIntent
                ?.let { liveIntent ->
                    contentIntentsByEntryId[entry.id] = liveIntent
                    return liveIntent
                }
        }
        return null
    }

    fun removeContentIntent(entryId: String) {
        contentIntentsByEntryId.remove(entryId)
    }

    private fun pruneContentIntents(validEntries: List<NotificationHistoryEntry>) {
        if (contentIntentsByEntryId.isEmpty()) return
        val validIds = validEntries.mapTo(HashSet(validEntries.size)) { it.id }
        contentIntentsByEntryId.keys.retainAll(validIds)
    }

    private val diskWriter = CoalescingDiskWriter<Pair<Context, List<NotificationHistoryEntry>>>(
        onWrite = { (appCtx, list) -> writeToDisk(appCtx, list) },
        onError = { err -> LauncherLogger.e(TAG, "Failed to write notification_history.json", err) }
    )

    suspend fun ensureLoadedAsync(context: Context) {
        if (loaded) return
        withContext(Dispatchers.IO) {
            ensureLoaded(context)
        }
    }

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val parsed = if (!file.exists() || file.length() > 8L * 1024L * 1024L) {
                emptyList()
            } else {
                runCatching { parseJson(file.readText(Charsets.UTF_8)) }
                    .onFailure { LauncherLogger.e(TAG, "Failed to read notification_history.json", it) }
                    .getOrDefault(emptyList())
            }
            _entries.value = parsed
            loaded = true
        }
    }

    fun syncActiveNotifications(
        context: Context,
        activeItems: List<ActiveNotificationItem>,
        enabled: Boolean,
        maxEntries: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT,
        allActiveKeys: Set<String> = activeItems.mapTo(HashSet()) { it.key },
        ruleMatchesByKey: Map<String, Pair<String, String>> = emptyMap(),
        dismissedItems: List<ActiveNotificationItem> = emptyList()
    ) {
        val appCtx = context.applicationContext
        if (!enabled) return
        ensureLoaded(appCtx)

        val clampedLimit = maxEntries.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        )
        val nowMs = System.currentTimeMillis()
        val activeKeys = allActiveKeys

        synchronized(lock) {
            val current = _entries.value.toMutableList()
            var changed = false

            for (i in current.indices) {
                val e = current[i]
                if (!e.dismissed && e.notificationKey !in activeKeys) {
                    current[i] = e.copy(dismissed = true, dismissedAtMillis = nowMs)
                    changed = true
                }
            }

            val indexByKey = HashMap<HistoryDedupKey, Int>(current.size * 2 + 16)
            for (i in current.indices) {
                indexByKey.putIfAbsent(current[i].dedupKey(), i)
            }
            fun upsertNotification(item: ActiveNotificationItem, markDismissed: Boolean) {
                if (isDownloadProgressNotification(
                        packageName = item.packageName,
                        title = item.title,
                        text = item.text,
                        subText = item.subText,
                        channelId = item.channelId,
                        channelName = item.channelName,
                        category = item.category,
                        template = null,
                        hasProgress = item.progress != null
                    )
                ) return
                val cleanTitle = item.title.trim()
                val cleanText = item.text.trim()
                if (cleanTitle.isEmpty() && cleanText.isEmpty()) return
                val key = HistoryDedupKey(item.key, item.postTime, cleanTitle, cleanText)
                val ruleMatch = ruleMatchesByKey[item.key]
                val existingIdx = indexByKey[key]
                if (existingIdx == null) {
                    val entryId = UUID.randomUUID().toString()
                    val entry = NotificationHistoryEntry(
                        id = entryId,
                        notificationKey = item.key,
                        packageName = item.packageName,
                        appName = item.appName.ifBlank { item.packageName },
                        title = cleanTitle,
                        text = cleanText,
                        postTime = item.postTime,
                        dismissed = markDismissed,
                        dismissedAtMillis = if (markDismissed) nowMs else null,
                        matchedRuleName = ruleMatch?.first,
                        matchedRuleActions = ruleMatch?.second,
                        channelId = item.channelId,
                        channelName = item.channelName,
                        userSerialNumber = item.userSerialNumber
                    )
                    item.contentIntent?.let { contentIntentsByEntryId[entryId] = it }
                    current.add(entry)
                    indexByKey[key] = current.lastIndex
                    changed = true
                } else {
                    val existingEntry = current[existingIdx]
                    item.contentIntent?.let { contentIntentsByEntryId[existingEntry.id] = it }
                    val needsStatusUpdate = existingEntry.dismissed != markDismissed
                    val needsRuleUpdate = ruleMatch != null && (
                        existingEntry.matchedRuleName != ruleMatch.first ||
                            existingEntry.matchedRuleActions != ruleMatch.second
                        )
                    val needsChannelUpdate = (existingEntry.channelId == null && !item.channelId.isNullOrBlank()) ||
                        (existingEntry.channelName == null && !item.channelName.isNullOrBlank())
                    val needsSerialUpdate = existingEntry.userSerialNumber < 0L && item.userSerialNumber >= 0L
                    if (needsStatusUpdate || needsRuleUpdate || needsChannelUpdate || needsSerialUpdate) {
                        current[existingIdx] = existingEntry.copy(
                            dismissed = markDismissed,
                            dismissedAtMillis = if (markDismissed) (existingEntry.dismissedAtMillis ?: nowMs) else null,
                            matchedRuleName = ruleMatch?.first ?: existingEntry.matchedRuleName,
                            matchedRuleActions = ruleMatch?.second ?: existingEntry.matchedRuleActions,
                            channelId = existingEntry.channelId ?: item.channelId,
                            channelName = existingEntry.channelName ?: item.channelName,
                            userSerialNumber = if (existingEntry.userSerialNumber >= 0L) existingEntry.userSerialNumber else item.userSerialNumber
                        )
                        changed = true
                    }
                }
            }
            activeItems.forEach { upsertNotification(it, markDismissed = false) }
            dismissedItems.forEach { upsertNotification(it, markDismissed = true) }

            if (current.size > clampedLimit) {
                changed = true
            }

            if (changed) {
                val sorted = current.sortedByDescending { it.postTime }.take(clampedLimit)
                pruneContentIntents(sorted)
                _entries.value = sorted
                enqueueSave(appCtx, sorted, debounceMs = 1_500L)
            }
        }
    }

    fun trimToLimit(context: Context, maxEntries: Int) {
        val appCtx = context.applicationContext
        val clampedLimit = maxEntries.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        )
        val applyTrim = {
            ensureLoaded(appCtx)
            synchronized(lock) {
                if (_entries.value.size > clampedLimit) {
                    val next = _entries.value.take(clampedLimit)
                    pruneContentIntents(next)
                    _entries.value = next
                    enqueueSave(appCtx, next)
                }
            }
        }
        if (loaded) {
            applyTrim()
        } else {
            AtomicJsonFileStore.ioScope.launch { applyTrim() }
        }
    }

    fun deleteEntry(context: Context, entryId: String) {
        val appCtx = context.applicationContext
        val applyDelete = {
            ensureLoaded(appCtx)
            synchronized(lock) {
                val next = _entries.value.filterNot { it.id == entryId }
                if (next.size != _entries.value.size) {
                    _entries.value = next
                    enqueueSave(appCtx, next)
                }
            }
        }
        if (loaded) {
            applyDelete()
        } else {
            AtomicJsonFileStore.ioScope.launch { applyDelete() }
        }
    }

    fun clearAll(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            loaded = true
            contentIntentsByEntryId.clear()
            _entries.value = emptyList()
            enqueueSave(appCtx, emptyList())
        }
    }

    private fun enqueueSave(
        appCtx: Context,
        list: List<NotificationHistoryEntry>,
        debounceMs: Long = 0L
    ) {
        diskWriter.enqueue(appCtx to list, debounceMs = debounceMs)
    }

    private fun writeToDisk(appCtx: Context, list: List<NotificationHistoryEntry>) {
        try {
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = File(appCtx.filesDir, FILE_NAME),
                tempFile = File(appCtx.filesDir, TEMP_FILE_NAME),
                payload = LauncherJson.encodeToString(list)
            )
        } catch (it: Throwable) { if (it is kotlin.coroutines.cancellation.CancellationException) throw it; LauncherLogger.e(TAG, "Failed to write notification_history.json", it) }
    }

    private fun parseJson(raw: String): List<NotificationHistoryEntry> =
        LauncherJson.decodeFromString<List<NotificationHistoryEntry>>(raw)
            .filter { it.packageName.isNotBlank() }
            .sortedByDescending { it.postTime }
}
