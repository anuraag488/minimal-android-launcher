package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.ComponentCallbacks2
import android.content.Context
import com.anu.launcher.core.runQuietly
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.WeatherForecastRepository
import com.anu.launcher.data.WeatherRepository
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.IconStyleSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.clearGlassSurfaceBrushCache
import com.anu.launcher.ui.theme.clearTonalPaletteCache
import com.anu.launcher.widget.LauncherAppWidgetHost
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-scoped manual DI container owned by [MinimalLauncherApp].
 *
 * Centralizes shared state, widget host/manager, cached app snapshots, restart signaling,
 * and memory-pressure cache eviction so [MainActivity] and [LauncherSettingsActivity] share
 * one lifecycle without duplicated `onTrimMemory` handlers or scattered init code.
 */
internal class LauncherContainer(
    private val appContext: Context
) {
    private val lock = Any()

    @Volatile
    private var stateHolderInstance: LauncherStateHolder? = null

    @Volatile
    private var appWidgetHostInstance: LauncherAppWidgetHost? = null

    @Volatile
    private var appWidgetManagerInstance: AppWidgetManager? = null

    internal data class CachedInstalledAppsSnapshot(
        val apps: List<AppInfo> = emptyList(),
        val iconStyle: IconStyleSettings? = null
    )

    internal data class CachedShortcutIconsSnapshot(
        val icons: Map<String, ImageBitmap?> = emptyMap(),
        val shortcutKeys: Set<String> = emptySet(),
        val iconStyle: IconStyleSettings? = null
    )

    private val _installedAppsFlow = MutableStateFlow(CachedInstalledAppsSnapshot())
    val installedAppsFlow: StateFlow<CachedInstalledAppsSnapshot> = _installedAppsFlow.asStateFlow()

    private val _shortcutIconsFlow = MutableStateFlow(CachedShortcutIconsSnapshot())
    val shortcutIconsFlow: StateFlow<CachedShortcutIconsSnapshot> = _shortcutIconsFlow.asStateFlow()

    val cachedInstalledApps: List<AppInfo>
        get() = _installedAppsFlow.value.apps

    fun updateInstalledApps(apps: List<AppInfo>, iconStyle: IconStyleSettings) {
        _installedAppsFlow.value = CachedInstalledAppsSnapshot(apps = apps, iconStyle = iconStyle)
    }

    fun updateShortcutIcons(
        icons: Map<String, ImageBitmap?>,
        shortcutKeys: Set<String>,
        iconStyle: IconStyleSettings
    ) {
        _shortcutIconsFlow.value = CachedShortcutIconsSnapshot(
            icons = icons,
            shortcutKeys = shortcutKeys,
            iconStyle = iconStyle
        )
    }

    private val pendingRestartFlag = AtomicBoolean(false)

    fun getOrCreateSession(
        onFirstStateLoaded: (() -> Unit)? = null
    ): Triple<LauncherStateHolder, LauncherAppWidgetHost, AppWidgetManager> {
        val existingHolder = stateHolderInstance
        val existingHost = appWidgetHostInstance
        val existingManager = appWidgetManagerInstance
        if (existingHolder != null && existingHost != null && existingManager != null) {
            return Triple(existingHolder, existingHost, existingManager)
        }
        return synchronized(lock) {
            val manager = appWidgetManagerInstance ?: AppWidgetManager.getInstance(appContext).also {
                appWidgetManagerInstance = it
            }
            val host = appWidgetHostInstance ?: LauncherAppWidgetHost(appContext, LauncherAppWidgetHost.HOST_ID).also {
                appWidgetHostInstance = it
            }
            val oneShotLoaded = AtomicReference(onFirstStateLoaded)
            val holder = stateHolderInstance ?: LauncherStateHolder(
                storage = LauncherStorage(appContext),
                onDeleteWidgetId = { widgetId ->
                    runQuietly { host.deleteAppWidgetId(widgetId) }
                },
                loadAsync = true,
                onInitialStateLoaded = { oneShotLoaded.getAndSet(null)?.invoke() }
            ).also {
                stateHolderInstance = it
            }
            Triple(holder, host, manager)
        }
    }

    fun loadedStateOrNull(): LauncherState? =
        stateHolderInstance?.loadedStateOrNull()

    fun requestLauncherRestart() {
        pendingRestartFlag.set(true)
    }

    fun consumePendingLauncherRestart(): Boolean = pendingRestartFlag.getAndSet(false)

    fun cancelTransientNetworkWork() {
        WeatherRepository.cancelInFlightFetches()
        WeatherForecastRepository.cancelInFlightFetches()
    }

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            WallpaperBlurRepository.clearPreviewThumbnailCache()
            AppLockSessionStore.pruneExpiredSessions()
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ContactsRepository.clearMemoryCaches()
            WeatherRepository.clearMemoryCaches()
            AppRepository.invalidateShortcutSearchCache()
            WallpaperBlurRepository.invalidateCache()
            clearGlassSurfaceBrushCache()
            clearTonalPaletteCache()
            AppRepository.clearRenderedIconCache()
            NotificationRuleEngine.clearMemoryCaches()
            NotificationHub.trimMemoryCaches()
            NotificationUiRuntimeStore.clearEphemeralUiCaches()
            _installedAppsFlow.value = CachedInstalledAppsSnapshot()
            _shortcutIconsFlow.value = CachedShortcutIconsSnapshot()
        }
    }

    companion object {
        @Volatile
        private var fallbackInstance: LauncherContainer? = null

        fun from(context: Context): LauncherContainer {
            val app = context.applicationContext
            if (app is MinimalLauncherApp) {
                return app.container
            }
            return fallbackInstance ?: synchronized(this) {
                fallbackInstance ?: LauncherContainer(app).also { fallbackInstance = it }
            }
        }
    }
}
