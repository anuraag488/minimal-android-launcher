package com.example.minimallauncher.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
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
            if (activeInstance != null) return true
            val enabled = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            if (enabled.isBlank()) return false
            val expected = ComponentName(context, LauncherAccessibilityService::class.java)
            val flatFull = expected.flattenToString()
            val flatShort = expected.flattenToShortString()
            return enabled.split(':').any { token ->
                token.equals(flatFull, ignoreCase = true) ||
                    token.equals(flatShort, ignoreCase = true)
            }
        }

        fun lockScreen(context: Context): LockScreenResult {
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
