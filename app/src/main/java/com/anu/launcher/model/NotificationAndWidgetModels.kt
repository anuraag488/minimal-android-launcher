package com.anu.launcher.model
import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
enum class NotificationSwipeAction(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Off"),
    DISMISS("dismiss", "Dismiss"),
    SNOOZE("snooze", "Snooze")
}

object NotificationWidgetConfig {
    const val DEFAULT_CORNER_RADIUS_DP = 20
    const val MIN_CORNER_RADIUS_DP = 0
    const val MAX_CORNER_RADIUS_DP = 32
    const val CORNER_RADIUS_STEP_DP = 2

    const val DEFAULT_SNOOZE_MINUTES = 30
    const val MIN_SNOOZE_MINUTES = 5
    const val MAX_SNOOZE_MINUTES = 240
    val SNOOZE_PRESETS_MINUTES = listOf(15, 30, 60, 120)

    const val DEFAULT_TEXT_SCALE_PERCENT = 100
    const val MIN_TEXT_SCALE_PERCENT = 80
    const val MAX_TEXT_SCALE_PERCENT = 130
    const val TEXT_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ELEMENT_TEXT_SCALE_PERCENT = 100
    const val MIN_ELEMENT_TEXT_SCALE_PERCENT = 70
    const val MAX_ELEMENT_TEXT_SCALE_PERCENT = 150
    const val ELEMENT_TEXT_SCALE_STEP_PERCENT = 5

    const val DEFAULT_IMAGE_SCALE_PERCENT = 100
    const val MIN_IMAGE_SCALE_PERCENT = 40
    const val MAX_IMAGE_SCALE_PERCENT = 160
    const val IMAGE_SCALE_STEP_PERCENT = 10
    const val MIN_APP_ICON_SCALE_PERCENT = 60
    const val MAX_APP_ICON_SCALE_PERCENT = 160

    const val DEFAULT_CONTROL_BUTTON_SCALE_PERCENT = 100
    const val MIN_CONTROL_BUTTON_SCALE_PERCENT = 60
    const val MAX_CONTROL_BUTTON_SCALE_PERCENT = 140
    const val CONTROL_BUTTON_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ACTION_BUTTON_SCALE_PERCENT = 100
    const val MIN_ACTION_BUTTON_SCALE_PERCENT = 65
    const val MAX_ACTION_BUTTON_SCALE_PERCENT = 140
    const val ACTION_BUTTON_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ITEM_SPACING_DP = 6
    const val MIN_ITEM_SPACING_DP = 2
    const val MAX_ITEM_SPACING_DP = 14
    const val ITEM_SPACING_STEP_DP = 2

    const val DEFAULT_CARD_PADDING_DP = 8
    const val MIN_CARD_PADDING_DP = 0
    const val MAX_CARD_PADDING_DP = 16
    const val CARD_PADDING_STEP_DP = 2

    const val DEFAULT_MAX_VISIBLE_COUNT = 0
    const val MIN_MAX_VISIBLE_COUNT = 0
    const val MAX_MAX_VISIBLE_COUNT = 20

    const val DEFAULT_HISTORY_LIMIT = 100
    const val MIN_HISTORY_LIMIT = 20
    const val MAX_HISTORY_LIMIT = 500
    const val HISTORY_LIMIT_STEP = 20

    fun formatSnoozeLabel(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

@Serializable
enum class WeatherIconStyle(
    val storageKey: String,
    val label: String
) {
    COLOR_VECTOR("color_vector", "Vector"),
    THEMED_VECTOR("themed_vector", "Themed")
}

@Serializable
enum class WeatherProviderOption(
    val storageKey: String,
    val label: String,
    val requiresApiKey: Boolean
) {
    GOOGLE("google", "Google", requiresApiKey = true),
    OPEN_METEO("open_meteo", "Open-Meteo", requiresApiKey = false),
    OPEN_WEATHER_MAP("open_weather_map", "OpenWeather 4.0", requiresApiKey = true)
}

@Serializable
enum class WeatherTapAction(
    val storageKey: String,
    val label: String
) {
    FORECAST_SHEET("forecast_sheet", "Forecast"),
    WEATHER_APP("weather_app", "App"),
    WEB_FORECAST("web_forecast", "Web"),
    REFRESH("refresh", "Refresh")
}

object WeatherConfig {
    const val DEFAULT_UPDATE_INTERVAL_MINUTES = 60
    const val MIN_UPDATE_INTERVAL_MINUTES = 15
    const val MAX_UPDATE_INTERVAL_MINUTES = 360
    val PRESET_INTERVALS_MINUTES = listOf(15, 30, 60, 120, 180, 360)

    fun formatIntervalLabel(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} hr"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

@Serializable
enum class NotificationTextMatchMode(
    val storageKey: String,
    val label: String
) {
    IGNORE("ignore", "Any"),
    CONTAINS("contains", "Contains"),
    STARTS_WITH("starts_with", "Starts with"),
    REGEX("regex", "Regex")
}

@Serializable
enum class NotificationFlagFilter(
    val storageKey: String,
    val label: String
) {
    ANY("any", "Any"),
    ONGOING_ONLY("ongoing", "Ongoing"),
    NON_ONGOING_ONLY("non_ongoing", "Non-ongoing"),
    MEDIA_ONLY("media", "Media"),
    NON_MEDIA_ONLY("non_media", "Non-media")
}

@Serializable
enum class NotificationCategoryFilter(
    val storageKey: String,
    val label: String,
    val androidCategory: String?
) {
    ANY("any", "Any", null),
    MESSAGE("msg", "Message", "msg"),
    CALL("call", "Call", "call"),
    EMAIL("email", "Email", "email"),
    SOCIAL("social", "Social", "social"),
    ALARM("alarm", "Alarm", "alarm"),
    REMINDER("reminder", "Reminder", "reminder"),
    EVENT("event", "Event", "event"),
    PROMO("promo", "Promo", "promo"),
    RECOMMENDATION("recommendation", "Recommendation", "recommendation"),
    TRANSPORT("transport", "Media / Transport", "transport"),
    PROGRESS("progress", "Progress", "progress"),
    SERVICE("service", "Service", "service"),
    STATUS("status", "Status", "status"),
    SYSTEM("sys", "System", "sys"),
    NAVIGATION("navigation", "Navigation", "navigation"),
    ERROR("err", "Error", "err"),
    UNCATEGORIZED("none", "Uncategorized", "");

    fun matchesCategory(notificationCategory: String?): Boolean = when (this) {
        ANY -> true
        UNCATEGORIZED -> notificationCategory.isNullOrBlank()
        else -> !notificationCategory.isNullOrBlank() &&
            notificationCategory.equals(androidCategory, ignoreCase = true)
    }

    companion object {

        fun fromNotificationCategory(category: String?): NotificationCategoryFilter {
            val trimmed = category?.trim().orEmpty()
            if (trimmed.isEmpty()) return UNCATEGORIZED
            return entries.firstOrNull {
                it != ANY && it != UNCATEGORIZED && trimmed.equals(it.androidCategory, ignoreCase = true)
            } ?: ANY
        }
    }
}

@Serializable
enum class ItemsWidgetSource(
    val storageKey: String,
    val label: String
) {
    PINNED("pinned", "Favourites"),
    FREQUENT("frequent", "Frequent"),
    FOLDERS("folders", "Folders"),
    FOLDER_CONTENTS("folder_contents", "Folder contents"),
    NOTIFICATIONS("notifications", "Notified Apps"),
    NEWLY_INSTALLED("newly_installed", "Newly Installed"),
    ALL_APPS("all_apps", "All Apps"),
    MANUAL("manual", "Manual picks")
}

@Serializable
enum class ItemsWidgetStyle(
    val storageKey: String,
    val label: String
) {
    GRID("grid", "Vertical grid"),
    HORIZONTAL_ROW("horizontal_row", "Horizontal scroll"),
    CHIPS("chips", "Vertical chips")
}

@Serializable
enum class ItemsWidgetHorizontalAlignment(
    val storageKey: String,
    val label: String
) {
    START("start", "Left"),
    CENTER("center", "Center"),
    END("end", "Right")
}

@Serializable
enum class ItemsWidgetVerticalAlignment(
    val storageKey: String,
    val label: String
) {
    TOP("top", "Top"),
    CENTER("center", "Center"),
    BOTTOM("bottom", "Bottom")
}

@Serializable(with = ItemsWidgetSortModeSerializer::class)
enum class ItemsWidgetSortMode(
    val storageKey: String,
    val label: String
) {
    SOURCE_ORDER("source", "Default"),
    FRECENCY("frecency", "Frecency"),
    MOST_RECENT("most_recent", "Most Recent"),
    MOST_USED("most_used", "Most Used"),
    NAME_ASC("name_asc", "A–Z"),
    NAME_DESC("name_desc", "Z–A"),
    CUSTOM("custom", "Custom");

    companion object {
        val perSourceEntries: List<ItemsWidgetSortMode> = listOf(
            SOURCE_ORDER,
            FRECENCY,
            MOST_RECENT,
            MOST_USED,
            NAME_ASC,
            NAME_DESC
        )
    }
}

object ItemsWidgetSortModeSerializer : kotlinx.serialization.KSerializer<ItemsWidgetSortMode> {
    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
        kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
            "com.anu.launcher.model.ItemsWidgetSortMode",
            kotlinx.serialization.descriptors.PrimitiveKind.STRING
        )

    override fun serialize(
        encoder: kotlinx.serialization.encoding.Encoder,
        value: ItemsWidgetSortMode
    ) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(
        decoder: kotlinx.serialization.encoding.Decoder
    ): ItemsWidgetSortMode {
        val raw = decoder.decodeString().trim()
        return ItemsWidgetSortMode.entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true) || it.storageKey.equals(raw, ignoreCase = true)
        } ?: ItemsWidgetSortMode.SOURCE_ORDER
    }
}

object ItemsWidgetDefaults {
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 7
    const val DEFAULT_COLUMNS = 5
    const val MIN_STRIP_ROWS = 1
    const val MAX_STRIP_ROWS = 4
    const val DEFAULT_STRIP_ROWS = 1
    const val MIN_MAX_ITEMS = 0
    const val MAX_MAX_ITEMS = 30
    const val DEFAULT_MAX_ITEMS = 10

    fun buildBalancedSourceSplit(
        sources: List<ItemsWidgetSource>,
        totalMax: Int
    ): Map<ItemsWidgetSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<ItemsWidgetSource, Int>(sources.size).apply {
                sources.forEach { put(it, 5) }
            }
        }
        val base = totalMax / sources.size
        val rem = totalMax % sources.size
        return LinkedHashMap<ItemsWidgetSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src ->
                put(src, base + if (idx < rem) 1 else 0)
            }
        }
    }

    fun rescaleSourceSplitToTotal(
        sources: List<ItemsWidgetSource>,
        current: Map<ItemsWidgetSource, Int>,
        newTotal: Int
    ): Map<ItemsWidgetSource, Int> {
        if (sources.size < 2 || newTotal <= 0) return emptyMap()
        val activeValues = sources.map { (current[it] ?: 0).coerceAtLeast(0) }
        val oldSum = activeValues.sum()
        if (oldSum <= 0) return buildBalancedSourceSplit(sources, newTotal)
        val raw = activeValues.map { it.toDouble() * newTotal.toDouble() / oldSum.toDouble() }
        val floored = raw.map { it.toInt() }.toMutableList()
        var remaining = newTotal - floored.sum()
        val orderByFrac = raw.indices.sortedByDescending { raw[it] - floored[it] }
        var k = 0
        while (remaining > 0 && orderByFrac.isNotEmpty()) {
            floored[orderByFrac[k % orderByFrac.size]] += 1
            remaining--
            k++
        }
        return LinkedHashMap<ItemsWidgetSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src -> put(src, floored[idx]) }
        }
    }

    fun syncSourceSplitForSources(
        nextSources: List<ItemsWidgetSource>,
        current: Map<ItemsWidgetSource, Int>,
        totalMax: Int
    ): Map<ItemsWidgetSource, Int> {
        if (nextSources.size < 2 || current.isEmpty()) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<ItemsWidgetSource, Int>(nextSources.size).apply {
                nextSources.forEach { src ->
                    put(src, (current[src] ?: 5).coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val seed = LinkedHashMap<ItemsWidgetSource, Int>(nextSources.size).apply {
            val fairNewShare = (totalMax / nextSources.size).coerceAtLeast(1)
            nextSources.forEach { src ->
                put(src, (current[src] ?: fairNewShare).coerceAtLeast(0))
            }
        }
        return rescaleSourceSplitToTotal(nextSources, seed, totalMax)
    }

    fun adjustLinkedSourceQuota(
        sources: List<ItemsWidgetSource>,
        current: Map<ItemsWidgetSource, Int>,
        changedSource: ItemsWidgetSource,
        requestedValue: Int,
        totalMax: Int
    ): Map<ItemsWidgetSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<ItemsWidgetSource, Int>(sources.size).apply {
                sources.forEach { src ->
                    val v = if (src == changedSource) requestedValue else (current[src] ?: 0)
                    put(src, v.coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val normalized = if (sources.sumOf { (current[it] ?: 0).coerceAtLeast(0) } == totalMax) {
            LinkedHashMap<ItemsWidgetSource, Int>(sources.size).apply {
                sources.forEach { put(it, (current[it] ?: 0).coerceAtLeast(0)) }
            }
        } else {
            LinkedHashMap(rescaleSourceSplitToTotal(sources, current, totalMax))
        }
        val targetVal = requestedValue.coerceIn(0, totalMax)
        val oldVal = normalized[changedSource] ?: 0
        var delta = targetVal - oldVal
        if (delta == 0) return normalized
        normalized[changedSource] = targetVal

        val changedIdx = sources.indexOf(changedSource).coerceAtLeast(0)
        val others = (1 until sources.size).map { offset -> sources[(changedIdx + offset) % sources.size] }
        if (delta > 0) {
            var guard = 0
            while (delta > 0 && guard < totalMax + sources.size) {
                var reduced = false
                for (other in others) {
                    if (delta <= 0) break
                    val cur = normalized[other] ?: 0
                    if (cur > 0) {
                        normalized[other] = cur - 1
                        delta--
                        reduced = true
                    }
                }
                if (!reduced) break
                guard++
            }
        } else {
            var toAdd = -delta
            var idx = 0
            while (toAdd > 0 && others.isNotEmpty()) {
                val other = others[idx % others.size]
                normalized[other] = (normalized[other] ?: 0) + 1
                toAdd--
                idx++
            }
        }
        return normalized
    }
}

@Immutable
@Serializable
data class ItemsWidgetConfig(
    val id: String,
    val title: String,
    val enabled: Boolean = true,
    val sources: List<ItemsWidgetSource> = listOf(ItemsWidgetSource.PINNED),
    val style: ItemsWidgetStyle = ItemsWidgetStyle.GRID,
    val columns: Int = ItemsWidgetDefaults.DEFAULT_COLUMNS,
    val maxItems: Int = ItemsWidgetDefaults.DEFAULT_MAX_ITEMS,
    val showHeader: Boolean = true,
    val manualItemTokens: List<String> = emptyList(),
    val sortMode: ItemsWidgetSortMode = ItemsWidgetSortMode.SOURCE_ORDER,
    val customItemOrder: List<String> = emptyList(),
    val excludedContainerIds: List<String> = emptyList(),
    val excludedSources: List<ItemsWidgetSource> = emptyList(),
    val excludeHomeApps: Boolean = false,
    val excludeFolderItems: Boolean = false,
    val excludedItemTokens: List<String> = emptyList(),
    val chipSizePercent: Int? = null,
    val chipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val sourceMaxItems: Map<ItemsWidgetSource, Int> = emptyMap(),
    val sourceSortModes: Map<ItemsWidgetSource, ItemsWidgetSortMode> = emptyMap(),
    val sourceFolderIds: List<String> = emptyList(),
    val autoCollapse: Boolean = false,
    val stripRows: Int = ItemsWidgetDefaults.DEFAULT_STRIP_ROWS,
    val newlyInstalledDays: Int = NewlyInstalledConfig.DEFAULT_WINDOW_DAYS,
    val includeApps: Boolean = true,
    val includeShortcuts: Boolean = true,
    val includeContacts: Boolean = true,
    val includeFolders: Boolean = true,
    val includeSmartFolders: Boolean = true,
    val fitToHeight: Boolean = false,
    val horizontalAlignment: ItemsWidgetHorizontalAlignment = ItemsWidgetHorizontalAlignment.START,
    val verticalAlignment: ItemsWidgetVerticalAlignment = ItemsWidgetVerticalAlignment.TOP
)

object NotificationRuleDefaults {
    const val DEFAULT_HIGHLIGHT_COLOR_ARGB: Int = 0xFFF59E0B.toInt()
    const val DEFAULT_SNOOZE_MINUTES: Int = 15
    const val MIN_SNOOZE_MINUTES: Int = 5
    const val MAX_SNOOZE_MINUTES: Int = 240
}

@Immutable
@Serializable
data class NotificationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    // Match conditions
    val packageNames: List<String> = emptyList(),
    val appLabels: List<String> = emptyList(),
    val titleMatchMode: NotificationTextMatchMode = NotificationTextMatchMode.IGNORE,
    val titlePattern: String = "",
    val textMatchMode: NotificationTextMatchMode = NotificationTextMatchMode.IGNORE,
    val textPattern: String = "",
    val flagFilter: NotificationFlagFilter = NotificationFlagFilter.ANY,
    val categoryFilter: NotificationCategoryFilter = NotificationCategoryFilter.ANY,
    val timeWindowEnabled: Boolean = false,
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 18 * 60,
    // Combinable actions
    val actionIncludeInNotificationsWidget: Boolean = false,
    val actionPinToTop: Boolean = false,
    val actionHighlight: Boolean = false,
    val highlightColorArgb: Int = NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB,
    val actionAutoCopyOtp: Boolean = false,
    val actionAutoTap: Boolean = false,
    val autoTapActionQuery: String = "",
    val actionSnooze: Boolean = false,
    val snoozeDurationMinutes: Int = NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES,
    val actionAutoDismiss: Boolean = false,
    val actionSkipHistory: Boolean = false
) {
    val effectivePackageNames: List<String>
        get() = packageNames.filter { it.isNotBlank() }.distinct()

    val effectiveAppLabels: List<String>
        get() = appLabels.filter { it.isNotBlank() }.ifEmpty { effectivePackageNames }

    val hasAnyCondition: Boolean
        get() = effectivePackageNames.isNotEmpty() ||
            (titleMatchMode != NotificationTextMatchMode.IGNORE && titlePattern.isNotBlank()) ||
            (textMatchMode != NotificationTextMatchMode.IGNORE && textPattern.isNotBlank()) ||
            flagFilter != NotificationFlagFilter.ANY ||
            categoryFilter != NotificationCategoryFilter.ANY ||
            timeWindowEnabled

    val hasAnyAction: Boolean
        get() = actionIncludeInNotificationsWidget ||
            actionPinToTop ||
            actionHighlight ||
            actionAutoCopyOtp ||
            (actionAutoTap && autoTapActionQuery.isNotBlank()) ||
            actionSnooze ||
            actionAutoDismiss ||
            actionSkipHistory
}

object CalendarWidgetConfig {
    const val DEFAULT_EVENT_COUNT = 4
    const val MIN_EVENT_COUNT = 3
    const val MAX_EVENT_COUNT = 8
}

object DockAppearanceConfig {
    const val DEFAULT_ICON_SIZE_PERCENT = 100
    const val MIN_ICON_SIZE_PERCENT = 70
    const val MAX_ICON_SIZE_PERCENT = 130
    const val ICON_SIZE_STEP_PERCENT = 5

    fun sanitizeIconSizePercent(raw: Int): Int =
        raw.coerceIn(MIN_ICON_SIZE_PERCENT, MAX_ICON_SIZE_PERCENT)
}

object DockTokens {
    const val DOCK_SEARCH = "dock:search"
    const val DOCK_DRAWER = "dock:drawer"
    const val DOCK_SORT = "dock:sort"
    const val DOCK_FILTER = "dock:filter"
    const val DOCK_MENU = "dock:menu"
    const val ACTION_NOTIFICATION_HISTORY = "action:notification_history"

    const val ACTION_PREFIX = "action:"
    const val APP_PREFIX = "app:"
    const val FOLDER_PREFIX = "folder:"
    const val SHORTCUT_PREFIX = "shortcut:"
    const val CONTACT_PREFIX = "contact:"

    const val MAX_TOKENS = 10

    fun forAction(action: LauncherActionType): String = "$ACTION_PREFIX${action.id}"
    fun forApp(appKey: String): String = "$APP_PREFIX$appKey"
    fun forFolder(folderId: String): String = "$FOLDER_PREFIX$folderId"
    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"
    fun forContact(lookupKey: String): String = "$CONTACT_PREFIX$lookupKey"

    val DEFAULT_TOKENS: List<String> = listOf(
        DOCK_SEARCH,
        DOCK_DRAWER,
        forAction(LauncherActionType.LOCK_SCREEN),
        DOCK_SORT,
        DOCK_FILTER,
        DOCK_MENU
    )

    val ALL_DOCK_CONTROLS: List<String> = listOf(
        DOCK_SEARCH,
        DOCK_DRAWER,
        DOCK_SORT,
        DOCK_FILTER,
        DOCK_MENU
    )

    fun actionFrom(token: String): LauncherActionType? {
        if (!token.startsWith(ACTION_PREFIX)) return null
        val id = token.removePrefix(ACTION_PREFIX)
        return LauncherActionType.entries.firstOrNull { it.id == id }
    }

    fun appKeyFrom(token: String): String? =
        if (token.startsWith(APP_PREFIX)) token.removePrefix(APP_PREFIX).takeIf { it.isNotBlank() } else null

    fun folderIdFrom(token: String): String? =
        if (token.startsWith(FOLDER_PREFIX)) token.removePrefix(FOLDER_PREFIX).takeIf { it.isNotBlank() } else null

    fun shortcutIdFrom(token: String): String? =
        if (token.startsWith(SHORTCUT_PREFIX)) token.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null

    fun contactLookupKeyFrom(token: String): String? =
        if (token.startsWith(CONTACT_PREFIX)) token.removePrefix(CONTACT_PREFIX).takeIf { it.isNotBlank() } else null

    fun isValidToken(token: String): Boolean = when {
        token in ALL_DOCK_CONTROLS -> true
        token == ACTION_NOTIFICATION_HISTORY -> true
        actionFrom(token) != null -> true
        appKeyFrom(token) != null -> true
        folderIdFrom(token) != null -> true
        shortcutIdFrom(token) != null -> true
        contactLookupKeyFrom(token) != null -> true
        else -> false
    }

    fun sanitize(raw: List<String>?): List<String> {
        if (raw.isNullOrEmpty()) return DEFAULT_TOKENS
        val cleaned = raw.asSequence()
            .map { it.trim() }
            .filter { isValidToken(it) }
            .distinct()
            .take(MAX_TOKENS)
            .toList()
        return cleaned.ifEmpty { DEFAULT_TOKENS }
    }
}

object DrawerBarTokens {
    const val DRAWER_SEARCH = "drawer:search"
    const val DRAWER_SORT = "drawer:sort"
    const val DRAWER_FILTER = "drawer:filter"
    const val DRAWER_MENU = "drawer:menu"
    const val DRAWER_CLOSE = "drawer:close"
    const val ACTION_NOTIFICATION_HISTORY = DockTokens.ACTION_NOTIFICATION_HISTORY

    const val MAX_TOKENS = 8

    fun forAction(action: LauncherActionType): String = DockTokens.forAction(action)
    fun actionFrom(token: String): LauncherActionType? = DockTokens.actionFrom(token)

    val DEFAULT_TOKENS: List<String> = listOf(
        DRAWER_SEARCH,
        DRAWER_SORT,
        DRAWER_FILTER,
        DRAWER_MENU
    )

    val ALL_DRAWER_CONTROLS: List<String> = listOf(
        DRAWER_SEARCH,
        DRAWER_SORT,
        DRAWER_FILTER,
        DRAWER_MENU,
        DRAWER_CLOSE
    )

    fun isValidToken(token: String): Boolean = when {
        token in ALL_DRAWER_CONTROLS -> true
        token == ACTION_NOTIFICATION_HISTORY -> true
        actionFrom(token) != null -> true
        else -> false
    }

    fun sanitize(raw: List<String>?): List<String> {
        if (raw.isNullOrEmpty()) return DEFAULT_TOKENS
        val cleaned = raw.asSequence()
            .map { it.trim() }
            .filter { isValidToken(it) }
            .distinct()
            .take(MAX_TOKENS)
            .toList()
        return cleaned.ifEmpty { DEFAULT_TOKENS }
    }

    /**
     * Builds a Drawer control bar whose Search slot mirrors the Dock's Search slot so
     * swiping up from Dock Search keeps the Search icon in the exact same thumb position.
     */
    fun alignedFromDockTokens(dockTokens: List<String>): List<String> {
        val cleanDock = DockTokens.sanitize(dockTokens)
        val out = ArrayList<String>(cleanDock.size)
        val fallbackControls = ArrayDeque(listOf(DRAWER_SORT, DRAWER_FILTER, DRAWER_CLOSE, DRAWER_MENU))
        for (tok in cleanDock) {
            val mapped = when {
                tok == DockTokens.DOCK_SEARCH -> DRAWER_SEARCH
                tok == DockTokens.DOCK_SORT -> DRAWER_SORT
                tok == DockTokens.DOCK_FILTER -> DRAWER_FILTER
                tok == DockTokens.DOCK_MENU -> DRAWER_MENU
                tok == DockTokens.DOCK_DRAWER -> DRAWER_CLOSE
                tok == DockTokens.ACTION_NOTIFICATION_HISTORY -> ACTION_NOTIFICATION_HISTORY
                DockTokens.actionFrom(tok) != null -> tok
                else -> fallbackControls.firstOrNull { it !in out }
            }
            if (mapped != null && mapped !in out && out.size < MAX_TOKENS) {
                out.add(mapped)
                fallbackControls.remove(mapped)
            }
        }
        if (DRAWER_SEARCH !in out) {
            if (out.size >= MAX_TOKENS) out[0] = DRAWER_SEARCH else out.add(0, DRAWER_SEARCH)
        }
        if (DRAWER_MENU !in out && out.size < MAX_TOKENS) {
            out.add(DRAWER_MENU)
        }
        return sanitize(out)
    }
}

