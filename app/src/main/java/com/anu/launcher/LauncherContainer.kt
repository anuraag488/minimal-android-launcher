package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.ComponentCallbacks2
import android.content.Context
import com.anu.launcher.core.runQuietly
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.LauncherStateRegistry
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.WeatherForecastRepository
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.clearGlassSurfaceBrushCache
import com.anu.launcher.ui.theme.clearTonalPaletteCache
import com.anu.launcher.widget.LauncherAppWidgetHost
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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

    @Volatile
    var cachedInstalledApps: List<AppInfo> = emptyList()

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
                LauncherStateRegistry.loadedStateProvider = { loadedStateOrNull() }
            }
            Triple(holder, host, manager)
        }
    }

    fun loadedStateOrNull(): LauncherState? =
        stateHolderInstance?.takeIf { it.isStateLoaded }?.state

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
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ContactsRepository.clearMemoryCaches()
            WeatherRepository.clearMemoryCaches()
            AppRepository.invalidateShortcutSearchCache()
            WallpaperBlurRepository.invalidateCache()
            clearGlassSurfaceBrushCache()
            clearTonalPaletteCache()
            AppRepository.clearRenderedIconCache()
            cachedInstalledApps = emptyList()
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
