package com.anu.launcher

import android.net.Uri
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherLogger
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime

internal fun MainActivity.readUriTextBounded(uri: Uri, maxBytes: Int): String {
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

internal fun MainActivity.handleBackupDocumentResult(uri: Uri?) {
    val includeApiKeys = pendingBackupIncludeApiKeys
    pendingBackupIncludeApiKeys = false
    if (uri == null) return
    showToast("Saving backup…")
    runIoTask {
        val stateSnapshot = stateHolder.awaitLoadedSnapshot()
        val exportResult = runCatching {
            val json = stateHolder.exportBackupJsonSnapshot(
                snapshot = stateSnapshot,
                resolveProvider = { widgetId ->
                    appWidgetManager.getAppWidgetInfo(widgetId)?.provider?.flattenToString()
                },
                includeApiKeys = includeApiKeys
            )
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
            json.length
        }
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            exportResult.onSuccess { charCount ->
                LauncherLogger.i(MainActivity.ERROR_TAG, "Backup exported ($charCount chars, includeApiKeys=$includeApiKeys)")
                showToast(
                    if (includeApiKeys) "Backup saved (API keys included)"
                    else "Backup saved (API keys excluded)"
                )
            }.onFailure { err ->
                LauncherLogger.e(MainActivity.ERROR_TAG, "Backup export failed", err)
                showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }
}

internal fun MainActivity.handleRestoreDocumentResult(uri: Uri?) {
    if (uri == null) return
    showToast("Restoring backup…")
    runIoTask {
        val currentSnapshot = stateHolder.awaitLoadedSnapshot()
        val prepareResult = runCatching {
            val rawJson = readUriTextBounded(uri, MainActivity.MAX_BACKUP_FILE_BYTES)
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
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            prepareResult.onSuccess { prepared ->
                val summary = stateHolder.applyPreparedRestore(prepared)
                LauncherLogger.i(
                    MainActivity.ERROR_TAG,
                    "Backup restored: pages=${summary.pageCount} folders=${summary.folderCount} needRebind=${summary.widgetsNeedRebind} skipped=${summary.skippedUnavailableWidgets}"
                )
                val notes = buildList {
                    if (summary.widgetsNeedRebind > 0) {
                        add("${summary.widgetsNeedRebind} widget(s) ready to tap-to-restore")
                    }
                    if (summary.skippedUnavailableWidgets > 0) {
                        add("${summary.skippedUnavailableWidgets} unavailable widget(s) skipped")
                    }
                }
                val suffix = if (notes.isEmpty()) "" else " (${notes.joinToString(", ")})"
                showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)$suffix")
            }.onFailure { err ->
                LauncherLogger.e(MainActivity.ERROR_TAG, "Backup restore failed", err)
                showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
            }
        }
    }
}

internal fun MainActivity.handleExportLogsDocumentResult(uri: Uri?) {
    val errorsOnly = pendingLogExportErrorsOnly
    pendingLogExportErrorsOnly = false
    if (uri == null) return
    showToast(if (errorsOnly) "Exporting error logs…" else "Exporting debug logs…")
    runIoTask {
        val stateSnapshot = stateHolder.awaitLoadedSnapshot()
        val result = runCatching {
            val report = DebugLogExporter.buildDebugReport(
                context = this,
                state = stateSnapshot,
                appWidgetManager = appWidgetManager,
                errorsOnly = errorsOnly
            )
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(report.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
        }
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            result.onSuccess {
                showToast(if (errorsOnly) "Error logs saved" else "Debug logs saved")
            }.onFailure { err ->
                LauncherLogger.e(MainActivity.ERROR_TAG, "Log export failed (errorsOnly=$errorsOnly)", err)
                showToast("Log export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }
}

internal fun MainActivity.startBackupExport(includeApiKeys: Boolean = false) {
    pendingBackupIncludeApiKeys = includeApiKeys
    val stamp = MainActivity.BACKUP_STAMP_FORMATTER.format(LocalDateTime.now())
    runCatching {
        backupDocumentLauncher.launch("minimal-launcher-backup-$stamp.json")
    }.onFailure {
        pendingBackupIncludeApiKeys = false
        showToast("Unable to open file picker")
    }
}

internal fun MainActivity.startBackupImport() {
    val launchPicker = {
        runCatching {
            restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }.onFailure {
            showToast("Unable to open file picker")
        }
        Unit
    }
    val live = stateHolder.state
    if (live.lockedAppKeys.isNotEmpty() || live.settings.lockHiddenItemsVault) {
        authenticateDeviceUser(
            title = "Verify to Restore Backup",
            subtitle = "Confirm identity before replacing locked app and vault settings",
            onSuccess = launchPicker
        )
    } else {
        launchPicker()
    }
}

internal fun MainActivity.startDebugLogExport() {
    pendingLogExportErrorsOnly = false
    val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
    runCatching {
        exportLogsDocumentLauncher.launch("minimal-launcher-logs-$stamp.txt")
    }.onFailure {
        showToast("Unable to open file picker")
    }
}

internal fun MainActivity.startErrorLogExport() {
    pendingLogExportErrorsOnly = true
    val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
    runCatching {
        exportLogsDocumentLauncher.launch("minimal-launcher-errors-$stamp.txt")
    }.onFailure {
        pendingLogExportErrorsOnly = false
        showToast("Unable to open file picker")
    }
}

internal fun MainActivity.clearSavedCrashLog() {
    val appCtx = applicationContext
    runIoTask {
        val (crashCleared, logsCleared) = DebugLogExporter.clearSavedCrashAndErrorLogs(appCtx)
        val msg = when {
            crashCleared && logsCleared -> "Saved crash & launcher logs cleared"
            crashCleared -> "Saved crash log cleared"
            logsCleared -> "Saved launcher logs cleared"
            else -> "No saved logs to clear"
        }
        runOnUiThread {
            if (!isDestroyed && !isFinishing) {
                showToast(msg)
            }
        }
    }
}
