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
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGestureSlot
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
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherProviderOption
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubWidget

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

    private val saveExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "LauncherStateSaveThread").apply { isDaemon = true }
    }
    private val pendingSaveState = AtomicReference<LauncherState?>(null)
    private val saveScheduled = AtomicBoolean(false)
    private val pendingDebounceFuture = AtomicReference<ScheduledFuture<*>?>(null)
    private val saveWriteLock = Any()

    @Volatile
    private var lastKnownDiskTimestamp: Long = storage.lastModifiedMillis()

    private fun commitNextPendingSave(): Boolean = synchronized(saveWriteLock) {
        val snapshot = pendingSaveState.getAndSet(null) ?: return false
        lastKnownDiskTimestamp = storage.save(snapshot)
        true
    }

    private fun triggerImmediateDrain() {
        if (saveScheduled.compareAndSet(false, true)) {
            runCatching {
                saveExecutor.execute { drainPendingSaves() }
            }.onFailure { err ->
                LauncherLogger.e("LauncherStateHolder", "Async save scheduling failed; falling back to sync save", err)
                saveScheduled.set(false)
                commitNextPendingSave()
            }
        }
    }

    private fun enqueueSave(nextState: LauncherState, debounceMs: Long = 0L) {
        pendingSaveState.set(nextState)
        if (debounceMs > 0L) {
            pendingDebounceFuture.getAndSet(null)?.cancel(false)
            runCatching {
                val future = saveExecutor.schedule(
                    { triggerImmediateDrain() },
                    debounceMs,
                    TimeUnit.MILLISECONDS
                )
                pendingDebounceFuture.getAndSet(future)?.cancel(false)
            }.onFailure { err ->
                LauncherLogger.e("LauncherStateHolder", "Debounced save scheduling failed; draining immediately", err)
                triggerImmediateDrain()
            }
            return
        }
        pendingDebounceFuture.getAndSet(null)?.cancel(false)
        triggerImmediateDrain()
    }

    private fun drainPendingSaves() {
        try {
            while (commitNextPendingSave()) {
                // Continue until no newer state snapshot is queued.
            }
        } finally {
            saveScheduled.set(false)
            if (pendingSaveState.get() != null && saveScheduled.compareAndSet(false, true)) {
                runCatching { saveExecutor.execute { drainPendingSaves() } }.onFailure { err ->
                    LauncherLogger.e("LauncherStateHolder", "Failed to re-enqueue pending state save", err)
                    saveScheduled.set(false)
                }
            }
        }
    }

    fun flushPendingSave(awaitCompletion: Boolean = false) {
        pendingDebounceFuture.getAndSet(null)?.cancel(false)
        if (!awaitCompletion) {
            if (pendingSaveState.get() != null) {
                triggerImmediateDrain()
            }
            return
        }
        val barrier = runCatching {
            saveExecutor.submit {
                while (commitNextPendingSave()) {
                    // Drain all pending state writes in order.
                }
            }
        }.getOrNull()
        if (barrier != null) {
            runCatching { barrier.get(1500L, TimeUnit.MILLISECONDS) }.onFailure {
                while (commitNextPendingSave()) {
                    // Fallback if awaiting executor timed out or was interrupted.
                }
            }
        } else {
            while (commitNextPendingSave()) {
                // Executor already shut down; commit synchronously.
            }
        }
    }

    fun shutdown() {
        flushPendingSave(awaitCompletion = true)
        runCatching { saveExecutor.shutdown() }
    }

    internal fun update(
        pruneEmptyPages: Boolean = false,
        debounceSaveMs: Long = 0L,
        transform: (LauncherState) -> LauncherState
    ) {
        val previousState = state
        val transformed = transform(previousState)
        val referencesUnchanged =
            transformed.pages === previousState.pages &&
                transformed.folders === previousState.folders &&
                transformed.drawerFolderIds === previousState.drawerFolderIds &&
                transformed.drawerShortcutIds === previousState.drawerShortcutIds &&
                transformed.drawerContactLookupKeys === previousState.drawerContactLookupKeys &&
                transformed.pinnedDrawerItemOrder === previousState.pinnedDrawerItemOrder &&
                transformed.hiddenDrawerItemKeys === previousState.hiddenDrawerItemKeys &&
                transformed.pinnedShortcuts === previousState.pinnedShortcuts &&
                transformed.cachedContacts === previousState.cachedContacts &&
                transformed.notificationCardContainers === previousState.notificationCardContainers &&
                transformed.smartHubWidgets === previousState.smartHubWidgets &&
                transformed.recentSearchItems === previousState.recentSearchItems &&
                transformed.appUsageStats === previousState.appUsageStats &&
                transformed.settings.doubleTapHomeAction == previousState.settings.doubleTapHomeAction &&
                transformed.settings.doubleTapHomeTarget == previousState.settings.doubleTapHomeTarget &&
                transformed.settings.swipeUpHomeAction == previousState.settings.swipeUpHomeAction &&
                transformed.settings.swipeUpHomeTarget == previousState.settings.swipeUpHomeTarget &&
                transformed.settings.swipeDownHomeAction == previousState.settings.swipeDownHomeAction &&
                transformed.settings.swipeDownHomeTarget == previousState.settings.swipeDownHomeTarget
        var next = if (referencesUnchanged) transformed else pruneOrphanPinnedShortcuts(transformed)
        if (previousState.pinnedShortcuts.isNotEmpty()) {
            previousState.pinnedShortcuts.forEach { (scId, sc) ->
                if (scId !in next.pinnedShortcuts && sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    safeDeleteWidgetId(sc.popupWidgetId)
                }
            }
        }
        if (next.pinnedShortcuts.size < transformed.pinnedShortcuts.size) {
            transformed.pinnedShortcuts.forEach { (scId, sc) ->
                if (
                    scId !in previousState.pinnedShortcuts &&
                    scId !in next.pinnedShortcuts &&
                    sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                ) {
                    safeDeleteWidgetId(sc.popupWidgetId)
                }
            }
        }
        if (pruneEmptyPages && next.settings.autoRemoveEmptyPages) {
            next = pruneEmptyPagesFromState(next)
        }
        if (next === previousState || next == previousState) {
            return
        }
        state = next
        enqueueSave(next, debounceMs = debounceSaveMs)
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
        LauncherLogger.d("LauncherStateHolder", "Reloading state from disk (diskMod=$diskMod)")
        state = storage.load()
        lastKnownDiskTimestamp = storage.lastModifiedMillis()
    }

    fun ensureBackgroundPersistedShortcut(shortcut: PinnedShortcut) {
        update { current ->
            val existing = findExistingMatchingShortcut(current, shortcut)
            val resolvedId = existing?.id ?: shortcut.id
            val merged = if (existing != null) {
                existing.copy(
                    label = shortcut.label.ifBlank { existing.label },
                    iconBase64 = shortcut.iconBase64 ?: existing.iconBase64
                )
            } else {
                shortcut
            }
            val primaryIdx = current.safePrimaryPageIndex
            val alreadyOnPage = current.pages.getOrNull(primaryIdx)?.items?.any {
                it is HomeItem.PinnedShortcutRef && it.shortcutId == resolvedId
            } == true
            val alreadyInDrawer = resolvedId in current.drawerShortcutIds
            if (existing == merged && alreadyOnPage && alreadyInDrawer) {
                return@update current
            }
            val iconSpan = HomeGridConfig.SUBGRID_SCALE
            val placed = if (alreadyOnPage) {
                current
            } else {
                placeItemWithOverflowPage(
                    current = current,
                    targetPageIndex = primaryIdx,
                    colSpan = iconSpan,
                    rowSpan = iconSpan
                ) { rect ->
                    HomeItem.PinnedShortcutRef(
                        id = UUID.randomUUID().toString(),
                        shortcutId = resolvedId,
                        col = rect.col,
                        row = rect.row
                    )
                }
            }
            val nextDrawerShortcuts = if (alreadyInDrawer) {
                placed.drawerShortcutIds
            } else {
                placed.drawerShortcutIds + resolvedId
            }
            placed.copy(
                pinnedShortcuts = placed.pinnedShortcuts + (resolvedId to merged),
                drawerShortcutIds = nextDrawerShortcuts
            )
        }
    }

    fun referencedLauncherShortcutIdsForPackage(packageName: String): List<String> {
        if (packageName.isBlank()) return emptyList()
        return state.pinnedShortcuts.values
            .filter { it.packageName == packageName && !it.shortcutId.isNullOrBlank() }
            .mapNotNull { it.shortcutId }
            .distinct()
    }

    internal fun safeDeleteWidgetId(appWidgetId: Int) {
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

    fun exportBackupJsonSnapshot(
        snapshot: LauncherState,
        resolveProvider: (Int) -> String?,
        includeApiKeys: Boolean = false
    ): String = storage.exportBackupJson(snapshot, resolveProvider, includeApiKeys = includeApiKeys)

    internal fun prepareBackupRestore(
        rawJson: String,
        currentSnapshot: LauncherState,
        isWidgetBound: (Int) -> Boolean,
        isProviderInstalled: (String) -> Boolean
    ): Result<PreparedRestoreResult> {
        val restoredRaw = storage.parseBackupJson(rawJson).getOrElse { return Result.failure(it) }
        return Result.success(
            prepareRestoredState(
                currentState = currentSnapshot,
                restoredRaw = restoredRaw,
                isWidgetBound = isWidgetBound,
                isProviderInstalled = isProviderInstalled
            )
        )
    }

    internal fun applyPreparedRestore(prepared: PreparedRestoreResult): RestoreSummary {
        prepared.widgetIdsToDelete.forEach { safeDeleteWidgetId(it) }
        state = prepared.cleanedState
        LauncherLogger.mirrorDebugToLogcat = prepared.cleanedState.settings.enableDebugLogging
        enqueueSave(prepared.cleanedState)
        return prepared.summary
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
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(homeHorizontalMarginDp = clamped)) }
    }

    fun setHomeVerticalMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(homeVerticalMarginDp = clamped)) }
    }

    fun setIconTilePaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(iconTilePaddingDp = clamped)) }
    }

    fun setWidgetPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) {
            it.copy(
                settings = it.settings.copy(
                    widgetPaddingDp = clamped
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
                    widgetPaddingDp = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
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

    fun setShowNotificationsInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationsInNotificationCard = show)) }
    }

    fun setShowWeatherCalendarCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWeatherCalendarCard = show)) }
    }

    fun setShowAppDrawerInSmartHub(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showAppDrawerInSmartHub = show)) }
    }

    fun setSmartHubAppDrawerHeightDp(heightDp: Int) {
        val clamped = heightDp.coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        )
        update { it.copy(settings = it.settings.copy(smartHubAppDrawerHeightDp = clamped)) }
    }

    fun setPinWeatherCalendarInNotificationCard(pin: Boolean) {
        update { it.copy(settings = it.settings.copy(pinWeatherCalendarInNotificationCard = pin)) }
    }

    fun setPinNotificationsInSmartHub(pin: Boolean) {
        update { it.copy(settings = it.settings.copy(pinNotificationsInSmartHub = pin)) }
    }

    fun setCollapseAutoCollapseContainersOnBack(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(collapseAutoCollapseContainersOnBack = enabled)) }
    }

    fun setSmartHubStickyContainerHeaders(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(smartHubStickyContainerHeaders = enabled)) }
    }

    fun setSmartHubPinCollapsedScrolledHeaders(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(smartHubPinCollapsedScrolledHeaders = enabled)) }
    }

    fun setNotificationIncludePackages(packages: List<String>) {
        val clean = packages.filter { it.isNotBlank() }.distinct()
        update { current ->
            val nextExclude = current.settings.notificationExcludePackages.filterNot { it in clean }
            current.copy(
                settings = current.settings.copy(
                    notificationIncludePackages = clean,
                    notificationExcludePackages = nextExclude
                )
            )
        }
    }

    fun setNotificationExcludePackages(packages: List<String>) {
        val clean = packages.filter { it.isNotBlank() }.distinct()
        update { current ->
            val nextInclude = current.settings.notificationIncludePackages.filterNot { it in clean }
            current.copy(
                settings = current.settings.copy(
                    notificationExcludePackages = clean,
                    notificationIncludePackages = nextInclude
                )
            )
        }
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

    fun setShowNotificationSnoozeButton(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showNotificationSnoozeButton = show)) }
    }

    fun setNotificationControlButtonScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationControlButtonScalePercent = clamped)) }
    }

    fun setNotificationActionButtonScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationActionButtonScalePercent = clamped)) }
    }

    fun setNotificationCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationCornerRadiusDp = clamped)) }
    }

    fun setNotificationTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationTextScalePercent = clamped)) }
    }

    fun setNotificationHeaderTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationHeaderTextScalePercent = clamped)) }
    }

    fun setNotificationTitleTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationTitleTextScalePercent = clamped)) }
    }

    fun setNotificationBodyTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationBodyTextScalePercent = clamped)) }
    }

    fun resetNotificationElementTextSizes() {
        update {
            it.copy(
                settings = it.settings.copy(
                    notificationHeaderTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
                    notificationTitleTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
                    notificationBodyTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
                )
            )
        }
    }

    fun setNotificationImageScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationImageScalePercent = clamped)) }
    }

    fun setNotificationAppIconScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationAppIconScalePercent = clamped)) }
    }

    fun setNotificationThumbScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationThumbScalePercent = clamped)) }
    }

    fun setNotificationBigPictureScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationBigPictureScalePercent = clamped)) }
    }

    fun setNotificationChatPhotoScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationChatPhotoScalePercent = clamped)) }
    }

    fun resetNotificationElementImageSizes() {
        update {
            it.copy(
                settings = it.settings.copy(
                    notificationAppIconScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
                    notificationThumbScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
                    notificationBigPictureScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
                    notificationChatPhotoScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
                )
            )
        }
    }

    fun setNotificationItemSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
            NotificationWidgetConfig.MAX_ITEM_SPACING_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationItemSpacingDp = clamped)) }
    }

    fun setSmartHubContainerSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
            NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(smartHubContainerSpacingDp = clamped)) }
    }

    fun setNotificationCardPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(notificationCardPaddingDp = clamped)) }
    }

    fun setHideNotificationCardBackground(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideNotificationCardBackground = hide)) }
    }

    fun setShowNotificationCardHeader(show: Boolean) {
        update {
            it.copy(
                settings = it.settings.copy(
                    showNotificationCardHeader = show,
                    autoCollapseEmptyNotifications = if (!show) false else it.settings.autoCollapseEmptyNotifications
                )
            )
        }
    }

    fun setNotificationMaxVisibleCount(count: Int) {
        val clamped = count.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        )
        update { it.copy(settings = it.settings.copy(notificationMaxVisibleCount = clamped)) }
    }

    fun setAutoCollapseEmptyNotifications(enabled: Boolean) {
        update {
            it.copy(
                settings = it.settings.copy(
                    autoCollapseEmptyNotifications = enabled,
                    showNotificationCardHeader = if (enabled) true else it.settings.showNotificationCardHeader
                )
            )
        }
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

    fun setFloatingSearchTapAction(action: FloatingSearchGestureAction) {
        update { it.copy(settings = it.settings.copy(floatingSearchTapAction = action)) }
    }

    fun setFloatingSearchLongPressAction(action: FloatingSearchGestureAction) {
        update { it.copy(settings = it.settings.copy(floatingSearchLongPressAction = action)) }
    }

    fun setFloatingSearchSwipeUpAction(action: FloatingSearchGestureAction) {
        update { it.copy(settings = it.settings.copy(floatingSearchSwipeUpAction = action)) }
    }

    fun setFloatingSearchSlideAction(action: FloatingSearchGestureAction) {
        update { it.copy(settings = it.settings.copy(floatingSearchSlideAction = action)) }
    }

    fun moveFloatingSearchButtonOrder(button: FloatingSearchExtraButton, delta: Int) {
        update { current ->
            val list = FloatingSearchExtraButton.sanitizeOrder(current.settings.floatingSearchButtonOrder).toMutableList()
            val idx = list.indexOf(button)
            if (idx < 0) return@update current
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target == idx) return@update current
            list.add(target, list.removeAt(idx))
            current.copy(settings = current.settings.copy(floatingSearchButtonOrder = list))
        }
    }

    fun updateNotificationCard(
        itemId: String,
        transform: (HomeItem.NotificationCard) -> HomeItem.NotificationCard
    ) {
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationCard && item.id == itemId) {
                            val next = transform(item)
                            next.copy(
                                enabledContainerIdsOverride = next.enabledContainerIdsOverride?.distinct(),
                                enabledHubWidgetIdsOverride = next.enabledHubWidgetIdsOverride?.distinct(),
                                sectionOrderOverride = next.sectionOrderOverride?.distinct(),
                                notificationIncludePackagesOverride = next.notificationIncludePackagesOverride?.distinct(),
                                notificationExcludePackagesOverride = next.notificationExcludePackagesOverride?.distinct(),
                                maxVisibleCountOverride = next.maxVisibleCountOverride?.coerceIn(
                                    NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                                    NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                                )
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

    internal fun pruneOrphanedDisabledHubSections(
        current: LauncherState,
        candidateContainerIds: Set<String>,
        candidateWidgetIds: Set<String>
    ): LauncherState {
        if (candidateContainerIds.isEmpty() && candidateWidgetIds.isEmpty()) return current
        val remainingHubs = current.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .toList()

        val orphanContainerIds = if (candidateContainerIds.isEmpty()) {
            emptySet()
        } else {
            current.notificationCardContainers
                .asSequence()
                .filter { c ->
                    c.id in candidateContainerIds &&
                        !c.enabled &&
                        remainingHubs.none { hub -> hub.enabledContainerIdsOverride?.contains(c.id) == true }
                }
                .map { it.id }
                .toSet()
        }
        val orphanWidgets = if (candidateWidgetIds.isEmpty()) {
            emptyList()
        } else {
            current.smartHubWidgets.filter { hw ->
                hw.id in candidateWidgetIds &&
                    !hw.enabled &&
                    remainingHubs.none { hub -> hub.enabledHubWidgetIdsOverride?.contains(hw.id) == true }
            }
        }
        val orphanWidgetIds = orphanWidgets.mapTo(HashSet()) { it.id }
        if (orphanContainerIds.isEmpty() && orphanWidgetIds.isEmpty()) return current

        orphanWidgets.forEach { hw ->
            hw.slots.forEach { slot -> safeDeleteWidgetId(slot.appWidgetId) }
        }
        val removedTokens = buildSet {
            orphanContainerIds.forEach { add(SmartHubSectionKeys.forContainer(it)) }
            orphanWidgetIds.forEach { add(SmartHubSectionKeys.forWidget(it)) }
        }
        val removedShortcutIds = buildList {
            current.notificationCardContainers
                .filter { it.id in orphanContainerIds }
                .forEach { c ->
                    c.manualItemTokens.forEach { tok ->
                        if (tok.startsWith("shortcut:")) add(tok.removePrefix("shortcut:"))
                    }
                }
            orphanWidgets.forEach { hw ->
                hw.canvasIcons.forEach { ic ->
                    if (ic.token.startsWith("shortcut:")) add(ic.token.removePrefix("shortcut:"))
                }
            }
        }.distinct()

        val nextContainers = if (orphanContainerIds.isEmpty()) {
            current.notificationCardContainers
        } else {
            current.notificationCardContainers
                .filterNot { it.id in orphanContainerIds }
                .map { c ->
                    if (c.excludedContainerIds.any { it in orphanContainerIds }) {
                        c.copy(excludedContainerIds = c.excludedContainerIds.filterNot { it in orphanContainerIds })
                    } else {
                        c
                    }
                }
        }
        val nextWidgets = if (orphanWidgetIds.isEmpty()) {
            current.smartHubWidgets
        } else {
            current.smartHubWidgets.filterNot { it.id in orphanWidgetIds }
        }
        val nextGlobalOrder = current.settings.smartHubSectionOrder.filterNot { it in removedTokens }
        val nextPages = current.pages.map { page ->
            val needsCleanup = page.items.any {
                it is HomeItem.NotificationCard && (
                    it.enabledContainerIdsOverride?.any { id -> id in orphanContainerIds } == true ||
                        it.enabledHubWidgetIdsOverride?.any { id -> id in orphanWidgetIds } == true ||
                        it.sectionOrderOverride?.any { tok -> tok in removedTokens } == true
                    )
            }
            if (!needsCleanup) {
                page
            } else {
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationCard) {
                            item.copy(
                                enabledContainerIdsOverride = item.enabledContainerIdsOverride?.filterNot { it in orphanContainerIds },
                                enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride?.filterNot { it in orphanWidgetIds },
                                sectionOrderOverride = item.sectionOrderOverride?.filterNot { it in removedTokens }
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
        val cleaned = current.copy(
            pages = nextPages,
            notificationCardContainers = nextContainers,
            smartHubWidgets = nextWidgets,
            settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
        )
        return pruneOrphanShortcutStats(cleaned, removedShortcutIds)
    }

    fun updateWeatherCalendarWidgetOverrides(
        itemId: String,
        showWeatherOverride: Boolean?,
        showCalendarOverride: Boolean?
    ) {
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.WeatherCalendarWidget && item.id == itemId) {
                            item.copy(
                                showWeatherOverride = showWeatherOverride,
                                showCalendarOverride = showCalendarOverride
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

    fun updateNotificationsWidgetOverrides(
        itemId: String,
        showCardHeaderOverride: Boolean?,
        hideCardBackgroundOverride: Boolean?,
        notificationIncludePackagesOverride: List<String>? = null,
        notificationExcludePackagesOverride: List<String>? = null,
        groupNotificationsOverride: Boolean? = null,
        maxVisibleCountOverride: Int? = null
    ) {
        val clampedMax = maxVisibleCountOverride?.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        )
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationsWidget && item.id == itemId) {
                            item.copy(
                                showCardHeaderOverride = showCardHeaderOverride,
                                hideCardBackgroundOverride = hideCardBackgroundOverride,
                                notificationIncludePackagesOverride = notificationIncludePackagesOverride?.distinct(),
                                notificationExcludePackagesOverride = notificationExcludePackagesOverride?.distinct(),
                                groupNotificationsOverride = groupNotificationsOverride,
                                maxVisibleCountOverride = clampedMax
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

    fun updateAppDrawerWidgetOverrides(
        itemId: String,
        layoutStyleOverride: DrawerLayoutStyle?,
        columnsOverride: Int?,
        searchBarPositionOverride: DrawerSearchBarPosition?,
        showBottomBarOverride: Boolean?,
        showSectionsOverride: Boolean?,
        hiddenSectionsOverride: Set<DrawerSectionOption>?,
        hideHomeAppsOverride: Boolean?,
        azRailPositionOverride: DrawerAzRailPosition?
    ) {
        val clampedCols = columnsOverride?.coerceIn(
            HomeGridConfig.MIN_DRAWER_COLUMNS,
            HomeGridConfig.MAX_DRAWER_COLUMNS
        )
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.AppDrawerWidget && item.id == itemId) {
                            item.copy(
                                layoutStyleOverride = layoutStyleOverride,
                                columnsOverride = clampedCols,
                                searchBarPositionOverride = searchBarPositionOverride,
                                showBottomBarOverride = showBottomBarOverride,
                                showSectionsOverride = showSectionsOverride,
                                hiddenSectionsOverride = hiddenSectionsOverride,
                                hideHomeAppsOverride = hideHomeAppsOverride,
                                azRailPositionOverride = azRailPositionOverride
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
            val nextOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
                SmartHubSectionKeys.sanitizeOrder(
                    rawOrder = current.settings.smartHubSectionOrder,
                    containerIds = next.map { it.id },
                    widgetIds = current.smartHubWidgets.map { it.id }
                )
            } else {
                current.settings.smartHubSectionOrder
            }
            current.copy(
                notificationCardContainers = next,
                settings = current.settings.copy(smartHubSectionOrder = nextOrder)
            )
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
            val nextContainers = current.notificationCardContainers
                .filterNot { it.id == containerId }
                .map { c ->
                    if (containerId in c.excludedContainerIds) {
                        c.copy(excludedContainerIds = c.excludedContainerIds.filterNot { it == containerId })
                    } else {
                        c
                    }
                }
            val token = SmartHubSectionKeys.forContainer(containerId)
            val nextOrder = current.settings.smartHubSectionOrder.filterNot { it == token }
            val nextPages = current.pages.map { page ->
                val needsCleanup = page.items.any {
                    it is HomeItem.NotificationCard && (
                        it.enabledContainerIdsOverride?.contains(containerId) == true ||
                            it.sectionOrderOverride?.contains(token) == true
                        )
                }
                if (!needsCleanup) {
                    page
                } else {
                    page.copy(
                        items = page.items.map { item ->
                            if (item is HomeItem.NotificationCard) {
                                item.copy(
                                    enabledContainerIdsOverride = item.enabledContainerIdsOverride?.filterNot { it == containerId },
                                    sectionOrderOverride = item.sectionOrderOverride?.filterNot { it == token }
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
            }
            val removedShortcutIds = current.notificationCardContainers
                .firstOrNull { it.id == containerId }
                ?.manualItemTokens
                ?.mapNotNull { tok -> tok.takeIf { it.startsWith("shortcut:") }?.removePrefix("shortcut:") }
                .orEmpty()
            val updated = current.copy(
                pages = nextPages,
                notificationCardContainers = nextContainers,
                settings = current.settings.copy(smartHubSectionOrder = nextOrder)
            )
            pruneOrphanShortcutStats(updated, removedShortcutIds)
        }
    }

    fun moveSmartHubSection(token: String, delta: Int) {
        update { current ->
            val sanitized = SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = current.notificationCardContainers.map { it.id },
                widgetIds = current.smartHubWidgets.map { it.id }
            ).toMutableList()
            fun isVisibleInSheet(tok: String): Boolean = when (tok) {
                SmartHubSectionKeys.WEATHER_CALENDAR -> current.settings.showWeatherCalendarCard
                SmartHubSectionKeys.NOTIFICATIONS -> current.settings.showNotificationsInNotificationCard
                SmartHubSectionKeys.APP_DRAWER -> current.settings.showAppDrawerInSmartHub
                else -> true
            }
            val idx = sanitized.indexOf(token)
            if (idx < 0 || delta == 0) return@update current
            val step = if (delta < 0) -1 else 1
            var targetIdx = idx + step
            while (targetIdx in sanitized.indices && !isVisibleInSheet(sanitized[targetIdx])) {
                targetIdx += step
            }
            if (targetIdx !in sanitized.indices || targetIdx == idx) return@update current
            val moved = sanitized.removeAt(idx)
            sanitized.add(targetIdx, moved)
            val containerRank = HashMap<String, Int>()
            sanitized.forEachIndexed { i, t ->
                SmartHubSectionKeys.containerIdFrom(t)?.let { cid -> containerRank[cid] = i }
            }
            val sortedContainers = current.notificationCardContainers.sortedBy { containerRank[it.id] ?: Int.MAX_VALUE }
            current.copy(
                notificationCardContainers = sortedContainers,
                settings = current.settings.copy(smartHubSectionOrder = sanitized)
            )
        }
    }

    fun resetSmartHubSectionOrder() {
        update { current ->
            current.copy(
                settings = current.settings.copy(smartHubSectionOrder = emptyList())
            )
        }
    }


    fun createSmartHubCanvas(
        title: String = "Canvas",
        gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
        gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
        dynamicCanvasHeight: Boolean = true,
        enabled: Boolean = true
    ): SmartHubWidget = createSmartHubCanvasImpl(title, gridColumns, gridRows, dynamicCanvasHeight, enabled)

    fun addWidgetSlotToSmartHubContainer(
        containerId: String,
        label: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?
    ): Boolean = addWidgetSlotToSmartHubContainerImpl(containerId, label, appWidgetId, heightDp, providerComponent)

    fun addDirectWidgetToSmartHub(
        label: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?,
        targetHubCardId: String? = null
    ): SmartHubWidget? = addDirectWidgetToSmartHubImpl(label, appWidgetId, heightDp, providerComponent, targetHubCardId)

    fun addIconsToSmartHubCanvas(
        containerId: String,
        appKeys: Collection<String>,
        shortcutIds: Collection<String>,
        contactLookupKeys: Collection<String>,
        folderIds: Collection<String>
    ): Int = addIconsToSmartHubCanvasImpl(containerId, appKeys, shortcutIds, contactLookupKeys, folderIds)

    fun setSmartHubCanvasDynamicHeight(containerId: String, dynamicHeight: Boolean) =
        setSmartHubCanvasDynamicHeightImpl(containerId, dynamicHeight)

    fun moveOrResizeSmartHubCanvasWidget(
        containerId: String,
        slotId: String,
        newRect: GridRect
    ): Boolean = moveOrResizeSmartHubCanvasWidgetImpl(containerId, slotId, newRect)

    fun moveSmartHubCanvasIcon(
        containerId: String,
        iconId: String,
        targetCol: Int,
        targetRow: Int
    ): Boolean = moveSmartHubCanvasIconImpl(containerId, iconId, targetCol, targetRow)

    fun deleteSmartHubCanvasIcon(containerId: String, iconId: String) =
        deleteSmartHubCanvasIconImpl(containerId, iconId)

    fun updateSmartHubCanvasGridSize(
        containerId: String,
        gridColumns: Int? = null,
        gridRows: Int? = null
    ): Boolean = updateSmartHubCanvasGridSizeImpl(containerId, gridColumns, gridRows)

    fun updateBoundSmartHubWidgetSlotId(
        hubWidgetId: String,
        slotId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean = updateBoundSmartHubWidgetSlotIdImpl(hubWidgetId, slotId, newAppWidgetId, providerComponent)

    fun updateSmartHubWidget(widget: SmartHubWidget) = updateSmartHubWidgetImpl(widget)

    fun toggleSmartHubWidgetEnabled(hubWidgetId: String, enabled: Boolean) =
        toggleSmartHubWidgetEnabledImpl(hubWidgetId, enabled)

    fun toggleSmartHubWidgetSlotPadding(hubWidgetId: String, slotId: String) =
        toggleSmartHubWidgetSlotPaddingImpl(hubWidgetId, slotId)

    fun deleteSmartHubWidgetSlot(hubWidgetId: String, slotId: String) =
        deleteSmartHubWidgetSlotImpl(hubWidgetId, slotId)

    fun deleteSmartHubWidget(hubWidgetId: String) = deleteSmartHubWidgetImpl(hubWidgetId)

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

    fun toggleDrawerSectionVisibility(section: DrawerSectionOption) {
        update { current ->
            val nextHidden = if (section in current.settings.hiddenDrawerSections) {
                current.settings.hiddenDrawerSections - section
            } else {
                current.settings.hiddenDrawerSections + section
            }
            current.copy(
                settings = current.settings.copy(
                    hiddenDrawerSections = nextHidden
                )
            )
        }
    }

    fun resetDrawerSectionOrder() {
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    drawerSectionOrder = DrawerSectionOption.DEFAULT_ORDER,
                    hiddenDrawerSections = emptySet()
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

    fun setMostUsedDrawerLimit(limit: Int) {
        val sanitized = MostUsedConfig.sanitizeDrawerLimit(limit)
        update { it.copy(settings = it.settings.copy(mostUsedDrawerLimit = sanitized)) }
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

    fun setCompactChipCornerRadiusDp(radiusDp: Int) {
        val clamped = CompactChipConfig.sanitizeCornerRadiusDp(radiusDp)
        update { it.copy(settings = it.settings.copy(compactChipCornerRadiusDp = clamped)) }
    }

    fun recordRecentSearchItem(item: RecentSearchItem) {
        update(debounceSaveMs = USAGE_SAVE_DEBOUNCE_MS) { current ->
            val next = (listOf(item) + current.recentSearchItems.filterNot { it.id == item.id })
                .take(RecentSearchConfig.STORAGE_MAX_ITEMS)
            current.copy(recentSearchItems = next)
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
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(iconSizePercent = clamped)) }
    }

    fun setIconLabelSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(
            IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            IconAppearanceConfig.MAX_LABEL_SIZE_SP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(iconLabelSizeSp = clamped)) }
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

    fun setIconBadgeSizePercent(percent: Int) {
        val clamped = IconBadgeConfig.sanitizeSizePercent(percent)
        update { it.copy(settings = it.settings.copy(iconBadgeSizePercent = clamped)) }
    }

    fun moveIconBadgeOrder(badge: IconBadgeType, delta: Int) {
        val currentOrder = IconBadgeType.sanitizeOrder(state.settings.iconBadgeOrder).toMutableList()
        val idx = currentOrder.indexOf(badge)
        val targetIdx = (idx + delta).coerceIn(0, currentOrder.lastIndex)
        if (idx < 0 || idx == targetIdx) return
        val moved = currentOrder.removeAt(idx)
        currentOrder.add(targetIdx, moved)
        update { it.copy(settings = it.settings.copy(iconBadgeOrder = currentOrder)) }
    }

    fun setBadgeCorner(badge: IconBadgeType, corner: BadgeCornerPosition) {
        update { current ->
            val s = current.settings
            val next = when (badge) {
                IconBadgeType.PIN -> s.copy(pinBadgeCorner = corner)
                IconBadgeType.COUNT -> s.copy(countBadgeCorner = corner)
                IconBadgeType.LINK -> s.copy(linkBadgeCorner = corner)
                IconBadgeType.SHORTCUT -> s.copy(shortcutBadgeCorner = corner)
            }
            current.copy(settings = next)
        }
    }

    fun setShowShortcutOwnerBadge(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showShortcutOwnerBadge = show)) }
    }

    fun resetIconBadgesToDefaults() {
        update {
            it.copy(
                settings = it.settings.copy(
                    iconBadgeSizePercent = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
                    iconBadgeOrder = IconBadgeType.DEFAULT_ORDER,
                    pinBadgeCorner = IconBadgeConfig.DEFAULT_PIN_CORNER,
                    countBadgeCorner = IconBadgeConfig.DEFAULT_COUNT_CORNER,
                    linkBadgeCorner = IconBadgeConfig.DEFAULT_LINK_CORNER,
                    shortcutBadgeCorner = IconBadgeConfig.DEFAULT_SHORTCUT_CORNER,
                    showShortcutOwnerBadge = true
                )
            )
        }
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

    fun setUseAmoledInSystemDark(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(useAmoledInSystemDark = enabled)) }
    }

    fun setWallpaperColorSource(source: WallpaperColorSource) {
        update { it.copy(settings = it.settings.copy(wallpaperColorSource = source)) }
    }

    fun setThemeAccent(accent: ThemeAccentOption) {
        update { it.copy(settings = it.settings.copy(themeAccent = accent)) }
    }

    fun setThemeContrast(contrast: ThemeContrastOption) {
        update { it.copy(settings = it.settings.copy(themeContrast = contrast)) }
    }

    fun setThemeSurfaceTint(tint: ThemeSurfaceTintOption) {
        update { it.copy(settings = it.settings.copy(themeSurfaceTint = tint)) }
    }

    fun setThemeMotionStyle(motionStyle: ThemeMotionStyleOption) {
        update { it.copy(settings = it.settings.copy(themeMotionStyle = motionStyle)) }
    }

    fun setThemeFontStyle(fontStyle: ThemeFontStyleOption) {
        update { it.copy(settings = it.settings.copy(themeFontStyle = fontStyle)) }
    }

    fun setSurfaceOpacityPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(surfaceOpacityPercent = clamped)) }
    }

    fun setGlassBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(glassBlurRadiusDp = clamped)) }
    }

    fun setWidgetBlurEnabled(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(widgetBlurEnabled = enabled)) }
    }

    fun setWidgetBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(widgetBlurRadiusDp = clamped)) }
    }

    fun setWidgetBlurVibrancyPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        )
        update(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { it.copy(settings = it.settings.copy(widgetBlurVibrancyPercent = clamped)) }
    }

    fun setWidgetBlurGrainEnabled(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(widgetBlurGrainEnabled = enabled)) }
    }

    fun setShowWidgetBorders(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWidgetBorders = show)) }
    }



    fun setShowWeatherInNotificationCard(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showWeatherInNotificationCard = show)) }
    }

    fun setWeatherConfig(
        provider: WeatherProviderOption = state.settings.weatherProvider,
        apiKey: String,
        openWeatherApiKey: String = state.settings.openWeatherApiKey,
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
                    weatherProvider = provider,
                    weatherApiKey = apiKey.trim(),
                    openWeatherApiKey = openWeatherApiKey.trim(),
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

    private fun prependRecentUsedItem(
        current: List<RecentSearchItem>,
        entry: RecentSearchItem
    ): List<RecentSearchItem> =
        (listOf(entry) + current.filterNot { it.id == entry.id })
            .take(RecentSearchConfig.STORAGE_MAX_ITEMS)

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
        val recentEntry = RecentSearchItem.App(appKey)
        update(debounceSaveMs = USAGE_SAVE_DEBOUNCE_MS) { current ->
            current.copy(
                appUsageStats = incrementUsageStat(current.appUsageStats, appKey, nowMillis),
                recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
            )
        }
    }

    fun recordShortcutLaunch(shortcutId: String, nowMillis: Long = System.currentTimeMillis()) {
        if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return
        val usageKey = MostUsedKeys.forShortcut(shortcutId)
        val recentEntry = RecentSearchItem.Shortcut(shortcutId)
        update(debounceSaveMs = USAGE_SAVE_DEBOUNCE_MS) { current ->
            current.copy(
                appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
                recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
            )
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
        update(debounceSaveMs = USAGE_SAVE_DEBOUNCE_MS) { current ->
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
            val recentEntry = RecentSearchItem.Shortcut(targetId)
            current.copy(
                pinnedShortcuts = nextShortcuts,
                appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
                recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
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
        val recentEntry = RecentSearchItem.Contact(contact.lookupKey)
        update(debounceSaveMs = USAGE_SAVE_DEBOUNCE_MS) { current ->
            current.copy(
                cachedContacts = current.cachedContacts + (contact.lookupKey to contact),
                appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
                recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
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

    fun setDrawerLayoutStyle(style: DrawerLayoutStyle) {
        update { it.copy(settings = it.settings.copy(drawerLayoutStyle = style)) }
    }

    fun setCompactChipSizePercent(percent: Int) {
        val clamped = CompactChipConfig.sanitizeSizePercent(percent)
        update { it.copy(settings = it.settings.copy(compactChipSizePercent = clamped)) }
    }

    fun setDrawerCompactChipColumns(columns: Int) {
        val sanitized = CompactChipConfig.sanitizeColumns(columns)
        update { it.copy(settings = it.settings.copy(drawerCompactChipColumns = sanitized)) }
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

    fun setShowDrawerBottomBar(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showDrawerBottomBar = show)) }
    }

    fun setDrawerBottomBarOrder(order: List<DrawerControlBarButton>) {
        val sanitized = DrawerControlBarButton.sanitizeOrder(order)
        update { it.copy(settings = it.settings.copy(drawerBottomBarOrder = sanitized)) }
    }

    fun toggleDrawerBottomBarButtonVisibility(button: DrawerControlBarButton) {
        update { current ->
            val nextHidden = if (button in current.settings.hiddenDrawerBottomBarButtons) {
                current.settings.hiddenDrawerBottomBarButtons - button
            } else {
                current.settings.hiddenDrawerBottomBarButtons + button
            }
            current.copy(settings = current.settings.copy(hiddenDrawerBottomBarButtons = nextHidden))
        }
    }

    fun resetDrawerBottomBarButtons() {
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    drawerBottomBarOrder = DrawerControlBarButton.DEFAULT_ORDER,
                    hiddenDrawerBottomBarButtons = emptySet()
                )
            )
        }
    }

    fun setDrawerKeyboardMode(mode: DrawerKeyboardMode) {
        update { it.copy(settings = it.settings.copy(drawerKeyboardMode = mode)) }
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
            if (token in currentOrder) {
                nowPinned = false
                current.copy(
                    pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
                )
            } else {
                nowPinned = true
                val hiddenToken = DrawerHiddenItemKeys.forApp(appKey)
                current.copy(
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
            if (token in currentOrder) {
                nowPinned = false
                current.copy(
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
            current.copy(pinnedDrawerItemOrder = sanitized)
        }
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

    fun setHomeGesture(
        slot: HomeGestureSlot,
        action: HomeGestureAction,
        target: String = ""
    ) {
        val cleanTarget = if (
            action == HomeGestureAction.LAUNCH_APP ||
            action == HomeGestureAction.LAUNCH_SHORTCUT
        ) {
            target.trim()
        } else {
            ""
        }
        update { current ->
            val s = current.settings
            val nextSettings = when (slot) {
                HomeGestureSlot.DOUBLE_TAP -> s.copy(
                    doubleTapHomeAction = action,
                    doubleTapHomeTarget = cleanTarget
                )
                HomeGestureSlot.SWIPE_UP -> s.copy(
                    swipeUpHomeAction = action,
                    swipeUpHomeTarget = cleanTarget
                )
                HomeGestureSlot.SWIPE_DOWN -> s.copy(
                    swipeDownHomeAction = action,
                    swipeDownHomeTarget = cleanTarget
                )
            }
            pruneOrphanPinnedShortcuts(current.copy(settings = nextSettings))
        }
    }

    fun assignPinnedShortcutToGesture(
        slot: HomeGestureSlot,
        shortcut: PinnedShortcut
    ): String {
        var resolvedId = shortcut.id
        update { current ->
            val liveExisting = findExistingMatchingShortcut(current, shortcut)
            resolvedId = liveExisting?.id ?: shortcut.id
            val merged = if (liveExisting != null) {
                liveExisting.copy(
                    label = shortcut.label.ifBlank { liveExisting.label },
                    iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
                )
            } else {
                shortcut
            }
            val s = current.settings
            val nextSettings = when (slot) {
                HomeGestureSlot.DOUBLE_TAP -> s.copy(
                    doubleTapHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                    doubleTapHomeTarget = resolvedId
                )
                HomeGestureSlot.SWIPE_UP -> s.copy(
                    swipeUpHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                    swipeUpHomeTarget = resolvedId
                )
                HomeGestureSlot.SWIPE_DOWN -> s.copy(
                    swipeDownHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                    swipeDownHomeTarget = resolvedId
                )
            }
            pruneOrphanPinnedShortcuts(
                current.copy(
                    pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
                    settings = nextSettings
                )
            )
        }
        return resolvedId
    }

    fun setDrawerSwipeDownToClose(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(drawerSwipeDownToClose = enabled)) }
    }

    fun resetGesturesToDefaults() {
        update { current ->
            pruneOrphanPinnedShortcuts(
                current.copy(
                    settings = current.settings.copy(
                        doubleTapHomeAction = HomeGestureAction.LOCK_SCREEN,
                        doubleTapHomeTarget = "",
                        swipeUpHomeAction = HomeGestureAction.OPEN_DRAWER,
                        swipeUpHomeTarget = "",
                        swipeDownHomeAction = HomeGestureAction.OPEN_SEARCH,
                        swipeDownHomeTarget = "",
                        drawerSwipeDownToClose = true
                    )
                )
            )
        }
    }

    fun setEnableDebugLogging(enabled: Boolean) {
        LauncherLogger.mirrorDebugToLogcat = enabled
        update { it.copy(settings = it.settings.copy(enableDebugLogging = enabled)) }
        if (enabled) {
            LauncherLogger.i("LauncherSettings", "Verbose debug logging enabled")
        }
    }

    fun resetThemeAndSurfacesToDefaults() {
        val defaults = com.anu.launcher.model.LauncherSettings()
        update {
            it.copy(
                settings = it.settings.copy(
                    themeMode = defaults.themeMode,
                    wallpaperThemeVariant = defaults.wallpaperThemeVariant,
                    useAmoledInSystemDark = defaults.useAmoledInSystemDark,
                    wallpaperColorSource = defaults.wallpaperColorSource,
                    themeAccent = defaults.themeAccent,
                    themeContrast = defaults.themeContrast,
                    themeSurfaceTint = defaults.themeSurfaceTint,
                    themeMotionStyle = defaults.themeMotionStyle,
                    themeFontStyle = defaults.themeFontStyle,
                    surfaceOpacityPercent = defaults.surfaceOpacityPercent,
                    glassBlurRadiusDp = defaults.glassBlurRadiusDp,
                    notificationCornerRadiusDp = defaults.notificationCornerRadiusDp,
                    showWidgetBorders = defaults.showWidgetBorders,
                    widgetBlurEnabled = defaults.widgetBlurEnabled,
                    widgetBlurRadiusDp = defaults.widgetBlurRadiusDp,
                    widgetBlurVibrancyPercent = defaults.widgetBlurVibrancyPercent,
                    widgetBlurGrainEnabled = defaults.widgetBlurGrainEnabled,
                    transparentStatusBar = defaults.transparentStatusBar,
                    transparentNavigationBar = defaults.transparentNavigationBar
                )
            )
        }
    }

    fun resetAllSettingsToDefaults(keepWeatherApiKeys: Boolean = true) {
        val defaults = com.anu.launcher.model.LauncherSettings()
        update { current ->
            val nextSettings = if (keepWeatherApiKeys) {
                defaults.copy(
                    weatherApiKey = current.settings.weatherApiKey,
                    openWeatherApiKey = current.settings.openWeatherApiKey
                )
            } else {
                defaults
            }
            val withSettings = current.copy(settings = nextSettings)
            if (current.settings.homeColumns != nextSettings.homeColumns ||
                current.settings.homeRows != nextSettings.homeRows
            ) {
                reflowHomeGridSize(withSettings, nextSettings.homeColumns, nextSettings.homeRows)
            } else {
                withSettings
            }
        }
        LauncherLogger.mirrorDebugToLogcat = state.settings.enableDebugLogging
    }

    /**
     * Updates Home Screen grid dimensions and safely reflows any out-of-bounds or overlapping items
     * so shrinking the grid never loses icons or clips widgets.
     */
    fun setHomeGridSize(columns: Int, rows: Int) {
        val clampedCols = columns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
        val clampedRows = rows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
        if (clampedCols == state.settings.homeColumns && clampedRows == state.settings.homeRows) return
        LauncherLogger.d("LauncherStateHolder", "Home grid resized to ${clampedCols}x${clampedRows}")
        update { current -> reflowHomeGridSize(current, clampedCols, clampedRows) }
    }
    // -----------------------------------------------------------------------
    // Multi-page Home management
    // -----------------------------------------------------------------------

    fun addHomePage(): Int {
        if (state.pages.size >= HomeGridConfig.MAX_PAGES) {
            return state.pages.lastIndex.coerceAtLeast(0)
        }
        var newIndex = 0
        update { current ->
            if (current.pages.size >= HomeGridConfig.MAX_PAGES) {
                newIndex = current.pages.lastIndex.coerceAtLeast(0)
                current
            } else {
                val newPage = HomePage(id = UUID.randomUUID().toString())
                val nextPages = current.pages + newPage
                newIndex = nextPages.lastIndex
                current.copy(pages = nextPages)
            }
        }
        return newIndex
    }

    /**
     * Prepends a new Home page on the far left (index 0) and shifts [LauncherState.primaryPageIndex]
     * by +1 so the user's main Home page stays primary.
     */
    fun addHomePageAtLeft(): Boolean {
        if (state.pages.size >= HomeGridConfig.MAX_PAGES) {
            return false
        }
        var added = false
        update { current ->
            if (current.pages.size >= HomeGridConfig.MAX_PAGES) {
                current
            } else {
                added = true
                val newPage = HomePage(id = UUID.randomUUID().toString())
                val nextPages = listOf(newPage) + current.pages
                val nextPrimary = (current.safePrimaryPageIndex + 1).coerceIn(0, nextPages.lastIndex)
                current.copy(
                    pages = nextPages,
                    primaryPageIndex = nextPrimary
                )
            }
        }
        return added
    }

    fun setPrimaryHomePage(pageIndex: Int) {
        update { current ->
            val safeIdx = pageIndex.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
            current.copy(primaryPageIndex = safeIdx)
        }
    }

    fun moveHomePage(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex == toIndex) return false
        if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices) return false
        update { current ->
            if (fromIndex !in current.pages.indices || toIndex !in current.pages.indices) {
                current
            } else {
                val primaryId = current.pages.getOrNull(current.safePrimaryPageIndex)?.id
                val mut = current.pages.toMutableList()
                val moved = mut.removeAt(fromIndex)
                mut.add(toIndex, moved)
                val nextPrimary = primaryId
                    ?.let { pid -> mut.indexOfFirst { it.id == pid }.takeIf { it >= 0 } }
                    ?: current.safePrimaryPageIndex.coerceIn(0, mut.lastIndex)
                current.copy(
                    pages = mut,
                    primaryPageIndex = nextPrimary
                )
            }
        }
        return true
    }

    fun updatePopupWidgetShortcutHeight(shortcutId: String, heightDp: Int) {
        val clamped = heightDp.coerceIn(
            LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
            LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
        )
        update { current ->
            val existing = current.pinnedShortcuts[shortcutId] ?: return@update current
            if (existing.popupWidgetHeightDp == clamped) return@update current
            val nextMap = LinkedHashMap(current.pinnedShortcuts)
            nextMap[shortcutId] = existing.copy(popupWidgetHeightDp = clamped)
            current.copy(pinnedShortcuts = nextMap)
        }
    }

    fun updateBoundPopupWidgetShortcutId(
        shortcutId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean {
        val existingShortcut = state.pinnedShortcuts[shortcutId] ?: return false
        val oldId = existingShortcut.popupWidgetId
        if (oldId != AppWidgetManager.INVALID_APPWIDGET_ID && oldId != newAppWidgetId) {
            safeDeleteWidgetId(oldId)
        }
        var updated = false
        update { current ->
            val existing = current.pinnedShortcuts[shortcutId] ?: return@update current
            updated = true
            val nextMap = LinkedHashMap(current.pinnedShortcuts)
            nextMap[shortcutId] = existing.copy(
                popupWidgetId = newAppWidgetId,
                popupWidgetProvider = providerComponent ?: existing.popupWidgetProvider
            )
            current.copy(pinnedShortcuts = nextMap)
        }
        return updated
    }

    fun setPageVerticalScrollEnabled(pageIndex: Int, enabled: Boolean) {
        if (pageIndex !in state.pages.indices) return
        if (state.pages[pageIndex].verticalScrollEnabled == enabled) return
        LauncherLogger.d("LauncherStateHolder", "Page $pageIndex verticalScrollEnabled=$enabled")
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

    fun removeHomePage(pageIndex: Int, removeContents: Boolean = false): Boolean = removeHomePageImpl(pageIndex, removeContents)

    // -----------------------------------------------------------------------
    // Folder Creation, Merging, Linking & Editing
    // -----------------------------------------------------------------------

    fun createDrawerFolder(
        name: String,
        appKeys: List<String>,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder = createDrawerFolderImpl(name, appKeys, shortcutIds, contactLookupKeys, childFolderIds)

    fun createHomeFolder(
        name: String,
        appKeys: List<String>,
        pageIndex: Int,
        preferredCell: GridCell? = null,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder = createHomeFolderImpl(name, appKeys, pageIndex, preferredCell, shortcutIds, contactLookupKeys, childFolderIds)

    fun mergeAppsIntoHomeFolder(
        draggedAppKey: String,
        draggedHomeItemId: String?,
        targetHomeItemId: String,
        targetAppKey: String,
        targetPageIndex: Int,
        folderName: String = "Folder"
    ): LauncherFolder? = mergeAppsIntoHomeFolderImpl(draggedAppKey, draggedHomeItemId, targetHomeItemId, targetAppKey, targetPageIndex, folderName)

    fun mergeAppsIntoDrawerFolder(
        firstAppKey: String,
        secondAppKey: String,
        folderName: String = "Folder"
    ): LauncherFolder? = mergeAppsIntoDrawerFolderImpl(firstAppKey, secondAppKey, folderName)

    fun dropAppIntoFolder(
        folderId: String,
        appKey: String,
        draggedHomeItemId: String? = null
    ) = dropAppIntoFolderImpl(folderId, appKey, draggedHomeItemId)

    fun linkFolderToHome(
        folderId: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = linkFolderToHomeImpl(folderId, pageIndex, preferredCell)

    fun linkFolderToDrawer(folderId: String): Boolean = linkFolderToDrawerImpl(folderId)

    fun removeAppFromFolder(folderId: String, appKey: String) = removeAppFromFolderImpl(folderId, appKey)

    fun renameFolder(folderId: String, newName: String) = renameFolderImpl(folderId, newName)

    fun updateFolderContents(
        folderId: String,
        appKeys: List<String>,
        shortcutIds: List<String>,
        contactLookupKeys: List<String>,
        childFolderIds: List<String>
    ) = updateFolderContentsImpl(folderId, appKeys, shortcutIds, contactLookupKeys, childFolderIds)

    fun addItemsToHomePage(
        pageIndex: Int,
        appKeys: List<String>,
        shortcutIds: List<String>,
        contactLookupKeys: List<String>,
        folderIds: List<String>
    ): Int = addItemsToHomePageImpl(pageIndex, appKeys, shortcutIds, contactLookupKeys, folderIds)

    fun addAppToFolder(folderId: String, appKey: String) = addAppToFolderImpl(folderId, appKey)

    fun updateFolderSettings(
        folderId: String,
        gridColumns: Int?,
        gridRows: Int?,
        sortMode: FolderSortMode?,
        showSections: Boolean?
    ) = updateFolderSettingsImpl(folderId, gridColumns, gridRows, sortMode, showSections)

    fun updateFolderIcon(
        folderId: String,
        iconCategory: String?,
        iconColorArgb: Int?
    ) = updateFolderIconImpl(folderId, iconCategory, iconColorArgb)

    fun updateFolderCustomOrder(
        folderId: String,
        newOrderTokens: List<String>,
        switchToUserDefined: Boolean = true
    ) = updateFolderCustomOrderImpl(folderId, newOrderTokens, switchToUserDefined)

    fun createNestedFolder(
        parentFolderId: String,
        name: String,
        appKeys: List<String>,
        shortcutIds: List<String> = emptyList(),
        contactLookupKeys: List<String> = emptyList(),
        childFolderIds: List<String> = emptyList()
    ): LauncherFolder? = createNestedFolderImpl(parentFolderId, name, appKeys, shortcutIds, contactLookupKeys, childFolderIds)

    fun addExistingFolderToFolder(
        parentFolderId: String,
        childFolderId: String,
        sourceParentFolderId: String? = null,
        removeFromDrawer: Boolean = false,
        draggedHomeItemId: String? = null
    ): Boolean = addExistingFolderToFolderImpl(parentFolderId, childFolderId, sourceParentFolderId, removeFromDrawer, draggedHomeItemId)

    fun removeChildFolderFromParent(parentFolderId: String, childFolderId: String) = removeChildFolderFromParentImpl(parentFolderId, childFolderId)

    fun moveChildFolderToHome(
        parentFolderId: String,
        childFolderId: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromParent: Boolean = true
    ): Boolean = moveChildFolderToHomeImpl(parentFolderId, childFolderId, targetPageIndex, preferredCell, removeFromParent)

    fun moveChildFolderToDrawer(
        parentFolderId: String,
        childFolderId: String,
        removeFromParent: Boolean = true
    ): Boolean = moveChildFolderToDrawerImpl(parentFolderId, childFolderId, removeFromParent)

    /**
     * Remembers labels for all apps placed in folders so uninstalled apps stay visible in
     * Folder Settings and automatically restore into their folder when reinstalled — even if
     * the app's launcher activity class name changed on reinstall.
     */
    fun reconcileInstalledApps(installedApps: List<AppInfo>) = reconcileInstalledAppsImpl(installedApps)

    fun forgetUninstalledAppInFolder(folderId: String, appKey: String) = forgetUninstalledAppInFolderImpl(folderId, appKey)

    fun unlinkFolderFromHome(folderId: String) = unlinkFolderFromHomeImpl(folderId)

    fun unlinkFolderFromDrawer(folderId: String) = unlinkFolderFromDrawerImpl(folderId)

    fun deleteFolderEverywhere(folderId: String) = deleteFolderEverywhereImpl(folderId)

    // -----------------------------------------------------------------------
    // Folder Widgets (Add, Rebind, Resize, Remove, Move Home <-> Folder)
    // -----------------------------------------------------------------------

    fun addWidgetToFolder(
        folderId: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?
    ): Boolean = addWidgetToFolderImpl(folderId, appWidgetId, heightDp, providerComponent)

    fun updateBoundFolderWidgetId(
        folderId: String,
        folderWidgetId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean = updateBoundFolderWidgetIdImpl(folderId, folderWidgetId, newAppWidgetId, providerComponent)

    fun resizeFolderWidget(folderId: String, folderWidgetId: String, deltaDp: Int) = resizeFolderWidgetImpl(folderId, folderWidgetId, deltaDp)

    fun removeWidgetFromFolder(folderId: String, folderWidgetId: String) = removeWidgetFromFolderImpl(folderId, folderWidgetId)

    fun moveHomeWidgetToFolder(widgetItemId: String, targetFolderId: String): Boolean = moveHomeWidgetToFolderImpl(widgetItemId, targetFolderId)

    fun moveFolderWidgetToHome(
        folderId: String,
        folderWidgetId: String,
        targetPageIndex: Int
    ): Boolean = moveFolderWidgetToHomeImpl(folderId, folderWidgetId, targetPageIndex)

    // -----------------------------------------------------------------------
    // Home Screen Sub-Grid Placement, Movement & Resizing
    // -----------------------------------------------------------------------

    fun addAppToHome(
        appKey: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = addAppToHomeImpl(appKey, pageIndex, preferredCell)

    fun moveHomeItemToCell(
        itemId: String,
        targetPageIndex: Int,
        targetCell: GridCell
    ): Boolean = moveHomeItemToCellImpl(itemId, targetPageIndex, targetCell)

    fun moveHomeItemToPage(itemId: String, targetPageIndex: Int): Boolean = moveHomeItemToPageImpl(itemId, targetPageIndex)

    fun swapHomeItemsOnPage(pageIndex: Int, itemIdA: String, itemIdB: String) = swapHomeItemsOnPageImpl(pageIndex, itemIdA, itemIdB)

    // -----------------------------------------------------------------------
    // Pinned Shortcuts (Home & Folder management)
    // -----------------------------------------------------------------------

    fun addPinnedShortcutToHome(
        shortcut: PinnedShortcut,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = addPinnedShortcutToHomeImpl(shortcut, pageIndex, preferredCell)

    fun addPinnedShortcutToFolder(
        shortcut: PinnedShortcut,
        folderId: String
    ): Boolean = addPinnedShortcutToFolderImpl(shortcut, folderId)

    fun addPinnedShortcutToDrawerReturningId(shortcut: PinnedShortcut): Pair<String, Boolean> = addPinnedShortcutToDrawerReturningIdImpl(shortcut)

    fun addPinnedShortcutToDrawer(shortcut: PinnedShortcut): Boolean = addPinnedShortcutToDrawerImpl(shortcut)

    fun linkPinnedShortcutToDrawer(shortcutId: String): Boolean = linkPinnedShortcutToDrawerImpl(shortcutId)

    fun deleteShortcutEverywhere(shortcutId: String) = deleteShortcutEverywhereImpl(shortcutId)

    fun pinDrawerShortcutToHome(
        shortcutId: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = pinDrawerShortcutToHomeImpl(shortcutId, pageIndex, preferredCell)

    fun dropPinnedShortcutIntoFolder(
        folderId: String,
        shortcutId: String,
        draggedHomeItemId: String? = null,
        removeFromDrawer: Boolean = false
    ): Boolean = dropPinnedShortcutIntoFolderImpl(folderId, shortcutId, draggedHomeItemId, removeFromDrawer)

    fun moveFolderAppToHome(
        sourceFolderId: String,
        appKey: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean = moveFolderAppToHomeImpl(sourceFolderId, appKey, targetPageIndex, preferredCell, removeFromSourceFolder)

    fun moveFolderAppToFolder(
        sourceFolderId: String,
        targetFolderId: String,
        appKey: String,
        removeFromSourceFolder: Boolean = true
    ): Boolean = moveFolderAppToFolderImpl(sourceFolderId, targetFolderId, appKey, removeFromSourceFolder)

    fun moveFolderShortcutToHome(
        folderId: String,
        shortcutId: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean = moveFolderShortcutToHomeImpl(folderId, shortcutId, targetPageIndex, preferredCell, removeFromSourceFolder)

    fun moveFolderShortcutToFolder(
        sourceFolderId: String,
        targetFolderId: String,
        shortcutId: String,
        removeFromSourceFolder: Boolean = true
    ): Boolean = moveFolderShortcutToFolderImpl(sourceFolderId, targetFolderId, shortcutId, removeFromSourceFolder)

    // -----------------------------------------------------------------------
    // Contacts Placement (Home Pages, Folders & App Drawer)
    // -----------------------------------------------------------------------

    fun addContactToHome(
        contact: CachedContact,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = addContactToHomeImpl(contact, pageIndex, preferredCell)

    fun pinCachedContactToHome(
        lookupKey: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean = pinCachedContactToHomeImpl(lookupKey, pageIndex, preferredCell)

    fun addContactToFolder(
        contact: CachedContact,
        folderId: String
    ): Boolean = addContactToFolderImpl(contact, folderId)

    fun addContactToDrawerReturningKey(contact: CachedContact): Pair<String, Boolean> = addContactToDrawerReturningKeyImpl(contact)

    fun addContactToDrawer(contact: CachedContact): Boolean = addContactToDrawerImpl(contact)

    fun linkContactToDrawer(lookupKey: String): Boolean = linkContactToDrawerImpl(lookupKey)

    fun deleteContactEverywhere(lookupKey: String) = deleteContactEverywhereImpl(lookupKey)

    fun removeContactFromFolder(folderId: String, lookupKey: String) = removeContactFromFolderImpl(folderId, lookupKey)

    fun dropContactIntoFolder(
        folderId: String,
        lookupKey: String,
        draggedHomeItemId: String? = null,
        sourceFolderId: String? = null,
        removeFromDrawer: Boolean = false
    ): Boolean = dropContactIntoFolderImpl(folderId, lookupKey, draggedHomeItemId, sourceFolderId, removeFromDrawer)

    fun moveFolderContactToHome(
        folderId: String,
        lookupKey: String,
        targetPageIndex: Int,
        preferredCell: GridCell? = null,
        removeFromSourceFolder: Boolean = true
    ): Boolean = moveFolderContactToHomeImpl(folderId, lookupKey, targetPageIndex, preferredCell, removeFromSourceFolder)

    fun removeShortcutFromFolder(folderId: String, shortcutId: String) = removeShortcutFromFolderImpl(folderId, shortcutId)

    fun removeHomeItem(itemId: String) = removeHomeItemImpl(itemId)

    fun addWidgetToHome(
        appWidgetId: Int,
        colSpanFullCells: Int,
        rowSpanFullCells: Int,
        pageIndex: Int,
        providerComponent: String?
    ) = addWidgetToHomeImpl(appWidgetId, colSpanFullCells, rowSpanFullCells, pageIndex, providerComponent)

    fun updateBoundHomeWidgetId(
        itemId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean = updateBoundHomeWidgetIdImpl(itemId, newAppWidgetId, providerComponent)

    fun addNotificationCardToHome(pageIndex: Int) = addNotificationCardToHomeImpl(pageIndex)

    fun addWeatherCalendarWidgetToHome(pageIndex: Int) = addWeatherCalendarWidgetToHomeImpl(pageIndex)

    fun addNotificationsWidgetToHome(pageIndex: Int) = addNotificationsWidgetToHomeImpl(pageIndex)

    fun addAppDrawerWidgetToHome(pageIndex: Int) = addAppDrawerWidgetToHomeImpl(pageIndex)

    /**
     * Resizes a Home widget or built-in Notification card to an explicit sub-grid [GridRect],
     * enabling smooth resizing from all 4 corners and all 4 edges (top, bottom, left, right).
     * Automatically slides along obstacles on diagonal drags and stops cleanly at the closest
     * valid boundary. Returns true only if the item's GridRect actually changed.
     */
    fun resizeWidgetRect(
        itemId: String,
        targetRect: GridRect
    ): Boolean = resizeWidgetRectImpl(itemId, targetRect)

    companion object {
        private const val USAGE_SAVE_DEBOUNCE_MS = 3_000L
        private const val SLIDER_SAVE_DEBOUNCE_MS = 300L
    }

}
