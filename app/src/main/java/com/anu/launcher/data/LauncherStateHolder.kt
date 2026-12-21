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
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.IconBadgeConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext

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
    val appLockSlice: AppLockSlice by derivedStateOf { state.toAppLockSlice() }
    val contactDefaultsSlice: ContactDefaultsSlice by derivedStateOf { state.toContactDefaultsSlice() }
    val gestureSettingsSlice: GestureSettingsSlice by derivedStateOf { state.toGestureSettingsSlice() }
    val homeGridSettingsSlice: HomeGridSettingsSlice by derivedStateOf { state.toHomeGridSettingsSlice() }
    val smartHubBridgeSlice: SmartHubBridgeSlice by derivedStateOf { state.toSmartHubBridgeSlice() }
    val appDrawerSettingsSlice: AppDrawerSettingsSlice by derivedStateOf { state.toAppDrawerSettingsSlice() }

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
            try {
                initialLoadReady.await()
            } catch (err: CancellationException) {
                if (!currentCoroutineContext().isActive) throw err
            }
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

    fun shutdown(awaitCompletion: Boolean = false) {
        initialLoadJob?.cancel()
        initialLoadJob = null
        initialLoadReady.cancel()
        synchronized(preLoadUpdatesLock) {
            pendingPreLoadUpdates.clear()
        }
        if (isStateLoaded) {
            diskWriter.flush(awaitCompletion = awaitCompletion)
            telemetryWriter.flush(awaitCompletion = awaitCompletion)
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
                transformed.smartHubContainers === previousState.smartHubContainers &&
                transformed.smartHubWidgets === previousState.smartHubWidgets &&
                transformed.smartHubBuiltins === previousState.smartHubBuiltins &&
                transformed.recentlyUsedItems === previousState.recentlyUsedItems &&
                transformed.usageStats === previousState.usageStats &&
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
            (next.usageStats !== previousState.usageStats && next.usageStats != previousState.usageStats) ||
                (next.recentlyUsedItems !== previousState.recentlyUsedItems && next.recentlyUsedItems != previousState.recentlyUsedItems)
        val layoutChanged = !telemetryChanged ||
            next.folders !== previousState.folders ||
            next.drawerFolderIds !== previousState.drawerFolderIds ||
            next.drawerShortcutIds !== previousState.drawerShortcutIds ||
            next.drawerContactLookupKeys !== previousState.drawerContactLookupKeys ||
            next.pinnedDrawerItemOrder !== previousState.pinnedDrawerItemOrder ||
            next.hiddenDrawerItemKeys !== previousState.hiddenDrawerItemKeys ||
            next.lockedAppKeys !== previousState.lockedAppKeys ||
            next.pages !== previousState.pages ||
            next.primaryPageIndex != previousState.primaryPageIndex ||
            next.settings !== previousState.settings ||
            next.pinnedShortcuts !== previousState.pinnedShortcuts ||
            next.cachedContacts !== previousState.cachedContacts ||
            next.contactDefaultActions !== previousState.contactDefaultActions ||
            next.rememberedAppLabels !== previousState.rememberedAppLabels ||
            next.notificationRules !== previousState.notificationRules ||
            next.smartHubContainers !== previousState.smartHubContainers ||
            next.smartHubWidgets !== previousState.smartHubWidgets ||
            next.smartHubBuiltins !== previousState.smartHubBuiltins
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
                    usageStats = current.usageStats,
                    recentlyUsedItems = current.recentlyUsedItems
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
        flushPendingSave()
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

    fun setCardCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(cardCornerRadiusDp = clamped) }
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

    fun setSmartHubPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        )
        updateSettings(debounceSaveMs = SLIDER_SAVE_DEBOUNCE_MS) { copy(smartHubPaddingDp = clamped) }
    }

    fun setShowNotificationsHeader(show: Boolean) {
        updateSettings {
            copy(
                showNotificationsHeader = show,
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
                showNotificationsHeader = if (enabled) true else showNotificationsHeader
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

    fun setDrawerSectionOrder(order: List<DrawerSectionOption>) {
        val sanitized = DrawerSectionOption.sanitizeOrder(order)
        updateSettings { copy(drawerSectionOrder = sanitized) }
    }

    fun setMostUsedDrawerLimit(limit: Int) {
        val sanitized = MostUsedConfig.sanitizeDrawerLimit(limit)
        updateSettings { copy(mostUsedDrawerLimit = sanitized) }
    }

    fun setMostUsedFolderLimit(limit: Int) {
        val clamped = limit.coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT)
        updateSettings { copy(mostUsedFolderLimit = clamped) }
    }

    fun setRecentlyUsedLimit(limit: Int) {
        val clamped = limit.coerceIn(
            RecentlyUsedConfig.MIN_LIMIT,
            RecentlyUsedConfig.MAX_LIMIT
        )
        updateSettings { copy(recentlyUsedLimit = clamped) }
    }

    fun setCompactChipCornerRadiusDp(radiusDp: Int) {
        val clamped = CompactChipConfig.sanitizeCornerRadiusDp(radiusDp)
        updateSettings { copy(compactChipCornerRadiusDp = clamped) }
    }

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

    fun setCalendarEventCount(count: Int) {
        val clamped = count.coerceIn(
            CalendarWidgetConfig.MIN_EVENT_COUNT,
            CalendarWidgetConfig.MAX_EVENT_COUNT
        )
        updateSettings { copy(calendarEventCount = clamped) }
    }

    /**
     * Caches and records usage for a dynamic/manifest app shortcut launched from an app's menu
     * (reusing an existing matching PinnedShortcut if already present).
     */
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

    fun setDrawerAzPadWidthPercent(percent: Int) {
        val clamped = percent.coerceIn(
            DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
            DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
        )
        updateSettings { copy(drawerAzPadWidthPercent = clamped) }
    }

    fun setEnableDebugLogging(enabled: Boolean) {
        LauncherLogger.mirrorDebugToLogcat = enabled
        updateSettings { copy(enableDebugLogging = enabled) }
        if (enabled) {
            LauncherLogger.i("LauncherSettings", "Verbose debug logging enabled")
        }
    }

    companion object {
        internal const val USAGE_SAVE_DEBOUNCE_MS = 3_000L
        internal const val SLIDER_SAVE_DEBOUNCE_MS = 300L
    }

}
