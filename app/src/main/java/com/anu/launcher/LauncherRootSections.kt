package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.components.AppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.HomePagesOverviewOverlay
import com.anu.launcher.ui.components.PopupWidgetDialog
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.LauncherState
import kotlinx.coroutines.CoroutineScope
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.clearRecentlyUsedItems
import com.anu.launcher.data.moveHomePage
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordRecentlyUsedItem
import com.anu.launcher.data.removeHomePage
import com.anu.launcher.data.setPrimaryHomePage
import com.anu.launcher.data.updatePopupWidgetShortcutHeight
import androidx.compose.ui.geometry.Rect
import com.anu.launcher.model.CachedContact
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.ui.screens.AppDrawerActions
import com.anu.launcher.ui.screens.AppDrawerData
import com.anu.launcher.ui.screens.AppDrawerDragState
import com.anu.launcher.ui.screens.AppDrawerEmbeddedHost
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.clearMostUsedHistory

private fun openDrawerContactContextMenu(
    ui: LauncherUiState,
    state: LauncherState,
    contact: CachedContact
) {
    val inDrawer = state.isContactInDrawer(contact.lookupKey)
    val recentId = state.recentlyUsedItems.firstOrNull {
        it is RecentlyUsedItem.Contact && it.lookupKey == contact.lookupKey
    }?.id
    ui.activeContextMenu = ContextMenuTarget.Contact(
        ContactMenuTarget(
            contact = contact,
            isInDrawer = inDrawer,
            isMostUsedOnly = !inDrawer && (state.hasActiveUsage(MostUsedKeys.forContact(contact.lookupKey)) || recentId != null),
            recentlyUsedItemId = recentId
        )
    )
}

private fun openRecentlyUsedItemContextMenu(
    ui: LauncherUiState,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    recentItem: RecentlyUsedItem,
    anchorRect: Rect?
) {
    when (recentItem) {
        is RecentlyUsedItem.App -> {
            appsByKey[recentItem.appKey]?.let { app ->
                ui.activeContextMenu = ContextMenuTarget.App(
                    AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        isInDrawer = true,
                        anchorRect = anchorRect,
                        recentlyUsedItemId = recentItem.id
                    )
                )
            }
        }
        is RecentlyUsedItem.Folder -> {
            ui.activeContextMenu = ContextMenuTarget.Folder(
                FolderContextTarget(
                    folderId = recentItem.folderId,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchorRect,
                    recentlyUsedItemId = recentItem.id
                )
            )
        }
        is RecentlyUsedItem.Shortcut -> {
            val inDrawer = state.isShortcutInDrawer(recentItem.shortcutId)
            ui.activeContextMenu = ContextMenuTarget.Shortcut(
                PinnedShortcutMenuTarget(
                    shortcutId = recentItem.shortcutId,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchorRect,
                    recentlyUsedItemId = recentItem.id
                )
            )
        }
        is RecentlyUsedItem.Contact -> {
            state.cachedContacts[recentItem.lookupKey]?.let { contact ->
                val inDrawer = state.isContactInDrawer(contact.lookupKey)
                ui.activeContextMenu = ContextMenuTarget.Contact(
                    ContactMenuTarget(
                        contact = contact,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer && state.hasActiveUsage(MostUsedKeys.forContact(contact.lookupKey)),
                        anchorRect = anchorRect,
                        recentlyUsedItemId = recentItem.id
                    )
                )
            }
        }
    }
}

@Composable
internal fun rememberAppDrawerWidgetBridge(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    hasContactsPermission: Boolean,
    resumeTick: Int,
    homeSwipeDownCallback: (() -> Unit)?,
    homeSwipeUpCallback: (() -> Unit)?,
    isDraggingOverHomeGlobal: Boolean,
    isDraggingDrawerAppInDrawerGlobal: Boolean,
    draggedDrawerAppKey: String?,
    draggedDrawerShortcutId: String?,
    draggedDrawerContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    appsByKey: Map<String, AppInfo>,
    requestBackupLayout: () -> Unit,
    launchOrPreviewApp: (AppInfo) -> Unit,
    executePinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    resolveDragThresholdPx: (DragPayload) -> Float,
    getDrawerHomeDropY: () -> Float,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
): AppDrawerWidgetHostBridge {
    val context = LocalContext.current
    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
    val latestExecutePinnedShortcut by rememberUpdatedState(executePinnedShortcut)
    val latestOnOpenContact by rememberUpdatedState(onOpenContact)
    val latestRequestBackupLayout by rememberUpdatedState(requestBackupLayout)
    val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val latestGetDrawerHomeDropY by rememberUpdatedState(getDrawerHomeDropY)
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestHomeSwipeDown by rememberUpdatedState(homeSwipeDownCallback)
    val latestHomeSwipeUp by rememberUpdatedState(homeSwipeUpCallback)
    val latestIsDraggingOverHomeState = rememberUpdatedState(isDraggingOverHomeGlobal)
    val latestIsDraggingDrawerAppState = rememberUpdatedState(isDraggingDrawerAppInDrawerGlobal)
    val latestDraggedAppKeyState = rememberUpdatedState(draggedDrawerAppKey)
    val latestDraggedShortcutIdState = rememberUpdatedState(draggedDrawerShortcutId)
    val latestDraggedContactKeyState = rememberUpdatedState(draggedDrawerContactLookupKey)
    val latestHoverTargetState = rememberUpdatedState(hoverTarget)

    return remember(
        ui.isDrawerOpen,
        hasContactsPermission,
        resumeTick,
        homeSwipeDownCallback != null,
        homeSwipeUpCallback != null
    ) {
        AppDrawerWidgetHostBridge(
            isFullDrawerOpen = ui.isDrawerOpen,
            hasContactsPermission = hasContactsPermission,
            refreshKey = resumeTick,
            getWidgetSearchQuery = { id -> ui.widgetSearchQueries[id].orEmpty() },
            onWidgetSearchQueryChange = { id, q ->
                if (q.isEmpty()) ui.widgetSearchQueries.remove(id) else ui.widgetSearchQueries[id] = q
            },
            getWidgetAzLetter = { id -> ui.widgetAzFilterLetters[id] },
            onWidgetAzLetterChange = { id, letter ->
                if (letter.isNullOrEmpty()) ui.widgetAzFilterLetters.remove(id) else ui.widgetAzFilterLetters[id] = letter
            },
            getWidgetFilterMode = { id -> ui.widgetFilterModes[id] ?: DrawerFilterMode.ALL },
            onWidgetSelectFilterMode = { id, mode ->
                if (mode == DrawerFilterMode.ALL) {
                    ui.widgetFilterModes.remove(id)
                } else if (
                    mode == DrawerFilterMode.HIDDEN &&
                    ui.widgetFilterModes[id] != DrawerFilterMode.HIDDEN &&
                    stateHolder.state.settings.lockHiddenItemsVault &&
                    !AppLockSessionStore.isHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
                ) {
                    callbacks.onAuthenticateUser(
                        "Unlock Hidden Vault",
                        "Verify identity to view hidden items"
                    ) {
                        AppLockSessionStore.markHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
                        ui.widgetAzFilterLetters.remove(id)
                        ui.widgetFilterModes[id] = DrawerFilterMode.HIDDEN
                    }
                } else {
                    ui.widgetAzFilterLetters.remove(id)
                    ui.widgetFilterModes[id] = mode
                }
            },
            onSelectSortMode = { mode -> stateHolder.updateSettings { copy(drawerSortMode = mode) } },
            getIsDraggingOverHome = { latestIsDraggingOverHomeState.value },
            getIsDraggingDrawerAppInDrawer = { latestIsDraggingDrawerAppState.value },
            getDraggedAppKey = { latestDraggedAppKeyState.value },
            getDraggedShortcutId = { latestDraggedShortcutIdState.value },
            getDraggedContactLookupKey = { latestDraggedContactKeyState.value },
            getHoverTarget = { latestHoverTargetState.value },
            onRegisterDrawerBounds = { key, rect -> ui.layout.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.layout.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.layout.embeddedDrawerTopY = topY },
            onCreateDrawerFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER)) },
            onReorderPinnedItems = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
            onAddDrawerShortcut = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
            onAddDrawerContact = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.openDialog(LauncherDialog.Settings()) },
            onBackupLayout = { latestRequestBackupLayout() },
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app ->
                latestLaunchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc -> latestExecutePinnedShortcut(sc) },
            onLaunchAvailableShortcut = { item ->
                val launchBlock = {
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    stateHolder.recordAppShortcutLaunch(cached)
                    stateHolder.hydrateShortcutIconAsync(context, item.shortcutInfo)
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        callbacks.onShowToast("Unable to open shortcut")
                    }
                }
                val live = stateHolder.state
                val timeoutSec = live.settings.appLockTimeoutSeconds
                if (
                    live.isPackageLocked(item.packageName) &&
                    !AppLockSessionStore.isPackageUnlocked(item.packageName, timeoutSec)
                ) {
                    callbacks.onAuthenticateUser(
                        "Unlock ${item.appName.ifBlank { item.label }}",
                        "Verify identity to open ${item.label}"
                    ) {
                        AppLockSessionStore.markPackageUnlocked(item.packageName, stateHolder.state.settings.appLockTimeoutSeconds)
                        launchBlock()
                    }
                } else {
                    launchBlock()
                }
            },
            onPinAvailableShortcut = { item -> ui.openDialog(LauncherDialog.PinSearchShortcutConfirm(item)) },
            onOpenContact = { contact ->
                latestOnOpenContact(contact)
            },
            onDialContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
            },
            onMessageContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
            },
            onLongPressContact = { contact ->
                openDrawerContactContextMenu(ui, stateHolder.state, contact)
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentlyUsedItem(RecentlyUsedItem.Folder(folder.id))
                val anchor = ui.layout.drawerTileBounds["folder:${folder.id}"] ?: ui.layout.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.layout.lastTouchRootPos
                )
            },
            onLongPressRecentlyUsedItem = { recentItem, anchorRect ->
                openRecentlyUsedItemContextMenu(ui, stateHolder.state, latestAppsByKey, recentItem, anchorRect)
            },
            onClearRecentlyUsed = {
                stateHolder.clearRecentlyUsedItems()
                callbacks.onShowToast("Recently used cleared")
            },
            onClearMostUsed = {
                stateHolder.clearMostUsedHistory()
                callbacks.onShowToast("Most-used history cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!stateHolder.state.settings.lockLayoutEditing) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = latestResolveDragThresholdPx(payload))
                }
                if (payload !is DragPayload.SearchAppShortcut || stateHolder.state.settings.lockLayoutEditing) {
                    ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
                }
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerFolder ||
                            current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact ||
                            current.payload is DragPayload.SearchAppShortcut ||
                            current.payload is DragPayload.SearchContact
                    val shouldPromote = current.promotedToHome ||
                        (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < latestGetDrawerHomeDropY())
                    val next = current.copy(
                        currentPosition = nextPos,
                        totalDistancePx = nextDist,
                        promotedToHome = shouldPromote
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) },
            onCancelDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onSwipeDownAtTop = if (homeSwipeDownCallback != null) ({ latestHomeSwipeDown?.invoke() }) else null,
            onSwipeUpAtBottom = if (homeSwipeUpCallback != null) ({ latestHomeSwipeUp?.invoke() }) else null,
            onWidgetSearchFocusChange = { widgetId, focused ->
                if (focused) {
                    ui.focusedDrawerWidgetId = widgetId
                } else if (ui.focusedDrawerWidgetId == widgetId) {
                    ui.focusedDrawerWidgetId = null
                }
            },
            onUpdateWidgetAzPadOverlay = { overlayState ->
                ui.activeWidgetAzPadOverlay = overlayState
            },
            onRegisterWidgetScrollController = { widgetId, isScrolled, scrollToTop ->
                ui.layout.drawerWidgetScrollControllers[widgetId] = isScrolled to scrollToTop
            },
            onUnregisterWidgetScrollController = { widgetId ->
                ui.layout.drawerWidgetScrollControllers.remove(widgetId)
            },
            onRegisterWidgetSearchOverlayCloser = { widgetId, isOpen, close ->
                ui.layout.drawerWidgetSearchOverlayClosers[widgetId] = isOpen to close
            },
            onUnregisterWidgetSearchOverlayCloser = { widgetId ->
                ui.layout.drawerWidgetSearchOverlayClosers.remove(widgetId)
            }
        )
    }
}

@Composable
internal fun LauncherAppDrawerOverlayHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    hasContactsPermission: Boolean,
    visibleNotifications: List<ActiveNotificationItem>,
    resumeTick: Int,
    isDraggingOverHomeGlobal: Boolean,
    isDraggingDrawerAppInDrawerGlobal: Boolean,
    draggedDrawerAppKey: String?,
    draggedDrawerShortcutId: String?,
    draggedDrawerContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    isEditLocked: Boolean,
    resolveDragThresholdPx: (DragPayload) -> Float,
    getDrawerHomeDropY: () -> Float,
    requestBackupLayout: () -> Unit,
    launchOrPreviewApp: (AppInfo) -> Unit,
    executePinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val isDraggingOverHome = isDraggingOverHomeGlobal
    val isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawerGlobal
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestIsEditLocked by rememberUpdatedState(isEditLocked)
    val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
    val latestGetDrawerHomeDropY by rememberUpdatedState(getDrawerHomeDropY)
    val latestRequestBackupLayout by rememberUpdatedState(requestBackupLayout)
    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
    val latestExecutePinnedShortcut by rememberUpdatedState(executePinnedShortcut)
    val latestOnOpenContact by rememberUpdatedState(onOpenContact)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)

    val drawerActions = remember(ui, stateHolder, context, callbacks) {
        AppDrawerActions(
            onSelectFilterMode = { mode ->
                if (
                    mode == DrawerFilterMode.HIDDEN &&
                    ui.drawerFilterMode != DrawerFilterMode.HIDDEN &&
                    stateHolder.state.settings.lockHiddenItemsVault &&
                    !AppLockSessionStore.isHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
                ) {
                    callbacks.onAuthenticateUser(
                        "Unlock Hidden Vault",
                        "Verify identity to view hidden items"
                    ) {
                        AppLockSessionStore.markHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
                        ui.drawerAzFilterLetter = null
                        ui.drawerFilterMode = DrawerFilterMode.HIDDEN
                    }
                } else {
                    ui.drawerFilterMode = mode
                    if (mode != DrawerFilterMode.ALL) ui.drawerAzFilterLetter = null
                }
            },
            onSelectSortMode = { mode -> stateHolder.updateSettings { copy(drawerSortMode = mode) } },
            onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
            onRegisterDrawerBounds = { key, rect -> ui.layout.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.layout.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.layout.fullDrawerTopY = topY },
            onSearchQueryChange = { q ->
                ui.drawerSearchQuery = q
                if (q.isNotBlank()) ui.drawerAzFilterLetter = null
            },
            onSelectAzLetter = { ui.drawerAzFilterLetter = it },
            onClose = {
                ui.drawerSearchQuery = ""
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            },
            onCreateDrawerFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER)) },
            onReorderPinnedItems = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
            onAddDrawerShortcut = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
            onAddDrawerContact = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.openDialog(LauncherDialog.Settings()) },
            onBackupLayout = { latestRequestBackupLayout() },
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app -> latestLaunchOrPreviewApp(app) },
            onLaunchPinnedShortcut = { sc ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                latestExecutePinnedShortcut(sc)
            },
            onLaunchAvailableShortcut = { item ->
                val launchBlock = {
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    stateHolder.recordAppShortcutLaunch(cached)
                    stateHolder.hydrateShortcutIconAsync(context, item.shortcutInfo)
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        callbacks.onShowToast("Unable to open shortcut")
                    }
                }
                val live = stateHolder.state
                val timeoutSec = live.settings.appLockTimeoutSeconds
                if (
                    live.isPackageLocked(item.packageName) &&
                    !AppLockSessionStore.isPackageUnlocked(item.packageName, timeoutSec)
                ) {
                    callbacks.onAuthenticateUser(
                        "Unlock ${item.appName.ifBlank { item.label }}",
                        "Verify identity to open ${item.label}"
                    ) {
                        AppLockSessionStore.markPackageUnlocked(item.packageName, stateHolder.state.settings.appLockTimeoutSeconds)
                        launchBlock()
                    }
                } else {
                    launchBlock()
                }
            },
            onPinAvailableShortcut = { item -> ui.openDialog(LauncherDialog.PinSearchShortcutConfirm(item)) },
            onOpenContact = { contact -> latestOnOpenContact(contact) },
            onDialContact = { contact ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
            },
            onMessageContact = { contact ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
            },
            onLongPressContact = { contact ->
                openDrawerContactContextMenu(ui, stateHolder.state, contact)
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentlyUsedItem(RecentlyUsedItem.Folder(folder.id))
                val anchor = ui.layout.drawerTileBounds["folder:${folder.id}"] ?: ui.layout.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.layout.lastTouchRootPos
                )
            },
            onLongPressRecentlyUsedItem = { recentItem, anchorRect ->
                openRecentlyUsedItemContextMenu(ui, stateHolder.state, latestAppsByKey, recentItem, anchorRect)
            },
            onClearRecentlyUsed = {
                stateHolder.clearRecentlyUsedItems()
                callbacks.onShowToast("Recently used cleared")
            },
            onClearMostUsed = {
                stateHolder.clearMostUsedHistory()
                callbacks.onShowToast("Most-used history cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!latestIsEditLocked) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = latestResolveDragThresholdPx(payload))
                }
                if (payload !is DragPayload.SearchAppShortcut || latestIsEditLocked) {
                    ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
                }
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerFolder ||
                            current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact ||
                            current.payload is DragPayload.SearchAppShortcut ||
                            current.payload is DragPayload.SearchContact
                    val shouldPromote = current.promotedToHome ||
                        (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < latestGetDrawerHomeDropY())
                    val next = current.copy(
                        currentPosition = nextPos,
                        totalDistancePx = nextDist,
                        promotedToHome = shouldPromote
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) },
            onCancelDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            }
        )
    }
    val drawerEmbeddedHost = remember(ui) {
        AppDrawerEmbeddedHost(
            isEmbeddedWidget = false,
            onRegisterScrollController = { isScrolled, scrollToTop ->
                ui.layout.fullDrawerScrollController = isScrolled to scrollToTop
            },
            onUnregisterScrollController = {
                ui.layout.fullDrawerScrollController = null
            },
            onRegisterSearchOverlayCloser = { isOpen, close ->
                ui.layout.fullDrawerSearchOverlayCloser = isOpen to close
            },
            onUnregisterSearchOverlayCloser = {
                ui.layout.fullDrawerSearchOverlayCloser = null
            }
        )
    }

    AppDrawerOverlay(
        state = launcherState,
        data = AppDrawerData(
            allApps = ui.allApps,
            appsByKey = appsByKey,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            appShortcutSearchResults = ui.appShortcutSearchResults,
            contactSearchResults = ui.contactSearchResults,
            hasContactsPermission = hasContactsPermission,
            notifications = visibleNotifications,
            searchQuery = ui.drawerSearchQuery,
            selectedAzLetter = ui.drawerAzFilterLetter,
            filterMode = ui.drawerFilterMode,
            autoFocusSearch = ui.drawerAutoFocusSearch,
            refreshKey = resumeTick
        ),
        drag = AppDrawerDragState(
            isDraggingOverHome = isDraggingOverHome,
            isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
            draggedAppKey = draggedDrawerAppKey,
            draggedShortcutId = draggedDrawerShortcutId,
            draggedContactLookupKey = draggedDrawerContactLookupKey,
            hoverTarget = hoverTarget
        ),
        actions = drawerActions,
        embedded = drawerEmbeddedHost
    )
}

@Composable
internal fun BoxScope.LauncherSystemBarScrims(
    transparentStatusBar: Boolean,
    transparentNavigationBar: Boolean
) {
    if (!transparentStatusBar) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Color.Black)
        )
    }

    if (!transparentNavigationBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(Color.Black)
        )
    }
}

@Composable
internal fun BoxScope.LauncherDragEdgeIndicator(
    dragEdgeDirection: Int,
    currentPageIndex: Int,
    launcherState: LauncherState
) {
    val palette = LocalLauncherPalette.current
        val canHopExisting = (dragEdgeDirection < 0 && currentPageIndex > 0) ||
            (dragEdgeDirection > 0 && currentPageIndex < launcherState.pages.lastIndex)
        val currentPageHasItems = launcherState.pages.getOrNull(currentPageIndex)?.items?.isNotEmpty() == true
        val canCreateNew = !canHopExisting && launcherState.pages.size < HomeGridConfig.MAX_PAGES && currentPageHasItems
        if (canHopExisting || canCreateNew) {
            val edgeShape = if (dragEdgeDirection < 0) {
                RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
            }
            Box(
                modifier = Modifier
                    .align(if (dragEdgeDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .width(34.dp)
                    .height(112.dp)
                    .clip(edgeShape)
                    .background(palette.primary.copy(alpha = 0.90f))
                    .border(1.5.dp, palette.onPrimary.copy(alpha = 0.8f), edgeShape)
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        canCreateNew -> "+"
                        dragEdgeDirection < 0 -> "‹P$currentPageIndex"
                        else -> "P${currentPageIndex + 2}›"
                    },
                    color = palette.onPrimary,
                    fontSize = if (canCreateNew) 22.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
}

@Composable
internal fun LauncherPagesOverviewHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    launcherState: LauncherState,
    pagerState: PagerState,
    scope: CoroutineScope,
    currentPageIndex: Int,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    callbacks: LauncherActivityCallbacks
) {
        HomePagesOverviewOverlay(
            state = launcherState,
            currentPageIndex = currentPageIndex,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onSelectPage = { idx ->
                ui.isPagesOverviewOpen = false
                scope.launch { pagerState.animateScrollToPage(idx) }
            },
            onSetPrimaryPage = { idx ->
                stateHolder.setPrimaryHomePage(idx)
                callbacks.onShowToast("Page ${idx + 1} set as main Home page")
            },
            onMovePage = { fromIdx, toIdx ->
                if (stateHolder.moveHomePage(fromIdx, toIdx)) {
                    scope.launch { pagerState.scrollToPage(toIdx) }
                }
            },
            onAddPageLeft = {
                if (stateHolder.addHomePageAtLeft()) {
                    scope.launch {
                        delay(16L)
                        pagerState.scrollToPage(0)
                    }
                    callbacks.onShowToast("Added page on left")
                }
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.scrollToPage(newIdx) }
                callbacks.onShowToast("Added Page ${newIdx + 1}")
            },
            onRemovePage = { targetIdx ->
                val targetPage = launcherState.pages.getOrNull(targetIdx)
                if (targetPage != null && targetPage.items.isNotEmpty()) {
                    ui.openDialog(LauncherDialog.RemovePageConfirm(targetIdx))
                } else if (stateHolder.removeHomePage(targetIdx)) {
                    scope.launch { pagerState.scrollToPage((targetIdx - 1).coerceAtLeast(0)) }
                }
            },
            onDismiss = { ui.isPagesOverviewOpen = false }
        )
}

@Composable
internal fun LauncherPopupWidgetDialogHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    launcherState: LauncherState,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    callbacks: LauncherActivityCallbacks
) {
    ui.activePopupWidgetShortcutId?.let { scId ->
        val popupSc = launcherState.pinnedShortcuts[scId]
        if (popupSc == null || !LauncherBuiltinShortcuts.isPopupWidget(popupSc)) {
            ui.activePopupWidgetShortcutId = null
        } else {
            val widgetPkg = remember(popupSc.popupWidgetId, popupSc.popupWidgetProvider) {
                val liveInfo = if (popupSc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    appWidgetManager.getAppWidgetInfo(popupSc.popupWidgetId)
                } else null
                liveInfo?.provider?.packageName
                    ?: popupSc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() }
            }
            val parentApp = remember(widgetPkg, appsByKey) {
                widgetPkg?.let { pkg -> appsByKey.values.firstOrNull { it.packageName == pkg } }
            }
            PopupWidgetDialog(
                shortcut = popupSc,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                openAppLabel = parentApp?.let { "Open ${it.label}" },
                onOpenApp = parentApp?.let { app ->
                    {
                        stateHolder.recordAppLaunch(app.key)
                        callbacks.onLaunchApp(app)
                    }
                },
                onWidgetSettings = { callbacks.onOpenWidgetSettings(popupSc.popupWidgetId) },
                onRestoreWidget = popupSc.popupWidgetProvider?.let { comp ->
                    {
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindPopupWidgetShortcut(popupSc.id)
                        )
                    }
                },
                onAdjustHeightDp = { nextH ->
                    stateHolder.updatePopupWidgetShortcutHeight(popupSc.id, nextH)
                },
                onDismiss = { ui.activePopupWidgetShortcutId = null }
            )
        }
    }
}
