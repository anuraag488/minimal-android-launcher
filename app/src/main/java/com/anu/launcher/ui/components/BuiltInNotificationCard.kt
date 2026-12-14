package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.Image
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.DragPayload
import org.json.JSONObject
import org.json.JSONArray
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurBackdrop
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.appwidget.AppWidgetManager
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Shape
import com.anu.launcher.ui.theme.LauncherPalette

/**
 * Local runtime store for Notification card expand/collapse state and expanded messaging threads.
 * Persists across Home page swipes, app switching, theme/config changes, and background restarts,
 * while remaining strictly excluded from LauncherState and Backup/Restore JSON.
 */
object NotificationUiRuntimeStore {
    private const val PREFS_NAME = "notification_runtime_ui_state"
    private const val KEY_CARD_PREFIX = "card_expanded_"

    private var loadedFromPrefs = false
    private val cardExpandedMap = mutableStateMapOf<String, Boolean>()
    private val conversationExpandedMap = mutableStateMapOf<String, Boolean>()

    private fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.all.forEach { (k, v) ->
                if (k.startsWith(KEY_CARD_PREFIX) && v is Boolean) {
                    val cardId = k.removePrefix(KEY_CARD_PREFIX)
                    if (cardId.isNotBlank()) {
                        cardExpandedMap[cardId] = v
                    }
                }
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
        cardExpandedMap.remove(cardId)
        val groupPrefix = "$cardId|"
        appGroupExpandedMap.keys.toList().forEach { k ->
            if (k.startsWith(groupPrefix)) appGroupExpandedMap.remove(k)
        }
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_CARD_PREFIX$cardId")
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

    @Volatile
    private var loadedFromPrefs = false
    val entries = mutableStateListOf<SnoozedNotificationEntry>()

    private fun parseEntriesFromPrefs(appCtx: Context): List<SnoozedNotificationEntry> {
        val raw = runCatching {
            appCtx
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES_JSON, null)
        }.getOrNull() ?: return emptyList()
        val now = System.currentTimeMillis()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("key")
                    val wakeAt = obj.optLong("wakeAtMillis", 0L)
                    if (key.isBlank() || wakeAt <= now) continue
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
        }.getOrDefault(emptyList())
    }

    suspend fun ensureLoadedAsync(context: Context) {
        if (loadedFromPrefs) return
        val appCtx = context.applicationContext
        val parsed = withContext(Dispatchers.IO) {
            parseEntriesFromPrefs(appCtx)
        }
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        if (parsed.isNotEmpty()) {
            val existingKeys = entries.mapTo(HashSet()) { it.key }
            parsed.forEach { entry ->
                if (entry.key !in existingKeys) {
                    entries.add(entry)
                }
            }
        }
    }

    fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        val parsed = parseEntriesFromPrefs(context.applicationContext)
        if (parsed.isNotEmpty()) {
            entries.clear()
            entries.addAll(parsed)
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
        if (context != null) ensureLoaded(context)
        val now = System.currentTimeMillis()
        val wakeAt = now + durationMinutes.toLong().coerceAtLeast(1L) * 60_000L
        entries.removeAll { it.key == key }
        entries.add(
            0,
            SnoozedNotificationEntry(
                key = key,
                packageName = packageName,
                appName = appName.ifBlank { packageName },
                title = title.trim(),
                text = text.trim(),
                snoozedAtMillis = now,
                wakeAtMillis = wakeAt,
                durationMinutes = durationMinutes
            )
        )
        persist(context)
    }

    fun removeByKey(key: String, context: Context? = null) {
        if (context != null) ensureLoaded(context)
        if (entries.removeAll { it.key == key }) {
            persist(context)
        }
    }

    fun pruneExpiredOrReappeared(
        activeKeys: Set<String>,
        nowMillis: Long = System.currentTimeMillis(),
        context: Context? = null
    ) {
        if (context != null) ensureLoaded(context)
        if (entries.isEmpty()) return
        if (entries.removeAll { it.wakeAtMillis <= nowMillis || it.key in activeKeys }) {
            persist(context)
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

/**
 * Built-in Home Screen Notification Widget component.
 * - Shows complete notification text, media controls pinned at top, and inline Direct Reply.
 * - Supports dynamic height (up to a configurable max height) or fixed sub-grid sizing.
 * - Supports toggling swipe-to-dismiss and placing the close button on either left or right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInNotificationCard(
    item: HomeItem.NotificationCard,
    pageIndex: Int,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean = false,
    visibleViewportHeightDp: Dp = Dp.Unspecified,
    pageScrollOffsetFromCardTopPx: () -> Float = { 0f },
    showFloatingSearchInsideCard: Boolean = true,
    dynamicHeight: Boolean,
    maxHeightDp: Dp,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    showWeather: Boolean = true,
    weatherState: WeatherUiState = WeatherUiState.MissingApiKey,
    showCalendar: Boolean = true,
    hasCalendarPermission: Boolean = false,
    upcomingEvents: List<UpcomingCalendarEvent> = emptyList(),
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRefreshWeather: () -> Unit = {},
    onConfigureWeather: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    onOpenWeatherDetails: () -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit = {},
    onOpenCalendarApp: () -> Unit = {},
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeNotificationCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationCardBehavior.current
    val quickHub = LocalNotificationCardQuickHubBridge.current
    val effectiveShowNotifications = item.showNotificationsOverride ?: behavior.showNotifications
    val effectivePinNotifications = item.pinNotificationsOverride ?: behavior.pinNotificationsAtTop
    val effectiveShowCardHeader = item.showCardHeaderOverride ?: behavior.showCardHeader
    val effectiveShowWeatherCalendar = item.showWeatherCalendarOverride ?: behavior.showWeatherCalendarCard
    val effectivePinWeatherCalendar = item.pinWeatherCalendarOverride ?: behavior.pinWeatherCalendarAtTop
    val effectiveHideOuterBackground = item.hideCardBackgroundOverride ?: behavior.hideCardBackground
    val effectiveSearchPosition = item.searchPositionOverride ?: quickHub.searchPosition
    val effectiveIncludePackages = item.notificationIncludePackagesOverride ?: behavior.includePackages
    val effectiveExcludePackages = item.notificationExcludePackagesOverride ?: behavior.excludePackages
    val effectiveBehavior = remember(
        behavior,
        effectiveShowNotifications,
        effectivePinNotifications,
        effectiveShowCardHeader,
        effectiveShowWeatherCalendar,
        effectivePinWeatherCalendar,
        effectiveHideOuterBackground,
        effectiveIncludePackages,
        effectiveExcludePackages
    ) {
        behavior.copy(
            showNotifications = effectiveShowNotifications,
            pinNotificationsAtTop = effectivePinNotifications,
            showCardHeader = effectiveShowCardHeader,
            showWeatherCalendarCard = effectiveShowWeatherCalendar,
            pinWeatherCalendarAtTop = effectivePinWeatherCalendar,
            hideCardBackground = effectiveHideOuterBackground,
            includePackages = effectiveIncludePackages,
            excludePackages = effectiveExcludePackages
        )
    }
    val activeHubWidgets = remember(quickHub.smartHubWidgets, item.enabledHubWidgetIdsOverride) {
        val overrideIds = item.enabledHubWidgetIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            quickHub.smartHubWidgets.filter { it.id in idSet }
        } else {
            quickHub.smartHubWidgets.filter { it.enabled }
        }
    }
    val rawActiveQuickContainers = remember(quickHub.containers, item.enabledContainerIdsOverride) {
        val overrideIds = item.enabledContainerIdsOverride
        if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            quickHub.containers.filter { it.id in idSet }
        } else {
            quickHub.containers.filter { it.enabled }
        }
    }
    val rawSectionOrder = item.sectionOrderOverride ?: quickHub.launcherState.settings.smartHubSectionOrder
    val orderedHubSectionTokens = remember(
        rawSectionOrder,
        rawActiveQuickContainers,
        activeHubWidgets
    ) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = rawSectionOrder,
            containerIds = rawActiveQuickContainers.map { it.id },
            widgetIds = activeHubWidgets.map { it.id }
        )
    }
    val activeQuickContainers = remember(rawActiveQuickContainers, orderedHubSectionTokens) {
        val byId = rawActiveQuickContainers.associateBy { it.id }
        orderedHubSectionTokens.mapNotNull { tok ->
            SmartHubSectionKeys.containerIdFrom(tok)?.let { byId[it] }
        }
    }
    val resolvedQuickContainerItems = remember(
        activeQuickContainers,
        quickHub.containers,
        quickHub.launcherState,
        quickHub.allApps,
        quickHub.notifications,
        quickHub.notifiedAppKeys
    ) {
        resolveAllQuickHubContainers(activeQuickContainers, quickHub)
    }
    val visibleQuickContainersById = remember(activeQuickContainers, resolvedQuickContainerItems) {
        activeQuickContainers
            .filter { !resolvedQuickContainerItems[it.id].isNullOrEmpty() }
            .associateBy { it.id }
    }
    val activeHubWidgetsById = remember(activeHubWidgets) {
        activeHubWidgets.associateBy { it.id }
    }
    val hasFloatingSearch = effectiveSearchPosition != NotificationCardSearchPosition.OFF && !isResizing
    val floatingBottomPad = if (hasFloatingSearch) 54.dp else 4.dp
    val hideOuterBackground = effectiveHideOuterBackground
    val showFrostedFrame = !hideOuterBackground && palette.isTransparentTheme && behavior.showWidgetBorders
    val showWidgetBorder = !hideOuterBackground &&
        behavior.showWidgetBorders &&
        !palette.isTransparentTheme &&
        palette.cardSurface.alpha > 0.02f
    val hubPalette = remember(palette, hideOuterBackground, behavior.showWidgetBorders) {
        resolveSmartHubContentPalette(
            palette = palette,
            hideOuterBackground = hideOuterBackground,
            showWidgetBorders = behavior.showWidgetBorders
        )
    }
    val barPosHolder = remember(item.id) { NotificationBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    val includePkgSet = remember(effectiveIncludePackages) { effectiveIncludePackages.toSet() }
    val excludePkgSet = remember(effectiveExcludePackages) { effectiveExcludePackages.toSet() }
    val containerNotifications = remember(notifications, includePkgSet, excludePkgSet) {
        if (includePkgSet.isEmpty() && excludePkgSet.isEmpty()) {
            notifications
        } else {
            notifications.filter { n ->
                val included = includePkgSet.isEmpty() || n.packageName in includePkgSet || n.isRuleForceIncluded
                val excluded = n.packageName in excludePkgSet && !n.isRuleForceIncluded
                included && !excluded
            }
        }
    }
    val clearableCount = remember(containerNotifications) {
        containerNotifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val unseenContainerCount = containerNotifications.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val useDynamicSizing = dynamicHeight && !isResizing

    val outerSizeModifier = if (useDynamicSizing) {
        modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp)
    } else {
        modifier.fillMaxSize()
    }

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = RoundedCornerShape(outerRadius)
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, behavior.textScalePercent) {
        val factor = behavior.textScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ) / 100f
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }
    val innerPadDp = if (hideOuterBackground) {
        0.dp
    } else {
        behavior.cardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ).dp
    }
    val itemSpacingDp = behavior.itemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val containerSpacingDp = behavior.containerSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
        NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
    ).dp
    val maxVisibleCap = behavior.maxVisibleCount.coerceIn(
        NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
        NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
    )
    val displayedNotifications = remember(containerNotifications, maxVisibleCap) {
        if (maxVisibleCap > 0 && containerNotifications.size > maxVisibleCap) {
            containerNotifications.take(maxVisibleCap)
        } else {
            containerNotifications
        }
    }
    val groupedSlots = remember(displayedNotifications, behavior.groupNotificationsByApp) {
        if (!behavior.groupNotificationsByApp) {
            displayedNotifications.map { NotificationDisplaySlot.Single(it) }
        } else {
            buildNotificationDisplaySlots(displayedNotifications)
        }
    }
    val truncatedCount = (containerNotifications.size - displayedNotifications.size).coerceAtLeast(0)

    val hubSwipeDragThresholdPx = with(baseDensity) { 44.dp.toPx() }
    val hubSwipeFlingThresholdPx = with(baseDensity) { 520.dp.toPx() }
    val latestSwipeUpHome by rememberUpdatedState(behavior.onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(behavior.onSwipeDownHome)
    val hubGesturesEnabled = !isResizing &&
        !isOnScrollableHomePage &&
        (behavior.onSwipeUpHome != null || behavior.onSwipeDownHome != null)

    val outerCardHasFrame = !isResizing && !hideOuterBackground && (
        showFrostedFrame || (!palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f)
    )
    val outerCardBlurred = outerCardHasFrame && LocalWallpaperBlurBackdrop.current != null
    var cardInnerHeightPx by remember(item.id) { mutableIntStateOf(0) }
    var pinnedBlockHeightPx by remember(item.id) { mutableIntStateOf(0) }
    val latestPageScrollOffsetFromCardTopPx by rememberUpdatedState(pageScrollOffsetFromCardTopPx)
    BoxWithConstraints(modifier = outerSizeModifier) {
        val cardMaxHeightDp = maxHeight
        val resolvedViewportHeightDp = if (visibleViewportHeightDp != Dp.Unspecified) {
            visibleViewportHeightDp
        } else {
            LocalConfiguration.current.screenHeightDp.dp
        }
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalNotificationTextDensityApplied provides true,
            LocalParentHasWallpaperBlur provides outerCardBlurred,
            LocalLauncherPalette provides hubPalette,
            LocalNotificationCardBehavior provides effectiveBehavior
        ) {
        val stickyFrameVpPx = with(baseDensity) { resolvedViewportHeightDp.toPx() }
        val stickyFrameOuterPadPx = with(baseDensity) {
            (if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
            ).dp).toPx()
        }
        if (outerCardHasFrame) {
            val vpPxInt = stickyFrameVpPx.roundToInt()
            val minFrameHeightPx = (stickyFrameOuterPadPx * 2f + with(baseDensity) { 2.dp.toPx() }).roundToInt()
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val totalH = constraints.maxHeight
                        if (!isOnScrollableHomePage || isResizing || totalH <= vpPxInt) {
                            val placeable = measurable.measure(constraints)
                            layout(constraints.maxWidth, totalH) {
                                placeable.placeRelative(0, 0)
                            }
                        } else {
                            val scrollPast = latestPageScrollOffsetFromCardTopPx()
                            val visTop = scrollPast.roundToInt().coerceIn(0, totalH)
                            val visBottom = (scrollPast + vpPxInt).roundToInt().coerceIn(visTop, totalH)
                            val visH = (visBottom - visTop).coerceAtLeast(0)
                            if (visH <= minFrameHeightPx) {
                                layout(constraints.maxWidth, totalH) {}
                            } else {
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = visH, maxHeight = visH)
                                )
                                layout(constraints.maxWidth, totalH) {
                                    placeable.placeRelative(0, visTop)
                                }
                            }
                        }
                    }
                    .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
                    .wallpaperBlurBackdrop(
                        shape = outerShape,
                        enabled = outerCardHasFrame,
                        ignoreParentBlur = true
                    )
                    .then(
                        when {
                            isResizing -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                                .border(2.dp, palette.primary, outerShape)
                            hideOuterBackground -> Modifier
                                .clip(outerShape)
                            showFrostedFrame -> Modifier.frostedGlassSurface(
                                palette = palette,
                                shape = outerShape,
                                surfaceColor = palette.cardSurfaceSubtle.copy(
                                    alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
                                ),
                                borderWidth = 1.dp,
                                elevatedSheen = false
                            )
                            showWidgetBorder -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                                .border(1.dp, palette.borderSubtle, outerShape)
                            else -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                        }
                    )
                    .then(
                        if (hubGesturesEnabled) {
                            Modifier.pointerInput(hubGesturesEnabled, hubSwipeDragThresholdPx) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startPos = down.position
                                    var triggered = false
                                    var lockedHorizontal = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) break
                                        if (change.isConsumed) break
                                        if (triggered || lockedHorizontal) continue
                                        val dx = change.position.x - startPos.x
                                        val dy = change.position.y - startPos.y
                                        val absX = abs(dx)
                                        val absY = abs(dy)
                                        if (absX > touchSlop && absX >= absY) {
                                            lockedHorizontal = true
                                            continue
                                        }
                                        if (absY >= hubSwipeDragThresholdPx && absY > absX * 1.2f) {
                                            if (dy < 0f) {
                                                val action = latestSwipeUpHome
                                                if (action != null) {
                                                    change.consume()
                                                    triggered = true
                                                    action()
                                                }
                                            } else {
                                                val action = latestSwipeDownHome
                                                if (action != null) {
                                                    change.consume()
                                                    triggered = true
                                                    action()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }
        Column(
            modifier = (if (useDynamicSizing) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
                .drawWithContent {
                    if (!outerCardHasFrame || !isOnScrollableHomePage || isResizing) {
                        drawContent()
                    } else {
                        val totalCardH = size.height + stickyFrameOuterPadPx * 2f
                        if (totalCardH <= stickyFrameVpPx) {
                            drawContent()
                        } else {
                            val scrollPast = latestPageScrollOffsetFromCardTopPx()
                            val visTop = scrollPast.coerceIn(0f, totalCardH)
                            val visBottom = (scrollPast + stickyFrameVpPx).coerceIn(visTop, totalCardH)
                            val clipTop = visTop.coerceIn(0f, size.height)
                            val clipBottom = (visBottom - stickyFrameOuterPadPx * 2f).coerceIn(clipTop, size.height)
                            if (clipBottom > clipTop) {
                                clipRect(top = clipTop, bottom = clipBottom) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                        }
                    }
                }
                .padding(innerPadDp)
                .onSizeChanged { sz ->
                    if (cardInnerHeightPx != sz.height) cardInnerHeightPx = sz.height
                }
        ) {
            val cardContext = LocalContext.current
            val showNotificationsSection = effectiveShowNotifications
            val pinWeatherCalendar = effectivePinWeatherCalendar
            val showHeaderRow = effectiveShowCardHeader
            val autoCollapseNotifications = behavior.autoCollapseWhenEmpty && showHeaderRow
            val isLauncherStarted = LocalIsLauncherStarted.current
            var autoCollapseNotifExpanded by remember(item.id, autoCollapseNotifications) {
                mutableStateOf(false)
            }
            LaunchedEffect(isLauncherStarted, autoCollapseNotifications) {
                if (!isLauncherStarted && autoCollapseNotifications) {
                    autoCollapseNotifExpanded = false
                }
            }
            DisposableEffect(item.id, autoCollapseNotifications) {
                val regKey = "${item.id}:notifications"
                if (autoCollapseNotifications) {
                    NotificationUiRuntimeStore.registerAutoCollapseController(
                        key = regKey,
                        isExpanded = { autoCollapseNotifExpanded },
                        collapse = { autoCollapseNotifExpanded = false }
                    )
                } else {
                    NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
                }
                onDispose {
                    NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
                }
            }
            val notificationsExpanded = if (autoCollapseNotifications) {
                autoCollapseNotifExpanded
            } else {
                NotificationUiRuntimeStore.isCardExpanded(cardContext, item.id)
            }
            val onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit = { notif ->
                if (autoCollapseNotifications) {
                    autoCollapseNotifExpanded = false
                }
                onOpenNotification(notif)
            }
            LaunchedEffect(notifications, item.id) {
                NotificationUiRuntimeStore.pruneInactiveConversations(notifications.mapTo(HashSet()) { it.key })
                NotificationUiRuntimeStore.pruneInactiveAppGroups(item.id, notifications.mapTo(HashSet()) { it.packageName })
            }
            var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }
            val hasTopSections = effectiveShowWeatherCalendar && (showWeather || showCalendar)

            val effectiveExpanded = showNotificationsSection && notificationsExpanded
            LaunchedEffect(
                isLauncherStarted,
                effectiveExpanded,
                hasNotificationAccess,
                groupedSlots
            ) {
                if (isLauncherStarted && effectiveExpanded && hasNotificationAccess) {
                    val visibleExpandedItems = buildList {
                        groupedSlots.forEach { slot ->
                            when (slot) {
                                is NotificationDisplaySlot.Single -> add(slot.item)
                                is NotificationDisplaySlot.AppGroup -> {
                                    if (NotificationUiRuntimeStore.isAppGroupExpanded(item.id, slot.packageName)) {
                                        addAll(slot.items)
                                    }
                                }
                            }
                        }
                    }
                    if (visibleExpandedItems.isNotEmpty()) {
                        NotificationUiRuntimeStore.markNotificationsSeen(visibleExpandedItems)
                    }
                }
            }
            val pinNotificationsAtTop = effectivePinNotifications
            val showPinnedNotificationsBlock = showNotificationsSection &&
                pinNotificationsAtTop &&
                (showHeaderRow || effectiveExpanded)

            val pinnedTopBlockTokens = remember(
                orderedHubSectionTokens,
                hasTopSections,
                pinWeatherCalendar,
                showPinnedNotificationsBlock,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                orderedHubSectionTokens.filter { tok ->
                    when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> hasTopSections && pinWeatherCalendar
                        tok == SmartHubSectionKeys.NOTIFICATIONS -> showPinnedNotificationsBlock
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.pinnedAtTop == true
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.pinnedAtTop == true
                        else -> false
                    }
                }
            }

            val scrollableSectionTokens = remember(
                orderedHubSectionTokens,
                hasTopSections,
                pinWeatherCalendar,
                pinNotificationsAtTop,
                showNotificationsSection,
                showHeaderRow,
                effectiveExpanded,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                orderedHubSectionTokens.filter { tok ->
                    when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> hasTopSections && !pinWeatherCalendar
                        tok == SmartHubSectionKeys.NOTIFICATIONS ->
                            showNotificationsSection && !pinNotificationsAtTop && (showHeaderRow || effectiveExpanded)
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.let { !it.pinnedAtTop } == true
                        else -> false
                    }
                }
            }

            val hasLazyListItems = scrollableSectionTokens.isNotEmpty()
            val notifListState = rememberLazyListState()
            val pinnedNotifListState = rememberLazyListState()
            val notifListScope = rememberCoroutineScope()
            val notifHeaderLazyIndex = remember(
                scrollableSectionTokens,
                visibleQuickContainersById,
                activeHubWidgetsById
            ) {
                var idx = 0
                for (tok in scrollableSectionTokens) {
                    if (tok == SmartHubSectionKeys.NOTIFICATIONS) {
                        return@remember idx
                    }
                    val emitsItem = when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> true
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            visibleQuickContainersById[SmartHubSectionKeys.containerIdFrom(tok)] != null
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            activeHubWidgetsById[SmartHubSectionKeys.widgetIdFrom(tok)] != null
                        else -> false
                    }
                    if (emitsItem) idx++
                }
                -1
            }
            val onToggleNotificationsExpanded: () -> Unit = {
                val expanding = !notificationsExpanded
                if (expanding) {
                    NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications)
                }
                if (autoCollapseNotifications) {
                    autoCollapseNotifExpanded = expanding
                } else {
                    NotificationUiRuntimeStore.setCardExpanded(cardContext, item.id, expanding)
                }
                if (expanding && !pinNotificationsAtTop && notifHeaderLazyIndex >= 0) {
                    notifListScope.launch {
                        withFrameNanos { }
                        withFrameNanos { }
                        notifListState.animateScrollToItem(notifHeaderLazyIndex)
                    }
                }
            }

            val hasAnyScrollableList = hasLazyListItems || (showPinnedNotificationsBlock && effectiveExpanded)
            DisposableEffect(
                item.id,
                hasAnyScrollableList,
                notifListState,
                pinnedNotifListState,
                notifListScope,
                behavior.onRegisterScrollController,
                behavior.onUnregisterScrollController
            ) {
                if (hasAnyScrollableList) {
                    behavior.onRegisterScrollController?.invoke(
                        item.id,
                        {
                            notifListState.firstVisibleItemIndex > 0 ||
                                notifListState.firstVisibleItemScrollOffset > 0 ||
                                pinnedNotifListState.firstVisibleItemIndex > 0 ||
                                pinnedNotifListState.firstVisibleItemScrollOffset > 0
                        },
                        {
                            notifListScope.launch {
                                if (notifListState.firstVisibleItemIndex > 0 || notifListState.firstVisibleItemScrollOffset > 0) {
                                    notifListState.animateScrollToItem(0)
                                }
                                if (pinnedNotifListState.firstVisibleItemIndex > 0 || pinnedNotifListState.firstVisibleItemScrollOffset > 0) {
                                    pinnedNotifListState.animateScrollToItem(0)
                                }
                            }
                        }
                    )
                } else {
                    behavior.onUnregisterScrollController?.invoke(item.id)
                }
                onDispose {
                    behavior.onUnregisterScrollController?.invoke(item.id)
                }
            }

            val pinnedNotifTracker = remember { NotifHubBoundarySwipeTracker() }
            val pinnedNotifBoundarySwipe = rememberNotifHubBoundarySwipeConnection(
                tracker = pinnedNotifTracker,
                enabled = hubGesturesEnabled,
                dragThresholdPx = hubSwipeDragThresholdPx,
                flingThresholdPx = hubSwipeFlingThresholdPx,
                isAtTop = {
                    pinnedNotifListState.firstVisibleItemIndex == 0 &&
                        pinnedNotifListState.firstVisibleItemScrollOffset == 0
                },
                isAtBottom = { !hasLazyListItems && !pinnedNotifListState.canScrollForward },
                onSwipeDown = { latestSwipeDownHome?.invoke() },
                onSwipeUp = { if (!hasLazyListItems) latestSwipeUpHome?.invoke() }
            )
            val otherPinnedHeightsPx = remember(item.id) { mutableStateMapOf<String, Int>() }
            var notifHeaderHeightPx by remember(item.id) { mutableIntStateOf(0) }
            var pinnedBeforeHeightPx by remember(item.id) { mutableIntStateOf(0) }
            var pinnedNotifCardHeightPx by remember(item.id) { mutableIntStateOf(0) }
            var pinnedAfterNotifHeightPx by remember(item.id) { mutableIntStateOf(0) }
            val bottomNaturalHeightPx by remember(notifListState) {
                derivedStateOf {
                    val info = notifListState.layoutInfo
                    if (info.totalItemsCount == 0) {
                        0
                    } else if (info.visibleItemsInfo.isEmpty()) {
                        Int.MAX_VALUE
                    } else if (
                        !notifListState.canScrollForward &&
                        notifListState.firstVisibleItemIndex == 0 &&
                        notifListState.firstVisibleItemScrollOffset == 0
                    ) {
                        val last = info.visibleItemsInfo.last()
                        last.offset + last.size + info.afterContentPadding
                    } else {
                        Int.MAX_VALUE
                    }
                }
            }
            val outerPadDpVal = if (isResizing) 9.dp else outerPaddingDp.coerceIn(
                LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
            ).dp
            val notifContainerPadH = 6.dp
            val notifContainerPadV = 5.dp
            val notifContainerGapDp = maxOf(itemSpacingDp, 4.dp)
            val otherPinnedSumPx = pinnedTopBlockTokens
                .filter { it != SmartHubSectionKeys.NOTIFICATIONS }
                .sumOf { otherPinnedHeightsPx[it] ?: 0 }
            val pinnedSpacingCount = (pinnedTopBlockTokens.size - 1).coerceAtLeast(0) +
                (if (hasLazyListItems) 1 else 0)
            val notifCardExtraChromeDp = if (showPinnedNotificationsBlock) {
                (notifContainerPadV * 2) + (if (showHeaderRow && effectiveExpanded) notifContainerGapDp else 0.dp)
            } else {
                0.dp
            }
            val fixedAboveListsDp = (outerPadDpVal * 2) + (innerPadDp * 2) +
                notifCardExtraChromeDp +
                with(baseDensity) { (otherPinnedSumPx + if (showHeaderRow) notifHeaderHeightPx else 0).toDp() } +
                (containerSpacingDp * pinnedSpacingCount)
            val effectiveViewportDp = minOf(cardMaxHeightDp, resolvedViewportHeightDp)
            val availableInViewportDp = (effectiveViewportDp - fixedAboveListsDp).coerceAtLeast(120.dp)
            val pinnedNotifMaxHeightDp = if (!hasLazyListItems) {
                availableInViewportDp
            } else {
                val defaultBottomReserve = (availableInViewportDp * 0.30f).coerceAtLeast(108.dp)
                val bottomNeededDp = if (bottomNaturalHeightPx == Int.MAX_VALUE) {
                    defaultBottomReserve
                } else {
                    with(baseDensity) { bottomNaturalHeightPx.toDp() } + 4.dp
                }
                val effectiveBottomReserve = minOf(bottomNeededDp, defaultBottomReserve)
                (availableInViewportDp - effectiveBottomReserve).coerceAtLeast(96.dp)
            }

            // Unified Notifications container card styling (matches Quick Containers & Weather/Calendar)
            val notifCardShape = RoundedCornerShape(innerRadius)
            val highlightCollapsedNotifCard = hasNotificationAccess && unseenContainerCount > 0 && !effectiveExpanded
            val notifCardProvidesBlur = LocalParentHasWallpaperBlur.current || LocalWallpaperBlurBackdrop.current != null

            // When Dynamic Smart Hub height is Auto on a vertically scrollable / push-below page,
            // expand the unified Notifications container to its full natural height. While scrolling,
            // Weather/Calendar + the Notifications container's top edge & header stay pinned at top,
            // excess notification rows glide cleanly underneath the header inside the same unified
            // container card, and then the remaining pinned band locks while unpinned sections scroll.
            val isUnconstrainedDynamic = useDynamicSizing && cardMaxHeightDp > resolvedViewportHeightDp
            val useFullExpandPinnedNotif = isUnconstrainedDynamic && showPinnedNotificationsBlock
            val pinnedNotifIdx = pinnedTopBlockTokens.indexOf(SmartHubSectionKeys.NOTIFICATIONS)
            val pinnedBeforeNotifTokens = remember(pinnedTopBlockTokens, pinnedNotifIdx, useFullExpandPinnedNotif) {
                if (useFullExpandPinnedNotif && pinnedNotifIdx >= 0) {
                    pinnedTopBlockTokens.subList(0, pinnedNotifIdx)
                } else {
                    pinnedTopBlockTokens
                }
            }
            val pinnedAfterNotifTokens = remember(pinnedTopBlockTokens, pinnedNotifIdx, useFullExpandPinnedNotif) {
                if (useFullExpandPinnedNotif && pinnedNotifIdx >= 0 && pinnedNotifIdx < pinnedTopBlockTokens.lastIndex) {
                    pinnedTopBlockTokens.subList(pinnedNotifIdx + 1, pinnedTopBlockTokens.size)
                } else {
                    emptyList()
                }
            }

            val viewportPx = with(baseDensity) { resolvedViewportHeightDp.toPx() }
            val notifPadVPx = with(baseDensity) { notifContainerPadV.toPx() }.roundToInt()
            val extraChromePx = with(baseDensity) {
                ((outerPadDpVal * 2) + (innerPadDp * 2) + (containerSpacingDp * 2)).toPx()
            }
            val minStickyBodyPx = with(baseDensity) { 80.dp.toPx() }.roundToInt()
            val minBottomWindowPx = with(baseDensity) { 150.dp.toPx() }
            val bottomScrollReservePx = maxOf(viewportPx * 0.34f, minBottomWindowPx)

            val computePinnedBodyOverflowPx: () -> Int = {
                if (!useFullExpandPinnedNotif || !effectiveExpanded) {
                    0
                } else {
                    val minHeaderBandPx = (if (showHeaderRow) notifHeaderHeightPx else 0) + (notifPadVPx * 2)
                    if (!hasLazyListItems) {
                        (pinnedNotifCardHeightPx - minHeaderBandPx).coerceAtLeast(0)
                    } else {
                        val maxStickyNotifCardPx = (
                            viewportPx -
                                pinnedBeforeHeightPx.toFloat() -
                                pinnedAfterNotifHeightPx.toFloat() -
                                extraChromePx -
                                bottomScrollReservePx
                            ).roundToInt().coerceAtLeast(minHeaderBandPx + minStickyBodyPx)
                        (pinnedNotifCardHeightPx - maxStickyNotifCardPx).coerceAtLeast(0)
                    }
                }
            }

            val computeHeaderStickyOffsetPx: () -> Int = {
                if (!isOnScrollableHomePage || isResizing || pinnedTopBlockTokens.isEmpty()) {
                    0
                } else {
                    val scrolledPast = latestPageScrollOffsetFromCardTopPx()
                    if (scrolledPast <= 0f) {
                        0
                    } else if (useFullExpandPinnedNotif) {
                        val overflowPx = computePinnedBodyOverflowPx()
                        val visiblePinnedHeightPx = pinnedBeforeHeightPx +
                            (pinnedNotifCardHeightPx - overflowPx).coerceAtLeast(0) +
                            pinnedAfterNotifHeightPx
                        val maxTravel = (cardInnerHeightPx - visiblePinnedHeightPx).coerceAtLeast(0)
                        scrolledPast.roundToInt().coerceIn(0, maxTravel)
                    } else {
                        val maxTravel = (cardInnerHeightPx - pinnedBlockHeightPx).coerceAtLeast(0)
                        scrolledPast.roundToInt().coerceIn(0, maxTravel)
                    }
                }
            }

            val computeBodyStickyOffsetPx: () -> Int = {
                if (!useFullExpandPinnedNotif) {
                    computeHeaderStickyOffsetPx()
                } else if (!hasLazyListItems) {
                    0
                } else {
                    (computeHeaderStickyOffsetPx() - computePinnedBodyOverflowPx()).coerceAtLeast(0)
                }
            }

            val computeNotifHeaderRelOffsetPx: () -> Int = {
                if (!useFullExpandPinnedNotif || !effectiveExpanded) {
                    0
                } else {
                    (computeHeaderStickyOffsetPx() - computeBodyStickyOffsetPx())
                        .coerceIn(0, computePinnedBodyOverflowPx())
                }
            }

            @Composable
            fun RenderPinnedNonNotifToken(pinnedTok: String) {
                when {
                    pinnedTok == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { sz ->
                                    if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                        otherPinnedHeightsPx[pinnedTok] = sz.height
                                    }
                                }
                        ) {
                            WeatherCalendarCombinedCard(
                                showWeather = showWeather,
                                weatherState = weatherState,
                                showCalendar = showCalendar,
                                hasCalendarPermission = hasCalendarPermission,
                                upcomingEvents = upcomingEvents,
                                onRefreshWeather = onRefreshWeather,
                                onConfigureWeather = onConfigureWeather,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onOpenWeatherDetails = onOpenWeatherDetails,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onOpenCalendarEvent = onOpenCalendarEvent,
                                onOpenCalendarApp = onOpenCalendarApp,
                                cardCornerRadius = innerRadius,
                                onLongPress = onLongPressCard
                            )
                        }
                    }
                    SmartHubSectionKeys.containerIdFrom(pinnedTok) != null -> {
                        val cid = SmartHubSectionKeys.containerIdFrom(pinnedTok)!!
                        visibleQuickContainersById[cid]?.let { container ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { sz ->
                                        if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                            otherPinnedHeightsPx[pinnedTok] = sz.height
                                        }
                                    }
                            ) {
                                NotificationCardQuickContainerCard(
                                    container = container,
                                    bridge = quickHub,
                                    cardCornerRadius = innerRadius,
                                    cardId = item.id,
                                    onLongPressCard = onLongPressCard,
                                    preResolvedItems = resolvedQuickContainerItems[container.id]
                                )
                            }
                        }
                    }
                    SmartHubSectionKeys.widgetIdFrom(pinnedTok) != null -> {
                        val wid = SmartHubSectionKeys.widgetIdFrom(pinnedTok)!!
                        activeHubWidgetsById[wid]?.let { hubWidget ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { sz ->
                                        if (otherPinnedHeightsPx[pinnedTok] != sz.height) {
                                            otherPinnedHeightsPx[pinnedTok] = sz.height
                                        }
                                    }
                            ) {
                                if (hubWidget.isCanvasGrid) {
                                    SmartHubCanvasCard(
                                        hubWidget = hubWidget,
                                        bridge = quickHub,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        cardCornerRadius = innerRadius,
                                        cardId = item.id,
                                        editingSlotToken = quickHub.editingSmartHubWidgetId,
                                        onSetEditingSlotToken = { tok -> quickHub.onSetEditingSmartHubWidgetId(tok) },
                                        defaultPaddingDp = quickHub.launcherState.settings.widgetPaddingDp,
                                        onLongPressCard = onLongPressCard,
                                        onAddWidgetToContainer = {
                                            quickHub.onAddWidgetToSmartHubContainer(hubWidget.id)
                                        },
                                        onAddIconsToCanvas = {
                                            quickHub.onAddIconsToSmartHubCanvas(hubWidget.id)
                                        },
                                        onMoveOrResizeCanvasWidget = { slotId, newRect ->
                                            quickHub.onMoveOrResizeSmartHubCanvasWidget(hubWidget.id, slotId, newRect)
                                        },
                                        onMoveCanvasIcon = { iconId, targetCol, targetRow ->
                                            quickHub.onMoveSmartHubCanvasIcon(hubWidget.id, iconId, targetCol, targetRow)
                                        },
                                        onDeleteCanvasIcon = { iconId ->
                                            quickHub.onDeleteSmartHubCanvasIcon(hubWidget.id, iconId)
                                        },
                                        onUpdateCanvasGridSize = { cols, rows, cellH ->
                                            quickHub.onUpdateSmartHubCanvasGridSize(hubWidget.id, cols, rows, cellH)
                                        },
                                        onSetDynamicHeight = { dynamic ->
                                            quickHub.onSetSmartHubCanvasDynamicHeight(hubWidget.id, dynamic)
                                        },
                                        onLongPressIcon = { iconId, tile, anchor ->
                                            quickHub.onLongPressCanvasIcon(hubWidget.id, iconId, tile, anchor)
                                        },
                                        onLongPressWidget = { slotId, anchor ->
                                            quickHub.onLongPressCanvasWidget(hubWidget.id, slotId, anchor)
                                        },
                                        onWidgetSettingsClick = { appWidgetId ->
                                            quickHub.onOpenSmartHubWidgetSettings(appWidgetId)
                                        },
                                        onToggleSlotRemovePadding = { slotId ->
                                            quickHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
                                        },
                                        onRebindSlotClick = { slot ->
                                            quickHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
                                        },
                                        onRemoveSlot = { slotId ->
                                            quickHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
                                        }
                                    )
                                } else {
                                    SmartHubAppWidgetCard(
                                        hubWidget = hubWidget,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        cardCornerRadius = innerRadius,
                                        cardId = item.id,
                                        editingSlotToken = quickHub.editingSmartHubWidgetId,
                                        onSetEditingSlotToken = { tok -> quickHub.onSetEditingSmartHubWidgetId(tok) },
                                        defaultPaddingDp = quickHub.launcherState.settings.widgetPaddingDp,
                                        onLongPressCard = onLongPressCard,
                                        onAddWidgetToContainer = {
                                            quickHub.onAddWidgetToSmartHubContainer(hubWidget.id)
                                        },
                                        onResizeSlotDeltaDp = { slotId, delta ->
                                            quickHub.onResizeSmartHubWidgetSlot(hubWidget.id, slotId, delta)
                                        },
                                        onCycleSlotWidth = { slotId, nextSpan ->
                                            quickHub.onCycleSmartHubWidgetSlotWidth(hubWidget.id, slotId, nextSpan)
                                        },
                                        onWidgetSettingsClick = { appWidgetId ->
                                            quickHub.onOpenSmartHubWidgetSettings(appWidgetId)
                                        },
                                        onToggleSlotRemovePadding = { slotId ->
                                            quickHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
                                        },
                                        onRebindSlotClick = { slot ->
                                            quickHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
                                        },
                                        onRemoveSlot = { slotId ->
                                            quickHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unified layout: pinned Smart Hub sections stay sticky at the top of the visible viewport
            // (both when scrolling inside Smart Hub and when scrolling vertically on a scrollable Home page).
            if (pinnedTopBlockTokens.isNotEmpty()) {
                if (useFullExpandPinnedNotif) {
                    // Group 1 (zIndex 6): Pinned sections before Notifications (e.g. Weather & Calendar)
                    if (pinnedBeforeNotifTokens.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(6f)
                                .offset { IntOffset(0, computeHeaderStickyOffsetPx()) }
                                .onSizeChanged { sz ->
                                    if (pinnedBeforeHeightPx != sz.height) pinnedBeforeHeightPx = sz.height
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            pinnedBeforeNotifTokens.forEachIndexed { idx, tok ->
                                if (idx > 0) Spacer(modifier = Modifier.height(containerSpacingDp))
                                RenderPinnedNonNotifToken(tok)
                            }
                        }
                        Spacer(modifier = Modifier.height(containerSpacingDp))
                    } else if (pinnedBeforeHeightPx != 0) {
                        pinnedBeforeHeightPx = 0
                    }

                    // Group 2 (zIndex 5): Unified Notifications container card (single card surface
                    // wrapping header + expanded body / empty state, with sticky top cap on overflow)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(5f)
                            .offset { IntOffset(0, computeBodyStickyOffsetPx()) }
                            .onSizeChanged { sz ->
                                if (pinnedNotifCardHeightPx != sz.height) pinnedNotifCardHeightPx = sz.height
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        // Stationary/shrinking unified container background behind header + body
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .layout { measurable, constraints ->
                                    val totalH = constraints.maxHeight
                                    val relTop = computeNotifHeaderRelOffsetPx().coerceIn(0, totalH)
                                    val visH = (totalH - relTop).coerceAtLeast(0)
                                    if (relTop == 0) {
                                        val placeable = measurable.measure(constraints)
                                        layout(constraints.maxWidth, totalH) {
                                            placeable.placeRelative(0, 0)
                                        }
                                    } else if (visH <= 0) {
                                        layout(constraints.maxWidth, totalH) {}
                                    } else {
                                        val placeable = measurable.measure(
                                            constraints.copy(minHeight = visH, maxHeight = visH)
                                        )
                                        layout(constraints.maxWidth, totalH) {
                                            placeable.placeRelative(0, relTop)
                                        }
                                    }
                                }
                                .unifiedNotifContainerSurface(
                                    palette = hubPalette,
                                    shape = notifCardShape,
                                    highlightUnseen = highlightCollapsedNotifCard
                                )
                        )
                        CompositionLocalProvider(
                            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
                            ) {
                                if (showHeaderRow) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(2f)
                                            .offset { IntOffset(0, computeNotifHeaderRelOffsetPx()) }
                                            .onSizeChanged { sz ->
                                                if (notifHeaderHeightPx != sz.height) {
                                                    notifHeaderHeightPx = sz.height
                                                }
                                            }
                                    ) {
                                        NotificationsSectionHeader(
                                            count = containerNotifications.size,
                                    unseenCount = unseenContainerCount,
                                    onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                                            snoozedCount = behavior.snoozedCount,
                                            clearableCount = clearableCount,
                                            hasAccess = hasNotificationAccess,
                                            expanded = effectiveExpanded,
                                            onToggleExpanded = onToggleNotificationsExpanded,
                                            cardCornerRadius = innerRadius,
                                            badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                                            onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                                            onOpenHistory = behavior.onOpenNotificationHistory,
                                            onOpenRules = behavior.onOpenNotificationRules,
                                            onOpenSettings = behavior.onOpenSettings,
                                            onClearAll = onClearAllClearable,
                                            onLongPress = onLongPressCard,
                                            embeddedInContainer = true
                                        )
                                    }
                                }
                                if (effectiveExpanded) {
                                    if (showHeaderRow) {
                                        Spacer(modifier = Modifier.height(notifContainerGapDp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .drawWithContent {
                                                val clipTop = computeNotifHeaderRelOffsetPx().toFloat()
                                                if (clipTop > 0f) {
                                                    clipRect(top = clipTop) {
                                                        this@drawWithContent.drawContent()
                                                    }
                                                } else {
                                                    drawContent()
                                                }
                                            }
                                    ) {
                                        NotificationSectionColumnContent(
                                            cardId = item.id,
                                            hasNotificationAccess = hasNotificationAccess,
                                            hasTopSections = hasTopSections,
                                            containerNotifications = containerNotifications,
                                            hiddenOngoingCount = hiddenOngoingCount,
                                            groupedSlots = groupedSlots,
                                            truncatedCount = truncatedCount,
                                            behavior = behavior,
                                            quickHub = quickHub,
                                            showCloseButton = showCloseButton,
                                            closeButtonOnLeft = closeButtonOnLeft,
                                            innerRadius = innerRadius,
                                            itemSpacingDp = itemSpacingDp,
                                            onRequestNotificationAccess = onRequestNotificationAccess,
                                            onOpenNotification = onOpenNotificationWithAutoCollapse,
                                            onTriggerAction = onTriggerAction,
                                            onSendDirectReply = onSendDirectReply,
                                            onDismissNotification = onDismissNotification,
                                            onSelectMenuNotification = { menuNotification = it },
                                            onLongPressCard = onLongPressCard,
                                            embeddedInContainer = true,
                                            bodyScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                                { computeNotifHeaderRelOffsetPx().toFloat() }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!hasLazyListItems && hasFloatingSearch && pinnedAfterNotifTokens.isEmpty() && effectiveExpanded) {
                        Spacer(modifier = Modifier.height(floatingBottomPad))
                    }

                    if (pinnedAfterNotifTokens.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(containerSpacingDp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(4f)
                                .offset { IntOffset(0, computeBodyStickyOffsetPx()) }
                                .onSizeChanged { sz ->
                                    if (pinnedAfterNotifHeightPx != sz.height) {
                                        pinnedAfterNotifHeightPx = sz.height
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            pinnedAfterNotifTokens.forEachIndexed { idx, tok ->
                                if (idx > 0) Spacer(modifier = Modifier.height(containerSpacingDp))
                                RenderPinnedNonNotifToken(tok)
                            }
                            if (!hasLazyListItems && hasFloatingSearch) {
                                Spacer(modifier = Modifier.height(floatingBottomPad))
                            }
                        }
                    } else if (pinnedAfterNotifHeightPx != 0) {
                        pinnedAfterNotifHeightPx = 0
                    }
                } else {
                    val pinnedColumnModifier = if (!hasLazyListItems && !useDynamicSizing) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(
                        modifier = pinnedColumnModifier
                            .zIndex(4f)
                            .offset { IntOffset(0, computeHeaderStickyOffsetPx()) }
                            .onSizeChanged { sz ->
                                if (pinnedBlockHeightPx != sz.height) pinnedBlockHeightPx = sz.height
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        pinnedTopBlockTokens.forEachIndexed { pinnedIdx, pinnedTok ->
                            if (pinnedIdx > 0) {
                                Spacer(modifier = Modifier.height(containerSpacingDp))
                            }
                            if (pinnedTok == SmartHubSectionKeys.NOTIFICATIONS) {
                                val unifiedPinnedNotifCardMod = if (!hasLazyListItems && !useDynamicSizing && effectiveExpanded) {
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = true)
                                } else {
                                    Modifier.fillMaxWidth()
                                }
                                Column(
                                    modifier = unifiedPinnedNotifCardMod
                                        .unifiedNotifContainerSurface(
                                            palette = hubPalette,
                                            shape = notifCardShape,
                                            highlightUnseen = highlightCollapsedNotifCard
                                        )
                                        .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
                                ) {
                                    CompositionLocalProvider(
                                        LocalParentHasWallpaperBlur provides notifCardProvidesBlur
                                    ) {
                                        if (showHeaderRow) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onSizeChanged { sz ->
                                                        if (notifHeaderHeightPx != sz.height) {
                                                            notifHeaderHeightPx = sz.height
                                                        }
                                                    }
                                            ) {
                                                NotificationsSectionHeader(
                                                    count = containerNotifications.size,
                                                    unseenCount = unseenContainerCount,
                                                    onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                                                    snoozedCount = behavior.snoozedCount,
                                                    clearableCount = clearableCount,
                                                    hasAccess = hasNotificationAccess,
                                                    expanded = effectiveExpanded,
                                                    onToggleExpanded = onToggleNotificationsExpanded,
                                                    cardCornerRadius = innerRadius,
                                                    badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                                                    onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                                                    onOpenHistory = behavior.onOpenNotificationHistory,
                                                    onOpenRules = behavior.onOpenNotificationRules,
                                                    onOpenSettings = behavior.onOpenSettings,
                                                    onClearAll = onClearAllClearable,
                                                    onLongPress = onLongPressCard,
                                                    embeddedInContainer = true
                                                )
                                            }
                                        }
                                        if (effectiveExpanded) {
                                            if (showHeaderRow) {
                                                Spacer(modifier = Modifier.height(notifContainerGapDp))
                                            }
                                            val pinnedNotifModifier = if (!hasLazyListItems && !useDynamicSizing) {
                                                Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f, fill = true)
                                            } else {
                                                Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = pinnedNotifMaxHeightDp)
                                            }
                                            LazyColumn(
                                                state = pinnedNotifListState,
                                                userScrollEnabled = !isResizing,
                                                modifier = pinnedNotifModifier
                                                    .pointerInput(pinnedNotifListState, hubGesturesEnabled, hasLazyListItems) {
                                                        awaitEachGesture {
                                                            awaitFirstDown(
                                                                requireUnconsumed = false,
                                                                pass = PointerEventPass.Initial
                                                            )
                                                            pinnedNotifTracker.onTouchDown(
                                                                isRestingAtTop = pinnedNotifListState.firstVisibleItemIndex == 0 &&
                                                                    pinnedNotifListState.firstVisibleItemScrollOffset == 0 &&
                                                                    !pinnedNotifListState.isScrollInProgress,
                                                                isRestingAtBottom = !hasLazyListItems &&
                                                                    !pinnedNotifListState.canScrollForward &&
                                                                    !pinnedNotifListState.isScrollInProgress
                                                            )
                                                        }
                                                    }
                                                    .nestedScroll(pinnedNotifBoundarySwipe),
                                                verticalArrangement = Arrangement.spacedBy(itemSpacingDp),
                                                contentPadding = PaddingValues(bottom = if (!hasLazyListItems) floatingBottomPad else 0.dp)
                                            ) {
                                                notificationSectionItems(
                                                    cardId = item.id,
                                                    hasNotificationAccess = hasNotificationAccess,
                                                    hasTopSections = hasTopSections,
                                                    containerNotifications = containerNotifications,
                                                    hiddenOngoingCount = hiddenOngoingCount,
                                                    groupedSlots = groupedSlots,
                                                    truncatedCount = truncatedCount,
                                                    behavior = behavior,
                                                    quickHub = quickHub,
                                                    showCloseButton = showCloseButton,
                                                    closeButtonOnLeft = closeButtonOnLeft,
                                                    innerRadius = innerRadius,
                                                    itemSpacingDp = itemSpacingDp,
                                                    onRequestNotificationAccess = onRequestNotificationAccess,
                                                    onOpenNotification = onOpenNotificationWithAutoCollapse,
                                                    onTriggerAction = onTriggerAction,
                                                    onSendDirectReply = onSendDirectReply,
                                                    onDismissNotification = onDismissNotification,
                                                    onSelectMenuNotification = { menuNotification = it },
                                                    onLongPressCard = onLongPressCard,
                                                    embeddedInContainer = true,
                                                    groupScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                                        { slotKey ->
                                                            lazyItemScrolledPastPx(pinnedNotifListState, slotKey)
                                                        }
                                                    } else {
                                                        null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                RenderPinnedNonNotifToken(pinnedTok)
                            }
                        }
                    }
                }
                if (hasLazyListItems) {
                    Spacer(modifier = Modifier.height(containerSpacingDp))
                }
            }

            if (hasLazyListItems) {
                val listModifier = if (useDynamicSizing) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                }
                val notifListTracker = remember { NotifHubBoundarySwipeTracker() }
                val notifListBoundarySwipe = rememberNotifHubBoundarySwipeConnection(
                    tracker = notifListTracker,
                    enabled = hubGesturesEnabled,
                    dragThresholdPx = hubSwipeDragThresholdPx,
                    flingThresholdPx = hubSwipeFlingThresholdPx,
                    isAtTop = {
                        notifListState.firstVisibleItemIndex == 0 &&
                            notifListState.firstVisibleItemScrollOffset == 0
                    },
                    isAtBottom = { !notifListState.canScrollForward },
                    onSwipeDown = { latestSwipeDownHome?.invoke() },
                    onSwipeUp = { latestSwipeUpHome?.invoke() }
                )

                val pageStickyIntoNotifListPx: () -> Float = {
                    if (!isOnScrollableHomePage || isResizing) {
                        0f
                    } else if (pinnedTopBlockTokens.isNotEmpty()) {
                        computeBodyStickyOffsetPx().toFloat()
                    } else {
                        latestPageScrollOffsetFromCardTopPx().coerceAtLeast(0f)
                    }
                }

                LazyColumn(
                    state = notifListState,
                    userScrollEnabled = !isResizing,
                    modifier = listModifier
                        .drawWithContent {
                            val clipTop = computeBodyStickyOffsetPx().toFloat()
                            if (clipTop > 0f) {
                                clipRect(top = clipTop) {
                                    this@drawWithContent.drawContent()
                                }
                            } else {
                                drawContent()
                            }
                        }
                        .pointerInput(notifListState, hubGesturesEnabled) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                notifListTracker.onTouchDown(
                                    isRestingAtTop = notifListState.firstVisibleItemIndex == 0 &&
                                        notifListState.firstVisibleItemScrollOffset == 0 &&
                                        !notifListState.isScrollInProgress,
                                    isRestingAtBottom = !notifListState.canScrollForward &&
                                        !notifListState.isScrollInProgress
                                )
                            }
                        }
                        .nestedScroll(notifListBoundarySwipe),
                    verticalArrangement = Arrangement.spacedBy(containerSpacingDp),
                    contentPadding = PaddingValues(bottom = floatingBottomPad)
                ) {
                    scrollableSectionTokens.forEach { token ->
                        when {
                            token == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                                item(key = "weather_calendar_combined") {
                                    WeatherCalendarCombinedCard(
                                        showWeather = showWeather,
                                        weatherState = weatherState,
                                        showCalendar = showCalendar,
                                        hasCalendarPermission = hasCalendarPermission,
                                        upcomingEvents = upcomingEvents,
                                        onRefreshWeather = onRefreshWeather,
                                        onConfigureWeather = onConfigureWeather,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onOpenWeatherDetails = onOpenWeatherDetails,
                                        onRequestCalendarPermission = onRequestCalendarPermission,
                                        onOpenCalendarEvent = onOpenCalendarEvent,
                                        onOpenCalendarApp = onOpenCalendarApp,
                                        cardCornerRadius = innerRadius,
                                        onLongPress = onLongPressCard
                                    )
                                }
                            }

                            token == SmartHubSectionKeys.NOTIFICATIONS -> {
                                item(key = "notifications_container_card") {
                                    val activeNotifPalette = LocalLauncherPalette.current
                                    val notifSurfaceMod = Modifier.unifiedNotifContainerSurface(
                                        palette = activeNotifPalette,
                                        shape = notifCardShape,
                                        highlightUnseen = highlightCollapsedNotifCard
                                    )
                                    val notifScrollPastPx: () -> Float = {
                                        lazyItemScrolledPastPx(
                                            listState = notifListState,
                                            itemKey = "notifications_container_card",
                                            extraTopInsetPx = pageStickyIntoNotifListPx
                                        )
                                    }
                                    val renderNotifHeader: @Composable () -> Unit = {
                                        CompositionLocalProvider(
                                            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
                                        ) {
                                                NotificationsSectionHeader(
                                                    count = containerNotifications.size,
                                                    unseenCount = unseenContainerCount,
                                                    onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                                                    snoozedCount = behavior.snoozedCount,
                                                    clearableCount = clearableCount,
                                                    hasAccess = hasNotificationAccess,
                                                    expanded = effectiveExpanded,
                                                    onToggleExpanded = onToggleNotificationsExpanded,
                                                    cardCornerRadius = innerRadius,
                                                    badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                                                    onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                                                    onOpenHistory = behavior.onOpenNotificationHistory,
                                                    onOpenRules = behavior.onOpenNotificationRules,
                                                    onOpenSettings = behavior.onOpenSettings,
                                                    onClearAll = onClearAllClearable,
                                                    onLongPress = onLongPressCard,
                                                    embeddedInContainer = true
                                                )
                                        }
                                    }
                                    val renderNotifBody: @Composable ((() -> Float)?) -> Unit = { bodyScroll ->
                                        CompositionLocalProvider(
                                            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
                                        ) {
                                            NotificationSectionColumnContent(
                                                cardId = item.id,
                                                hasNotificationAccess = hasNotificationAccess,
                                                hasTopSections = hasTopSections,
                                                containerNotifications = containerNotifications,
                                                hiddenOngoingCount = hiddenOngoingCount,
                                                groupedSlots = groupedSlots,
                                                truncatedCount = truncatedCount,
                                                behavior = behavior,
                                                quickHub = quickHub,
                                                showCloseButton = showCloseButton,
                                                closeButtonOnLeft = closeButtonOnLeft,
                                                innerRadius = innerRadius,
                                                itemSpacingDp = itemSpacingDp,
                                                onRequestNotificationAccess = onRequestNotificationAccess,
                                                onOpenNotification = onOpenNotificationWithAutoCollapse,
                                                onTriggerAction = onTriggerAction,
                                                onSendDirectReply = onSendDirectReply,
                                                onDismissNotification = onDismissNotification,
                                                onSelectMenuNotification = { menuNotification = it },
                                                onLongPressCard = onLongPressCard,
                                                embeddedInContainer = true,
                                                bodyScrollPastTopPx = bodyScroll
                                            )
                                        }
                                    }
                                    if (behavior.stickyContainerHeaders && showHeaderRow && effectiveExpanded) {
                                        StickyHeaderCard(
                                            stickyEnabled = true,
                                            scrollPastTopPx = notifScrollPastPx,
                                            cornerRadius = innerRadius,
                                            surfaceModifier = notifSurfaceMod,
                                            horizontalPadding = notifContainerPadH,
                                            verticalPadding = notifContainerPadV,
                                            headerGap = notifContainerGapDp,
                                            topBorderColor = if (highlightCollapsedNotifCard) Color(0xFF16A34A).copy(alpha = 0.75f) else activeNotifPalette.borderSubtle,
                                            topBorderWidth = if (highlightCollapsedNotifCard) 1.25.dp else 0.75.dp,
                                            header = renderNotifHeader,
                                            body = { bodyScroll -> renderNotifBody(bodyScroll) }
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(notifSurfaceMod)
                                                .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
                                        ) {
                                            if (showHeaderRow) {
                                                renderNotifHeader()
                                            }
                                            if (effectiveExpanded) {
                                                if (showHeaderRow) {
                                                    Spacer(modifier = Modifier.height(notifContainerGapDp))
                                                }
                                                renderNotifBody(
                                                    if (behavior.stickyContainerHeaders) {
                                                        { (notifScrollPastPx() - notifPadVPx.toFloat()).coerceAtLeast(0f) }
                                                    } else {
                                                        null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            SmartHubSectionKeys.containerIdFrom(token) != null -> {
                                val cid = SmartHubSectionKeys.containerIdFrom(token)!!
                                val container = visibleQuickContainersById[cid]
                                if (container != null) {
                                    val quickKey = "quick_container_${container.id}"
                                    item(key = quickKey) {
                                        NotificationCardQuickContainerCard(
                                            container = container,
                                            bridge = quickHub,
                                            cardCornerRadius = innerRadius,
                                            cardId = item.id,
                                            onLongPressCard = onLongPressCard,
                                            preResolvedItems = resolvedQuickContainerItems[container.id],
                                            stickyScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                                                {
                                                    lazyItemScrolledPastPx(
                                                        listState = notifListState,
                                                        itemKey = quickKey,
                                                        extraTopInsetPx = pageStickyIntoNotifListPx
                                                    )
                                                }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            }

                            SmartHubSectionKeys.widgetIdFrom(token) != null -> {
                                val wid = SmartHubSectionKeys.widgetIdFrom(token)!!
                                val hubWidget = activeHubWidgetsById[wid]
                                if (hubWidget != null) {
                                    val widgetKey = "hub_widget_${hubWidget.id}"
                                    item(key = widgetKey) {
                                        val widgetStickyScroll: (() -> Float)? = if (behavior.stickyContainerHeaders) {
                                            {
                                                lazyItemScrolledPastPx(
                                                    listState = notifListState,
                                                    itemKey = widgetKey,
                                                    extraTopInsetPx = pageStickyIntoNotifListPx
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                        if (hubWidget.isCanvasGrid) {
                                            SmartHubCanvasCard(
                                                hubWidget = hubWidget,
                                                bridge = quickHub,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                cardCornerRadius = innerRadius,
                                                cardId = item.id,
                                                editingSlotToken = quickHub.editingSmartHubWidgetId,
                                                onSetEditingSlotToken = { tok -> quickHub.onSetEditingSmartHubWidgetId(tok) },
                                                defaultPaddingDp = quickHub.launcherState.settings.widgetPaddingDp,
                                                onLongPressCard = onLongPressCard,
                                                onAddWidgetToContainer = {
                                                    quickHub.onAddWidgetToSmartHubContainer(hubWidget.id)
                                                },
                                                onAddIconsToCanvas = {
                                                    quickHub.onAddIconsToSmartHubCanvas(hubWidget.id)
                                                },
                                                onMoveOrResizeCanvasWidget = { slotId, newRect ->
                                                    quickHub.onMoveOrResizeSmartHubCanvasWidget(hubWidget.id, slotId, newRect)
                                                },
                                                onMoveCanvasIcon = { iconId, targetCol, targetRow ->
                                                    quickHub.onMoveSmartHubCanvasIcon(hubWidget.id, iconId, targetCol, targetRow)
                                                },
                                                onDeleteCanvasIcon = { iconId ->
                                                    quickHub.onDeleteSmartHubCanvasIcon(hubWidget.id, iconId)
                                                },
                                                onUpdateCanvasGridSize = { cols, rows, cellH ->
                                                    quickHub.onUpdateSmartHubCanvasGridSize(hubWidget.id, cols, rows, cellH)
                                                },
                                                onSetDynamicHeight = { dynamic ->
                                                    quickHub.onSetSmartHubCanvasDynamicHeight(hubWidget.id, dynamic)
                                                },
                                                onLongPressIcon = { iconId, tile, anchor ->
                                                    quickHub.onLongPressCanvasIcon(hubWidget.id, iconId, tile, anchor)
                                                },
                                                onLongPressWidget = { slotId, anchor ->
                                                    quickHub.onLongPressCanvasWidget(hubWidget.id, slotId, anchor)
                                                },
                                                onWidgetSettingsClick = { appWidgetId ->
                                                    quickHub.onOpenSmartHubWidgetSettings(appWidgetId)
                                                },
                                                onToggleSlotRemovePadding = { slotId ->
                                                    quickHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
                                                },
                                                onRebindSlotClick = { slot ->
                                                    quickHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
                                                },
                                                onRemoveSlot = { slotId ->
                                                    quickHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
                                                },
                                                stickyScrollPastTopPx = widgetStickyScroll
                                            )
                                        } else {
                                            SmartHubAppWidgetCard(
                                                hubWidget = hubWidget,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                cardCornerRadius = innerRadius,
                                                cardId = item.id,
                                                editingSlotToken = quickHub.editingSmartHubWidgetId,
                                                onSetEditingSlotToken = { tok -> quickHub.onSetEditingSmartHubWidgetId(tok) },
                                                defaultPaddingDp = quickHub.launcherState.settings.widgetPaddingDp,
                                                onLongPressCard = onLongPressCard,
                                                onAddWidgetToContainer = {
                                                    quickHub.onAddWidgetToSmartHubContainer(hubWidget.id)
                                                },
                                                onResizeSlotDeltaDp = { slotId, delta ->
                                                    quickHub.onResizeSmartHubWidgetSlot(hubWidget.id, slotId, delta)
                                                },
                                                onCycleSlotWidth = { slotId, nextSpan ->
                                                    quickHub.onCycleSmartHubWidgetSlotWidth(hubWidget.id, slotId, nextSpan)
                                                },
                                                onWidgetSettingsClick = { appWidgetId ->
                                                    quickHub.onOpenSmartHubWidgetSettings(appWidgetId)
                                                },
                                                onToggleSlotRemovePadding = { slotId ->
                                                    quickHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
                                                },
                                                onRebindSlotClick = { slot ->
                                                    quickHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
                                                },
                                                onRemoveSlot = { slotId ->
                                                    quickHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
                                                },
                                                stickyScrollPastTopPx = widgetStickyScroll
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!showNotificationsSection && !hasTopSections && visibleQuickContainersById.isEmpty() && activeHubWidgetsById.isEmpty()) {
                val emptyHubShape = RoundedCornerShape(innerRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wallpaperBlurBackdrop(shape = emptyHubShape, enabled = hideOuterBackground)
                        .then(
                            when {
                                hideOuterBackground && hubPalette.isTransparentTheme -> Modifier.frostedGlassSurface(
                                    palette = hubPalette,
                                    shape = emptyHubShape,
                                    surfaceColor = hubPalette.cardSurfaceSubtle,
                                    borderWidth = 0.75.dp,
                                    elevatedSheen = false
                                )
                                hideOuterBackground -> Modifier
                                    .clip(emptyHubShape)
                                    .background(hubPalette.cardSurfaceSubtle)
                                    .border(0.75.dp, hubPalette.borderSubtle, emptyHubShape)
                                else -> Modifier
                            }
                        )
                        .combinedClickable(onClick = {}, onLongClick = onLongPressCard)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .padding(bottom = if (hasFloatingSearch) 40.dp else 0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Add Weather, Calendar, Notifications, Containers or Widgets in Smart Hub settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            } else if (hasFloatingSearch && !(showPinnedNotificationsBlock && effectiveExpanded)) {
                Spacer(modifier = Modifier.height(50.dp))
            }

            menuNotification?.let { selected ->
                val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
                CompositionLocalProvider(LocalLauncherPalette provides palette) {
                    NotificationItemOptionsDialog(
                        notification = liveSelected,
                        onDismiss = { menuNotification = null },
                        onOpenNotification = {
                            menuNotification = null
                            onOpenNotificationWithAutoCollapse(liveSelected)
                        },
                        onDismissNotification = {
                            menuNotification = null
                            onDismissNotification(liveSelected.key)
                        },
                        onCreateRule = {
                            menuNotification = null
                            onCreateRuleFromNotification(liveSelected)
                        },
                        onResizeWidget = {
                            menuNotification = null
                            onLongPressCard()
                        }
                    )
                }
            }
        }

        }

        if (hasFloatingSearch && showFloatingSearchInsideCard) {
            val searchAlign = when (effectiveSearchPosition) {
                NotificationCardSearchPosition.BOTTOM_LEFT -> Alignment.BottomStart
                NotificationCardSearchPosition.BOTTOM_CENTER -> Alignment.BottomCenter
                NotificationCardSearchPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                NotificationCardSearchPosition.OFF -> Alignment.BottomEnd
            }
            NotificationCardFloatingSearchCluster(
                bridge = quickHub,
                position = effectiveSearchPosition,
                onWidgetOptionsClick = onLongPressCard,
                modifier = Modifier
                    .align(searchAlign)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }

        // Pure Option 2 resize overlay: drag anywhere inside to move, drag 8 border handles to resize, tap ✓ or outside to finish
        if (isResizing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .onGloballyPositioned { coords ->
                        barPosHolder.coords = coords
                        barPosHolder.rootPos = coords.positionInRoot()
                    }
                    .pointerInput(item.id) {
                        var lastRootPos = Offset.Zero
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                val cur = latestItem
                                val startRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (barPosHolder.rootPos + localOffset)
                                lastRootPos = startRoot
                                latestStartDrag(
                                    DragPayload.HomeNotificationCard(
                                        itemId = cur.id,
                                        colSpan = cur.colSpan,
                                        rowSpan = cur.rowSpan,
                                        sourcePageIndex = latestPage
                                    ),
                                    startRoot
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                latestDragDelta(rootDelta)
                            },
                            onDragEnd = { latestEndDrag() },
                            onDragCancel = { latestCancelDrag() }
                        )
                    }
            )
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
            WidgetResizeFloatingDoneChip(
                spanLabel = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                onFinish = onFinishResize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationsSectionHeader(
    count: Int,
    unseenCount: Int = 0,
    onMarkAllSeen: (() -> Unit)? = null,
    snoozedCount: Int = 0,
    clearableCount: Int,
    hasAccess: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    cardCornerRadius: Dp = 12.dp,
    badgeCornerRadius: Dp = 10.dp,
    onOpenSnoozedQueue: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    onOpenRules: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onClearAll: () -> Unit,
    onLongPress: () -> Unit,
    embeddedInContainer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    var pendingClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(pendingClearConfirm, expanded, clearableCount) {
        if (!expanded || clearableCount == 0) {
            pendingClearConfirm = false
        } else if (pendingClearConfirm) {
            delay(3_000L)
            pendingClearConfirm = false
        }
    }

    val headerTextColor = palette.textPrimary
    val headerMutedColor = palette.textMuted
    val headerTitleStyle = MaterialTheme.typography.labelMedium
    val hasUnseen = hasAccess && unseenCount > 0
    val highlightCollapsedUnseen = hasUnseen && !expanded
    val drawHeaderCardSurface = !embeddedInContainer
    val highlightHeaderBorder = !embeddedInContainer && highlightCollapsedUnseen
    val headerCardShape = RoundedCornerShape(cardCornerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = headerCardShape, enabled = drawHeaderCardSurface)
            .then(
                when {
                    drawHeaderCardSurface && palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = headerCardShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = if (highlightHeaderBorder) 1.25.dp else 0.75.dp,
                        elevatedSheen = false
                    ).then(
                        if (highlightHeaderBorder) {
                            Modifier.border(1.25.dp, Color(0xFF16A34A).copy(alpha = 0.75f), headerCardShape)
                        } else {
                            Modifier
                        }
                    )
                    drawHeaderCardSurface -> Modifier
                        .clip(headerCardShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(
                            width = if (highlightHeaderBorder) 1.25.dp else 0.75.dp,
                            color = if (highlightHeaderBorder) Color(0xFF16A34A).copy(alpha = 0.75f) else palette.borderSubtle,
                            shape = headerCardShape
                        )
                    else -> Modifier.clip(headerCardShape)
                }
            )
            .combinedClickable(
                onClick = {
                    pendingClearConfirm = false
                    onToggleExpanded()
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = if (drawHeaderCardSurface) 10.dp else 4.dp, vertical = if (drawHeaderCardSurface) 6.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_notifications),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasAccess && count > 0) {
                    "${stringResource(R.string.notifications_title)} ($count)"
                } else {
                    stringResource(R.string.notifications_title)
                },
                style = headerTitleStyle,
                color = headerTextColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (hasUnseen && !expanded) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF16A34A).copy(alpha = if (palette.isDark) 0.28f else 0.16f))
                        .then(
                            if (onMarkAllSeen != null) {
                                Modifier.clickable(onClick = onMarkAllSeen)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "+$unseenCount new",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (palette.isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (snoozedCount > 0 && onOpenSnoozedQueue != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer.copy(alpha = 0.85f))
                        .clickable(onClick = onOpenSnoozedQueue)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_snooze),
                        contentDescription = "Snoozed notifications",
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "$snoozedCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (onOpenHistory != null) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_history),
                        contentDescription = "Notification history",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            if (onOpenRules != null) {
                IconButton(
                    onClick = onOpenRules,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_filter_list),
                        contentDescription = "Notification filters & rules",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            if (onOpenSettings != null) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Notification settings",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (hasAccess && expanded && clearableCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(badgeCornerRadius))
                        .background(if (pendingClearConfirm) palette.dangerContainer else Color.Transparent)
                        .clickable {
                            if (pendingClearConfirm) {
                                pendingClearConfirm = false
                                onClearAll()
                            } else {
                                pendingClearConfirm = true
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pendingClearConfirm) "Confirm?" else "Clear all",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (pendingClearConfirm) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (pendingClearConfirm) Color.White else palette.primary
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse notifications" else "Expand notifications",
                tint = headerMutedColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationAccessPromptRow(
    compact: Boolean,
    cardCornerRadius: Dp = 12.dp,
    onRequestAccess: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val promptShape = RoundedCornerShape(cardCornerRadius)
    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(promptShape)
                .background(palette.cardSurfaceElevated)
                .border(0.75.dp, palette.borderSubtle, promptShape)
                .combinedClickable(onClick = onRequestAccess, onLongClick = onLongPress)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Enable Notification Access for live notifications",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onRequestAccess,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text("Enable", style = MaterialTheme.typography.labelSmall, color = palette.primary)
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .combinedClickable(onClick = onRequestAccess, onLongClick = onLongPress),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    text = "Grant Notification Access to show live notifications here",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRequestAccess,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Enable Access", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmptyNotificationsRow(
    hiddenOngoingCount: Int,
    onLongPress: () -> Unit,
    cardCornerRadius: Dp = 10.dp,
    embeddedInContainer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val emptyCardShape = RoundedCornerShape(cardCornerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = emptyCardShape, enabled = !embeddedInContainer)
            .then(
                when {
                    embeddedInContainer -> Modifier
                    palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = emptyCardShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                    else -> Modifier
                        .clip(emptyCardShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, emptyCardShape)
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (hiddenOngoingCount > 0) {
                    "No clearable notifications ($hiddenOngoingCount ongoing hidden)"
                } else {
                    "No active notifications"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

internal fun resolveNotificationBorderColor(
    accentColorArgb: Int?,
    isDarkTheme: Boolean,
    isMedia: Boolean,
    fallbackColor: Color
): Color {
    if (accentColorArgb == null) return fallbackColor
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(accentColorArgb, hsv)
    if (isDarkTheme) {
        // Lift very dark brand colors slightly so they stay legible on dark cards
        if (hsv[2] < 0.56f) hsv[2] = 0.56f
        if (hsv[1] > 0.08f && hsv[1] < 0.35f) hsv[1] = 0.35f
    } else {
        // Deepen overly bright colors slightly so they stay crisp on light cards
        if (hsv[2] > 0.72f) hsv[2] = 0.72f
    }
    val adjustedArgb = AndroidColor.HSVToColor(hsv)
    val alpha = if (isMedia) 0.82f else 0.72f
    return Color(adjustedArgb).copy(alpha = alpha)
}

private class NotificationBarOffsetHolder {
    var coords: LayoutCoordinates? = null
    var rootPos: Offset = Offset.Zero
}

/**
 * Preserves the exact framed surface opacity and tonal blend on standalone Smart Hub sub-cards
 * when the outer Smart Hub background frame is hidden, preventing translucent cards from washing
 * out against the wallpaper.
 */
internal fun resolveSmartHubContentPalette(
    palette: LauncherPalette,
    hideOuterBackground: Boolean,
    showWidgetBorders: Boolean
): LauncherPalette {
    if (!hideOuterBackground) return palette
    val outerLayer: Color? = when {
        palette.isTransparentTheme && showWidgetBorders -> palette.cardSurfaceSubtle.copy(
            alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
        )
        !palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f -> palette.cardSurface
        else -> null
    }
    if (outerLayer == null || outerLayer.alpha <= 0.001f) return palette
    return palette.copy(
        cardSurfaceSubtle = palette.cardSurfaceSubtle.compositeOver(outerLayer),
        cardSurfaceElevated = palette.cardSurfaceElevated.compositeOver(outerLayer)
    )
}

@Composable
private fun Modifier.unifiedNotifContainerSurface(
    palette: LauncherPalette,
    shape: Shape,
    highlightUnseen: Boolean
): Modifier = this
    .wallpaperBlurBackdrop(shape = shape)
    .then(
        if (palette.isTransparentTheme) {
            Modifier.frostedGlassSurface(
                palette = palette,
                shape = shape,
                surfaceColor = palette.cardSurfaceSubtle,
                borderWidth = if (highlightUnseen) 1.25.dp else 0.75.dp,
                elevatedSheen = false
            ).then(
                if (highlightUnseen) {
                    Modifier.border(1.25.dp, Color(0xFF16A34A).copy(alpha = 0.75f), shape)
                } else {
                    Modifier
                }
            )
        } else {
            Modifier
                .clip(shape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (highlightUnseen) 1.25.dp else 0.75.dp,
                    color = if (highlightUnseen) Color(0xFF16A34A).copy(alpha = 0.75f) else palette.borderSubtle,
                    shape = shape
                )
        }
    )

@Composable
private fun NotificationSectionColumnContent(
    cardId: String,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: NotificationCardBehaviorConfig,
    quickHub: NotificationCardQuickHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    embeddedInContainer: Boolean = false,
    bodyScrollPastTopPx: (() -> Float)? = null
) {
    val columnCoordsHolder = remember { StickyCoordsHolder() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { columnCoordsHolder.coords = it },
        verticalArrangement = Arrangement.spacedBy(itemSpacingDp)
    ) {
        when {
            !hasNotificationAccess -> {
                NotificationAccessPromptRow(
                    compact = hasTopSections,
                    cardCornerRadius = innerRadius,
                    onRequestAccess = onRequestNotificationAccess,
                    onLongPress = onLongPressCard
                )
            }
            containerNotifications.isEmpty() -> {
                EmptyNotificationsRow(
                    hiddenOngoingCount = hiddenOngoingCount,
                    cardCornerRadius = innerRadius,
                    embeddedInContainer = embeddedInContainer,
                    onLongPress = onLongPressCard
                )
            }
            else -> {
                groupedSlots.forEach { slot ->
                    androidx.compose.runtime.key(slot.slotKey) {
                        when (slot) {
                            is NotificationDisplaySlot.Single -> {
                                val notif = slot.item
                                SwipeableNotificationRow(
                                    notification = notif,
                                    swipeLeftAction = behavior.swipeLeftAction,
                                    swipeRightAction = behavior.swipeRightAction,
                                    defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                                    showCloseButton = showCloseButton,
                                    closeButtonOnLeft = closeButtonOnLeft,
                                    cardCornerRadius = innerRadius,
                                    onOpen = {
                                        NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                                        onOpenNotification(notif)
                                    },
                                    onTriggerAction = { action -> onTriggerAction(notif, action) },
                                    onSendDirectReply = { action, replyText, fromChoice ->
                                        onSendDirectReply(notif, action, replyText, fromChoice)
                                    },
                                    onDismiss = { onDismissNotification(notif.key) },
                                    onSnooze = { mins -> behavior.onSnoozeNotification(notif.key, mins) },
                                    onLongPress = { onSelectMenuNotification(notif) }
                                )
                            }
                            is NotificationDisplaySlot.AppGroup -> {
                                val groupExpanded = NotificationUiRuntimeStore.isAppGroupExpanded(cardId, slot.packageName)
                                val groupCoordsHolder = remember(slot.slotKey) { StickyCoordsHolder() }
                                GroupedAppNotificationCard(
                                    packageName = slot.packageName,
                                    appName = slot.appName,
                                    items = slot.items,
                                    appIcon = quickHub.appIconByPackage[slot.packageName],
                                    expanded = groupExpanded,
                                    onToggleExpanded = {
                                        val nextExpanded = !groupExpanded
                                        if (nextExpanded) {
                                            NotificationUiRuntimeStore.markNotificationsSeen(slot.items)
                                        }
                                        NotificationUiRuntimeStore.setAppGroupExpanded(cardId, slot.packageName, nextExpanded)
                                    },
                                    behavior = behavior,
                                    showCloseButton = showCloseButton,
                                    closeButtonOnLeft = closeButtonOnLeft,
                                    cardCornerRadius = innerRadius,
                                    itemSpacingDp = itemSpacingDp,
                                    onOpenNotification = onOpenNotification,
                                    onTriggerAction = onTriggerAction,
                                    onSendDirectReply = onSendDirectReply,
                                    onDismissNotification = onDismissNotification,
                                    onLongPressNotification = { onSelectMenuNotification(it) },
                                    onLongPressGroup = onLongPressCard,
                                    stickyScrollPastTopPx = bodyScrollPastTopPx?.let { parentScroll ->
                                        {
                                            childScrolledPastInParentPx(
                                                parentCoordsHolder = columnCoordsHolder,
                                                childCoordsHolder = groupCoordsHolder,
                                                parentScrollPastTopPx = parentScroll
                                            )
                                        }
                                    },
                                    modifier = Modifier.onGloballyPositioned { groupCoordsHolder.coords = it }
                                )
                            }
                        }
                    }
                }
                if (truncatedCount > 0 && behavior.onOpenAllNotifications != null) {
                    val palette = LocalLauncherPalette.current
                    val footerShape = RoundedCornerShape(innerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = footerShape)
                            .then(
                                if (palette.isTransparentTheme) {
                                    Modifier.frostedGlassSurface(
                                        palette = palette,
                                        shape = footerShape,
                                        surfaceColor = palette.cardSurfaceSubtle,
                                        borderWidth = 0.75.dp,
                                        elevatedSheen = false
                                    )
                                } else {
                                    Modifier
                                        .clip(footerShape)
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, footerShape)
                                }
                            )
                            .clickable { behavior.onOpenAllNotifications.invoke() }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$truncatedCount more • View all",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.notificationSectionItems(
    cardId: String,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: NotificationCardBehaviorConfig,
    quickHub: NotificationCardQuickHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    embeddedInContainer: Boolean = false,
    groupScrollPastTopPx: ((slotKey: String) -> Float)? = null
) {
    when {
        !hasNotificationAccess -> {
            item(key = "notif_permission_prompt") {
                NotificationAccessPromptRow(
                    compact = hasTopSections,
                    cardCornerRadius = innerRadius,
                    onRequestAccess = onRequestNotificationAccess,
                    onLongPress = onLongPressCard
                )
            }
        }
        containerNotifications.isEmpty() -> {
            item(key = "notif_empty") {
                EmptyNotificationsRow(
                    hiddenOngoingCount = hiddenOngoingCount,
                    cardCornerRadius = innerRadius,
                    embeddedInContainer = embeddedInContainer,
                    onLongPress = onLongPressCard
                )
            }
        }
        else -> {
            items(
                items = groupedSlots,
                key = { it.slotKey }
            ) { slot ->
                when (slot) {
                    is NotificationDisplaySlot.Single -> {
                        val notif = slot.item
                        SwipeableNotificationRow(
                            notification = notif,
                            swipeLeftAction = behavior.swipeLeftAction,
                            swipeRightAction = behavior.swipeRightAction,
                            defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            cardCornerRadius = innerRadius,
                            onOpen = {
                                NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                                onOpenNotification(notif)
                            },
                            onTriggerAction = { action -> onTriggerAction(notif, action) },
                            onSendDirectReply = { action, replyText, fromChoice ->
                                onSendDirectReply(notif, action, replyText, fromChoice)
                            },
                            onDismiss = { onDismissNotification(notif.key) },
                            onSnooze = { mins -> behavior.onSnoozeNotification(notif.key, mins) },
                            onLongPress = { onSelectMenuNotification(notif) }
                        )
                    }
                    is NotificationDisplaySlot.AppGroup -> {
                        val groupExpanded = NotificationUiRuntimeStore.isAppGroupExpanded(cardId, slot.packageName)
                        GroupedAppNotificationCard(
                            packageName = slot.packageName,
                            appName = slot.appName,
                            items = slot.items,
                            appIcon = quickHub.appIconByPackage[slot.packageName],
                            expanded = groupExpanded,
                            onToggleExpanded = {
                                val nextExpanded = !groupExpanded
                                if (nextExpanded) {
                                    NotificationUiRuntimeStore.markNotificationsSeen(slot.items)
                                }
                                NotificationUiRuntimeStore.setAppGroupExpanded(cardId, slot.packageName, nextExpanded)
                            },
                            behavior = behavior,
                            showCloseButton = showCloseButton,
                            closeButtonOnLeft = closeButtonOnLeft,
                            cardCornerRadius = innerRadius,
                            itemSpacingDp = itemSpacingDp,
                            onOpenNotification = onOpenNotification,
                            onTriggerAction = onTriggerAction,
                            onSendDirectReply = onSendDirectReply,
                            onDismissNotification = onDismissNotification,
                            onLongPressNotification = onSelectMenuNotification,
                            onLongPressGroup = onLongPressCard,
                            stickyScrollPastTopPx = groupScrollPastTopPx?.let { provider ->
                                { provider(slot.slotKey) }
                            }
                        )
                    }
                }
            }
            if (truncatedCount > 0 && behavior.onOpenAllNotifications != null) {
                item(key = "notif_more_footer") {
                    val palette = LocalLauncherPalette.current
                    val footerShape = RoundedCornerShape(innerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = footerShape)
                            .then(
                                if (palette.isTransparentTheme) {
                                    Modifier.frostedGlassSurface(
                                        palette = palette,
                                        shape = footerShape,
                                        surfaceColor = palette.cardSurfaceSubtle,
                                        borderWidth = 0.75.dp,
                                        elevatedSheen = false
                                    )
                                } else {
                                    Modifier
                                        .clip(footerShape)
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, footerShape)
                                }
                            )
                            .clickable { behavior.onOpenAllNotifications.invoke() }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$truncatedCount more • View all",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}

private sealed interface NotificationDisplaySlot {
    val slotKey: String

    data class Single(val item: ActiveNotificationItem) : NotificationDisplaySlot {
        override val slotKey: String get() = item.key
    }

    data class AppGroup(
        val packageName: String,
        val appName: String,
        val items: List<ActiveNotificationItem>
    ) : NotificationDisplaySlot {
        override val slotKey: String get() = "app_group_$packageName"
    }
}

private fun buildNotificationDisplaySlots(items: List<ActiveNotificationItem>): List<NotificationDisplaySlot> {
    val result = mutableListOf<NotificationDisplaySlot>()
    val byPkg = LinkedHashMap<String, MutableList<ActiveNotificationItem>>()
    val insertionOrder = mutableListOf<Any>() // ActiveNotificationItem for media, or String packageName for first non-media

    items.forEach { n ->
        if (n.isMedia) {
            insertionOrder.add(n)
        } else {
            val bucket = byPkg[n.packageName]
            if (bucket == null) {
                byPkg[n.packageName] = mutableListOf(n)
                insertionOrder.add(n.packageName)
            } else {
                bucket.add(n)
            }
        }
    }

    insertionOrder.forEach { token ->
        when (token) {
            is ActiveNotificationItem -> result.add(NotificationDisplaySlot.Single(token))
            is String -> {
                val list = byPkg[token].orEmpty()
                if (list.size == 1) {
                    result.add(NotificationDisplaySlot.Single(list.first()))
                } else if (list.size >= 2) {
                    val name = list.first().appName.ifBlank { token }
                    result.add(NotificationDisplaySlot.AppGroup(token, name, list))
                }
            }
        }
    }
    return result
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupedAppNotificationCard(
    packageName: String,
    appName: String,
    items: List<ActiveNotificationItem>,
    appIcon: androidx.compose.ui.graphics.ImageBitmap?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    behavior: NotificationCardBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp,
    itemSpacingDp: Dp,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onLongPressNotification: (ActiveNotificationItem) -> Unit,
    onLongPressGroup: () -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(isLauncherStarted, expanded, items) {
        if (isLauncherStarted && expanded && items.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(items)
        }
    }
    val shape = RoundedCornerShape(cardCornerRadius)
    val latest = items.first()
    val unseenCount = items.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val hasUnseen = unseenCount > 0
    val clearableKeys = remember(items) {
        items.filter { it.isClearable && !it.isMedia && !it.isOngoing }.map { it.key }
    }
    val relTime = remember(latest.postTime) {
        if (latest.postTime > 0L) {
            DateUtils.getRelativeTimeSpanString(
                latest.postTime,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
        } else ""
    }
    val previewLine = remember(items) {
        items.take(2).mapNotNull { n ->
            val t = n.title.trim()
            val b = n.text.trim()
            when {
                t.isNotEmpty() && b.isNotEmpty() -> "$t: $b"
                t.isNotEmpty() -> t
                b.isNotEmpty() -> b
                else -> null
            }
        }.joinToString(" • ")
    }

    val groupSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = shape)
        .then(
            if (palette.isTransparentTheme) {
                Modifier.frostedGlassSurface(
                    palette = palette,
                    shape = shape,
                    surfaceColor = palette.cardSurfaceElevated,
                    borderWidth = if (hasUnseen && !expanded) 1.25.dp else 0.75.dp,
                    elevatedSheen = false
                ).then(
                    if (hasUnseen && !expanded) {
                        Modifier.border(1.25.dp, Color(0xFF16A34A).copy(alpha = 0.75f), shape)
                    } else {
                        Modifier
                    }
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(palette.cardSurfaceElevated)
                    .border(
                        width = if (hasUnseen && !expanded) 1.25.dp else 0.75.dp,
                        color = if (hasUnseen && !expanded) Color(0xFF16A34A).copy(alpha = 0.75f) else palette.borderSubtle,
                        shape = shape
                    )
            }
        )

    val renderGroupHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggleExpanded,
                    onLongClick = onLongPressGroup
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val groupIconScale = (
                (behavior.imageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f) *
                    (behavior.appIconScalePercent.coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT) / 100f)
                )
            val groupHeaderTextScale = behavior.headerTextScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
            ) / 100f
            val groupBodyTextScale = behavior.bodyTextScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
            ) / 100f
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = appName,
                    modifier = Modifier
                        .size((22f * groupIconScale).coerceIn(14f, 38f).dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size((18f * groupIconScale).coerceIn(13f, 34f).dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.labelMedium.scaledBy(groupHeaderTextScale),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    NotificationCountBadge(
                        count = items.size,
                        hasUnseen = hasUnseen && !expanded
                    )
                    if (unseenCount > 0 && !expanded) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF16A34A).copy(alpha = if (palette.isDark) 0.28f else 0.16f))
                                .clickable { NotificationUiRuntimeStore.markNotificationsSeen(items) }
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+$unseenCount new",
                                style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                                fontWeight = FontWeight.SemiBold,
                                color = if (palette.isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
                                maxLines = 1
                            )
                        }
                    }
                    if (relTime.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                            color = palette.textHint,
                            maxLines = 1
                        )
                    }
                }
                if (!expanded && previewLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = previewLine,
                        style = MaterialTheme.typography.bodySmall.scaledBy(groupBodyTextScale),
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showCloseButton && clearableKeys.isNotEmpty()) {
                val groupCloseScale = behavior.controlButtonScalePercent.coerceIn(
                    NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
                    NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
                ) / 100f
                IconButton(
                    onClick = { clearableKeys.forEach(onDismissNotification) },
                    modifier = Modifier.size((26f * groupCloseScale).coerceIn(18f, 38f).dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Clear $appName notifications",
                        tint = palette.textMuted,
                        modifier = Modifier.size((15f * groupCloseScale).coerceIn(11f, 22f).dp)
                    )
                }
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse group" else "Expand group",
                tint = palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    val renderGroupChildren: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp),
            verticalArrangement = Arrangement.spacedBy(itemSpacingDp)
        ) {
            items.forEach { child ->
                SwipeableNotificationRow(
                    notification = child,
                    swipeLeftAction = behavior.swipeLeftAction,
                    swipeRightAction = behavior.swipeRightAction,
                    defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cardCornerRadius = (cardCornerRadius * 0.85f).coerceAtLeast(0.dp),
                    onOpen = {
                        NotificationUiRuntimeStore.markNotificationsSeen(listOf(child))
                        onOpenNotification(child)
                    },
                    onTriggerAction = { action -> onTriggerAction(child, action) },
                    onSendDirectReply = { action, replyText, fromChoice ->
                        onSendDirectReply(child, action, replyText, fromChoice)
                    },
                    onDismiss = { onDismissNotification(child.key) },
                    onSnooze = { mins -> behavior.onSnoozeNotification(child.key, mins) },
                    onLongPress = { onLongPressNotification(child) }
                )
            }
        }
    }

    if (expanded && stickyScrollPastTopPx != null) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = stickyScrollPastTopPx,
            cornerRadius = cardCornerRadius,
            surfaceModifier = groupSurfaceMod,
            horizontalPadding = 8.dp,
            verticalPadding = 7.dp,
            headerGap = 6.dp,
            topBorderColor = palette.borderSubtle,
            header = renderGroupHeader,
            body = { renderGroupChildren() },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(groupSurfaceMod)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            renderGroupHeader()
            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                renderGroupChildren()
            }
        }
    }
}

private class NotifHubBoundarySwipeTracker {
    var startedAtTop: Boolean = false
    var startedAtBottom: Boolean = false
    var consumedScroll: Boolean = false
    var movedUpDuringDown: Boolean = false
    var movedDownDuringUp: Boolean = false
    var accumulatedDownPx: Float = 0f
    var accumulatedUpPx: Float = 0f
    var triggered: Boolean = false

    fun onTouchDown(isRestingAtTop: Boolean, isRestingAtBottom: Boolean) {
        startedAtTop = isRestingAtTop
        startedAtBottom = isRestingAtBottom
        consumedScroll = false
        movedUpDuringDown = false
        movedDownDuringUp = false
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = false
    }

    fun canTriggerDown(): Boolean =
        startedAtTop && !consumedScroll && !movedUpDuringDown && !triggered

    fun canTriggerUp(): Boolean =
        startedAtBottom && !consumedScroll && !movedDownDuringUp && !triggered

    fun invalidate() {
        startedAtTop = false
        startedAtBottom = false
        consumedScroll = true
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = true
    }
}

@Composable
private fun rememberNotifHubBoundarySwipeConnection(
    tracker: NotifHubBoundarySwipeTracker,
    enabled: Boolean,
    dragThresholdPx: Float,
    flingThresholdPx: Float,
    isAtTop: () -> Boolean,
    isAtBottom: () -> Boolean,
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit
): NestedScrollConnection {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestIsAtBottom by rememberUpdatedState(isAtBottom)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)

    return remember(tracker, dragThresholdPx, flingThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!latestEnabled) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < -2f) {
                        tracker.movedUpDuringDown = true
                        tracker.accumulatedDownPx = 0f
                    } else if (available.y > 2f) {
                        tracker.movedDownDuringUp = true
                        tracker.accumulatedUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!latestEnabled) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        tracker.consumedScroll = true
                        tracker.accumulatedDownPx = 0f
                        tracker.accumulatedUpPx = 0f
                    } else {
                        if (available.y > 0f && tracker.canTriggerDown() && latestIsAtTop()) {
                            tracker.accumulatedDownPx += available.y
                            if (tracker.accumulatedDownPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeDown()
                            }
                        } else if (available.y < 0f && tracker.canTriggerUp() && latestIsAtBottom()) {
                            tracker.accumulatedUpPx += -available.y
                            if (tracker.accumulatedUpPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeUp()
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y <= 0f) {
                    tracker.movedUpDuringDown = true
                    tracker.accumulatedDownPx = 0f
                }
                if (available.y >= 0f) {
                    tracker.movedDownDuringUp = true
                    tracker.accumulatedUpPx = 0f
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (latestEnabled && consumed.y == 0f) {
                    val triggerDown = tracker.canTriggerDown() &&
                        latestIsAtTop() &&
                        available.y > flingThresholdPx
                    val triggerUp = !triggerDown &&
                        tracker.canTriggerUp() &&
                        latestIsAtBottom() &&
                        available.y < -flingThresholdPx
                    tracker.invalidate()
                    if (triggerDown) {
                        latestOnSwipeDown()
                    } else if (triggerUp) {
                        latestOnSwipeUp()
                    }
                } else {
                    tracker.invalidate()
                }
                return Velocity.Zero
            }
        }
    }
}
