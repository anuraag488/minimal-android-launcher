package com.anu.launcher

import android.app.Application
import android.content.res.Configuration
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.SystemIconMaskUnitCache
import com.anu.launcher.data.DebugLogExporter

class MinimalLauncherApp : Application() {

    internal lateinit var container: LauncherContainer
        private set

    override fun onCreate() {
        super.onCreate()
        LauncherLogger.init(this)
        DebugLogExporter.installCrashHandler(this)
        container = LauncherContainer(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        SystemIconMaskUnitCache.invalidate()
        super.onConfigurationChanged(newConfig)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized) {
            container.onTrimMemory(level)
        }
    }
}
