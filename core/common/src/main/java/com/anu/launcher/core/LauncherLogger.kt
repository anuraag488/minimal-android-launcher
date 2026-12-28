package com.anu.launcher.core

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque

enum class LauncherLogLevel(val code: String, val label: String) {
    CRASH("C", "Crash"),
    ERROR("E", "Error"),
    WARN("W", "Warn"),
    INFO("I", "Info"),
    DEBUG("D", "Debug");

    companion object {
        fun fromCode(code: String): LauncherLogLevel = when (code) {
            "C" -> CRASH
            "E" -> ERROR
            "W" -> WARN
            "I" -> INFO
            else -> DEBUG
        }
    }
}

data class LauncherLogEntry(
    val id: Int,
    val timestamp: String,
    val pid: String,
    val level: LauncherLogLevel,
    val tag: String,
    val message: String,
    val details: String = "",
    val sequence: Int = 0
)

/**
 * Hardened rolling launcher logger:
 * - Always writes warnings/errors to Android Logcat and a two-file rolling error log
 *   (`launcher_errors.log` + `launcher_errors.prev.log`) so failures survive restarts.
 * - When verbose debug logging is enabled, persists debug/info/warning/error events to a
 *   two-file rolling debug log (`launcher_debug.log` + `launcher_debug.prev.log`).
 * - Maintains a bounded in-memory ring buffer and supports bounded flush() on crash/export.
 */
object LauncherLogger {

    private const val ERROR_LOG_FILE_NAME = "launcher_errors.log"
    private const val ERROR_LOG_PREV_FILE_NAME = "launcher_errors.prev.log"
    private const val DEBUG_LOG_FILE_NAME = "launcher_debug.log"
    const val CRASH_LOG_FILE_NAME = "last_crash.log"
    private const val DEBUG_LOG_PREV_FILE_NAME = "launcher_debug.prev.log"
    private const val MAX_ERROR_FILE_BYTES = 256L * 1024L
    private const val MAX_DEBUG_FILE_BYTES = 256L * 1024L

    private const val MAX_MEMORY_EVENTS = 400
    private const val MAX_MEMORY_CHARS = 96 * 1024

    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS z")
    private val headerLineRegex = Regex(
        "^(\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d{3}[^|]*?)\\s*\\|\\s*PID\\s+(\\d+)\\s*\\|\\s*([EWID])/([^:]+):\\s*(.*)$"
    )
    private val fileLock = Any()
    private val memoryLock = Any()
    private val recentEvents = ArrayDeque<String>(MAX_MEMORY_EVENTS)
    private var recentEventsChars = 0

    private val writerQueue = SerializedIoQueue()

    @Volatile
    private var appContext: Context? = null

    /**
     * When true, d() and i() events are recorded in the in-memory ring buffer, persisted to
     * the rolling debug log file, and echoed to Android Logcat.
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
        val safeMessage = sanitizeLogMessage(message)
        Log.d(tag, safeMessage)
        val timestamp = currentTimestamp()
        val pid = Process.myPid()
        recordInMemory(timestamp, pid, "D", tag, safeMessage, null)
        enqueueWrite(timestamp, pid, "D", tag, safeMessage, null, toErrorLog = false, toDebugLog = true)
    }

    fun i(tag: String, message: String) {
        if (!mirrorDebugToLogcat) return
        val safeMessage = sanitizeLogMessage(message)
        Log.i(tag, safeMessage)
        val timestamp = currentTimestamp()
        val pid = Process.myPid()
        recordInMemory(timestamp, pid, "I", tag, safeMessage, null)
        enqueueWrite(timestamp, pid, "I", tag, safeMessage, null, toErrorLog = false, toDebugLog = true)
    }

    private val SECRET_QUERY_REGEX = Regex("([?&](?:key|appid|api_?key|token)=)[^&\\s]+", RegexOption.IGNORE_CASE)

    fun redactSecretsPreservingNewlines(raw: String): String =
        SECRET_QUERY_REGEX.replace(raw, "$1REDACTED")

    fun sanitizeLogMessage(raw: String): String =
        raw.replace('\r', ' ')
            .replace('\n', ' ')
            .let { SECRET_QUERY_REGEX.replace(it, "$1REDACTED") }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val safeMessage = sanitizeLogMessage(message)
        if (throwable != null) {
            Log.e(tag, safeMessage, throwable)
        } else {
            Log.e(tag, safeMessage)
        }
        val timestamp = currentTimestamp()
        val pid = Process.myPid()
        recordInMemory(timestamp, pid, "E", tag, safeMessage, throwable)
        enqueueWrite(
            timestamp = timestamp,
            pid = pid,
            level = "E",
            tag = tag,
            message = safeMessage,
            throwable = throwable,
            toErrorLog = true,
            toDebugLog = mirrorDebugToLogcat
        )
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        val safeMessage = sanitizeLogMessage(message)
        if (throwable != null) {
            Log.w(tag, safeMessage, throwable)
        } else {
            Log.w(tag, safeMessage)
        }
        val timestamp = currentTimestamp()
        val pid = Process.myPid()
        recordInMemory(timestamp, pid, "W", tag, safeMessage, throwable)
        enqueueWrite(
            timestamp = timestamp,
            pid = pid,
            level = "W",
            tag = tag,
            message = safeMessage,
            throwable = throwable,
            toErrorLog = true,
            toDebugLog = mirrorDebugToLogcat
        )
    }

    fun flush(timeoutMs: Long = 350L) {
        writerQueue.flush(timeoutMs)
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

    fun readSavedCrashLog(context: Context): String {
        val file = File(context.applicationContext.filesDir, CRASH_LOG_FILE_NAME)
        if (!file.exists() || file.length() <= 0L) return ""
        return runCatching { file.readText(Charsets.UTF_8).trimEnd() }.getOrDefault("")
    }

    fun hasSavedErrorLog(context: Context): Boolean {
        init(context)
        val active = errorLogFile(context)
        val prev = errorLogPrevFile(context)
        synchronized(fileLock) {
            return (active.exists() && active.length() > 0L) || (prev.exists() && prev.length() > 0L)
        }
    }

    fun hasSavedDebugLog(context: Context): Boolean {
        init(context)
        val active = debugLogFile(context)
        val prev = debugLogPrevFile(context)
        synchronized(fileLock) {
            return (active.exists() && active.length() > 0L) || (prev.exists() && prev.length() > 0L)
        }
    }

    fun readErrorLog(context: Context): String {
        init(context)
        flush(250L)
        return readRollingPairLocked(errorLogFile(context), errorLogPrevFile(context), "error log")
    }

    fun readDebugLog(context: Context): String {
        init(context)
        flush(250L)
        return readRollingPairLocked(debugLogFile(context), debugLogPrevFile(context), "debug log")
    }

    fun clearAllLogs(context: Context): Boolean {
        init(context)
        clearRecentEvents()
        flush(250L)
        val errDeleted = deletePairLocked(errorLogFile(context), errorLogPrevFile(context))
        val dbgDeleted = deletePairLocked(debugLogFile(context), debugLogPrevFile(context))
        return errDeleted || dbgDeleted
    }

    fun readStructuredEntries(
        context: Context,
        includeCrashLog: Boolean = true
    ): List<LauncherLogEntry> {
        init(context)
        flush(250L)
        val dedup = LinkedHashMap<String, LauncherLogEntry>()
        var seq = 0

        fun addEntry(
            timestamp: String,
            pid: String,
            level: LauncherLogLevel,
            tag: String,
            message: String,
            details: String,
            isMemoryFallback: Boolean = false
        ) {
            val cleanMsg = message.trim()
            val cleanDetails = details.trimEnd()
            val dedupKey = "$timestamp|$pid|${level.code}|$tag|$cleanMsg"
            if (isMemoryFallback) {
                if (dedupKey in dedup) return
                if (cleanMsg.endsWith("]") && cleanMsg.contains(" [")) {
                    val baseMsg = cleanMsg.substringBeforeLast(" [").trim()
                    val baseKey = "$timestamp|$pid|${level.code}|$tag|$baseMsg"
                    if (baseKey in dedup) return
                }
            }
            val existing = dedup[dedupKey]
            if (existing == null || (existing.details.isBlank() && cleanDetails.isNotBlank())) {
                val entrySeq = existing?.sequence ?: seq++
                dedup[dedupKey] = LauncherLogEntry(
                    id = existing?.id ?: entrySeq,
                    timestamp = timestamp,
                    pid = pid,
                    level = level,
                    tag = tag,
                    message = cleanMsg,
                    details = cleanDetails,
                    sequence = entrySeq
                )
            }
        }

        if (includeCrashLog) {
            val crashText = readSavedCrashLog(context)
            if (crashText.isNotBlank()) {
                val lines = crashText.lines()
                val ts = lines.firstOrNull { it.startsWith("Timestamp:") }
                    ?.removePrefix("Timestamp:")?.trim().orEmpty()
                val pid = lines.firstOrNull { it.startsWith("PID:") }
                    ?.removePrefix("PID:")?.trim().orEmpty()
                val threadInfo = lines.firstOrNull { it.startsWith("Thread:") }
                    ?.removePrefix("Thread:")?.trim().orEmpty()
                val traceLines = lines.dropWhile {
                    it.startsWith("Timestamp:") || it.startsWith("Thread:") || it.startsWith("PID:") || it.isBlank()
                }
                val summary = traceLines.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Uncaught exception ($threadInfo)"
                addEntry(
                    timestamp = ts.ifBlank { "Last crash" },
                    pid = pid,
                    level = LauncherLogLevel.CRASH,
                    tag = if (threadInfo.isNotBlank()) "Crash ($threadInfo)" else "UncaughtCrash",
                    message = summary,
                    details = crashText
                )
            }
        }

        fun parseRawBlock(raw: String, isMemoryFallback: Boolean = false) {
            if (raw.isBlank()) return
            var curTs = ""
            var curPid = ""
            var curLevel: LauncherLogLevel? = null
            var curTag = ""
            var curMsg = ""
            val detailBuf = StringBuilder()

            fun flushCurrent() {
                val lvl = curLevel ?: return
                addEntry(curTs, curPid, lvl, curTag, curMsg, detailBuf.toString(), isMemoryFallback = isMemoryFallback)
                curLevel = null
                detailBuf.setLength(0)
            }

            raw.lineSequence().forEach { line ->
                val match = headerLineRegex.matchEntire(line)
                if (match != null) {
                    flushCurrent()
                    curTs = match.groupValues[1].trim()
                    curPid = match.groupValues[2].trim()
                    curLevel = LauncherLogLevel.fromCode(match.groupValues[3])
                    curTag = match.groupValues[4].trim()
                    curMsg = match.groupValues[5]
                } else if (curLevel != null) {
                    if (detailBuf.isNotEmpty()) detailBuf.append('\n')
                    detailBuf.append(line)
                }
            }
            flushCurrent()
        }

        parseRawBlock(readRollingPairLocked(errorLogFile(context), errorLogPrevFile(context), "error log"))
        parseRawBlock(readRollingPairLocked(debugLogFile(context), debugLogPrevFile(context), "debug log"))
        parseRawBlock(readRecentEvents(), isMemoryFallback = true)

        return dedup.values
            .sortedWith(
                compareByDescending<LauncherLogEntry> { it.level == LauncherLogLevel.CRASH }
                    .thenByDescending { it.timestamp }
                    .thenByDescending { it.sequence }
            )
    }

    private fun currentTimestamp(): String =
        runCatching { timeFormatter.format(ZonedDateTime.now()) }.getOrDefault("")

    private fun errorLogFile(context: Context): File =
        File(context.applicationContext.filesDir, ERROR_LOG_FILE_NAME)

    private fun errorLogPrevFile(context: Context): File =
        File(context.applicationContext.filesDir, ERROR_LOG_PREV_FILE_NAME)

    private fun debugLogFile(context: Context): File =
        File(context.applicationContext.filesDir, DEBUG_LOG_FILE_NAME)

    private fun debugLogPrevFile(context: Context): File =
        File(context.applicationContext.filesDir, DEBUG_LOG_PREV_FILE_NAME)

    private fun readRollingPairLocked(active: File, prev: File, label: String): String {
        synchronized(fileLock) {
            val prevText = if (prev.exists() && prev.length() > 0L) {
                runCatching { prev.readText(Charsets.UTF_8).trimEnd() }
                    .getOrElse { "(failed to read previous $label: ${it.message})" }
            } else {
                ""
            }
            val activeText = if (active.exists() && active.length() > 0L) {
                runCatching { active.readText(Charsets.UTF_8).trimEnd() }
                    .getOrElse { "(failed to read $label: ${it.message})" }
            } else {
                ""
            }
            return when {
                prevText.isNotEmpty() && activeText.isNotEmpty() -> "$prevText\n$activeText"
                activeText.isNotEmpty() -> activeText
                else -> prevText
            }
        }
    }

    private fun deletePairLocked(active: File, prev: File): Boolean {
        synchronized(fileLock) {
            var deletedAny = false
            if (active.exists() && runCatching { active.delete() }.getOrDefault(false)) {
                deletedAny = true
            }
            if (prev.exists() && runCatching { prev.delete() }.getOrDefault(false)) {
                deletedAny = true
            }
            return deletedAny
        }
    }

    private fun formatLine(
        timestamp: String,
        pid: Int,
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?
    ): String {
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
                    (throwable.message?.takeIf { it.isNotBlank() }?.let { ": ${sanitizeLogMessage(it)}" } ?: "")
                append(" [")
                append(summary)
                append(']')
            }
        }
    }

    private fun recordInMemory(
        timestamp: String,
        pid: Int,
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?
    ) {
        val line = formatLine(timestamp, pid, level, tag, message, throwable)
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
        timestamp: String,
        pid: Int,
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?,
        toErrorLog: Boolean,
        toDebugLog: Boolean
    ) {
        if (!toErrorLog && !toDebugLog) return
        val ctx = appContext ?: return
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
                appendLine(redactSecretsPreservingNewlines(Log.getStackTraceString(throwable)).trimEnd())
            }
        }
        runQuietly {
            writerQueue.execute {
                if (toErrorLog) {
                    appendWithRotationLocked(
                        activeFile = errorLogFile(ctx),
                        prevFile = errorLogPrevFile(ctx),
                        entry = entry,
                        maxFileBytes = MAX_ERROR_FILE_BYTES
                    )
                }
                if (toDebugLog) {
                    appendWithRotationLocked(
                        activeFile = debugLogFile(ctx),
                        prevFile = debugLogPrevFile(ctx),
                        entry = entry,
                        maxFileBytes = MAX_DEBUG_FILE_BYTES
                    )
                }
            }
        }
    }

    private fun appendWithRotationLocked(
        activeFile: File,
        prevFile: File,
        entry: String,
        maxFileBytes: Long
    ) {
        synchronized(fileLock) {
            runQuietly {
                if (activeFile.exists() && activeFile.length() >= maxFileBytes) {
                    if (prevFile.exists()) {
                        prevFile.delete()
                    }
                    if (!activeFile.renameTo(prevFile)) {
                        runQuietly {
                            activeFile.copyTo(prevFile, overwrite = true)
                            activeFile.delete()
                        }
                    }
                }
                activeFile.appendText(entry, Charsets.UTF_8)
            }
        }
    }
}
