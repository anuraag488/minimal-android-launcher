package com.anu.launcher.ui.components


import androidx.compose.runtime.Stable
import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import com.anu.launcher.data.LauncherJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
        try {
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.all.forEach { (k, v) ->
                if (k.startsWith(KEY_CARD_PREFIX) && v is Boolean) {
                    val cardId = k.removePrefix(KEY_CARD_PREFIX)
                    if (cardId.isNotBlank()) {
                        result[cardId] = v
                    }
                }
            }
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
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
                if (cardId !in cardExpandedMap) {
                    cardExpandedMap[cardId] = expanded
                }
            }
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
        runOnMain {
            cardExpandedMap[cardId] = expanded
        }
        val appCtx = context.applicationContext
        prefsIoQueue.execute {
            try {
                appCtx
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("$KEY_CARD_PREFIX$cardId", expanded)
                    .apply()
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to persist expanded state for $cardId", err)
            }
        }
    }

    private fun keyBelongsToAnyCard(key: String, activeCardIds: Set<String>): Boolean {
        if (key in activeCardIds) return true
        return activeCardIds.any { id -> key.startsWith("$id:") }
    }

    fun pruneOrphanedCardStates(context: Context, activeCardIds: Set<String>) {
        if (!loadedFromPrefs) return
        runOnMain {
            val orphanKeys = cardExpandedMap.keys.filterNot { keyBelongsToAnyCard(it, activeCardIds) }
            orphanKeys.forEach { cardExpandedMap.remove(it) }
        }
        val appCtx = context.applicationContext
        prefsIoQueue.execute {
            try {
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
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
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
        val hasSeen = seenNotificationSignatures.isNotEmpty()
        val hasConv = conversationExpandedMap.isNotEmpty()
        val hasGroups = appGroupExpandedMap.isNotEmpty()
        if (!hasSeen && !hasConv && !hasGroups) return
        val activeSigs = if (hasSeen) activeItems.mapTo(HashSet(activeItems.size)) { notificationSeenSignature(it) } else emptySet()
        val activeKeys = if (hasConv) activeItems.mapTo(HashSet(activeItems.size)) { it.key } else emptySet()
        val activePackages = if (hasGroups) activeItems.mapTo(HashSet(activeItems.size)) { it.packageName } else emptySet()
        runOnMain {
            if (seenNotificationSignatures.isNotEmpty()) {
                seenNotificationSignatures.keys.toList().forEach { sig ->
                    if (sig !in activeSigs) seenNotificationSignatures.remove(sig)
                }
            }
            if (conversationExpandedMap.isNotEmpty()) {
                conversationExpandedMap.keys.toList().forEach { k ->
                    if (k !in activeKeys) conversationExpandedMap.remove(k)
                }
            }
            if (appGroupExpandedMap.isNotEmpty()) {
                appGroupExpandedMap.keys.toList().forEach { k ->
                    val pkg = k.substringAfterLast('|', "")
                    if (pkg.isEmpty() || pkg !in activePackages) appGroupExpandedMap.remove(k)
                }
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
    private const val PREFS_NAME = "notification_snooze_queue_store"
    private const val KEY_ENTRIES_JSON = "entries_json"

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
            val decoded = LauncherJson.decodeFromString<List<SnoozedNotificationEntry>>(raw)
            val valid = decoded.filter { it.key.isNotBlank() && it.wakeAtMillis > now }
            valid to (valid.size != decoded.size)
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
        try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES_JSON, LauncherJson.encodeToString(snapshot))
                .apply()
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(TAG, "Failed to persist snoozed notifications", err)
        }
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
            val current = _entries.value
            if (current.isEmpty()) return@runOnMain
            val next = current.filterNot { it.wakeAtMillis <= nowMillis || it.key in activeCopy }
            if (next.size != current.size) {
                _entries.value = next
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
data class NotificationWidgetBehavior(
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
    val cardPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideBackground: Boolean = false,
    val showNotificationsHeader: Boolean = true,
    val maxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseWhenEmpty: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val stickyGroupHeaders: Boolean = true,
    val snoozedCount: Int = 0,
    val onRegisterScrollController: ((cardId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    val onUnregisterScrollController: ((cardId: String) -> Unit)? = null,
    val onRegisterBackHandler: ((cardId: String, canHandle: () -> Boolean, onBack: () -> Unit) -> Unit)? = null,
    val onUnregisterBackHandler: ((cardId: String) -> Unit)? = null
)

val LocalNotificationWidgetBehavior = compositionLocalOf { NotificationWidgetBehavior() }
internal val LocalNotificationTextDensityApplied = compositionLocalOf { false }
val LocalIsLauncherStarted = compositionLocalOf { true }
val LocalIsCurrentHomePage = compositionLocalOf { true }
val LocalSystemTimeChangeTick = compositionLocalOf { 0 }


