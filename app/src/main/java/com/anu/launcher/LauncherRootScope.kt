package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.widget.LauncherAppWidgetHost

/**
 * Consolidated stable context shared across [LauncherRoot] host composables
 * (drawer overlay, pages overview, popup widget, in-window overlays, and dialogs)
 * to eliminate repetitive 15+ parameter prop-drilling.
 */
@Stable
internal class LauncherRootContext(
    val ui: LauncherUiState,
    val stateHolder: LauncherStateHolder,
    val appWidgetHost: LauncherAppWidgetHost,
    val appWidgetManager: AppWidgetManager,
    val callbacks: LauncherActivityCallbacks,
    val appsByKey: Map<String, AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?>,
    val currentPageIndex: Int,
    val notifiedAppKeys: List<String>,
    val resumeTick: Int,
    val hasNotificationAccess: Boolean,
    val hasLockAccessibility: Boolean,
    val hasLocationPermission: Boolean,
    val hasContactsPermission: Boolean,
    val hasCallPhonePermission: Boolean
)

/**
 * Consolidated root interaction lambdas shared across [LauncherRoot] overlay hosts.
 */
@Stable
internal class LauncherRootActions(
    val resolveDragThresholdPx: (DragPayload) -> Float,
    val requestBackupLayout: () -> Unit,
    val launchOrPreviewApp: (AppInfo) -> Unit,
    val executePinnedShortcut: (PinnedShortcut) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onEndDrag: (Boolean) -> Unit
)
