package com.anu.launcher

import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and ignores non-cancellation failures without boxing or returning an unused
 * [Result], avoiding Kotlin 2.5 `UnusedReturnValue` warnings and preserving coroutine cancellation.
 */
internal inline fun runQuietly(block: () -> Unit) {
    try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
    }
}
