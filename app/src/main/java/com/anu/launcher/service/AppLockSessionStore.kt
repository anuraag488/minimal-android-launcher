package com.anu.launcher.service

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.update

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

/**
 * In-memory (non-persisted) unlock grace-period tracker for locked apps and the Hidden Items vault.
 * Cleared automatically when the device screen turns off or when the user taps "Lock now".
 */
object AppLockSessionStore {
    private val unlockedAppUntilMs = ConcurrentHashMap<String, Long>()
    private val unlockedPackageUntilMs = ConcurrentHashMap<String, Long>()

    private val hiddenVaultUnlockedUntilMs = AtomicLong(0L)

    private val _sessionVersion = MutableStateFlow(0)
    val sessionVersion: StateFlow<Int> = _sessionVersion.asStateFlow()

    private fun bumpVersion() {
        _sessionVersion.update { it + 1 }
    }

    fun isDeviceSecure(context: Context): Boolean {
        val km = context.applicationContext.getSystemService(KeyguardManager::class.java) ?: return false
        return runCatching { km.isDeviceSecure }.getOrDefault(false)
    }

    fun isAppUnlocked(appKey: String, timeoutSeconds: Int): Boolean {
        if (timeoutSeconds <= 0) return false
        val now = SystemClock.elapsedRealtime()
        val until = unlockedAppUntilMs[appKey] ?: return false
        if (now <= until) return true
        unlockedAppUntilMs.remove(appKey, until)
        return false
    }

    fun isPackageUnlocked(packageName: String, timeoutSeconds: Int): Boolean {
        if (timeoutSeconds <= 0 || packageName.isBlank()) return false
        val now = SystemClock.elapsedRealtime()
        val until = unlockedPackageUntilMs[packageName] ?: return false
        if (now <= until) return true
        unlockedPackageUntilMs.remove(packageName, until)
        return false
    }

    fun markAppUnlocked(appKey: String, packageName: String, timeoutSeconds: Int) {
        if (timeoutSeconds <= 0) return
        val until = SystemClock.elapsedRealtime() + timeoutSeconds.toLong() * 1_000L
        if (appKey.isNotBlank()) {
            unlockedAppUntilMs[appKey] = until
        }
        if (packageName.isNotBlank()) {
            unlockedPackageUntilMs[packageName] = until
        }
        bumpVersion()
    }

    fun markPackageUnlocked(packageName: String, timeoutSeconds: Int) {
        if (timeoutSeconds <= 0 || packageName.isBlank()) return
        val until = SystemClock.elapsedRealtime() + timeoutSeconds.toLong() * 1_000L
        unlockedPackageUntilMs[packageName] = until
        bumpVersion()
    }

    fun isHiddenVaultUnlocked(timeoutSeconds: Int): Boolean {
        if (timeoutSeconds <= 0) return false
        val now = SystemClock.elapsedRealtime()
        val until = hiddenVaultUnlockedUntilMs.get()
        if (now <= until) return true
        if (until != 0L) hiddenVaultUnlockedUntilMs.compareAndSet(until, 0L)
        return false
    }

    fun markHiddenVaultUnlocked(timeoutSeconds: Int) {
        if (timeoutSeconds <= 0) {
            hiddenVaultUnlockedUntilMs.set(0L)
            bumpVersion()
            return
        }
        hiddenVaultUnlockedUntilMs.set(SystemClock.elapsedRealtime() + timeoutSeconds.toLong() * 1_000L)
        bumpVersion()
    }

    fun lockAppNow(appKey: String) {
        unlockedAppUntilMs.remove(appKey)
        val pkg = appKey.substringBefore('/')
        if (pkg.isNotBlank()) {
            unlockedPackageUntilMs.remove(pkg)
        }
        bumpVersion()
    }

    fun lockHiddenVaultNow() {
        hiddenVaultUnlockedUntilMs.set(0L)
        bumpVersion()
    }

    fun lockAllNow() {
        unlockedAppUntilMs.clear()
        unlockedPackageUntilMs.clear()
        hiddenVaultUnlockedUntilMs.set(0L)
        bumpVersion()
    }

    fun hasAnyActiveSession(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (hiddenVaultUnlockedUntilMs.get() > now) return true
        return unlockedAppUntilMs.values.any { it > now } ||
            unlockedPackageUntilMs.values.any { it > now }
    }

    fun nextExpiryDelayMillis(): Long? {
        val now = SystemClock.elapsedRealtime()
        var earliest = Long.MAX_VALUE
        val vaultUntil = hiddenVaultUnlockedUntilMs.get()
        if (vaultUntil > 0L) {
            earliest = minOf(earliest, vaultUntil)
        }
        unlockedAppUntilMs.values.forEach { until ->
            if (until < earliest) earliest = until
        }
        unlockedPackageUntilMs.values.forEach { until ->
            if (until < earliest) earliest = until
        }
        if (earliest == Long.MAX_VALUE) return null
        return (earliest - now).coerceAtLeast(0L)
    }

    fun pruneExpiredSessions(): Boolean {
        val now = SystemClock.elapsedRealtime()
        var changed = false
        val vaultUntil = hiddenVaultUnlockedUntilMs.get()
        if (vaultUntil in 1L..now && hiddenVaultUnlockedUntilMs.compareAndSet(vaultUntil, 0L)) {
            changed = true
        }
        unlockedAppUntilMs.entries.forEach { (k, until) ->
            if (until <= now && unlockedAppUntilMs.remove(k, until)) changed = true
        }
        unlockedPackageUntilMs.entries.forEach { (k, until) ->
            if (until <= now && unlockedPackageUntilMs.remove(k, until)) changed = true
        }
        if (changed) bumpVersion()
        return changed
    }
}
