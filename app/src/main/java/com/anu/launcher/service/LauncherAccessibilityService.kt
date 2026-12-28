package com.anu.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LockScreenResult {
    LOCKED,
    NEEDS_PERMISSION,
    UNSUPPORTED_ANDROID_VERSION
}

class LauncherAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed — this service only performs user-triggered global actions (Lock Screen, Notifications, Quick Settings, Recents).
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeInstance === this) {
            activeInstance = null
            _isConnected.value = false
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
            _isConnected.value = false
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeInstance: LauncherAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isServiceEnabled(): Boolean {
            // Only report ready when the accessibility service is actively bound so Settings
            // never displays "Enabled" if the OS killed the background service.
            return activeInstance != null
        }

        private fun performAction(globalAction: Int, minSdk: Int = 0): LockScreenResult {
            if (minSdk > 0 && Build.VERSION.SDK_INT < minSdk) {
                return LockScreenResult.UNSUPPORTED_ANDROID_VERSION
            }
            val service = activeInstance ?: return LockScreenResult.NEEDS_PERMISSION
            val ok = runCatching {
                service.performGlobalAction(globalAction)
            }.getOrDefault(false)
            return if (ok) LockScreenResult.LOCKED else LockScreenResult.NEEDS_PERMISSION
        }

        fun lockScreen(): LockScreenResult =
            performAction(GLOBAL_ACTION_LOCK_SCREEN, Build.VERSION_CODES.P)

        fun pullNotifications(): LockScreenResult =
            performAction(GLOBAL_ACTION_NOTIFICATIONS)

        fun pullStatusBar(): LockScreenResult =
            performAction(GLOBAL_ACTION_QUICK_SETTINGS)

        fun openRecents(): LockScreenResult =
            performAction(GLOBAL_ACTION_RECENTS)
    }
}
