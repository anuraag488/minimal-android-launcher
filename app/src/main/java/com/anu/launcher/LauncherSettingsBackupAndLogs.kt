package com.anu.launcher

import android.net.Uri
import com.anu.launcher.core.LauncherLogger
import java.time.LocalDateTime

internal fun LauncherSettingsActivity.startSettingsBackupExport(includeApiKeys: Boolean) {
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

internal fun LauncherSettingsActivity.startSettingsBackupImport() {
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
        deviceAuthHelper.authenticate(
            title = "Verify to Restore Backup",
            subtitle = "Confirm identity before replacing locked app and vault settings",
            onSuccess = launchPicker
        )
    } else {
        launchPicker()
    }
}

internal fun LauncherSettingsActivity.startSettingsDebugLogExport() {
    pendingLogExportErrorsOnly = false
    val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
    try {
        exportLogsDocumentLauncher.launch("minimal-launcher-logs-$stamp.txt")
    } catch (t: Throwable) {
        if (t is kotlin.coroutines.cancellation.CancellationException) throw t
        showToast("Unable to open file picker")
    }
}

internal fun LauncherSettingsActivity.startSettingsErrorLogExport() {
    pendingLogExportErrorsOnly = true
    val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
    try {
        exportLogsDocumentLauncher.launch("minimal-launcher-errors-$stamp.txt")
    } catch (t: Throwable) {
        if (t is kotlin.coroutines.cancellation.CancellationException) throw t
        pendingLogExportErrorsOnly = false
        showToast("Unable to open file picker")
    }
}

internal fun LauncherSettingsActivity.clearSettingsSavedLogs() {
    val appCtx = applicationContext
    runIoTask {
        val msg = BackupAndLogFileOps.clearSavedLogsMessage(appCtx)
        runOnUiThread {
            if (!isDestroyed && !isFinishing) showToast(msg)
        }
    }
}

internal fun LauncherSettingsActivity.handleSettingsBackupExport(uri: Uri?) {
    val includeApiKeys = pendingBackupIncludeApiKeys
    pendingBackupIncludeApiKeys = false
    if (uri == null) return
    showToast("Saving backup…")
    val resolver = applicationContext.contentResolver
    runIoTask {
        val res = BackupAndLogFileOps.exportBackupToUri(
            contentResolver = resolver,
            uri = uri,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager,
            includeApiKeys = includeApiKeys
        )
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            res.onSuccess {
                showToast(
                    if (includeApiKeys) "Backup saved (API keys included)"
                    else "Backup saved (API keys excluded)"
                )
            }.onFailure { err ->
                LauncherLogger.e(LauncherSettingsActivity.TAG, "Backup export failed", err)
                showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }
}

internal fun LauncherSettingsActivity.handleSettingsBackupImport(uri: Uri?) {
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
                showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)")
            }.onFailure { err ->
                LauncherLogger.e(LauncherSettingsActivity.TAG, "Backup restore failed", err)
                showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
            }
        }
    }
}

internal fun LauncherSettingsActivity.handleSettingsLogExport(uri: Uri?) {
    val errorsOnly = pendingLogExportErrorsOnly
    pendingLogExportErrorsOnly = false
    if (uri == null) return
    showToast(if (errorsOnly) "Exporting error logs…" else "Exporting debug logs…")
    val appCtx = applicationContext
    runIoTask {
        val res = BackupAndLogFileOps.exportLogsToUri(
            appContext = appCtx,
            contentResolver = appCtx.contentResolver,
            uri = uri,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager,
            errorsOnly = errorsOnly
        )
        runOnUiThread {
            if (isDestroyed || isFinishing) return@runOnUiThread
            res.onSuccess {
                showToast(if (errorsOnly) "Error logs saved" else "Debug logs saved")
            }.onFailure { err ->
                LauncherLogger.e(LauncherSettingsActivity.TAG, "Log export failed", err)
                showToast("Log export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }
}
