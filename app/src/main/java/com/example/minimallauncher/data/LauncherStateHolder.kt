package com.example.minimallauncher.data

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.minimallauncher.model.AppUsageStats
import com.example.minimallauncher.model.CalendarWidgetConfig
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridCell
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HomePage
import com.example.minimallauncher.model.IconAppearanceConfig
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.LayoutSpacingConfig
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherSettings
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.model.ThemeModeOption
import com.example.minimallauncher.model.WallpaperThemeVariant
import java.util.UUID
import kotlin.math.abs

data class RestoreSummary(
    val pageCount: Int,
    val folderCount: Int,
    val widgetsNeedRebind: Int,
    val skippedUnavailableWidgets: Int
)

class LauncherStateHolder(
    private val storage: LauncherStorage,
    private val onDeleteWidgetId: (Int) -> Unit
) {
    var state by mutableStateOf(storage.load())
        private set

    private fun update(transform: (LauncherState) -> LauncherState) {
        val next = pruneOrphanPinnedShortcuts(transform(state))
        state = next
        storage.save(next)
    }

    fun reloadFromStorage() {
        state = storage.load()
    }

    private fun pruneOrphanPinnedShortcuts(current: LauncherState): LauncherState {
        if (current.pinnedShortcuts.isEmpty()) return current
        val referenced = buildSet {
            current.pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.PinnedShortcutRef>()
                    .forEach { add(it.shortcutId) }
            }
            current.folders.values.forEach { folder ->
                folder.shortcutIds.forEach { add(it) }
            }
            current.drawerShortcutIds.forEach { add(it) }
        }
        if (referenced.size == current.pinnedShortcuts.size && current.pinnedShortcuts.keys.all { it in referenced }) {
            return current
        }
        return current.copy(
            pinnedShortcuts = current.pinnedShortcuts.filterKeys { it in referenced }
        )
    }

    fun referencedLauncherShortcutIdsForPackage(packageName: String): List<String> {
        if (packageName.isBlank()) return emptyList()
        return state.pinnedShortcuts.values
            .filter { it.packageName == packageName && !it.shortcutId.isNullOrBlank() }
            .mapNotNull { it.shortcutId }
            .distinct()
    }

    private fun safePageIndex(current: LauncherState, requested: Int): Int {
        return requested.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
    }

    private fun safeDeleteWidgetId(appWidgetId: Int) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0) {
            onDeleteWidgetId(appWidgetId)
        }
    }

    // -----------------------------------------------------------------------
    // Dynamic Sub-Grid Collision & Free Slot Helpers
    // -----------------------------------------------------------------------

    fun canPlaceOnPage(
        pageIndex: Int,
        rect: GridRect,
        ignoreItemId: String? = null
    ): Boolean {
        if (!rect.isWithinGrid(state.subColumns, state.subRows)) return false
        val page = state.pages.getOrNull(pageIndex) ?: return false
        return page.items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
    }

    private fun canPlaceInList(
        items: List<HomeItem>,
        rect: GridRect,
        subColumns: Int,
        subRows: Int,
        ignoreItemId: String? = null
    ): Boolean {
        if (!rect.isWithinGrid(subColumns, subRows)) return false
        return items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
    }

    private fun findFreeCellInList(
        items: List<HomeItem>,
        subColumns: Int,
        subRows: Int,
        colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        rowSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        preferred: GridCell? = null,
        ignoreItemId: String? = null
    ): GridRect? {
        val cSpan = colSpan.coerceIn(1, subColumns)
        val rSpan = rowSpan.coerceIn(1, subRows)

        if (preferred != null) {
            val c = preferred.col.coerceIn(0, subColumns - cSpan)
            val r = preferred.row.coerceIn(0, subRows - rSpan)
            val direct = GridRect(c, r, cSpan, rSpan)
            if (canPlaceInList(items, direct, subColumns, subRows, ignoreItemId)) return direct
        }

        // First scan full-cell aligned positions so newly added icons line up cleanly
        val wholeCandidates = mutableListOf<GridRect>()
        run {
            var r = 0
            while (r <= subRows - rSpan) {
                var c = 0
                while (c <= subColumns - cSpan) {
                    val rect = GridRect(c, r, cSpan, rSpan)
                    if (canPlaceInList(items, rect, subColumns, subRows, ignoreItemId)) {
                        wholeCandidates.add(rect)
                    }
                    c += HomeGridConfig.SUBGRID_SCALE
                }
                r += HomeGridConfig.SUBGRID_SCALE
            }
        }
        val pool = if (wholeCandidates.isNotEmpty()) {
            wholeCandidates
        } else {
            // Fall back to any half-cell sub-grid slot
            buildList {
                for (r in 0..(subRows - rSpan)) {
                    for (c in 0..(subColumns - cSpan)) {
                        val rect = GridRect(c, r, cSpan, rSpan)
                        if (canPlaceInList(items, rect, subColumns, subRows, ignoreItemId)) {
                            add(rect)
                        }
                    }
                }
            }
        }
        if (pool.isEmpty()) return null
        if (preferred == null) return pool.first()
        return pool.minByOrNull { rect ->
            val dc = rect.col - preferred.col
            val dr = rect.row - preferred.row
            dc * dc + dr * dr
        }
    }

    private fun placeItemWithOverflowPage(
        current: LauncherState,
        targetPageIndex: Int,
        colSpan: Int,
        rowSpan: Int,
        preferred: GridCell? = null,
        builder: (GridRect) -> HomeItem
    ): LauncherState {
        val subCols = current.subColumns
        val subRows = current.subRows
        val safeCSpan = colSpan.coerceIn(1, subCols)
        val safeRSpan = rowSpan.coerceIn(1, subRows)
        val idxSafe = safePageIndex(current, targetPageIndex)
        val targetPage = current.pages[idxSafe]
        val slot = findFreeCellInList(targetPage.items, subCols, subRows, safeCSpan, safeRSpan, preferred)
        return if (slot != null) {
            val item = builder(slot)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == idxSafe) page.copy(items = page.items + item) else page
            }
            current.copy(pages = nextPages)
        } else {
            val item = builder(GridRect(0, 0, safeCSpan, safeRSpan))
            val newPage = HomePage(id = UUID.randomUUID().toString(), items = listOf(item))
            current.copy(pages = current.pages + newPage)
        }
    }

    // -----------------------------------------------------------------------
    // Backup & Restore (keeps unbound widgets as tap-to-restore placeholders if provider is installed)
    // -----------------------------------------------------------------------

    fun exportBackupJson(resolveProvider: (Int) -> String?): String =
        storage.exportBackupJson(state, resolveProvider)

    fun restoreFromBackupJson(
        rawJson: String,
        isWidgetBound: (Int) -> Boolean,
        isProviderInstalled: (String) -> Boolean
    ): Result<RestoreSummary> {
        val parsed = storage.parseBackupJson(rawJson)
        val restoredRaw = parsed.getOrElse { return Result.failure(it) }

        var widgetsNeedRebind = 0
        var skippedUnavailable = 0

        val cleanedPages = restoredRaw.pages.map { page ->
            val keptItems = page.items.mapNotNull { item ->
                if (item is HomeItem.Widget) {
                    when {
                        item.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && isWidgetBound(item.appWidgetId) -> item
                        item.providerComponent != null && isProviderInstalled(item.providerComponent) -> {
                            widgetsNeedRebind++
                            item.copy(appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
                        }
                        else -> {
                            skippedUnavailable++
                            null
                        }
                    }
                } else {
                    item
                }
            }
            page.copy(items = keptItems)
        }.ifEmpty { listOf(HomePage(id = "page_default")) }

        val cleanedFolders = restoredRaw.folders.mapValues { (_, folder) ->
            val keptWidgets = folder.widgets.mapNotNull { fw ->
                when {
                    fw.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && isWidgetBound(fw.appWidgetId) -> fw
                    fw.providerComponent != null && isProviderInstalled(fw.providerComponent) -> {
                        widgetsNeedRebind++
                        fw.copy(appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
                    }
                    else -> {
                        skippedUnavailable++
                        null
                    }
                }
            }
            folder.copy(widgets = keptWidgets)
        }

        val restoredWidgetIds = buildSet {
            cleanedPages.forEach { page ->
                page.items.filterIsInstance<HomeItem.Widget>()
                    .map { it.appWidgetId }
                    .filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }
                    .forEach { add(it) }
            }
            cleanedFolders.values.forEach { folder ->
                folder.widgets.map { it.appWidgetId }
                    .filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }
                    .forEach { add(it) }
            }
        }

        // Delete currently bound widgets not present in the restored layout
        val existingWidgetIds = buildSet {
            state.pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.Widget>()
                    .map { it.appWidgetId }
                    .filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }
                    .forEach { add(it) }
            }
            state.folders.values.forEach { folder ->
                folder.widgets.map { it.appWidgetId }
                    .filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }
                    .forEach { add(it) }
            }
        }
        existingWidgetIds
            .filterNot { it in restoredWidgetIds }
            .forEach { safeDeleteWidgetId(it) }

        val cleanedState = restoredRaw.copy(
            folders = cleanedFolders,
            pages = cleanedPages
        )
        state = cleanedState
        storage.save(cleanedState)

        return Result.success(
            RestoreSummary(
                pageCount = cleanedState.pages.size,
                folderCount = cleanedState.folders.size,
                widgetsNeedRebind = widgetsNeedRebind,
                skippedUnavailableWidgets = skippedUnavailable
            )
        )
    }

    // -----------------------------------------------------------------------
    // Settings & Configurable Grid Size
    // -----------------------------------------------------------------------

    fun setShowClockAndDate(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showClockAndDate = show)) }
    }

    fun setShowPageIndicator(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showPageIndicator = show)) }
    }

    fun setHomeHorizontalMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP
        )
        update { it.copy(settings = it.settings.copy(homeHorizontalMarginDp = clamped)) }
    }

    fun setHomeVerticalMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
        )
        update { it.copy(settings = it.settings.copy(homeVerticalMarginDp = clamped)) }
    }

    fun setIconTilePaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
        )
        update { it.copy(settings = it.settings.copy(iconTilePaddingDp = clamped)) }
    }

    fun resetLayoutSpacing() {
        update {
            it.copy(
                settings = it.settings.copy(
                    homeHorizontalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
                    homeVerticalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
                    iconTilePaddingDp = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP
                )
            )
        }
    }

    fun setHideAppsInDrawerFolders(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideAppsInDrawerFolders = hide)) }
    }

    fun setSubGridPositioning(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(subGridPositioning = enabled)) }
    }

    fun setHideOngoingNotifications(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideOngoingNotifications = hide)) }
    }

    fun setNotificationDynamicHeight(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationDynamicHeight = enabled)) }
    }

    fun setNotificationMaxHeightDp(maxHeightDp: Int) {
        val clamped = maxHeightDp.coerceIn(
            NotificationWidgetConfig.MIN_MAX_HEIGHT_DP,
            NotificationWidgetConfig.MAX_MAX_HEIGHT_DP
        )
        update { it.copy(settings = it.settings.copy(notificationMaxHeightDp = clamped)) }
    }

    fun setNotificationSwipeToCancel(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationSwipeToCancel = enabled)) }
    }

    fun setNotificationCloseButtonOnLeft(onLeft: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationCloseButtonOnLeft = onLeft)) }
    }

    fun setShowMostUsedAppsInDrawer(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showMostUsedAppsInDrawer = show)) }
    }

    fun setShowMostUsedFolderInDrawer(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showMostUsedFolderInDrawer = show)) }
    }

    fun setIconSizePercent(percent: Int) {
        val clamped = percent.coerceIn(
            IconAppearanceConfig.MIN_SIZE_PERCENT,
            IconAppearanceConfig.MAX_SIZE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(iconSizePercent = clamped)) }
    }

    fun setIconShape(shape: IconShapeOption) {
        update { it.copy(settings = it.settings.copy(iconShape = shape)) }
    }

    fun setReshapeLegacyIcons(reshape: Boolean) {
        update { it.copy(settings = it.settings.copy(reshapeLegacyIcons = reshape)) }
    }

    fun setRemoveWidgetPadding(remove: Boolean) {
        update { it.copy(settings = it.settings.copy(removeWidgetPadding = remove)) }
    }

    fun setTransparentStatusBar(transparent: Boolean) {
        update { it.copy(settings = it.settings.copy(transparentStatusBar = transparent)) }
    }

    fun setTransparentNavigationBar(transparent: Boolean) {
        update { it.copy(settings = it.settings.copy(transparentNavigationBar = transparent)) }
    }

    fun setThemeMode(mode: ThemeModeOption) {
        update { it.copy(settings = it.settings.copy(themeMode = mode)) }
    }

    fun setWallpaperThemeVariant(variant: WallpaperThemeVariant) {
        update { it.copy(settings = it.settings.copy(wallpaperThemeVariant = variant)) }
    }

    fun setShowWeatherInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWeatherInNotificationCard = show)) }
    }

    fun setWeatherConfig(
        apiKey: String,
        manualLocation: String,
        useFahrenheit: Boolean
    ) {
        update {
            it.copy(
                settings = it.settings.copy(
                    weatherApiKey = apiKey.trim(),
                    weatherManualLocation = manualLocation.trim(),
                    weatherUseFahrenheit = useFahrenheit
                )
            )
        }
    }

    fun setWeatherUseFahrenheit(useFahrenheit: Boolean) {
        update { it.copy(settings = it.settings.copy(weatherUseFahrenheit = useFahrenheit)) }
    }

    fun setShowCalendarInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showCalendarInNotificationCard = show)) }
    }

    fun setCalendarEventCount(count: Int) {
        val clamped = count.coerceIn(
            CalendarWidgetConfig.MIN_EVENT_COUNT,
            CalendarWidgetConfig.MAX_EVENT_COUNT
        )
        update { it.copy(settings = it.settings.copy(calendarEventCount = clamped)) }
    }

    fun toggleHomeWidgetPadding(itemId: String) {
        update { current ->
            val defaultNoPad = current.settings.removeWidgetPadding
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.Widget && item.id == itemId) {
                            val currentlyRemoved = item.removePadding ?: defaultNoPad
                            item.copy(removePadding = !currentlyRemoved)
                        } else {
                            item
                        }
                    }
                )
            }
            current.copy(pages = nextPages)
        }
    }

    fun toggleFolderWidgetPadding(folderId: String, folderWidgetId: String) {
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val defaultNoPad = current.settings.removeWidgetPadding
            val nextWidgets = folder.widgets.map { fw ->
                if (fw.id == folderWidgetId) {
                    val currentlyRemoved = fw.removePadding ?: defaultNoPad
                    fw.copy(removePadding = !currentlyRemoved)
                } else {
                    fw
                }
            }
            current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
        }
    }

    fun recordAppLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) {
        if (appKey.isBlank()) return
        update { current ->
            val existing = current.appUsageStats[appKey]
            val decayedScore = existing?.effectiveScore(nowMillis) ?: 0.0
            val nextStats = AppUsageStats(
                score = decayedScore + 1.0,
                lastLaunchMillis = nowMillis,
                totalLaunches = (existing?.totalLaunches ?: 0) + 1
            )
            current.copy(appUsageStats = current.appUsageStats + (appKey to nextStats))
        }
    }

    fun clearAppLaunchCounts() {
        update { current ->
            current.copy(appUsageStats = emptyMap())
        }
    }

    fun setDrawerColumns(columns: Int) {
        val clamped = columns.coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS)
        update { it.copy(settings = it.settings.copy(drawerColumns = clamped)) }
    }

    /**
     * Updates Home Screen grid dimensions and safely reflows any out-of-bounds or overlapping items
     * so shrinking the grid never loses icons or clips widgets.
     */
    fun setHomeGridSize(columns: Int, rows: Int) {
        val clampedCols = columns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
        val clampedRows = rows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
        if (clampedCols == state.settings.homeColumns && clampedRows == state.settings.homeRows) return

        update { current ->
            val nextSettings = current.settings.copy(homeColumns = clampedCols, homeRows = clampedRows)
            val subCols = nextSettings.subColumns
            val subRows = nextSettings.subRows

            val overflowItems = mutableListOf<HomeItem>()
            val reflowedPages = current.pages.map { page ->
                val placedOnPage = mutableListOf<HomeItem>()
                page.items.forEach { item ->
                    val cSpan = item.colSpan.coerceIn(1, subCols)
                    val rSpan = item.rowSpan.coerceIn(1, subRows)
                    val slot = findFreeCellInList(
                        items = placedOnPage,
                        subColumns = subCols,
                        subRows = subRows,
                        colSpan = cSpan,
                        rowSpan = rSpan,
                        preferred = GridCell(item.col, item.row)
                    )
                    if (slot != null) {
                        placedOnPage.add(withPosition(item, slot))
                    } else {
                        overflowItems.add(withPosition(item, GridRect(0, 0, cSpan, rSpan)))
                    }
                }
                page.copy(items = placedOnPage)
            }

            var result = current.copy(settings = nextSettings, pages = reflowedPages)
            overflowItems.forEach { item ->
                result = placeItemWithOverflowPage(
                    current = result,
                    targetPageIndex = result.pages.lastIndex,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    preferred = null
                ) { rect ->
                    withPosition(item, rect)
                }
            }
            result
        }
    }

    // -----------------------------------------------------------------------
    // Multi-page Home management
    // -----------------------------------------------------------------------

    fun addHomePage(): Int {
        var newIndex = 0
        update { current ->
            val newPage = HomePage(id = UUID.randomUUID().toString())
            val nextPages = current.pages + newPage
            newIndex = nextPages.lastIndex
            current.copy(pages = nextPages)
        }
        return newIndex
    }

    fun removeHomePage(pageIndex: Int): Boolean {
        if (state.pages.size <= 1) return false
        if (pageIndex !in state.pages.indices) return false
        update { current ->
            val targetPage = current.pages[pageIndex]
            val fallbackIndex = if (pageIndex > 0) pageIndex - 1 else 1
            var mergedState = current.copy(
                pages = current.pages.filterIndexed { idx, _ -> idx != pageIndex }
            )
            val destinationIndex = if (fallbackIndex > pageIndex) fallbackIndex - 1 else fallbackIndex
            targetPage.items.forEach { item ->
                mergedState = placeItemWithOverflowPage(
                    current = mergedState,
                    targetPageIndex = destinationIndex,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    preferred = GridCell(item.col, item.row)
                ) { rect ->
                    withPosition(item, rect)
                }
            }
            mergedState
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Folder Creation, Merging, Linking & Editing
    // -----------------------------------------------------------------------

    fun createDrawerFolder(name: String, appKeys: List<String>): LauncherFolder {
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct()
        )
        update { current ->
            current.copy(
                folders = current.folders + (folder.id to folder),
                drawerFolderIds = current.drawerFolderIds + folder.id
            )
        }
        return folder
    }

    fun createHomeFolder(
        name: String,
        appKeys: List<String>,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): LauncherFolder {
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct()
        )
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val withFolder = current.copy(folders = current.folders + (folder.id to folder))
            placeItemWithOverflowPage(
                current = withFolder,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.FolderRef(
                    id = UUID.randomUUID().toString(),
                    folderId = folder.id,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return folder
    }

    fun mergeAppsIntoHomeFolder(
        draggedAppKey: String,
        draggedHomeItemId: String?,
        targetHomeItemId: String,
        targetAppKey: String,
        targetPageIndex: Int,
        folderName: String = "Folder"
    ): LauncherFolder? {
        if (draggedAppKey == targetAppKey) return null
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = folderName.trim().ifEmpty { "Folder" },
            appKeys = listOf(targetAppKey, draggedAppKey).distinct()
        )
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val targetIdx = safePageIndex(current, targetPageIndex)
            val targetItem = current.pages[targetIdx].items.firstOrNull { it.id == targetHomeItemId }
            val col = targetItem?.col ?: 0
            val row = targetItem?.row ?: 0
            val folderRef = HomeItem.FolderRef(
                id = UUID.randomUUID().toString(),
                folderId = folder.id,
                col = col,
                row = row
            )

            val nextPages = current.pages.mapIndexed { idx, page ->
                val withoutDragged = if (draggedHomeItemId != null) {
                    page.items.filterNot { it.id == draggedHomeItemId }
                } else {
                    page.items
                }
                if (idx == targetIdx) {
                    val replaced = withoutDragged.map { item ->
                        if (item.id == targetHomeItemId) folderRef else item
                    }
                    val finalItems = if (replaced.any { it.id == folderRef.id }) {
                        replaced
                    } else {
                        val slot = findFreeCellInList(
                            items = replaced,
                            subColumns = current.subColumns,
                            subRows = current.subRows,
                            colSpan = iconSpan,
                            rowSpan = iconSpan,
                            preferred = GridCell(col, row)
                        ) ?: GridRect(0, 0, iconSpan, iconSpan)
                        replaced + folderRef.copy(col = slot.col, row = slot.row)
                    }
                    page.copy(items = finalItems)
                } else {
                    page.copy(items = withoutDragged)
                }
            }
            current.copy(
                folders = current.folders + (folder.id to folder),
                pages = nextPages
            )
        }
        return folder
    }

    fun mergeAppsIntoDrawerFolder(
        firstAppKey: String,
        secondAppKey: String,
        folderName: String = "Folder"
    ): LauncherFolder? {
        if (firstAppKey == secondAppKey) return null
        return createDrawerFolder(
            name = folderName,
            appKeys = listOf(firstAppKey, secondAppKey)
        )
    }

    fun dropAppIntoFolder(
        folderId: String,
        appKey: String,
        draggedHomeItemId: String? = null
    ) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        val updatedFolder = if (appKey in existing.appKeys) {
            existing
        } else {
            existing.copy(appKeys = existing.appKeys + appKey)
        }
        update { current ->
            val nextPages = if (draggedHomeItemId != null) {
                current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
                }
            } else {
                current.pages
            }
            current.copy(
                folders = current.folders + (folderId to updatedFolder),
                pages = nextPages
            )
        }
    }

    fun linkFolderToHome(
        folderId: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        if (folderId !in state.folders && !SmartFolders.isSmartFolder(folderId)) return false
        if (state.isFolderOnHome(folderId)) return false
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.FolderRef(
                    id = UUID.randomUUID().toString(),
                    folderId = folderId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun linkFolderToDrawer(folderId: String): Boolean {
        if (folderId == SmartFolders.MOST_USED_ID) {
            if (state.settings.showMostUsedFolderInDrawer) return false
            setShowMostUsedFolderInDrawer(true)
            return true
        }
        if (folderId !in state.folders) return false
        if (state.isFolderInDrawer(folderId)) return false
        update { current ->
            current.copy(drawerFolderIds = current.drawerFolderIds + folderId)
        }
        return true
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        if (appKey !in existing.appKeys) return
        update { current ->
            current.copy(
                folders = current.folders + (folderId to existing.copy(appKeys = existing.appKeys.filterNot { it == appKey }))
            )
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        val existing = state.folders[folderId] ?: return
        update { current ->
            current.copy(
                folders = current.folders + (folderId to existing.copy(name = cleaned))
            )
        }
    }

    fun updateFolderApps(folderId: String, appKeys: List<String>) {
        val existing = state.folders[folderId] ?: return
        update { current ->
            current.copy(
                folders = current.folders + (folderId to existing.copy(appKeys = appKeys.distinct()))
            )
        }
    }

    fun addAppToFolder(folderId: String, appKey: String) {
        dropAppIntoFolder(folderId = folderId, appKey = appKey, draggedHomeItemId = null)
    }

    fun unlinkFolderFromHome(folderId: String) {
        val existing = state.folders[folderId]
        val stillInDrawer = folderId in state.drawerFolderIds
        if (!stillInDrawer && existing != null) {
            existing.widgets.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId == folderId })
            }
            val nextFolders = if (folderId in current.drawerFolderIds) {
                current.folders
            } else {
                current.folders - folderId
            }
            current.copy(
                folders = nextFolders,
                pages = nextPages
            )
        }
    }

    fun unlinkFolderFromDrawer(folderId: String) {
        if (folderId == SmartFolders.MOST_USED_ID) {
            setShowMostUsedFolderInDrawer(false)
            return
        }
        val existing = state.folders[folderId]
        val stillOnHome = state.isFolderOnHome(folderId)
        if (!stillOnHome && existing != null) {
            existing.widgets.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val nextDrawer = current.drawerFolderIds.filterNot { it == folderId }
            val nextFolders = if (current.isFolderOnHome(folderId)) {
                current.folders
            } else {
                current.folders - folderId
            }
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer
            )
        }
    }

    fun deleteFolderEverywhere(folderId: String) {
        if (folderId == SmartFolders.MOST_USED_ID) {
            unlinkFolderFromHome(folderId)
            setShowMostUsedFolderInDrawer(false)
            return
        }
        state.folders[folderId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId == folderId })
            }
            current.copy(
                folders = current.folders - folderId,
                drawerFolderIds = current.drawerFolderIds.filterNot { it == folderId },
                pages = nextPages
            )
        }
    }

    // -----------------------------------------------------------------------
    // Folder Widgets (Add, Rebind, Resize, Remove, Move Home <-> Folder)
    // -----------------------------------------------------------------------

    fun addWidgetToFolder(
        folderId: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?
    ) {
        if (folderId !in state.folders) return
        val fw = FolderWidget(
            id = UUID.randomUUID().toString(),
            appWidgetId = appWidgetId,
            heightDp = heightDp.coerceIn(100, 420),
            providerComponent = providerComponent
        )
        update { current ->
            val currentFolder = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (folderId to currentFolder.copy(widgets = currentFolder.widgets + fw))
            )
        }
    }

    fun updateBoundFolderWidgetId(
        folderId: String,
        folderWidgetId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ) {
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val nextWidgets = folder.widgets.map { fw ->
                if (fw.id == folderWidgetId) {
                    fw.copy(
                        appWidgetId = newAppWidgetId,
                        providerComponent = providerComponent ?: fw.providerComponent
                    )
                } else {
                    fw
                }
            }
            current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
        }
    }

    fun resizeFolderWidget(folderId: String, folderWidgetId: String, deltaDp: Int) {
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val nextWidgets = folder.widgets.map { fw ->
                if (fw.id == folderWidgetId) {
                    fw.copy(heightDp = (fw.heightDp + deltaDp).coerceIn(90, 460))
                } else {
                    fw
                }
            }
            current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
        }
    }

    fun removeWidgetFromFolder(folderId: String, folderWidgetId: String) {
        val target = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return
        safeDeleteWidgetId(target.appWidgetId)
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(widgets = folder.widgets.filterNot { it.id == folderWidgetId })
                )
            )
        }
    }

    fun moveHomeWidgetToFolder(widgetItemId: String, targetFolderId: String): Boolean {
        if (targetFolderId !in state.folders) return false
        val widget = state.pages.asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.Widget>()
            .firstOrNull { it.id == widgetItemId } ?: return false

        val folderWidget = FolderWidget(
            id = UUID.randomUUID().toString(),
            appWidgetId = widget.appWidgetId,
            heightDp = widget.heightDp.coerceIn(110, 420),
            providerComponent = widget.providerComponent,
            removePadding = widget.removePadding
        )

        update { current ->
            val currentFolder = current.folders[targetFolderId] ?: return@update current
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == widgetItemId })
            }
            current.copy(
                folders = current.folders + (
                    targetFolderId to currentFolder.copy(widgets = currentFolder.widgets + folderWidget)
                ),
                pages = nextPages
            )
        }
        return true
    }

    fun moveFolderWidgetToHome(
        folderId: String,
        folderWidgetId: String,
        targetPageIndex: Int
    ): Boolean {
        val fw = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return false
        val rowSpanSub = ((fw.heightDp / 95f).toInt().coerceIn(1, 3)) * HomeGridConfig.SUBGRID_SCALE

        update { current ->
            val currentFolder = current.folders[folderId] ?: return@update current
            val withoutFolderWidget = current.copy(
                folders = current.folders + (
                    folderId to currentFolder.copy(widgets = currentFolder.widgets.filterNot { it.id == folderWidgetId })
                )
            )
            placeItemWithOverflowPage(
                current = withoutFolderWidget,
                targetPageIndex = targetPageIndex,
                colSpan = current.subColumns,
                rowSpan = rowSpanSub.coerceIn(1, current.subRows),
                preferred = null
            ) { rect ->
                HomeItem.Widget(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = fw.appWidgetId,
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    heightDp = fw.heightDp,
                    providerComponent = fw.providerComponent,
                    removePadding = fw.removePadding
                )
            }
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Home Screen Sub-Grid Placement, Movement & Resizing
    // -----------------------------------------------------------------------

    fun addAppToHome(
        appKey: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.AppShortcut && it.appKey == appKey
        }
        if (alreadyOnPage) return false
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.AppShortcut(
                    id = UUID.randomUUID().toString(),
                    appKey = appKey,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun moveHomeItemToCell(
        itemId: String,
        targetPageIndex: Int,
        targetCell: GridCell
    ): Boolean {
        val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (sourcePageIndex == -1) return false
        val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
        val targetIdx = safePageIndex(state, targetPageIndex)
        val subCols = state.subColumns
        val subRows = state.subRows

        val clampedCol = targetCell.col.coerceIn(0, subCols - item.colSpan)
        val clampedRow = targetCell.row.coerceIn(0, subRows - item.rowSpan)
        val desiredRect = GridRect(clampedCol, clampedRow, item.colSpan, item.rowSpan)

        val targetItems = state.pages[targetIdx].items
        val finalRect = if (canPlaceInList(targetItems, desiredRect, subCols, subRows, ignoreItemId = itemId)) {
            desiredRect
        } else if (sourcePageIndex != targetIdx) {
            findFreeCellInList(
                items = targetItems,
                subColumns = subCols,
                subRows = subRows,
                colSpan = item.colSpan,
                rowSpan = item.rowSpan,
                preferred = GridCell(clampedCol, clampedRow),
                ignoreItemId = itemId
            ) ?: return false
        } else {
            return false
        }

        val movedItem = withPosition(item, finalRect)
        update { current ->
            val nextPages = current.pages.mapIndexed { idx, page ->
                when {
                    sourcePageIndex == targetIdx && idx == targetIdx -> {
                        page.copy(items = page.items.map { if (it.id == itemId) movedItem else it })
                    }
                    idx == sourcePageIndex -> {
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    idx == targetIdx -> {
                        page.copy(items = page.items + movedItem)
                    }
                    else -> page
                }
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    fun moveHomeItemToPage(itemId: String, targetPageIndex: Int): Boolean {
        val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (sourcePageIndex == -1) return false
        val targetIdx = safePageIndex(state, targetPageIndex)
        if (sourcePageIndex == targetIdx) return false
        val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
        return moveHomeItemToCell(itemId, targetIdx, GridCell(item.col, item.row))
    }

    fun swapHomeItemsOnPage(pageIndex: Int, itemIdA: String, itemIdB: String) {
        if (itemIdA == itemIdB) return
        if (pageIndex !in state.pages.indices) return
        val page = state.pages[pageIndex]
        val itemA = page.items.firstOrNull { it.id == itemIdA } ?: return
        val itemB = page.items.firstOrNull { it.id == itemIdB } ?: return
        if (itemA.colSpan != itemB.colSpan || itemA.rowSpan != itemB.rowSpan) return

        val rectA = itemA.gridRect()
        val rectB = itemB.gridRect()
        update { current ->
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIndex) {
                    p
                } else {
                    p.copy(
                        items = p.items.map { item ->
                            when (item.id) {
                                itemIdA -> withPosition(item, rectB)
                                itemIdB -> withPosition(item, rectA)
                                else -> item
                            }
                        }
                    )
                }
            }
            current.copy(pages = nextPages)
        }
    }

    // -----------------------------------------------------------------------
    // Pinned Shortcuts (Home & Folder management)
    // -----------------------------------------------------------------------

    fun addPinnedShortcutToHome(
        shortcut: PinnedShortcut,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ) {
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val withShortcut = current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (shortcut.id to shortcut)
            )
            placeItemWithOverflowPage(
                current = withShortcut,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = shortcut.id,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }

    fun addPinnedShortcutToFolder(
        shortcut: PinnedShortcut,
        folderId: String
    ): Boolean {
        if (SmartFolders.isSmartFolder(folderId)) return false
        if (folderId !in state.folders) return false
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val nextIds = if (shortcut.id in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + shortcut.id
            current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (shortcut.id to shortcut),
                folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds))
            )
        }
        return true
    }

    fun addPinnedShortcutToDrawer(shortcut: PinnedShortcut) {
        update { current ->
            val nextDrawer = if (shortcut.id in current.drawerShortcutIds) {
                current.drawerShortcutIds
            } else {
                current.drawerShortcutIds + shortcut.id
            }
            current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (shortcut.id to shortcut),
                drawerShortcutIds = nextDrawer
            )
        }
    }

    fun linkPinnedShortcutToDrawer(shortcutId: String): Boolean {
        if (shortcutId !in state.pinnedShortcuts) return false
        if (shortcutId in state.drawerShortcutIds) return false
        update { current ->
            current.copy(drawerShortcutIds = current.drawerShortcutIds + shortcutId)
        }
        return true
    }

    fun removeShortcutFromDrawer(shortcutId: String) {
        if (shortcutId !in state.drawerShortcutIds) return
        update { current ->
            current.copy(drawerShortcutIds = current.drawerShortcutIds.filterNot { it == shortcutId })
        }
    }

    fun pinDrawerShortcutToHome(
        shortcutId: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        if (shortcutId !in state.pinnedShortcuts) return false
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
        }
        if (alreadyOnPage) return false
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = shortcutId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun dropPinnedShortcutIntoFolder(
        folderId: String,
        shortcutId: String,
        draggedHomeItemId: String? = null,
        removeFromDrawer: Boolean = false
    ): Boolean {
        if (SmartFolders.isSmartFolder(folderId)) return false
        if (folderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val nextIds = if (shortcutId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + shortcutId
            val nextPages = if (draggedHomeItemId != null) {
                current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
                }
            } else {
                current.pages
            }
            val nextDrawer = if (removeFromDrawer) {
                current.drawerShortcutIds.filterNot { it == shortcutId }
            } else {
                current.drawerShortcutIds
            }
            current.copy(
                folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds)),
                drawerShortcutIds = nextDrawer,
                pages = nextPages
            )
        }
        return true
    }

    fun moveFolderShortcutToHome(
        folderId: String,
        shortcutId: String,
        targetPageIndex: Int
    ): Boolean {
        if (shortcutId !in state.pinnedShortcuts) return false
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val folder = current.folders[folderId]
            val withoutInFolder = if (folder != null) {
                current.copy(
                    folders = current.folders + (
                        folderId to folder.copy(shortcutIds = folder.shortcutIds.filterNot { it == shortcutId })
                    )
                )
            } else {
                current
            }
            placeItemWithOverflowPage(
                current = withoutInFolder,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = null
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = shortcutId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun removeShortcutFromFolder(folderId: String, shortcutId: String) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        if (shortcutId !in existing.shortcutIds) return
        update { current ->
            current.copy(
                folders = current.folders + (
                    folderId to existing.copy(shortcutIds = existing.shortcutIds.filterNot { it == shortcutId })
                )
            )
        }
    }

    fun removeHomeItem(itemId: String) {
        val target = state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == itemId }
            ?: return
        when (target) {
            is HomeItem.FolderRef -> unlinkFolderFromHome(target.folderId)
            is HomeItem.Widget -> {
                safeDeleteWidgetId(target.appWidgetId)
                update { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
            is HomeItem.AppShortcut,
            is HomeItem.NotificationCard,
            is HomeItem.LockScreenShortcut,
            is HomeItem.PinnedShortcutRef -> {
                update { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
        }
    }

    fun addWidgetToHome(
        appWidgetId: Int,
        heightDp: Int,
        colSpanFullCells: Int,
        rowSpanFullCells: Int,
        pageIndex: Int,
        providerComponent: String?
    ) {
        update { current ->
            val subCSpan = (colSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subColumns)
            val subRSpan = (rowSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subRows)
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = subCSpan,
                rowSpan = subRSpan,
                preferred = null
            ) { rect ->
                HomeItem.Widget(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = appWidgetId,
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    heightDp = heightDp.coerceIn(100, 480),
                    providerComponent = providerComponent
                )
            }
        }
    }

    fun updateBoundHomeWidgetId(
        itemId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ) {
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.Widget && item.id == itemId) {
                            item.copy(
                                appWidgetId = newAppWidgetId,
                                providerComponent = providerComponent ?: item.providerComponent
                            )
                        } else {
                            item
                        }
                    }
                )
            }
            current.copy(pages = nextPages)
        }
    }

    fun addNotificationCardToHome(pageIndex: Int) {
        update { current ->
            val defaultRowSpan = (2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = current.subColumns,
                rowSpan = defaultRowSpan,
                preferred = null
            ) { rect ->
                HomeItem.NotificationCard(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan
                )
            }
        }
    }

    fun addLockShortcutToHome(pageIndex: Int, preferredCell: GridCell? = null) {
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.LockScreenShortcut(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }

    /**
     * Resizes a Home widget or built-in Notification card in half-cell sub-grid units.
     * Supports 0.5-cell precision (e.g. 1.5 x 2.5 cells).
     */
    fun resizeWidgetSpan(
        itemId: String,
        newSubColSpan: Int,
        newSubRowSpan: Int
    ): Boolean {
        val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (pageIdx == -1) return false
        val page = state.pages[pageIdx]
        val existing = page.items.firstOrNull { it.id == itemId } ?: return false
        val subCols = state.subColumns
        val subRows = state.subRows

        val (minColSpan, minRowSpan) = when (existing) {
            is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
            is HomeItem.NotificationCard -> 3 to 2 // 1.5 x 1.0 cell minimum
            else -> return false
        }

        val targetColSpan = newSubColSpan.coerceIn(minColSpan, subCols)
        val targetRowSpan = newSubRowSpan.coerceIn(minRowSpan, subRows)
        if (targetColSpan == existing.colSpan && targetRowSpan == existing.rowSpan) return true

        val clampedCol = existing.col.coerceIn(0, subCols - targetColSpan)
        val clampedRow = existing.row.coerceIn(0, subRows - targetRowSpan)
        val candidate = GridRect(clampedCol, clampedRow, targetColSpan, targetRowSpan)

        if (!canPlaceInList(page.items, candidate, subCols, subRows, ignoreItemId = itemId)) {
            return false
        }

        update { current ->
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) {
                    p
                } else {
                    p.copy(
                        items = p.items.map { item ->
                            when {
                                item.id != itemId -> item
                                item is HomeItem.Widget -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan,
                                    heightDp = (candidate.rowSpan * 48).coerceIn(90, 560)
                                )
                                item is HomeItem.NotificationCard -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan
                                )
                                else -> item
                            }
                        }
                    )
                }
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    /**
     * Resizes a Home widget or built-in Notification card to an explicit sub-grid [GridRect],
     * enabling smooth resizing from all 4 corners and all 4 edges (top, bottom, left, right).
     * Automatically slides along obstacles on diagonal drags and stops cleanly at the closest
     * valid boundary. Returns true only if the item's GridRect actually changed.
     */
    fun resizeWidgetRect(
        itemId: String,
        targetRect: GridRect
    ): Boolean {
        val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (pageIdx == -1) return false
        val page = state.pages[pageIdx]
        val existing = page.items.firstOrNull { it.id == itemId } ?: return false
        val subCols = state.subColumns
        val subRows = state.subRows

        val (minColSpan, minRowSpan) = when (existing) {
            is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
            is HomeItem.NotificationCard -> 3 to 2 // 1.5 x 1.0 cell minimum
            else -> return false
        }

        val clampedLeft = targetRect.col.coerceIn(0, (subCols - minColSpan).coerceAtLeast(0))
        val clampedRight = (targetRect.col + targetRect.colSpan).coerceIn(clampedLeft + minColSpan, subCols)
        val clampedTop = targetRect.row.coerceIn(0, (subRows - minRowSpan).coerceAtLeast(0))
        val clampedBottom = (targetRect.row + targetRect.rowSpan).coerceIn(clampedTop + minRowSpan, subRows)

        val desired = GridRect(
            col = clampedLeft,
            row = clampedTop,
            colSpan = clampedRight - clampedLeft,
            rowSpan = clampedBottom - clampedTop
        )

        val existingRect = existing.gridRect()
        if (desired == existingRect) return false

        val candidate = resolveClosestValidResizeRect(
            existingRect = existingRect,
            desiredRect = desired,
            items = page.items,
            subColumns = subCols,
            subRows = subRows,
            ignoreItemId = itemId
        )

        if (candidate == existingRect) return false

        update { current ->
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) {
                    p
                } else {
                    p.copy(
                        items = p.items.map { item ->
                            when {
                                item.id != itemId -> item
                                item is HomeItem.Widget -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan,
                                    heightDp = (candidate.rowSpan * 48).coerceIn(90, 560)
                                )
                                item is HomeItem.NotificationCard -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan
                                )
                                else -> item
                            }
                        }
                    )
                }
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    private fun resolveClosestValidResizeRect(
        existingRect: GridRect,
        desiredRect: GridRect,
        items: List<HomeItem>,
        subColumns: Int,
        subRows: Int,
        ignoreItemId: String
    ): GridRect {
        if (canPlaceInList(items, desiredRect, subColumns, subRows, ignoreItemId)) {
            return desiredRect
        }

        fun stepHorizontal(base: GridRect): GridRect {
            var best = base
            val desiredLeft = desiredRect.col
            val desiredRight = desiredRect.col + desiredRect.colSpan
            val baseLeft = base.col
            val baseRight = base.col + base.colSpan

            if (desiredLeft != baseLeft) {
                val dir = if (desiredLeft < baseLeft) -1 else 1
                var c = baseLeft
                while (c != desiredLeft) {
                    val nextC = c + dir
                    val next = GridRect(nextC, best.row, baseRight - nextC, best.rowSpan)
                    if (next.colSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                        best = next
                        c = nextC
                    } else {
                        break
                    }
                }
            } else if (desiredRight != baseRight) {
                val dir = if (desiredRight > baseRight) 1 else -1
                var r = baseRight
                while (r != desiredRight) {
                    val nextR = r + dir
                    val next = GridRect(best.col, best.row, nextR - best.col, best.rowSpan)
                    if (next.colSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                        best = next
                        r = nextR
                    } else {
                        break
                    }
                }
            }
            return best
        }

        fun stepVertical(base: GridRect): GridRect {
            var best = base
            val desiredTop = desiredRect.row
            val desiredBottom = desiredRect.row + desiredRect.rowSpan
            val baseTop = base.row
            val baseBottom = base.row + base.rowSpan

            if (desiredTop != baseTop) {
                val dir = if (desiredTop < baseTop) -1 else 1
                var t = baseTop
                while (t != desiredTop) {
                    val nextT = t + dir
                    val next = GridRect(best.col, nextT, best.colSpan, baseBottom - nextT)
                    if (next.rowSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                        best = next
                        t = nextT
                    } else {
                        break
                    }
                }
            } else if (desiredBottom != baseBottom) {
                val dir = if (desiredBottom > baseBottom) 1 else -1
                var b = baseBottom
                while (b != desiredBottom) {
                    val nextB = b + dir
                    val next = GridRect(best.col, best.row, best.colSpan, nextB - best.row)
                    if (next.rowSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                        best = next
                        b = nextB
                    } else {
                        break
                    }
                }
            }
            return best
        }

        fun edgeDistance(rect: GridRect): Int {
            val dl = abs(rect.col - desiredRect.col)
            val dr = abs((rect.col + rect.colSpan) - (desiredRect.col + desiredRect.colSpan))
            val dt = abs(rect.row - desiredRect.row)
            val db = abs((rect.row + rect.rowSpan) - (desiredRect.row + desiredRect.rowSpan))
            return dl + dr + dt + db
        }

        val horizThenVert = stepVertical(stepHorizontal(existingRect))
        val vertThenHoriz = stepHorizontal(stepVertical(existingRect))
        return if (edgeDistance(horizThenVert) <= edgeDistance(vertThenHoriz)) {
            horizThenVert
        } else {
            vertThenHoriz
        }
    }

    private fun withPosition(item: HomeItem, rect: GridRect): HomeItem = when (item) {
        is HomeItem.AppShortcut -> item.copy(col = rect.col, row = rect.row)
        is HomeItem.FolderRef -> item.copy(col = rect.col, row = rect.row)
        is HomeItem.Widget -> item.copy(
            col = rect.col,
            row = rect.row,
            colSpan = rect.colSpan,
            rowSpan = rect.rowSpan
        )
        is HomeItem.NotificationCard -> item.copy(
            col = rect.col,
            row = rect.row,
            colSpan = rect.colSpan,
            rowSpan = rect.rowSpan
        )
        is HomeItem.LockScreenShortcut -> item.copy(col = rect.col, row = rect.row)
        is HomeItem.PinnedShortcutRef -> item.copy(col = rect.col, row = rect.row)
    }
}
