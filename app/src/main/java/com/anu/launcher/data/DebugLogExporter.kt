package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.runQuietly

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Process
import android.util.Log
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherState
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import androidx.profileinstaller.ProfileVerifier

object DebugLogExporter {

    private const val TAG = "DebugLogExporter"
    private const val CRASH_FILE_NAME = LauncherLogger.CRASH_LOG_FILE_NAME
    private const val MAX_LOGCAT_LINES = 4000
    private const val MAX_LOGCAT_CHARS = 1_200_000
    private const val LOGCAT_TIMEOUT_SECONDS = 4L
    private const val MAX_EXIT_REASONS = 10
    private const val MAX_EXIT_TRACE_LINES = 30
    private const val MAX_EXIT_TRACE_CHARS = 3_000

    private val TIMESTAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
    private val crashHandlerInstalled = AtomicBoolean(false)

    fun installCrashHandler(context: Context) {
        LauncherLogger.init(context)
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runQuietly {
                val stamp = TIMESTAMP_FORMATTER.format(ZonedDateTime.now())
                @Suppress("DEPRECATION")
                val threadId = thread.id
                val crashText = buildString {
                    appendLine("Timestamp: $stamp")
                    appendLine("Thread: ${thread.name} (id=$threadId)")
                    appendLine("PID: ${Process.myPid()}")
                    appendLine()
                    appendLine(LauncherLogger.redactSecretsPreservingNewlines(Log.getStackTraceString(throwable)))
                }
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(crashText, Charsets.UTF_8)
                LauncherLogger.flush(350L)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun hasSavedCrashLog(context: Context): Boolean {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        return file.exists() && file.length() > 0L
    }

    fun readSavedCrashLog(context: Context): String {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.exists() || file.length() <= 0L) return ""
        return runCatching { file.readText(Charsets.UTF_8).trimEnd() }.getOrDefault("")
    }


    private fun clearSavedCrashLog(context: Context): Boolean {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.exists()) return false
        return runCatching { file.delete() }.getOrDefault(false)
    }

    fun clearSavedCrashAndErrorLogs(context: Context): Pair<Boolean, Boolean> {
        val crashCleared = clearSavedCrashLog(context)
        val logsCleared = LauncherLogger.clearAllLogs(context)
        return crashCleared to logsCleared
    }

    fun buildDebugReport(
        context: Context,
        state: LauncherState,
        appWidgetManager: AppWidgetManager?,
        errorsOnly: Boolean = false
    ): String {
        val appContext = context.applicationContext
        val now = TIMESTAMP_FORMATTER.format(ZonedDateTime.now())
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
        val builtinWidgets = state.pages.flatMap { it.items }.filterIsInstance<HomeItem.BuiltinWidget>()
        val folderWidgets = state.folders.values.flatMap { it.widgets }
        val settings = state.settings

        return buildString(if (errorsOnly) 24 * 1024 else 64 * 1024) {
            appendLine(
                if (errorsOnly) "=== Minimal Launcher Error Log Report ==="
                else "=== Minimal Launcher Debug Report ==="
            )
            appendLine("Exported: $now")
            appendLine("Package: $pkgName")
            appendLine("Version: $versionName ($versionCode)")
            appendLine("PID: ${Process.myPid()} | UID: ${Process.myUid()}")
            val scopeLabel = if (errorsOnly) {
                "Errors & Fatal (*:E) + Crash Log + Persistent Error Log + Exit Reasons"
            } else {
                "All Process Logs + Recent Launcher Events + Crash Log + Persistent Error Log + Exit Reasons"
            }
            appendLine("Scope: $scopeLabel")
            appendLine()

            appendLine("=== Device & OS ===")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Brand: ${Build.BRAND}")
            appendLine("Model: ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Security patch: ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Build display: ${Build.DISPLAY}")
            appendLine("Screen: ${cfg.screenWidthDp}x${cfg.screenHeightDp}dp (${dm.widthPixels}x${dm.heightPixels}px, density=${dm.density})")
            appendLine("System night mode: $nightMode")
            appendLine("Baseline Profile: ${resolveBaselineProfileStatus()}")
            appendLine()

            appendLine("=== Launcher State Summary ===")
            appendLine("Pages: ${state.pages.size} (primaryIndex=${state.safePrimaryPageIndex})")
            appendLine("Total Home items: ${state.pages.sumOf { it.items.size }}")
            appendLine("Folders: ${state.folders.size} (inDrawer=${state.drawerFolderIds.size})")
            appendLine("Pinned shortcuts: ${state.pinnedShortcuts.size} (inDrawer=${state.drawerShortcutIds.size})")
            appendLine("Cached contacts: ${state.cachedContacts.size} (inDrawer=${state.drawerContactLookupKeys.size})")
            appendLine("Notification rules: ${state.notificationRules.size} (enabled=${state.notificationRules.count { it.enabled }})")
            appendLine("Widgets: home=${homeWidgets.size}, builtin=${builtinWidgets.size}, folder=${folderWidgets.size}")
            if (homeWidgets.isNotEmpty() || builtinWidgets.isNotEmpty() || folderWidgets.isNotEmpty()) {
                homeWidgets.forEach { w ->
                    val bound = appWidgetManager?.getAppWidgetInfo(w.appWidgetId) != null
                    appendLine("  Home widget id=${w.appWidgetId} bound=$bound bounds=${FreeformConfig.formatBoundsSummary(w.freeform)} pin=${w.pinMode.storageKey} provider=${w.providerComponent ?: "unknown"}")
                }
                builtinWidgets.forEach { bw ->
                    appendLine("  Builtin widget type=${bw.type.name.lowercase()} bounds=${FreeformConfig.formatBoundsSummary(bw.freeform)} pin=${bw.pinMode.storageKey}")
                }
                folderWidgets.forEach { fw ->
                    val bound = appWidgetManager?.getAppWidgetInfo(fw.appWidgetId) != null
                    appendLine("  Folder widget id=${fw.appWidgetId} bound=$bound heightDp=${fw.heightDp} provider=${fw.providerComponent ?: "unknown"}")
                }
            }
            appendLine()

            appendLine("=== Settings Snapshot (Secrets Redacted) ===")
            appendLine("Theme: mode=${settings.themeMode.storageKey}, accent=${settings.themeAccent.storageKey}, style=${settings.themeSchemeStyle.storageKey}, swatchIdx=${settings.wallpaperSwatchIndex}, contrast=${settings.themeContrast.storageKey}, surfaceTint=${settings.themeSurfaceTint.storageKey}, motion=${settings.themeMotionStyle.storageKey}, transitionMs=${settings.transitionDurationMs}, font=${settings.themeFontStyle.storageKey}, textScale=${settings.themeTextScalePercent}%, transparent=${settings.transparentSurfaces}, amoledDark=${settings.useAmoledInDarkMode}, opacityL=${settings.resolvedSurfaceOpacityPercent(false)}%, opacityD=${settings.resolvedSurfaceOpacityPercent(true)}%, overridesL=${settings.lightThemeAdjustments.overrideCount}, overridesD=${settings.darkThemeAdjustments.overrideCount}, blur=${settings.glassBlurRadiusDp}dp, widgetBlur=${settings.widgetBlurEnabled}(${settings.widgetBlurRadiusDp}dp, vibrancy=${settings.widgetBlurVibrancyPercent}%, grain=${settings.widgetBlurGrainEnabled})")
            appendLine("Canvas: freeformSnap=${settings.freeformSnapDp}dp, guides=${settings.freeformShowGuides}, resetViewOnReturn=${settings.resetViewOnReturnToLauncher}, searchCols=${settings.drawerColumns}")
            appendLine("Search: searchPos=${settings.drawerSearchBarPosition.storageKey}, keyboard=${settings.drawerKeyboardMode.storageKey}, oneHanded=${settings.drawerOneHandedEnabled}(${settings.drawerOneHandedHeightPercent}%, expandOnScroll=${settings.drawerOneHandedExpandOnScroll}), azPadWidth=${settings.drawerAzPadWidthPercent}%")
            appendLine("Folders: sections=${settings.showFolderSections}, frequentSections=${settings.showFrequentFolderSections}")
            appendLine("Gestures: doubleTap=${settings.doubleTapHomeAction.storageKey}, swipeUp=${settings.swipeUpHomeAction.storageKey}, swipeDown=${settings.swipeDownHomeAction.storageKey}, drawerSwipeClose=${settings.drawerSwipeDownToClose}")
            appendLine("Icons: size=${settings.iconSizePercent}%, shape=${settings.iconShape.storageKey}, normalizeSizes=${settings.normalizeIconSizes}, reshapeLegacy=${settings.reshapeLegacyIcons}, widgetPaddingDp=${settings.widgetPaddingDp}dp")
            appendLine("Weather: enabled=${settings.showWeatherWidget}, provider=${settings.weatherProvider.storageKey}, apiKey=${if (settings.activeWeatherApiKey.isBlank()) "<empty>" else "<set>"}, manualLocation=${if (settings.weatherManualLocation.isBlank()) "<empty>" else "<set>"}, intervalMin=${settings.weatherUpdateIntervalMinutes}")
            appendLine("Diagnostics: verboseDebugLogging=${settings.enableDebugLogging}")
            appendLine()

            appendLine("=== Recent Process Exit Reasons (OS Kills / ANRs / Crashes) ===")
            appendLine(collectHistoricalExitReasons(appContext))
            appendLine()

            appendLine("=== Previous Uncaught Crash ===")
            val crashFile = File(appContext.filesDir, CRASH_FILE_NAME)
            if (crashFile.exists() && crashFile.length() > 0L) {
                appendLine(runCatching { crashFile.readText(Charsets.UTF_8).trimEnd() }.getOrElse { "(failed to read crash file: ${it.message})" })
            } else {
                appendLine("(none recorded)")
            }
            appendLine()

            appendLine("=== Persistent Launcher Error Log (Survives Restarts) ===")
            val persistedErrors = LauncherLogger.readErrorLog(appContext)
            appendLine(if (persistedErrors.isNotBlank()) persistedErrors else "(none recorded)")
            appendLine()

            if (!errorsOnly) {
                appendLine("=== Persistent Verbose Debug Log (Survives Restarts) ===")
                val persistedDebug = LauncherLogger.readDebugLog(appContext)
                appendLine(
                    when {
                        persistedDebug.isNotBlank() -> persistedDebug
                        !settings.enableDebugLogging -> "(verbose debug logging is off — enable it to persist debug & info logs)"
                        else -> "(none recorded)"
                    }
                )
                appendLine()

                appendLine("=== Recent Launcher Events (In-Memory Ring Buffer) ===")
                val recentEvents = LauncherLogger.readRecentEvents()
                appendLine(
                    when {
                        recentEvents.isNotBlank() -> recentEvents
                        !settings.enableDebugLogging -> "(verbose debug logging is off — only warnings/errors are recorded)"
                        else -> "(none recorded)"
                    }
                )
                appendLine()
            }

            val pid = Process.myPid()
            appendLine(
                if (errorsOnly) "=== Process Error Logcat (PID $pid, E/F only) ==="
                else "=== Process Logcat (PID $pid) ==="
            )
            appendLine(collectOwnProcessLogcat(pid, errorsOnly))
        }
    }

    private fun collectHistoricalExitReasons(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "(requires Android 11+)"
        }
        return runCatching {
            val am = context.getSystemService(ActivityManager::class.java)
                ?: return@runCatching "(ActivityManager unavailable)"
            val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXIT_REASONS)
            if (exits.isEmpty()) {
                return@runCatching "(no historical process exits recorded)"
            }
            val zone = ZoneId.systemDefault()
            buildString {
                exits.forEachIndexed { idx, info ->
                    val ts = TIMESTAMP_FORMATTER.format(Instant.ofEpochMilli(info.timestamp).atZone(zone))
                    val reason = exitReasonName(info.reason)
                    val importance = importanceName(info.importance)
                    val pssMb = String.format(Locale.US, "%.1fMB", info.pss / 1024.0)
                    val rssMb = String.format(Locale.US, "%.1fMB", info.rss / 1024.0)
                    append("#${idx + 1} [$ts] pid=${info.pid} reason=$reason status=${info.status} importance=$importance pss=$pssMb rss=$rssMb")
                    val desc = info.description?.trim()
                    if (!desc.isNullOrEmpty()) {
                        append(" desc=\"$desc\"")
                    }
                    appendLine()
                    if (
                        info.reason == ApplicationExitInfo.REASON_ANR ||
                        info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
                    ) {
                        val excerpt = readExitTraceExcerpt(info)
                        if (excerpt.isNotBlank()) {
                            appendLine("  --- trace excerpt ---")
                            excerpt.lines().forEach { line ->
                                appendLine("  $line")
                            }
                        }
                    }
                }
            }.trimEnd()
        }.getOrElse { err ->
            "(failed to query exit reasons: ${err.message})"
        }
    }

    private fun readExitTraceExcerpt(info: ApplicationExitInfo): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return ""
        return runCatching {
            info.traceInputStream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val out = StringBuilder()
                var lines = 0
                while (lines < MAX_EXIT_TRACE_LINES && out.length < MAX_EXIT_TRACE_CHARS) {
                    val line = reader.readLine() ?: break
                    out.appendLine(line)
                    lines++
                }
                out.toString().trimEnd()
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun exitReasonName(reason: Int): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return reason.toString()
        return when (reason) {
            ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
            ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
            ApplicationExitInfo.REASON_CRASH -> "CRASH"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
            ApplicationExitInfo.REASON_ANR -> "ANR"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
            ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
            ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
            ApplicationExitInfo.REASON_OTHER -> "OTHER"
            else -> when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    reason == ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    reason == ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
                else -> "UNKNOWN($reason)"
            }
        }
    }

    private fun importanceName(importance: Int): String = when (importance) {
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "FOREGROUND"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "FG_SERVICE"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_TOP_SLEEPING -> "TOP_SLEEPING"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "VISIBLE"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "PERCEPTIBLE"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CANT_SAVE_STATE -> "CANT_SAVE_STATE"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "SERVICE"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "CACHED"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> "GONE"
        else -> importance.toString()
    }

    private fun resolveBaselineProfileStatus(): String {
        return runCatching {
            val status = ProfileVerifier.getCompilationStatusAsync().get(400L, TimeUnit.MILLISECONDS)
            val code = status.profileInstallResultCode
            val label = when (code) {
                ProfileVerifier.CompilationStatus.RESULT_CODE_COMPILED_WITH_PROFILE -> "COMPILED_WITH_PROFILE"
                ProfileVerifier.CompilationStatus.RESULT_CODE_PROFILE_ENQUEUED_FOR_COMPILATION -> "ENQUEUED_FOR_COMPILATION"
                ProfileVerifier.CompilationStatus.RESULT_CODE_NO_PROFILE_INSTALLED -> "NO_PROFILE"
                ProfileVerifier.CompilationStatus.RESULT_CODE_ERROR_NO_PROFILE_EMBEDDED -> "ERROR_NO_PROFILE_EMBEDDED"
                ProfileVerifier.CompilationStatus.RESULT_CODE_ERROR_UNSUPPORTED_API_VERSION -> "UNSUPPORTED_API_VERSION"
                ProfileVerifier.CompilationStatus.RESULT_CODE_ERROR_PACKAGE_NAME_DOES_NOT_EXIST -> "ERROR_PACKAGE_NOT_FOUND"
                ProfileVerifier.CompilationStatus.RESULT_CODE_ERROR_CANT_WRITE_PROFILE_VERIFICATION_RESULT_CACHE_FILE -> "ERROR_CACHE_WRITE_FAILED"
                else -> "CODE_$code"
            }
            "$label (compiled=${status.isCompiledWithProfile}, hasRef=${status.hasProfileEnqueuedForCompilation()})"
        }.getOrElse { err ->
            "UNAVAILABLE (${err.javaClass.simpleName})"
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
        val pidPattern = Regex("^\\S+\\s+\\S+\\s+$pid\\s+")
        val ownLines = fallbackLines.filter { line ->
            line.startsWith("--------- beginning of") || pidPattern.containsMatchIn(line)
        }
        return formatLogcatOutput(ownLines, errorsOnly)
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

            val ringLock = Any()
            val ring = ArrayDeque<String>(512)
            var totalChars = 0
            val readerThread = Thread({
                runQuietly {
                    process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line ->
                            synchronized(ringLock) {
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
                }
            }, "LogcatReader").apply {
                isDaemon = true
                start()
            }

            val finished: Boolean
            val succeeded: Boolean
            try {
                finished = process.waitFor(LOGCAT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    runQuietly { process.inputStream.close() }
                }
                readerThread.join(1000L)
                succeeded = finished && runCatching { process.exitValue() == 0 }.getOrDefault(false)
            } finally {
                runQuietly { process.outputStream.close() }
                runQuietly { process.inputStream.close() }
                runQuietly { process.errorStream.close() }
            }
            val snapshot = synchronized(ringLock) { ring.toList() }
            succeeded to snapshot
        }.getOrElse { err ->
            LauncherLogger.w(TAG, "Failed to read logcat via ${command.joinToString(" ")}", err)
            false to emptyList()
        }
    }
}


