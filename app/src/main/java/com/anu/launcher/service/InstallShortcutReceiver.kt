package com.anu.launcher.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.PinnedShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class LegacyShortcutRequest(
    val shortcut: PinnedShortcut
)

object LegacyPinShortcutHub {
    private val _pendingRequest = MutableStateFlow<LegacyShortcutRequest?>(null)
    val pendingRequest: StateFlow<LegacyShortcutRequest?> = _pendingRequest.asStateFlow()

    @Volatile
    var isActivityActive: Boolean = false

    fun submit(request: LegacyShortcutRequest) {
        _pendingRequest.value = request
    }

    fun consume() {
        _pendingRequest.value = null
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
        Thread({
            try {
                val storage = LauncherStorage(appContext)
                val current = storage.load()
                val targetPageIdx = current.safePrimaryPageIndex
                val targetPage = current.pages.getOrNull(targetPageIdx) ?: return@Thread
                val iconSpan = HomeGridConfig.SUBGRID_SCALE

                val maxSubRows = current.pageMaxSubRows(targetPage)
                var freeRect: GridRect? = null
                for (step in listOf(iconSpan, 1)) {
                    var r = 0
                    while (r <= maxSubRows - iconSpan && freeRect == null) {
                        var c = 0
                        while (c <= current.subColumns - iconSpan && freeRect == null) {
                            val candidate = GridRect(c, r, iconSpan, iconSpan)
                            if (targetPage.items.none { it.gridRect().overlaps(candidate) }) {
                                freeRect = candidate
                            }
                            c += step
                        }
                        r += step
                    }
                    if (freeRect != null) break
                }

                val updatedPages = if (freeRect != null) {
                    val ref = HomeItem.PinnedShortcutRef(
                        id = UUID.randomUUID().toString(),
                        shortcutId = pinned.id,
                        col = freeRect.col,
                        row = freeRect.row
                    )
                    current.pages.mapIndexed { idx, page ->
                        if (idx == targetPageIdx) page.copy(items = page.items + ref) else page
                    }
                } else {
                    val ref = HomeItem.PinnedShortcutRef(
                        id = UUID.randomUUID().toString(),
                        shortcutId = pinned.id,
                        col = 0,
                        row = 0
                    )
                    current.pages + HomePage(id = UUID.randomUUID().toString(), items = listOf(ref))
                }

                val nextDrawerShortcuts = if (pinned.id in current.drawerShortcutIds) {
                    current.drawerShortcutIds
                } else {
                    current.drawerShortcutIds + pinned.id
                }
                storage.save(
                    current.copy(
                        pinnedShortcuts = current.pinnedShortcuts + (pinned.id to pinned),
                        drawerShortcutIds = nextDrawerShortcuts,
                        pages = updatedPages
                    )
                )
            } catch (t: Throwable) {
                LauncherLogger.e("InstallShortcutReceiver", "Failed to persist legacy shortcut", t)
            } finally {
                pendingResult.finish()
            }
        }, "InstallShortcutPersist").start()
    }

    companion object {
        const val ACTION_INSTALL_SHORTCUT = "com.android.launcher.action.INSTALL_SHORTCUT"
    }
}
