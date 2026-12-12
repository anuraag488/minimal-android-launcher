package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherConfig
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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
    var state by mutableStateOf(deduplicateDrawerShortcutsAndContacts(storage.load()))
        private set

    private val saveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LauncherStateSaveThread").apply { isDaemon = true }
    }
    private val pendingSaveState = AtomicReference<LauncherState?>(null)
    private val saveScheduled = AtomicBoolean(false)

    @Volatile
    private var lastKnownDiskTimestamp: Long = storage.lastModifiedMillis()

    private fun enqueueSave(nextState: LauncherState) {
        pendingSaveState.set(nextState)
        if (saveScheduled.compareAndSet(false, true)) {
            runCatching {
                saveExecutor.execute { drainPendingSaves() }
            }.onFailure { err ->
                LauncherLogger.e("LauncherStateHolder", "Async save scheduling failed; falling back to sync save", err)
                saveScheduled.set(false)
                val fallback = pendingSaveState.getAndSet(null)
                if (fallback != null) {
                    lastKnownDiskTimestamp = storage.save(fallback)
                }
            }
        }
    }

    private fun drainPendingSaves() {
        try {
            while (true) {
                val snapshot = pendingSaveState.getAndSet(null) ?: break
                lastKnownDiskTimestamp = storage.save(snapshot)
            }
        } finally {
            saveScheduled.set(false)
            if (pendingSaveState.get() != null && saveScheduled.compareAndSet(false, true)) {
                runCatching { saveExecutor.execute { drainPendingSaves() } }.onFailure { err ->
                    LauncherLogger.e("LauncherStateHolder", "Failed to re-enqueue pending state save", err)
                }
            }
        }
    }

    fun flushPendingSave() {
        val snapshot = pendingSaveState.getAndSet(null)
        if (snapshot != null) {
            lastKnownDiskTimestamp = storage.save(snapshot)
        }
    }

    fun shutdown() {
        flushPendingSave()
        runCatching { saveExecutor.shutdown() }
    }

    private fun update(
        pruneEmptyPages: Boolean = false,
        transform: (LauncherState) -> LauncherState
    ) {
        var next = pruneOrphanPinnedShortcuts(transform(state))
        if (pruneEmptyPages && next.settings.autoRemoveEmptyPages) {
            next = pruneEmptyPagesFromState(next)
        }
        state = next
        enqueueSave(next)
    }

    fun pruneEmptyPagesIfEnabled() {
        if (!state.settings.autoRemoveEmptyPages) return
        if (state.pages.size <= 1 || state.pages.none { it.items.isEmpty() }) return
        update(pruneEmptyPages = true) { it }
    }

    fun reloadFromStorage() {
        // Avoid main-thread disk reads when no external modification occurred or a save is queued
        if (pendingSaveState.get() != null || saveScheduled.get()) return
        val diskMod = storage.lastModifiedMillis()
        if (diskMod <= 0L || diskMod == lastKnownDiskTimestamp) return
        state = deduplicateDrawerShortcutsAndContacts(storage.load())
        lastKnownDiskTimestamp = storage.lastModifiedMillis()
    }

    fun referencedLauncherShortcutIdsForPackage(packageName: String): List<String> {
        if (packageName.isBlank()) return emptyList()
        return state.pinnedShortcuts.values
            .filter { it.packageName == packageName && !it.shortcutId.isNullOrBlank() }
            .mapNotNull { it.shortcutId }
            .distinct()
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
        val page = state.pages.getOrNull(pageIndex) ?: return false
        if (!rect.isWithinGrid(state.subColumns, state.pageMaxSubRows(page))) return false
        return page.items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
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
        val restoredRaw = storage.parseBackupJson(rawJson).getOrElse { return Result.failure(it) }
        val prepared = prepareRestoredState(
            currentState = state,
            restoredRaw = restoredRaw,
            isWidgetBound = isWidgetBound,
            isProviderInstalled = isProviderInstalled
        )
        prepared.widgetIdsToDelete.forEach { safeDeleteWidgetId(it) }
        state = prepared.cleanedState
        pendingSaveState.set(null)
        lastKnownDiskTimestamp = storage.save(prepared.cleanedState)
        return Result.success(prepared.summary)
    }
    // -----------------------------------------------------------------------
    // Settings & Configurable Grid Size
    // -----------------------------------------------------------------------

    fun setShowPageIndicator(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showPageIndicator = show)) }
    }

    fun setAutoRemoveEmptyPages(enabled: Boolean) {
        update(pruneEmptyPages = enabled) {
            it.copy(settings = it.settings.copy(autoRemoveEmptyPages = enabled))
        }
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

    fun setWidgetPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        )
        update {
            it.copy(
                settings = it.settings.copy(
                    widgetPaddingDp = clamped,
                    removeWidgetPadding = clamped == 0
                )
            )
        }
    }

    fun resetLayoutSpacing() {
        update {
            it.copy(
                settings = it.settings.copy(
                    homeHorizontalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
                    homeVerticalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
                    iconTilePaddingDp = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
                    widgetPaddingDp = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
                    removeWidgetPadding = false
                )
            )
        }
    }

    fun setHideFolderAppsMode(mode: HideFolderAppsMode) {
        update { it.copy(settings = it.settings.copy(hideFolderAppsMode = mode)) }
    }

    fun setHideHomeAppsInDrawer(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideHomeAppsInDrawer = hide)) }
    }

    fun setHideFolderAppsInDrawerHighlights(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideFolderAppsInDrawerHighlights = hide)) }
    }

    fun setShowFolderSections(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showFolderSections = show)) }
    }

    fun setFolderColumns(columns: Int) {
        val sanitized = FolderGridConfig.sanitizeColumns(columns)
        update { it.copy(settings = it.settings.copy(folderColumns = sanitized)) }
    }

    fun setFolderRows(rows: Int) {
        val sanitized = FolderGridConfig.sanitizeRows(rows)
        update { it.copy(settings = it.settings.copy(folderRows = sanitized)) }
    }

    fun setFolderSortMode(mode: FolderSortMode) {
        update { it.copy(settings = it.settings.copy(folderSortMode = mode)) }
    }

    fun setSubGridPositioning(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(subGridPositioning = enabled)) }
    }

    fun setLockLayoutEditing(locked: Boolean) {
        update { it.copy(settings = it.settings.copy(lockLayoutEditing = locked)) }
    }

    fun setHideOngoingNotifications(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideOngoingNotifications = hide)) }
    }

    fun setNotificationDynamicHeight(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationDynamicHeight = enabled)) }
    }

    fun setNotificationPushContentBelow(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationPushContentBelow = enabled)) }
    }

    fun setNotificationMaxHeightDp(maxHeightDp: Int) {
        val clamped = maxHeightDp.coerceIn(
            NotificationWidgetConfig.MIN_MAX_HEIGHT_DP,
            NotificationWidgetConfig.MAX_MAX_HEIGHT_DP
        )
        update { it.copy(settings = it.settings.copy(notificationMaxHeightDp = clamped)) }
    }

    fun setShowNotificationsInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationsInNotificationCard = show)) }
    }

    fun setShowWeatherCalendarCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWeatherCalendarCard = show)) }
    }

    fun setPinWeatherCalendarInNotificationCard(pin: Boolean) {
        update { it.copy(settings = it.settings.copy(pinWeatherCalendarInNotificationCard = pin)) }
    }

    fun setShowNotificationBadges(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationBadges = show)) }
    }

    fun setOpenNotificationDialogOnAppTap(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(openNotificationDialogOnAppTap = enabled)) }
    }

    fun setNotificationSwipeLeftAction(action: NotificationSwipeAction) {
        update {
            it.copy(settings = it.settings.copy(notificationSwipeLeftAction = action))
        }
    }

    fun setNotificationSwipeRightAction(action: NotificationSwipeAction) {
        update {
            it.copy(settings = it.settings.copy(notificationSwipeRightAction = action))
        }
    }

    fun setNotificationSnoozeMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            NotificationWidgetConfig.MIN_SNOOZE_MINUTES,
            NotificationWidgetConfig.MAX_SNOOZE_MINUTES
        )
        update { it.copy(settings = it.settings.copy(notificationSnoozeMinutes = clamped)) }
    }

    fun setNotificationCloseButtonMode(show: Boolean, onLeft: Boolean) {
        update {
            it.copy(
                settings = it.settings.copy(
                    showNotificationCloseButton = show,
                    notificationCloseButtonOnLeft = onLeft
                )
            )
        }
    }

    fun setNotificationCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        )
        update { it.copy(settings = it.settings.copy(notificationCornerRadiusDp = clamped)) }
    }

    fun setNotificationTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationTextScalePercent = clamped)) }
    }

    fun setNotificationItemSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
            NotificationWidgetConfig.MAX_ITEM_SPACING_DP
        )
        update { it.copy(settings = it.settings.copy(notificationItemSpacingDp = clamped)) }
    }

    fun setNotificationCardPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        )
        update { it.copy(settings = it.settings.copy(notificationCardPaddingDp = clamped)) }
    }

    fun setShowNotificationCardHeader(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationCardHeader = show)) }
    }

    fun setNotificationMaxVisibleCount(count: Int) {
        val clamped = count.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        )
        update { it.copy(settings = it.settings.copy(notificationMaxVisibleCount = clamped)) }
    }

    fun setAutoCollapseEmptyNotifications(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(autoCollapseEmptyNotifications = enabled)) }
    }

    fun setGroupNotificationsByApp(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(groupNotificationsByApp = enabled)) }
    }

    fun setNotificationHistoryEnabled(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(notificationHistoryEnabled = enabled)) }
    }

    fun setNotificationHistoryLimit(limit: Int) {
        val clamped = limit.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        )
        update { it.copy(settings = it.settings.copy(notificationHistoryLimit = clamped)) }
    }



    fun addOrUpdateNotificationRule(rule: NotificationRule) {
        update { current ->
            val exists = current.notificationRules.any { it.id == rule.id }
            val next = if (exists) {
                current.notificationRules.map { if (it.id == rule.id) rule else it }
            } else {
                current.notificationRules + rule
            }
            current.copy(notificationRules = next)
        }
    }

    fun toggleNotificationRuleEnabled(ruleId: String, enabled: Boolean) {
        update { current ->
            current.copy(
                notificationRules = current.notificationRules.map {
                    if (it.id == ruleId) it.copy(enabled = enabled) else it
                }
            )
        }
    }

    fun deleteNotificationRule(ruleId: String) {
        update { current ->
            current.copy(
                notificationRules = current.notificationRules.filterNot { it.id == ruleId }
            )
        }
    }

    fun setNotificationCardSearchPosition(position: NotificationCardSearchPosition) {
        update { it.copy(settings = it.settings.copy(notificationCardSearchPosition = position)) }
    }

    fun updateNotificationCardOverrides(
        itemId: String,
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?
    ) {
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationCard && item.id == itemId) {
                            item.copy(
                                showNotificationsOverride = showNotificationsOverride,
                                showWeatherCalendarOverride = showWeatherCalendarOverride,
                                pinWeatherCalendarOverride = pinWeatherCalendarOverride,
                                searchPositionOverride = searchPositionOverride,
                                enabledContainerIdsOverride = enabledContainerIdsOverride?.distinct()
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

    fun addOrUpdateNotificationCardContainer(container: NotificationCardItemContainer) {
        update { current ->
            val exists = current.notificationCardContainers.any { it.id == container.id }
            val next = if (exists) {
                current.notificationCardContainers.map { if (it.id == container.id) container else it }
            } else {
                current.notificationCardContainers + container
            }
            current.copy(notificationCardContainers = next)
        }
    }

    fun toggleNotificationCardContainerEnabled(containerId: String, enabled: Boolean) {
        update { current ->
            current.copy(
                notificationCardContainers = current.notificationCardContainers.map {
                    if (it.id == containerId) it.copy(enabled = enabled) else it
                }
            )
        }
    }

    fun deleteNotificationCardContainer(containerId: String) {
        update { current ->
            current.copy(
                notificationCardContainers = current.notificationCardContainers.filterNot { it.id == containerId }
            )
        }
    }

    fun moveNotificationCardContainer(containerId: String, delta: Int) {
        update { current ->
            val list = current.notificationCardContainers.toMutableList()
            val idx = list.indexOfFirst { it.id == containerId }
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx < 0 || idx == targetIdx) return@update current
            val moved = list.removeAt(idx)
            list.add(targetIdx, moved)
            current.copy(notificationCardContainers = list)
        }
    }

    fun setShowMostUsedFolderInDrawer(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showMostUsedFolderInDrawer = show)) }
    }

    fun setShowNotificationsFolderInDrawer(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationsFolderInDrawer = show)) }
    }

    fun setShowDrawerSections(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showDrawerSections = show)) }
    }

    fun setDrawerSectionOrder(order: List<DrawerSectionOption>) {
        val sanitized = DrawerSectionOption.sanitizeOrder(order)
        update { it.copy(settings = it.settings.copy(drawerSectionOrder = sanitized)) }
    }

    fun moveDrawerSection(section: DrawerSectionOption, delta: Int) {
        val currentOrder = DrawerSectionOption.sanitizeOrder(state.settings.drawerSectionOrder).toMutableList()
        val idx = currentOrder.indexOf(section)
        val targetIdx = (idx + delta).coerceIn(0, currentOrder.lastIndex)
        if (idx < 0 || idx == targetIdx) return
        val moved = currentOrder.removeAt(idx)
        currentOrder.add(targetIdx, moved)
        setDrawerSectionOrder(currentOrder)
    }

    fun toggleDrawerSectionVisibility(section: DrawerSectionOption) {
        update { current ->
            val nextHidden = if (section in current.settings.hiddenDrawerSections) {
                current.settings.hiddenDrawerSections - section
            } else {
                current.settings.hiddenDrawerSections + section
            }
            current.copy(
                settings = current.settings.copy(
                    hiddenDrawerSections = nextHidden,
                    showMostUsedAppsInDrawer = DrawerSectionOption.MOST_USED !in nextHidden,
                    showRecentSearchesInDrawer = DrawerSectionOption.RECENT_SEARCHES !in nextHidden
                )
            )
        }
    }

    fun resetDrawerSectionOrder() {
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    drawerSectionOrder = DrawerSectionOption.DEFAULT_ORDER,
                    hiddenDrawerSections = emptySet(),
                    showMostUsedAppsInDrawer = true,
                    showRecentSearchesInDrawer = true
                )
            )
        }
    }

    fun setShowMostUsedFolderSections(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showMostUsedFolderSections = show)) }
    }

    fun setMostUsedIncludeApps(include: Boolean) {
        update { it.copy(settings = it.settings.copy(mostUsedIncludeApps = include)) }
    }

    fun setMostUsedIncludeShortcuts(include: Boolean) {
        update { it.copy(settings = it.settings.copy(mostUsedIncludeShortcuts = include)) }
    }

    fun setMostUsedIncludeContacts(include: Boolean) {
        update { it.copy(settings = it.settings.copy(mostUsedIncludeContacts = include)) }
    }

    fun setMostUsedFolderLimit(limit: Int) {
        val clamped = limit.coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT)
        update { it.copy(settings = it.settings.copy(mostUsedFolderLimit = clamped)) }
    }

    fun setRecentSearchIncludeApps(include: Boolean) {
        update { it.copy(settings = it.settings.copy(recentSearchIncludeApps = include)) }
    }

    fun setRecentSearchIncludeShortcuts(include: Boolean) {
        update { it.copy(settings = it.settings.copy(recentSearchIncludeShortcuts = include)) }
    }

    fun setRecentSearchIncludeContacts(include: Boolean) {
        update { it.copy(settings = it.settings.copy(recentSearchIncludeContacts = include)) }
    }

    fun setRecentSearchIncludeFolders(include: Boolean) {
        update { it.copy(settings = it.settings.copy(recentSearchIncludeFolders = include)) }
    }

    fun setRecentSearchLimit(limit: Int) {
        val clamped = limit.coerceIn(
            RecentSearchConfig.MIN_LIMIT,
            RecentSearchConfig.MAX_LIMIT
        )
        update { it.copy(settings = it.settings.copy(recentSearchLimit = clamped)) }
    }

    fun setRecentSearchStyle(style: RecentSearchStyleOption) {
        update { it.copy(settings = it.settings.copy(recentSearchStyle = style)) }
    }

    fun setRecentSearchCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            RecentSearchConfig.MIN_CORNER_RADIUS_DP,
            RecentSearchConfig.MAX_CORNER_RADIUS_DP
        )
        update { it.copy(settings = it.settings.copy(recentSearchCornerRadiusDp = clamped)) }
    }

    fun recordRecentSearchItem(item: RecentSearchItem) {
        update { current ->
            val next = (listOf(item) + current.recentSearchItems.filterNot { it.id == item.id })
                .take(RecentSearchConfig.STORAGE_MAX_ITEMS)
            current.copy(recentSearchItems = next)
        }
    }

    fun recordRecentSearchContact(contact: CachedContact) {
        if (contact.lookupKey.isBlank()) return
        val entry = RecentSearchItem.Contact(contact.lookupKey)
        update { current ->
            val next = (listOf(entry) + current.recentSearchItems.filterNot { it.id == entry.id })
                .take(RecentSearchConfig.STORAGE_MAX_ITEMS)
            current.copy(
                cachedContacts = current.cachedContacts + (contact.lookupKey to contact),
                recentSearchItems = next
            )
        }
    }

    fun removeRecentSearchItem(itemId: String) {
        if (itemId.isBlank()) return
        update { current ->
            current.copy(recentSearchItems = current.recentSearchItems.filterNot { it.id == itemId })
        }
    }

    fun clearRecentSearchItems() {
        update { current ->
            current.copy(recentSearchItems = emptyList())
        }
    }

    fun setIconSizePercent(percent: Int) {
        val clamped = percent.coerceIn(
            IconAppearanceConfig.MIN_SIZE_PERCENT,
            IconAppearanceConfig.MAX_SIZE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(iconSizePercent = clamped)) }
    }

    fun setIconLabelSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(
            IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            IconAppearanceConfig.MAX_LABEL_SIZE_SP
        )
        update { it.copy(settings = it.settings.copy(iconLabelSizeSp = clamped)) }
    }

    fun setShowIconLabelBackground(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showIconLabelBackground = show)) }
    }

    fun setIconShape(shape: IconShapeOption) {
        update { it.copy(settings = it.settings.copy(iconShape = shape)) }
    }

    fun setNormalizeIconSizes(normalize: Boolean) {
        update { it.copy(settings = it.settings.copy(normalizeIconSizes = normalize)) }
    }

    fun setReshapeLegacyIcons(reshape: Boolean) {
        update { it.copy(settings = it.settings.copy(reshapeLegacyIcons = reshape)) }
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

    fun setWallpaperColorSource(source: WallpaperColorSource) {
        update { it.copy(settings = it.settings.copy(wallpaperColorSource = source)) }
    }

    fun setThemeAccent(accent: ThemeAccentOption) {
        update { it.copy(settings = it.settings.copy(themeAccent = accent)) }
    }

    fun setSurfaceOpacityPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        )
        update { it.copy(settings = it.settings.copy(surfaceOpacityPercent = clamped)) }
    }

    fun setGlassBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        )
        update { it.copy(settings = it.settings.copy(glassBlurRadiusDp = clamped)) }
    }

    fun setShowWidgetBorders(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWidgetBorders = show)) }
    }



    fun setShowWeatherInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWeatherInNotificationCard = show)) }
    }

    fun setWeatherConfig(
        apiKey: String,
        manualLocation: String,
        useFahrenheit: Boolean,
        updateIntervalMinutes: Int = state.settings.weatherUpdateIntervalMinutes,
        showFeelsLike: Boolean = state.settings.weatherShowFeelsLike,
        showHighLow: Boolean = state.settings.weatherShowHighLow,
        showHumidity: Boolean = state.settings.weatherShowHumidity,
        showPrecipitation: Boolean = state.settings.weatherShowPrecipitation,
        showWind: Boolean = state.settings.weatherShowWind,
        showSunrise: Boolean = state.settings.weatherShowSunrise,
        showSunset: Boolean = state.settings.weatherShowSunset
    ) {
        val clampedInterval = updateIntervalMinutes.coerceIn(
            WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES,
            WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES
        )
        update {
            it.copy(
                settings = it.settings.copy(
                    weatherApiKey = apiKey.trim(),
                    weatherManualLocation = manualLocation.trim(),
                    weatherUseFahrenheit = useFahrenheit,
                    weatherUpdateIntervalMinutes = clampedInterval,
                    weatherShowFeelsLike = showFeelsLike,
                    weatherShowHighLow = showHighLow,
                    weatherShowHumidity = showHumidity,
                    weatherShowPrecipitation = showPrecipitation,
                    weatherShowWind = showWind,
                    weatherShowSunrise = showSunrise,
                    weatherShowSunset = showSunset
                )
            )
        }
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
            val defaultZero = current.settings.widgetPaddingDp == 0
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.Widget && item.id == itemId) {
                            val currentlyRemoved = item.removePadding ?: defaultZero
                            val nextRemove = !currentlyRemoved
                            item.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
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
            val defaultZero = current.settings.widgetPaddingDp == 0
            val nextWidgets = folder.widgets.map { fw ->
                if (fw.id == folderWidgetId) {
                    val currentlyRemoved = fw.removePadding ?: defaultZero
                    val nextRemove = !currentlyRemoved
                    fw.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
                } else {
                    fw
                }
            }
            current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
        }
    }

    private fun incrementUsageStat(
        current: Map<String, AppUsageStats>,
        usageKey: String,
        nowMillis: Long
    ): Map<String, AppUsageStats> {
        val existing = current[usageKey]
        val decayedScore = existing?.effectiveScore(nowMillis) ?: 0.0
        val nextStats = AppUsageStats(
            score = decayedScore + 1.0,
            lastLaunchMillis = nowMillis,
            totalLaunches = (existing?.totalLaunches ?: 0) + 1
        )
        return current + (usageKey to nextStats)
    }

    fun recordAppLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) {
        if (appKey.isBlank()) return
        update { current ->
            current.copy(appUsageStats = incrementUsageStat(current.appUsageStats, appKey, nowMillis))
        }
    }

    fun recordShortcutLaunch(shortcutId: String, nowMillis: Long = System.currentTimeMillis()) {
        if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return
        val usageKey = MostUsedKeys.forShortcut(shortcutId)
        update { current ->
            current.copy(appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis))
        }
    }

    /**
     * Caches and records usage for a dynamic/manifest app shortcut launched from an app's menu
     * (reusing an existing matching PinnedShortcut if already present).
     */
    fun recordAppShortcutLaunch(
        shortcut: PinnedShortcut,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        var resolvedId = shortcut.id
        update { current ->
            val existing = current.pinnedShortcuts.values.firstOrNull { candidate ->
                candidate.packageName == shortcut.packageName &&
                    !candidate.shortcutId.isNullOrBlank() &&
                    candidate.shortcutId == shortcut.shortcutId
            }
            val targetId = existing?.id ?: shortcut.id
            resolvedId = targetId
            val nextShortcuts = if (existing != null) {
                current.pinnedShortcuts + (
                    existing.id to existing.copy(
                        label = shortcut.label,
                        iconBase64 = shortcut.iconBase64 ?: existing.iconBase64
                    )
                )
            } else {
                current.pinnedShortcuts + (shortcut.id to shortcut)
            }
            val usageKey = MostUsedKeys.forShortcut(targetId)
            current.copy(
                pinnedShortcuts = nextShortcuts,
                appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis)
            )
        }
        return resolvedId
    }

    fun recordContactInteraction(
        contact: CachedContact,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (contact.lookupKey.isBlank()) return
        val usageKey = MostUsedKeys.forContact(contact.lookupKey)
        update { current ->
            current.copy(
                cachedContacts = current.cachedContacts + (contact.lookupKey to contact),
                appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis)
            )
        }
    }

    fun removeFromMostUsed(usageKey: String) {
        if (usageKey.isBlank()) return
        update { current ->
            current.copy(appUsageStats = current.appUsageStats - usageKey)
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

    fun setDrawerHeightPercent(percent: Int) {
        val clamped = percent.coerceIn(
            DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
            DrawerLayoutConfig.MAX_HEIGHT_PERCENT
        )
        update { it.copy(settings = it.settings.copy(drawerHeightPercent = clamped)) }
    }

    fun setDrawerScrollToExpandHeight(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(drawerScrollToExpandHeight = enabled)) }
    }

    fun setDrawerScrollMode(mode: DrawerScrollMode) {
        update { it.copy(settings = it.settings.copy(drawerScrollMode = mode)) }
    }

    fun setDrawerSearchBarPosition(position: DrawerSearchBarPosition) {
        update { it.copy(settings = it.settings.copy(drawerSearchBarPosition = position)) }
    }

    fun setDrawerAzRailPosition(position: DrawerAzRailPosition) {
        update { it.copy(settings = it.settings.copy(drawerAzRailPosition = position)) }
    }

    fun setDrawerAzPadPosition(position: DrawerAzPadPosition) {
        update { it.copy(settings = it.settings.copy(drawerAzPadPosition = position)) }
    }

    fun setDrawerAzPadWidthPercent(percent: Int) {
        val clamped = percent.coerceIn(
            DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
            DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
        )
        update { it.copy(settings = it.settings.copy(drawerAzPadWidthPercent = clamped)) }
    }

    fun setDrawerAzPadDimBackground(dim: Boolean) {
        update { it.copy(settings = it.settings.copy(drawerAzPadDimBackground = dim)) }
    }

    fun setDrawerScrollTopPosition(position: DrawerScrollTopPosition) {
        update { it.copy(settings = it.settings.copy(drawerScrollTopPosition = position)) }
    }

    fun setDrawerSortMode(mode: DrawerSortMode) {
        update { it.copy(settings = it.settings.copy(drawerSortMode = mode)) }
    }

    fun setResetDrawerSortOnBack(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(resetDrawerSortOnBack = enabled)) }
    }

    fun togglePinAppInDrawer(appKey: String): Boolean {
        if (appKey.isBlank()) return false
        var nowPinned = false
        val token = DrawerPinnedItemKeys.forApp(appKey)
        update { current ->
            val currentOrder = current.orderedPinnedDrawerItemTokens()
            if (appKey in current.pinnedDrawerAppKeys) {
                nowPinned = false
                current.copy(
                    pinnedDrawerAppKeys = current.pinnedDrawerAppKeys.filterNot { it == appKey },
                    pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
                )
            } else {
                nowPinned = true
                val hiddenToken = DrawerHiddenItemKeys.forApp(appKey)
                current.copy(
                    pinnedDrawerAppKeys = current.pinnedDrawerAppKeys + appKey,
                    pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                    hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
                )
            }
        }
        return nowPinned
    }

    fun togglePinShortcutInDrawer(shortcutId: String): Boolean {
        if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return false
        var nowPinned = false
        val token = DrawerPinnedItemKeys.forShortcut(shortcutId)
        update { current ->
            val currentOrder = current.orderedPinnedDrawerItemTokens()
            if (shortcutId in current.pinnedDrawerShortcutIds) {
                nowPinned = false
                current.copy(
                    pinnedDrawerShortcutIds = current.pinnedDrawerShortcutIds.filterNot { it == shortcutId },
                    pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
                )
            } else {
                nowPinned = true
                val hiddenToken = DrawerHiddenItemKeys.forShortcut(shortcutId)
                val nextDrawer = if (shortcutId in current.drawerShortcutIds) {
                    current.drawerShortcutIds
                } else {
                    current.drawerShortcutIds + shortcutId
                }
                current.copy(
                    drawerShortcutIds = nextDrawer,
                    pinnedDrawerShortcutIds = current.pinnedDrawerShortcutIds + shortcutId,
                    pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                    hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
                )
            }
        }
        return nowPinned
    }

    fun setPinnedDrawerItemOrder(orderedTokens: List<String>) {
        val clean = orderedTokens.distinct()
        update { current ->
            val currentTokens = current.orderedPinnedDrawerItemTokens()
            val currentSet = currentTokens.toSet()
            val sanitized = (clean.filter { it in currentSet } + currentTokens.filterNot { it in clean }).distinct()
            current.copy(
                pinnedDrawerItemOrder = sanitized,
                pinnedDrawerAppKeys = sanitized.mapNotNull { DrawerPinnedItemKeys.appKeyFrom(it) },
                pinnedDrawerShortcutIds = sanitized.mapNotNull { DrawerPinnedItemKeys.shortcutIdFrom(it) }
            )
        }
    }

    fun movePinnedDrawerItem(token: String, delta: Int) {
        val ordered = state.orderedPinnedDrawerItemTokens().toMutableList()
        val idx = ordered.indexOf(token)
        val targetIdx = (idx + delta).coerceIn(0, ordered.lastIndex)
        if (idx < 0 || idx == targetIdx) return
        val moved = ordered.removeAt(idx)
        ordered.add(targetIdx, moved)
        setPinnedDrawerItemOrder(ordered)
    }

    fun toggleHideDrawerItem(hiddenKey: String): Boolean {
        if (hiddenKey.isBlank()) return false
        var nowHidden = false
        update { current ->
            if (hiddenKey in current.hiddenDrawerItemKeys) {
                nowHidden = false
                current.copy(hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenKey)
            } else {
                nowHidden = true
                current.copy(hiddenDrawerItemKeys = current.hiddenDrawerItemKeys + hiddenKey)
            }
        }
        return nowHidden
    }

    fun setDoubleTapHomeAction(action: HomeGestureAction) {
        update { it.copy(settings = it.settings.copy(doubleTapHomeAction = action)) }
    }

    fun setSwipeUpHomeAction(action: HomeGestureAction) {
        update { it.copy(settings = it.settings.copy(swipeUpHomeAction = action)) }
    }

    fun setSwipeDownHomeAction(action: HomeGestureAction) {
        update { it.copy(settings = it.settings.copy(swipeDownHomeAction = action)) }
    }

    fun setDrawerSwipeDownToClose(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(drawerSwipeDownToClose = enabled)) }
    }

    fun resetGesturesToDefaults() {
        update {
            it.copy(
                settings = it.settings.copy(
                    doubleTapHomeAction = HomeGestureAction.LOCK_SCREEN,
                    swipeUpHomeAction = HomeGestureAction.OPEN_DRAWER,
                    swipeDownHomeAction = HomeGestureAction.OPEN_SEARCH,
                    drawerSwipeDownToClose = true
                )
            )
        }
    }

    /**
     * Updates Home Screen grid dimensions and safely reflows any out-of-bounds or overlapping items
     * so shrinking the grid never loses icons or clips widgets.
     */
    fun setHomeGridSize(columns: Int, rows: Int) {
        val clampedCols = columns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
        val clampedRows = rows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
        if (clampedCols == state.settings.homeColumns && clampedRows == state.settings.homeRows) return
        update { current -> reflowHomeGridSize(current, clampedCols, clampedRows) }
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

    /**
     * Prepends a new Home page on the far left (index 0) and shifts [LauncherState.primaryPageIndex]
     * by +1 so the user's main Home page stays primary.
     */
    fun addHomePageAtLeft(): Int {
        update { current ->
            val newPage = HomePage(id = UUID.randomUUID().toString())
            val nextPages = listOf(newPage) + current.pages
            val nextPrimary = (current.safePrimaryPageIndex + 1).coerceIn(0, nextPages.lastIndex)
            current.copy(
                pages = nextPages,
                primaryPageIndex = nextPrimary
            )
        }
        return 0
    }

    fun setPrimaryHomePage(pageIndex: Int) {
        update { current ->
            val safeIdx = pageIndex.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
            current.copy(primaryPageIndex = safeIdx)
        }
    }

    fun setPageVerticalScrollEnabled(pageIndex: Int, enabled: Boolean) {
        if (pageIndex !in state.pages.indices) return
        if (state.pages[pageIndex].verticalScrollEnabled == enabled) return
        update { current ->
            if (enabled) {
                current.copy(
                    pages = current.pages.mapIndexed { idx, p ->
                        if (idx == pageIndex) p.copy(verticalScrollEnabled = true) else p
                    }
                )
            } else {
                reflowPageVerticalScrollDisabled(current, pageIndex)
            }
        }
    }

    fun removeHomePage(pageIndex: Int, removeContents: Boolean = false): Boolean {
        if (state.pages.size <= 1) return false
        if (pageIndex !in state.pages.indices) return false
        val targetPageSnapshot = state.pages[pageIndex]
        val foldersToDelete = if (removeContents) {
            val otherPageFolderIds = state.pages
                .filterIndexed { idx, _ -> idx != pageIndex }
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<HomeItem.FolderRef>()
                .mapTo(HashSet()) { it.folderId }
            buildSet {
                targetPageSnapshot.items
                    .filterIsInstance<HomeItem.FolderRef>()
                    .forEach { ref ->
                        val fid = ref.folderId
                        val keptElsewhere = fid in state.drawerFolderIds ||
                            state.isFolderNestedInAnyParent(fid) ||
                            fid in otherPageFolderIds
                        if (!keptElsewhere && fid in state.folders) {
                            addAll(collectExclusivelyOwnedSubtree(state, fid))
                        }
                    }
            }
        } else {
            emptySet()
        }
        if (removeContents) {
            targetPageSnapshot.items
                .filterIsInstance<HomeItem.Widget>()
                .forEach { safeDeleteWidgetId(it.appWidgetId) }
            foldersToDelete.forEach { delId ->
                state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
            }
        }
        update { current ->
            val targetPage = current.pages[pageIndex]
            val fallbackIndex = if (pageIndex > 0) pageIndex - 1 else 1
            val nextPages = current.pages.filterIndexed { idx, _ -> idx != pageIndex }
            val nextPrimary = when {
                pageIndex < current.safePrimaryPageIndex -> (current.safePrimaryPageIndex - 1).coerceAtLeast(0)
                else -> current.safePrimaryPageIndex.coerceIn(0, (nextPages.size - 1).coerceAtLeast(0))
            }
            if (removeContents) {
                var cleaned = current.copy(
                    pages = nextPages,
                    primaryPageIndex = nextPrimary
                )
                if (foldersToDelete.isNotEmpty()) {
                    val deletedFolderHiddenTokens = foldersToDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
                    cleaned = cleaned.copy(
                        folders = cleaned.folders - foldersToDelete,
                        hiddenDrawerItemKeys = cleaned.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
                        recentSearchItems = cleaned.recentSearchItems.filterNot {
                            it is RecentSearchItem.Folder && it.folderId in foldersToDelete
                        }
                    )
                }
                val removedShortcutIds = targetPage.items
                    .filterIsInstance<HomeItem.PinnedShortcutRef>()
                    .map { it.shortcutId }
                    .distinct()
                if (removedShortcutIds.isNotEmpty()) {
                    val orphanUsageKeys = removedShortcutIds
                        .filter { sid -> !isShortcutPinnedAnywhere(cleaned, sid) }
                        .map { MostUsedKeys.forShortcut(it) }
                    if (orphanUsageKeys.isNotEmpty()) {
                        cleaned = cleaned.copy(appUsageStats = cleaned.appUsageStats - orphanUsageKeys.toSet())
                    }
                }
                cleaned
            } else {
                var mergedState = current.copy(
                    pages = nextPages,
                    primaryPageIndex = nextPrimary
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
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Folder Creation, Merging, Linking & Editing
    // -----------------------------------------------------------------------

    fun createDrawerFolder(
        name: String,
        appKeys: List<String>,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder {
        val newId = UUID.randomUUID().toString()
        val validChildren = childFolderIds
            .distinct()
            .filter { cid -> cid != newId && !SmartFolders.isSmartFolder(cid) && cid in state.folders }
        val folder = LauncherFolder(
            id = newId,
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct(),
            shortcutIds = shortcutIds.distinct().filter { it in state.pinnedShortcuts },
            contactLookupKeys = contactLookupKeys.distinct().filter { it in state.cachedContacts },
            childFolderIds = validChildren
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
        preferredCell: GridCell? = null,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder {
        val newId = UUID.randomUUID().toString()
        val validChildren = childFolderIds
            .distinct()
            .filter { cid -> cid != newId && !SmartFolders.isSmartFolder(cid) && cid in state.folders }
        val folder = LauncherFolder(
            id = newId,
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct(),
            shortcutIds = shortcutIds.distinct().filter { it in state.pinnedShortcuts },
            contactLookupKeys = contactLookupKeys.distinct().filter { it in state.cachedContacts },
            childFolderIds = validChildren
        )
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val withFolder = current.copy(
                folders = current.folders + (folder.id to folder),
                drawerFolderIds = if (folder.id in current.drawerFolderIds) current.drawerFolderIds else current.drawerFolderIds + folder.id
            )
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
        update(pruneEmptyPages = draggedHomeItemId != null) { current ->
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
                            subRows = current.pageMaxSubRows(current.pages[targetIdx]),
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
                drawerFolderIds = if (folder.id in current.drawerFolderIds) current.drawerFolderIds else current.drawerFolderIds + folder.id,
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
        update(pruneEmptyPages = draggedHomeItemId != null) { current ->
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
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            if (state.settings.showNotificationsFolderInDrawer) return false
            setShowNotificationsFolderInDrawer(true)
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

    fun updateFolderContents(
        folderId: String,
        appKeys: List<String>,
        shortcutIds: List<String>,
        contactLookupKeys: List<String>,
        childFolderIds: List<String>
    ) {
        if (SmartFolders.isSmartFolder(folderId)) return
        if (folderId !in state.folders) return
        update { current ->
            val cur = current.folders[folderId] ?: return@update current
            val cleanApps = appKeys.distinct()
            val cleanShortcuts = shortcutIds.distinct().filter { it in current.pinnedShortcuts }
            val cleanContacts = contactLookupKeys.distinct().filter { it in current.cachedContacts }
            val cleanChildren = childFolderIds
                .distinct()
                .filter { cid ->
                    cid != folderId &&
                        !SmartFolders.isSmartFolder(cid) &&
                        cid in current.folders &&
                        !current.isDescendantFolder(cid, folderId)
                }
            val validTokens = buildSet {
                cleanApps.forEach { add(FolderItemOrderKeys.forApp(it)) }
                cleanShortcuts.forEach { add(FolderItemOrderKeys.forShortcut(it)) }
                cleanContacts.forEach { add(FolderItemOrderKeys.forContact(it)) }
                cleanChildren.forEach { add(FolderItemOrderKeys.forFolder(it)) }
            }
            val nextCustomOrder = if (cur.customItemOrder.isNotEmpty()) {
                cur.customItemOrder.filter { it in validTokens }
            } else {
                cur.customItemOrder
            }
            current.copy(
                folders = current.folders + (
                    folderId to cur.copy(
                        appKeys = cleanApps,
                        shortcutIds = cleanShortcuts,
                        contactLookupKeys = cleanContacts,
                        childFolderIds = cleanChildren,
                        customItemOrder = nextCustomOrder
                    )
                )
            )
        }
    }

    fun addItemsToHomePage(
        pageIndex: Int,
        appKeys: List<String>,
        shortcutIds: List<String>,
        contactLookupKeys: List<String>,
        folderIds: List<String>
    ): Int {
        var addedCount = 0
        folderIds.distinct().forEach { fid ->
            if (linkFolderToHome(fid, pageIndex)) addedCount++
        }
        appKeys.distinct().forEach { key ->
            if (addAppToHome(key, pageIndex)) addedCount++
        }
        shortcutIds.distinct().forEach { sid ->
            if (pinDrawerShortcutToHome(sid, pageIndex)) addedCount++
        }
        contactLookupKeys.distinct().forEach { lk ->
            if (pinCachedContactToHome(lk, pageIndex)) addedCount++
        }
        return addedCount
    }

    fun addAppToFolder(folderId: String, appKey: String) {
        dropAppIntoFolder(folderId = folderId, appKey = appKey, draggedHomeItemId = null)
    }

    fun updateFolderSettings(
        folderId: String,
        gridColumns: Int?,
        gridRows: Int?,
        sortMode: FolderSortMode?,
        showSections: Boolean?
    ) {
        val safeCols = gridColumns?.let { FolderGridConfig.sanitizeColumns(it) }
        val safeRows = gridRows?.let { FolderGridConfig.sanitizeRows(it) }
        if (folderId == SmartFolders.MOST_USED_ID) {
            val safeSmartSort = sortMode?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
            update { current ->
                current.copy(
                    settings = current.settings.copy(
                        mostUsedFolderGridColumns = safeCols,
                        mostUsedFolderGridRows = safeRows,
                        mostUsedFolderSortMode = safeSmartSort,
                        showMostUsedFolderSections = showSections ?: current.settings.showMostUsedFolderSections
                    )
                )
            }
            return
        }
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            val safeSmartSort = sortMode?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
            update { current ->
                current.copy(
                    settings = current.settings.copy(
                        notificationsFolderGridColumns = safeCols,
                        notificationsFolderGridRows = safeRows,
                        notificationsFolderSortMode = safeSmartSort
                    )
                )
            }
            return
        }
        if (folderId !in state.folders) return
        update { current ->
            val cur = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (
                    folderId to cur.copy(
                        gridColumns = safeCols,
                        gridRows = safeRows,
                        sortMode = sortMode,
                        showSections = showSections
                    )
                )
            )
        }
    }

    fun updateFolderCustomOrder(
        folderId: String,
        newOrderTokens: List<String>,
        switchToUserDefined: Boolean = true
    ) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        val deduped = newOrderTokens.filter { it.isNotBlank() }.distinct()
        update { current ->
            val cur = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (
                    folderId to cur.copy(
                        customItemOrder = deduped,
                        sortMode = if (switchToUserDefined) FolderSortMode.USER_DEFINED else cur.sortMode
                    )
                )
            )
        }
    }

    fun createNestedFolder(
        parentFolderId: String,
        name: String,
        appKeys: List<String>,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder? {
        if (SmartFolders.isSmartFolder(parentFolderId)) return null
        if (parentFolderId !in state.folders) return null
        val newId = UUID.randomUUID().toString()
        val validChildren = childFolderIds
            .distinct()
            .filter { cid ->
                cid != newId &&
                    cid != parentFolderId &&
                    !SmartFolders.isSmartFolder(cid) &&
                    cid in state.folders &&
                    !state.isDescendantFolder(cid, parentFolderId)
            }
        val child = LauncherFolder(
            id = newId,
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct(),
            shortcutIds = shortcutIds.distinct().filter { it in state.pinnedShortcuts },
            contactLookupKeys = contactLookupKeys.distinct().filter { it in state.cachedContacts },
            childFolderIds = validChildren
        )
        update { current ->
            val parent = current.folders[parentFolderId] ?: return@update current
            val nextChildren = if (child.id in parent.childFolderIds) parent.childFolderIds else parent.childFolderIds + child.id
            val nextOrder = if (parent.customItemOrder.isNotEmpty()) {
                (parent.customItemOrder + FolderItemOrderKeys.forFolder(child.id)).distinct()
            } else {
                parent.customItemOrder
            }
            current.copy(
                folders = current.folders + (child.id to child) + (
                    parentFolderId to parent.copy(
                        childFolderIds = nextChildren,
                        customItemOrder = nextOrder
                    )
                )
            )
        }
        return child
    }

    fun addExistingFolderToFolder(
        parentFolderId: String,
        childFolderId: String,
        sourceParentFolderId: String? = null,
        removeFromDrawer: Boolean = false,
        draggedHomeItemId: String? = null
    ): Boolean {
        if (SmartFolders.isSmartFolder(parentFolderId) || SmartFolders.isSmartFolder(childFolderId)) return false
        if (parentFolderId == childFolderId) return false
        if (parentFolderId !in state.folders || childFolderId !in state.folders) return false
        if (state.isDescendantFolder(childFolderId, parentFolderId)) return false

        update(pruneEmptyPages = draggedHomeItemId != null) { current ->
            var nextFolders = current.folders
            if (sourceParentFolderId != null && sourceParentFolderId != parentFolderId) {
                nextFolders[sourceParentFolderId]?.let { srcParent ->
                    nextFolders = nextFolders + (
                        sourceParentFolderId to srcParent.copy(
                            childFolderIds = srcParent.childFolderIds.filterNot { it == childFolderId }
                        )
                    )
                }
            }
            val dstParent = nextFolders[parentFolderId] ?: return@update current
            val nextChildren = if (childFolderId in dstParent.childFolderIds) {
                dstParent.childFolderIds
            } else {
                dstParent.childFolderIds + childFolderId
            }
            val nextOrder = if (dstParent.customItemOrder.isNotEmpty()) {
                (dstParent.customItemOrder + FolderItemOrderKeys.forFolder(childFolderId)).distinct()
            } else {
                dstParent.customItemOrder
            }
            nextFolders = nextFolders + (
                parentFolderId to dstParent.copy(
                    childFolderIds = nextChildren,
                    customItemOrder = nextOrder
                )
            )
            val nextDrawer = if (removeFromDrawer) {
                current.drawerFolderIds.filterNot { it == childFolderId }
            } else {
                current.drawerFolderIds
            }
            val nextPages = if (draggedHomeItemId != null) {
                current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
                }
            } else {
                current.pages
            }
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer,
                pages = nextPages
            )
        }
        return true
    }

    fun removeChildFolderFromParent(parentFolderId: String, childFolderId: String) {
        val parent = state.folders[parentFolderId] ?: return
        if (childFolderId !in parent.childFolderIds) return
        val stillInOtherParent = state.folders.values.any { it.id != parentFolderId && childFolderId in it.childFolderIds }
        val stillElsewhere = stillInOtherParent || state.isFolderOnHome(childFolderId) || state.isFolderInDrawer(childFolderId)
        if (!stillElsewhere) {
            state.folders[childFolderId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val curParent = current.folders[parentFolderId] ?: return@update current
            var nextFolders = current.folders + (
                parentFolderId to curParent.copy(
                    childFolderIds = curParent.childFolderIds.filterNot { it == childFolderId },
                    customItemOrder = curParent.customItemOrder.filterNot { it == FolderItemOrderKeys.forFolder(childFolderId) }
                )
            )
            val referencedElsewhere = nextFolders.values.any { childFolderId in it.childFolderIds } ||
                current.isFolderOnHome(childFolderId) ||
                childFolderId in current.drawerFolderIds
            if (!referencedElsewhere) {
                nextFolders = nextFolders - childFolderId
            }
            current.copy(folders = nextFolders)
        }
    }

    fun moveChildFolderToHome(
        parentFolderId: String,
        childFolderId: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromParent: Boolean = true
    ): Boolean {
        if (childFolderId !in state.folders) return false
        val alreadyOnHome = state.isFolderOnHome(childFolderId)
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            var next = current
            if (removeFromParent) {
                val p = next.folders[parentFolderId]
                if (p != null) {
                    next = next.copy(
                        folders = next.folders + (
                            parentFolderId to p.copy(
                                childFolderIds = p.childFolderIds.filterNot { it == childFolderId }
                            )
                        )
                    )
                }
            }
            if (alreadyOnHome) {
                next
            } else {
                placeItemWithOverflowPage(
                    current = next,
                    targetPageIndex = targetPageIndex,
                    colSpan = iconSpan,
                    rowSpan = iconSpan,
                    preferred = preferredCell
                ) { rect ->
                    HomeItem.FolderRef(
                        id = UUID.randomUUID().toString(),
                        folderId = childFolderId,
                        col = rect.col,
                        row = rect.row
                    )
                }
            }
        }
        return !alreadyOnHome
    }

    fun moveChildFolderToDrawer(
        parentFolderId: String,
        childFolderId: String,
        removeFromParent: Boolean = true
    ): Boolean {
        if (childFolderId !in state.folders) return false
        update { current ->
            var nextFolders = current.folders
            if (removeFromParent) {
                nextFolders[parentFolderId]?.let { p ->
                    nextFolders = nextFolders + (
                        parentFolderId to p.copy(
                            childFolderIds = p.childFolderIds.filterNot { it == childFolderId }
                        )
                    )
                }
            }
            val nextDrawer = if (childFolderId in current.drawerFolderIds) {
                current.drawerFolderIds
            } else {
                current.drawerFolderIds + childFolderId
            }
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer
            )
        }
        return true
    }

    /**
     * Remembers labels for all apps placed in folders so uninstalled apps stay visible in
     * Folder Settings and automatically restore into their folder when reinstalled — even if
     * the app's launcher activity class name changed on reinstall.
     */
    fun reconcileInstalledApps(installedApps: List<AppInfo>) {
        if (installedApps.isEmpty()) return
        val next = reconcileInstalledAppsState(state, installedApps) ?: return
        update { next }
    }

    fun forgetUninstalledAppInFolder(folderId: String, appKey: String) {
        removeAppFromFolder(folderId, appKey)
    }

    fun unlinkFolderFromHome(folderId: String) {
        val stillKeptElsewhere = folderId in state.drawerFolderIds || state.isFolderNestedInAnyParent(folderId)
        val toDelete = if (!stillKeptElsewhere && folderId in state.folders) {
            collectExclusivelyOwnedSubtree(state, folderId)
        } else {
            emptySet()
        }
        toDelete.forEach { delId ->
            state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update(pruneEmptyPages = true) { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && (it.folderId == folderId || it.folderId in toDelete) })
            }
            if (toDelete.isEmpty()) {
                current.copy(pages = nextPages)
            } else {
                val deletedFolderHiddenTokens = toDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
                current.copy(
                    folders = current.folders - toDelete,
                    pages = nextPages,
                    hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
                    recentSearchItems = current.recentSearchItems.filterNot {
                        it is RecentSearchItem.Folder && it.folderId in toDelete
                    }
                )
            }
        }
    }

    fun unlinkFolderFromDrawer(folderId: String) {
        if (folderId == SmartFolders.MOST_USED_ID) {
            setShowMostUsedFolderInDrawer(false)
            return
        }
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            setShowNotificationsFolderInDrawer(false)
            return
        }
        val stillKeptElsewhere = state.isFolderOnHome(folderId) || state.isFolderNestedInAnyParent(folderId)
        val toDelete = if (!stillKeptElsewhere && folderId in state.folders) {
            collectExclusivelyOwnedSubtree(state, folderId)
        } else {
            emptySet()
        }
        toDelete.forEach { delId ->
            state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val nextDrawer = current.drawerFolderIds.filterNot { it == folderId || it in toDelete }
            if (toDelete.isEmpty()) {
                current.copy(drawerFolderIds = nextDrawer)
            } else {
                val deletedFolderHiddenTokens = toDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
                current.copy(
                    folders = current.folders - toDelete,
                    drawerFolderIds = nextDrawer,
                    hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
                    recentSearchItems = current.recentSearchItems.filterNot {
                        it is RecentSearchItem.Folder && it.folderId in toDelete
                    }
                )
            }
        }
    }

    fun deleteFolderEverywhere(folderId: String) {
        if (folderId == SmartFolders.MOST_USED_ID) {
            unlinkFolderFromHome(folderId)
            setShowMostUsedFolderInDrawer(false)
            return
        }
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            unlinkFolderFromHome(folderId)
            setShowNotificationsFolderInDrawer(false)
            return
        }
        val toDelete = collectExclusivelyOwnedSubtree(state, folderId)
        toDelete.forEach { delId ->
            state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
        }
        update(pruneEmptyPages = true) { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId in toDelete })
            }
            val cleanedFolders = (current.folders - toDelete).mapValues { (_, f) ->
                if (f.childFolderIds.any { it in toDelete }) {
                    f.copy(
                        childFolderIds = f.childFolderIds.filterNot { it in toDelete },
                        customItemOrder = f.customItemOrder.filterNot { token ->
                            toDelete.any { delId -> token == FolderItemOrderKeys.forFolder(delId) }
                        }
                    )
                } else {
                    f
                }
            }
            val deletedFolderHiddenTokens = toDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
            current.copy(
                folders = cleanedFolders,
                drawerFolderIds = current.drawerFolderIds.filterNot { it in toDelete },
                pages = nextPages,
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
                recentSearchItems = current.recentSearchItems.filterNot {
                    it is RecentSearchItem.Folder && it.folderId in toDelete
                }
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

        update(pruneEmptyPages = true) { current ->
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
        val subRows = state.pageMaxSubRows(state.pages[targetIdx])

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
        update(pruneEmptyPages = true) { current ->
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
    ): Boolean {
        val existing = findExistingMatchingShortcut(state, shortcut)
        val canonicalId = existing?.id ?: shortcut.id
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.PinnedShortcutRef && it.shortcutId == canonicalId
        }
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val liveExisting = findExistingMatchingShortcut(current, shortcut)
            val resolvedId = liveExisting?.id ?: shortcut.id
            val merged = if (liveExisting != null) {
                liveExisting.copy(
                    label = shortcut.label.ifBlank { liveExisting.label },
                    iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
                )
            } else {
                shortcut
            }
            val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
                current.drawerShortcutIds
            } else {
                current.drawerShortcutIds + resolvedId
            }
            val withShortcut = current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
                drawerShortcutIds = nextDrawer
            )
            val idxSafe = safePageIndex(withShortcut, pageIndex)
            val onPageNow = withShortcut.pages[idxSafe].items.any {
                it is HomeItem.PinnedShortcutRef && it.shortcutId == resolvedId
            }
            if (onPageNow) {
                withShortcut
            } else {
                placeItemWithOverflowPage(
                    current = withShortcut,
                    targetPageIndex = pageIndex,
                    colSpan = iconSpan,
                    rowSpan = iconSpan,
                    preferred = preferredCell
                ) { rect ->
                    HomeItem.PinnedShortcutRef(
                        id = UUID.randomUUID().toString(),
                        shortcutId = resolvedId,
                        col = rect.col,
                        row = rect.row
                    )
                }
            }
        }
        return !alreadyOnPage
    }

    fun addPinnedShortcutToFolder(
        shortcut: PinnedShortcut,
        folderId: String
    ): Boolean {
        if (SmartFolders.isSmartFolder(folderId)) return false
        if (folderId !in state.folders) return false
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val liveExisting = findExistingMatchingShortcut(current, shortcut)
            val resolvedId = liveExisting?.id ?: shortcut.id
            val merged = if (liveExisting != null) {
                liveExisting.copy(
                    label = shortcut.label.ifBlank { liveExisting.label },
                    iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
                )
            } else {
                shortcut
            }
            val nextIds = if (resolvedId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + resolvedId
            val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
                current.drawerShortcutIds
            } else {
                current.drawerShortcutIds + resolvedId
            }
            current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
                drawerShortcutIds = nextDrawer,
                folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds))
            )
        }
        return true
    }

    fun addPinnedShortcutToDrawerReturningId(shortcut: PinnedShortcut): Pair<String, Boolean> {
        var resolvedId = shortcut.id
        var newlyAdded = false
        update { current ->
            val liveExisting = findExistingMatchingShortcut(current, shortcut)
            resolvedId = liveExisting?.id ?: shortcut.id
            newlyAdded = resolvedId !in current.drawerShortcutIds
            val merged = if (liveExisting != null) {
                liveExisting.copy(
                    label = shortcut.label.ifBlank { liveExisting.label },
                    iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
                )
            } else {
                shortcut
            }
            val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
                current.drawerShortcutIds
            } else {
                current.drawerShortcutIds + resolvedId
            }
            current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
                drawerShortcutIds = nextDrawer
            )
        }
        return resolvedId to newlyAdded
    }

    fun addPinnedShortcutToDrawer(shortcut: PinnedShortcut): Boolean =
        addPinnedShortcutToDrawerReturningId(shortcut).second

    fun linkPinnedShortcutToDrawer(shortcutId: String): Boolean {
        if (shortcutId !in state.pinnedShortcuts) return false
        if (shortcutId in state.drawerShortcutIds) return false
        update { current ->
            current.copy(drawerShortcutIds = current.drawerShortcutIds + shortcutId)
        }
        return true
    }

    fun deleteShortcutEverywhere(shortcutId: String) {
        if (shortcutId.isBlank()) return
        update(pruneEmptyPages = true) { current ->
            val pinToken = DrawerPinnedItemKeys.forShortcut(shortcutId)
            val hiddenToken = DrawerHiddenItemKeys.forShortcut(shortcutId)
            val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId })
            }
            val nextFolders = current.folders.mapValues { (_, f) ->
                if (shortcutId in f.shortcutIds || orderToken in f.customItemOrder) {
                    f.copy(
                        shortcutIds = f.shortcutIds.filterNot { it == shortcutId },
                        customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                    )
                } else {
                    f
                }
            }
            current.copy(
                pages = nextPages,
                folders = nextFolders,
                drawerShortcutIds = current.drawerShortcutIds.filterNot { it == shortcutId },
                pinnedDrawerShortcutIds = current.pinnedDrawerShortcutIds.filterNot { it == shortcutId },
                pinnedDrawerItemOrder = current.pinnedDrawerItemOrder.filterNot { it == pinToken },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                appUsageStats = current.appUsageStats - MostUsedKeys.forShortcut(shortcutId),
                recentSearchItems = current.recentSearchItems.filterNot {
                    it is RecentSearchItem.Shortcut && it.shortcutId == shortcutId
                },
                pinnedShortcuts = current.pinnedShortcuts - shortcutId
            )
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
        update(pruneEmptyPages = draggedHomeItemId != null) { current ->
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
            val scToken = DrawerPinnedItemKeys.forShortcut(shortcutId)
            val nextPinnedDrawer = if (removeFromDrawer) {
                current.pinnedDrawerShortcutIds.filterNot { it == shortcutId }
            } else {
                current.pinnedDrawerShortcutIds
            }
            val nextPinnedOrder = if (removeFromDrawer) {
                current.pinnedDrawerItemOrder.filterNot { it == scToken }
            } else {
                current.pinnedDrawerItemOrder
            }
            current.copy(
                folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds)),
                drawerShortcutIds = nextDrawer,
                pinnedDrawerShortcutIds = nextPinnedDrawer,
                pinnedDrawerItemOrder = nextPinnedOrder,
                pages = nextPages
            )
        }
        return true
    }

    fun moveFolderAppToHome(
        sourceFolderId: String,
        appKey: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean {
        val targetIdx = safePageIndex(state, targetPageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.AppShortcut && it.appKey == appKey
        }
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val afterRemove = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
                val src = current.folders[sourceFolderId]
                if (src != null) {
                    current.copy(
                        folders = current.folders + (
                            sourceFolderId to src.copy(appKeys = src.appKeys.filterNot { it == appKey })
                        )
                    )
                } else {
                    current
                }
            } else {
                current
            }
            if (alreadyOnPage) {
                afterRemove
            } else {
                placeItemWithOverflowPage(
                    current = afterRemove,
                    targetPageIndex = targetPageIndex,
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
        }
        return !alreadyOnPage
    }

    fun moveFolderAppToFolder(
        sourceFolderId: String,
        targetFolderId: String,
        appKey: String,
        removeFromSourceFolder: Boolean = true
    ): Boolean {
        if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
        if (targetFolderId !in state.folders) return false
        update { current ->
            var nextFolders = current.folders
            if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
                val src = nextFolders[sourceFolderId]
                if (src != null) {
                    nextFolders = nextFolders + (
                        sourceFolderId to src.copy(appKeys = src.appKeys.filterNot { it == appKey })
                    )
                }
            }
            val dst = nextFolders[targetFolderId] ?: return@update current
            val nextDstKeys = if (appKey in dst.appKeys) dst.appKeys else dst.appKeys + appKey
            nextFolders = nextFolders + (targetFolderId to dst.copy(appKeys = nextDstKeys))
            current.copy(folders = nextFolders)
        }
        return true
    }

    fun moveFolderShortcutToHome(
        folderId: String,
        shortcutId: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean {
        if (shortcutId !in state.pinnedShortcuts) return false
        val targetIdx = safePageIndex(state, targetPageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
        }
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val folder = current.folders[folderId]
            val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null) {
                current.copy(
                    folders = current.folders + (
                        folderId to folder.copy(shortcutIds = folder.shortcutIds.filterNot { it == shortcutId })
                    )
                )
            } else {
                current
            }
            if (alreadyOnPage) {
                withoutInFolder
            } else {
                placeItemWithOverflowPage(
                    current = withoutInFolder,
                    targetPageIndex = targetPageIndex,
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
        }
        return !alreadyOnPage
    }

    fun moveFolderShortcutToFolder(
        sourceFolderId: String,
        targetFolderId: String,
        shortcutId: String,
        removeFromSourceFolder: Boolean = true
    ): Boolean {
        if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
        if (targetFolderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
        update { current ->
            var nextFolders = current.folders
            if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
                val src = nextFolders[sourceFolderId]
                if (src != null) {
                    nextFolders = nextFolders + (
                        sourceFolderId to src.copy(shortcutIds = src.shortcutIds.filterNot { it == shortcutId })
                    )
                }
            }
            val dst = nextFolders[targetFolderId] ?: return@update current
            val nextDstIds = if (shortcutId in dst.shortcutIds) dst.shortcutIds else dst.shortcutIds + shortcutId
            nextFolders = nextFolders + (targetFolderId to dst.copy(shortcutIds = nextDstIds))
            current.copy(folders = nextFolders)
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Contacts Placement (Home Pages, Folders & App Drawer)
    // -----------------------------------------------------------------------

    fun addContactToHome(
        contact: CachedContact,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        if (contact.lookupKey.isBlank()) return false
        val canonicalKey = findExistingContactLookupKey(state, contact) ?: contact.lookupKey
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.ContactRef && it.lookupKey == canonicalKey
        }
        if (alreadyOnPage) return false
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
            val merged = contact.copy(lookupKey = resolvedKey)
            val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
                current.drawerContactLookupKeys
            } else {
                current.drawerContactLookupKeys + resolvedKey
            }
            val withContact = current.copy(
                cachedContacts = current.cachedContacts + (resolvedKey to merged),
                drawerContactLookupKeys = nextDrawer
            )
            placeItemWithOverflowPage(
                current = withContact,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.ContactRef(
                    id = UUID.randomUUID().toString(),
                    lookupKey = resolvedKey,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun pinCachedContactToHome(
        lookupKey: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        val contact = state.cachedContacts[lookupKey] ?: return false
        return addContactToHome(contact, pageIndex, preferredCell)
    }

    fun addContactToFolder(
        contact: CachedContact,
        folderId: String
    ): Boolean {
        if (contact.lookupKey.isBlank() || SmartFolders.isSmartFolder(folderId)) return false
        if (folderId !in state.folders) return false
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
            val merged = contact.copy(lookupKey = resolvedKey)
            val nextKeys = if (resolvedKey in folder.contactLookupKeys) {
                folder.contactLookupKeys
            } else {
                folder.contactLookupKeys + resolvedKey
            }
            val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
                current.drawerContactLookupKeys
            } else {
                current.drawerContactLookupKeys + resolvedKey
            }
            current.copy(
                cachedContacts = current.cachedContacts + (resolvedKey to merged),
                drawerContactLookupKeys = nextDrawer,
                folders = current.folders + (folderId to folder.copy(contactLookupKeys = nextKeys))
            )
        }
        return true
    }

    fun addContactToDrawerReturningKey(contact: CachedContact): Pair<String, Boolean> {
        if (contact.lookupKey.isBlank()) return "" to false
        var resolvedKey = contact.lookupKey
        var newlyAdded = false
        update { current ->
            resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
            newlyAdded = resolvedKey !in current.drawerContactLookupKeys
            val merged = contact.copy(lookupKey = resolvedKey)
            val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
                current.drawerContactLookupKeys
            } else {
                current.drawerContactLookupKeys + resolvedKey
            }
            current.copy(
                cachedContacts = current.cachedContacts + (resolvedKey to merged),
                drawerContactLookupKeys = nextDrawer
            )
        }
        return resolvedKey to newlyAdded
    }

    fun addContactToDrawer(contact: CachedContact): Boolean =
        addContactToDrawerReturningKey(contact).second

    fun linkContactToDrawer(lookupKey: String): Boolean {
        if (lookupKey !in state.cachedContacts) return false
        if (lookupKey in state.drawerContactLookupKeys) return false
        update { current ->
            current.copy(drawerContactLookupKeys = current.drawerContactLookupKeys + lookupKey)
        }
        return true
    }

    fun deleteContactEverywhere(lookupKey: String) {
        if (lookupKey.isBlank()) return
        update(pruneEmptyPages = true) { current ->
            val hiddenToken = DrawerHiddenItemKeys.forContact(lookupKey)
            val orderToken = FolderItemOrderKeys.forContact(lookupKey)
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.ContactRef && it.lookupKey == lookupKey })
            }
            val nextFolders = current.folders.mapValues { (_, f) ->
                if (lookupKey in f.contactLookupKeys || orderToken in f.customItemOrder) {
                    f.copy(
                        contactLookupKeys = f.contactLookupKeys.filterNot { it == lookupKey },
                        customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                    )
                } else {
                    f
                }
            }
            current.copy(
                pages = nextPages,
                folders = nextFolders,
                drawerContactLookupKeys = current.drawerContactLookupKeys.filterNot { it == lookupKey },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                appUsageStats = current.appUsageStats - MostUsedKeys.forContact(lookupKey),
                recentSearchItems = current.recentSearchItems.filterNot {
                    it is RecentSearchItem.Contact && it.lookupKey == lookupKey
                },
                cachedContacts = current.cachedContacts - lookupKey
            )
        }
    }

    fun removeContactFromFolder(folderId: String, lookupKey: String) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        if (lookupKey !in existing.contactLookupKeys) return
        update { current ->
            current.copy(
                folders = current.folders + (
                    folderId to existing.copy(
                        contactLookupKeys = existing.contactLookupKeys.filterNot { it == lookupKey }
                    )
                )
            )
        }
    }

    fun dropContactIntoFolder(
        folderId: String,
        lookupKey: String,
        draggedHomeItemId: String? = null,
        sourceFolderId: String? = null,
        removeFromDrawer: Boolean = false
    ): Boolean {
        if (SmartFolders.isSmartFolder(folderId)) return false
        if (folderId !in state.folders || lookupKey !in state.cachedContacts) return false
        if (sourceFolderId != null && sourceFolderId == folderId) return false
        update(pruneEmptyPages = draggedHomeItemId != null) { current ->
            var nextFolders = current.folders
            if (sourceFolderId != null && !SmartFolders.isSmartFolder(sourceFolderId)) {
                val src = nextFolders[sourceFolderId]
                if (src != null) {
                    nextFolders = nextFolders + (
                        sourceFolderId to src.copy(
                            contactLookupKeys = src.contactLookupKeys.filterNot { it == lookupKey }
                        )
                    )
                }
            }
            val dst = nextFolders[folderId] ?: return@update current
            val nextKeys = if (lookupKey in dst.contactLookupKeys) {
                dst.contactLookupKeys
            } else {
                dst.contactLookupKeys + lookupKey
            }
            nextFolders = nextFolders + (folderId to dst.copy(contactLookupKeys = nextKeys))

            val nextPages = if (draggedHomeItemId != null) {
                current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
                }
            } else {
                current.pages
            }
            val nextDrawer = if (removeFromDrawer) {
                current.drawerContactLookupKeys.filterNot { it == lookupKey }
            } else {
                current.drawerContactLookupKeys
            }
            current.copy(
                folders = nextFolders,
                drawerContactLookupKeys = nextDrawer,
                pages = nextPages
            )
        }
        return true
    }

    fun moveFolderContactToHome(
        folderId: String,
        lookupKey: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean {
        if (lookupKey !in state.cachedContacts) return false
        val targetIdx = safePageIndex(state, targetPageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.ContactRef && it.lookupKey == lookupKey
        }
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        update { current ->
            val folder = current.folders[folderId]
            val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null) {
                current.copy(
                    folders = current.folders + (
                        folderId to folder.copy(
                            contactLookupKeys = folder.contactLookupKeys.filterNot { it == lookupKey }
                        )
                    )
                )
            } else {
                current
            }
            if (alreadyOnPage) {
                withoutInFolder
            } else {
                placeItemWithOverflowPage(
                    current = withoutInFolder,
                    targetPageIndex = targetPageIndex,
                    colSpan = iconSpan,
                    rowSpan = iconSpan,
                    preferred = preferredCell
                ) { rect ->
                    HomeItem.ContactRef(
                        id = UUID.randomUUID().toString(),
                        lookupKey = lookupKey,
                        col = rect.col,
                        row = rect.row
                    )
                }
            }
        }
        return !alreadyOnPage
    }

    fun removeShortcutFromFolder(folderId: String, shortcutId: String) {
        if (SmartFolders.isSmartFolder(folderId)) return
        val existing = state.folders[folderId] ?: return
        if (shortcutId !in existing.shortcutIds) return
        update { current ->
            val next = current.copy(
                folders = current.folders + (
                    folderId to existing.copy(shortcutIds = existing.shortcutIds.filterNot { it == shortcutId })
                )
            )
            if (isShortcutPinnedAnywhere(next, shortcutId)) {
                next
            } else {
                next.copy(appUsageStats = next.appUsageStats - MostUsedKeys.forShortcut(shortcutId))
            }
        }
    }

    fun removeHomeItem(itemId: String) {
        val target = state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == itemId }
            ?: return
        when (target) {
            is HomeItem.FolderRef -> unlinkFolderFromHome(target.folderId)
            is HomeItem.Widget -> {
                safeDeleteWidgetId(target.appWidgetId)
                update(pruneEmptyPages = true) { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
            is HomeItem.AppShortcut,
            is HomeItem.NotificationCard,
            is HomeItem.AppDrawerWidget,
            is HomeItem.ContactRef -> {
                update(pruneEmptyPages = true) { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
            is HomeItem.PinnedShortcutRef -> {
                update(pruneEmptyPages = true) { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    val next = current.copy(pages = nextPages)
                    if (isShortcutPinnedAnywhere(next, target.shortcutId)) {
                        next
                    } else {
                        next.copy(appUsageStats = next.appUsageStats - MostUsedKeys.forShortcut(target.shortcutId))
                    }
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

    fun addAppDrawerWidgetToHome(pageIndex: Int) {
        update { current ->
            val defaultRowSpan = (3 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = current.subColumns,
                rowSpan = defaultRowSpan,
                preferred = null
            ) { rect ->
                HomeItem.AppDrawerWidget(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan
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
        val subRows = state.pageMaxSubRows(page)

        val (minColSpan, minRowSpan) = when (existing) {
            is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
            is HomeItem.NotificationCard, is HomeItem.AppDrawerWidget -> 3 to 2 // 1.5 x 1.0 cell minimum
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
                                item is HomeItem.AppDrawerWidget -> item.copy(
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
        val subRows = state.pageMaxSubRows(page)

        val (minColSpan, minRowSpan) = when (existing) {
            is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
            is HomeItem.NotificationCard, is HomeItem.AppDrawerWidget -> 3 to 2 // 1.5 x 1.0 cell minimum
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
                                item is HomeItem.AppDrawerWidget -> item.copy(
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

}
