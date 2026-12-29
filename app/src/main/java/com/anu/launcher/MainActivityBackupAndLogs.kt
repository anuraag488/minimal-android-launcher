package com.anu.launcher

import android.net.Uri
import com.anu.launcher.core.LauncherLogger
import java.time.LocalDateTime

internal fun MainActivity.handleBackupDocumentResult(uri: Uri?) {
    val includeApiKeys = pendingBackupIncludeApiKeys
    pendingBackupIncludeApiKeys = false
    if (uri == null) return
    showToast("Saving backup…")
    val resolver = applicationContext.contentResolver
    runIoTask {
        val exportResult = BackupAndLogFileOps.exportBackupToUri(
            contentResolver = resolver,
            uri = uri,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager,
            includeApiKeys = includeApiKeys
        )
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
    val resolver = applicationContext.contentResolver
    runIoTask {
        val prepareResult = BackupAndLogFileOps.prepareRestoreFromUri(
            contentResolver = resolver,
            uri = uri,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager
        )
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            prepareResult.onSuccess { prepared ->
                val summary = stateHolder.applyPreparedRestore(prepared)
                syncAllPinnedShortcuts(applicationContext, stateHolder)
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
    val appCtx = applicationContext
    runIoTask {
        val result = BackupAndLogFileOps.exportLogsToUri(
            appContext = appCtx,
            contentResolver = appCtx.contentResolver,
            uri = uri,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager,
            errorsOnly = errorsOnly
        )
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
    try {
        backupDocumentLauncher.launch("minimal-launcher-backup-$stamp.json")
    } catch (t: Throwable) {
        if (t is kotlin.coroutines.cancellation.CancellationException) throw t
        pendingBackupIncludeApiKeys = false
        showToast("Unable to open file picker")
    }
}

internal fun MainActivity.startBackupImport() {
    val launchPicker = {
        try {
            restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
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
    try {
        exportLogsDocumentLauncher.launch("minimal-launcher-logs-$stamp.txt")
    } catch (t: Throwable) {
        if (t is kotlin.coroutines.cancellation.CancellationException) throw t
        showToast("Unable to open file picker")
    }
}
