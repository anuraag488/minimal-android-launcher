package com.anu.launcher.data

import android.content.Context
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class NotificationHistoryEntry(
    val id: String,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val recordedAtMillis: Long,
    val dismissed: Boolean = false,
    val dismissedAtMillis: Long? = null,
    val matchedRuleName: String? = null,
    val matchedRuleActions: String? = null,
    val channelId: String? = null,
    val channelName: String? = null
) {
    val dedupSignature: String
        get() = "$notificationKey|$postTime|${title.hashCode()}|${text.hashCode()}"
}

object NotificationHistoryStore {
    private const val FILE_NAME = "notification_history.json"
    private const val TEMP_FILE_NAME = "notification_history.json.tmp"
    private const val TAG = "NotificationHistory"

    private val lock = Any()
    private var loaded = false
    private var lastSyncedActiveKeys: Set<String> = emptySet()

    private val _entries = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())
    val entries: StateFlow<List<NotificationHistoryEntry>> = _entries.asStateFlow()

    private val saveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NotifHistorySaveThread").apply { isDaemon = true }
    }
    private val pendingWrite = AtomicReference<Pair<Context, List<NotificationHistoryEntry>>?>(null)
    private val saveScheduled = AtomicBoolean(false)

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

            if (lastSyncedActiveKeys.isNotEmpty()) {
                val disappeared = lastSyncedActiveKeys - activeKeys
                if (disappeared.isNotEmpty()) {
                    for (i in current.indices) {
                        val e = current[i]
                        if (!e.dismissed && e.notificationKey in disappeared) {
                            current[i] = e.copy(dismissed = true, dismissedAtMillis = nowMs)
                            changed = true
                        }
                    }
                }
            }
            lastSyncedActiveKeys = activeKeys

            val existingSignatures = current.mapTo(HashSet()) { it.dedupSignature }
            activeItems.forEach { item ->
                if (item.isMedia) return@forEach
                val cleanTitle = item.title.trim()
                val cleanText = item.text.trim()
                if (cleanTitle.isEmpty() && cleanText.isEmpty()) return@forEach
                val sig = "${item.key}|${item.postTime}|${cleanTitle.hashCode()}|${cleanText.hashCode()}"
                val ruleMatch = ruleMatchesByKey[item.key]
                if (sig !in existingSignatures) {
                    val entry = NotificationHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        notificationKey = item.key,
                        packageName = item.packageName,
                        appName = item.appName.ifBlank { item.packageName },
                        title = cleanTitle,
                        text = cleanText,
                        postTime = item.postTime,
                        recordedAtMillis = nowMs,
                        dismissed = false,
                        dismissedAtMillis = null,
                        matchedRuleName = ruleMatch?.first,
                        matchedRuleActions = ruleMatch?.second,
                        channelId = item.channelId,
                        channelName = item.channelName
                    )
                    current.add(0, entry)
                    existingSignatures.add(sig)
                    changed = true
                } else {
                    val idx = current.indexOfFirst { it.dedupSignature == sig }
                    if (idx >= 0) {
                        val existingEntry = current[idx]
                        val needsUndismiss = existingEntry.dismissed
                        val needsRuleUpdate = ruleMatch != null && (
                            existingEntry.matchedRuleName != ruleMatch.first ||
                                existingEntry.matchedRuleActions != ruleMatch.second
                            )
                        val needsChannelUpdate = (existingEntry.channelId == null && !item.channelId.isNullOrBlank()) ||
                            (existingEntry.channelName == null && !item.channelName.isNullOrBlank())
                        if (needsUndismiss || needsRuleUpdate || needsChannelUpdate) {
                            current[idx] = existingEntry.copy(
                                dismissed = false,
                                dismissedAtMillis = null,
                                matchedRuleName = ruleMatch?.first ?: existingEntry.matchedRuleName,
                                matchedRuleActions = ruleMatch?.second ?: existingEntry.matchedRuleActions,
                                channelId = existingEntry.channelId ?: item.channelId,
                                channelName = existingEntry.channelName ?: item.channelName
                            )
                            changed = true
                        }
                    }
                }
            }

            dismissedItems.forEach { item ->
                if (item.isMedia) return@forEach
                val cleanTitle = item.title.trim()
                val cleanText = item.text.trim()
                if (cleanTitle.isEmpty() && cleanText.isEmpty()) return@forEach
                val sig = "${item.key}|${item.postTime}|${cleanTitle.hashCode()}|${cleanText.hashCode()}"
                val ruleMatch = ruleMatchesByKey[item.key]
                if (sig !in existingSignatures) {
                    val entry = NotificationHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        notificationKey = item.key,
                        packageName = item.packageName,
                        appName = item.appName.ifBlank { item.packageName },
                        title = cleanTitle,
                        text = cleanText,
                        postTime = item.postTime,
                        recordedAtMillis = nowMs,
                        dismissed = true,
                        dismissedAtMillis = nowMs,
                        matchedRuleName = ruleMatch?.first,
                        matchedRuleActions = ruleMatch?.second,
                        channelId = item.channelId,
                        channelName = item.channelName
                    )
                    current.add(0, entry)
                    existingSignatures.add(sig)
                    changed = true
                } else {
                    val idx = current.indexOfFirst { it.dedupSignature == sig }
                    if (idx >= 0) {
                        val existingEntry = current[idx]
                        val needsDismiss = !existingEntry.dismissed
                        val needsRuleUpdate = ruleMatch != null && (
                            existingEntry.matchedRuleName != ruleMatch.first ||
                                existingEntry.matchedRuleActions != ruleMatch.second
                            )
                        val needsChannelUpdate = (existingEntry.channelId == null && !item.channelId.isNullOrBlank()) ||
                            (existingEntry.channelName == null && !item.channelName.isNullOrBlank())
                        if (needsDismiss || needsRuleUpdate || needsChannelUpdate) {
                            current[idx] = existingEntry.copy(
                                dismissed = true,
                                dismissedAtMillis = existingEntry.dismissedAtMillis ?: nowMs,
                                matchedRuleName = ruleMatch?.first ?: existingEntry.matchedRuleName,
                                matchedRuleActions = ruleMatch?.second ?: existingEntry.matchedRuleActions,
                                channelId = existingEntry.channelId ?: item.channelId,
                                channelName = existingEntry.channelName ?: item.channelName
                            )
                            changed = true
                        }
                    }
                }
            }

            if (current.size > clampedLimit) {
                val trimmed = current.take(clampedLimit)
                current.clear()
                current.addAll(trimmed)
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
        ensureLoaded(appCtx)
        val clampedLimit = maxEntries.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        )
        synchronized(lock) {
            if (_entries.value.size > clampedLimit) {
                val next = _entries.value.take(clampedLimit)
                _entries.value = next
                enqueueSave(appCtx, next)
            }
        }
    }

    fun deleteEntry(context: Context, entryId: String) {
        val appCtx = context.applicationContext
        ensureLoaded(appCtx)
        synchronized(lock) {
            val next = _entries.value.filterNot { it.id == entryId }
            if (next.size != _entries.value.size) {
                _entries.value = next
                enqueueSave(appCtx, next)
            }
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
        pendingWrite.set(appCtx to list)
        if (saveScheduled.compareAndSet(false, true)) {
            runCatching {
                saveExecutor.execute { drainSaves() }
            }.onFailure {
                saveScheduled.set(false)
            }
        }
    }

    private fun drainSaves() {
        try {
            while (true) {
                val job = pendingWrite.getAndSet(null) ?: break
                writeToDisk(job.first, job.second)
            }
        } finally {
            saveScheduled.set(false)
            if (pendingWrite.get() != null && saveScheduled.compareAndSet(false, true)) {
                runCatching { saveExecutor.execute { drainSaves() } }
            }
        }
    }

    private fun writeToDisk(appCtx: Context, list: List<NotificationHistoryEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("notificationKey", e.notificationKey)
                        put("packageName", e.packageName)
                        put("appName", e.appName)
                        put("title", e.title)
                        put("text", e.text)
                        put("postTime", e.postTime)
                        put("recordedAtMillis", e.recordedAtMillis)
                        put("dismissed", e.dismissed)
                        if (e.dismissedAtMillis != null) put("dismissedAtMillis", e.dismissedAtMillis)
                        if (!e.matchedRuleName.isNullOrBlank()) put("matchedRuleName", e.matchedRuleName)
                        if (!e.matchedRuleActions.isNullOrBlank()) put("matchedRuleActions", e.matchedRuleActions)
                        if (!e.channelId.isNullOrBlank()) put("channelId", e.channelId)
                        if (!e.channelName.isNullOrBlank()) put("channelName", e.channelName)
                    }
                )
            }
            val root = JSONObject().put("entries", arr)
            val tmp = File(appCtx.filesDir, TEMP_FILE_NAME)
            val target = File(appCtx.filesDir, FILE_NAME)
            FileOutputStream(tmp).use { fos ->
                fos.write(root.toString().toByteArray(Charsets.UTF_8))
                fos.flush()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                runCatching { tmp.delete() }
            }
        }.onFailure { LauncherLogger.e(TAG, "Failed to write notification_history.json", it) }
    }

    private fun parseJson(raw: String): List<NotificationHistoryEntry> {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("entries") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val pkg = obj.optString("packageName")
                if (pkg.isBlank()) continue
                add(
                    NotificationHistoryEntry(
                        id = id,
                        notificationKey = obj.optString("notificationKey", id),
                        packageName = pkg,
                        appName = obj.optString("appName", pkg),
                        title = obj.optString("title", ""),
                        text = obj.optString("text", ""),
                        postTime = obj.optLong("postTime", 0L),
                        recordedAtMillis = obj.optLong("recordedAtMillis", 0L),
                        dismissed = obj.optBoolean("dismissed", true),
                        dismissedAtMillis = if (obj.has("dismissedAtMillis") && !obj.isNull("dismissedAtMillis")) {
                            obj.optLong("dismissedAtMillis")
                        } else {
                            null
                        },
                        matchedRuleName = obj.optString("matchedRuleName").takeIf { it.isNotBlank() },
                        matchedRuleActions = obj.optString("matchedRuleActions").takeIf { it.isNotBlank() },
                        channelId = obj.optString("channelId").takeIf { it.isNotBlank() },
                        channelName = obj.optString("channelName").takeIf { it.isNotBlank() }
                    )
                )
            }
        }.sortedByDescending { it.postTime }
    }
}
