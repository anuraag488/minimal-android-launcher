package com.anu.launcher.data
import com.anu.launcher.core.runQuietly
import com.anu.launcher.core.AppCoroutineScopes

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared atomic UTF-8 file persistence utilities and application-lifetime IO coroutine scope.
 */
object AtomicJsonFileStore {

    val ioScope: CoroutineScope get() = AppCoroutineScopes.io

    /**
     * Atomically writes [payload] to [targetFile] via [tempFile] with fsync, optionally
     * snapshotting the previous non-empty [targetFile] into [backupFile] before replacing.
     */
    fun writeAtomicUtf8(
        targetFile: File,
        tempFile: File,
        payload: String,
        backupFile: File? = null
    ): Long {
        targetFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        val bytes = payload.toByteArray(Charsets.UTF_8)
        FileOutputStream(tempFile).use { fos ->
            fos.write(bytes)
            fos.flush()
            runQuietly { fos.fd.sync() }
        }
        if (backupFile != null && targetFile.exists() && targetFile.length() > 0L) {
            runQuietly {
                val backupTemp = File(backupFile.parentFile, "${backupFile.name}.tmp")
                targetFile.inputStream().use { input ->
                    FileOutputStream(backupTemp).use { fos ->
                        input.copyTo(fos)
                        fos.flush()
                        runQuietly { fos.fd.sync() }
                    }
                }
                if (!backupTemp.renameTo(backupFile)) {
                    try {
                        backupTemp.copyTo(backupFile, overwrite = true)
                    } finally {
                        runQuietly { backupTemp.delete() }
                    }
                }
            }
        }
        if (!tempFile.renameTo(targetFile)) {
            try {
                tempFile.copyTo(targetFile, overwrite = true)
            } finally {
                runQuietly { tempFile.delete() }
            }
        }
        return targetFile.lastModified()
    }

    /**
     * Reads and parses [primaryFile], falling back to [backupFile] if the primary file is
     * missing or corrupted.
     */
    fun <T> readParsedWithBackup(
        primaryFile: File,
        backupFile: File? = null,
        maxBytes: Long = Long.MAX_VALUE,
        onPrimaryError: ((Throwable) -> Unit)? = null,
        onBackupError: ((Throwable) -> Unit)? = null,
        parse: (String) -> T
    ): T? {
        if (primaryFile.exists() && primaryFile.length() <= maxBytes) {
            val primary = runCatching {
                parse(primaryFile.readText(Charsets.UTF_8))
            }.onFailure { err ->
                onPrimaryError?.invoke(err)
            }.getOrNull()
            if (primary != null) return primary
        }
        if (backupFile != null && backupFile.exists() && backupFile.length() <= maxBytes) {
            val fallback = runCatching {
                parse(backupFile.readText(Charsets.UTF_8))
            }.onFailure { err ->
                onBackupError?.invoke(err)
            }.getOrNull()
            if (fallback != null) return fallback
        }
        return null
    }
}

/**
 * Latest-wins coalesced coroutine disk writer on [Dispatchers.IO].
 * Supports optional debouncing and synchronous flush without maintaining dedicated OS threads.
 */
class CoalescingDiskWriter<T : Any>(
    private val scope: CoroutineScope = AtomicJsonFileStore.ioScope,
    private val onWrite: (T) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) {
    private val pendingValue = AtomicReference<T?>(null)
    private val drainScheduled = AtomicBoolean(false)
    private val debounceJob = AtomicReference<Job?>(null)
    private val writeLock = Any()

    fun enqueue(value: T, debounceMs: Long = 0L) {
        pendingValue.set(value)
        if (debounceMs > 0L) {
            debounceJob.getAndSet(null)?.cancel()
            val job = scope.launch {
                delay(debounceMs)
                triggerDrain()
            }
            debounceJob.getAndSet(job)?.cancel()
            return
        }
        debounceJob.getAndSet(null)?.cancel()
        triggerDrain()
    }

    fun flush(awaitCompletion: Boolean = false) {
        debounceJob.getAndSet(null)?.cancel()
        if (!awaitCompletion) {
            if (pendingValue.get() != null) {
                triggerDrain()
            }
            return
        }
        synchronized(writeLock) {
            while (commitNextLocked()) {
                // Drain all pending values in order before returning.
            }
        }
    }

    private fun triggerDrain() {
        if (drainScheduled.compareAndSet(false, true)) {
            scope.launch { drainLoop() }
        }
    }

    private fun commitNextLocked(): Boolean {
        val next = pendingValue.getAndSet(null) ?: return false
        runQuietly(onFailure = onError) { onWrite(next) }
        return true
    }

    private fun drainLoop() {
        try {
            while (synchronized(writeLock) { commitNextLocked() }) {
                // Continue until no newer value is queued.
            }
        } finally {
            drainScheduled.set(false)
            if (pendingValue.get() != null) {
                triggerDrain()
            }
        }
    }
}

