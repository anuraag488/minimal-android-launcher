package com.anu.launcher.ui.components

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

/**
 * Local runtime store for Notification card expand/collapse state and expanded messaging threads.
 * Persists across Home page swipes, app switching, theme/config changes, and background restarts,
 * while remaining strictly excluded from LauncherState and Backup/Restore JSON.
 */
object NotificationUiRuntimeStore {
    private const val PREFS_NAME = "notification_runtime_ui_state"
    private const val KEY_CARD_PREFIX = "card_expanded_"

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @Volatile
    private var loadedFromPrefs = false
    private val cardExpandedMap = mutableStateMapOf<String, Boolean>()
    private val conversationExpandedMap = mutableStateMapOf<String, Boolean>()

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
        }
        return result
    }

    fun preloadFromBackground(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val loaded = readPrefsMap(appCtx)
        mainHandler.post {
            if (loadedFromPrefs) return@post
            loadedFromPrefs = true
            loaded.forEach { (cardId, expanded) ->
                if (cardId !in cardExpandedMap) {
                    cardExpandedMap[cardId] = expanded
                }
            }
        }
    }

    private fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        readPrefsMap(context.applicationContext).forEach { (cardId, expanded) ->
            if (cardId !in cardExpandedMap) {
                cardExpandedMap[cardId] = expanded
            }
        }
    }

    fun isCardExpanded(context: Context, cardId: String): Boolean {
        ensureLoaded(context)
        return cardExpandedMap[cardId] ?: true
    }

    fun setCardExpanded(context: Context, cardId: String, expanded: Boolean) {
        ensureLoaded(context)
        cardExpandedMap[cardId] = expanded
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_CARD_PREFIX$cardId", expanded)
                .apply()
        }
    }

    fun clearCard(context: Context, cardId: String) {
        ensureLoaded(context)
        val drawerKey = "hub_drawer_$cardId"
        cardExpandedMap.remove(cardId)
        cardExpandedMap.remove(drawerKey)
        val groupPrefix = "$cardId|"
        appGroupExpandedMap.keys.toList().forEach { k ->
            if (k.startsWith(groupPrefix)) appGroupExpandedMap.remove(k)
        }
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_CARD_PREFIX$cardId")
                .remove("$KEY_CARD_PREFIX$drawerKey")
                .apply()
        }
    }

    fun isConversationExpanded(notificationKey: String): Boolean =
        conversationExpandedMap[notificationKey] ?: false

    fun setConversationExpanded(notificationKey: String, expanded: Boolean) {
        if (expanded) {
            conversationExpandedMap[notificationKey] = true
        } else {
            conversationExpandedMap.remove(notificationKey)
        }
    }

    private val seenNotificationSignatures = mutableStateMapOf<String, Boolean>()

    fun notificationSeenSignature(item: ActiveNotificationItem): String =
        "${item.key}|${item.postTime}|${item.messages.size}|${item.title.hashCode()}|${item.text.hashCode()}"

    fun isNotificationSeen(item: ActiveNotificationItem): Boolean =
        seenNotificationSignatures.containsKey(notificationSeenSignature(item))

    fun markNotificationsSeen(items: List<ActiveNotificationItem>) {
        items.forEach { item ->
            seenNotificationSignatures[notificationSeenSignature(item)] = true
        }
    }

    fun pruneSeenNotifications(activeItems: List<ActiveNotificationItem>) {
        if (seenNotificationSignatures.isEmpty()) return
        val activeSigs = activeItems.mapTo(HashSet()) { notificationSeenSignature(it) }
        seenNotificationSignatures.keys.toList().forEach { sig ->
            if (sig !in activeSigs) seenNotificationSignatures.remove(sig)
        }
    }

    private val appGroupExpandedMap = mutableStateMapOf<String, Boolean>()

    fun isAppGroupExpanded(cardId: String, packageName: String): Boolean =
        appGroupExpandedMap["$cardId|$packageName"] ?: false

    fun setAppGroupExpanded(cardId: String, packageName: String, expanded: Boolean) {
        val k = "$cardId|$packageName"
        if (expanded) appGroupExpandedMap[k] = true else appGroupExpandedMap.remove(k)
    }

    fun pruneInactiveConversations(activeKeys: Set<String>) {
        if (conversationExpandedMap.isEmpty()) return
        val stale = conversationExpandedMap.keys.filter { it !in activeKeys }
        stale.forEach { conversationExpandedMap.remove(it) }
    }

    fun pruneInactiveAppGroups(cardId: String, activePackages: Set<String>) {
        if (appGroupExpandedMap.isEmpty()) return
        val prefix = "$cardId|"
        val stale = appGroupExpandedMap.keys.filter { k ->
            k.startsWith(prefix) && k.removePrefix(prefix) !in activePackages
        }
        stale.forEach { appGroupExpandedMap.remove(it) }
    }

    private val autoCollapseControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()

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
    val snoozedAtMillis: Long,
    val wakeAtMillis: Long,
    val durationMinutes: Int
)

object NotificationSnoozeStore {
    private const val PREFS_NAME = "notification_snooze_queue_store"
    private const val KEY_ENTRIES_JSON = "entries_json"

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @Volatile
    private var loadedFromPrefs = false
    val entries = mutableStateListOf<SnoozedNotificationEntry>()

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun parseEntriesFromPrefs(appCtx: Context): Pair<List<SnoozedNotificationEntry>, Boolean> {
        val raw = runCatching {
            appCtx
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES_JSON, null)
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
                            snoozedAtMillis = obj.optLong("snoozedAtMillis", now),
                            wakeAtMillis = wakeAt,
                            durationMinutes = obj.optInt("durationMinutes", 15).coerceAtLeast(1)
                        )
                    )
                }
            }
            valid to prunedExpired
        }.getOrDefault(emptyList<SnoozedNotificationEntry>() to false)
    }

    suspend fun ensureLoadedAsync(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val (parsed, prunedExpired) = withContext(Dispatchers.IO) {
            parseEntriesFromPrefs(appCtx)
        }
        withContext(Dispatchers.Main.immediate) {
            if (loadedFromPrefs) return@withContext
            loadedFromPrefs = true
            if (parsed.isNotEmpty()) {
                val existingKeys = entries.mapTo(HashSet()) { it.key }
                parsed.forEach { entry ->
                    if (entry.key !in existingKeys) {
                        entries.add(entry)
                    }
                }
            }
            if (prunedExpired) {
                persist(appCtx)
            }
        }
    }

    fun preloadFromBackground(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val (parsed, prunedExpired) = parseEntriesFromPrefs(appCtx)
        runOnMain {
            if (loadedFromPrefs) return@runOnMain
            loadedFromPrefs = true
            if (parsed.isNotEmpty()) {
                val existingKeys = entries.mapTo(HashSet()) { it.key }
                parsed.forEach { entry ->
                    if (entry.key !in existingKeys) {
                        entries.add(entry)
                    }
                }
            }
            if (prunedExpired) {
                persist(appCtx)
            }
        }
    }

    fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        loadedFromPrefs = true
        val (parsed, prunedExpired) = parseEntriesFromPrefs(appCtx)
        if (parsed.isNotEmpty()) {
            val existingKeys = entries.mapTo(HashSet()) { it.key }
            parsed.forEach { entry ->
                if (entry.key !in existingKeys) {
                    entries.add(entry)
                }
            }
        }
        if (prunedExpired) {
            persist(appCtx)
        }
    }

    private fun persist(context: Context?) {
        val appCtx = context?.applicationContext ?: return
        runCatching {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("key", e.key)
                        put("packageName", e.packageName)
                        put("appName", e.appName)
                        put("title", e.title)
                        put("text", e.text)
                        put("snoozedAtMillis", e.snoozedAtMillis)
                        put("wakeAtMillis", e.wakeAtMillis)
                        put("durationMinutes", e.durationMinutes)
                    }
                )
            }
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES_JSON, arr.toString())
                .apply()
        }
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
            snoozedAtMillis = now,
            wakeAtMillis = wakeAt,
            durationMinutes = durationMinutes
        )
        runOnMain {
            if (appCtx != null) ensureLoaded(appCtx)
            entries.removeAll { it.key == key }
            entries.add(0, entry)
            persist(appCtx)
        }
    }

    fun removeByKey(key: String, context: Context? = null) {
        val appCtx = context?.applicationContext
        runOnMain {
            if (appCtx != null) ensureLoaded(appCtx)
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
            if (appCtx != null) ensureLoaded(appCtx)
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
    val latestByPkg = HashMap<String, Long>()
    notifications.forEach { n ->
        val prev = latestByPkg[n.packageName] ?: 0L
        if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
    }
    return allApps
        .filter { it.packageName in latestByPkg }
        .distinctBy { it.packageName }
        .sortedWith(
            compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                .thenBy { it.label.lowercase() }
        )
        .map { it.key }
}

data class NotificationCardBehaviorConfig(
    val showNotifications: Boolean = true,
    val showWeatherCalendarCard: Boolean = true,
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
    val hideCardBackground: Boolean = false,
    val showCardHeader: Boolean = true,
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

val LocalNotificationCardBehavior = compositionLocalOf { NotificationCardBehaviorConfig() }
internal val LocalNotificationTextDensityApplied = compositionLocalOf { false }
val LocalIsLauncherStarted = compositionLocalOf { true }
