package com.anu.launcher.data

import com.anu.launcher.model.NewlyInstalledConfig

import com.anu.launcher.model.SmartHubDedupPriority

import com.anu.launcher.model.SmartHubDedupScope

import com.anu.launcher.model.SmartHubPinPosition

import com.anu.launcher.model.BuiltinWidgetType

import com.anu.launcher.model.BuiltinWidgetConfig

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.SmartHubContainerConfig
import com.anu.launcher.model.SmartHubContainerSource
import com.anu.launcher.model.SmartHubContainerSortMode
import com.anu.launcher.model.SmartHubContainerStyle
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubCanvasIconItem
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.model.SmartHubWidgetSlot

internal fun parseHomePagesJson(
    pagesArray: JSONArray?,
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: Map<String, PinnedShortcut>,
    contactsMap: Map<String, CachedContact>,
    settings: LauncherSettings
): List<HomePage> {
    return if (pagesArray != null && pagesArray.length() > 0) {
        buildList {
            for (p in 0 until pagesArray.length()) {
                val pageObj = pagesArray.optJSONObject(p) ?: continue
                val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val verticalScrollEnabled = pageObj.optBoolean("verticalScrollEnabled", false)
                val itemsArr = pageObj.optJSONArray("items") ?: JSONArray()
                add(
                    HomePage(
                        id = pageId,
                        items = parseHomeItemsJson(itemsArr, foldersMap, shortcutsMap, contactsMap, settings, verticalScrollEnabled),
                        verticalScrollEnabled = verticalScrollEnabled
                    )
                )
            }
        }
    } else {
        emptyList()
    }.ifEmpty {
        listOf(HomePage(id = "page_default"))
    }
}

private fun parseHomeItemsJson(
    arr: JSONArray,
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: Map<String, PinnedShortcut>,
    contactsMap: Map<String, CachedContact>,
    settings: LauncherSettings,
    verticalScrollEnabled: Boolean = false
): List<HomeItem> {
    val subCols = settings.subColumns
    val subRows = if (verticalScrollEnabled) {
        maxOf(settings.subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
    } else {
        settings.subRows
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    val placed = mutableListOf<HomeItem>()
    val occupied = mutableListOf<GridRect>()

    fun allocateRect(
        requestedCol: Int?,
        requestedRow: Int?,
        colSpan: Int,
        rowSpan: Int
    ): GridRect {
        val cSpan = colSpan.coerceIn(1, subCols)
        val rSpan = rowSpan.coerceIn(1, subRows)
        if (requestedCol != null && requestedRow != null) {
            val c = requestedCol.coerceIn(0, subCols - cSpan)
            val r = requestedRow.coerceIn(0, subRows - rSpan)
            val candidate = GridRect(c, r, cSpan, rSpan)
            if (occupied.none { it.overlaps(candidate) }) {
                occupied.add(candidate)
                return candidate
            }
        }
        // Prefer whole-cell aligned free slots first, then any sub-grid free slot
        for (step in listOf(HomeGridConfig.SUBGRID_SCALE, 1)) {
            var r = 0
            while (r <= subRows - rSpan) {
                var c = 0
                while (c <= subCols - cSpan) {
                    val candidate = GridRect(c, r, cSpan, rSpan)
                    if (occupied.none { it.overlaps(candidate) }) {
                        occupied.add(candidate)
                        return candidate
                    }
                    c += step
                }
                r += step
            }
        }
        val fallback = GridRect(0, 0, cSpan, rSpan)
        occupied.add(fallback)
        return fallback
    }

    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id")
        if (id.isBlank()) continue
        val reqCol = if (obj.has("col")) obj.optInt("col") else null
        val reqRow = if (obj.has("row")) obj.optInt("row") else null

        when (obj.optString("type")) {
            "app" -> {
                val appKey = obj.optString("appKey")
                if (appKey.isNotBlank()) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(HomeItem.AppShortcut(id = id, appKey = appKey, col = rect.col, row = rect.row))
                }
            }
            "folder" -> {
                val folderId = obj.optString("folderId")
                if (folderId in foldersMap || SmartFolders.isSmartFolder(folderId)) {
                    val colSpan = obj.optInt("colSpan", iconSpan).coerceIn(iconSpan, subCols)
                    val rowSpan = obj.optInt("rowSpan", iconSpan).coerceIn(iconSpan, subRows)
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    placed.add(
                        HomeItem.FolderRef(
                            id = id,
                            folderId = folderId,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan
                        )
                    )
                }
            }
            "widget" -> {
                val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                val providerComponent = obj.optString("providerComponent").takeIf { it.isNotBlank() }
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(1, subCols)
                val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, subRows)

                val removePadding = obj.optBooleanOrNull("removePadding")
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    placed.add(
                        HomeItem.Widget(
                            id = id,
                            appWidgetId = appWidgetId,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            providerComponent = providerComponent,
                            removePadding = removePadding
                        )
                    )
                }
            }
            "smart_hub" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                val containerIdsOv = obj.optStringListOrNull("enabledContainerIdsOverride")
                val hideBgOv = obj.optBooleanOrNull("hideBackgroundOverride")
                val blurBgOv = obj.optBooleanOrNull("blurBackgroundOverride")
                val hubWidgetIdsOv = obj.optStringListOrNull("enabledHubWidgetIdsOverride")
                val builtinIdsOv = obj.optStringListOrNull("enabledBuiltinIdsOverride")
                val sectionOrderOv = obj.optStringListOrNull("sectionOrderOverride")
                val hideHomeItems = obj.optBoolean("hideHomeItems", false)
                val excludeEarlierHubs = obj.optBoolean("excludeItemsFromEarlierHubs", false)
                val disabledSectionTokens = obj.optStringListOrNull("disabledSectionTokens")?.toSet().orEmpty()
                placed.add(
                    HomeItem.SmartHub(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        hideBackgroundOverride = hideBgOv,
                        blurBackgroundOverride = blurBgOv,
                        enabledContainerIdsOverride = containerIdsOv,
                        enabledHubWidgetIdsOverride = hubWidgetIdsOv,
                        sectionOrderOverride = sectionOrderOv,
                        enabledBuiltinIdsOverride = builtinIdsOv,
                        hideHomeItems = hideHomeItems,
                        excludeItemsFromEarlierHubs = excludeEarlierHubs,
                        dedupScope = obj.optStringOrNull("dedupScope")
                            ?.let { SmartHubDedupScope.fromStorageKey(it) }
                            ?: if (excludeEarlierHubs) SmartHubDedupScope.SAME_PAGE else SmartHubDedupScope.OFF,
                        dedupPriority = obj.optStringOrNull("dedupPriority")
                            ?.let { SmartHubDedupPriority.fromStorageKey(it) }
                            ?: SmartHubDedupPriority.NORMAL,
                        disabledSectionTokens = disabledSectionTokens
                    )
                )
            }
            "builtin_widget" -> {
                val bType = BuiltinWidgetType.fromStorageKeyOrNull(obj.optString("builtinType"))
                if (bType != null) {
                    val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                    val rowSpan = obj.optInt("rowSpan", bType.defaultHomeRowSpan).coerceIn(2, subRows)
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    val title = obj.optString("title").trim().ifEmpty { bType.defaultTitle }
                    placed.add(
                        HomeItem.BuiltinWidget(
                            id = id,
                            type = bType,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            title = title,
                            showHeaderOverride = obj.optBooleanOrNull("showHeaderOverride"),
                            hideBackgroundOverride = obj.optBooleanOrNull("hideBackgroundOverride"),
                            config = parseBuiltinWidgetConfigJson(bType, obj.optJSONObject("config"))
                        )
                    )
                }
            }
            "weather_calendar_widget" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", BuiltinWidgetType.WEATHER_CALENDAR.defaultHomeRowSpan).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                placed.add(
                    HomeItem.BuiltinWidget(
                        id = id,
                        type = BuiltinWidgetType.WEATHER_CALENDAR,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        config = BuiltinWidgetConfig.WeatherCalendar(
                            showWeatherOverride = obj.optBooleanOrNull("showWeatherOverride"),
                            showCalendarOverride = obj.optBooleanOrNull("showCalendarOverride")
                        )
                    )
                )
            }
            "notifications_widget" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", BuiltinWidgetType.NOTIFICATIONS.defaultHomeRowSpan).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                val maxVisOv = obj.optIntOrNull("maxVisibleCountOverride")
                    ?.coerceIn(NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT, NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT)
                placed.add(
                    HomeItem.BuiltinWidget(
                        id = id,
                        type = BuiltinWidgetType.NOTIFICATIONS,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        showHeaderOverride = obj.optBooleanOrNull("showHeaderOverride"),
                        hideBackgroundOverride = obj.optBooleanOrNull("hideBackgroundOverride"),
                        config = BuiltinWidgetConfig.Notifications(
                            groupNotificationsOverride = obj.optBooleanOrNull("groupNotificationsOverride"),
                            maxVisibleCountOverride = maxVisOv,
                            includePackagesOverride = obj.optStringListOrNull("notificationIncludePackagesOverride"),
                            excludePackagesOverride = obj.optStringListOrNull("notificationExcludePackagesOverride")
                        )
                    )
                )
            }
            "app_drawer_widget" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", BuiltinWidgetType.APP_DRAWER.defaultHomeRowSpan).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                placed.add(
                    HomeItem.BuiltinWidget(
                        id = id,
                        type = BuiltinWidgetType.APP_DRAWER,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        config = parseBuiltinWidgetConfigJson(BuiltinWidgetType.APP_DRAWER, obj)
                    )
                )
            }
            "shortcut" -> {
                val shortcutId = obj.optString("shortcutId")
                if (shortcutId in shortcutsMap) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(
                        HomeItem.PinnedShortcutRef(
                            id = id,
                            shortcutId = shortcutId,
                            col = rect.col,
                            row = rect.row
                        )
                    )
                }
            }
            "contact" -> {
                val lookupKey = obj.optString("lookupKey")
                if (lookupKey in contactsMap) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(
                        HomeItem.ContactRef(
                            id = id,
                            lookupKey = lookupKey,
                            col = rect.col,
                            row = rect.row
                        )
                    )
                }
            }
        }
    }
    return placed
}

internal fun homePagesToJson(
    pages: List<HomePage>,
    resolveProvider: ((Int) -> String?)?
): JSONArray {
    val pagesArray = JSONArray()
    pages.forEach { page ->
        val pageObj = JSONObject()
        pageObj.put("id", page.id)
        if (page.verticalScrollEnabled) {
            pageObj.put("verticalScrollEnabled", true)
        }
        val itemsArray = JSONArray()
        page.items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("col", item.col)
            obj.put("row", item.row)
            when (item) {
                is HomeItem.AppShortcut -> {
                    obj.put("type", "app")
                    obj.put("appKey", item.appKey)
                }
                is HomeItem.FolderRef -> {
                    obj.put("type", "folder")
                    obj.put("folderId", item.folderId)
                    if (item.colSpan != HomeGridConfig.SUBGRID_SCALE) {
                        obj.put("colSpan", item.colSpan)
                    }
                    if (item.rowSpan != HomeGridConfig.SUBGRID_SCALE) {
                        obj.put("rowSpan", item.rowSpan)
                    }
                }
                is HomeItem.Widget -> {
                    val provider = item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId)
                    obj.put("type", "widget")
                    obj.put("appWidgetId", item.appWidgetId)
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
                    if (!provider.isNullOrBlank()) {
                        obj.put("providerComponent", provider)
                    }
                    if (item.removePadding != null) {
                        obj.put("removePadding", item.removePadding)
                    }
                }
                is HomeItem.SmartHub -> {
                    obj.put("type", "smart_hub")
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
                    if (item.hideBackgroundOverride != null) obj.put("hideBackgroundOverride", item.hideBackgroundOverride)
                    if (item.blurBackgroundOverride != null) obj.put("blurBackgroundOverride", item.blurBackgroundOverride)
                    if (item.enabledContainerIdsOverride != null) obj.put("enabledContainerIdsOverride", JSONArray(item.enabledContainerIdsOverride))
                    if (item.enabledHubWidgetIdsOverride != null) obj.put("enabledHubWidgetIdsOverride", JSONArray(item.enabledHubWidgetIdsOverride))
                    if (item.enabledBuiltinIdsOverride != null) obj.put("enabledBuiltinIdsOverride", JSONArray(item.enabledBuiltinIdsOverride))
                    if (item.sectionOrderOverride != null) obj.put("sectionOrderOverride", JSONArray(item.sectionOrderOverride))
                    if (item.hideHomeItems) obj.put("hideHomeItems", true)
                    val effDedupScope = item.effectiveDedupScope
                    if (effDedupScope != SmartHubDedupScope.OFF) {
                        obj.put("excludeItemsFromEarlierHubs", true)
                        obj.put("dedupScope", effDedupScope.storageKey)
                    }
                    if (item.dedupPriority != SmartHubDedupPriority.NORMAL) {
                        obj.put("dedupPriority", item.dedupPriority.storageKey)
                    }
                    if (item.disabledSectionTokens.isNotEmpty()) {
                        obj.put("disabledSectionTokens", JSONArray(item.disabledSectionTokens.toList()))
                    }
                }
                is HomeItem.BuiltinWidget -> {
                    obj.put("type", "builtin_widget")
                    obj.put("builtinType", item.type.storageKey)
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
                    if (item.title.isNotBlank() && item.title != item.type.defaultTitle) {
                        obj.put("title", item.title)
                    }
                    if (item.showHeaderOverride != null) obj.put("showHeaderOverride", item.showHeaderOverride)
                    if (item.hideBackgroundOverride != null) obj.put("hideBackgroundOverride", item.hideBackgroundOverride)
                    val cfgObj = builtinWidgetConfigToJson(item.config)
                    if (cfgObj.length() > 0) obj.put("config", cfgObj)
                }
                is HomeItem.PinnedShortcutRef -> {
                    obj.put("type", "shortcut")
                    obj.put("shortcutId", item.shortcutId)
                }
                is HomeItem.ContactRef -> {
                    obj.put("type", "contact")
                    obj.put("lookupKey", item.lookupKey)
                }
            }
            itemsArray.put(obj)
        }
        pageObj.put("items", itemsArray)
        pagesArray.put(pageObj)
    }
    return pagesArray
}

internal fun parseNotificationRulesJson(arr: JSONArray?): List<NotificationRule> {
    return buildList {
        val rulesArr = arr ?: return emptyList()
        for (i in 0 until rulesArr.length()) {
            val obj = rulesArr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val name = obj.optString("name").ifBlank { "Rule" }
            val parsedPkgs = obj.optNonBlankStringList("packageNames")
            val parsedLabels = obj.optNonBlankStringList("appLabels", distinct = false)
            add(
                NotificationRule(
                    id = id,
                    name = name,
                    enabled = obj.optBoolean("enabled", true),
                    packageNames = parsedPkgs,
                    appLabels = parsedLabels,
                    titleMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("titleMatchMode")),
                    titlePattern = obj.optString("titlePattern", ""),
                    textMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("textMatchMode")),
                    textPattern = obj.optString("textPattern", ""),
                    flagFilter = NotificationFlagFilter.fromStorageKey(obj.optString("flagFilter")),
                    categoryFilter = NotificationCategoryFilter.fromStorageKey(obj.optString("categoryFilter")),
                    timeWindowEnabled = obj.optBoolean("timeWindowEnabled", false),
                    startMinuteOfDay = obj.optInt("startMinuteOfDay", 9 * 60).coerceIn(0, 1439),
                    endMinuteOfDay = obj.optInt("endMinuteOfDay", 18 * 60).coerceIn(0, 1439),
                    actionIncludeInSmartHub = obj.optBoolean("actionIncludeInSmartHub", false),
                    actionPinToTop = obj.optBoolean("actionPinToTop", false),
                    actionHighlight = obj.optBoolean("actionHighlight", false),
                    highlightColorArgb = obj.optInt("highlightColorArgb", NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB),
                    actionAutoCopyOtp = obj.optBoolean("actionAutoCopyOtp", false),
                    actionAutoTap = obj.optBoolean("actionAutoTap", false),
                    autoTapActionQuery = obj.optString("autoTapActionQuery", ""),
                    actionSnooze = obj.optBoolean("actionSnooze", false),
                    snoozeDurationMinutes = obj.optInt(
                        "snoozeDurationMinutes",
                        NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES
                    ).coerceIn(NotificationRuleDefaults.MIN_SNOOZE_MINUTES, NotificationRuleDefaults.MAX_SNOOZE_MINUTES),
                    actionAutoDismiss = obj.optBoolean("actionAutoDismiss", false),
                    actionSkipHistory = obj.optBoolean("actionSkipHistory", false)
                )
            )
        }
    }
}

internal fun notificationRulesToJson(rules: List<NotificationRule>): JSONArray {
    val rulesArr = JSONArray()
    rules.forEach { rule ->
        val rObj = JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("enabled", rule.enabled)
            val pkgs = rule.effectivePackageNames
            val labels = rule.effectiveAppLabels
            if (pkgs.isNotEmpty()) {
                put("packageNames", JSONArray(pkgs))
            }
            if (labels.isNotEmpty()) {
                put("appLabels", JSONArray(labels))
            }
            put("titleMatchMode", rule.titleMatchMode.storageKey)
            put("titlePattern", rule.titlePattern)
            put("textMatchMode", rule.textMatchMode.storageKey)
            put("textPattern", rule.textPattern)
            put("flagFilter", rule.flagFilter.storageKey)
            put("categoryFilter", rule.categoryFilter.storageKey)
            put("timeWindowEnabled", rule.timeWindowEnabled)
            put("startMinuteOfDay", rule.startMinuteOfDay)
            put("endMinuteOfDay", rule.endMinuteOfDay)
            put("actionIncludeInSmartHub", rule.actionIncludeInSmartHub)
            put("actionPinToTop", rule.actionPinToTop)
            put("actionHighlight", rule.actionHighlight)
            put("highlightColorArgb", rule.highlightColorArgb)
            put("actionAutoCopyOtp", rule.actionAutoCopyOtp)
            put("actionAutoTap", rule.actionAutoTap)
            put("autoTapActionQuery", rule.autoTapActionQuery)
            put("actionSnooze", rule.actionSnooze)
            put("snoozeDurationMinutes", rule.snoozeDurationMinutes)
            put("actionAutoDismiss", rule.actionAutoDismiss)
            put("actionSkipHistory", rule.actionSkipHistory)
        }
        rulesArr.put(rObj)
    }
    return rulesArr
}

internal fun parseSmartHubContainersJson(arr: JSONArray?): List<SmartHubItemContainer> {
    return buildList {
        val cArr = arr ?: return emptyList()
        for (i in 0 until cArr.length()) {
            val obj = cArr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val title = obj.optString("title").ifBlank { "Quick Items" }
            val sourcesArr = obj.optJSONArray("sources")
            val parsedSources = buildList {
                if (sourcesArr != null) {
                    for (j in 0 until sourcesArr.length()) {
                        SmartHubContainerSource.fromStorageKeyOrNull(sourcesArr.optString(j))?.let { add(it) }
                    }
                }
            }.distinct().ifEmpty { listOf(SmartHubContainerSource.PINNED) }
            add(
                SmartHubItemContainer(
                    id = id,
                    title = title,
                    enabled = obj.optBoolean("enabled", true),
                    sources = parsedSources,
                    style = SmartHubContainerStyle.fromStorageKey(obj.optString("style")),
                    columns = obj.optInt("columns", SmartHubContainerConfig.DEFAULT_COLUMNS)
                        .coerceIn(SmartHubContainerConfig.MIN_COLUMNS, SmartHubContainerConfig.MAX_COLUMNS),
                    maxItems = obj.optInt("maxItems", SmartHubContainerConfig.DEFAULT_MAX_ITEMS)
                        .coerceIn(SmartHubContainerConfig.MIN_MAX_ITEMS, SmartHubContainerConfig.MAX_MAX_ITEMS),
                    showHeader = obj.optBoolean("showHeader", true),
                    manualItemTokens = obj.optNonBlankStringList("manualItemTokens"),
                    sortMode = SmartHubContainerSortMode.fromStorageKey(obj.optString("sortMode")),
                    customItemOrder = obj.optNonBlankStringList("customItemOrder"),
                    excludeShownAbove = obj.optBoolean("excludeShownAbove", false),
                    excludedContainerIds = obj.optNonBlankStringList("excludedContainerIds").filter { it != id },
                    excludedSources = obj.optNonBlankStringList("excludedSources")
                        .mapNotNull { SmartHubContainerSource.fromStorageKeyOrNull(it) }
                        .distinct(),
                    excludeHomeApps = obj.optBoolean("excludeHomeApps", false),
                    excludeFolderItems = obj.optBoolean("excludeFolderItems", false),
                    excludedItemTokens = obj.optNonBlankStringList("excludedItemTokens"),
                    chipSizePercent = obj.optIntOrNull("chipSizePercent")
                        ?.let { CompactChipConfig.sanitizeSizePercent(it) },
                    chipColumns = CompactChipConfig.sanitizeColumns(
                        obj.optInt("chipColumns", CompactChipConfig.DEFAULT_COLUMNS)
                    ),
                    sourceMaxItems = run {
                        val smObj = obj.optJSONObject("sourceMaxItems")
                        if (smObj == null || parsedSources.size < 2) {
                            emptyMap()
                        } else {
                            val parsedMap = LinkedHashMap<SmartHubContainerSource, Int>()
                            val parsedSourceSet = parsedSources.toSet()
                            val keys = smObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val src = SmartHubContainerSource.fromStorageKeyOrNull(k)
                                if (src != null && src in parsedSourceSet) {
                                    parsedMap[src] = smObj.optInt(k, 0).coerceIn(
                                        0,
                                        SmartHubContainerConfig.MAX_MAX_ITEMS
                                    )
                                }
                            }
                            parsedMap
                        }
                    },
                    sourceFolderIds = obj.optNonBlankStringList("sourceFolderIds"),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    pinnedAtTop = run {
                        val rawPin = obj.optStringOrNull("pinPosition")?.let { SmartHubPinPosition.fromStorageKey(it) }
                        if (rawPin != null) rawPin == SmartHubPinPosition.TOP else obj.optBoolean("pinnedAtTop", false)
                    },
                    pinPosition = obj.optStringOrNull("pinPosition")
                        ?.let { SmartHubPinPosition.fromStorageKey(it) }
                        ?: if (obj.optBoolean("pinnedAtTop", false)) SmartHubPinPosition.TOP else SmartHubPinPosition.NONE,
                    stripRows = obj.optInt("stripRows", SmartHubContainerConfig.DEFAULT_STRIP_ROWS)
                        .coerceIn(SmartHubContainerConfig.MIN_STRIP_ROWS, SmartHubContainerConfig.MAX_STRIP_ROWS),
                    newlyInstalledDays = obj.optInt("newlyInstalledDays", NewlyInstalledConfig.DEFAULT_WINDOW_DAYS)
                        .coerceIn(NewlyInstalledConfig.MIN_WINDOW_DAYS, NewlyInstalledConfig.MAX_WINDOW_DAYS),
                    includeApps = obj.optBoolean("includeApps", true),
                    includeShortcuts = obj.optBoolean("includeShortcuts", true),
                    includeContacts = obj.optBoolean("includeContacts", true),
                    includeFolders = obj.optBoolean("includeFolders", true),
                    includeSmartFolders = obj.optBoolean("includeSmartFolders", true)
                )
            )
        }
    }

}

internal fun smartHubContainersToJson(containers: List<SmartHubItemContainer>): JSONArray {
    val containersArr = JSONArray()
    containers.forEach { container ->
        val cObj = JSONObject().apply {
            put("id", container.id)
            put("title", container.title)
            put("enabled", container.enabled)
            put("sources", JSONArray(container.sources.map { it.storageKey }))
            put("style", container.style.storageKey)
            put("columns", container.columns)
            put("maxItems", container.maxItems)
            put("showHeader", container.showHeader)
            if (container.manualItemTokens.isNotEmpty()) {
                put("manualItemTokens", JSONArray(container.manualItemTokens))
            }
            if (container.sortMode != SmartHubContainerSortMode.SOURCE_ORDER) {
                put("sortMode", container.sortMode.storageKey)
            }
            if (container.customItemOrder.isNotEmpty()) {
                put("customItemOrder", JSONArray(container.customItemOrder))
            }
            if (container.excludeShownAbove) {
                put("excludeShownAbove", true)
            }
            if (container.excludedContainerIds.isNotEmpty()) {
                put("excludedContainerIds", JSONArray(container.excludedContainerIds))
            }
            if (container.excludedSources.isNotEmpty()) {
                put("excludedSources", JSONArray(container.excludedSources.map { it.storageKey }))
            }
            if (container.excludeHomeApps) {
                put("excludeHomeApps", true)
            }
            if (container.excludeFolderItems) {
                put("excludeFolderItems", true)
            }
            if (container.excludedItemTokens.isNotEmpty()) {
                put("excludedItemTokens", JSONArray(container.excludedItemTokens))
            }
            container.chipSizePercent?.let {
                put("chipSizePercent", CompactChipConfig.sanitizeSizePercent(it))
            }
            if (container.chipColumns != CompactChipConfig.DEFAULT_COLUMNS) {
                put("chipColumns", CompactChipConfig.sanitizeColumns(container.chipColumns))
            }
            if (container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()) {
                val smObj = JSONObject()
                container.sources.forEach { src ->
                    container.sourceMaxItems[src]?.let { quota ->
                        smObj.put(
                            src.storageKey,
                            quota.coerceIn(0, SmartHubContainerConfig.MAX_MAX_ITEMS)
                        )
                    }
                }
                if (smObj.length() > 0) {
                    put("sourceMaxItems", smObj)
                }
            }
            if (container.sourceFolderIds.isNotEmpty()) {
                put("sourceFolderIds", JSONArray(container.sourceFolderIds))
            }
            if (container.autoCollapse) {
                put("autoCollapse", true)
            }
            val effPin = container.effectivePinPosition
            if (effPin == SmartHubPinPosition.TOP) {
                put("pinnedAtTop", true)
            }
            if (effPin != SmartHubPinPosition.NONE) {
                put("pinPosition", effPin.storageKey)
            }
            if (container.stripRows != SmartHubContainerConfig.DEFAULT_STRIP_ROWS) {
                put("stripRows", container.stripRows.coerceIn(SmartHubContainerConfig.MIN_STRIP_ROWS, SmartHubContainerConfig.MAX_STRIP_ROWS))
            }
            if (container.newlyInstalledDays != NewlyInstalledConfig.DEFAULT_WINDOW_DAYS) {
                put("newlyInstalledDays", container.newlyInstalledDays.coerceIn(NewlyInstalledConfig.MIN_WINDOW_DAYS, NewlyInstalledConfig.MAX_WINDOW_DAYS))
            }
            if (!container.includeApps) {
                put("includeApps", false)
            }
            if (!container.includeShortcuts) {
                put("includeShortcuts", false)
            }
            if (!container.includeContacts) {
                put("includeContacts", false)
            }
            if (!container.includeFolders) {
                put("includeFolders", false)
            }
            if (!container.includeSmartFolders) {
                put("includeSmartFolders", false)
            }
        }
        containersArr.put(cObj)
    }
    return containersArr
}

internal fun parseSmartHubWidgetsJson(arr: JSONArray?): List<SmartHubWidget> {
    return buildList {
        val wArr = arr ?: return emptyList()
        for (i in 0 until wArr.length()) {
            val obj = wArr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val dynamicCanvasHeight = obj.optBoolean("dynamicCanvasHeight", true)
            val gridColumns = obj.optInt("gridColumns", SmartHubCanvasConfig.DEFAULT_COLUMNS)
                .coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
            val gridRows = obj.optInt("gridRows", SmartHubCanvasConfig.DEFAULT_ROWS)
                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
            val maxSubCols = gridColumns * SmartHubCanvasConfig.SUBGRID_SCALE
            val maxSubRows = gridRows * SmartHubCanvasConfig.SUBGRID_SCALE

            val slotsArr = obj.optJSONArray("slots")
            val parsedSlots = buildList {
                if (slotsArr != null) {
                    for (j in 0 until slotsArr.length()) {
                        val sObj = slotsArr.optJSONObject(j) ?: continue
                        val appWidgetId = sObj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                        val providerComponent = sObj.optString("providerComponent").takeIf { it.isNotBlank() }
                        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && providerComponent == null) continue
                        val slotId = sObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                        val label = sObj.optString("label").ifBlank {
                            providerComponent?.substringAfterLast('/')?.substringAfterLast('.') ?: "Widget"
                        }
                        val slotRemovePadding = sObj.optBooleanOrNull("removePadding")
                        val cSpan = sObj.optInt("colSpan", SmartHubCanvasConfig.SUBGRID_SCALE * 2)
                            .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubCols)
                        val rSpan = sObj.optInt("rowSpan", SmartHubCanvasConfig.SUBGRID_SCALE * 2)
                            .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubRows)
                        val c = sObj.optInt("col", 0).coerceIn(0, (maxSubCols - cSpan).coerceAtLeast(0))
                        val r = sObj.optInt("row", 0).coerceIn(0, (maxSubRows - rSpan).coerceAtLeast(0))
                        add(
                            SmartHubWidgetSlot(
                                id = slotId,
                                label = label,
                                appWidgetId = appWidgetId,
                                providerComponent = providerComponent,
                                removePadding = slotRemovePadding,
                                col = c,
                                row = r,
                                colSpan = cSpan,
                                rowSpan = rSpan
                            )
                        )
                    }
                }
            }
            val parsedIcons = buildList {
                val iconsArr = obj.optJSONArray("canvasIcons")
                if (iconsArr != null) {
                    for (k in 0 until iconsArr.length()) {
                        val iObj = iconsArr.optJSONObject(k) ?: continue
                        val token = iObj.optString("token").trim()
                        if (token.isBlank()) continue
                        val iconId = iObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                        val cSpan = iObj.optInt("colSpan", SmartHubCanvasConfig.SUBGRID_SCALE)
                            .coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, maxSubCols)
                        val rSpan = iObj.optInt("rowSpan", SmartHubCanvasConfig.SUBGRID_SCALE)
                            .coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, maxSubRows)
                        val c = iObj.optInt("col", 0).coerceIn(0, (maxSubCols - cSpan).coerceAtLeast(0))
                        val r = iObj.optInt("row", 0).coerceIn(0, (maxSubRows - rSpan).coerceAtLeast(0))
                        add(
                            SmartHubCanvasIconItem(
                                id = iconId,
                                token = token,
                                col = c,
                                row = r,
                                colSpan = cSpan,
                                rowSpan = rSpan
                            )
                        )
                    }
                }
            }
            val title = obj.optString("title").ifBlank { "Canvas" }
            val removePadding = obj.optBooleanOrNull("removePadding")
            add(
                SmartHubWidget(
                    id = id,
                    title = title,
                    slots = parsedSlots,
                    removePadding = removePadding,
                    enabled = obj.optBoolean("enabled", true),
                    showHeader = obj.optBoolean("showHeader", true),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    pinnedAtTop = obj.optBoolean("pinnedAtTop", false),
                    dynamicCanvasHeight = dynamicCanvasHeight,
                    gridColumns = gridColumns,
                    gridRows = gridRows,
                    canvasIcons = parsedIcons
                )
            )
        }
    }
}

internal fun smartHubWidgetsToJson(
    widgets: List<SmartHubWidget>,
    resolveProvider: ((Int) -> String?)?
): JSONArray {
    val arr = JSONArray()
    widgets.forEach { w ->
        val slotsArr = JSONArray()
        w.slots.forEach { slot ->
            val provider = slot.providerComponent ?: resolveProvider?.invoke(slot.appWidgetId)
            val sObj = JSONObject().apply {
                put("id", slot.id)
                put("label", slot.label)
                put("appWidgetId", slot.appWidgetId)
                if (!provider.isNullOrBlank()) {
                    put("providerComponent", provider)
                }
                if (slot.removePadding != null) {
                    put("removePadding", slot.removePadding)
                }
                put("col", slot.col)
                put("row", slot.row)
                put("colSpan", slot.colSpan)
                put("rowSpan", slot.rowSpan)
            }
            slotsArr.put(sObj)
        }
        val obj = JSONObject().apply {
            put("id", w.id)
            put("title", w.title)
            put("slots", slotsArr)
            if (w.removePadding != null) {
                put("removePadding", w.removePadding)
            }
            put("enabled", w.enabled)
            put("showHeader", w.showHeader)
            if (w.autoCollapse) {
                put("autoCollapse", true)
            }
            if (w.pinnedAtTop) {
                put("pinnedAtTop", true)
            }
            put("dynamicCanvasHeight", w.dynamicCanvasHeight)
            put("gridColumns", w.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS))
            put("gridRows", w.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS))
            if (w.canvasIcons.isNotEmpty()) {
                val iconsArr = JSONArray()
                w.canvasIcons.forEach { icon ->
                    iconsArr.put(
                        JSONObject().apply {
                            put("id", icon.id)
                            put("token", icon.token)
                            put("col", icon.col)
                            put("row", icon.row)
                            put("colSpan", icon.colSpan)
                            put("rowSpan", icon.rowSpan)
                        }
                    )
                }
                put("canvasIcons", iconsArr)
            }
        }
        arr.put(obj)
    }
    return arr
}
