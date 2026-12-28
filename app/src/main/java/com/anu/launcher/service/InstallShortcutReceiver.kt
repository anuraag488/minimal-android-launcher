package com.anu.launcher.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.AtomicJsonFileStore
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.model.PinnedShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LegacyShortcutRequest(
    val shortcut: PinnedShortcut
)

/**
 * Bounded FIFO queue of incoming legacy `INSTALL_SHORTCUT` requests awaiting explicit user
 * confirmation in [com.anu.launcher.LauncherDialogsHost]. Prevents background apps from
 * silently mutating the Home screen or App Drawer without user consent.
 */
object LegacyPinShortcutHub {
    private const val MAX_PENDING_REQUESTS = 8

    private val queueLock = Any()
    private val pendingQueue = ArrayDeque<LegacyShortcutRequest>()

    private val _pendingRequest = MutableStateFlow<LegacyShortcutRequest?>(null)
    val pendingRequest: StateFlow<LegacyShortcutRequest?> = _pendingRequest.asStateFlow()

    fun submit(request: LegacyShortcutRequest) {
        synchronized(queueLock) {
            val sc = request.shortcut
            val isDuplicate = pendingQueue.any { existing ->
                existing.shortcut.packageName == sc.packageName &&
                    existing.shortcut.label == sc.label &&
                    existing.shortcut.intentUri == sc.intentUri
            }
            if (!isDuplicate) {
                while (pendingQueue.size >= MAX_PENDING_REQUESTS) {
                    pendingQueue.removeFirst()
                }
                pendingQueue.addLast(request)
            }
            _pendingRequest.value = pendingQueue.firstOrNull()
        }
    }

    fun consume() {
        synchronized(queueLock) {
            if (pendingQueue.isNotEmpty()) {
                pendingQueue.removeFirst()
            }
            _pendingRequest.value = pendingQueue.firstOrNull()
        }
    }
}

/**
 * Fallback receiver for older Android apps that broadcast
 * `com.android.launcher.action.INSTALL_SHORTCUT` instead of using ShortcutManager.
 * All requests are queued for explicit user confirmation on the next launcher resume.
 */
class InstallShortcutReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_SHORTCUT) return
        val appCtx = context.applicationContext
        val intentCopy = Intent(intent)
        val pendingResult = goAsync()
        AtomicJsonFileStore.ioScope.launch {
            try {
                val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
                    context = appCtx,
                    resultData = intentCopy,
                    fallbackPackage = ""
                ) ?: return@launch

                val safePkg = LauncherLogger.sanitizeLogMessage(pinned.packageName)
                val safeLabel = LauncherLogger.sanitizeLogMessage(pinned.label)
                LauncherLogger.i(TAG, "Queued legacy shortcut request for confirmation: pkg=$safePkg label=$safeLabel")
                LegacyPinShortcutHub.submit(LegacyShortcutRequest(pinned))
            } catch (err: Throwable) {
                LauncherLogger.e(TAG, "Failed to process legacy INSTALL_SHORTCUT broadcast", err)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "InstallShortcutReceiver"
        const val ACTION_INSTALL_SHORTCUT = "com.android.launcher.action.INSTALL_SHORTCUT"
    }
}
