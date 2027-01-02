package com.anu.launcher.feature.notifications
import com.anu.launcher.core.SharedMainHandler


import androidx.compose.runtime.Stable
import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import java.util.concurrent.ConcurrentHashMap
import com.anu.launcher.data.AtomicJsonFileStore
import com.anu.launcher.data.CoalescingDiskWriter
import com.anu.launcher.data.LauncherJson
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import com.anu.launcher.core.LauncherLogger

/**
 * Local runtime store for Notification card expand/collapse state and expanded messaging threads.
 * Persists across Home page swipes, app switching, theme/config changes, and background restarts,
 * while remaining strictly excluded from LauncherState and Backup/Restore JSON.
 */

private typealias CardExpandedMap = Map<String, Boolean>

object NotificationUiRuntimeStore {
    private const val TAG = "NotificationUiRuntimeStore"
    private const val FILE_NAME = "notification_ui_state.json"
    private const val TEMP_FILE_NAME = "notification_ui_state.json.tmp"

    private val fileLock = Any()
    @Volatile
    private var loadedFromDisk = false
    private val preloadStarted = AtomicBoolean(false)
    private val cardExpandedMap = mutableStateMapOf<String, Boolean>()
    private val conversationExpandedMap = mutableStateMapOf<String, Boolean>()
    private val persistWriter = CoalescingDiskWriter<Pair<Context, Map<String, Boolean>>>(
        onWrite = { (appCtx, snapshot) -> writeExpandedMapToDisk(appCtx, snapshot) },
        onError = { err -> LauncherLogger.w(TAG, "Failed to persist notification UI state", err) }
    )

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            SharedMainHandler.post(block)
        }
    }

    private fun readExpandedMapFromDisk(appCtx: Context): Map<String, Boolean> {
        return synchronized(fileLock) {
            val file = File(appCtx.filesDir, FILE_NAME)
            if (!file.exists() || file.length() > 512L * 1024L) return@synchronized emptyMap()
            runCatching {
                val decoded: CardExpandedMap = LauncherJson.decodeFromString(file.readText(Charsets.UTF_8))
                decoded.filterKeys { it.isNotBlank() }
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to read notification_ui_state.json", err)
            }.getOrDefault(emptyMap())
        }
    }

    private fun writeExpandedMapToDisk(appCtx: Context, snapshot: Map<String, Boolean>) {
        synchronized(fileLock) {
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = File(appCtx.filesDir, FILE_NAME),
                tempFile = File(appCtx.filesDir, TEMP_FILE_NAME),
                payload = LauncherJson.encodeToString(snapshot)
            )
        }
    }

    fun preloadFromBackground(context: Context) {
        if (loadedFromDisk) return
        val appCtx = context.applicationContext
        val loaded = readExpandedMapFromDisk(appCtx)
        SharedMainHandler.post {
            if (loadedFromDisk) return@post
            loadedFromDisk = true
            var hadPendingEdits = false
            if (cardExpandedMap.isNotEmpty()) hadPendingEdits = true
            loaded.forEach { (cardId, expanded) ->
                if (cardId !in cardExpandedMap) {
                    cardExpandedMap[cardId] = expanded
                }
            }
            if (hadPendingEdits) {
                persistWriter.enqueue(appCtx to LinkedHashMap(cardExpandedMap), debounceMs = 200L)
            }
        }
    }

    private fun triggerAsyncPreloadIfNeeded(context: Context) {
        if (loadedFromDisk) return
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
        val appCtx = context.applicationContext
        runOnMain {
            cardExpandedMap[cardId] = expanded
            if (loadedFromDisk) {
                persistWriter.enqueue(appCtx to LinkedHashMap(cardExpandedMap), debounceMs = 250L)
            }
        }
    }

    private fun keyBelongsToAnyCard(key: String, activeCardIds: Set<String>): Boolean {
        if (key in activeCardIds) return true
        return activeCardIds.any { id -> key.startsWith("$id:") }
    }

    fun pruneOrphanedCardStates(context: Context, activeCardIds: Set<String>) {
        if (!loadedFromDisk) return
        val appCtx = context.applicationContext
        runOnMain {
            val orphanKeys = cardExpandedMap.keys.filterNot { keyBelongsToAnyCard(it, activeCardIds) }
            if (orphanKeys.isNotEmpty()) {
                orphanKeys.forEach { cardExpandedMap.remove(it) }
                persistWriter.enqueue(appCtx to LinkedHashMap(cardExpandedMap), debounceMs = 250L)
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
        val activePackages = if (hasGroups) activeItems.mapTo(HashSet(activeItems.size)) { it.notificationBadgeKey } else emptySet()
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

@Stable
class NotificationLiveFeedState {
    var activeNotifications by mutableStateOf<List<ActiveNotificationItem>>(emptyList())
        internal set
    var visibleNotifications by mutableStateOf<List<ActiveNotificationItem>>(emptyList())
        internal set
    var hiddenOngoingCount by mutableIntStateOf(0)
        internal set
    var notifiedAppKeys by mutableStateOf<List<String>>(emptyList())
        internal set
    var snoozedCount by mutableIntStateOf(0)
        internal set

    internal fun update(
        active: List<ActiveNotificationItem>,
        visible: List<ActiveNotificationItem>,
        hiddenOngoing: Int,
        notifiedKeys: List<String>,
        snoozed: Int
    ) {
        if (activeNotifications != active) activeNotifications = active
        if (visibleNotifications != visible) visibleNotifications = visible
        if (hiddenOngoingCount != hiddenOngoing) hiddenOngoingCount = hiddenOngoing
        if (notifiedAppKeys != notifiedKeys) notifiedAppKeys = notifiedKeys
        if (snoozedCount != snoozed) snoozedCount = snoozed
    }
}

val LocalNotificationLiveFeed = staticCompositionLocalOf { NotificationLiveFeedState() }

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

private val DefaultNotificationSnoozeHandler: (String, Int) -> Unit = { key, mins ->
    NotificationHub.snooze(key, mins.toLong() * 60_000L)
}

@Stable
data class NotificationWidgetBehavior(
    val includePackages: List<String> = emptyList(),
    val excludePackages: List<String> = emptyList(),
    val swipeLeftAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val swipeRightAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val defaultSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    val onSnoozeNotification: (key: String, durationMinutes: Int) -> Unit = DefaultNotificationSnoozeHandler,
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


