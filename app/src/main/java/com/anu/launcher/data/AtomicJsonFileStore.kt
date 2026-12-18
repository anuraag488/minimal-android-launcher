package com.anu.launcher.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared atomic UTF-8 file persistence utilities and application-lifetime IO coroutine scope.
 */
object AtomicJsonFileStore {

    val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
        val bytes = payload.toByteArray(Charsets.UTF_8)
        FileOutputStream(tempFile).use { fos ->
            fos.write(bytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (backupFile != null && targetFile.exists() && targetFile.length() > 0L) {
            runCatching { targetFile.copyTo(backupFile, overwrite = true) }
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            runCatching { tempFile.delete() }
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
        onPrimaryError: ((Throwable) -> Unit)? = null,
        onBackupError: ((Throwable) -> Unit)? = null,
        parse: (String) -> T
    ): T? {
        if (primaryFile.exists()) {
            val primary = runCatching {
                parse(primaryFile.readText(Charsets.UTF_8))
            }.onFailure { err ->
                onPrimaryError?.invoke(err)
            }.getOrNull()
            if (primary != null) return primary
        }
        if (backupFile != null && backupFile.exists()) {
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
internal class CoalescingDiskWriter<T : Any>(
    private val scope: CoroutineScope = AtomicJsonFileStore.ioScope,
    private val onWrite: (T) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) {
    private val pendingValue = AtomicReference<T?>(null)
    private val drainScheduled = AtomicBoolean(false)
    private val debounceJob = AtomicReference<Job?>(null)
    private val writeLock = Any()

    fun hasPendingWork(): Boolean =
        pendingValue.get() != null || drainScheduled.get()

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

    fun shutdown() {
        flush(awaitCompletion = true)
    }

    private fun triggerDrain() {
        if (drainScheduled.compareAndSet(false, true)) {
            scope.launch { drainLoop() }
        }
    }

    private fun commitNextLocked(): Boolean {
        val next = pendingValue.getAndSet(null) ?: return false
        runCatching { onWrite(next) }.onFailure(onError)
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

/**
 * FIFO serialized coroutine task queue on [Dispatchers.IO] without a dedicated idle thread.
 */
internal class SerializedIoQueue(
    private val scope: CoroutineScope = AtomicJsonFileStore.ioScope
) {
    private val queue = ConcurrentLinkedQueue<() -> Unit>()
    private val draining = AtomicBoolean(false)

    fun execute(task: () -> Unit) {
        queue.add(task)
        scheduleDrain()
    }

    fun flush(timeoutMs: Long = 350L) {
        val latch = CountDownLatch(1)
        execute { latch.countDown() }
        runCatching { latch.await(timeoutMs.coerceAtLeast(1L), TimeUnit.MILLISECONDS) }
    }

    private fun scheduleDrain() {
        if (draining.compareAndSet(false, true)) {
            scope.launch { drain() }
        }
    }

    private fun drain() {
        try {
            while (true) {
                val next = queue.poll() ?: break
                runCatching(next)
            }
        } finally {
            draining.set(false)
            if (!queue.isEmpty()) {
                scheduleDrain()
            }
        }
    }
}
