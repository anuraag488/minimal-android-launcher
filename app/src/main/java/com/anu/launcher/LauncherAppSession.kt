package com.anu.launcher
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

import android.appwidget.AppWidgetManager
import android.content.Context
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.widget.LauncherAppWidgetHost

/**
 * Process-scoped shared launcher session so [MainActivity] and [LauncherSettingsActivity]
 * operate on the exact same live [LauncherStateHolder], [LauncherAppWidgetHost], and
 * [AppWidgetManager] without holding any Activity context or waiting on disk reloads.
 */
internal object LauncherAppSession {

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

    fun getOrCreate(
        context: Context,
        onFirstStateLoaded: (() -> Unit)? = null
    ): Triple<LauncherStateHolder, LauncherAppWidgetHost, AppWidgetManager> {
        val appCtx = context.applicationContext
        val existingHolder = stateHolderInstance
        val existingHost = appWidgetHostInstance
        val existingManager = appWidgetManagerInstance
        if (existingHolder != null && existingHost != null && existingManager != null) {
            return Triple(existingHolder, existingHost, existingManager)
        }
        return synchronized(lock) {
            val manager = appWidgetManagerInstance ?: AppWidgetManager.getInstance(appCtx).also {
                appWidgetManagerInstance = it
            }
            val host = appWidgetHostInstance ?: LauncherAppWidgetHost(appCtx, LauncherAppWidgetHost.HOST_ID).also {
                appWidgetHostInstance = it
            }
            val oneShotLoaded = AtomicReference(onFirstStateLoaded)
            val holder = stateHolderInstance ?: LauncherStateHolder(
                storage = LauncherStorage(appCtx),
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
        stateHolderInstance?.takeIf { it.isStateLoaded }?.state

    fun requestLauncherRestart() {
        pendingRestartFlag.set(true)
    }

    fun consumePendingLauncherRestart(): Boolean = pendingRestartFlag.getAndSet(false)
}
