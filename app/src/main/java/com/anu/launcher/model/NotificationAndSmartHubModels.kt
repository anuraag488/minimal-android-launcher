package com.anu.launcher.model
import androidx.compose.runtime.Immutable

enum class NotificationSwipeAction(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    OFF("off", "Off"),
    DISMISS("dismiss", "Dismiss"),
    SNOOZE("snooze", "Snooze");

    companion object {
        fun fromStorageKey(key: String?, fallback: NotificationSwipeAction): NotificationSwipeAction = enumFromStorageKey(key, fallback)
    }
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

    const val DEFAULT_CONTAINER_SPACING_DP = 6
    const val MIN_CONTAINER_SPACING_DP = 0
    const val MAX_CONTAINER_SPACING_DP = 16
    const val CONTAINER_SPACING_STEP_DP = 2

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

    const val DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP = 280
    const val MIN_SMART_HUB_DRAWER_HEIGHT_DP = 180
    const val MAX_SMART_HUB_DRAWER_HEIGHT_DP = 520
    const val SMART_HUB_DRAWER_HEIGHT_STEP_DP = 20

    fun formatSnoozeLabel(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

enum class WeatherProviderOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    GOOGLE("google", "Google Weather"),
    OPEN_WEATHER_MAP("openweathermap", "OpenWeatherMap");

    companion object {
        fun fromStorageKey(key: String?): WeatherProviderOption = enumFromStorageKey(key, GOOGLE)
    }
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

enum class NotificationTextMatchMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    IGNORE("ignore", "Any"),
    CONTAINS("contains", "Contains"),
    STARTS_WITH("starts_with", "Starts with"),
    REGEX("regex", "Regex");

    companion object {
        fun fromStorageKey(key: String?): NotificationTextMatchMode = enumFromStorageKey(key, IGNORE)
    }
}

enum class NotificationFlagFilter(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    ANY("any", "Any"),
    ONGOING_ONLY("ongoing", "Ongoing"),
    NON_ONGOING_ONLY("non_ongoing", "Non-ongoing"),
    MEDIA_ONLY("media", "Media"),
    NON_MEDIA_ONLY("non_media", "Non-media");

    companion object {
        fun fromStorageKey(key: String?): NotificationFlagFilter = enumFromStorageKey(key, ANY)
    }
}

enum class NotificationCategoryFilter(
    override val storageKey: String,
    val label: String,
    val androidCategory: String?
) : StorageKeyEnum {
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
        fun fromStorageKey(key: String?): NotificationCategoryFilter = enumFromStorageKey(key, ANY)

        fun fromNotificationCategory(category: String?): NotificationCategoryFilter {
            val trimmed = category?.trim().orEmpty()
            if (trimmed.isEmpty()) return UNCATEGORIZED
            return entries.firstOrNull {
                it != ANY && it != UNCATEGORIZED && trimmed.equals(it.androidCategory, ignoreCase = true)
            } ?: ANY
        }
    }
}

enum class SmartHubContainerSource(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    PINNED("pinned", "Pinned"),
    MOST_USED("most_used", "Most Used"),
    RECENTLY_USED("recently_used", "Recently Used"),
    FOLDERS("folders", "Folders"),
    FOLDER_CONTENTS("folder_contents", "Folder contents"),
    NOTIFICATIONS("notifications", "Notified Apps"),
    NEWLY_INSTALLED("newly_installed", "Newly Installed"),
    MANUAL("manual", "Manual picks");

    companion object {
        fun fromStorageKeyOrNull(key: String?): SmartHubContainerSource? = enumFromStorageKeyOrNull(key)
    }
}

enum class SmartHubContainerStyle(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    GRID("grid", "Grid rows"),
    HORIZONTAL_ROW("horizontal_row", "Horizontal strip"),
    CHIPS("chips", "Compact chips");

    companion object {
        fun fromStorageKey(key: String?): SmartHubContainerStyle = enumFromStorageKey(key, GRID)
    }
}

enum class SmartHubContainerSortMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SOURCE_ORDER("source", "Default"),
    NAME_ASC("name_asc", "A–Z"),
    NAME_DESC("name_desc", "Z–A"),
    MOST_USED("most_used", "Most Used"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromStorageKey(key: String?): SmartHubContainerSortMode = enumFromStorageKey(key, SOURCE_ORDER)
    }
}

enum class SmartHubSearchPosition(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    OFF("off", "Off"),
    BOTTOM_LEFT("bottom_left", "Bottom left"),
    BOTTOM_CENTER("bottom_center", "Bottom center"),
    BOTTOM_RIGHT("bottom_right", "Bottom right");

    companion object {
        fun fromStorageKey(key: String?): SmartHubSearchPosition = enumFromStorageKey(key, OFF)
    }
}

enum class FloatingSearchPageScope(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    ALL_PAGES("all_pages", "All pages"),
    PRIMARY_PAGE("primary_page", "Main page"),
    SELECTED_PAGES("selected_pages", "Selected pages");

    companion object {
        fun fromStorageKey(key: String?): FloatingSearchPageScope = enumFromStorageKey(key, ALL_PAGES)
    }
}

enum class FloatingSearchGestureAction(
    override val storageKey: String,
    val label: String,
    val shortLabel: String
) : StorageKeyEnum {
    OFF("off", "Off", "Off"),
    OPEN_SEARCH("open_search", "Open Search", "Search"),
    OPEN_DRAWER("open_drawer", "Open App Drawer", "Drawer"),
    OPEN_AZ_PAD("open_az_pad", "Open A–Z Pad", "A–Z Pad"),
    EXPAND_ACTIONS("expand_actions", "Expand Sort / Filter / Menu", "Actions"),
    LOCK_SCREEN("lock_screen", "Lock Screen", "Lock");

    companion object {
        fun fromStorageKey(key: String?, fallback: FloatingSearchGestureAction): FloatingSearchGestureAction = enumFromStorageKey(key, fallback)
    }
}

enum class FloatingSearchExtraButton(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SORT("sort", "Sort"),
    FILTER("filter", "Filter"),
    MENU("menu", "3-Dot Menu");

    companion object {
        val DEFAULT_ORDER: List<FloatingSearchExtraButton> = listOf(SORT, FILTER, MENU)

        fun fromStorageKey(key: String?): FloatingSearchExtraButton? = enumFromStorageKeyOrNull(key)

        fun sanitizeOrder(raw: List<FloatingSearchExtraButton>): List<FloatingSearchExtraButton> = sanitizeEnumOrder(raw, DEFAULT_ORDER)
    }
}

object SmartHubContainerConfig {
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
        sources: List<SmartHubContainerSource>,
        totalMax: Int
    ): Map<SmartHubContainerSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<SmartHubContainerSource, Int>(sources.size).apply {
                sources.forEach { put(it, 5) }
            }
        }
        val base = totalMax / sources.size
        val rem = totalMax % sources.size
        return LinkedHashMap<SmartHubContainerSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src ->
                put(src, base + if (idx < rem) 1 else 0)
            }
        }
    }

    fun rescaleSourceSplitToTotal(
        sources: List<SmartHubContainerSource>,
        current: Map<SmartHubContainerSource, Int>,
        newTotal: Int
    ): Map<SmartHubContainerSource, Int> {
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
        return LinkedHashMap<SmartHubContainerSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src -> put(src, floored[idx]) }
        }
    }

    fun syncSourceSplitForSources(
        nextSources: List<SmartHubContainerSource>,
        current: Map<SmartHubContainerSource, Int>,
        totalMax: Int
    ): Map<SmartHubContainerSource, Int> {
        if (nextSources.size < 2 || current.isEmpty()) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<SmartHubContainerSource, Int>(nextSources.size).apply {
                nextSources.forEach { src ->
                    put(src, (current[src] ?: 5).coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val seed = LinkedHashMap<SmartHubContainerSource, Int>(nextSources.size).apply {
            val fairNewShare = (totalMax / nextSources.size).coerceAtLeast(1)
            nextSources.forEach { src ->
                put(src, (current[src] ?: fairNewShare).coerceAtLeast(0))
            }
        }
        return rescaleSourceSplitToTotal(nextSources, seed, totalMax)
    }

    fun adjustLinkedSourceQuota(
        sources: List<SmartHubContainerSource>,
        current: Map<SmartHubContainerSource, Int>,
        changedSource: SmartHubContainerSource,
        requestedValue: Int,
        totalMax: Int
    ): Map<SmartHubContainerSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<SmartHubContainerSource, Int>(sources.size).apply {
                sources.forEach { src ->
                    val v = if (src == changedSource) requestedValue else (current[src] ?: 0)
                    put(src, v.coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val normalized = if (sources.sumOf { (current[it] ?: 0).coerceAtLeast(0) } == totalMax) {
            LinkedHashMap<SmartHubContainerSource, Int>(sources.size).apply {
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

enum class SmartHubPinPosition(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    NONE("none", "Off"),
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom");

    companion object {
        fun fromStorageKey(key: String?): SmartHubPinPosition = enumFromStorageKey(key, NONE)
    }
}

enum class SmartHubDedupScope(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    OFF("off", "Off"),
    SAME_PAGE("same_page", "This page"),
    ALL_PAGES("all_pages", "All pages");

    companion object {
        fun fromStorageKey(key: String?): SmartHubDedupScope = enumFromStorageKey(key, OFF)
    }
}

enum class SmartHubDedupPriority(
    override val storageKey: String,
    val label: String,
    val rank: Int
) : StorageKeyEnum {
    HIGH("high", "High", 0),
    NORMAL("normal", "Normal", 1),
    LOW("low", "Low", 2);

    companion object {
        fun fromStorageKey(key: String?): SmartHubDedupPriority = enumFromStorageKey(key, NORMAL)
    }
}

@Immutable
data class SmartHubItemContainer(
    val id: String,
    val title: String,
    val enabled: Boolean = true,
    val sources: List<SmartHubContainerSource> = listOf(SmartHubContainerSource.PINNED),
    val style: SmartHubContainerStyle = SmartHubContainerStyle.GRID,
    val columns: Int = SmartHubContainerConfig.DEFAULT_COLUMNS,
    val maxItems: Int = SmartHubContainerConfig.DEFAULT_MAX_ITEMS,
    val showHeader: Boolean = true,
    val manualItemTokens: List<String> = emptyList(),
    val sortMode: SmartHubContainerSortMode = SmartHubContainerSortMode.SOURCE_ORDER,
    val customItemOrder: List<String> = emptyList(),
    val excludeShownAbove: Boolean = false,
    val excludedContainerIds: List<String> = emptyList(),
    val excludedSources: List<SmartHubContainerSource> = emptyList(),
    val excludeHomeApps: Boolean = false,
    val excludeFolderItems: Boolean = false,
    val excludedItemTokens: List<String> = emptyList(),
    val chipSizePercent: Int? = null,
    val chipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val sourceMaxItems: Map<SmartHubContainerSource, Int> = emptyMap(),
    val sourceFolderIds: List<String> = emptyList(),
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val pinPosition: SmartHubPinPosition = if (pinnedAtTop) SmartHubPinPosition.TOP else SmartHubPinPosition.NONE,
    val stripRows: Int = SmartHubContainerConfig.DEFAULT_STRIP_ROWS,
    val newlyInstalledDays: Int = NewlyInstalledConfig.DEFAULT_WINDOW_DAYS,
    val includeApps: Boolean = true,
    val includeShortcuts: Boolean = true,
    val includeContacts: Boolean = true,
    val includeFolders: Boolean = true,
    val includeSmartFolders: Boolean = true
) {
    val hasAnyExclusion: Boolean
        get() = excludeShownAbove ||
            excludedContainerIds.isNotEmpty() ||
            excludedSources.isNotEmpty() ||
            excludeHomeApps ||
            excludeFolderItems ||
            excludedItemTokens.isNotEmpty()

    val hasTypeFilter: Boolean
        get() = !includeApps || !includeShortcuts || !includeContacts || !includeFolders

    val effectivePinPosition: SmartHubPinPosition
        get() = when {
            pinPosition != SmartHubPinPosition.NONE -> pinPosition
            pinnedAtTop -> SmartHubPinPosition.TOP
            else -> SmartHubPinPosition.NONE
        }
}

object SmartHubSectionKeys {
    const val WEATHER_CALENDAR = "builtin:weather_calendar"
    const val NOTIFICATIONS = "builtin:notifications"
    const val APP_DRAWER = "builtin:app_drawer"
    const val BUILTIN_WIDGET_PREFIX = "builtin_widget:"
    const val CONTAINER_PREFIX = "container:"
    const val WIDGET_PREFIX = "widget:"

    fun forBuiltin(id: String): String = "$BUILTIN_WIDGET_PREFIX$id"
    fun forContainer(id: String): String = "$CONTAINER_PREFIX$id"
    fun forWidget(id: String): String = "$WIDGET_PREFIX$id"

    fun builtinIdFrom(token: String): String? =
        if (token.startsWith(BUILTIN_WIDGET_PREFIX)) token.removePrefix(BUILTIN_WIDGET_PREFIX).takeIf { it.isNotBlank() } else null

    fun containerIdFrom(token: String): String? =
        if (token.startsWith(CONTAINER_PREFIX)) token.removePrefix(CONTAINER_PREFIX).takeIf { it.isNotBlank() } else null

    fun widgetIdFrom(token: String): String? =
        if (token.startsWith(WIDGET_PREFIX)) token.removePrefix(WIDGET_PREFIX).takeIf { it.isNotBlank() } else null

    fun sanitizeOrder(
        rawOrder: List<String>,
        containerIds: List<String>,
        widgetIds: List<String>,
        builtinIds: List<String> = emptyList()
    ): List<String> {
        val validBuiltins = builtinIds.toSet()
        val validContainers = containerIds.toSet()
        val validWidgets = widgetIds.toSet()
        val result = LinkedHashSet<String>()
        rawOrder.forEach { token ->
            when {
                builtinIdFrom(token)?.let { it in validBuiltins } == true -> result.add(token)
                containerIdFrom(token)?.let { it in validContainers } == true -> result.add(token)
                widgetIdFrom(token)?.let { it in validWidgets } == true -> result.add(token)
            }
        }
        builtinIds.forEach { result.add(forBuiltin(it)) }
        containerIds.forEach { result.add(forContainer(it)) }
        widgetIds.forEach { result.add(forWidget(it)) }
        return result.toList()
    }
}

object SmartHubCanvasConfig {
    const val SUBGRID_SCALE = HomeGridConfig.SUBGRID_SCALE // 2 sub-units per full grid cell (0.5-cell precision)

    const val DEFAULT_COLUMNS = 4
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 6

    const val DEFAULT_ROWS = 4
    const val MIN_ROWS = 2
    const val MAX_ROWS = 12

    const val DEFAULT_CELL_HEIGHT_DP = 76
    const val MIN_WIDGET_SUB_SPAN = SUBGRID_SCALE
}

@Immutable
data class SmartHubCanvasIconItem(
    val id: String,
    val token: String,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE
) {
    fun gridRect(): GridRect = GridRect(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
}

@Immutable
data class SmartHubWidgetSlot(
    val id: String,
    val label: String,
    val appWidgetId: Int,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2
) {
    fun gridRect(): GridRect = GridRect(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
}

@Immutable
data class SmartHubWidget(
    val id: String,
    val title: String,
    val slots: List<SmartHubWidgetSlot> = emptyList(),
    val removePadding: Boolean? = null,
    val enabled: Boolean = true,
    val showHeader: Boolean = true,
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val dynamicCanvasHeight: Boolean = true,
    val gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
    val gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
    val canvasIcons: List<SmartHubCanvasIconItem> = emptyList()
) {
    val subColumns: Int
        get() = gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS) *
            SmartHubCanvasConfig.SUBGRID_SCALE

    val subRows: Int
        get() = gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS) *
            SmartHubCanvasConfig.SUBGRID_SCALE

    val occupiedSubRows: Int
        get() = (slots.map { it.row + it.rowSpan } + canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
}

object NotificationRuleDefaults {
    const val DEFAULT_HIGHLIGHT_COLOR_ARGB: Int = 0xFFF59E0B.toInt()
    const val DEFAULT_SNOOZE_MINUTES: Int = 15
    const val MIN_SNOOZE_MINUTES: Int = 5
    const val MAX_SNOOZE_MINUTES: Int = 240
}

@Immutable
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
    val actionIncludeInSmartHub: Boolean = false,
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
        get() = actionIncludeInSmartHub ||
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
