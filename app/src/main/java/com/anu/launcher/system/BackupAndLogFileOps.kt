package com.anu.launcher.system

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.PreparedRestoreResult
import kotlinx.coroutines.CancellationException
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import com.anu.launcher.MainActivity

internal object BackupAndLogFileOps {

    private fun openTruncatedOutputStream(contentResolver: ContentResolver, uri: Uri) =
        runCatching { contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: contentResolver.openOutputStream(uri)

    fun readUriTextBounded(
        contentResolver: ContentResolver,
        uri: Uri,
        maxBytes: Int = MainActivity.MAX_BACKUP_FILE_BYTES
    ): String {
        val stream = contentResolver.openInputStream(uri)
            ?: error("Could not read selected file")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Backup file is too large (max ${maxBytes / (1024 * 1024)} MB)")
                }
                out.write(buf, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    suspend fun exportBackupToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        includeApiKeys: Boolean
    ): Result<Int> {
        val snapshot = stateHolder.awaitLoadedSnapshot()
        return runCatching {
            val json = stateHolder.exportBackupJsonSnapshot(
                snapshot = snapshot,
                resolveProvider = { widgetId ->
                    appWidgetManager.getAppWidgetInfo(widgetId)?.provider?.flattenToString()
                },
                includeApiKeys = includeApiKeys
            )
            openTruncatedOutputStream(contentResolver, uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
            json.length
        }
    }

    suspend fun prepareRestoreFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        maxBytes: Int = MainActivity.MAX_BACKUP_FILE_BYTES
    ): Result<PreparedRestoreResult> {
        val currentSnapshot = stateHolder.awaitLoadedSnapshot()
        return runCatching {
            val rawJson = readUriTextBounded(contentResolver, uri, maxBytes)
            val installedProviders = runCatching {
                appWidgetManager.installedProviders
                    .map { it.provider.flattenToString() }
                    .toSet()
            }.getOrDefault(emptySet())
            stateHolder.prepareBackupRestore(
                rawJson = rawJson,
                currentSnapshot = currentSnapshot,
                isWidgetBound = { widgetId -> appWidgetManager.getAppWidgetInfo(widgetId) != null },
                isProviderInstalled = { comp -> comp in installedProviders }
            ).getOrThrow()
        }
    }

    suspend fun exportLogsToUri(
        appContext: Context,
        contentResolver: ContentResolver,
        uri: Uri,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        errorsOnly: Boolean
    ): Result<Unit> {
        val snapshot = stateHolder.awaitLoadedSnapshot()
        return runCatching {
            val report = DebugLogExporter.buildDebugReport(
                context = appContext,
                state = snapshot,
                appWidgetManager = appWidgetManager,
                errorsOnly = errorsOnly
            )
            openTruncatedOutputStream(contentResolver, uri)?.use { out ->
                out.write(report.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
        }
    }

    fun clearSavedLogsMessage(appContext: Context): String {
        val (crashCleared, logsCleared) = DebugLogExporter.clearSavedCrashAndErrorLogs(appContext)
        return when {
            crashCleared && logsCleared -> "Saved crash & launcher logs cleared"
            crashCleared -> "Saved crash log cleared"
            logsCleared -> "Saved launcher logs cleared"
            else -> "No saved logs to clear"
        }
    }

    fun launchDocumentCreatePicker(
        launcher: ActivityResultLauncher<String>,
        fileName: String,
        showToast: (String) -> Unit,
        onError: () -> Unit = {}
    ) {
        try {
            launcher.launch(fileName)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onError()
            showToast("Unable to open file picker")
        }
    }

    fun launchBackupImportPicker(
        stateHolder: LauncherStateHolder,
        restoreLauncher: ActivityResultLauncher<Array<String>>,
        authenticate: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit,
        showToast: (String) -> Unit
    ) {
        val openPicker = {
            try {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                showToast("Unable to open file picker")
            }
            Unit
        }
        val live = stateHolder.state
        if (live.lockedAppKeys.isNotEmpty() || live.settings.lockHiddenItemsVault) {
            authenticate(
                "Verify to Restore Backup",
                "Confirm identity before replacing locked app and vault settings",
                openPicker
            )
        } else {
            openPicker()
        }
    }

    fun handleBackupExportResult(
        activity: Activity,
        uri: Uri?,
        includeApiKeys: Boolean,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        logTag: String,
        logSuccess: Boolean,
        runIoTask: (suspend () -> Unit) -> Unit,
        showToast: (String) -> Unit
    ) {
        if (uri == null) return
        showToast("Saving backup…")
        val resolver = activity.applicationContext.contentResolver
        runIoTask {
            val res = exportBackupToUri(resolver, uri, stateHolder, appWidgetManager, includeApiKeys)
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                res.onSuccess { charCount ->
                    if (logSuccess) {
                        LauncherLogger.i(logTag, "Backup exported ($charCount chars, includeApiKeys=$includeApiKeys)")
                    }
                    showToast(
                        if (includeApiKeys) "Backup saved (API keys included)"
                        else "Backup saved (API keys excluded)"
                    )
                }.onFailure { err ->
                    LauncherLogger.e(logTag, "Backup export failed", err)
                    showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    fun handleBackupRestoreResult(
        activity: Activity,
        uri: Uri?,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        logTag: String,
        detailedToast: Boolean,
        runIoTask: (suspend () -> Unit) -> Unit,
        showToast: (String) -> Unit,
        onAfterRestore: () -> Unit = {}
    ) {
        if (uri == null) return
        showToast("Restoring backup…")
        val resolver = activity.applicationContext.contentResolver
        runIoTask {
            val prepareResult = prepareRestoreFromUri(resolver, uri, stateHolder, appWidgetManager)
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                prepareResult.onSuccess { prepared ->
                    val summary = stateHolder.applyPreparedRestore(prepared)
                    onAfterRestore()
                    if (detailedToast) {
                        LauncherLogger.i(
                            logTag,
                            "Backup restored: pages=${summary.pageCount} folders=${summary.folderCount} needRebind=${summary.widgetsNeedRebind} skipped=${summary.skippedUnavailableWidgets}"
                        )
                        val notes = buildList {
                            if (summary.widgetsNeedRebind > 0) add("${summary.widgetsNeedRebind} widget(s) ready to tap-to-restore")
                            if (summary.skippedUnavailableWidgets > 0) add("${summary.skippedUnavailableWidgets} unavailable widget(s) skipped")
                        }
                        val suffix = if (notes.isEmpty()) "" else " (${notes.joinToString(", ")})"
                        showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)$suffix")
                    } else {
                        showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)")
                    }
                }.onFailure { err ->
                    LauncherLogger.e(logTag, "Backup restore failed", err)
                    showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
                }
            }
        }
    }

    fun handleLogExportResult(
        activity: Activity,
        uri: Uri?,
        errorsOnly: Boolean,
        stateHolder: LauncherStateHolder,
        appWidgetManager: AppWidgetManager,
        logTag: String,
        runIoTask: (suspend () -> Unit) -> Unit,
        showToast: (String) -> Unit
    ) {
        if (uri == null) return
        showToast(if (errorsOnly) "Exporting error logs…" else "Exporting debug logs…")
        val appCtx = activity.applicationContext
        runIoTask {
            val res = exportLogsToUri(appCtx, appCtx.contentResolver, uri, stateHolder, appWidgetManager, errorsOnly)
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                res.onSuccess {
                    showToast(if (errorsOnly) "Error logs saved" else "Debug logs saved")
                }.onFailure { err ->
                    LauncherLogger.e(logTag, "Log export failed (errorsOnly=$errorsOnly)", err)
                    showToast("Log export failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    fun backupFileName(): String =
        "minimal-launcher-backup-${MainActivity.BACKUP_STAMP_FORMATTER.format(LocalDateTime.now())}.json"

    fun logFileName(errorsOnly: Boolean): String {
        val prefix = if (errorsOnly) "minimal-launcher-errors" else "minimal-launcher-logs"
        return "$prefix-${MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())}.txt"
    }
}
