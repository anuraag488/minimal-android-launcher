package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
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
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubCanvasIconItem
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.model.SmartHubWidgetSlot
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
internal data class HomePageDto(
    val id: String = "",
    val items: List<HomeItemDto> = emptyList(),
    val verticalScrollEnabled: Boolean = false
)

@Serializable
internal data class HomeItemDto(
    val id: String = "",
    val type: String = "",
    val col: Int? = null,
    val row: Int? = null,
    val colSpan: Int? = null,
    val rowSpan: Int? = null,
    val appKey: String? = null,
    val folderId: String? = null,
    val appWidgetId: Int? = null,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null,
    val showNotificationsOverride: Boolean? = null,
    val pinNotificationsOverride: Boolean? = null,
    val showCardHeaderOverride: Boolean? = null,
    val showWeatherCalendarOverride: Boolean? = null,
    val pinWeatherCalendarOverride: Boolean? = null,
    val hideCardBackgroundOverride: Boolean? = null,
    val searchPositionOverride: String? = null,
    val enabledContainerIdsOverride: List<String>? = null,
    val enabledHubWidgetIdsOverride: List<String>? = null,
    val sectionOrderOverride: List<String>? = null,
    val notificationIncludePackagesOverride: List<String>? = null,
    val notificationExcludePackagesOverride: List<String>? = null,
    val showAppDrawerOverride: Boolean? = null,
    val groupNotificationsOverride: Boolean? = null,
    val maxVisibleCountOverride: Int? = null,
    val showWeatherOverride: Boolean? = null,
    val showCalendarOverride: Boolean? = null,
    val layoutStyleOverride: String? = null,
    val columnsOverride: Int? = null,
    val searchBarPositionOverride: String? = null,
    val showBottomBarOverride: Boolean? = null,
    val showSectionsOverride: Boolean? = null,
    val hiddenSectionsOverride: List<String>? = null,
    val hideHomeAppsOverride: Boolean? = null,
    val azRailPositionOverride: String? = null,
    val shortcutId: String? = null,
    val lookupKey: String? = null
)

@Serializable
internal data class NotificationRuleDto(
    val id: String = "",
    val name: String = "",
    val enabled: Boolean = true,
    val packageNames: List<String> = emptyList(),
    val appLabels: List<String> = emptyList(),
    val titleMatchMode: String? = null,
    val titlePattern: String = "",
    val textMatchMode: String? = null,
    val textPattern: String = "",
    val flagFilter: String? = null,
    val categoryFilter: String? = null,
    val timeWindowEnabled: Boolean = false,
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 18 * 60,
    val actionIncludeInCard: Boolean = false,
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
)

@Serializable
internal data class NotificationCardItemContainerDto(
    val id: String = "",
    val title: String = "",
    val enabled: Boolean = true,
    val sources: List<String> = emptyList(),
    val style: String? = null,
    val columns: Int = NotificationCardContainerConfig.DEFAULT_COLUMNS,
    val maxItems: Int = NotificationCardContainerConfig.DEFAULT_MAX_ITEMS,
    val showHeader: Boolean = true,
    val manualItemTokens: List<String> = emptyList(),
    val sortMode: String? = null,
    val customItemOrder: List<String> = emptyList(),
    val excludeShownAbove: Boolean = false,
    val excludedContainerIds: List<String> = emptyList(),
    val excludedSources: List<String> = emptyList(),
    val excludeHomeApps: Boolean = false,
    val excludeFolderItems: Boolean = false,
    val excludedItemTokens: List<String> = emptyList(),
    val chipSizePercent: Int? = null,
    val chipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val sourceMaxItems: Map<String, Int> = emptyMap(),
    val sourceFolderIds: List<String> = emptyList(),
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val includeApps: Boolean = true,
    val includeShortcuts: Boolean = true,
    val includeContacts: Boolean = true,
    val includeFolders: Boolean = true
)

@Serializable
internal data class SmartHubWidgetSlotDto(
    val id: String = "",
    val label: String = "",
    val appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2
)

@Serializable
internal data class SmartHubCanvasIconItemDto(
    val id: String = "",
    val token: String = "",
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE
)

@Serializable
internal data class SmartHubWidgetDto(
    val id: String = "",
    val title: String = "",
    val slots: List<SmartHubWidgetSlotDto> = emptyList(),
    val removePadding: Boolean? = null,
    val enabled: Boolean = true,
    val showHeader: Boolean = true,
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val dynamicCanvasHeight: Boolean = true,
    val gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
    val gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
    val canvasIcons: List<SmartHubCanvasIconItemDto> = emptyList()
)

private fun List<String>?.sanitizeNullableDistinct(): List<String>? =
    this?.filter { it.isNotBlank() }?.distinct()

internal fun List<HomePageDto>.toDomainHomePages(
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: Map<String, PinnedShortcut>,
    contactsMap: Map<String, CachedContact>,
    settings: LauncherSettings
): List<HomePage> {
    return map { pageDto ->
        val pageId = pageDto.id.ifBlank { UUID.randomUUID().toString() }
        HomePage(
            id = pageId,
            items = pageDto.items.toDomainHomeItems(
                foldersMap = foldersMap,
                shortcutsMap = shortcutsMap,
                contactsMap = contactsMap,
                settings = settings,
                verticalScrollEnabled = pageDto.verticalScrollEnabled
            ),
            verticalScrollEnabled = pageDto.verticalScrollEnabled
        )
    }.ifEmpty {
        listOf(HomePage(id = "page_default"))
    }
}

private fun List<HomeItemDto>.toDomainHomeItems(
    foldersMap: Map<String, LauncherFolder>,
    shortcutsMap: Map<String, PinnedShortcut>,
    contactsMap: Map<String, CachedContact>,
    settings: LauncherSettings,
    verticalScrollEnabled: Boolean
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

    for (dto in this) {
        val id = dto.id
        if (id.isBlank()) continue
        when (dto.type) {
            "app" -> {
                val appKey = dto.appKey.orEmpty()
                if (appKey.isNotBlank()) {
                    val rect = allocateRect(dto.col, dto.row, iconSpan, iconSpan)
                    placed.add(HomeItem.AppShortcut(id = id, appKey = appKey, col = rect.col, row = rect.row))
                }
            }
            "folder" -> {
                val folderId = dto.folderId.orEmpty()
                if (folderId in foldersMap || SmartFolders.isSmartFolder(folderId)) {
                    val rect = allocateRect(dto.col, dto.row, iconSpan, iconSpan)
                    placed.add(HomeItem.FolderRef(id = id, folderId = folderId, col = rect.col, row = rect.row))
                }
            }
            "widget" -> {
                val appWidgetId = dto.appWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID
                val providerComponent = dto.providerComponent?.takeIf { it.isNotBlank() }
                val colSpan = (dto.colSpan ?: subCols).coerceIn(1, subCols)
                val rowSpan = (dto.rowSpan ?: (2 * HomeGridConfig.SUBGRID_SCALE)).coerceIn(1, subRows)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                    val rect = allocateRect(dto.col, dto.row, colSpan, rowSpan)
                    placed.add(
                        HomeItem.Widget(
                            id = id,
                            appWidgetId = appWidgetId,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            providerComponent = providerComponent,
                            removePadding = dto.removePadding
                        )
                    )
                }
            }
            "notification_card" -> {
                val colSpan = (dto.colSpan ?: subCols).coerceIn(3, subCols)
                val rowSpan = (dto.rowSpan ?: (2 * HomeGridConfig.SUBGRID_SCALE)).coerceIn(2, subRows)
                val rect = allocateRect(dto.col, dto.row, colSpan, rowSpan)
                placed.add(
                    HomeItem.NotificationCard(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        showNotificationsOverride = dto.showNotificationsOverride,
                        pinNotificationsOverride = dto.pinNotificationsOverride,
                        showCardHeaderOverride = dto.showCardHeaderOverride,
                        showWeatherCalendarOverride = dto.showWeatherCalendarOverride,
                        pinWeatherCalendarOverride = dto.pinWeatherCalendarOverride,
                        hideCardBackgroundOverride = dto.hideCardBackgroundOverride,
                        searchPositionOverride = dto.searchPositionOverride
                            ?.takeIf { it.isNotBlank() }
                            ?.let { NotificationCardSearchPosition.fromStorageKey(it) },
                        enabledContainerIdsOverride = dto.enabledContainerIdsOverride.sanitizeNullableDistinct(),
                        enabledHubWidgetIdsOverride = dto.enabledHubWidgetIdsOverride.sanitizeNullableDistinct(),
                        sectionOrderOverride = dto.sectionOrderOverride.sanitizeNullableDistinct(),
                        notificationIncludePackagesOverride = dto.notificationIncludePackagesOverride.sanitizeNullableDistinct(),
                        notificationExcludePackagesOverride = dto.notificationExcludePackagesOverride.sanitizeNullableDistinct(),
                        showAppDrawerOverride = dto.showAppDrawerOverride,
                        groupNotificationsOverride = dto.groupNotificationsOverride,
                        maxVisibleCountOverride = dto.maxVisibleCountOverride?.coerceIn(
                            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                        )
                    )
                )
            }
            "weather_calendar_widget" -> {
                val colSpan = (dto.colSpan ?: subCols).coerceIn(3, subCols)
                val rowSpan = (dto.rowSpan ?: 3).coerceIn(2, subRows)
                val rect = allocateRect(dto.col, dto.row, colSpan, rowSpan)
                placed.add(
                    HomeItem.WeatherCalendarWidget(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        showWeatherOverride = dto.showWeatherOverride,
                        showCalendarOverride = dto.showCalendarOverride
                    )
                )
            }
            "notifications_widget" -> {
                val colSpan = (dto.colSpan ?: subCols).coerceIn(3, subCols)
                val rowSpan = (dto.rowSpan ?: (2 * HomeGridConfig.SUBGRID_SCALE)).coerceIn(2, subRows)
                val rect = allocateRect(dto.col, dto.row, colSpan, rowSpan)
                placed.add(
                    HomeItem.NotificationsWidget(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        showCardHeaderOverride = dto.showCardHeaderOverride,
                        hideCardBackgroundOverride = dto.hideCardBackgroundOverride,
                        notificationIncludePackagesOverride = dto.notificationIncludePackagesOverride.sanitizeNullableDistinct(),
                        notificationExcludePackagesOverride = dto.notificationExcludePackagesOverride.sanitizeNullableDistinct(),
                        groupNotificationsOverride = dto.groupNotificationsOverride,
                        maxVisibleCountOverride = dto.maxVisibleCountOverride?.coerceIn(
                            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                        )
                    )
                )
            }
            "app_drawer_widget" -> {
                val colSpan = (dto.colSpan ?: subCols).coerceIn(3, subCols)
                val rowSpan = (dto.rowSpan ?: (3 * HomeGridConfig.SUBGRID_SCALE)).coerceIn(2, subRows)
                val rect = allocateRect(dto.col, dto.row, colSpan, rowSpan)
                placed.add(
                    HomeItem.AppDrawerWidget(
                        id = id,
                        col = rect.col,
                        row = rect.row,
                        colSpan = rect.colSpan,
                        rowSpan = rect.rowSpan,
                        layoutStyleOverride = dto.layoutStyleOverride
                            ?.takeIf { it.isNotBlank() }
                            ?.let { DrawerLayoutStyle.fromStorageKey(it) },
                        columnsOverride = dto.columnsOverride?.coerceIn(
                            HomeGridConfig.MIN_DRAWER_COLUMNS,
                            HomeGridConfig.MAX_DRAWER_COLUMNS
                        ),
                        searchBarPositionOverride = dto.searchBarPositionOverride
                            ?.takeIf { it.isNotBlank() }
                            ?.let { DrawerSearchBarPosition.fromStorageKey(it) },
                        showBottomBarOverride = dto.showBottomBarOverride,
                        showSectionsOverride = dto.showSectionsOverride,
                        hiddenSectionsOverride = dto.hiddenSectionsOverride
                            ?.mapNotNullTo(linkedSetOf()) { DrawerSectionOption.fromStorageKeyOrNull(it) },
                        hideHomeAppsOverride = dto.hideHomeAppsOverride,
                        azRailPositionOverride = dto.azRailPositionOverride
                            ?.takeIf { it.isNotBlank() }
                            ?.let { DrawerAzRailPosition.fromStorageKey(it) }
                    )
                )
            }
            "shortcut" -> {
                val shortcutId = dto.shortcutId.orEmpty()
                if (shortcutId in shortcutsMap) {
                    val rect = allocateRect(dto.col, dto.row, iconSpan, iconSpan)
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
                val lookupKey = dto.lookupKey.orEmpty()
                if (lookupKey in contactsMap) {
                    val rect = allocateRect(dto.col, dto.row, iconSpan, iconSpan)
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

internal fun List<HomePage>.toHomePageDtos(
    resolveProvider: ((Int) -> String?)?
): List<HomePageDto> = map { page ->
    HomePageDto(
        id = page.id,
        verticalScrollEnabled = page.verticalScrollEnabled,
        items = page.items.map { item ->
            when (item) {
                is HomeItem.AppShortcut -> HomeItemDto(
                    id = item.id,
                    type = "app",
                    col = item.col,
                    row = item.row,
                    appKey = item.appKey
                )
                is HomeItem.FolderRef -> HomeItemDto(
                    id = item.id,
                    type = "folder",
                    col = item.col,
                    row = item.row,
                    folderId = item.folderId
                )
                is HomeItem.Widget -> HomeItemDto(
                    id = item.id,
                    type = "widget",
                    col = item.col,
                    row = item.row,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    appWidgetId = item.appWidgetId,
                    providerComponent = (item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId))
                        ?.takeIf { it.isNotBlank() },
                    removePadding = item.removePadding
                )
                is HomeItem.NotificationCard -> HomeItemDto(
                    id = item.id,
                    type = "notification_card",
                    col = item.col,
                    row = item.row,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    showNotificationsOverride = item.showNotificationsOverride,
                    pinNotificationsOverride = item.pinNotificationsOverride,
                    showCardHeaderOverride = item.showCardHeaderOverride,
                    showWeatherCalendarOverride = item.showWeatherCalendarOverride,
                    pinWeatherCalendarOverride = item.pinWeatherCalendarOverride,
                    hideCardBackgroundOverride = item.hideCardBackgroundOverride,
                    searchPositionOverride = item.searchPositionOverride?.storageKey,
                    enabledContainerIdsOverride = item.enabledContainerIdsOverride,
                    enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride,
                    sectionOrderOverride = item.sectionOrderOverride,
                    notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                    notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                    showAppDrawerOverride = item.showAppDrawerOverride,
                    groupNotificationsOverride = item.groupNotificationsOverride,
                    maxVisibleCountOverride = item.maxVisibleCountOverride
                )
                is HomeItem.WeatherCalendarWidget -> HomeItemDto(
                    id = item.id,
                    type = "weather_calendar_widget",
                    col = item.col,
                    row = item.row,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    showWeatherOverride = item.showWeatherOverride,
                    showCalendarOverride = item.showCalendarOverride
                )
                is HomeItem.NotificationsWidget -> HomeItemDto(
                    id = item.id,
                    type = "notifications_widget",
                    col = item.col,
                    row = item.row,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    showCardHeaderOverride = item.showCardHeaderOverride,
                    hideCardBackgroundOverride = item.hideCardBackgroundOverride,
                    notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                    notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                    groupNotificationsOverride = item.groupNotificationsOverride,
                    maxVisibleCountOverride = item.maxVisibleCountOverride
                )
                is HomeItem.AppDrawerWidget -> HomeItemDto(
                    id = item.id,
                    type = "app_drawer_widget",
                    col = item.col,
                    row = item.row,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    layoutStyleOverride = item.layoutStyleOverride?.storageKey,
                    columnsOverride = item.columnsOverride,
                    searchBarPositionOverride = item.searchBarPositionOverride?.storageKey,
                    showBottomBarOverride = item.showBottomBarOverride,
                    showSectionsOverride = item.showSectionsOverride,
                    hiddenSectionsOverride = item.hiddenSectionsOverride?.map { it.storageKey },
                    hideHomeAppsOverride = item.hideHomeAppsOverride,
                    azRailPositionOverride = item.azRailPositionOverride?.storageKey
                )
                is HomeItem.PinnedShortcutRef -> HomeItemDto(
                    id = item.id,
                    type = "shortcut",
                    col = item.col,
                    row = item.row,
                    shortcutId = item.shortcutId
                )
                is HomeItem.ContactRef -> HomeItemDto(
                    id = item.id,
                    type = "contact",
                    col = item.col,
                    row = item.row,
                    lookupKey = item.lookupKey
                )
            }
        }
    )
}

internal fun List<NotificationRuleDto>.toDomainNotificationRules(): List<NotificationRule> = map { dto ->
    NotificationRule(
        id = dto.id.ifBlank { UUID.randomUUID().toString() },
        name = dto.name.ifBlank { "Rule" },
        enabled = dto.enabled,
        packageNames = dto.packageNames.filter { it.isNotBlank() }.distinct(),
        appLabels = dto.appLabels.filter { it.isNotBlank() },
        titleMatchMode = NotificationTextMatchMode.fromStorageKey(dto.titleMatchMode),
        titlePattern = dto.titlePattern,
        textMatchMode = NotificationTextMatchMode.fromStorageKey(dto.textMatchMode),
        textPattern = dto.textPattern,
        flagFilter = NotificationFlagFilter.fromStorageKey(dto.flagFilter),
        categoryFilter = NotificationCategoryFilter.fromStorageKey(dto.categoryFilter),
        timeWindowEnabled = dto.timeWindowEnabled,
        startMinuteOfDay = dto.startMinuteOfDay.coerceIn(0, 1439),
        endMinuteOfDay = dto.endMinuteOfDay.coerceIn(0, 1439),
        actionIncludeInCard = dto.actionIncludeInCard,
        actionPinToTop = dto.actionPinToTop,
        actionHighlight = dto.actionHighlight,
        highlightColorArgb = dto.highlightColorArgb,
        actionAutoCopyOtp = dto.actionAutoCopyOtp,
        actionAutoTap = dto.actionAutoTap,
        autoTapActionQuery = dto.autoTapActionQuery,
        actionSnooze = dto.actionSnooze,
        snoozeDurationMinutes = dto.snoozeDurationMinutes.coerceIn(
            NotificationRuleDefaults.MIN_SNOOZE_MINUTES,
            NotificationRuleDefaults.MAX_SNOOZE_MINUTES
        ),
        actionAutoDismiss = dto.actionAutoDismiss,
        actionSkipHistory = dto.actionSkipHistory
    )
}

internal fun List<NotificationRule>.toNotificationRuleDtos(): List<NotificationRuleDto> = map { rule ->
    NotificationRuleDto(
        id = rule.id,
        name = rule.name,
        enabled = rule.enabled,
        packageNames = rule.effectivePackageNames,
        appLabels = rule.effectiveAppLabels,
        titleMatchMode = rule.titleMatchMode.storageKey,
        titlePattern = rule.titlePattern,
        textMatchMode = rule.textMatchMode.storageKey,
        textPattern = rule.textPattern,
        flagFilter = rule.flagFilter.storageKey,
        categoryFilter = rule.categoryFilter.storageKey,
        timeWindowEnabled = rule.timeWindowEnabled,
        startMinuteOfDay = rule.startMinuteOfDay,
        endMinuteOfDay = rule.endMinuteOfDay,
        actionIncludeInCard = rule.actionIncludeInCard,
        actionPinToTop = rule.actionPinToTop,
        actionHighlight = rule.actionHighlight,
        highlightColorArgb = rule.highlightColorArgb,
        actionAutoCopyOtp = rule.actionAutoCopyOtp,
        actionAutoTap = rule.actionAutoTap,
        autoTapActionQuery = rule.autoTapActionQuery,
        actionSnooze = rule.actionSnooze,
        snoozeDurationMinutes = rule.snoozeDurationMinutes,
        actionAutoDismiss = rule.actionAutoDismiss,
        actionSkipHistory = rule.actionSkipHistory
    )
}

internal fun List<NotificationCardItemContainerDto>.toDomainContainers(): List<NotificationCardItemContainer> = map { dto ->
    val id = dto.id.ifBlank { UUID.randomUUID().toString() }
    val parsedSources = dto.sources
        .mapNotNull { NotificationCardContainerSource.fromStorageKeyOrNull(it) }
        .distinct()
        .ifEmpty { listOf(NotificationCardContainerSource.PINNED) }
    val parsedSourceSet = parsedSources.toSet()
    val parsedSourceMaxItems = if (parsedSources.size < 2 || dto.sourceMaxItems.isEmpty()) {
        emptyMap()
    } else {
        LinkedHashMap<NotificationCardContainerSource, Int>().apply {
            dto.sourceMaxItems.forEach { (k, v) ->
                val src = NotificationCardContainerSource.fromStorageKeyOrNull(k)
                if (src != null && src in parsedSourceSet) {
                    put(src, v.coerceIn(0, NotificationCardContainerConfig.MAX_MAX_ITEMS))
                }
            }
        }
    }
    NotificationCardItemContainer(
        id = id,
        title = dto.title.ifBlank { "Quick Items" },
        enabled = dto.enabled,
        sources = parsedSources,
        style = NotificationCardContainerStyle.fromStorageKey(dto.style),
        columns = dto.columns.coerceIn(
            NotificationCardContainerConfig.MIN_COLUMNS,
            NotificationCardContainerConfig.MAX_COLUMNS
        ),
        maxItems = dto.maxItems.coerceIn(
            NotificationCardContainerConfig.MIN_MAX_ITEMS,
            NotificationCardContainerConfig.MAX_MAX_ITEMS
        ),
        showHeader = dto.showHeader,
        manualItemTokens = dto.manualItemTokens.filter { it.isNotBlank() }.distinct(),
        sortMode = NotificationCardContainerSortMode.fromStorageKey(dto.sortMode),
        customItemOrder = dto.customItemOrder.filter { it.isNotBlank() }.distinct(),
        excludeShownAbove = dto.excludeShownAbove,
        excludedContainerIds = dto.excludedContainerIds.filter { it.isNotBlank() && it != id }.distinct(),
        excludedSources = dto.excludedSources
            .mapNotNull { NotificationCardContainerSource.fromStorageKeyOrNull(it) }
            .distinct(),
        excludeHomeApps = dto.excludeHomeApps,
        excludeFolderItems = dto.excludeFolderItems,
        excludedItemTokens = dto.excludedItemTokens.filter { it.isNotBlank() }.distinct(),
        chipSizePercent = dto.chipSizePercent?.let { CompactChipConfig.sanitizeSizePercent(it) },
        chipColumns = CompactChipConfig.sanitizeColumns(dto.chipColumns),
        sourceMaxItems = parsedSourceMaxItems,
        sourceFolderIds = dto.sourceFolderIds.filter { it.isNotBlank() }.distinct(),
        autoCollapse = dto.autoCollapse,
        pinnedAtTop = dto.pinnedAtTop,
        includeApps = dto.includeApps,
        includeShortcuts = dto.includeShortcuts,
        includeContacts = dto.includeContacts,
        includeFolders = dto.includeFolders
    )
}

internal fun List<NotificationCardItemContainer>.toContainerDtos(): List<NotificationCardItemContainerDto> = map { container ->
    val serializedQuotas = if (container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()) {
        LinkedHashMap<String, Int>().apply {
            container.sources.forEach { src ->
                container.sourceMaxItems[src]?.let { quota ->
                    put(src.storageKey, quota.coerceIn(0, NotificationCardContainerConfig.MAX_MAX_ITEMS))
                }
            }
        }
    } else {
        emptyMap()
    }
    NotificationCardItemContainerDto(
        id = container.id,
        title = container.title,
        enabled = container.enabled,
        sources = container.sources.map { it.storageKey },
        style = container.style.storageKey,
        columns = container.columns,
        maxItems = container.maxItems,
        showHeader = container.showHeader,
        manualItemTokens = container.manualItemTokens,
        sortMode = container.sortMode.storageKey,
        customItemOrder = container.customItemOrder,
        excludeShownAbove = container.excludeShownAbove,
        excludedContainerIds = container.excludedContainerIds,
        excludedSources = container.excludedSources.map { it.storageKey },
        excludeHomeApps = container.excludeHomeApps,
        excludeFolderItems = container.excludeFolderItems,
        excludedItemTokens = container.excludedItemTokens,
        chipSizePercent = container.chipSizePercent?.let { CompactChipConfig.sanitizeSizePercent(it) },
        chipColumns = CompactChipConfig.sanitizeColumns(container.chipColumns),
        sourceMaxItems = serializedQuotas,
        sourceFolderIds = container.sourceFolderIds,
        autoCollapse = container.autoCollapse,
        pinnedAtTop = container.pinnedAtTop,
        includeApps = container.includeApps,
        includeShortcuts = container.includeShortcuts,
        includeContacts = container.includeContacts,
        includeFolders = container.includeFolders
    )
}

internal fun List<SmartHubWidgetDto>.toDomainSmartHubWidgets(): List<SmartHubWidget> = map { dto ->
    val gridColumns = dto.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
    val gridRows = dto.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
    val maxSubCols = gridColumns * SmartHubCanvasConfig.SUBGRID_SCALE
    val maxSubRows = gridRows * SmartHubCanvasConfig.SUBGRID_SCALE

    val parsedSlots = dto.slots.mapNotNull { s ->
        val provider = s.providerComponent?.takeIf { it.isNotBlank() }
        if (s.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && provider == null) return@mapNotNull null
        val cSpan = s.colSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubCols)
        val rSpan = s.rowSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubRows)
        SmartHubWidgetSlot(
            id = s.id.ifBlank { UUID.randomUUID().toString() },
            label = s.label.ifBlank {
                provider?.substringAfterLast('/')?.substringAfterLast('.') ?: "Widget"
            },
            appWidgetId = s.appWidgetId,
            providerComponent = provider,
            removePadding = s.removePadding,
            col = s.col.coerceIn(0, (maxSubCols - cSpan).coerceAtLeast(0)),
            row = s.row.coerceIn(0, (maxSubRows - rSpan).coerceAtLeast(0)),
            colSpan = cSpan,
            rowSpan = rSpan
        )
    }

    val parsedIcons = dto.canvasIcons.mapNotNull { ic ->
        val token = ic.token.trim()
        if (token.isBlank()) return@mapNotNull null
        val cSpan = ic.colSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, maxSubCols)
        val rSpan = ic.rowSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, maxSubRows)
        SmartHubCanvasIconItem(
            id = ic.id.ifBlank { UUID.randomUUID().toString() },
            token = token,
            col = ic.col.coerceIn(0, (maxSubCols - cSpan).coerceAtLeast(0)),
            row = ic.row.coerceIn(0, (maxSubRows - rSpan).coerceAtLeast(0)),
            colSpan = cSpan,
            rowSpan = rSpan
        )
    }

    SmartHubWidget(
        id = dto.id.ifBlank { UUID.randomUUID().toString() },
        title = dto.title.ifBlank { "Canvas" },
        slots = parsedSlots,
        removePadding = dto.removePadding,
        enabled = dto.enabled,
        showHeader = dto.showHeader,
        autoCollapse = dto.autoCollapse,
        pinnedAtTop = dto.pinnedAtTop,
        dynamicCanvasHeight = dto.dynamicCanvasHeight,
        gridColumns = gridColumns,
        gridRows = gridRows,
        canvasIcons = parsedIcons
    )
}

internal fun List<SmartHubWidget>.toSmartHubWidgetDtos(
    resolveProvider: ((Int) -> String?)?
): List<SmartHubWidgetDto> = map { w ->
    SmartHubWidgetDto(
        id = w.id,
        title = w.title,
        slots = w.slots.map { slot ->
            SmartHubWidgetSlotDto(
                id = slot.id,
                label = slot.label,
                appWidgetId = slot.appWidgetId,
                providerComponent = (slot.providerComponent ?: resolveProvider?.invoke(slot.appWidgetId))
                    ?.takeIf { it.isNotBlank() },
                removePadding = slot.removePadding,
                col = slot.col,
                row = slot.row,
                colSpan = slot.colSpan,
                rowSpan = slot.rowSpan
            )
        },
        removePadding = w.removePadding,
        enabled = w.enabled,
        showHeader = w.showHeader,
        autoCollapse = w.autoCollapse,
        pinnedAtTop = w.pinnedAtTop,
        dynamicCanvasHeight = w.dynamicCanvasHeight,
        gridColumns = w.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS),
        gridRows = w.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS),
        canvasIcons = w.canvasIcons.map { ic ->
            SmartHubCanvasIconItemDto(
                id = ic.id,
                token = ic.token,
                col = ic.col,
                row = ic.row,
                colSpan = ic.colSpan,
                rowSpan = ic.rowSpan
            )
        }
    )
}
