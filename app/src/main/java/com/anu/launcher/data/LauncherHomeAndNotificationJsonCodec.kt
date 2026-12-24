package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ItemsWidgetDefaults
import com.anu.launcher.model.ItemsWidgetSortMode
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.ItemsWidgetStyle
import com.anu.launcher.model.ItemsWidgetConfig
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private fun seedDefaultHomeWidgets(settings: LauncherSettings): List<HomeItem> {
    val subCols = settings.subColumns
    val subRows = settings.subRows
    val wSpan = (4 * HomeGridConfig.SUBGRID_SCALE).coerceIn(3.coerceAtMost(subCols), subCols)
    val wcRows = BuiltinWidgetType.WEATHER_CALENDAR.defaultHomeRowSpan.coerceIn(2.coerceAtMost(subRows), subRows)
    val items = mutableListOf<HomeItem>(
        HomeItem.BuiltinWidget(
            id = UUID.randomUUID().toString(),
            type = BuiltinWidgetType.WEATHER_CALENDAR,
            col = 0,
            row = 0,
            colSpan = wSpan,
            rowSpan = wcRows
        )
    )
    val remainingRows = (subRows - wcRows).coerceAtLeast(0)
    if (remainingRows >= 2) {
        val notifRows = BuiltinWidgetType.NOTIFICATIONS.defaultHomeRowSpan.coerceIn(2, remainingRows)
        items.add(
            HomeItem.BuiltinWidget(
                id = UUID.randomUUID().toString(),
                type = BuiltinWidgetType.NOTIFICATIONS,
                col = 0,
                row = wcRows,
                colSpan = wSpan,
                rowSpan = notifRows
            )
        )
    }
    return items
}

internal fun defaultItemsWidgetConfig(id: String = UUID.randomUUID().toString()): ItemsWidgetConfig =
    ItemsWidgetConfig(
        id = id,
        title = "Items",
        enabled = true,
        sources = listOf(ItemsWidgetSource.FREQUENT),
        style = ItemsWidgetStyle.HORIZONTAL_ROW,
        columns = 4,
        maxItems = 12,
        showHeader = false
    )

internal fun normalizeHomePages(
    pages: List<HomePage>,
    settings: LauncherSettings = LauncherSettings()
): List<HomePage> = pages.ifEmpty {
    listOf(HomePage(id = "page_default", items = seedDefaultHomeWidgets(settings)))
}

internal fun parseHomePagesJson(
    pagesArray: JSONArray?,
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: Map<String, PinnedShortcut>,
    contactsMap: Map<String, CachedContact>,
    settings: LauncherSettings
): List<HomePage> {
    if (pagesArray == null || pagesArray.length() == 0) {
        return normalizeHomePages(emptyList(), settings)
    }
    val parsed = pagesArray.mapObjects { pageObj ->
        val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
        val isLegacyMergedPage = pageObj.optString("mode") == "smart_hub"
        val itemsArr = pageObj.optJSONArray("items") ?: JSONArray()
        val verticalScrollEnabled = !isLegacyMergedPage && pageObj.optBoolean("verticalScrollEnabled", false)
        val removePadding = pageObj.optBoolean("removePadding", false)
        val parsedItems = parseHomeItemsJson(itemsArr, foldersMap, shortcutsMap, contactsMap, settings, verticalScrollEnabled)
        var hadLegacyMergedWidget = isLegacyMergedPage && parsedItems.isEmpty()
        if (!hadLegacyMergedWidget && parsedItems.isEmpty()) {
            itemsArr.forEachObject { itemObj ->
                if (itemObj.optString("type") == "smart_hub") hadLegacyMergedWidget = true
            }
        }
        HomePage(
            id = pageId,
            items = if (hadLegacyMergedWidget) seedDefaultHomeWidgets(settings) else parsedItems,
            verticalScrollEnabled = verticalScrollEnabled,
            removePadding = removePadding
        )
    }
    return normalizeHomePages(parsed, settings)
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
        rowSpan: Int,
        allowOverlap: Boolean = false
    ): GridRect {
        val cSpan = colSpan.coerceIn(1, subCols)
        val rSpan = rowSpan.coerceIn(1, subRows)
        if (requestedCol != null && requestedRow != null) {
            val candidate = GridRect(
                col = requestedCol.coerceIn(0, subCols - cSpan),
                row = requestedRow.coerceIn(0, subRows - rSpan),
                colSpan = cSpan,
                rowSpan = rSpan
            )
            if (allowOverlap || occupied.none { it.overlaps(candidate) }) {
                occupied.add(candidate)
                return candidate
            }
        }
        for (step in intArrayOf(HomeGridConfig.SUBGRID_SCALE, 1)) {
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
        return GridRect(0, 0, cSpan, rSpan).also(occupied::add)
    }

    arr.forEachObject { obj ->
        val id = obj.optString("id")
        if (id.isBlank()) return@forEachObject
        val reqCol = obj.optIntOrNull("col")
        val reqRow = obj.optIntOrNull("row")
        when (val type = obj.optString("type")) {
            "app" -> {
                val appKey = obj.optString("appKey")
                if (appKey.isNotBlank()) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan, allowOverlap = settings.allowOverlappingWidgets)
                    placed.add(HomeItem.AppShortcut(id = id, appKey = appKey, col = rect.col, row = rect.row))
                }
            }
            "folder" -> {
                val folderId = obj.optString("folderId")
                if (folderId in foldersMap || SmartFolders.isSmartFolder(folderId)) {
                    val rect = allocateRect(
                        reqCol,
                        reqRow,
                        obj.optInt("colSpan", iconSpan).coerceIn(iconSpan, subCols),
                        obj.optInt("rowSpan", iconSpan).coerceIn(iconSpan, subRows),
                        allowOverlap = settings.allowOverlappingWidgets
                    )
                    placed.add(HomeItem.FolderRef(id, folderId, rect.col, rect.row, rect.colSpan, rect.rowSpan))
                }
            }
            "widget" -> {
                val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                val providerComponent = obj.optStringOrNull("providerComponent")
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                    val rect = allocateRect(
                        reqCol,
                        reqRow,
                        obj.optInt("colSpan", subCols).coerceIn(1, subCols),
                        obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, subRows),
                        allowOverlap = settings.allowOverlappingWidgets
                    )
                    placed.add(
                        HomeItem.Widget(
                            id = id,
                            appWidgetId = appWidgetId,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            providerComponent = providerComponent,
                            removePadding = obj.optBooleanOrNull("removePadding"),
                            pinMode = HomeItemPinMode.fromStorageKey(obj.optString("pinMode"))
                        )
                    )
                }
            }
            "builtin_widget",
            "weather_calendar_widget",
            "notifications_widget" -> {
                val rawType = when (type) {
                    "weather_calendar_widget" -> BuiltinWidgetType.WEATHER_CALENDAR
                    "notifications_widget" -> BuiltinWidgetType.NOTIFICATIONS
                    else -> BuiltinWidgetType.fromStorageKeyOrNull(obj.optString("builtinType"))
                }
                if (
                    rawType == BuiltinWidgetType.WEATHER_CALENDAR ||
                    rawType == BuiltinWidgetType.NOTIFICATIONS ||
                    rawType == BuiltinWidgetType.ITEMS ||
                    rawType == BuiltinWidgetType.APP_DRAWER ||
                    rawType == BuiltinWidgetType.DOCK ||
                    rawType == BuiltinWidgetType.EMPTY
                ) {
                    val minC = when (rawType) {
                        BuiltinWidgetType.EMPTY -> 1
                        BuiltinWidgetType.APP_DRAWER -> 4.coerceAtMost(subCols)
                        else -> 2.coerceAtMost(subCols)
                    }
                    val minR = when (rawType) {
                        BuiltinWidgetType.EMPTY, BuiltinWidgetType.DOCK -> 1
                        BuiltinWidgetType.APP_DRAWER -> 4.coerceAtMost(subRows)
                        else -> 2.coerceAtMost(subRows)
                    }
                    val rect = allocateRect(
                        reqCol,
                        reqRow,
                        obj.optInt("colSpan", subCols).coerceIn(minC, subCols),
                        obj.optInt("rowSpan", rawType.defaultHomeRowSpan).coerceIn(minR, subRows),
                        allowOverlap = settings.allowOverlappingWidgets
                    )
                    val itemsCfg = if (rawType == BuiltinWidgetType.ITEMS) {
                        obj.optJSONObject("itemsConfig")?.let { ItemsWidgetConfigCodec.decode(it) }
                            ?: defaultItemsWidgetConfig(id)
                    } else {
                        null
                    }
                    placed.add(
                        HomeItem.BuiltinWidget(
                            id = id,
                            type = rawType,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            removePadding = obj.optBooleanOrNull("removePadding"),
                            pinMode = HomeItemPinMode.fromStorageKey(obj.optString("pinMode")),
                            itemsConfig = itemsCfg
                        )
                    )
                }
            }
            "shortcut" -> {
                val shortcutId = obj.optString("shortcutId")
                if (shortcutId in shortcutsMap) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan, allowOverlap = settings.allowOverlappingWidgets)
                    placed.add(HomeItem.PinnedShortcutRef(id, shortcutId, rect.col, rect.row))
                }
            }
            "contact" -> {
                val lookupKey = obj.optString("lookupKey")
                if (lookupKey in contactsMap) {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan, allowOverlap = settings.allowOverlappingWidgets)
                    placed.add(HomeItem.ContactRef(id, lookupKey, rect.col, rect.row))
                }
            }
            "smart_hub",
            "app_drawer_widget" -> Unit
        }
    }
    return placed
}

internal fun homePagesToJson(
    pages: List<HomePage>,
    resolveProvider: ((Int) -> String?)?
): JSONArray = pages.toJsonObjectArray { page ->
    put("id", page.id)
    putIfTrue("verticalScrollEnabled", page.verticalScrollEnabled)
    putIfTrue("removePadding", page.removePadding)
    put(
        "items",
        page.items.toJsonObjectArray { item ->
            put("id", item.id)
            put("col", item.col)
            put("row", item.row)
            when (item) {
                is HomeItem.AppShortcut -> {
                    put("type", "app")
                    put("appKey", item.appKey)
                }
                is HomeItem.FolderRef -> {
                    put("type", "folder")
                    put("folderId", item.folderId)
                    if (item.colSpan != HomeGridConfig.SUBGRID_SCALE) put("colSpan", item.colSpan)
                    if (item.rowSpan != HomeGridConfig.SUBGRID_SCALE) put("rowSpan", item.rowSpan)
                }
                is HomeItem.Widget -> {
                    put("type", "widget")
                    put("appWidgetId", item.appWidgetId)
                    put("colSpan", item.colSpan)
                    put("rowSpan", item.rowSpan)
                    putIfNotBlank("providerComponent", item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId))
                    putIfNotNull("removePadding", item.removePadding)
                    if (item.pinMode != HomeItemPinMode.NONE) put("pinMode", item.pinMode.storageKey)
                }
                is HomeItem.BuiltinWidget -> {
                    put("type", "builtin_widget")
                    put("builtinType", item.type.storageKey)
                    put("colSpan", item.colSpan)
                    put("rowSpan", item.rowSpan)
                    putIfNotNull("removePadding", item.removePadding)
                    if (item.pinMode != HomeItemPinMode.NONE) put("pinMode", item.pinMode.storageKey)
                    if (item.type == BuiltinWidgetType.ITEMS && item.itemsConfig != null) {
                        put("itemsConfig", ItemsWidgetConfigCodec.encode(item.itemsConfig))
                    }
                }
                is HomeItem.PinnedShortcutRef -> {
                    put("type", "shortcut")
                    put("shortcutId", item.shortcutId)
                }
                is HomeItem.ContactRef -> {
                    put("type", "contact")
                    put("lookupKey", item.lookupKey)
                }
            }
        }
    )
}

private val NotificationRuleCodec: JsonObjectCodec<NotificationRule> = jsonObjectCodec(
    defaults = { NotificationRule(id = UUID.randomUUID().toString(), name = "Rule") }
) {
    custom(
        read = { obj, acc ->
            acc.copy(
                id = obj.optString("id").ifBlank { acc.id },
                name = obj.optString("name").ifBlank { acc.name }
            )
        },
        write = { obj, v ->
            obj.put("id", v.id)
            obj.put("name", v.name)
        }
    )
    bool("enabled", { it.enabled }, { copy(enabled = it) })
    stringList("packageNames", { it.effectivePackageNames }, { copy(packageNames = it) }, distinct = true, omitIfEmpty = true)
    stringList("appLabels", { it.effectiveAppLabels }, { copy(appLabels = it) }, distinct = false, omitIfEmpty = true)
    enumField("titleMatchMode", { it.titleMatchMode }, { copy(titleMatchMode = it) }, NotificationTextMatchMode::fromStorageKey)
    string("titlePattern", { it.titlePattern }, { copy(titlePattern = it) })
    enumField("textMatchMode", { it.textMatchMode }, { copy(textMatchMode = it) }, NotificationTextMatchMode::fromStorageKey)
    string("textPattern", { it.textPattern }, { copy(textPattern = it) })
    enumField("flagFilter", { it.flagFilter }, { copy(flagFilter = it) }, NotificationFlagFilter::fromStorageKey)
    enumField("categoryFilter", { it.categoryFilter }, { copy(categoryFilter = it) }, NotificationCategoryFilter::fromStorageKey)
    bool("timeWindowEnabled", { it.timeWindowEnabled }, { copy(timeWindowEnabled = it) })
    int("startMinuteOfDay", { it.startMinuteOfDay }, { copy(startMinuteOfDay = it) }, 0, 1439)
    int("endMinuteOfDay", { it.endMinuteOfDay }, { copy(endMinuteOfDay = it) }, 0, 1439)
    custom(
        read = { obj, acc ->
            val inc = when {
                obj.has("actionIncludeInNotificationsWidget") -> obj.optBoolean("actionIncludeInNotificationsWidget", acc.actionIncludeInNotificationsWidget)
                obj.has("actionIncludeInSmartHub") -> obj.optBoolean("actionIncludeInSmartHub", acc.actionIncludeInNotificationsWidget)
                else -> acc.actionIncludeInNotificationsWidget
            }
            acc.copy(actionIncludeInNotificationsWidget = inc)
        },
        write = { obj, v -> obj.put("actionIncludeInNotificationsWidget", v.actionIncludeInNotificationsWidget) }
    )
    bool("actionPinToTop", { it.actionPinToTop }, { copy(actionPinToTop = it) })
    bool("actionHighlight", { it.actionHighlight }, { copy(actionHighlight = it) })
    int("highlightColorArgb", { it.highlightColorArgb }, { copy(highlightColorArgb = it) })
    bool("actionAutoCopyOtp", { it.actionAutoCopyOtp }, { copy(actionAutoCopyOtp = it) })
    bool("actionAutoTap", { it.actionAutoTap }, { copy(actionAutoTap = it) })
    string("autoTapActionQuery", { it.autoTapActionQuery }, { copy(autoTapActionQuery = it) })
    bool("actionSnooze", { it.actionSnooze }, { copy(actionSnooze = it) })
    int("snoozeDurationMinutes", { it.snoozeDurationMinutes }, { copy(snoozeDurationMinutes = it) }, NotificationRuleDefaults.MIN_SNOOZE_MINUTES, NotificationRuleDefaults.MAX_SNOOZE_MINUTES)
    bool("actionAutoDismiss", { it.actionAutoDismiss }, { copy(actionAutoDismiss = it) })
    bool("actionSkipHistory", { it.actionSkipHistory }, { copy(actionSkipHistory = it) })
}

internal fun parseNotificationRulesJson(arr: JSONArray?): List<NotificationRule> =
    arr.mapObjects { NotificationRuleCodec.decode(it) }

internal fun notificationRulesToJson(rules: List<NotificationRule>): JSONArray =
    JSONArray().apply { rules.forEach { put(NotificationRuleCodec.encode(it)) } }

private val ItemsWidgetConfigCodec: JsonObjectCodec<ItemsWidgetConfig> = jsonObjectCodec(
    defaults = { ItemsWidgetConfig(id = UUID.randomUUID().toString(), title = "Items") }
) {
    custom(
        read = { obj, acc ->
            val id = obj.optString("id").ifBlank { acc.id }
            val title = obj.optString("title").ifBlank { acc.title }
            val parsedSources = obj.optEnumList("sources", ItemsWidgetSource::fromStorageKeyOrNull)
                .distinct()
                .ifEmpty { listOf(ItemsWidgetSource.PINNED) }
            val excludedIds = (
                if (obj.has("excludedWidgetIds")) obj.optNonBlankStringList("excludedWidgetIds")
                else obj.optNonBlankStringList("excludedContainerIds")
            ).filter { it != id }
            val excludedSources = obj.optEnumList("excludedSources", ItemsWidgetSource::fromStorageKeyOrNull).distinct()
            val smObj = obj.optJSONObject("sourceMaxItems")
            val sourceMax = if (smObj == null || parsedSources.size < 2) {
                emptyMap()
            } else {
                val allowed = parsedSources.toSet()
                LinkedHashMap<ItemsWidgetSource, Int>().apply {
                    val keys = smObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val src = ItemsWidgetSource.fromStorageKeyOrNull(k)
                        if (src != null && src in allowed) {
                            val merged = ((get(src) ?: 0) + smObj.optInt(k, 0).coerceAtLeast(0))
                                .coerceIn(0, ItemsWidgetDefaults.MAX_MAX_ITEMS)
                            put(src, merged)
                        }
                    }
                }
            }
            acc.copy(
                id = id,
                title = title,
                sources = parsedSources,
                excludedContainerIds = excludedIds,
                excludedSources = excludedSources,
                sourceMaxItems = sourceMax
            )
        },
        write = { obj, c ->
            obj.put("id", c.id)
            obj.put("title", c.title)
            obj.put("sources", JSONArray(c.sources.map { it.storageKey }))
            obj.putNonEmptyStrings("excludedWidgetIds", c.excludedContainerIds)
            if (c.excludedSources.isNotEmpty()) {
                obj.put("excludedSources", JSONArray(c.excludedSources.map { it.storageKey }))
            }
            if (c.sources.size >= 2 && c.sourceMaxItems.isNotEmpty()) {
                val smObj = JSONObject()
                c.sources.forEach { src ->
                    c.sourceMaxItems[src]?.let { quota ->
                        smObj.put(src.storageKey, quota.coerceIn(0, ItemsWidgetDefaults.MAX_MAX_ITEMS))
                    }
                }
                if (smObj.length() > 0) obj.put("sourceMaxItems", smObj)
            }
        }
    )
    bool("enabled", { it.enabled }, { copy(enabled = it) })
    enumField("style", { it.style }, { copy(style = it) }, ItemsWidgetStyle::fromStorageKey)
    int("columns", { it.columns }, { copy(columns = it) }, ItemsWidgetDefaults.MIN_COLUMNS, ItemsWidgetDefaults.MAX_COLUMNS)
    int("maxItems", { it.maxItems }, { copy(maxItems = it) }, ItemsWidgetDefaults.MIN_MAX_ITEMS, ItemsWidgetDefaults.MAX_MAX_ITEMS)
    bool("showHeader", { it.showHeader }, { copy(showHeader = it) })
    stringList("manualItemTokens", { it.manualItemTokens }, { copy(manualItemTokens = it) })
    enumField("sortMode", { it.sortMode }, { copy(sortMode = it) }, ItemsWidgetSortMode::fromStorageKey, omitDefault = ItemsWidgetSortMode.SOURCE_ORDER)
    stringList("customItemOrder", { it.customItemOrder }, { copy(customItemOrder = it) })
    bool("excludeHomeApps", { it.excludeHomeApps }, { copy(excludeHomeApps = it) }, omitIfEqual = false)
    bool("excludeFolderItems", { it.excludeFolderItems }, { copy(excludeFolderItems = it) }, omitIfEqual = false)
    stringList("excludedItemTokens", { it.excludedItemTokens }, { copy(excludedItemTokens = it) })
    nullableInt("chipSizePercent", { it.chipSizePercent }, { copy(chipSizePercent = it) }, CompactChipConfig::sanitizeSizePercent)
    int("chipColumns", { it.chipColumns }, { copy(chipColumns = it) }, sanitize = CompactChipConfig::sanitizeColumns, omitDefault = CompactChipConfig.DEFAULT_COLUMNS, sanitizeOnWrite = true)
    stringList("sourceFolderIds", { it.sourceFolderIds }, { copy(sourceFolderIds = it) })
    bool("autoCollapse", { it.autoCollapse }, { copy(autoCollapse = it) }, omitIfEqual = false)
    int("stripRows", { it.stripRows }, { copy(stripRows = it) }, ItemsWidgetDefaults.MIN_STRIP_ROWS, ItemsWidgetDefaults.MAX_STRIP_ROWS, omitDefault = ItemsWidgetDefaults.DEFAULT_STRIP_ROWS, sanitizeOnWrite = true)
    int("newlyInstalledDays", { it.newlyInstalledDays }, { copy(newlyInstalledDays = it) }, NewlyInstalledConfig.MIN_WINDOW_DAYS, NewlyInstalledConfig.MAX_WINDOW_DAYS, omitDefault = NewlyInstalledConfig.DEFAULT_WINDOW_DAYS, sanitizeOnWrite = true)
    bool("includeApps", { it.includeApps }, { copy(includeApps = it) }, omitIfEqual = true)
    bool("includeShortcuts", { it.includeShortcuts }, { copy(includeShortcuts = it) }, omitIfEqual = true)
    bool("includeContacts", { it.includeContacts }, { copy(includeContacts = it) }, omitIfEqual = true)
    bool("includeFolders", { it.includeFolders }, { copy(includeFolders = it) }, omitIfEqual = true)
    bool("includeSmartFolders", { it.includeSmartFolders }, { copy(includeSmartFolders = it) }, omitIfEqual = true)
    bool("fitToHeight", { it.fitToHeight }, { copy(fitToHeight = it) }, omitIfEqual = false)
}

