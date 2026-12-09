package com.example.minimallauncher.data

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Process
import android.util.Log
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.LauncherState
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object DebugLogExporter {

    private const val TAG = "DebugLogExporter"
    private const val CRASH_FILE_NAME = "last_crash.log"
    private const val MAX_LOGCAT_LINES = 4000
    private const val MAX_LOGCAT_CHARS = 1_200_000
    private const val LOGCAT_TIMEOUT_SECONDS = 4L

    private val crashHandlerInstalled = AtomicBoolean(false)

    fun installCrashHandler(context: Context) {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").format(ZonedDateTime.now())
                val crashText = buildString {
                    appendLine("Timestamp: $stamp")
                    appendLine("Thread: ${thread.name} (id=${thread.id})")
                    appendLine("PID: ${Process.myPid()}")
                    appendLine()
                    appendLine(Log.getStackTraceString(throwable))
                }
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(crashText, Charsets.UTF_8)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun hasSavedCrashLog(context: Context): Boolean {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        return file.exists() && file.length() > 0L
    }

    fun clearSavedCrashLog(context: Context): Boolean {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.exists()) return false
        return runCatching { file.delete() }.getOrDefault(false)
    }

    fun buildDebugReport(
        context: Context,
        state: LauncherState,
        appWidgetManager: AppWidgetManager?,
        errorsOnly: Boolean = false
    ): String {
        val appContext = context.applicationContext
        val now = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").format(ZonedDateTime.now())
        val pkgName = appContext.packageName
        val (versionName, versionCode) = resolveVersionInfo(appContext, pkgName)
        val cfg = appContext.resources.configuration
        val dm = appContext.resources.displayMetrics
        val nightMode = when (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK) {
            Configuration.UI_MODE_NIGHT_YES -> "DARK"
            Configuration.UI_MODE_NIGHT_NO -> "LIGHT"
            else -> "UNDEFINED"
        }

        val homeWidgets = state.pages.flatMap { it.items }.filterIsInstance<HomeItem.Widget>()
        val folderWidgets = state.folders.values.flatMap { it.widgets }
        val settings = state.settings

        return buildString(if (errorsOnly) 16 * 1024 else 64 * 1024) {
            appendLine(
                if (errorsOnly) "=== Minimal Launcher Error Log Report ==="
                else "=== Minimal Launcher Debug Report ==="
            )
            appendLine("Exported: $now")
            appendLine("Package: $pkgName")
            appendLine("Version: $versionName ($versionCode)")
            appendLine("PID: ${Process.myPid()} | UID: ${Process.myUid()}")
            appendLine("Scope: ${if (errorsOnly) "Errors & Fatal (*:E) + Crash Log" else "All Process Logs"}")
            appendLine()

            appendLine("=== Device & OS ===")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Brand: ${Build.BRAND}")
            appendLine("Model: ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                appendLine("Security patch: ${Build.VERSION.SECURITY_PATCH}")
            }
            appendLine("Build display: ${Build.DISPLAY}")
            appendLine("Screen: ${cfg.screenWidthDp}x${cfg.screenHeightDp}dp (${dm.widthPixels}x${dm.heightPixels}px, density=${dm.density})")
            appendLine("System night mode: $nightMode")
            appendLine()

            appendLine("=== Launcher State Summary ===")
            appendLine("Pages: ${state.pages.size} (primaryIndex=${state.safePrimaryPageIndex})")
            appendLine("Total Home items: ${state.pages.sumOf { it.items.size }}")
            appendLine("Folders: ${state.folders.size} (inDrawer=${state.drawerFolderIds.size})")
            appendLine("Pinned shortcuts: ${state.pinnedShortcuts.size} (inDrawer=${state.drawerShortcutIds.size})")
            appendLine("Cached contacts: ${state.cachedContacts.size} (inDrawer=${state.drawerContactLookupKeys.size})")
            appendLine("Notification rules: ${state.notificationRules.size} (enabled=${state.notificationRules.count { it.enabled }})")
            appendLine("Widgets: home=${homeWidgets.size}, folder=${folderWidgets.size}")
            if (homeWidgets.isNotEmpty() || folderWidgets.isNotEmpty()) {
                homeWidgets.forEach { w ->
                    val bound = appWidgetManager?.getAppWidgetInfo(w.appWidgetId) != null
                    appendLine("  Home widget id=${w.appWidgetId} bound=$bound span=${w.colSpan}x${w.rowSpan} provider=${w.providerComponent ?: "unknown"}")
                }
                folderWidgets.forEach { fw ->
                    val bound = appWidgetManager?.getAppWidgetInfo(fw.appWidgetId) != null
                    appendLine("  Folder widget id=${fw.appWidgetId} bound=$bound heightDp=${fw.heightDp} provider=${fw.providerComponent ?: "unknown"}")
                }
            }
            appendLine()

            appendLine("=== Settings Snapshot (Secrets Redacted) ===")
            appendLine("Theme: mode=${settings.themeMode.storageKey}, accent=${settings.themeAccent.storageKey}, wallpaperVariant=${settings.wallpaperThemeVariant.storageKey}, wallpaperSource=${settings.wallpaperColorSource.storageKey}, opacity=${settings.surfaceOpacityPercent}%")
            appendLine("Grid: home=${settings.homeColumns}x${settings.homeRows}, subGrid=${settings.subGridPositioning}, drawerCols=${settings.drawerColumns}, drawerHeight=${settings.drawerHeightPercent}%")
            appendLine("Drawer: searchPos=${settings.drawerSearchBarPosition.storageKey}, azRail=${settings.drawerAzRailPosition.storageKey}, sections=${settings.showDrawerSections}, hideHomeApps=${settings.hideHomeAppsInDrawer}")
            appendLine("Folders: sections=${settings.showFolderSections}, mostUsedSections=${settings.showMostUsedFolderSections}, hideMode=${settings.hideFolderAppsMode.storageKey}, hideHighlights=${settings.hideFolderAppsInDrawerHighlights}")
            appendLine("Gestures: doubleTap=${settings.doubleTapHomeAction.storageKey}, swipeUp=${settings.swipeUpHomeAction.storageKey}, swipeDown=${settings.swipeDownHomeAction.storageKey}, drawerSwipeClose=${settings.drawerSwipeDownToClose}")
            appendLine("Icons: size=${settings.iconSizePercent}%, shape=${settings.iconShape.storageKey}, reshapeLegacy=${settings.reshapeLegacyIcons}, removeWidgetPadding=${settings.removeWidgetPadding}")
            appendLine("Weather: enabled=${settings.showWeatherInNotificationCard}, apiKey=${if (settings.weatherApiKey.isBlank()) "<empty>" else "<set>"}, manualLocation=${if (settings.weatherManualLocation.isBlank()) "<empty>" else "<set>"}, intervalMin=${settings.weatherUpdateIntervalMinutes}")
            appendLine()

            appendLine("=== Previous Uncaught Crash ===")
            val crashFile = File(appContext.filesDir, CRASH_FILE_NAME)
            if (crashFile.exists() && crashFile.length() > 0L) {
                appendLine(runCatching { crashFile.readText(Charsets.UTF_8).trimEnd() }.getOrElse { "(failed to read crash file: ${it.message})" })
            } else {
                appendLine("(none recorded)")
            }
            appendLine()

            val pid = Process.myPid()
            appendLine(
                if (errorsOnly) "=== Process Error Logcat (PID $pid, E/F only) ==="
                else "=== Process Logcat (PID $pid) ==="
            )
            appendLine(collectOwnProcessLogcat(pid, errorsOnly))
        }
    }

    private fun resolveVersionInfo(context: Context, packageName: String): Pair<String, Long> {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            val vName = info.versionName ?: "unknown"
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            vName to vCode
        }.getOrDefault("unknown" to 0L)
    }

    private fun collectOwnProcessLogcat(pid: Int, errorsOnly: Boolean): String {
        val primaryCmd = if (errorsOnly) {
            listOf("logcat", "-d", "-v", "threadtime", "--pid=$pid", "*:E")
        } else {
            listOf("logcat", "-d", "-v", "threadtime", "--pid=$pid")
        }
        val (primaryOk, primaryLines) = runLogcatCommand(primaryCmd)
        if (primaryOk) {
            return formatLogcatOutput(primaryLines, errorsOnly)
        }

        val fallbackCmd = if (errorsOnly) {
            listOf("logcat", "-d", "-v", "threadtime", "*:E")
        } else {
            listOf("logcat", "-d", "-v", "threadtime")
        }
        val (_, fallbackLines) = runLogcatCommand(fallbackCmd)
        return formatLogcatOutput(fallbackLines, errorsOnly)
    }

    private fun formatLogcatOutput(lines: List<String>, errorsOnly: Boolean): String {
        val hasRealEntries = lines.any { line ->
            line.isNotBlank() && !line.startsWith("--------- beginning of")
        }
        if (!hasRealEntries) {
            return if (errorsOnly) {
                "(no error or fatal logcat entries recorded for this process)"
            } else {
                "(no logcat lines available for this process)"
            }
        }
        return lines.joinToString("\n").trimEnd()
    }

    private fun runLogcatCommand(command: List<String>): Pair<Boolean, List<String>> {
        return runCatching {
            val process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()

            val ring = ArrayDeque<String>(512)
            var totalChars = 0
            val readerThread = Thread({
                runCatching {
                    process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line ->
                            if (ring.size >= MAX_LOGCAT_LINES) {
                                val dropped = ring.removeFirst()
                                totalChars -= dropped.length + 1
                            }
                            ring.addLast(line)
                            totalChars += line.length + 1
                            while (totalChars > MAX_LOGCAT_CHARS && ring.size > 1) {
                                val dropped = ring.removeFirst()
                                totalChars -= dropped.length + 1
                            }
                        }
                    }
                }
            }, "LogcatReader").apply {
                isDaemon = true
                start()
            }

            val finished = process.waitFor(LOGCAT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
            }
            readerThread.join(1000L)

            val succeeded = finished && runCatching { process.exitValue() == 0 }.getOrDefault(false)
            succeeded to ring.toList()
        }.getOrElse { err ->
            Log.w(TAG, "Failed to read logcat via ${command.joinToString(" ")}", err)
            false to emptyList()
        }
    }
}
