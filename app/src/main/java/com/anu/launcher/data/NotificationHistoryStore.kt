package com.anu.launcher.data

import android.content.Context
import com.anu.launcher.model.NotificationWidgetConfig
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
import java.util.UUID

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
    val channelName: String? = null
)

private data class HistoryDedupKey(
    val notificationKey: String,
    val postTime: Long,
    val title: String,
    val text: String
)

private fun NotificationHistoryEntry.dedupKey(): HistoryDedupKey =
    HistoryDedupKey(notificationKey, postTime, title, text)

@Serializable
private data class NotificationHistoryEntryDto(
    val id: String = "",
    val notificationKey: String? = null,
    val packageName: String = "",
    val appName: String? = null,
    val title: String = "",
    val text: String = "",
    val postTime: Long = 0L,
    val dismissed: Boolean = true,
    val dismissedAtMillis: Long? = null,
    val matchedRuleName: String? = null,
    val matchedRuleActions: String? = null,
    val channelId: String? = null,
    val channelName: String? = null
)

@Serializable
private data class NotificationHistoryRootDto(
    val entries: List<NotificationHistoryEntryDto> = emptyList()
)

object NotificationHistoryStore {
    private const val FILE_NAME = "notification_history.json"
    private const val TEMP_FILE_NAME = "notification_history.json.tmp"
    private const val TAG = "NotificationHistory"

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _entries = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())
    val entries: StateFlow<List<NotificationHistoryEntry>> = _entries.asStateFlow()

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
            loaded = true
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            if (!file.exists()) {
                _entries.value = emptyList()
                return
            }
            val parsed = runCatching { parseJson(file.readText(Charsets.UTF_8)) }
                .onFailure { LauncherLogger.e(TAG, "Failed to read notification_history.json", it) }
                .getOrDefault(emptyList())
            _entries.value = parsed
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
        ensureLoaded(appCtx)
        if (!enabled) return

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
                if (item.isMedia) return
                val cleanTitle = item.title.trim()
                val cleanText = item.text.trim()
                if (cleanTitle.isEmpty() && cleanText.isEmpty()) return
                val key = HistoryDedupKey(item.key, item.postTime, cleanTitle, cleanText)
                val ruleMatch = ruleMatchesByKey[item.key]
                val existingIdx = indexByKey[key]
                if (existingIdx == null) {
                    val entry = NotificationHistoryEntry(
                        id = UUID.randomUUID().toString(),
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
                        channelName = item.channelName
                    )
                    current.add(entry)
                    indexByKey[key] = current.lastIndex
                    changed = true
                } else {
                    val existingEntry = current[existingIdx]
                    val needsStatusUpdate = existingEntry.dismissed != markDismissed
                    val needsRuleUpdate = ruleMatch != null && (
                        existingEntry.matchedRuleName != ruleMatch.first ||
                            existingEntry.matchedRuleActions != ruleMatch.second
                        )
                    val needsChannelUpdate = (existingEntry.channelId == null && !item.channelId.isNullOrBlank()) ||
                        (existingEntry.channelName == null && !item.channelName.isNullOrBlank())
                    if (needsStatusUpdate || needsRuleUpdate || needsChannelUpdate) {
                        current[existingIdx] = existingEntry.copy(
                            dismissed = markDismissed,
                            dismissedAtMillis = if (markDismissed) (existingEntry.dismissedAtMillis ?: nowMs) else null,
                            matchedRuleName = ruleMatch?.first ?: existingEntry.matchedRuleName,
                            matchedRuleActions = ruleMatch?.second ?: existingEntry.matchedRuleActions,
                            channelId = existingEntry.channelId ?: item.channelId,
                            channelName = existingEntry.channelName ?: item.channelName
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
                _entries.value = sorted
                enqueueSave(appCtx, sorted)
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
            _entries.value = emptyList()
            enqueueSave(appCtx, emptyList())
        }
    }

    private fun enqueueSave(appCtx: Context, list: List<NotificationHistoryEntry>) {
        diskWriter.enqueue(appCtx to list)
    }

    private fun writeToDisk(appCtx: Context, list: List<NotificationHistoryEntry>) {
        runCatching {
            val root = NotificationHistoryRootDto(
                entries = list.map { e ->
                    NotificationHistoryEntryDto(
                        id = e.id,
                        notificationKey = e.notificationKey,
                        packageName = e.packageName,
                        appName = e.appName,
                        title = e.title,
                        text = e.text,
                        postTime = e.postTime,
                        dismissed = e.dismissed,
                        dismissedAtMillis = e.dismissedAtMillis,
                        matchedRuleName = e.matchedRuleName?.takeIf { it.isNotBlank() },
                        matchedRuleActions = e.matchedRuleActions?.takeIf { it.isNotBlank() },
                        channelId = e.channelId?.takeIf { it.isNotBlank() },
                        channelName = e.channelName?.takeIf { it.isNotBlank() }
                    )
                }
            )
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = File(appCtx.filesDir, FILE_NAME),
                tempFile = File(appCtx.filesDir, TEMP_FILE_NAME),
                payload = LauncherJson.codec.encodeToString(root)
            )
        }.onFailure { LauncherLogger.e(TAG, "Failed to write notification_history.json", it) }
    }

    private fun parseJson(raw: String): List<NotificationHistoryEntry> {
        val root = LauncherJson.codec.decodeFromString<NotificationHistoryRootDto>(raw)
        return root.entries.mapNotNull { dto ->
            val pkg = dto.packageName
            if (pkg.isBlank()) return@mapNotNull null
            val id = dto.id.ifBlank { UUID.randomUUID().toString() }
            NotificationHistoryEntry(
                id = id,
                notificationKey = dto.notificationKey?.takeIf { it.isNotBlank() } ?: id,
                packageName = pkg,
                appName = dto.appName?.takeIf { it.isNotBlank() } ?: pkg,
                title = dto.title,
                text = dto.text,
                postTime = dto.postTime,
                dismissed = dto.dismissed,
                dismissedAtMillis = dto.dismissedAtMillis,
                matchedRuleName = dto.matchedRuleName?.takeIf { it.isNotBlank() },
                matchedRuleActions = dto.matchedRuleActions?.takeIf { it.isNotBlank() },
                channelId = dto.channelId?.takeIf { it.isNotBlank() },
                channelName = dto.channelName?.takeIf { it.isNotBlank() }
            )
        }.sortedByDescending { it.postTime }
    }
}
