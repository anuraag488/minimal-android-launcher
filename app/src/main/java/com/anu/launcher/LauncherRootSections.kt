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
import com.anu.launcher.model.RecentSearchItem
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
import com.anu.launcher.data.clearRecentSearchItems
import com.anu.launcher.data.moveHomePage
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordRecentSearchItem
import com.anu.launcher.data.removeHomePage
import com.anu.launcher.data.setPrimaryHomePage
import com.anu.launcher.data.updatePopupWidgetShortcutHeight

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
    resolveDragThresholdPx: (DragPayload) -> Float,
    getDrawerHomeDropY: () -> Float,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
): AppDrawerWidgetHostBridge {
    val context = LocalContext.current
    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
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
            onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.embeddedDrawerTopY = topY },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.isSettingsOpen = true },
            onBackupLayout = requestBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app ->
                latestLaunchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc -> executePinnedShortcut(sc) },
            onLaunchAvailableShortcut = { item ->
                val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                stateHolder.recordAppShortcutLaunch(cached)
                if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                    callbacks.onShowToast("Unable to open shortcut")
                }
            },
            onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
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
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(contact.lookupKey)
                val recentId = live.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
                }?.id
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats || recentId != null),
                    recentSearchItemId = recentId
                )
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressRecentSearchItem = { recentItem, anchorRect ->
                val live = stateHolder.state
                when (recentItem) {
                    is RecentSearchItem.App -> {
                        latestAppsByKey[recentItem.appKey]?.let { app ->
                            ui.appMenuTarget = AppMenuTarget(
                                app = app,
                                homeItemId = null,
                                isInDrawer = true,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                    is RecentSearchItem.Folder -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = recentItem.folderId,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Shortcut -> {
                        val inDrawer = live.isShortcutInDrawer(recentItem.shortcutId)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = recentItem.shortcutId,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Contact -> {
                        live.cachedContacts[recentItem.lookupKey]?.let { contact ->
                            val inDrawer = live.isContactInDrawer(contact.lookupKey)
                            ui.contactMenuTarget = ContactMenuTarget(
                                contact = contact,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats),
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                }
            },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recently used cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!stateHolder.state.settings.lockLayoutEditing) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                }
                ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerFolder ||
                            current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact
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
                ui.drawerWidgetScrollControllers[widgetId] = isScrolled to scrollToTop
            },
            onUnregisterWidgetScrollController = { widgetId ->
                ui.drawerWidgetScrollControllers.remove(widgetId)
            },
            onRegisterWidgetSearchOverlayCloser = { widgetId, isOpen, close ->
                ui.drawerWidgetSearchOverlayClosers[widgetId] = isOpen to close
            },
            onUnregisterWidgetSearchOverlayCloser = { widgetId ->
                ui.drawerWidgetSearchOverlayClosers.remove(widgetId)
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
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
        val isDraggingOverHome = isDraggingOverHomeGlobal
        val isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawerGlobal

        AppDrawerOverlay(
            state = launcherState,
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
            onSelectFilterMode = { mode ->
                ui.drawerFilterMode = mode
                if (mode != DrawerFilterMode.ALL) ui.drawerAzFilterLetter = null
            },
            onSelectSortMode = { mode -> stateHolder.updateSettings { copy(drawerSortMode = mode) } },
            autoFocusSearch = ui.drawerAutoFocusSearch,
            refreshKey = resumeTick,
            isDraggingOverHome = isDraggingOverHome,
            isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
            draggedAppKey = draggedDrawerAppKey,
            draggedShortcutId = draggedDrawerShortcutId,
            draggedContactLookupKey = draggedDrawerContactLookupKey,
            hoverTarget = hoverTarget,
            onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
            onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.fullDrawerTopY = topY },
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
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.isSettingsOpen = true },
            onBackupLayout = requestBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app ->
                launchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                executePinnedShortcut(sc)
            },
            onLaunchAvailableShortcut = { item ->
                val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                stateHolder.recordAppShortcutLaunch(cached)
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                    callbacks.onShowToast("Unable to open shortcut")
                }
            },
            onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
            onOpenContact = { contact ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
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
                val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                val recentId = launcherState.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
                }?.id
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats || recentId != null),
                    recentSearchItemId = recentId
                )
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressRecentSearchItem = { recentItem, anchorRect ->
                when (recentItem) {
                    is RecentSearchItem.App -> {
                        appsByKey[recentItem.appKey]?.let { app ->
                            ui.appMenuTarget = AppMenuTarget(
                                app = app,
                                homeItemId = null,
                                isInDrawer = true,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                    is RecentSearchItem.Folder -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = recentItem.folderId,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Shortcut -> {
                        val inDrawer = launcherState.isShortcutInDrawer(recentItem.shortcutId)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = recentItem.shortcutId,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Contact -> {
                        launcherState.cachedContacts[recentItem.lookupKey]?.let { contact ->
                            val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                            ui.contactMenuTarget = ContactMenuTarget(
                                contact = contact,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                }
            },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recently used cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!isEditLocked) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                }
                ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerFolder ||
                            current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact
                    val shouldPromote = current.promotedToHome ||
                        (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < getDrawerHomeDropY())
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
            onEndDrag = onEndDragAction,
            onCancelDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onRegisterScrollController = { isScrolled, scrollToTop ->
                ui.fullDrawerScrollController = isScrolled to scrollToTop
            },
            onUnregisterScrollController = {
                ui.fullDrawerScrollController = null
            },
            onRegisterSearchOverlayCloser = { isOpen, close ->
                ui.fullDrawerSearchOverlayCloser = isOpen to close
            },
            onUnregisterSearchOverlayCloser = {
                ui.fullDrawerSearchOverlayCloser = null
            }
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
                    ui.pendingRemovePageIndex = targetIdx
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
