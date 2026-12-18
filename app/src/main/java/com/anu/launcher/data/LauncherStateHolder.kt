package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.WeatherProviderOption
import java.util.UUID
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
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
    private val onDeleteWidgetId: (Int) -> Unit,
    loadAsync: Boolean = false,
    onInitialStateLoaded: ((LauncherState) -> Unit)? = null
) {
    private data class PendingPreLoadUpdate(
        val pruneEmptyPages: Boolean,
        val debounceSaveMs: Long,
        val transform: (LauncherState) -> LauncherState
    )

    private val preLoadUpdatesLock = Any()
    private val pendingPreLoadUpdates = ArrayList<PendingPreLoadUpdate>()
    private var initialLoadJob: Job? = null
    private val initialLoadReady = CompletableDeferred<Unit>()
    private val reloadInFlight = AtomicBoolean(false)

    var isStateLoaded by mutableStateOf(!loadAsync)
        private set

    var state by mutableStateOf(if (loadAsync) LauncherState() else storage.load())
        private set

    val themeSlice: LauncherThemeSlice by derivedStateOf { state.toThemeSlice() }
    val notificationConfigSlice: NotificationConfigSlice by derivedStateOf { state.toNotificationConfigSlice() }
    val weatherEffectsSlice: WeatherEffectsSlice by derivedStateOf { state.toWeatherEffectsSlice() }
    val calendarEffectsSlice: CalendarEffectsSlice by derivedStateOf { state.toCalendarEffectsSlice() }
    val iconStyleSlice: IconStyleSlice by derivedStateOf { state.toIconStyleSlice() }
    val systemBarSlice: SystemBarSlice by derivedStateOf { state.toSystemBarSlice() }
    val pinnedShortcutsSlice: Map<String, PinnedShortcut> by derivedStateOf { state.pinnedShortcuts }
    val cachedContactsSlice: Map<String, CachedContact> by derivedStateOf { state.cachedContacts }

    @Volatile
    private var lastKnownDiskTimestamp: Long = if (loadAsync) 0L else storage.lastModifiedMillis()

    private val diskWriter = CoalescingDiskWriter<LauncherState>(
        onWrite = { snapshot ->
            lastKnownDiskTimestamp = storage.save(snapshot)
        },
        onError = { err ->
            LauncherLogger.e("LauncherStateHolder", "Async state save failed", err)
        }
    )

    private val telemetryWriter = CoalescingDiskWriter<LauncherState>(
        onWrite = { snapshot ->
            storage.saveTelemetry(snapshot)
        },
        onError = { err ->
            LauncherLogger.e("LauncherStateHolder", "Async telemetry save failed", err)
        }
    )

    init {
        if (loadAsync) {
            initialLoadJob = AtomicJsonFileStore.ioScope.launch {
                val (loaded, diskMod) = storage.loadWithTimestamp()
                withContext(Dispatchers.Main.immediate) {
                    if (!isActive) return@withContext
                    val queued = synchronized(preLoadUpdatesLock) {
                        if (isStateLoaded) return@withContext
                        state = loaded
                        lastKnownDiskTimestamp = diskMod
                        isStateLoaded = true
                        if (pendingPreLoadUpdates.isEmpty()) {
                            emptyList()
                        } else {
                            pendingPreLoadUpdates.toList().also { pendingPreLoadUpdates.clear() }
                        }
                    }
                    initialLoadReady.complete(Unit)
                    onInitialStateLoaded?.invoke(loaded)
                    queued.forEach { op ->
                        update(
                            pruneEmptyPages = op.pruneEmptyPages,
                            debounceSaveMs = op.debounceSaveMs,
                            transform = op.transform
                        )
                    }
                }
            }
        } else {
            initialLoadReady.complete(Unit)
            onInitialStateLoaded?.invoke(state)
        }
    }

    suspend fun awaitLoadedSnapshot(): LauncherState {
        if (!isStateLoaded) {
            initialLoadReady.await()
        }
        return withContext(Dispatchers.Main.immediate) { state }
    }

    private fun enqueueSave(
        nextState: LauncherState,
        debounceMs: Long = 0L,
        saveLayout: Boolean = true,
        saveTelemetry: Boolean = true
    ) {
        if (saveLayout) {
            diskWriter.enqueue(nextState, debounceMs = debounceMs)
        }
        if (saveTelemetry) {
            telemetryWriter.enqueue(nextState, debounceMs = debounceMs)
        }
    }

    fun flushPendingSave(awaitCompletion: Boolean = false) {
        if (!isStateLoaded) return
        diskWriter.flush(awaitCompletion = awaitCompletion)
        telemetryWriter.flush(awaitCompletion = awaitCompletion)
    }

    fun shutdown() {
        initialLoadJob?.cancel()
        initialLoadJob = null
        initialLoadReady.cancel()
        synchronized(preLoadUpdatesLock) {
            pendingPreLoadUpdates.clear()
        }
        if (isStateLoaded) {
            diskWriter.flush(awaitCompletion = false)
            telemetryWriter.flush(awaitCompletion = false)
        }
    }

    fun updateSettings(
        pruneEmptyPages: Boolean = false,
        debounceSaveMs: Long = 0L,
        transform: LauncherSettings.() -> LauncherSettings
    ) {
        update(pruneEmptyPages = pruneEmptyPages, debounceSaveMs = debounceSaveMs) { current ->
            val nextSettings = current.settings.transform()
            if (nextSettings == current.settings) current else current.copy(settings = nextSettings)
        }
    }

    internal fun update(
        pruneEmptyPages: Boolean = false,
        debounceSaveMs: Long = 0L,
        transform: (LauncherState) -> LauncherState
    ) {
        if (!isStateLoaded) {
            synchronized(preLoadUpdatesLock) {
                if (!isStateLoaded) {
                    pendingPreLoadUpdates.add(
                        PendingPreLoadUpdate(
                            pruneEmptyPages = pruneEmptyPages,
                            debounceSaveMs = debounceSaveMs,
                            transform = transform
                        )
                    )
                    return
                }
            }
        }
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
                (
                    transformed.recentSearchItems === previousState.recentSearchItems ||
                        previousState.recentSearchItems.all { prev ->
                            (prev !is RecentSearchItem.Shortcut && prev !is RecentSearchItem.Contact) ||
                                transformed.recentSearchItems.any { it.id == prev.id }
                        }
                    ) &&
                (
                    transformed.appUsageStats === previousState.appUsageStats ||
                        (
                            transformed.appUsageStats.size >= previousState.appUsageStats.size &&
                                previousState.appUsageStats.keys.all { key ->
                                    (!MostUsedKeys.isShortcutKey(key) && !MostUsedKeys.isContactKey(key)) ||
                                        key in transformed.appUsageStats
                                }
                            )
                    ) &&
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
        val telemetryChanged =
            next.appUsageStats != previousState.appUsageStats ||
                next.recentSearchItems != previousState.recentSearchItems
        val layoutChanged = !telemetryChanged ||
            next.copy(
                appUsageStats = previousState.appUsageStats,
                recentSearchItems = previousState.recentSearchItems
            ) != previousState
        state = next
        enqueueSave(
            nextState = next,
            debounceMs = debounceSaveMs,
            saveLayout = layoutChanged,
            saveTelemetry = telemetryChanged
        )
    }

    fun pruneEmptyPagesIfEnabled() {
        if (!state.settings.autoRemoveEmptyPages) return
        if (state.pages.size <= 1 || state.pages.none { it.items.isEmpty() }) return
        update(pruneEmptyPages = true) { it }
    }

    suspend fun reloadFromStorageSuspending() {
        if (!isStateLoaded || diskWriter.hasPendingWork()) return
        val reloadedPair = withContext(Dispatchers.IO) {
            val diskMod = storage.lastModifiedMillis()
            if (diskMod <= 0L || diskMod == lastKnownDiskTimestamp) return@withContext null
            LauncherLogger.d("LauncherStateHolder", "Reloading state from disk (diskMod=$diskMod)")
            storage.loadWithTimestamp()
        } ?: return
        withContext(Dispatchers.Main.immediate) {
            if (!isStateLoaded || diskWriter.hasPendingWork()) return@withContext
            val (reloaded, loadedMod) = reloadedPair
            if (loadedMod <= 0L || loadedMod == lastKnownDiskTimestamp) return@withContext
            state = if (telemetryWriter.hasPendingWork()) {
                val current = state
                reloaded.copy(
                    appUsageStats = current.appUsageStats,
                    recentSearchItems = current.recentSearchItems
                )
            } else {
                reloaded
            }
            lastKnownDiskTimestamp = loadedMod
        }
    }

    fun reloadFromStorage() {
        // Offload stat + disk reload off the UI thread when external writes occur
        if (!isStateLoaded || diskWriter.hasPendingWork()) return
        if (!reloadInFlight.compareAndSet(false, true)) return
        AtomicJsonFileStore.ioScope.launch {
            try {
                reloadFromStorageSuspending()
            } finally {
                reloadInFlight.set(false)
            }
        }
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
        initialLoadJob?.cancel()
        initialLoadJob = null
        synchronized(preLoadUpdatesLock) {
            pendingPreLoadUpdates.clear()
            isStateLoaded = true
        }
        initialLoadReady.complete(Unit)
        prepared.widgetIdsToDelete.forEach { safeDeleteWidgetId(it) }
        state = prepared.cleanedState
        LauncherLogger.mirrorDebugToLogcat = prepared.cleanedState.settings.enableDebugLogging
        enqueueSave(prepared.cleanedState)
        return prepared.summary
    }

    // -----------------------------------------------------------------------
    // Settings & Configurable Grid Size
    // -----------------------------------------------------------------------

    fun setAutoRemoveEmptyPages(enabled: Boolean) {
        updateSettings(pruneEmptyPages = enabled) { copy(autoRemoveEmptyPages = enabled) }
    }

    fun setHomeHorizontalMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(homeHorizontalMarginDp = clamped) }
    }

    fun setHomeVerticalMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(homeVerticalMarginDp = clamped) }
    }

    fun setIconTilePaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(iconTilePaddingDp = clamped) }
    }

    fun setWidgetPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) {
            copy(
                widgetPaddingDp = clamped
            )
        }
    }

    fun resetLayoutSpacing() {
        updateSettings {
            copy(
                homeHorizontalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
                homeVerticalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
                iconTilePaddingDp = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
                widgetPaddingDp = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
            )
        }
    }

    fun setFolderColumns(columns: Int) {
        val sanitized = FolderGridConfig.sanitizeColumns(columns)
        updateSettings { copy(folderColumns = sanitized) }
    }

    fun setFolderRows(rows: Int) {
        val sanitized = FolderGridConfig.sanitizeRows(rows)
        updateSettings { copy(folderRows = sanitized) }
    }

    fun setSmartHubAppDrawerHeightDp(heightDp: Int) {
        val clamped = heightDp.coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        )
        updateSettings { copy(smartHubAppDrawerHeightDp = clamped) }
    }

    fun setNotificationIncludePackages(packages: List<String>) = setNotificationIncludePackagesImpl(packages)

    fun setNotificationExcludePackages(packages: List<String>) = setNotificationExcludePackagesImpl(packages)

    fun setNotificationSnoozeMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            NotificationWidgetConfig.MIN_SNOOZE_MINUTES,
            NotificationWidgetConfig.MAX_SNOOZE_MINUTES
        )
        updateSettings { copy(notificationSnoozeMinutes = clamped) }
    }

    fun setNotificationCloseButtonMode(show: Boolean, onLeft: Boolean) {
        updateSettings {
            copy(
                showNotificationCloseButton = show,
                notificationCloseButtonOnLeft = onLeft
            )
        }
    }

    fun setNotificationControlButtonScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationControlButtonScalePercent = clamped) }
    }

    fun setNotificationActionButtonScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationActionButtonScalePercent = clamped) }
    }

    fun setNotificationCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationCornerRadiusDp = clamped) }
    }

    fun setNotificationTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationTextScalePercent = clamped) }
    }

    fun setNotificationHeaderTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationHeaderTextScalePercent = clamped) }
    }

    fun setNotificationTitleTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationTitleTextScalePercent = clamped) }
    }

    fun setNotificationBodyTextScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationBodyTextScalePercent = clamped) }
    }

    fun resetNotificationElementTextSizes() = resetNotificationElementTextSizesImpl()

    fun setNotificationImageScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationImageScalePercent = clamped) }
    }

    fun setNotificationAppIconScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationAppIconScalePercent = clamped) }
    }

    fun setNotificationThumbScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationThumbScalePercent = clamped) }
    }

    fun setNotificationBigPictureScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationBigPictureScalePercent = clamped) }
    }

    fun setNotificationChatPhotoScalePercent(percent: Int) {
        val clamped = percent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationChatPhotoScalePercent = clamped) }
    }

    fun resetNotificationElementImageSizes() = resetNotificationElementImageSizesImpl()

    fun setNotificationItemSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
            NotificationWidgetConfig.MAX_ITEM_SPACING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationItemSpacingDp = clamped) }
    }

    fun setSmartHubContainerSpacingDp(spacingDp: Int) {
        val clamped = spacingDp.coerceIn(
            NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
            NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(smartHubContainerSpacingDp = clamped) }
    }

    fun setNotificationCardPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationCardPaddingDp = clamped) }
    }

    fun setShowNotificationCardHeader(show: Boolean) {
        updateSettings {
            copy(
                showNotificationCardHeader = show,
                autoCollapseEmptyNotifications = if (!show) false else autoCollapseEmptyNotifications
            )
        }
    }

    fun setNotificationMaxVisibleCount(count: Int) {
        val clamped = count.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        )
        updateSettings { copy(notificationMaxVisibleCount = clamped) }
    }

    fun setAutoCollapseEmptyNotifications(enabled: Boolean) {
        updateSettings {
            copy(
                autoCollapseEmptyNotifications = enabled,
                showNotificationCardHeader = if (enabled) true else showNotificationCardHeader
            )
        }
    }

    fun setNotificationHistoryLimit(limit: Int) {
        val clamped = limit.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        )
        updateSettings { copy(notificationHistoryLimit = clamped) }
    }

    fun addOrUpdateNotificationRule(rule: NotificationRule) = addOrUpdateNotificationRuleImpl(rule)

    fun toggleNotificationRuleEnabled(ruleId: String, enabled: Boolean) = toggleNotificationRuleEnabledImpl(ruleId, enabled)

    fun deleteNotificationRule(ruleId: String) = deleteNotificationRuleImpl(ruleId)

    fun moveFloatingSearchButtonOrder(button: FloatingSearchExtraButton, delta: Int) = moveFloatingSearchButtonOrderImpl(button, delta)

    fun updateNotificationCard(
        itemId: String,
        transform: (HomeItem.NotificationCard) -> HomeItem.NotificationCard
    ) = updateNotificationCardImpl(itemId, transform)

    internal fun pruneOrphanedDisabledHubSections(
        current: LauncherState,
        candidateContainerIds: Set<String>,
        candidateWidgetIds: Set<String>
    ): LauncherState = pruneOrphanedDisabledHubSectionsImpl(current, candidateContainerIds, candidateWidgetIds)

    fun updateWeatherCalendarWidgetOverrides(
        itemId: String,
        showWeatherOverride: Boolean?,
        showCalendarOverride: Boolean?
    ) = updateWeatherCalendarWidgetOverridesImpl(itemId, showWeatherOverride, showCalendarOverride)

    fun updateNotificationsWidgetOverrides(
        itemId: String,
        showCardHeaderOverride: Boolean?,
        hideCardBackgroundOverride: Boolean?,
        notificationIncludePackagesOverride: List<String>? = null,
        notificationExcludePackagesOverride: List<String>? = null,
        groupNotificationsOverride: Boolean? = null,
        maxVisibleCountOverride: Int? = null
    ) = updateNotificationsWidgetOverridesImpl(itemId, showCardHeaderOverride, hideCardBackgroundOverride, notificationIncludePackagesOverride, notificationExcludePackagesOverride, groupNotificationsOverride, maxVisibleCountOverride)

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
    ) = updateAppDrawerWidgetOverridesImpl(itemId, layoutStyleOverride, columnsOverride, searchBarPositionOverride, showBottomBarOverride, showSectionsOverride, hiddenSectionsOverride, hideHomeAppsOverride, azRailPositionOverride)

    fun addOrUpdateNotificationCardContainer(container: NotificationCardItemContainer) = addOrUpdateNotificationCardContainerImpl(container)

    fun toggleNotificationCardContainerEnabled(containerId: String, enabled: Boolean) = toggleNotificationCardContainerEnabledImpl(containerId, enabled)

    fun deleteNotificationCardContainer(containerId: String) = deleteNotificationCardContainerImpl(containerId)

    fun moveSmartHubSection(token: String, delta: Int) = moveSmartHubSectionImpl(token, delta)

    fun resetSmartHubSectionOrder() = resetSmartHubSectionOrderImpl()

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

    fun setDrawerSectionOrder(order: List<DrawerSectionOption>) {
        val sanitized = DrawerSectionOption.sanitizeOrder(order)
        updateSettings { copy(drawerSectionOrder = sanitized) }
    }

    fun toggleDrawerSectionVisibility(section: DrawerSectionOption) = toggleDrawerSectionVisibilityImpl(section)

    fun resetDrawerSectionOrder() = resetDrawerSectionOrderImpl()

    fun setMostUsedDrawerLimit(limit: Int) {
        val sanitized = MostUsedConfig.sanitizeDrawerLimit(limit)
        updateSettings { copy(mostUsedDrawerLimit = sanitized) }
    }

    fun setMostUsedFolderLimit(limit: Int) {
        val clamped = limit.coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT)
        updateSettings { copy(mostUsedFolderLimit = clamped) }
    }

    fun setRecentSearchLimit(limit: Int) {
        val clamped = limit.coerceIn(
            RecentSearchConfig.MIN_LIMIT,
            RecentSearchConfig.MAX_LIMIT
        )
        updateSettings { copy(recentSearchLimit = clamped) }
    }

    fun setCompactChipCornerRadiusDp(radiusDp: Int) {
        val clamped = CompactChipConfig.sanitizeCornerRadiusDp(radiusDp)
        updateSettings { copy(compactChipCornerRadiusDp = clamped) }
    }

    fun recordRecentSearchItem(item: RecentSearchItem) = recordRecentSearchItemImpl(item)

    fun removeRecentSearchItem(itemId: String) = removeRecentSearchItemImpl(itemId)

    fun clearRecentSearchItems() = clearRecentSearchItemsImpl()

    fun setIconSizePercent(percent: Int) {
        val clamped = percent.coerceIn(
            IconAppearanceConfig.MIN_SIZE_PERCENT,
            IconAppearanceConfig.MAX_SIZE_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(iconSizePercent = clamped) }
    }

    fun setIconLabelSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(
            IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            IconAppearanceConfig.MAX_LABEL_SIZE_SP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(iconLabelSizeSp = clamped) }
    }

    fun setIconBadgeSizePercent(percent: Int) {
        val clamped = IconBadgeConfig.sanitizeSizePercent(percent)
        updateSettings { copy(iconBadgeSizePercent = clamped) }
    }

    fun moveIconBadgeOrder(badge: IconBadgeType, delta: Int) = moveIconBadgeOrderImpl(badge, delta)

    fun setBadgeCorner(badge: IconBadgeType, corner: BadgeCornerPosition) = setBadgeCornerImpl(badge, corner)

    fun resetIconBadgesToDefaults() = resetIconBadgesToDefaultsImpl()

    fun setSurfaceOpacityPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(surfaceOpacityPercent = clamped) }
    }

    fun setGlassBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(glassBlurRadiusDp = clamped) }
    }

    fun setWidgetBlurRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurRadiusDp = clamped) }
    }

    fun setWidgetBlurVibrancyPercent(percent: Int) {
        val clamped = percent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurVibrancyPercent = clamped) }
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
    ) = setWeatherConfigImpl(provider, apiKey, openWeatherApiKey, manualLocation, useFahrenheit, updateIntervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset)

    fun setCalendarEventCount(count: Int) {
        val clamped = count.coerceIn(
            CalendarWidgetConfig.MIN_EVENT_COUNT,
            CalendarWidgetConfig.MAX_EVENT_COUNT
        )
        updateSettings { copy(calendarEventCount = clamped) }
    }

    fun toggleHomeWidgetPadding(itemId: String) = toggleHomeWidgetPaddingImpl(itemId)

    fun toggleFolderWidgetPadding(folderId: String, folderWidgetId: String) = toggleFolderWidgetPaddingImpl(folderId, folderWidgetId)

    fun recordAppLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) = recordAppLaunchImpl(appKey, nowMillis)

    fun recordShortcutLaunch(shortcutId: String, nowMillis: Long = System.currentTimeMillis()) = recordShortcutLaunchImpl(shortcutId, nowMillis)

    /**
     * Caches and records usage for a dynamic/manifest app shortcut launched from an app's menu
     * (reusing an existing matching PinnedShortcut if already present).
     */
    fun recordAppShortcutLaunch(
        shortcut: PinnedShortcut,
        nowMillis: Long = System.currentTimeMillis()
    ): String = recordAppShortcutLaunchImpl(shortcut, nowMillis)

    fun recordContactInteraction(
        contact: CachedContact,
        nowMillis: Long = System.currentTimeMillis()
    ) = recordContactInteractionImpl(contact, nowMillis)

    fun removeFromMostUsed(usageKey: String) = removeFromMostUsedImpl(usageKey)

    fun clearAppLaunchCounts() = clearAppLaunchCountsImpl()

    fun setDrawerColumns(columns: Int) {
        val clamped = columns.coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS)
        updateSettings { copy(drawerColumns = clamped) }
    }

    fun setCompactChipSizePercent(percent: Int) {
        val clamped = CompactChipConfig.sanitizeSizePercent(percent)
        updateSettings { copy(compactChipSizePercent = clamped) }
    }

    fun setDrawerCompactChipColumns(columns: Int) {
        val sanitized = CompactChipConfig.sanitizeColumns(columns)
        updateSettings { copy(drawerCompactChipColumns = sanitized) }
    }

    fun setDrawerHeightPercent(percent: Int) {
        val clamped = percent.coerceIn(
            DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
            DrawerLayoutConfig.MAX_HEIGHT_PERCENT
        )
        updateSettings { copy(drawerHeightPercent = clamped) }
    }

    fun setDrawerBottomBarOrder(order: List<DrawerControlBarButton>) {
        val sanitized = DrawerControlBarButton.sanitizeOrder(order)
        updateSettings { copy(drawerBottomBarOrder = sanitized) }
    }

    fun toggleDrawerBottomBarButtonVisibility(button: DrawerControlBarButton) = toggleDrawerBottomBarButtonVisibilityImpl(button)

    fun resetDrawerBottomBarButtons() = resetDrawerBottomBarButtonsImpl()

    fun setDrawerAzPadWidthPercent(percent: Int) {
        val clamped = percent.coerceIn(
            DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
            DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
        )
        updateSettings { copy(drawerAzPadWidthPercent = clamped) }
    }

    fun togglePinAppInDrawer(appKey: String): Boolean = togglePinAppInDrawerImpl(appKey)

    fun togglePinShortcutInDrawer(shortcutId: String): Boolean = togglePinShortcutInDrawerImpl(shortcutId)

    fun setPinnedDrawerItemOrder(orderedTokens: List<String>) = setPinnedDrawerItemOrderImpl(orderedTokens)

    fun toggleHideDrawerItem(hiddenKey: String): Boolean = toggleHideDrawerItemImpl(hiddenKey)

    fun setHomeGesture(
        slot: HomeGestureSlot,
        action: HomeGestureAction,
        target: String = ""
    ) = setHomeGestureImpl(slot, action, target)

    fun assignPinnedShortcutToGesture(
        slot: HomeGestureSlot,
        shortcut: PinnedShortcut
    ): String = assignPinnedShortcutToGestureImpl(slot, shortcut)

    fun resetGesturesToDefaults() = resetGesturesToDefaultsImpl()

    fun setEnableDebugLogging(enabled: Boolean) {
        LauncherLogger.mirrorDebugToLogcat = enabled
        updateSettings { copy(enableDebugLogging = enabled) }
        if (enabled) {
            LauncherLogger.i("LauncherSettings", "Verbose debug logging enabled")
        }
    }

    fun resetThemeAndSurfacesToDefaults() = resetThemeAndSurfacesToDefaultsImpl()

    fun resetAllSettingsToDefaults(keepWeatherApiKeys: Boolean = true) = resetAllSettingsToDefaultsImpl(keepWeatherApiKeys)

    /**
     * Updates Home Screen grid dimensions and safely reflows any out-of-bounds or overlapping items
     * so shrinking the grid never loses icons or clips widgets.
     */
    fun setHomeGridSize(columns: Int, rows: Int) = setHomeGridSizeImpl(columns, rows)
    // -----------------------------------------------------------------------
    // Multi-page Home management
    // -----------------------------------------------------------------------

    fun addHomePage(): Int = addHomePageImpl()

    /**
     * Prepends a new Home page on the far left (index 0) and shifts [LauncherState.primaryPageIndex]
     * by +1 so the user's main Home page stays primary.
     */
    fun addHomePageAtLeft(): Boolean = addHomePageAtLeftImpl()

    fun setPrimaryHomePage(pageIndex: Int) = setPrimaryHomePageImpl(pageIndex)

    fun moveHomePage(fromIndex: Int, toIndex: Int): Boolean = moveHomePageImpl(fromIndex, toIndex)

    fun updatePopupWidgetShortcutHeight(shortcutId: String, heightDp: Int) = updatePopupWidgetShortcutHeightImpl(shortcutId, heightDp)

    fun updateBoundPopupWidgetShortcutId(
        shortcutId: String,
        newAppWidgetId: Int,
        providerComponent: String?
    ): Boolean = updateBoundPopupWidgetShortcutIdImpl(shortcutId, newAppWidgetId, providerComponent)

    fun setPageVerticalScrollEnabled(pageIndex: Int, enabled: Boolean) = setPageVerticalScrollEnabledImpl(pageIndex, enabled)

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
        internal const val USAGE_SAVE_DEBOUNCE_MS = 3_000L
        internal const val SLIDER_SAVE_DEBOUNCE_MS = 300L
    }

}
