package com.anu.launcher.model

object AppLockConfig {
    const val MIN_TIMEOUT_SECONDS = 0
    const val MAX_TIMEOUT_SECONDS = 300
    const val DEFAULT_TIMEOUT_SECONDS = 30

    val TIMEOUT_OPTIONS: List<Pair<Int, String>> = listOf(
        0 to "Always",
        30 to "30s",
        60 to "1 min",
        300 to "5 min"
    )

    fun sanitizeTimeoutSeconds(seconds: Int): Int =
        seconds.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)

    fun formatTimeoutLabel(seconds: Int): String = when {
        seconds <= 0 -> "Always ask"
        seconds < 60 -> "${seconds}s"
        seconds % 60 == 0 -> "${seconds / 60} min"
        else -> "${seconds}s"
    }
}
