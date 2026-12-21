package com.anu.launcher.ui.components

import androidx.compose.runtime.Immutable

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject
import org.json.JSONArray
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import com.anu.launcher.data.AtomicJsonFileStore
import com.anu.launcher.data.CoalescingDiskWriter
import com.anu.launcher.data.SerializedIoQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import com.anu.launcher.data.LauncherLogger

/**
 * Local runtime store for Notification card expand/collapse state and expanded messaging threads.
 * Persists across Home page swipes, app switching, theme/config changes, and background restarts,
 * while remaining strictly excluded from LauncherState and Backup/Restore JSON.
 */
internal val SharedMainHandler: android.os.Handler by lazy {
    android.os.Handler(android.os.Looper.getMainLooper())
}

object NotificationUiRuntimeStore {
    private const val TAG = "NotificationUiRuntimeStore"
    private const val PREFS_NAME = "notification_runtime_ui_state"
    private const val KEY_CARD_PREFIX = "card_expanded_"

    @Volatile
    private var loadedFromPrefs = false
    private val preloadStarted = AtomicBoolean(false)
    private val clearedBeforeLoad = ConcurrentHashMap.newKeySet<String>()
    private val prefsIoQueue = SerializedIoQueue()
    private val cardExpandedMap = mutableStateMapOf<String, Boolean>()
    private val conversationExpandedMap = mutableStateMapOf<String, Boolean>()

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            SharedMainHandler.post(block)
        }
    }

    private fun readPrefsMap(appCtx: Context): Map<String, Boolean> {
        val result = HashMap<String, Boolean>()
        runCatching {
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.all.forEach { (k, v) ->
                if (k.startsWith(KEY_CARD_PREFIX) && v is Boolean) {
                    val cardId = k.removePrefix(KEY_CARD_PREFIX)
                    if (cardId.isNotBlank()) {
                        result[cardId] = v
                    }
                }
            }
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to read notification UI prefs", err)
        }
        return result
    }

    fun preloadFromBackground(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val loaded = readPrefsMap(appCtx)
        SharedMainHandler.post {
            if (loadedFromPrefs) return@post
            loadedFromPrefs = true
            loaded.forEach { (cardId, expanded) ->
                if (cardId !in cardExpandedMap && cardId !in clearedBeforeLoad) {
                    cardExpandedMap[cardId] = expanded
                }
            }
            clearedBeforeLoad.clear()
        }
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

    fun isCardExpanded(context: Context, cardId: String): Boolean {
        triggerAsyncPreloadIfNeeded(context)
        return cardExpandedMap[cardId] ?: true
    }

    fun setCardExpanded(context: Context, cardId: String, expanded: Boolean) {
        triggerAsyncPreloadIfNeeded(context)
        clearedBeforeLoad.remove(cardId)
        runOnMain {
            cardExpandedMap[cardId] = expanded
        }
        val appCtx = context.applicationContext
        prefsIoQueue.execute {
            runCatching {
                appCtx
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("$KEY_CARD_PREFIX$cardId", expanded)
                    .apply()
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to persist expanded state for $cardId", err)
            }
        }
    }

    private fun keyBelongsToCard(key: String, cardId: String): Boolean =
        key == cardId ||
            key.startsWith("$cardId:") ||
            key == "hub_drawer_$cardId" ||
            key.startsWith("hub_drawer_${cardId}_")

    private fun keyBelongsToAnyCard(key: String, activeCardIds: Set<String>): Boolean {
        if (key in activeCardIds) return true
        if (key.startsWith("hub_drawer_")) {
            val rem = key.removePrefix("hub_drawer_")
            return rem in activeCardIds || activeCardIds.any { id -> rem.startsWith("${id}_") }
        }
        return activeCardIds.any { id -> key.startsWith("$id:") }
    }

    fun clearCard(context: Context, cardId: String) {
        triggerAsyncPreloadIfNeeded(context)
        val drawerKey = "hub_drawer_$cardId"
        if (!loadedFromPrefs) {
            clearedBeforeLoad.add(cardId)
            clearedBeforeLoad.add(drawerKey)
        }
        runOnMain {
            cardExpandedMap.keys.toList().forEach { k ->
                if (keyBelongsToCard(k, cardId)) cardExpandedMap.remove(k)
            }
            val groupPrefix = "$cardId|"
            val scopedPrefix = "$cardId:"
            appGroupExpandedMap.keys.toList().forEach { k ->
                if (k.startsWith(groupPrefix) || k.startsWith(scopedPrefix)) {
                    appGroupExpandedMap.remove(k)
                }
            }
        }
        val appCtx = context.applicationContext
        prefsIoQueue.execute {
            runCatching {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val matchingKeys = prefs.all.keys.filter { prefKey ->
                    prefKey.startsWith(KEY_CARD_PREFIX) &&
                        keyBelongsToCard(prefKey.removePrefix(KEY_CARD_PREFIX), cardId)
                }
                prefs.edit().apply {
                    remove("$KEY_CARD_PREFIX$cardId")
                    remove("$KEY_CARD_PREFIX$drawerKey")
                    matchingKeys.forEach { remove(it) }
                }.apply()
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to clear persisted state for $cardId", err)
            }
        }
    }

    fun pruneOrphanedCardStates(context: Context, activeCardIds: Set<String>) {
        if (!loadedFromPrefs) return
        val orphanKeys = cardExpandedMap.keys.filterNot { keyBelongsToAnyCard(it, activeCardIds) }
        if (orphanKeys.isNotEmpty()) {
            runOnMain {
                orphanKeys.forEach { cardExpandedMap.remove(it) }
            }
        }
        val appCtx = context.applicationContext
        prefsIoQueue.execute {
            runCatching {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val stalePrefKeys = prefs.all.keys.filter { k ->
                    k.startsWith(KEY_CARD_PREFIX) &&
                        !keyBelongsToAnyCard(k.removePrefix(KEY_CARD_PREFIX), activeCardIds)
                }
                if (stalePrefKeys.isNotEmpty()) {
                    prefs.edit().apply {
                        stalePrefKeys.forEach { remove(it) }
                    }.apply()
                }
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to prune orphaned card prefs", err)
            }
        }
    }

    fun isConversationExpanded(notificationKey: String): Boolean =
        conversationExpandedMap[notificationKey] ?: false

    fun setConversationExpanded(notificationKey: String, expanded: Boolean) {
        runOnMain {
            if (expanded) {
                conversationExpandedMap[notificationKey] = true
            } else {
                conversationExpandedMap.remove(notificationKey)
            }
        }
    }

    private val seenNotificationSignatures = mutableStateMapOf<String, Boolean>()

    fun notificationSeenSignature(item: ActiveNotificationItem): String =
        "${item.key}|${item.postTime}|${item.messages.size}|${item.title.hashCode()}|${item.text.hashCode()}"

    fun isNotificationSeen(item: ActiveNotificationItem): Boolean =
        seenNotificationSignatures.containsKey(notificationSeenSignature(item))

    fun markNotificationsSeen(items: List<ActiveNotificationItem>) {
        if (items.isEmpty()) return
        val sigs = items.map { notificationSeenSignature(it) }
        runOnMain {
            sigs.forEach { sig -> seenNotificationSignatures[sig] = true }
        }
    }

    fun pruneSeenNotifications(activeItems: List<ActiveNotificationItem>) {
        if (seenNotificationSignatures.isEmpty()) return
        val activeSigs = activeItems.mapTo(HashSet()) { notificationSeenSignature(it) }
        runOnMain {
            seenNotificationSignatures.keys.toList().forEach { sig ->
                if (sig !in activeSigs) seenNotificationSignatures.remove(sig)
            }
        }
    }

    private val appGroupExpandedMap = mutableStateMapOf<String, Boolean>()

    fun isAppGroupExpanded(cardId: String, packageName: String): Boolean =
        appGroupExpandedMap["$cardId|$packageName"] ?: false

    fun setAppGroupExpanded(cardId: String, packageName: String, expanded: Boolean) {
        val k = "$cardId|$packageName"
        runOnMain {
            if (expanded) appGroupExpandedMap[k] = true else appGroupExpandedMap.remove(k)
        }
    }

    fun pruneInactiveConversations(activeKeys: Set<String>) {
        if (conversationExpandedMap.isEmpty()) return
        runOnMain {
            val stale = conversationExpandedMap.keys.filter { it !in activeKeys }
            stale.forEach { conversationExpandedMap.remove(it) }
        }
    }

    fun pruneInactiveAppGroups(cardId: String, activePackages: Set<String>) {
        if (appGroupExpandedMap.isEmpty()) return
        val prefix = "$cardId|"
        val scopedPrefix = "$cardId:"
        runOnMain {
            val stale = appGroupExpandedMap.keys.filter { k ->
                (k.startsWith(prefix) && k.removePrefix(prefix) !in activePackages) ||
                    (k.startsWith(scopedPrefix) && k.substringAfterLast('|', "") !in activePackages)
            }
            stale.forEach { appGroupExpandedMap.remove(it) }
        }
    }

    private val autoCollapseControllers = ConcurrentHashMap<String, Pair<() -> Boolean, () -> Unit>>()

    fun registerAutoCollapseController(
        key: String,
        isExpanded: () -> Boolean,
        collapse: () -> Unit
    ) {
        autoCollapseControllers[key] = isExpanded to collapse
    }

    fun unregisterAutoCollapseController(key: String) {
        autoCollapseControllers.remove(key)
    }

    fun hasExpandedAutoCollapseSections(cardIds: Set<String>): Boolean {
        if (autoCollapseControllers.isEmpty() || cardIds.isEmpty()) return false
        return autoCollapseControllers.entries.any { (k, pair) ->
            val cardId = k.substringBefore(':')
            cardId in cardIds && pair.first()
        }
    }

    fun collapseAllAutoCollapseSections(cardIds: Set<String>) {
        if (autoCollapseControllers.isEmpty() || cardIds.isEmpty()) return
        autoCollapseControllers.entries.toList().forEach { (k, pair) ->
            val cardId = k.substringBefore(':')
            if (cardId in cardIds && pair.first()) {
                pair.second()
            }
        }
    }
}

data class SnoozedNotificationEntry(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val wakeAtMillis: Long
)

object NotificationSnoozeStore {
    private const val PREFS_NAME = "notification_snooze_queue_store"
    private const val KEY_ENTRIES_JSON = "entries_json"

    private const val TAG = "SnoozedNotificationStore"

    @Volatile
    private var loadedFromPrefs = false
    private val preloadStarted = AtomicBoolean(false)
    private val removedKeysBeforeLoad = ConcurrentHashMap.newKeySet<String>()
    private val persistWriter = CoalescingDiskWriter<Pair<Context, List<SnoozedNotificationEntry>>>(
        onWrite = { (appCtx, snapshot) -> writeSnapshotToPrefs(appCtx, snapshot) }
    )
    val entries = mutableStateListOf<SnoozedNotificationEntry>()

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            SharedMainHandler.post(block)
        }
    }

    private fun parseEntriesFromPrefs(appCtx: Context): Pair<List<SnoozedNotificationEntry>, Boolean> {
        val raw = runCatching {
            appCtx
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES_JSON, null)
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to read snoozed notifications prefs", err)
        }.getOrNull() ?: return emptyList<SnoozedNotificationEntry>() to false
        val now = System.currentTimeMillis()
        return runCatching {
            val arr = JSONArray(raw)
            var prunedExpired = false
            val valid = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("key")
                    val wakeAt = obj.optLong("wakeAtMillis", 0L)
                    if (key.isBlank() || wakeAt <= now) {
                        prunedExpired = true
                        continue
                    }
                    add(
                        SnoozedNotificationEntry(
                            key = key,
                            packageName = obj.optString("packageName", ""),
                            appName = obj.optString("appName", ""),
                            title = obj.optString("title", ""),
                            text = obj.optString("text", ""),
                            wakeAtMillis = wakeAt
                        )
                    )
                }
            }
            valid to prunedExpired
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to parse snoozed notifications JSON", err)
        }.getOrDefault(emptyList<SnoozedNotificationEntry>() to false)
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
            val existingKeys = entries.mapTo(HashSet()) { it.key }
            parsed.forEach { entry ->
                if (entry.key in removedKeysBeforeLoad) {
                    needsPersist = true
                } else if (entry.key !in existingKeys) {
                    entries.add(entry)
                }
            }
        }
        removedKeysBeforeLoad.clear()
        if (needsPersist) {
            persist(appCtx)
        }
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
        runCatching {
            val arr = JSONArray()
            snapshot.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("key", e.key)
                        put("packageName", e.packageName)
                        put("appName", e.appName)
                        put("title", e.title)
                        put("text", e.text)
                        put("wakeAtMillis", e.wakeAtMillis)
                    }
                )
            }
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES_JSON, arr.toString())
                .apply()
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to persist snoozed notifications", err)
        }
    }

    private fun persist(context: Context?) {
        val appCtx = context?.applicationContext ?: return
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
            entries.removeAll { it.key == key }
            entries.add(0, entry)
            persist(appCtx)
        }
    }

    fun removeByKey(key: String, context: Context? = null) {
        val appCtx = context?.applicationContext
        runOnMain {
            if (appCtx != null) triggerAsyncPreloadIfNeeded(appCtx)
            if (!loadedFromPrefs) removedKeysBeforeLoad.add(key)
            if (entries.removeAll { it.key == key }) {
                persist(appCtx)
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
            if (entries.isEmpty()) return@runOnMain
            if (entries.removeAll { it.wakeAtMillis <= nowMillis || it.key in activeCopy }) {
                persist(appCtx)
            }
        }
    }
}

val LocalNotifiedAppKeys = compositionLocalOf<List<String>> { emptyList() }

fun computeNotifiedAppKeys(
    notifications: List<ActiveNotificationItem>,
    allApps: List<AppInfo>
): List<String> {
    if (notifications.isEmpty() || allApps.isEmpty()) return emptyList()
    val latestByBadgeKey = HashMap<String, Long>()
    notifications.forEach { n ->
        val badgeKey = n.notificationBadgeKey
        val prev = latestByBadgeKey[badgeKey] ?: 0L
        if (n.postTime > prev) latestByBadgeKey[badgeKey] = n.postTime
    }
    return allApps
        .filter { it.notificationBadgeKey in latestByBadgeKey }
        .distinctBy { it.notificationBadgeKey }
        .sortedWith(
            compareByDescending<AppInfo> { latestByBadgeKey[it.notificationBadgeKey] ?: 0L }
                .thenBy { it.label.lowercase() }
        )
        .map { it.key }
}

@Stable
data class SmartHubBehaviorConfig(
    val showNotifications: Boolean = true,
    val showWeatherCalendarInSmartHub: Boolean = true,
    val pinWeatherCalendarAtTop: Boolean = false,
    val pinNotificationsAtTop: Boolean = false,
    val includePackages: List<String> = emptyList(),
    val excludePackages: List<String> = emptyList(),
    val swipeLeftAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val swipeRightAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val defaultSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    val onSnoozeNotification: (key: String, durationMinutes: Int) -> Unit = { key, mins ->
        NotificationHub.snooze(key, mins.toLong() * 60_000L)
    },
    val onSwipeUpHome: (() -> Unit)? = null,
    val onSwipeDownHome: (() -> Unit)? = null,
    val showWidgetBorders: Boolean = true,
    val textScalePercent: Int = NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT,
    val headerTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val titleTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val bodyTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val imageScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val appIconScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val thumbScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val bigPictureScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val chatPhotoScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val showSnoozeButton: Boolean = true,
    val controlButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT,
    val actionButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT,
    val itemSpacingDp: Int = NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP,
    val containerSpacingDp: Int = NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP,
    val cardPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideBackground: Boolean = false,
    val blurBackground: Boolean = true,
    val showNotificationsHeader: Boolean = true,
    val maxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseWhenEmpty: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val stickyContainerHeaders: Boolean = true,
    val pinCollapsedScrolledHeaders: Boolean = false,
    val snoozedCount: Int = 0,
    val onOpenSnoozedQueue: (() -> Unit)? = null,
    val onOpenNotificationHistory: (() -> Unit)? = null,
    val onOpenNotificationRules: (() -> Unit)? = null,
    val onOpenAllNotifications: (() -> Unit)? = null,
    val onOpenSettings: (() -> Unit)? = null,
    val onRegisterScrollController: ((cardId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    val onUnregisterScrollController: ((cardId: String) -> Unit)? = null
)

val LocalSmartHubBehavior = compositionLocalOf { SmartHubBehaviorConfig() }
internal val LocalNotificationTextDensityApplied = compositionLocalOf { false }
val LocalIsLauncherStarted = compositionLocalOf { true }
