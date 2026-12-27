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
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.HomeScreenPlacedItems
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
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
    private class HomePlacedInputs(
        val pages: List<HomePage>,
        val folders: Map<String, LauncherFolder>
    ) {
        override fun equals(other: Any?): Boolean =
            other is HomePlacedInputs && pages === other.pages && folders === other.folders

        override fun hashCode(): Int =
            System.identityHashCode(pages) * 31 + System.identityHashCode(folders)
    }

    private val homePlacedInputsSlice: HomePlacedInputs by derivedStateOf {
        val current = state
        HomePlacedInputs(current.pages, current.folders)
    }

    private val homePlacedItemsSlice: HomeScreenPlacedItems by derivedStateOf {
        val inputs = homePlacedInputsSlice
        LauncherState(pages = inputs.pages, folders = inputs.folders).homeScreenPlacedItems()
    }

    val builtinWidgetBridgeSlice: BuiltinWidgetBridgeSlice by derivedStateOf {
        state.toBuiltinWidgetBridgeSlice(homePlacedItemsSlice)
    }
    val azPadSettingsSlice: AzPadSettingsSlice by derivedStateOf { state.toAzPadSettingsSlice() }
    val pagesSlice: List<HomePage> by derivedStateOf { state.pages }
    val usageStatsSlice: Map<String, ItemUsageStats> by derivedStateOf { state.usageStats }
    val nonUsageStateSlice: LauncherState by derivedStateOf {
        val current = state
        if (current.usageStats.isEmpty()) current else current.copy(usageStats = emptyMap())
    }
    val rootChromeSlice: LauncherRootChromeSlice by derivedStateOf { state.toRootChromeSlice() }
    val notificationUiSlice: NotificationUiSlice by derivedStateOf { state.toNotificationUiSlice() }
    val dockAzPadSlice: DockAzPadSlice by derivedStateOf { state.toDockAzPadSlice() }

    @Volatile
    private var lastKnownDiskTimestamp: Long = if (loadAsync) 0L else storage.lastModifiedMillis()

    @Volatile
    private var stateMutationVersion: Long = 0L

    private val diskWriter = CoalescingDiskWriter<LauncherState>(
        onWrite = { snapshot ->
            val savedTs = storage.save(snapshot)
            if (savedTs > lastKnownDiskTimestamp) {
                lastKnownDiskTimestamp = savedTs
            }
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
                        stateMutationVersion++
                        LauncherLogger.mirrorDebugToLogcat = loaded.settings.enableDebugLogging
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
            LauncherLogger.mirrorDebugToLogcat = state.settings.enableDebugLogging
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
                transformed.settings.dockTokens === previousState.settings.dockTokens &&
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
            next.usageStats !== previousState.usageStats && next.usageStats != previousState.usageStats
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
            next.savedThemePresets !== previousState.savedThemePresets
        state = next
        stateMutationVersion++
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
        val startVersion = stateMutationVersion
        val startDiskTs = lastKnownDiskTimestamp
        val reloadedPair = withContext(Dispatchers.IO) {
            val diskMod = storage.lastModifiedMillis()
            if (diskMod <= 0L || diskMod <= startDiskTs) return@withContext null
            LauncherLogger.d("LauncherStateHolder", "Reloading state from disk (diskMod=$diskMod)")
            storage.loadWithTimestamp()
        } ?: return
        withContext(Dispatchers.Main.immediate) {
            if (!isStateLoaded || diskWriter.hasPendingWork()) return@withContext
            if (stateMutationVersion != startVersion) return@withContext
            val (reloaded, loadedMod) = reloadedPair
            if (loadedMod <= 0L || loadedMod <= lastKnownDiskTimestamp) return@withContext
            state = if (telemetryWriter.hasPendingWork()) {
                val current = state
                reloaded.copy(usageStats = current.usageStats)
            } else {
                reloaded
            }
            stateMutationVersion++
            lastKnownDiskTimestamp = loadedMod
            LauncherLogger.mirrorDebugToLogcat = state.settings.enableDebugLogging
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
        stateMutationVersion++
        LauncherLogger.mirrorDebugToLogcat = prepared.cleanedState.settings.enableDebugLogging
        enqueueSave(prepared.cleanedState)
        flushPendingSave()
        return prepared.summary
    }

    // -----------------------------------------------------------------------
    // Settings & Configurable Grid Size
    // -----------------------------------------------------------------------

    fun updateClampedInt(
        value: Int,
        min: Int,
        max: Int,
        debounceSaveMs: Long = 0L,
        apply: LauncherSettings.(Int) -> LauncherSettings
    ) {
        val clamped = value.coerceIn(min, max)
        updateSettings(debounceSaveMs = debounceSaveMs) { apply(clamped) }
    }

    fun updateSanitizedInt(
        value: Int,
        sanitize: (Int) -> Int,
        debounceSaveMs: Long = 0L,
        apply: LauncherSettings.(Int) -> LauncherSettings
    ) {
        val sanitized = sanitize(value)
        updateSettings(debounceSaveMs = debounceSaveMs) { apply(sanitized) }
    }

    fun setAutoRemoveEmptyPages(enabled: Boolean) = updateSettings(pruneEmptyPages = enabled) { copy(autoRemoveEmptyPages = enabled) }

    fun resetLayoutSpacing() = updateSettings {
        copy(
            homeHorizontalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
            homeVerticalMarginDp = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
            iconTilePaddingDp = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
            widgetPaddingDp = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
        )
    }

    fun setShowNotificationsHeader(show: Boolean) = updateSettings {
        copy(
            showNotificationsHeader = show,
            autoCollapseEmptyNotifications = if (!show) false else autoCollapseEmptyNotifications
        )
    }

    fun setAutoCollapseEmptyNotifications(enabled: Boolean) = updateSettings {
        copy(
            autoCollapseEmptyNotifications = enabled,
            showNotificationsHeader = if (enabled) true else showNotificationsHeader
        )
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


