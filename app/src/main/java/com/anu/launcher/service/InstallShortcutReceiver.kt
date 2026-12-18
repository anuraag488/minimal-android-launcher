package com.anu.launcher.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.AtomicJsonFileStore
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.findExistingMatchingShortcut
import com.anu.launcher.data.placeItemWithOverflowPage
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.PinnedShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class LegacyShortcutRequest(
    val shortcut: PinnedShortcut
)

object LegacyPinShortcutHub {
    private val _pendingRequest = MutableStateFlow<LegacyShortcutRequest?>(null)
    val pendingRequest: StateFlow<LegacyShortcutRequest?> = _pendingRequest.asStateFlow()

    private val _backgroundPersistVersion = MutableStateFlow(0)
    val backgroundPersistVersion: StateFlow<Int> = _backgroundPersistVersion.asStateFlow()

    private val backgroundShortcutsLock = Any()
    private val pendingBackgroundShortcuts = ArrayList<PinnedShortcut>()

    @Volatile
    var isActivityActive: Boolean = false

    @Volatile
    var flushPendingStateSave: (() -> Unit)? = null

    fun submit(request: LegacyShortcutRequest) {
        _pendingRequest.value = request
    }

    fun consume() {
        _pendingRequest.value = null
    }

    internal fun recordBackgroundPersisted(shortcut: PinnedShortcut) {
        synchronized(backgroundShortcutsLock) {
            pendingBackgroundShortcuts.add(shortcut)
        }
        _backgroundPersistVersion.value = _backgroundPersistVersion.value + 1
    }

    fun drainBackgroundPersistedShortcuts(): List<PinnedShortcut> = synchronized(backgroundShortcutsLock) {
        if (pendingBackgroundShortcuts.isEmpty()) return emptyList()
        val copy = pendingBackgroundShortcuts.toList()
        pendingBackgroundShortcuts.clear()
        copy
    }
}

/**
 * Fallback receiver for older Android apps that broadcast
 * `com.android.launcher.action.INSTALL_SHORTCUT` instead of using ShortcutManager.
 */
class InstallShortcutReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_SHORTCUT) return

        val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
            context = context,
            resultData = intent,
            fallbackPackage = ""
        ) ?: return

        if (LegacyPinShortcutHub.isActivityActive) {
            LegacyPinShortcutHub.submit(LegacyShortcutRequest(pinned))
            return
        }

        // Offload storage read/write off the main thread and find a free slot (with overflow page if full)
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        AtomicJsonFileStore.ioScope.launch {
            try {
                // Ensure any queued in-memory save from a live activity reaches disk before our atomic read-modify-write
                runCatching { LegacyPinShortcutHub.flushPendingStateSave?.invoke() }
                val storage = LauncherStorage(appContext)
                var mergedShortcut = pinned
                storage.updateLocked { current ->
                    val existing = findExistingMatchingShortcut(current, pinned)
                    val resolvedId = existing?.id ?: pinned.id
                    val merged = if (existing != null) {
                        existing.copy(
                            label = pinned.label.ifBlank { existing.label },
                            iconBase64 = pinned.iconBase64 ?: existing.iconBase64
                        )
                    } else {
                        pinned
                    }
                    mergedShortcut = merged
                    val primaryIdx = current.safePrimaryPageIndex
                    val alreadyOnPage = current.pages.getOrNull(primaryIdx)?.items?.any {
                        it is HomeItem.PinnedShortcutRef && it.shortcutId == resolvedId
                    } == true
                    val iconSpan = HomeGridConfig.SUBGRID_SCALE
                    val placed = if (alreadyOnPage) {
                        current
                    } else {
                        placeItemWithOverflowPage(
                            current = current,
                            targetPageIndex = primaryIdx,
                            colSpan = iconSpan,
                            rowSpan = iconSpan
                        ) { rect ->
                            HomeItem.PinnedShortcutRef(
                                id = UUID.randomUUID().toString(),
                                shortcutId = resolvedId,
                                col = rect.col,
                                row = rect.row
                            )
                        }
                    }

                    val nextDrawerShortcuts = if (resolvedId in placed.drawerShortcutIds) {
                        placed.drawerShortcutIds
                    } else {
                        placed.drawerShortcutIds + resolvedId
                    }
                    placed.copy(
                        pinnedShortcuts = placed.pinnedShortcuts + (resolvedId to merged),
                        drawerShortcutIds = nextDrawerShortcuts
                    )
                }
                LegacyPinShortcutHub.recordBackgroundPersisted(mergedShortcut)
            } catch (t: Throwable) {
                LauncherLogger.e("InstallShortcutReceiver", "Failed to persist legacy shortcut", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_SHORTCUT = "com.android.launcher.action.INSTALL_SHORTCUT"
    }
}
