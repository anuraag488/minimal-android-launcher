package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.GestureSettings
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.HomeScreenPlacedItems
import com.anu.launcher.model.IconStyleSettings
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.LauncherThemeConfig
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SystemBarSettings
import com.anu.launcher.model.gestureSettings
import com.anu.launcher.model.iconStyleSettings
import com.anu.launcher.model.systemBarSettings
import com.anu.launcher.model.themeConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

typealias UsageStatsMap = Map<String, ItemUsageStats>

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

    private data class PendingPreLoadUsageUpdate(
        val debounceSaveMs: Long,
        val transform: (UsageStatsMap) -> UsageStatsMap
    )

    private val preLoadUpdatesLock = Any()
    private val pendingPreLoadUpdates = ArrayList<PendingPreLoadUpdate>()
    private val pendingPreLoadUsageUpdates = ArrayList<PendingPreLoadUsageUpdate>()
    private var initialLoadJob: Job? = null
    private val initialLoadReady = CompletableDeferred<Unit>()

    // Thread-safe mirrors for background services (e.g. NotificationListenerService)
    private val loadedStateRef = AtomicReference<LauncherState?>(null)
    private val _stateFlow = MutableStateFlow(LauncherState())
    val stateFlow: StateFlow<LauncherState> = _stateFlow.asStateFlow()

    private val _usageStatsFlow = MutableStateFlow<UsageStatsMap>(emptyMap())
    val usageStatsFlow: StateFlow<UsageStatsMap> = _usageStatsFlow.asStateFlow()

    var isStateLoaded by mutableStateOf(!loadAsync)
        private set

    /**
     * Core layout & settings state (always excludes usageStats so telemetry writes
     * never copy LauncherState or invalidate layout/settings slices).
     */
    var state by mutableStateOf(LauncherState())
        private set

    /**
     * Independently observed app/shortcut/contact/folder usage telemetry.
     */
    var usageStats by mutableStateOf<UsageStatsMap>(emptyMap())
        private set

    /**
     * Combined view only for usage-aware consumers (drawer catalog, smart folders,
     * Items widget in frecency/recent mode, and context menus).
     */
    val stateWithUsage: LauncherState by derivedStateOf {
        val current = state
        val stats = usageStats
        if (stats.isEmpty()) current else current.copy(usageStats = stats)
    }

    val themeSlice: LauncherThemeConfig by derivedStateOf { state.settings.themeConfig }
    val notificationConfigSlice: NotificationConfigSlice by derivedStateOf { state.toNotificationConfigSlice() }
    val weatherEffectsSlice: WeatherEffectsSlice by derivedStateOf { state.toWeatherEffectsSlice() }
    val calendarEffectsSlice: CalendarEffectsSlice by derivedStateOf { state.toCalendarEffectsSlice() }
    val iconStyleSlice: IconStyleSettings by derivedStateOf { state.settings.iconStyleSettings }
    val systemBarSlice: SystemBarSettings by derivedStateOf { state.settings.systemBarSettings }
    val pinnedShortcutsSlice: Map<String, PinnedShortcut> by derivedStateOf { state.pinnedShortcuts }
    val cachedContactsSlice: Map<String, CachedContact> by derivedStateOf { state.cachedContacts }
    val appLockSlice: AppLockSlice by derivedStateOf { state.toAppLockSlice() }
    val contactDefaultsSlice: ContactDefaultsSlice by derivedStateOf { state.toContactDefaultsSlice() }
    val gestureSettingsSlice: GestureSettings by derivedStateOf { state.settings.gestureSettings }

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
    val usageStatsSlice: UsageStatsMap get() = usageStats
    val rootChromeSlice: LauncherRootChromeSlice by derivedStateOf { state.toRootChromeSlice() }
    val notificationUiSlice: NotificationUiSlice by derivedStateOf { state.toNotificationUiSlice() }
    val dockAzPadSlice: DockAzPadSlice by derivedStateOf { state.toDockAzPadSlice() }

    @Volatile
    private var deferLayoutSaves: Boolean = false

    @Volatile
    private var hasDeferredLayoutSave: Boolean = false

    private val diskWriter = CoalescingDiskWriter<LauncherState>(
        onWrite = { snapshot ->
            storage.save(snapshot)
        },
        onError = { err ->
            LauncherLogger.e("LauncherStateHolder", "Async state save failed", err)
        }
    )

    private val telemetryWriter = CoalescingDiskWriter<UsageStatsMap>(
        onWrite = { stats ->
            storage.saveTelemetry(stats)
        },
        onError = { err ->
            LauncherLogger.e("LauncherStateHolder", "Async telemetry save failed", err)
        }
    )

    private fun publishLayoutState(nextLayout: LauncherState) {
        val clean = if (nextLayout.usageStats.isEmpty()) nextLayout else nextLayout.copy(usageStats = emptyMap())
        state = clean
        loadedStateRef.set(clean)
        _stateFlow.value = clean
    }

    private fun publishUsageStats(nextStats: UsageStatsMap) {
        usageStats = nextStats
        _usageStatsFlow.value = nextStats
    }

    /**
     * Lock-free, thread-safe read of the latest loaded layout/settings state for
     * background services without touching Compose SnapshotState off the main thread.
     */
    fun loadedStateOrNull(): LauncherState? = loadedStateRef.get()

    fun hasActiveUsage(usageKey: String): Boolean =
        usageStats[usageKey]?.isActiveUsage == true

    init {
        if (loadAsync) {
            initialLoadJob = AtomicJsonFileStore.ioScope.launch {
                val (loadedLayout, loadedTelemetry) = storage.loadLayoutAndTelemetry()
                withContext(Dispatchers.Main.immediate) {
                    if (!isActive) return@withContext
                    val (queuedLayout, queuedUsage) = synchronized(preLoadUpdatesLock) {
                        if (isStateLoaded) return@withContext
                        publishLayoutState(loadedLayout)
                        publishUsageStats(loadedTelemetry)
                        LauncherLogger.mirrorDebugToLogcat = loadedLayout.settings.enableDebugLogging
                        isStateLoaded = true
                        val lq = if (pendingPreLoadUpdates.isEmpty()) emptyList() else pendingPreLoadUpdates.toList().also { pendingPreLoadUpdates.clear() }
                        val uq = if (pendingPreLoadUsageUpdates.isEmpty()) emptyList() else pendingPreLoadUsageUpdates.toList().also { pendingPreLoadUsageUpdates.clear() }
                        lq to uq
                    }
                    initialLoadReady.complete(Unit)
                    onInitialStateLoaded?.invoke(loadedLayout)
                    queuedLayout.forEach { op ->
                        update(
                            pruneEmptyPages = op.pruneEmptyPages,
                            debounceSaveMs = op.debounceSaveMs,
                            transform = op.transform
                        )
                    }
                    queuedUsage.forEach { op ->
                        updateUsageStats(
                            debounceSaveMs = op.debounceSaveMs,
                            transform = op.transform
                        )
                    }
                }
            }
        } else {
            val (loadedLayout, loadedTelemetry) = storage.loadLayoutAndTelemetry()
            publishLayoutState(loadedLayout)
            publishUsageStats(loadedTelemetry)
            LauncherLogger.mirrorDebugToLogcat = loadedLayout.settings.enableDebugLogging
            initialLoadReady.complete(Unit)
            onInitialStateLoaded?.invoke(loadedLayout)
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
        return withContext(Dispatchers.Main.immediate) {
            val current = state
            val stats = usageStats
            if (stats.isEmpty()) current else current.copy(usageStats = stats)
        }
    }

    fun setDeferLayoutSaves(defer: Boolean) {
        if (deferLayoutSaves == defer) return
        deferLayoutSaves = defer
        if (!defer && hasDeferredLayoutSave && isStateLoaded) {
            hasDeferredLayoutSave = false
            diskWriter.enqueue(state, debounceMs = 0L)
        }
    }

    private fun enqueueLayoutSave(nextLayout: LauncherState, debounceMs: Long = 0L) {
        if (deferLayoutSaves) {
            hasDeferredLayoutSave = true
        } else {
            hasDeferredLayoutSave = false
            diskWriter.enqueue(nextLayout, debounceMs = debounceMs)
        }
    }

    fun flushPendingSave(awaitCompletion: Boolean = false) {
        if (!isStateLoaded) return
        if (hasDeferredLayoutSave) {
            hasDeferredLayoutSave = false
            diskWriter.enqueue(state, debounceMs = 0L)
        }
        diskWriter.flush(awaitCompletion = awaitCompletion)
        telemetryWriter.flush(awaitCompletion = awaitCompletion)
    }

    internal fun updateUsageStats(
        debounceSaveMs: Long = 0L,
        transform: (UsageStatsMap) -> UsageStatsMap
    ) {
        if (!isStateLoaded) {
            synchronized(preLoadUpdatesLock) {
                if (!isStateLoaded) {
                    pendingPreLoadUsageUpdates.add(
                        PendingPreLoadUsageUpdate(debounceSaveMs = debounceSaveMs, transform = transform)
                    )
                    return
                }
            }
        }
        val previous = usageStats
        val next = transform(previous)
        if (next === previous || next == previous) return
        publishUsageStats(next)
        telemetryWriter.enqueue(next, debounceMs = debounceSaveMs)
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
        val previousLayout = state
        val previousUsage = usageStats
        val previousCombined = if (previousUsage.isEmpty()) previousLayout else previousLayout.copy(usageStats = previousUsage)
        val transformed = transform(previousCombined)
        val referencesUnchanged =
            transformed.pages === previousCombined.pages &&
                transformed.folders === previousCombined.folders &&
                transformed.drawerFolderIds === previousCombined.drawerFolderIds &&
                transformed.drawerShortcutIds === previousCombined.drawerShortcutIds &&
                transformed.drawerContactLookupKeys === previousCombined.drawerContactLookupKeys &&
                transformed.pinnedDrawerItemOrder === previousCombined.pinnedDrawerItemOrder &&
                transformed.hiddenDrawerItemKeys === previousCombined.hiddenDrawerItemKeys &&
                transformed.pinnedShortcuts === previousCombined.pinnedShortcuts &&
                transformed.cachedContacts === previousCombined.cachedContacts &&
                transformed.settings.dockTokens === previousCombined.settings.dockTokens &&
                transformed.usageStats === previousCombined.usageStats &&
                transformed.settings.doubleTapHomeAction == previousCombined.settings.doubleTapHomeAction &&
                transformed.settings.doubleTapHomeTarget == previousCombined.settings.doubleTapHomeTarget &&
                transformed.settings.swipeUpHomeAction == previousCombined.settings.swipeUpHomeAction &&
                transformed.settings.swipeUpHomeTarget == previousCombined.settings.swipeUpHomeTarget &&
                transformed.settings.swipeDownHomeAction == previousCombined.settings.swipeDownHomeAction &&
                transformed.settings.swipeDownHomeTarget == previousCombined.settings.swipeDownHomeTarget
        var next = if (referencesUnchanged) transformed else pruneOrphanPinnedShortcuts(transformed)
        if (previousLayout.pinnedShortcuts.isNotEmpty()) {
            previousLayout.pinnedShortcuts.forEach { (scId, sc) ->
                if (scId !in next.pinnedShortcuts && sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    safeDeleteWidgetId(sc.popupWidgetId)
                }
            }
        }
        if (next.pinnedShortcuts.size < transformed.pinnedShortcuts.size) {
            transformed.pinnedShortcuts.forEach { (scId, sc) ->
                if (
                    scId !in previousLayout.pinnedShortcuts &&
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
        val nextUsage = next.usageStats
        val nextLayout = if (nextUsage.isEmpty()) next else next.copy(usageStats = emptyMap())

        val telemetryChanged = nextUsage !== previousUsage && nextUsage != previousUsage
        val layoutChanged = nextLayout !== previousLayout && nextLayout != previousLayout

        if (layoutChanged) {
            publishLayoutState(nextLayout)
            enqueueLayoutSave(nextLayout, debounceMs = debounceSaveMs)
        }
        if (telemetryChanged) {
            publishUsageStats(nextUsage)
            telemetryWriter.enqueue(nextUsage, debounceMs = debounceSaveMs)
        }
    }

    fun pruneEmptyPagesIfEnabled() {
        if (!state.settings.autoRemoveEmptyPages) return
        if (state.pages.size <= 1 || state.pages.none { it.items.isEmpty() }) return
        update(pruneEmptyPages = true) { it }
    }

    fun referencedLauncherShortcutIdsForPackage(
        packageName: String,
        userSerialNumber: Long = -1L
    ): List<String> {
        if (packageName.isBlank()) return emptyList()
        val snapshot = loadedStateRef.get() ?: _stateFlow.value
        return snapshot.pinnedShortcuts.values
            .filter {
                it.packageName == packageName &&
                    !it.shortcutId.isNullOrBlank() &&
                    it.userSerialNumber == userSerialNumber
            }
            .mapNotNull { it.shortcutId }
            .distinct()
    }

    internal fun safeDeleteWidgetId(appWidgetId: Int) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0) {
            onDeleteWidgetId(appWidgetId)
        }
    }

    fun exportBackupJsonSnapshot(
        snapshot: LauncherState,
        resolveProvider: (Int) -> String?,
        includeApiKeys: Boolean = false
    ): String {
        val currentUsage = _usageStatsFlow.value
        val withUsage = if (snapshot.usageStats.isNotEmpty() || currentUsage.isEmpty()) {
            snapshot
        } else {
            snapshot.copy(usageStats = currentUsage)
        }
        return storage.exportBackupJson(withUsage, resolveProvider, includeApiKeys = includeApiKeys)
    }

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
            pendingPreLoadUsageUpdates.clear()
            isStateLoaded = true
        }
        initialLoadReady.complete(Unit)
        prepared.widgetIdsToDelete.forEach { safeDeleteWidgetId(it) }
        val restoredUsage = prepared.cleanedState.usageStats
        val restoredLayout = if (restoredUsage.isEmpty()) {
            prepared.cleanedState
        } else {
            prepared.cleanedState.copy(usageStats = emptyMap())
        }
        publishLayoutState(restoredLayout)
        publishUsageStats(restoredUsage)
        LauncherLogger.mirrorDebugToLogcat = restoredLayout.settings.enableDebugLogging
        enqueueLayoutSave(restoredLayout)
        telemetryWriter.enqueue(restoredUsage)
        flushPendingSave()
        return prepared.summary
    }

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
