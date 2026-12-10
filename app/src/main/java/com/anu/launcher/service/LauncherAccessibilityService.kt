package com.anu.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityEvent

enum class LockScreenResult {
    LOCKED,
    NEEDS_PERMISSION,
    UNSUPPORTED_ANDROID_VERSION
}

class LauncherAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed — this service only performs GLOBAL_ACTION_LOCK_SCREEN on user tap.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeInstance: LauncherAccessibilityService? = null

        fun isServiceEnabled(context: Context): Boolean {
            // Only report ready when the accessibility service is actively bound so Settings
            // never displays "Enabled" if the OS killed the background service.
            return activeInstance != null
        }

        fun lockScreen(): LockScreenResult {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                return LockScreenResult.UNSUPPORTED_ANDROID_VERSION
            }
            val service = activeInstance ?: return LockScreenResult.NEEDS_PERMISSION
            val ok = runCatching {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }.getOrDefault(false)
            return if (ok) LockScreenResult.LOCKED else LockScreenResult.NEEDS_PERMISSION
        }
    }
}
