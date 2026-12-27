package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.PreparedRestoreResult
import java.io.ByteArrayOutputStream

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
}
