package com.anu.launcher.core

import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and ignores non-cancellation failures without boxing or returning an unused
 * [Result], avoiding Kotlin 2.5 `UnusedReturnValue` warnings and preserving coroutine cancellation.
 */
inline fun runQuietly(block: () -> Unit) {
    try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
    }
}

/**
 * Runs [block] and passes non-cancellation failures to [onFailure] without returning an unused [Result].
 */
inline fun runQuietly(
    onFailure: (Throwable) -> Unit,
    block: () -> Unit
) {
    try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        onFailure(t)
    }
}
