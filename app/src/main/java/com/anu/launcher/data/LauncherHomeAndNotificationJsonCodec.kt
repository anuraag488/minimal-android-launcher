package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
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
import com.anu.launcher.model.SmartHubWidget


internal fun parseHomePagesJson(
    pagesArray: JSONArray?,
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: MutableMap<String, PinnedShortcut>,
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

internal fun parseHomeItemsJson(
    arr: JSONArray,
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: MutableMap<String, PinnedShortcut>,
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
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(HomeItem.FolderRef(id = id, folderId = folderId, col = rect.col, row = rect.row))
                }
            }
            "widget" -> {
                val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                val providerComponent = obj.optString("providerComponent").takeIf { it.isNotBlank() }
                val heightDp = obj.optInt("heightDp", 180).coerceIn(80, 600)
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(1, subCols)
                val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, subRows)

                val removePadding = if (obj.has("removePadding") && !obj.isNull("removePadding")) {
                    obj.optBoolean("removePadding")
                } else {
                    null
                }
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
                            heightDp = heightDp,
                            providerComponent = providerComponent,
                            removePadding = removePadding
                        )
                    )
                }
            }
            "notification_card" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                val showNotifOv = if (obj.has("showNotificationsOverride") && !obj.isNull("showNotificationsOverride")) {
                    obj.optBoolean("showNotificationsOverride")
                } else null
                val showWcOv = if (obj.has("showWeatherCalendarOverride") && !obj.isNull("showWeatherCalendarOverride")) {
                    obj.optBoolean("showWeatherCalendarOverride")
                } else null
                val pinWcOv = if (obj.has("pinWeatherCalendarOverride") && !obj.isNull("pinWeatherCalendarOverride")) {
                    obj.optBoolean("pinWeatherCalendarOverride")
                } else null
                val searchPosOv = if (obj.has("searchPositionOverride") && !obj.isNull("searchPositionOverride")) {
                    NotificationCardSearchPosition.fromStorageKey(obj.optString("searchPositionOverride"))
                } else null
                val containerIdsOv = if (obj.has("enabledContainerIdsOverride") && !obj.isNull("enabledContainerIdsOverride")) {
                    val arrIds = obj.optJSONArray("enabledContainerIdsOverride")
                    buildList {
                        if (arrIds != null) {
                            for (k in 0 until arrIds.length()) {
                                val cid = arrIds.optString(k)
                                if (cid.isNotBlank()) add(cid)
                            }
                        }
                    }.distinct()
                } else null
                val hubWidgetIdsOv = if (obj.has("enabledHubWidgetIdsOverride") && !obj.isNull("enabledHubWidgetIdsOverride")) {
                    val arrWIds = obj.optJSONArray("enabledHubWidgetIdsOverride")
                    buildList {
                        if (arrWIds != null) {
                            for (k in 0 until arrWIds.length()) {
                                val wid = arrWIds.optString(k)
                                if (wid.isNotBlank()) add(wid)
                            }
                        }
                    }.distinct()
                } else null
                placed.add(
                    HomeItem.NotificationCard(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        showNotificationsOverride = showNotifOv,
                        showWeatherCalendarOverride = showWcOv,
                        pinWeatherCalendarOverride = pinWcOv,
                        searchPositionOverride = searchPosOv,
                        enabledContainerIdsOverride = containerIdsOv,
                        enabledHubWidgetIdsOverride = hubWidgetIdsOv
                    )
                )
            }
            "app_drawer_widget" -> {
                val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                val rowSpan = obj.optInt("rowSpan", 3 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, subRows)
                val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                placed.add(
                    HomeItem.AppDrawerWidget(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan
                    )
                )
            }
            "lock_shortcut" -> {
                val lockSc = LauncherBuiltinShortcuts.lockScreenShortcut()
                shortcutsMap.putIfAbsent(lockSc.id, lockSc)
                val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                placed.add(
                    HomeItem.PinnedShortcutRef(
                        id = id,
                        shortcutId = lockSc.id,
                        col = rect.col,
                        row = rect.row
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
                }
                is HomeItem.Widget -> {
                    val provider = item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId)
                    obj.put("type", "widget")
                    obj.put("appWidgetId", item.appWidgetId)
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
                    obj.put("heightDp", item.heightDp)
                    if (!provider.isNullOrBlank()) {
                        obj.put("providerComponent", provider)
                    }
                    if (item.removePadding != null) {
                        obj.put("removePadding", item.removePadding)
                    }
                }
                is HomeItem.NotificationCard -> {
                    obj.put("type", "notification_card")
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
                    if (item.showNotificationsOverride != null) obj.put("showNotificationsOverride", item.showNotificationsOverride)
                    if (item.showWeatherCalendarOverride != null) obj.put("showWeatherCalendarOverride", item.showWeatherCalendarOverride)
                    if (item.pinWeatherCalendarOverride != null) obj.put("pinWeatherCalendarOverride", item.pinWeatherCalendarOverride)
                    if (item.searchPositionOverride != null) obj.put("searchPositionOverride", item.searchPositionOverride.storageKey)
                    if (item.enabledContainerIdsOverride != null) obj.put("enabledContainerIdsOverride", JSONArray(item.enabledContainerIdsOverride))
                    if (item.enabledHubWidgetIdsOverride != null) obj.put("enabledHubWidgetIdsOverride", JSONArray(item.enabledHubWidgetIdsOverride))
                }
                is HomeItem.AppDrawerWidget -> {
                    obj.put("type", "app_drawer_widget")
                    obj.put("colSpan", item.colSpan)
                    obj.put("rowSpan", item.rowSpan)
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
            val legacyPkg = obj.optString("packageName").takeIf { it.isNotBlank() }
            val legacyLabel = obj.optString("appLabel").takeIf { it.isNotBlank() }
            val parsedPkgs = buildList {
                val arr = obj.optJSONArray("packageNames")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        val p = arr.optString(j)
                        if (p.isNotBlank()) add(p)
                    }
                }
                if (isEmpty() && legacyPkg != null) {
                    add(legacyPkg)
                }
            }.distinct()
            val parsedLabels = buildList {
                val arr = obj.optJSONArray("appLabels")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        val lbl = arr.optString(j)
                        if (lbl.isNotBlank()) add(lbl)
                    }
                }
                if (isEmpty() && legacyLabel != null) {
                    add(legacyLabel)
                }
            }
            add(
                NotificationRule(
                    id = id,
                    name = name,
                    enabled = obj.optBoolean("enabled", true),
                    packageName = parsedPkgs.firstOrNull(),
                    appLabel = parsedLabels.firstOrNull(),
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
                    actionIncludeInCard = obj.optBoolean("actionIncludeInCard", false),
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
                put("packageName", pkgs.first())
                put("packageNames", JSONArray(pkgs))
            }
            if (labels.isNotEmpty()) {
                put("appLabel", labels.first())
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
            put("actionIncludeInCard", rule.actionIncludeInCard)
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

internal fun parseNotificationCardContainersJson(arr: JSONArray?): List<NotificationCardItemContainer> {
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
                        NotificationCardContainerSource.fromStorageKeyOrNull(sourcesArr.optString(j))?.let { add(it) }
                    }
                }
            }.distinct().ifEmpty { listOf(NotificationCardContainerSource.PINNED) }
            add(
                NotificationCardItemContainer(
                    id = id,
                    title = title,
                    enabled = obj.optBoolean("enabled", true),
                    sources = parsedSources,
                    style = NotificationCardContainerStyle.fromStorageKey(obj.optString("style")),
                    columns = obj.optInt("columns", NotificationCardContainerConfig.DEFAULT_COLUMNS)
                        .coerceIn(NotificationCardContainerConfig.MIN_COLUMNS, NotificationCardContainerConfig.MAX_COLUMNS),
                    maxItems = obj.optInt("maxItems", NotificationCardContainerConfig.DEFAULT_MAX_ITEMS)
                        .coerceIn(NotificationCardContainerConfig.MIN_MAX_ITEMS, NotificationCardContainerConfig.MAX_MAX_ITEMS),
                    showHeader = obj.optBoolean("showHeader", true),
                    manualItemTokens = buildList {
                        val tokArr = obj.optJSONArray("manualItemTokens")
                        if (tokArr != null) {
                            for (j in 0 until tokArr.length()) {
                                val tok = tokArr.optString(j)
                                if (tok.isNotBlank()) add(tok)
                            }
                        }
                    }.distinct(),
                    sortMode = NotificationCardContainerSortMode.fromStorageKey(obj.optString("sortMode")),
                    customItemOrder = buildList {
                        val ordArr = obj.optJSONArray("customItemOrder")
                        if (ordArr != null) {
                            for (j in 0 until ordArr.length()) {
                                val tok = ordArr.optString(j)
                                if (tok.isNotBlank()) add(tok)
                            }
                        }
                    }.distinct(),
                    excludeShownAbove = obj.optBoolean("excludeShownAbove", false),
                    excludedContainerIds = buildList {
                        val exArr = obj.optJSONArray("excludedContainerIds")
                        if (exArr != null) {
                            for (j in 0 until exArr.length()) {
                                val cid = exArr.optString(j)
                                if (cid.isNotBlank() && cid != id) add(cid)
                            }
                        }
                    }.distinct(),
                    excludedSources = buildList {
                        val exSrcArr = obj.optJSONArray("excludedSources")
                        if (exSrcArr != null) {
                            for (j in 0 until exSrcArr.length()) {
                                NotificationCardContainerSource.fromStorageKeyOrNull(exSrcArr.optString(j))?.let { add(it) }
                            }
                        }
                    }.distinct(),
                    excludeHomeApps = obj.optBoolean("excludeHomeApps", false),
                    excludeFolderItems = obj.optBoolean("excludeFolderItems", false),
                    excludedItemTokens = buildList {
                        val exTokArr = obj.optJSONArray("excludedItemTokens")
                        if (exTokArr != null) {
                            for (j in 0 until exTokArr.length()) {
                                val tok = exTokArr.optString(j)
                                if (tok.isNotBlank()) add(tok)
                            }
                        }
                    }.distinct(),
                    chipSizePercent = if (obj.has("chipSizePercent") && !obj.isNull("chipSizePercent")) {
                        CompactChipConfig.sanitizeSizePercent(
                            obj.optInt("chipSizePercent", CompactChipConfig.DEFAULT_SIZE_PERCENT)
                        )
                    } else {
                        null
                    },
                    chipColumns = CompactChipConfig.sanitizeColumns(
                        obj.optInt("chipColumns", CompactChipConfig.DEFAULT_COLUMNS)
                    ),
                    sourceMaxItems = run {
                        val smObj = obj.optJSONObject("sourceMaxItems")
                        if (smObj == null || parsedSources.size < 2) {
                            emptyMap()
                        } else {
                            val parsedMap = LinkedHashMap<NotificationCardContainerSource, Int>()
                            val parsedSourceSet = parsedSources.toSet()
                            val keys = smObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val src = NotificationCardContainerSource.fromStorageKeyOrNull(k)
                                if (src != null && src in parsedSourceSet) {
                                    parsedMap[src] = smObj.optInt(k, 0).coerceIn(
                                        0,
                                        NotificationCardContainerConfig.MAX_MAX_ITEMS
                                    )
                                }
                            }
                            parsedMap
                        }
                    },
                    sourceFolderIds = buildList {
                        val fArr = obj.optJSONArray("sourceFolderIds")
                        if (fArr != null) {
                            for (j in 0 until fArr.length()) {
                                val fid = fArr.optString(j)
                                if (fid.isNotBlank()) add(fid)
                            }
                        }
                    }.distinct(),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    pinnedAtTop = obj.optBoolean("pinnedAtTop", false)
                )
            )
        }
    }

}

internal fun notificationCardContainersToJson(containers: List<NotificationCardItemContainer>): JSONArray {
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
            if (container.sortMode != NotificationCardContainerSortMode.SOURCE_ORDER) {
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
                            quota.coerceIn(0, NotificationCardContainerConfig.MAX_MAX_ITEMS)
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
            if (container.pinnedAtTop) {
                put("pinnedAtTop", true)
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
            val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
            val providerComponent = obj.optString("providerComponent").takeIf { it.isNotBlank() }
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && providerComponent == null) continue
            val title = obj.optString("title").ifBlank {
                providerComponent?.substringAfterLast('/')?.substringAfterLast('.') ?: "Widget"
            }
            val heightDp = obj.optInt("heightDp", 180).coerceIn(90, 600)
            val removePadding = if (obj.has("removePadding") && !obj.isNull("removePadding")) {
                obj.optBoolean("removePadding")
            } else {
                null
            }
            add(
                SmartHubWidget(
                    id = id,
                    title = title,
                    appWidgetId = appWidgetId,
                    heightDp = heightDp,
                    providerComponent = providerComponent,
                    removePadding = removePadding,
                    enabled = obj.optBoolean("enabled", true),
                    showHeader = obj.optBoolean("showHeader", true),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    pinnedAtTop = obj.optBoolean("pinnedAtTop", false)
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
        val provider = w.providerComponent ?: resolveProvider?.invoke(w.appWidgetId)
        val obj = JSONObject().apply {
            put("id", w.id)
            put("title", w.title)
            put("appWidgetId", w.appWidgetId)
            put("heightDp", w.heightDp.coerceIn(90, 600))
            if (!provider.isNullOrBlank()) {
                put("providerComponent", provider)
            }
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
        }
        arr.put(obj)
    }
    return arr
}
