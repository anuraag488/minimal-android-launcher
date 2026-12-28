package com.anu.launcher.data

import com.anu.launcher.model.LauncherState

/**
 * Lightweight lower-layer hook allowing background services to read the currently loaded
 * in-memory [LauncherState] without depending on root activity/session classes.
 */
internal object LauncherStateRegistry {
    @Volatile
    var loadedStateProvider: (() -> LauncherState?)? = null

    fun loadedStateOrNull(): LauncherState? = loadedStateProvider?.invoke()
}
