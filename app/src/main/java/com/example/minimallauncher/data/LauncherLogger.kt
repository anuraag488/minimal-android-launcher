package com.example.minimallauncher.data

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/**
 * Lightweight persistent error/warning logger that writes to both Android Logcat and a
 * rolling on-disk file (`filesDir/launcher_errors.log`) so caught failures survive process
 * restarts and PID changes.
 */
object LauncherLogger {

    private const val ERROR_LOG_FILE_NAME = "launcher_errors.log"
    private const val MAX_FILE_BYTES = 256 * 1024
    private const val TRIM_TO_BYTES = 160 * 1024
    private const val NEWLINE_BYTE: Byte = 10

    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS z")
    private val fileLock = Any()
    private val writerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LauncherErrorLogWriter").apply { isDaemon = true }
    }

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
        enqueueWrite("E", tag, message, throwable)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(tag, message, throwable)
        } else {
            Log.w(tag, message)
        }
        enqueueWrite("W", tag, message, throwable)
    }

    fun hasSavedErrorLog(context: Context): Boolean {
        init(context)
        val file = logFile(context)
        synchronized(fileLock) {
            return file.exists() && file.length() > 0L
        }
    }

    fun readErrorLog(context: Context): String {
        init(context)
        val file = logFile(context)
        synchronized(fileLock) {
            if (!file.exists() || file.length() <= 0L) return ""
            return runCatching { file.readText(Charsets.UTF_8).trimEnd() }
                .getOrElse { "(failed to read error log: ${it.message})" }
        }
    }

    fun clearErrorLog(context: Context): Boolean {
        init(context)
        val file = logFile(context)
        synchronized(fileLock) {
            if (!file.exists()) return false
            return runCatching { file.delete() }.getOrDefault(false)
        }
    }

    private fun logFile(context: Context): File =
        File(context.applicationContext.filesDir, ERROR_LOG_FILE_NAME)

    private fun enqueueWrite(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?
    ) {
        val ctx = appContext ?: return
        val timestamp = runCatching { timeFormatter.format(ZonedDateTime.now()) }.getOrDefault("")
        val pid = Process.myPid()
        val entry = buildString {
            append(timestamp)
            append(" | PID ")
            append(pid)
            append(" | ")
            append(level)
            append('/')
            append(tag)
            append(": ")
            appendLine(message)
            if (throwable != null) {
                appendLine(Log.getStackTraceString(throwable).trimEnd())
            }
        }
        runCatching {
            writerExecutor.execute {
                writeEntryLocked(logFile(ctx), entry)
            }
        }
    }

    private fun writeEntryLocked(file: File, entry: String) {
        synchronized(fileLock) {
            runCatching {
                file.appendText(entry, Charsets.UTF_8)
                if (file.length() > MAX_FILE_BYTES) {
                    val bytes = file.readBytes()
                    if (bytes.size > TRIM_TO_BYTES) {
                        var start = bytes.size - TRIM_TO_BYTES
                        while (start < bytes.size && bytes[start] != NEWLINE_BYTE) {
                            start++
                        }
                        val sliceStart = if (start + 1 < bytes.size) start + 1 else (bytes.size - TRIM_TO_BYTES)
                        file.writeBytes(bytes.copyOfRange(sliceStart, bytes.size))
                    }
                }
            }
        }
    }
}
