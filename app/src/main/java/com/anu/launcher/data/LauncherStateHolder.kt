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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubCanvasConfig
import com.anu.launcher.model.SmartHubCanvasIconItem
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.model.SmartHubWidgetSlot
import kotlin.math.roundToInt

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

    private val saveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LauncherStateSaveThread").apply { isDaemon = true }
    }
    private val pendingSaveState = AtomicReference<LauncherState?>(null)
    private val saveScheduled = AtomicBoolean(false)
    private val saveWriteLock = Any()

    @Volatile
    private var lastKnownDiskTimestamp: Long = storage.lastModifiedMillis()

    private fun commitNextPendingSave(): Boolean = synchronized(saveWriteLock) {
        val snapshot = pendingSaveState.getAndSet(null) ?: return false
        lastKnownDiskTimestamp = storage.save(snapshot)
        true
    }

    private fun enqueueSave(nextState: LauncherState) {
        pendingSaveState.set(nextState)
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
        if (!awaitCompletion) {
            if (pendingSaveState.get() != null && saveScheduled.compareAndSet(false, true)) {
                runCatching { saveExecutor.execute { drainPendingSaves() } }.onFailure { err ->
                    LauncherLogger.e("LauncherStateHolder", "Async flush scheduling failed; falling back to sync save", err)
                    saveScheduled.set(false)
                    while (commitNextPendingSave()) {
                        // Fallback sync flush only if executor is unavailable.
                    }
                }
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
        transform: (LauncherState) -> LauncherState
    ) {
        val previousState = state
        val transformed = transform(previousState)
        var next = pruneOrphanPinnedShortcuts(transformed)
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
        update { it.copy(settings = it.settings.copy(notificationControlButtonScalePercent = clamped)) }
    }

    fun setNotificationActionButtonScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationActionButtonScalePercent = clamped)) }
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

    fun setNotificationHeaderTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationHeaderTextScalePercent = clamped)) }
    }

    fun setNotificationTitleTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationTitleTextScalePercent = clamped)) }
    }

    fun setNotificationBodyTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationBodyTextScalePercent = clamped)) }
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
        update { it.copy(settings = it.settings.copy(notificationImageScalePercent = clamped)) }
    }

    fun setNotificationAppIconScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationAppIconScalePercent = clamped)) }
    }

    fun setNotificationThumbScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationThumbScalePercent = clamped)) }
    }

    fun setNotificationBigPictureScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationBigPictureScalePercent = clamped)) }
    }

    fun setNotificationChatPhotoScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        update { it.copy(settings = it.settings.copy(notificationChatPhotoScalePercent = clamped)) }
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
        update { it.copy(settings = it.settings.copy(notificationItemSpacingDp = clamped)) }
    }

    fun setSmartHubContainerSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
            NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
        )
        update { it.copy(settings = it.settings.copy(smartHubContainerSpacingDp = clamped)) }
    }

    fun setNotificationCardPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        )
        update { it.copy(settings = it.settings.copy(notificationCardPaddingDp = clamped)) }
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

    fun updateNotificationCardOverrides(
        itemId: String,
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?,
        enabledHubWidgetIdsOverride: List<String>? = null,
        pinNotificationsOverride: Boolean? = null,
        showCardHeaderOverride: Boolean? = null,
        hideCardBackgroundOverride: Boolean? = null,
        sectionOrderOverride: List<String>? = null,
        notificationIncludePackagesOverride: List<String>? = null,
        notificationExcludePackagesOverride: List<String>? = null,
        showAppDrawerOverride: Boolean? = null,
        groupNotificationsOverride: Boolean? = null,
        maxVisibleCountOverride: Int? = null
    ) {
        val clampedMax = maxVisibleCountOverride?.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        )
        update { current ->
            val prevCard = current.pages
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<HomeItem.NotificationCard>()
                .firstOrNull { it.id == itemId }
            val nextContainerOverride = enabledContainerIdsOverride?.distinct()
            val nextWidgetOverride = enabledHubWidgetIdsOverride?.distinct()
            val droppedContainerIds = if (prevCard != null && prevCard.enabledContainerIdsOverride != null) {
                val keptSet = nextContainerOverride?.toSet().orEmpty()
                prevCard.enabledContainerIdsOverride.filterNot { it in keptSet }.toSet()
            } else {
                emptySet()
            }
            val droppedWidgetIds = if (prevCard != null && prevCard.enabledHubWidgetIdsOverride != null) {
                val keptSet = nextWidgetOverride?.toSet().orEmpty()
                prevCard.enabledHubWidgetIdsOverride.filterNot { it in keptSet }.toSet()
            } else {
                emptySet()
            }
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationCard && item.id == itemId) {
                            item.copy(
                                showNotificationsOverride = showNotificationsOverride,
                                pinNotificationsOverride = pinNotificationsOverride,
                                showCardHeaderOverride = showCardHeaderOverride,
                                showWeatherCalendarOverride = showWeatherCalendarOverride,
                                pinWeatherCalendarOverride = pinWeatherCalendarOverride,
                                hideCardBackgroundOverride = hideCardBackgroundOverride,
                                searchPositionOverride = searchPositionOverride,
                                enabledContainerIdsOverride = nextContainerOverride,
                                enabledHubWidgetIdsOverride = nextWidgetOverride,
                                sectionOrderOverride = sectionOrderOverride?.distinct(),
                                notificationIncludePackagesOverride = notificationIncludePackagesOverride?.distinct(),
                                notificationExcludePackagesOverride = notificationExcludePackagesOverride?.distinct(),
                                showAppDrawerOverride = showAppDrawerOverride,
                                groupNotificationsOverride = groupNotificationsOverride,
                                maxVisibleCountOverride = clampedMax
                            )
                        } else {
                            item
                        }
                    }
                )
            }
            pruneOrphanedDisabledHubSections(
                current = current.copy(pages = nextPages),
                candidateContainerIds = droppedContainerIds,
                candidateWidgetIds = droppedWidgetIds
            )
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


    private fun findFirstFreeCanvasRect(
        occupied: List<GridRect>,
        subCols: Int,
        subRows: Int,
        colSpan: Int,
        rowSpan: Int,
        step: Int = SmartHubCanvasConfig.SUBGRID_SCALE
    ): GridRect? {
        if (colSpan > subCols || rowSpan > subRows) return null
        val safeStep = step.coerceAtLeast(1)
        var r = 0
        while (r <= subRows - rowSpan) {
            var c = 0
            while (c <= subCols - colSpan) {
                val cand = GridRect(c, r, colSpan, rowSpan)
                if (occupied.none { it.overlaps(cand) }) return cand
                c += safeStep
            }
            r += safeStep
        }
        if (safeStep > 1) {
            for (rf in 0..(subRows - rowSpan)) {
                for (cf in 0..(subCols - colSpan)) {
                    val cand = GridRect(cf, rf, colSpan, rowSpan)
                    if (occupied.none { it.overlaps(cand) }) return cand
                }
            }
        }
        return null
    }


    fun createSmartHubCanvas(
        title: String = "Canvas",
        gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
        gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
        dynamicCanvasHeight: Boolean = true,
        enabled: Boolean = true
    ): SmartHubWidget {
        val cleanTitle = title.trim().ifEmpty { "Canvas" }
        val hw = SmartHubWidget(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            enabled = enabled,
            slots = emptyList(),
            dynamicCanvasHeight = dynamicCanvasHeight,
            gridColumns = gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS),
            gridRows = gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS),
            canvasIcons = emptyList()
        )
        update { current ->
            val nextWidgets = current.smartHubWidgets + hw
            val nextOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
                SmartHubSectionKeys.sanitizeOrder(
                    rawOrder = current.settings.smartHubSectionOrder,
                    containerIds = current.notificationCardContainers.map { it.id },
                    widgetIds = nextWidgets.map { it.id }
                )
            } else {
                current.settings.smartHubSectionOrder
            }
            current.copy(
                smartHubWidgets = nextWidgets,
                settings = current.settings.copy(smartHubSectionOrder = nextOrder)
            )
        }
        return hw
    }

    fun addWidgetSlotToSmartHubContainer(
        containerId: String,
        label: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?
    ): Boolean {
        if (state.smartHubWidgets.none { it.id == containerId }) return false
        val cleanLabel = label.trim().ifEmpty { "Widget" }
        val clampedHeight = heightDp.coerceIn(70, 600)
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id != containerId) {
                        hw
                    } else {
                        val subCols = hw.subColumns
                        val occupied = hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }
                        val desiredColSpan = minOf(subCols, SmartHubCanvasConfig.SUBGRID_SCALE * 2)
                        val desiredRowSpan = ((clampedHeight.toFloat() / SmartHubCanvasConfig.DEFAULT_CELL_HEIGHT_DP) * SmartHubCanvasConfig.SUBGRID_SCALE)
                            .roundToInt()
                            .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, minOf(SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE, SmartHubCanvasConfig.SUBGRID_SCALE * 3))
                        var nextGridRows = hw.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        var placedRect = findFirstFreeCanvasRect(
                            occupied = occupied,
                            subCols = subCols,
                            subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                            colSpan = desiredColSpan,
                            rowSpan = desiredRowSpan
                        )
                        while (placedRect == null && nextGridRows < SmartHubCanvasConfig.MAX_ROWS) {
                            nextGridRows++
                            placedRect = findFirstFreeCanvasRect(
                                occupied = occupied,
                                subCols = subCols,
                                subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                colSpan = desiredColSpan,
                                rowSpan = desiredRowSpan
                            )
                        }
                        if (placedRect == null) {
                            placedRect = findFirstFreeCanvasRect(
                                occupied = occupied,
                                subCols = subCols,
                                subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                colSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN,
                                rowSpan = SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN
                            ) ?: GridRect(0, 0, SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN)
                        }
                        val added = SmartHubWidgetSlot(
                            id = UUID.randomUUID().toString(),
                            label = cleanLabel,
                            appWidgetId = appWidgetId,
                            providerComponent = providerComponent,
                            col = placedRect.col,
                            row = placedRect.row,
                            colSpan = placedRect.colSpan,
                            rowSpan = placedRect.rowSpan
                        )
                        hw.copy(
                            gridRows = nextGridRows,
                            slots = hw.slots + added
                        )
                    }
                }
            )
        }
        return true
    }

    fun addDirectWidgetToSmartHub(
        label: String,
        appWidgetId: Int,
        heightDp: Int,
        providerComponent: String?,
        targetHubCardId: String? = null
    ): SmartHubWidget? {
        if (targetHubCardId != null) {
            val hubExists = state.pages.any { page ->
                page.items.any { it is HomeItem.NotificationCard && it.id == targetHubCardId }
            }
            if (!hubExists) return null
        }
        val cleanLabel = label.trim().ifEmpty { "Widget" }
        val clampedHeight = heightDp.coerceIn(70, 600)
        val gridCols = SmartHubCanvasConfig.DEFAULT_COLUMNS
        val subCols = gridCols * SmartHubCanvasConfig.SUBGRID_SCALE
        val maxSubRows = SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
        val desiredRowSpan = ((clampedHeight.toFloat() / SmartHubCanvasConfig.DEFAULT_CELL_HEIGHT_DP) * SmartHubCanvasConfig.SUBGRID_SCALE)
            .roundToInt()
            .coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, maxSubRows)
        val gridRows = ((desiredRowSpan + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
            .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)

        val slot = SmartHubWidgetSlot(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            appWidgetId = appWidgetId,
            providerComponent = providerComponent,
            col = 0,
            row = 0,
            colSpan = subCols,
            rowSpan = desiredRowSpan
        )
        val hw = SmartHubWidget(
            id = UUID.randomUUID().toString(),
            title = cleanLabel,
            slots = listOf(slot),
            removePadding = true,
            enabled = targetHubCardId == null,
            showHeader = true,
            dynamicCanvasHeight = true,
            gridColumns = gridCols,
            gridRows = gridRows,
            canvasIcons = emptyList()
        )
        var committed = false
        update { current ->
            if (targetHubCardId != null) {
                val targetExists = current.pages.any { page ->
                    page.items.any { it is HomeItem.NotificationCard && it.id == targetHubCardId }
                }
                if (!targetExists) return@update current
            }
            committed = true
            val nextWidgets = current.smartHubWidgets + hw
            val nextGlobalOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
                SmartHubSectionKeys.sanitizeOrder(
                    rawOrder = current.settings.smartHubSectionOrder,
                    containerIds = current.notificationCardContainers.map { it.id },
                    widgetIds = nextWidgets.map { it.id }
                )
            } else {
                current.settings.smartHubSectionOrder
            }
            val nextPages = if (targetHubCardId != null) {
                val baseGlobalEnabledIds = current.smartHubWidgets.filter { it.enabled }.map { it.id }
                current.pages.map { page ->
                    page.copy(
                        items = page.items.map { item ->
                            if (item is HomeItem.NotificationCard && item.id == targetHubCardId) {
                                val baseIds = item.enabledHubWidgetIdsOverride ?: baseGlobalEnabledIds
                                val nextIds = (baseIds + hw.id).distinct()
                                val nextCardOrder = item.sectionOrderOverride?.let { ord ->
                                    (ord + SmartHubSectionKeys.forWidget(hw.id)).distinct()
                                }
                                item.copy(
                                    enabledHubWidgetIdsOverride = nextIds,
                                    sectionOrderOverride = nextCardOrder
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
            } else {
                current.pages
            }
            current.copy(
                pages = nextPages,
                smartHubWidgets = nextWidgets,
                settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
            )
        }
        return if (committed) hw else null
    }

    fun addIconsToSmartHubCanvas(
        containerId: String,
        appKeys: Collection<String>,
        shortcutIds: Collection<String>,
        contactLookupKeys: Collection<String>,
        folderIds: Collection<String>
    ): Int {
        val tokens = buildList {
            appKeys.forEach { if (it.isNotBlank()) add("app:$it") }
            shortcutIds.forEach { if (it.isNotBlank()) add("shortcut:$it") }
            contactLookupKeys.forEach { if (it.isNotBlank()) add("contact:$it") }
            folderIds.forEach { if (it.isNotBlank()) add("folder:$it") }
        }.distinct()
        if (tokens.isEmpty()) return 0
        var addedCount = 0
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id != containerId) {
                        hw
                    } else {
                        val existingTokens = hw.canvasIcons.mapTo(HashSet()) { it.token }
                        val occupied = (hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }).toMutableList()
                        val subCols = hw.subColumns
                        var nextGridRows = hw.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        val iconSpan = SmartHubCanvasConfig.SUBGRID_SCALE
                        val addedIcons = mutableListOf<SmartHubCanvasIconItem>()
                        tokens.forEach { tok ->
                            if (tok in existingTokens) return@forEach
                            var rect = findFirstFreeCanvasRect(
                                occupied = occupied,
                                subCols = subCols,
                                subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                colSpan = iconSpan,
                                rowSpan = iconSpan
                            )
                            while (rect == null && nextGridRows < SmartHubCanvasConfig.MAX_ROWS) {
                                nextGridRows++
                                rect = findFirstFreeCanvasRect(
                                    occupied = occupied,
                                    subCols = subCols,
                                    subRows = nextGridRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                    colSpan = iconSpan,
                                    rowSpan = iconSpan
                                )
                            }
                            if (rect != null) {
                                occupied.add(rect)
                                existingTokens.add(tok)
                                addedIcons.add(
                                    SmartHubCanvasIconItem(
                                        id = UUID.randomUUID().toString(),
                                        token = tok,
                                        col = rect.col,
                                        row = rect.row,
                                        colSpan = rect.colSpan,
                                        rowSpan = rect.rowSpan
                                    )
                                )
                                addedCount++
                            }
                        }
                        if (addedIcons.isEmpty()) hw else hw.copy(
                            gridRows = nextGridRows,
                            canvasIcons = hw.canvasIcons + addedIcons
                        )
                    }
                }
            )
        }
        return addedCount
    }

    fun setSmartHubCanvasDynamicHeight(containerId: String, dynamicHeight: Boolean) {
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id != containerId) {
                        hw
                    } else {
                        val minOccupiedRows = ((hw.occupiedSubRows + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                            .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        hw.copy(
                            dynamicCanvasHeight = dynamicHeight,
                            gridRows = if (dynamicHeight) minOccupiedRows else maxOf(hw.gridRows, minOccupiedRows)
                        )
                    }
                }
            )
        }
    }

    fun moveOrResizeSmartHubCanvasWidget(
        containerId: String,
        slotId: String,
        newRect: GridRect
    ): Boolean {
        val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
        val target = hw.slots.firstOrNull { it.id == slotId } ?: return false
        val maxAllowedSubRows = if (hw.dynamicCanvasHeight) {
            SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
        } else {
            hw.subRows
        }
        if (newRect.colSpan < SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN ||
            newRect.rowSpan < SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN ||
            !newRect.isWithinGrid(hw.subColumns, maxAllowedSubRows)
        ) {
            return false
        }
        val otherRects = hw.slots.filter { it.id != slotId }.map { it.gridRect() } +
            hw.canvasIcons.map { it.gridRect() }
        if (otherRects.any { it.overlaps(newRect) }) return false
        if (target.gridRect() == newRect) return true

        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { cur ->
                    if (cur.id != containerId) cur
                    else {
                        val nextSlots = cur.slots.map { s ->
                            if (s.id == slotId) {
                                s.copy(
                                    col = newRect.col,
                                    row = newRect.row,
                                    colSpan = newRect.colSpan,
                                    rowSpan = newRect.rowSpan
                                )
                            } else s
                        }
                        val nextMaxSubRow = (nextSlots.map { it.row + it.rowSpan } +
                            cur.canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val syncedRows = if (cur.dynamicCanvasHeight) {
                            ((nextMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        } else {
                            cur.gridRows
                        }
                        cur.copy(slots = nextSlots, gridRows = syncedRows)
                    }
                }
            )
        }
        return true
    }

    fun moveSmartHubCanvasIcon(
        containerId: String,
        iconId: String,
        targetCol: Int,
        targetRow: Int
    ): Boolean {
        val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
        val target = hw.canvasIcons.firstOrNull { it.id == iconId } ?: return false
        val maxAllowedSubRows = if (hw.dynamicCanvasHeight) {
            SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
        } else {
            hw.subRows
        }
        val clampedCol = targetCol.coerceIn(0, (hw.subColumns - target.colSpan).coerceAtLeast(0))
        val clampedRow = targetRow.coerceIn(0, (maxAllowedSubRows - target.rowSpan).coerceAtLeast(0))
        val newRect = GridRect(clampedCol, clampedRow, target.colSpan, target.rowSpan)
        if (target.gridRect() == newRect) return true

        if (hw.slots.any { it.gridRect().overlaps(newRect) }) return false

        val overlappingIcons = hw.canvasIcons.filter { it.id != iconId && it.gridRect().overlaps(newRect) }
        if (overlappingIcons.size > 1) return false

        if (overlappingIcons.size == 1) {
            val swapWith = overlappingIcons.first()
            val nextTargetRect = GridRect(swapWith.col, swapWith.row, target.colSpan, target.rowSpan)
            val swapRect = GridRect(target.col, target.row, swapWith.colSpan, swapWith.rowSpan)
            if (
                !nextTargetRect.isWithinGrid(hw.subColumns, maxAllowedSubRows) ||
                !swapRect.isWithinGrid(hw.subColumns, maxAllowedSubRows) ||
                nextTargetRect.overlaps(swapRect)
            ) {
                return false
            }
            val otherRects = hw.slots.map { it.gridRect() } +
                hw.canvasIcons.filter { it.id != iconId && it.id != swapWith.id }.map { it.gridRect() }
            if (otherRects.any { it.overlaps(nextTargetRect) || it.overlaps(swapRect) }) return false

            update { current ->
                current.copy(
                    smartHubWidgets = current.smartHubWidgets.map { cur ->
                        if (cur.id != containerId) cur
                        else {
                            val nextIcons = cur.canvasIcons.map { ic ->
                                when (ic.id) {
                                    iconId -> ic.copy(col = nextTargetRect.col, row = nextTargetRect.row)
                                    swapWith.id -> ic.copy(col = swapRect.col, row = swapRect.row)
                                    else -> ic
                                }
                            }
                            val nextMaxSubRow = (cur.slots.map { it.row + it.rowSpan } +
                                nextIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                            val syncedRows = if (cur.dynamicCanvasHeight) {
                                ((nextMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                    .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                            } else {
                                cur.gridRows
                            }
                            cur.copy(canvasIcons = nextIcons, gridRows = syncedRows)
                        }
                    }
                )
            }
            return true
        }

        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { cur ->
                    if (cur.id != containerId) cur
                    else {
                        val nextIcons = cur.canvasIcons.map { ic ->
                            if (ic.id == iconId) ic.copy(col = newRect.col, row = newRect.row) else ic
                        }
                        val nextMaxSubRow = (cur.slots.map { it.row + it.rowSpan } +
                            nextIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val syncedRows = if (cur.dynamicCanvasHeight) {
                            ((nextMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        } else {
                            cur.gridRows
                        }
                        cur.copy(canvasIcons = nextIcons, gridRows = syncedRows)
                    }
                }
            )
        }
        return true
    }

    fun deleteSmartHubCanvasIcon(containerId: String, iconId: String) {
        update { current ->
            val removedShortcutIds = current.smartHubWidgets
                .firstOrNull { it.id == containerId }
                ?.canvasIcons
                ?.firstOrNull { it.id == iconId }
                ?.token
                ?.takeIf { it.startsWith("shortcut:") }
                ?.removePrefix("shortcut:")
                ?.let(::listOf)
                .orEmpty()
            val updated = current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == containerId) {
                        val nextIcons = hw.canvasIcons.filterNot { it.id == iconId }
                        val nextMaxSubRow = (hw.slots.map { it.row + it.rowSpan } +
                            nextIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val syncedRows = if (hw.dynamicCanvasHeight) {
                            ((nextMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        } else {
                            hw.gridRows
                        }
                        hw.copy(canvasIcons = nextIcons, gridRows = syncedRows)
                    } else {
                        hw
                    }
                }
            )
            pruneOrphanShortcutStats(updated, removedShortcutIds)
        }
    }

    fun updateSmartHubCanvasGridSize(
        containerId: String,
        gridColumns: Int? = null,
        gridRows: Int? = null
    ): Boolean {
        val hw = state.smartHubWidgets.firstOrNull { it.id == containerId } ?: return false
        val nextCols = (gridColumns ?: hw.gridColumns).coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
        val nextRows = (gridRows ?: hw.gridRows).coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
        if (nextCols == hw.gridColumns && nextRows == hw.gridRows) {
            return true
        }
        val nextSubCols = nextCols * SmartHubCanvasConfig.SUBGRID_SCALE
        val nextSubRows = nextRows * SmartHubCanvasConfig.SUBGRID_SCALE
        val allRects = hw.slots.map { it.gridRect() } + hw.canvasIcons.map { it.gridRect() }
        if (allRects.any { !it.isWithinGrid(nextSubCols, nextSubRows) }) {
            return false
        }
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { cur ->
                    if (cur.id == containerId) {
                        cur.copy(
                            gridColumns = nextCols,
                            gridRows = nextRows
                        )
                    } else {
                        cur
                    }
                }
            )
        }
        return true
    }

    fun updateBoundSmartHubWidgetSlotId(
        hubWidgetId: String,
        slotId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean {
        val existingSlot = state.smartHubWidgets
            .firstOrNull { it.id == hubWidgetId }
            ?.slots
            ?.firstOrNull { it.id == slotId }
            ?: return false
        val oldId = existingSlot.appWidgetId
        if (oldId != newAppWidgetId) {
            safeDeleteWidgetId(oldId)
        }
        var updated = false
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == hubWidgetId) {
                        hw.copy(
                            slots = hw.slots.map { slot ->
                                if (slot.id == slotId) {
                                    updated = true
                                    slot.copy(
                                        appWidgetId = newAppWidgetId,
                                        providerComponent = providerComponent ?: slot.providerComponent
                                    )
                                } else {
                                    slot
                                }
                            }
                        )
                    } else {
                        hw
                    }
                }
            )
        }
        return updated
    }

    fun updateSmartHubWidget(widget: SmartHubWidget) {
        val safeCols = widget.gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS)
        val safeRows = widget.gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
        val sanitizedSlots = widget.slots.map { slot ->
            slot.copy(label = slot.label.trim().ifEmpty { "Widget" })
        }
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == widget.id) {
                        val subCols = safeCols * SmartHubCanvasConfig.SUBGRID_SCALE
                        val maxItemSubRow = (sanitizedSlots.map { it.row + it.rowSpan } +
                            widget.canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val minNeededRows = ((maxItemSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                            .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        var fittedRows = if (widget.dynamicCanvasHeight) {
                            minNeededRows
                        } else {
                            maxOf(safeRows, minNeededRows)
                        }
                        val placedRects = mutableListOf<GridRect>()

                        fun placeNonOverlapping(desiredCol: Int, desiredRow: Int, cs: Int, rs: Int): GridRect {
                            val maxSubRows = SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE
                            val safeRs = rs.coerceAtMost(maxSubRows)
                            val effSubRowsNow = (fittedRows * SmartHubCanvasConfig.SUBGRID_SCALE).coerceAtLeast(safeRs)
                            val c = desiredCol.coerceIn(0, (subCols - cs).coerceAtLeast(0))
                            val r = desiredRow.coerceIn(0, (effSubRowsNow - safeRs).coerceAtLeast(0))
                            val direct = GridRect(c, r, cs, safeRs)
                            if (placedRects.none { it.overlaps(direct) }) {
                                placedRects.add(direct)
                                return direct
                            }
                            var free = findFirstFreeCanvasRect(placedRects, subCols, effSubRowsNow, cs, safeRs)
                            while (free == null && fittedRows < SmartHubCanvasConfig.MAX_ROWS) {
                                fittedRows++
                                free = findFirstFreeCanvasRect(
                                    placedRects,
                                    subCols,
                                    fittedRows * SmartHubCanvasConfig.SUBGRID_SCALE,
                                    cs,
                                    safeRs
                                )
                            }
                            val resolved = free ?: direct
                            placedRects.add(resolved)
                            return resolved
                        }

                        val clampedSlots = sanitizedSlots.map { s ->
                            val cs = s.colSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, subCols)
                            val rs = s.rowSpan.coerceIn(SmartHubCanvasConfig.MIN_WIDGET_SUB_SPAN, SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE)
                            val rect = placeNonOverlapping(s.col, s.row, cs, rs)
                            s.copy(
                                col = rect.col,
                                row = rect.row,
                                colSpan = rect.colSpan,
                                rowSpan = rect.rowSpan
                            )
                        }
                        val clampedIcons = widget.canvasIcons.map { ic ->
                            val cs = ic.colSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, subCols)
                            val rs = ic.rowSpan.coerceIn(SmartHubCanvasConfig.SUBGRID_SCALE, SmartHubCanvasConfig.MAX_ROWS * SmartHubCanvasConfig.SUBGRID_SCALE)
                            val rect = placeNonOverlapping(ic.col, ic.row, cs, rs)
                            ic.copy(
                                col = rect.col,
                                row = rect.row,
                                colSpan = rect.colSpan,
                                rowSpan = rect.rowSpan
                            )
                        }
                        val finalMaxSubRow = (clampedSlots.map { it.row + it.rowSpan } +
                            clampedIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val finalRows = if (widget.dynamicCanvasHeight) {
                            ((finalMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        } else {
                            fittedRows
                        }
                        widget.copy(
                            title = widget.title.trim().ifEmpty { hw.title },
                            slots = clampedSlots,
                            gridColumns = safeCols,
                            gridRows = finalRows,
                            canvasIcons = clampedIcons
                        )
                    } else {
                        hw
                    }
                }
            )
        }
    }

    fun toggleSmartHubWidgetEnabled(hubWidgetId: String, enabled: Boolean) {
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == hubWidgetId) hw.copy(enabled = enabled) else hw
                }
            )
        }
    }

    fun toggleSmartHubWidgetSlotPadding(hubWidgetId: String, slotId: String) {
        update { current ->
            val defaultZero = current.settings.widgetPaddingDp == 0
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == hubWidgetId) {
                        hw.copy(
                            slots = hw.slots.map { slot ->
                                if (slot.id == slotId) {
                                    val currentlyRemoved = slot.removePadding ?: hw.removePadding ?: defaultZero
                                    val nextRemove = !currentlyRemoved
                                    slot.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
                                } else {
                                    slot
                                }
                            }
                        )
                    } else {
                        hw
                    }
                }
            )
        }
    }

    fun deleteSmartHubWidgetSlot(hubWidgetId: String, slotId: String) {
        val container = state.smartHubWidgets.firstOrNull { it.id == hubWidgetId } ?: return
        val targetSlot = container.slots.firstOrNull { it.id == slotId } ?: return

        safeDeleteWidgetId(targetSlot.appWidgetId)
        update { current ->
            current.copy(
                smartHubWidgets = current.smartHubWidgets.map { hw ->
                    if (hw.id == hubWidgetId) {
                        val nextSlots = hw.slots.filterNot { it.id == slotId }
                        val nextMaxSubRow = (nextSlots.map { it.row + it.rowSpan } +
                            hw.canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
                        val syncedRows = if (hw.dynamicCanvasHeight) {
                            ((nextMaxSubRow + SmartHubCanvasConfig.SUBGRID_SCALE - 1) / SmartHubCanvasConfig.SUBGRID_SCALE)
                                .coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS)
                        } else {
                            hw.gridRows
                        }
                        hw.copy(slots = nextSlots, gridRows = syncedRows)
                    } else {
                        hw
                    }
                }
            )
        }
    }

    fun deleteSmartHubWidget(hubWidgetId: String) {
        val target = state.smartHubWidgets.firstOrNull { it.id == hubWidgetId } ?: return
        target.slots.forEach { slot -> safeDeleteWidgetId(slot.appWidgetId) }
        update { current ->
            val nextWidgets = current.smartHubWidgets.filterNot { it.id == hubWidgetId }
            val token = SmartHubSectionKeys.forWidget(hubWidgetId)
            val nextOrder = current.settings.smartHubSectionOrder.filterNot { it == token }
            val nextPages = current.pages.map { page ->
                val needsCleanup = page.items.any {
                    it is HomeItem.NotificationCard && (
                        it.enabledHubWidgetIdsOverride?.contains(hubWidgetId) == true ||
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
                                    enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride?.filterNot { it == hubWidgetId },
                                    sectionOrderOverride = item.sectionOrderOverride?.filterNot { it == token }
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
            }
            val removedShortcutIds = current.smartHubWidgets
                .firstOrNull { it.id == hubWidgetId }
                ?.canvasIcons
                ?.mapNotNull { ic -> ic.token.takeIf { it.startsWith("shortcut:") }?.removePrefix("shortcut:") }
                .orEmpty()
            val updated = current.copy(
                pages = nextPages,
                smartHubWidgets = nextWidgets,
                settings = current.settings.copy(smartHubSectionOrder = nextOrder)
            )
            pruneOrphanShortcutStats(updated, removedShortcutIds)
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
        update { current ->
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
        update { it.copy(settings = it.settings.copy(surfaceOpacityPercent = clamped)) }
    }

    fun setGlassBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        )
        update { it.copy(settings = it.settings.copy(glassBlurRadiusDp = clamped)) }
    }

    fun setWidgetBlurEnabled(enabled: Boolean) {
        update { it.copy(settings = it.settings.copy(widgetBlurEnabled = enabled)) }
    }

    fun setWidgetBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        )
        update { it.copy(settings = it.settings.copy(widgetBlurRadiusDp = clamped)) }
    }

    fun setWidgetBlurVibrancyPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        )
        update { it.copy(settings = it.settings.copy(widgetBlurVibrancyPercent = clamped)) }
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
        update { current ->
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
        update { current ->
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
        update { current ->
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

    fun setDoubleTapHomeAction(action: HomeGestureAction, target: String = "") {
        setHomeGesture(HomeGestureSlot.DOUBLE_TAP, action, target)
    }

    fun setSwipeUpHomeAction(action: HomeGestureAction, target: String = "") {
        setHomeGesture(HomeGestureSlot.SWIPE_UP, action, target)
    }

    fun setSwipeDownHomeAction(action: HomeGestureAction, target: String = "") {
        setHomeGesture(HomeGestureSlot.SWIPE_DOWN, action, target)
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
        heightDp: Int,
        colSpanFullCells: Int,
        rowSpanFullCells: Int,
        pageIndex: Int,
        providerComponent: String?
    ) = addWidgetToHomeImpl(appWidgetId, heightDp, colSpanFullCells, rowSpanFullCells, pageIndex, providerComponent)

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

}
