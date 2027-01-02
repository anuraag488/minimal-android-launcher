package com.anu.launcher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.provider.Settings
import com.anu.launcher.core.SharedMainHandler
import com.anu.launcher.core.runQuietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-scoped reference-counted system observers shared across [MainActivity] and
 * [LauncherSettingsActivity] so opening Settings never double-registers a ContentObserver
 * or WallpaperManager.OnColorsChangedListener.
 */
internal object ThemeSystemObservers {

    private val settingsLock = Any()
    private var settingsRefCount = 0
    private var settingsAppCtx: Context? = null
    private var settingsObserver: ContentObserver? = null

    private val _systemSettingsTick = MutableStateFlow(0)
    val systemSettingsTick: StateFlow<Int> = _systemSettingsTick.asStateFlow()

    private val wallpaperLock = Any()
    private var wallpaperRefCount = 0
    private var wallpaperManager: WallpaperManager? = null
    private var wallpaperListener: WallpaperManager.OnColorsChangedListener? = null
    private var lastObservedWallpaperSignature: String? = null

    private val _wallpaperColorsTick = MutableStateFlow(0)
    val wallpaperColorsTick: StateFlow<Int> = _wallpaperColorsTick.asStateFlow()

    private val _latestWallpaperColors = MutableStateFlow(cachedWallpaperColors)
    val latestWallpaperColors: StateFlow<WallpaperColors?> = _latestWallpaperColors.asStateFlow()

    fun publishWallpaperColors(colors: WallpaperColors?) {
        if (colors != null) {
            cachedWallpaperColors = colors
        }
        if (colors != null || _latestWallpaperColors.value == null) {
            _latestWallpaperColors.value = colors
        }
    }

    suspend fun syncWallpaperSignatureIfChanged(context: Context): Boolean {
        val appCtx = context.applicationContext
        val currentSig = withContext(Dispatchers.IO) {
            val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
                ?: return@withContext null
            val liveService = runCatching { wm.wallpaperInfo?.serviceName }.getOrNull()
            if (!liveService.isNullOrBlank()) {
                "live:$liveService"
            } else {
                val wpId = runCatching { wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
                if (wpId >= 0) "static:$wpId" else null
            }
        } ?: return false

        val changed = synchronized(wallpaperLock) {
            val prev = lastObservedWallpaperSignature
            lastObservedWallpaperSignature = currentSig
            prev != null && prev != currentSig
        }
        if (changed) {
            WallpaperBlurRepository.invalidateCache()
            invalidateQuantizedWallpaperSwatchCache()
            _wallpaperColorsTick.update { it + 1 }
        }
        return changed
    }

    fun acquireSystemSettingsObserver(context: Context): () -> Unit {
        val appCtx = context.applicationContext
        synchronized(settingsLock) {
            settingsRefCount++
            if (settingsObserver == null) {
                val resolver = appCtx.contentResolver
                val observer = object : ContentObserver(SharedMainHandler) {
                    override fun onChange(selfChange: Boolean) {
                        _systemSettingsTick.update { it + 1 }
                    }
                }
                val animUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
                val timeFmtUri = Settings.System.getUriFor(Settings.System.TIME_12_24)
                val regAnim = animUri != null && runCatching {
                    resolver.registerContentObserver(animUri, false, observer)
                    true
                }.getOrDefault(false)
                val regTime = timeFmtUri != null && runCatching {
                    resolver.registerContentObserver(timeFmtUri, false, observer)
                    true
                }.getOrDefault(false)
                if (regAnim || regTime) {
                    settingsAppCtx = appCtx
                    settingsObserver = observer
                }
            }
        }
        val released = AtomicBoolean(false)
        return {
            if (released.compareAndSet(false, true)) {
                synchronized(settingsLock) {
                    settingsRefCount = (settingsRefCount - 1).coerceAtLeast(0)
                    if (settingsRefCount == 0) {
                        val obs = settingsObserver
                        val ctx = settingsAppCtx
                        settingsObserver = null
                        settingsAppCtx = null
                        if (obs != null && ctx != null) {
                            runQuietly { ctx.contentResolver.unregisterContentObserver(obs) }
                        }
                    }
                }
            }
        }
    }

    fun acquireWallpaperColorsObserver(context: Context): () -> Unit {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            return {}
        }
        val appCtx = context.applicationContext
        synchronized(wallpaperLock) {
            wallpaperRefCount++
            if (wallpaperListener == null) {
                val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
                if (wm != null) {
                    val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                        if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                            synchronized(wallpaperLock) {
                                lastObservedWallpaperSignature = null
                            }
                            WallpaperBlurRepository.invalidateCache()
                            invalidateQuantizedWallpaperSwatchCache()
                            if (colors != null) {
                                cachedWallpaperColors = colors
                                _latestWallpaperColors.value = colors
                            }
                            _wallpaperColorsTick.update { it + 1 }
                        }
                    }
                    val registered = runCatching {
                        wm.addOnColorsChangedListener(listener, SharedMainHandler)
                        true
                    }.getOrDefault(false)
                    if (registered) {
                        wallpaperManager = wm
                        wallpaperListener = listener
                    }
                }
            }
        }
        val released = AtomicBoolean(false)
        return {
            if (released.compareAndSet(false, true)) {
                synchronized(wallpaperLock) {
                    wallpaperRefCount = (wallpaperRefCount - 1).coerceAtLeast(0)
                    if (wallpaperRefCount == 0) {
                        val wm = wallpaperManager
                        val listener = wallpaperListener
                        wallpaperManager = null
                        wallpaperListener = null
                        if (wm != null && listener != null) {
                            runQuietly { wm.removeOnColorsChangedListener(listener) }
                        }
                    }
                }
            }
        }
    }
}
