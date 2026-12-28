package com.anu.launcher.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * FIFO serialized coroutine task queue on [AppCoroutineScopes.io] without a dedicated idle thread.
 */
class SerializedIoQueue(
    private val scope: CoroutineScope = AppCoroutineScopes.io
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
        runQuietly { latch.await(timeoutMs.coerceAtLeast(1L), TimeUnit.MILLISECONDS) }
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
                runQuietly(next)
            }
        } finally {
            draining.set(false)
            if (!queue.isEmpty()) {
                scheduleDrain()
            }
        }
    }
}
