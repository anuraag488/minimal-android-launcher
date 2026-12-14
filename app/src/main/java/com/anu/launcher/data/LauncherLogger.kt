package com.anu.launcher.data

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.concurrent.Executors

/**
 * Lightweight launcher logger:
 * - Writes warnings/errors to both Android Logcat and a rolling on-disk file
 *   (`filesDir/launcher_errors.log`) so caught failures survive process restarts.
 * - Captures debug/info/warning/error events in a bounded in-memory ring buffer
 *   (zero disk I/O) included in full debug log exports.
 */
object LauncherLogger {

    private const val ERROR_LOG_FILE_NAME = "launcher_errors.log"
    private const val MAX_FILE_BYTES = 256 * 1024
    private const val TRIM_TO_BYTES = 160 * 1024
    private const val NEWLINE_BYTE: Byte = 10

    private const val MAX_MEMORY_EVENTS = 400
    private const val MAX_MEMORY_CHARS = 96 * 1024

    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS z")
    private val fileLock = Any()
    private val memoryLock = Any()
    private val recentEvents = ArrayDeque<String>(MAX_MEMORY_EVENTS)
    private var recentEventsChars = 0

    private val writerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LauncherErrorLogWriter").apply { isDaemon = true }
    }

    @Volatile
    private var appContext: Context? = null

    /**
     * When true, d() and i() events are recorded in the in-memory ring buffer and echoed to Android Logcat.
     * Kept false by default so only warnings, errors, and crashes are captured unless verbose logging is enabled.
     */
    @Volatile
    var mirrorDebugToLogcat: Boolean = false

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun d(tag: String, message: String) {
        if (!mirrorDebugToLogcat) return
        Log.d(tag, message)
        recordInMemory("D", tag, message, null)
    }

    fun i(tag: String, message: String) {
        if (!mirrorDebugToLogcat) return
        Log.i(tag, message)
        recordInMemory("I", tag, message, null)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
        recordInMemory("E", tag, message, throwable)
        enqueueWrite("E", tag, message, throwable)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(tag, message, throwable)
        } else {
            Log.w(tag, message)
        }
        recordInMemory("W", tag, message, throwable)
        enqueueWrite("W", tag, message, throwable)
    }

    fun readRecentEvents(): String {
        synchronized(memoryLock) {
            if (recentEvents.isEmpty()) return ""
            return recentEvents.joinToString("\n")
        }
    }

    fun clearRecentEvents() {
        synchronized(memoryLock) {
            recentEvents.clear()
            recentEventsChars = 0
        }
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

    private fun formatLine(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?
    ): String {
        val timestamp = runCatching { timeFormatter.format(ZonedDateTime.now()) }.getOrDefault("")
        val pid = Process.myPid()
        return buildString {
            append(timestamp)
            append(" | PID ")
            append(pid)
            append(" | ")
            append(level)
            append('/')
            append(tag)
            append(": ")
            append(message)
            if (throwable != null) {
                val summary = throwable.javaClass.simpleName +
                    (throwable.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")
                append(" [")
                append(summary)
                append(']')
            }
        }
    }

    private fun recordInMemory(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?
    ) {
        val line = formatLine(level, tag, message, throwable)
        synchronized(memoryLock) {
            while (recentEvents.size >= MAX_MEMORY_EVENTS) {
                val dropped = recentEvents.removeFirst()
                recentEventsChars = (recentEventsChars - (dropped.length + 1)).coerceAtLeast(0)
            }
            recentEvents.addLast(line)
            recentEventsChars += line.length + 1
            while (recentEventsChars > MAX_MEMORY_CHARS && recentEvents.size > 1) {
                val dropped = recentEvents.removeFirst()
                recentEventsChars = (recentEventsChars - (dropped.length + 1)).coerceAtLeast(0)
            }
        }
    }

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
