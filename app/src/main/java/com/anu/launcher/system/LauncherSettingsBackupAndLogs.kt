package com.anu.launcher.system

import android.net.Uri
import com.anu.launcher.LauncherSettingsActivity
import com.anu.launcher.shell.syncAllPinnedShortcuts

internal fun LauncherSettingsActivity.startSettingsBackupExport(includeApiKeys: Boolean) {
    pendingBackupIncludeApiKeys = includeApiKeys
    BackupAndLogFileOps.launchDocumentCreatePicker(
        launcher = backupDocumentLauncher,
        fileName = BackupAndLogFileOps.backupFileName(),
        showToast = ::showToast,
        onError = { pendingBackupIncludeApiKeys = false }
    )
}

internal fun LauncherSettingsActivity.startSettingsBackupImport() {
    BackupAndLogFileOps.launchBackupImportPicker(
        stateHolder = stateHolder,
        restoreLauncher = restoreDocumentLauncher,
        authenticate = { title, subtitle, onSuccess ->
            deviceAuthHelper.authenticate(title = title, subtitle = subtitle, onSuccess = onSuccess)
        },
        showToast = ::showToast
    )
}

internal fun LauncherSettingsActivity.startSettingsDebugLogExport() {
    pendingLogExportErrorsOnly = false
    BackupAndLogFileOps.launchDocumentCreatePicker(
        launcher = exportLogsDocumentLauncher,
        fileName = BackupAndLogFileOps.logFileName(errorsOnly = false),
        showToast = ::showToast
    )
}

internal fun LauncherSettingsActivity.startSettingsErrorLogExport() {
    pendingLogExportErrorsOnly = true
    BackupAndLogFileOps.launchDocumentCreatePicker(
        launcher = exportLogsDocumentLauncher,
        fileName = BackupAndLogFileOps.logFileName(errorsOnly = true),
        showToast = ::showToast,
        onError = { pendingLogExportErrorsOnly = false }
    )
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
    BackupAndLogFileOps.handleBackupExportResult(
        activity = this,
        uri = uri,
        includeApiKeys = includeApiKeys,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = LauncherSettingsActivity.TAG,
        logSuccess = false,
        runIoTask = ::runIoTask,
        showToast = ::showToast
    )
}

internal fun LauncherSettingsActivity.handleSettingsBackupImport(uri: Uri?) {
    BackupAndLogFileOps.handleBackupRestoreResult(
        activity = this,
        uri = uri,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = LauncherSettingsActivity.TAG,
        detailedToast = false,
        runIoTask = ::runIoTask,
        showToast = ::showToast,
        onAfterRestore = { syncAllPinnedShortcuts(applicationContext, stateHolder) }
    )
}

internal fun LauncherSettingsActivity.handleSettingsLogExport(uri: Uri?) {
    val errorsOnly = pendingLogExportErrorsOnly
    pendingLogExportErrorsOnly = false
    BackupAndLogFileOps.handleLogExportResult(
        activity = this,
        uri = uri,
        errorsOnly = errorsOnly,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = LauncherSettingsActivity.TAG,
        runIoTask = ::runIoTask,
        showToast = ::showToast
    )
}
