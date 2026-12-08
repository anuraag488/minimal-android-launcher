package com.example.minimallauncher.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import com.example.minimallauncher.data.LauncherStorage
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.PinnedShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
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

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_SHORTCUT) return

        val shortcutIntent: Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT)
        } ?: return

        val name = intent.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)?.trim().orEmpty()
            .ifEmpty { "Shortcut" }

        val iconBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON, Bitmap::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON)
        }

        val iconBase64 = iconBitmap?.let { bmp ->
            runCatching {
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }.getOrNull()
        }

        val targetPackage = shortcutIntent.component?.packageName ?: shortcutIntent.`package`.orEmpty()
        val intentUri = runCatching { shortcutIntent.toUri(Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return

        val pinned = PinnedShortcut(
            id = UUID.randomUUID().toString(),
            label = name,
            packageName = targetPackage,
            shortcutId = null,
            intentUri = intentUri,
            iconBase64 = iconBase64
        )

        if (LegacyPinShortcutHub.isActivityActive) {
            LegacyPinShortcutHub.submit(LegacyShortcutRequest(pinned))
        } else {
            // Save directly to first Home page if launcher isn't foregrounded
            val storage = LauncherStorage(context)
            val current = storage.load()
            val page0 = current.pages.firstOrNull() ?: return
            val iconSpan = HomeGridConfig.SUBGRID_SCALE
            var placedCol = 0
            var placedRow = 0
            outer@ for (r in 0..(current.subRows - iconSpan) step iconSpan) {
                for (c in 0..(current.subColumns - iconSpan) step iconSpan) {
                    val candidate = com.example.minimallauncher.model.GridRect(c, r, iconSpan, iconSpan)
                    if (page0.items.none { it.gridRect().overlaps(candidate) }) {
                        placedCol = c
                        placedRow = r
                        break@outer
                    }
                }
            }
            val ref = HomeItem.PinnedShortcutRef(
                id = UUID.randomUUID().toString(),
                shortcutId = pinned.id,
                col = placedCol,
                row = placedRow
            )
            val updatedPages = current.pages.mapIndexed { idx, page ->
                if (idx == 0) page.copy(items = page.items + ref) else page
            }
            storage.save(
                current.copy(
                    pinnedShortcuts = current.pinnedShortcuts + (pinned.id to pinned),
                    pages = updatedPages
                )
            )
        }
    }

    companion object {
        const val ACTION_INSTALL_SHORTCUT = "com.android.launcher.action.INSTALL_SHORTCUT"
    }
}
