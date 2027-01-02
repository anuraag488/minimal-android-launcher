package com.anu.launcher.system

import android.net.Uri
import com.anu.launcher.MainActivity
import com.anu.launcher.shell.syncAllPinnedShortcuts

internal fun MainActivity.handleBackupDocumentResult(uri: Uri?) {
    val includeApiKeys = pendingBackupIncludeApiKeys
    pendingBackupIncludeApiKeys = false
    BackupAndLogFileOps.handleBackupExportResult(
        activity = this,
        uri = uri,
        includeApiKeys = includeApiKeys,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = MainActivity.ERROR_TAG,
        logSuccess = true,
        runIoTask = ::runIoTask,
        showToast = ::showToast
    )
}

internal fun MainActivity.handleRestoreDocumentResult(uri: Uri?) {
    BackupAndLogFileOps.handleBackupRestoreResult(
        activity = this,
        uri = uri,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = MainActivity.ERROR_TAG,
        detailedToast = true,
        runIoTask = ::runIoTask,
        showToast = ::showToast,
        onAfterRestore = { syncAllPinnedShortcuts(applicationContext, stateHolder) }
    )
}

internal fun MainActivity.handleExportLogsDocumentResult(uri: Uri?) {
    val errorsOnly = pendingLogExportErrorsOnly
    pendingLogExportErrorsOnly = false
    BackupAndLogFileOps.handleLogExportResult(
        activity = this,
        uri = uri,
        errorsOnly = errorsOnly,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        logTag = MainActivity.ERROR_TAG,
        runIoTask = ::runIoTask,
        showToast = ::showToast
    )
}

internal fun MainActivity.startBackupExport(includeApiKeys: Boolean = false) {
    pendingBackupIncludeApiKeys = includeApiKeys
    BackupAndLogFileOps.launchDocumentCreatePicker(
        launcher = backupDocumentLauncher,
        fileName = BackupAndLogFileOps.backupFileName(),
        showToast = ::showToast,
        onError = { pendingBackupIncludeApiKeys = false }
    )
}

internal fun MainActivity.startBackupImport() {
    BackupAndLogFileOps.launchBackupImportPicker(
        stateHolder = stateHolder,
        restoreLauncher = restoreDocumentLauncher,
        authenticate = ::authenticateDeviceUser,
        showToast = ::showToast
    )
}

internal fun MainActivity.startDebugLogExport() {
    pendingLogExportErrorsOnly = false
    BackupAndLogFileOps.launchDocumentCreatePicker(
        launcher = exportLogsDocumentLauncher,
        fileName = BackupAndLogFileOps.logFileName(errorsOnly = false),
        showToast = ::showToast
    )
}
