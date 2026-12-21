package com.anu.launcher.ui.screens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.service.ActiveNotificationItem

@Immutable
data class AppDrawerData(
    val allApps: List<AppInfo>,
    val appsByKey: Map<String, AppInfo>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val appShortcutSearchResults: List<AvailableAppShortcutItem> = emptyList(),
    val contactSearchResults: List<ContactInfo>,
    val hasContactsPermission: Boolean,
    val notifications: List<ActiveNotificationItem> = emptyList(),
    val searchQuery: String,
    val selectedAzLetter: String? = null,
    val filterMode: DrawerFilterMode = DrawerFilterMode.ALL,
    val autoFocusSearch: Boolean,
    val refreshKey: Int = 0
)

@Immutable
data class AppDrawerDragState(
    val isDraggingOverHome: Boolean,
    val isDraggingDrawerAppInDrawer: Boolean,
    val draggedAppKey: String?,
    val draggedShortcutId: String? = null,
    val draggedContactLookupKey: String? = null,
    val hoverTarget: HoverTarget?
)

@Immutable
data class AppDrawerActions(
    val onSelectFilterMode: (DrawerFilterMode) -> Unit = {},
    val onSelectSortMode: (DrawerSortMode) -> Unit = {},
    val onSearchAutoFocusConsumed: () -> Unit,
    val onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    val onUnregisterDrawerBounds: (key: String) -> Unit,
    val onRegisterDrawerTopY: (Float) -> Unit = {},
    val onSearchQueryChange: (String) -> Unit,
    val onSelectAzLetter: (String?) -> Unit = {},
    val onClose: () -> Unit,
    val onCreateDrawerFolder: () -> Unit,
    val onReorderPinnedItems: () -> Unit = {},
    val onAddDrawerShortcut: () -> Unit,
    val onAddDrawerContact: () -> Unit,
    val onCreateContact: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (CachedContact) -> Unit,
    val onMessageContact: (CachedContact) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder) -> Unit,
    val onLongPressRecentlyUsedItem: (RecentlyUsedItem, Rect?) -> Unit,
    val onClearRecentlyUsed: () -> Unit,
    val onClearMostUsed: () -> Unit = {},
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onDragDelta: (Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    val onCancelDrag: () -> Unit
)

@Immutable
data class AppDrawerEmbeddedHost(
    val isEmbeddedWidget: Boolean = false,
    val isClearBackground: Boolean = false,
    val onEmbeddedWidgetOptionsClick: (() -> Unit)? = null,
    val onEmbeddedSwipeDownAtTop: (() -> Unit)? = null,
    val onEmbeddedSwipeUpAtBottom: (() -> Unit)? = null,
    val onSearchFocusChange: ((Boolean) -> Unit)? = null,
    val onExternalAzPadOverlayChange: ((ActiveAzPadOverlayState?) -> Unit)? = null,
    val onRegisterScrollController: ((isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    val onUnregisterScrollController: (() -> Unit)? = null,
    val onRegisterSearchOverlayCloser: ((isOpen: () -> Boolean, close: () -> Unit) -> Unit)? = null,
    val onUnregisterSearchOverlayCloser: (() -> Unit)? = null
)
