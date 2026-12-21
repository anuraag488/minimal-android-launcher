package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.AppLongPressMenuOverlay
import com.anu.launcher.ui.components.ContactOptionsOverlay
import com.anu.launcher.ui.components.FolderOptionsOverlay
import com.anu.launcher.ui.components.PinnedShortcutOptionsOverlay
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.data.addAppToFolder
import com.anu.launcher.data.addAppToHome
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.clearMostUsedHistory
import com.anu.launcher.data.createDrawerFolder
import com.anu.launcher.data.createHomeFolder
import com.anu.launcher.data.deleteSmartHubCanvasIcon
import com.anu.launcher.data.dropContactIntoFolder
import com.anu.launcher.data.dropPinnedShortcutIntoFolder
import com.anu.launcher.data.linkFolderToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.linkPinnedShortcutToDrawer
import com.anu.launcher.data.moveFolderContactToHome
import com.anu.launcher.data.moveFolderShortcutToHome
import com.anu.launcher.data.pinDrawerShortcutToHome
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.removeAppFromFolder
import com.anu.launcher.data.removeChildFolderFromParent
import com.anu.launcher.data.removeContactFromFolder
import com.anu.launcher.data.removeFromMostUsed
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.removeRecentlyUsedItem
import com.anu.launcher.data.removeShortcutFromFolder
import com.anu.launcher.data.toggleHideDrawerItem
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.data.unlinkFolderFromDrawer
import com.anu.launcher.data.unlinkFolderFromHome
import com.anu.launcher.data.setContactDefaultAction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.service.AppLockSessionStore
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.resetItemUsage
import com.anu.launcher.data.togglePinContactInDrawer
import com.anu.launcher.model.HomeItem

@Composable
internal fun LauncherInWindowOverlays(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    resolveDragThresholdPx: (DragPayload) -> Float,
    currentPageIndex: Int,
    getTopZoneHeightPx: () -> Float,
    notifiedAppKeys: List<String>,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    val activeMenu = ui.activeContextMenu
    if (activeMenu == null && ui.openFolderTarget == null) return

    // In-window Open Folder overlay
    if (ui.openFolderTarget != null) {
        LauncherFolderOverlayHost(
            ui = ui,
            stateHolder = stateHolder,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            resolveDragThresholdPx = resolveDragThresholdPx,
            currentPageIndex = currentPageIndex,
            getTopZoneHeightPx = getTopZoneHeightPx,
            notifiedAppKeys = notifiedAppKeys,
            hasNotificationAccess = hasNotificationAccess,
            resumeTick = resumeTick,
            callbacks = callbacks,
            onLaunchOrPreviewApp = onLaunchOrPreviewApp,
            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
            onOpenContact = onOpenContact,
            onEndDrag = onEndDrag
        )
    }

    when (activeMenu) {
        is ContextMenuTarget.App -> LauncherAppMenuOverlay(
            target = activeMenu.target,
            ui = ui,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            callbacks = callbacks
        )
        is ContextMenuTarget.Folder -> LauncherFolderMenuOverlay(
            target = activeMenu.target,
            ui = ui,
            stateHolder = stateHolder,
            appsByKey = appsByKey,
            currentPageIndex = currentPageIndex,
            notifiedAppKeys = notifiedAppKeys,
            callbacks = callbacks
        )
        is ContextMenuTarget.Shortcut -> LauncherShortcutMenuOverlay(
            ui = ui,
            stateHolder = stateHolder,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            currentPageIndex = currentPageIndex,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            callbacks = callbacks,
            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
            createFolderForPicker = createFolderForPickerLambda(stateHolder, currentPageIndex)
        )
        is ContextMenuTarget.Contact -> LauncherContactMenuOverlay(
            target = activeMenu.target,
            ui = ui,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            callbacks = callbacks
        )
        is ContextMenuTarget.HomeWidget,
        is ContextMenuTarget.CanvasWidget -> LauncherWidgetMenusOverlay(
            ui = ui,
            stateHolder = stateHolder,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            currentPageIndex = currentPageIndex,
            callbacks = callbacks
        )
        null -> Unit
    }
}

private fun createFolderForPickerLambda(
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int
): (String, FolderLocation) -> LauncherFolder = { name, location ->
    if (location == FolderLocation.DRAWER) {
        stateHolder.createDrawerFolder(name, emptyList())
    } else {
        stateHolder.createHomeFolder(name, emptyList(), currentPageIndex)
    }
}

@Composable
private fun LauncherAppMenuOverlay(
    target: AppMenuTarget,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val createFolderForPicker = createFolderForPickerLambda(stateHolder, currentPageIndex)
    val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
    val currentFolder = target.folderId?.let { launcherState.folders[it] }
    val currentCanvasTitle = target.canvasContainerId?.let { cid ->
        launcherState.smartHubWidgets.firstOrNull { it.id == cid }?.title ?: "Canvas"
    }
    AppLongPressMenuOverlay(
        app = target.app,
        shortcuts = ui.appMenuShortcuts,
        createShortcuts = ui.appMenuCreateShortcuts,
        appWidgets = ui.appMenuWidgets,
        hasShortcutPermission = ui.hasShortcutPermission,
        isOnHomeContext = target.homeItemId != null,
        inUserFolderName = currentFolder?.name ?: currentCanvasTitle,
        isPointerStillDown = isLongPressHeld,
        anchorRect = target.anchorRect,
        touchPosition = menuTouchPos,
        iconShape = launcherState.settings.iconShape,
        folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
        defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
        onCreateFolder = createFolderForPicker,
        onDismiss = { ui.activeContextMenu = null },
        onLaunchApp = {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            stateHolder.recordAppLaunch(target.app.key)
            callbacks.onLaunchApp(target.app)
        },
        onLaunchShortcut = { shortcut ->
            val cachedShortcut = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            stateHolder.recordAppShortcutLaunch(cachedShortcut)
            stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            callbacks.onLaunchShortcut(shortcut)
        },
        onPinShortcutToHome = { shortcut ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
            stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            callbacks.onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
        },
        onPinShortcutToDrawer = { shortcut ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            val added = stateHolder.addPinnedShortcutToDrawer(pinned)
            stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            callbacks.onShowToast(
                if (added) "Added '${pinned.label}' to App Drawer"
                else "'${pinned.label}' is already in App Drawer"
            )
        },
        onPinShortcutToFolder = { shortcut, folderId ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
                stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                callbacks.onShowToast("Added '${pinned.label}' to $fName")
            }
        },
        onPinOrRemoveHome = {
            if (target.homeItemId != null) {
                stateHolder.removeHomeItem(target.homeItemId)
            } else {
                val added = stateHolder.addAppToHome(target.app.key, currentPageIndex)
                callbacks.onShowToast(
                    if (added) "Pinned '${target.app.label}' to Page ${currentPageIndex + 1}"
                    else "'${target.app.label}' is already on this page"
                )
            }
        },
        onRemoveFromCurrentFolder = when {
            currentFolder != null -> {
                {
                    stateHolder.removeAppFromFolder(currentFolder.id, target.app.key)
                    callbacks.onShowToast("Removed from ${currentFolder.name}")
                }
            }
            target.canvasContainerId != null && target.canvasIconId != null -> {
                {
                    stateHolder.deleteSmartHubCanvasIcon(target.canvasContainerId, target.canvasIconId)
                    callbacks.onShowToast("Removed from ${currentCanvasTitle ?: "canvas"}")
                }
            }
            else -> null
        },
        onAddToFolder = { folderId ->
            stateHolder.addAppToFolder(folderId, target.app.key)
            val folderName = stateHolder.state.folders[folderId]?.name ?: "folder"
            callbacks.onShowToast("Added to $folderName")
        },
        onCreateShortcut = { item, destination ->
            if (destination is PinDestination.HomePageTarget) {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
            }
            callbacks.onRequestCreateShortcutActivity(item, destination)
        },
        onAddWidgetToHome = { widgetItem ->
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerSearchQuery = ""
            callbacks.onRequestAddWidget(widgetItem, WidgetDestination.HomePageTarget(currentPageIndex))
        },
        onAddWidgetToFolder = { widgetItem, folderId ->
            callbacks.onRequestAddWidget(widgetItem, WidgetDestination.FolderTarget(folderId))
        },
        currentPageIndex = currentPageIndex,
        onAppInfo = { callbacks.onOpenAppInfo(target.app) },
        onUninstall = { callbacks.onUninstallApp(target.app) },
        isPinnedInDrawer = launcherState.isAppPinnedInDrawer(target.app.key),
        onTogglePinInDrawer = {
            val pinned = stateHolder.togglePinAppInDrawer(target.app.key)
            callbacks.onShowToast(
                if (pinned) "Pinned '${target.app.label}' in App Drawer"
                else "Unpinned '${target.app.label}' from App Drawer"
            )
        },
        onReorderPinnedItems = if (launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
            { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) }
        } else {
            null
        },
        isHiddenInDrawer = launcherState.isAppHiddenInDrawer(target.app.key),
        onToggleHideInDrawer = if (target.isInDrawer) {
            {
                val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forApp(target.app.key))
                callbacks.onShowToast(
                    if (hidden) "Hidden '${target.app.label}' from App Drawer"
                    else "Unhidden '${target.app.label}' in App Drawer"
                )
            }
        } else {
            null
        },
        isLockedApp = launcherState.isAppLocked(target.app.key),
        onToggleLockApp = {
            val app = target.app
            if (stateHolder.state.isAppLocked(app.key)) {
                callbacks.onAuthenticateUser(
                    "Unlock ${app.label}",
                    "Verify identity to remove app lock"
                ) {
                    stateHolder.setAppLocked(app.key, false)
                    callbacks.onShowToast("Unlocked '${app.label}'")
                }
            } else if (!AppLockSessionStore.isDeviceSecure(context)) {
                callbacks.onShowToast("Set up a device screen lock in Android Settings first")
            } else {
                stateHolder.setAppLocked(app.key, true)
                callbacks.onShowToast("Locked '${app.label}'")
            }
        },
        onResetUsage = run {
            val appKey = target.app.key
            val isInMostUsed = launcherState.hasActiveUsage(appKey)
            val recentId = target.recentlyUsedItemId
                ?: launcherState.recentlyUsedItems.firstOrNull {
                    it is RecentlyUsedItem.App && it.appKey == appKey
                }?.id
            if (isInMostUsed || recentId != null) {
                {
                    stateHolder.resetItemUsage(
                        usageKey = if (isInMostUsed) appKey else null,
                        recentItemId = recentId
                    )
                    callbacks.onShowToast("Reset usage for '${target.app.label}'")
                }
            } else {
                null
            }
        },
        isEditLocked = launcherState.settings.lockLayoutEditing
    )
}

@Composable
private fun LauncherFolderMenuOverlay(
    target: FolderContextTarget,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    notifiedAppKeys: List<String>,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val folder = launcherState.resolveFolder(
        folderId = target.folderId,
        availableAppKeys = appsByKey.keys,
        notifiedAppKeys = notifiedAppKeys
    )
    if (folder == null) {
        LaunchedEffect(target.folderId) { ui.activeContextMenu = null }
    } else {
        val isSmart = SmartFolders.isSmartFolder(folder.id)
        val isMostUsedSmart = SmartFolders.isMostUsedFolder(folder.id)
        val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
        val parentFolder = target.parentFolderId?.let { launcherState.folders[it] }
        val currentCanvasTitle = target.canvasContainerId?.let { cid ->
            launcherState.smartHubWidgets.firstOrNull { it.id == cid }?.title ?: "Canvas"
        }
        val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
        val homeFolderItemId = remember(target.homeItemId, target.location, target.folderId, launcherState.pages) {
            target.homeItemId ?: if (target.location == FolderLocation.HOME && target.parentFolderId == null && target.canvasContainerId == null) {
                launcherState.pages
                    .asSequence()
                    .flatMap { it.items.asSequence() }
                    .filterIsInstance<HomeItem.FolderRef>()
                    .firstOrNull { it.folderId == target.folderId }
                    ?.id
            } else {
                null
            }
        }
        FolderOptionsOverlay(
            folder = folder,
            location = target.location,
            isLinked = launcherState.isFolderLinked(folder.id),
            parentFolderName = parentFolder?.name ?: currentCanvasTitle,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            touchPosition = menuTouchPos,
            iconShape = launcherState.settings.iconShape,
            appsByKey = appsByKey,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            allFolders = launcherState.folders,
            onDismiss = { ui.activeContextMenu = null },
            onResizeHomeFolder = if (homeFolderItemId != null && target.parentFolderId == null && target.canvasContainerId == null) {
                {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = homeFolderItemId
                }
            } else {
                null
            },
            onOpen = {
                if (target.parentFolderId != null && ui.openFolderTarget?.folderId == target.parentFolderId) {
                    ui.pushNestedFolder(folder.id)
                } else {
                    ui.openFolderTarget = target.copy(touchPosition = menuTouchPos)
                }
            },
            onFolderSettings = { ui.openDialog(LauncherDialog.FolderSettings(folder.id)) },
            onCreateSubfolder = if (!isSmart) {
                { ui.openDialog(LauncherDialog.CreateSubfolder(folder.id)) }
            } else {
                null
            },
            onMoveToFolder = if (!isSmart) {
                { ui.openDialog(LauncherDialog.MoveFolderToParent(folder.id)) }
            } else {
                null
            },
            onRemoveFromParentFolder = when {
                parentFolder != null -> {
                    {
                        stateHolder.removeChildFolderFromParent(parentFolder.id, folder.id)
                        callbacks.onShowToast("Removed '${folder.name}' from ${parentFolder.name}")
                    }
                }
                target.canvasContainerId != null && target.canvasIconId != null -> {
                    {
                        stateHolder.deleteSmartHubCanvasIcon(target.canvasContainerId, target.canvasIconId)
                        callbacks.onShowToast("Removed '${folder.name}' from ${currentCanvasTitle ?: "canvas"}")
                    }
                }
                else -> null
            },
            onAddWidget = { ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.FolderTarget(folder.id))) },
            onRename = { ui.openDialog(LauncherDialog.RenameFolder(folder.id)) },
            onManageApps = { ui.openDialog(LauncherDialog.ManageFolderApps(folder.id)) },
            onLinkToOther = {
                if (target.location == FolderLocation.DRAWER) {
                    if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                        callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
                    }
                } else {
                    if (stateHolder.linkFolderToDrawer(folder.id)) {
                        callbacks.onShowToast("Linked '${folder.name}' to App Drawer")
                    }
                }
            },
            onUnlinkCurrent = {
                if (target.location == FolderLocation.HOME) {
                    stateHolder.unlinkFolderFromHome(folder.id)
                    callbacks.onShowToast("Removed from Home")
                } else {
                    stateHolder.unlinkFolderFromDrawer(folder.id)
                    callbacks.onShowToast("Hidden from Drawer")
                }
            },
            onDeleteEverywhere = {
                ui.openDialog(LauncherDialog.DeleteFolderConfirm(folder.id))
            },
            onResetMostUsed = if (isMostUsedSmart) {
                {
                    stateHolder.clearMostUsedHistory()
                    callbacks.onShowToast("Most-used history cleared")
                }
            } else {
                null
            },
            onPreviewAllNotifications = if (isNotifSmart) {
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.openDialog(LauncherDialog.AllNotifications)
                }
            } else {
                null
            },
            onClearAllNotifications = if (isNotifSmart && notifiedAppKeys.isNotEmpty()) {
                {
                    NotificationHub.clearAllClearable()
                    callbacks.onShowToast("Cleared notifications")
                }
            } else {
                null
            },
            isHiddenInDrawer = launcherState.isFolderHiddenInDrawer(folder.id),
            onToggleHideInDrawer = if (
                target.location == FolderLocation.DRAWER &&
                parentFolder == null &&
                !isSmart &&
                folder.id in launcherState.drawerFolderIds
            ) {
                {
                    val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forFolder(folder.id))
                    callbacks.onShowToast(
                        if (hidden) "Hidden '${folder.name}' from App Drawer"
                        else "Unhidden '${folder.name}' in App Drawer"
                    )
                }
            } else {
                null
            },
            onRemoveFromRecentlyUsed = target.recentlyUsedItemId?.let { recentId ->
                {
                    stateHolder.removeRecentlyUsedItem(recentId)
                    callbacks.onShowToast("Removed from recently used")
                }
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }
}

@Composable
private fun LauncherContactMenuOverlay(
    target: ContactMenuTarget,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val createFolderForPicker = createFolderForPickerLambda(stateHolder, currentPageIndex)
    val contact = target.contact
    val usageKey = MostUsedKeys.forContact(contact.lookupKey)
    val isInMostUsed = launcherState.hasActiveUsage(usageKey)
    val recentEntryId = target.recentlyUsedItemId
        ?: launcherState.recentlyUsedItems.firstOrNull {
            it is RecentlyUsedItem.Contact && it.lookupKey == contact.lookupKey
        }?.id
    val isInRecent = recentEntryId != null
    val photo = ui.cachedContactPhotos[contact.lookupKey]
        ?: ui.contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
    val isFromCanvas = target.canvasContainerId != null && target.canvasIconId != null
    val isTransientMostUsedOrRecent = !isFromCanvas &&
        target.homeItemId == null &&
        target.folderId == null &&
        !target.isInDrawer
    val canRemove = isFromCanvas ||
        target.homeItemId != null ||
        target.folderId != null ||
        target.isInDrawer ||
        (isTransientMostUsedOrRecent && (isInMostUsed || isInRecent))

    val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
    val savedDefaultAction = launcherState.contactDefaultActions[contact.lookupKey]
    val isInAnyFolder = target.folderId != null ||
        launcherState.folders.values.any { contact.lookupKey in it.contactLookupKeys }
    ContactOptionsOverlay(
        contact = contact,
        photo = photo,
        iconShape = launcherState.settings.iconShape,
        defaultActionLabel = savedDefaultAction?.displaySummary(),
        onChooseAction = { ui.openDialog(LauncherDialog.ContactActions(contact)) },
        onClearDefaultAction = savedDefaultAction?.let {
            {
                stateHolder.setContactDefaultAction(contact.lookupKey, null)
                callbacks.onShowToast("Cleared default action for ${contact.displayName}")
            }
        },
        isOnHomeContext = target.homeItemId != null,
        isInDrawerContext = target.isInDrawer && !isFromCanvas,
        isInFolderContext = target.folderId != null,
        isAlreadyInDrawer = launcherState.isContactInDrawer(contact.lookupKey) || isInAnyFolder,
        isPointerStillDown = isLongPressHeld,
        anchorRect = target.anchorRect,
        touchPosition = menuTouchPos,
        folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
        currentPageIndex = currentPageIndex,
        defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
        onCreateFolder = createFolderForPicker,
        onDismiss = { ui.activeContextMenu = null },
        onOpenContact = {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            stateHolder.recordContactInteraction(contact)
            callbacks.onOpenContact(contact)
        },
        onDial = if (!contact.primaryPhone.isNullOrBlank()) {
            {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onDialContact(contact.primaryPhone)
            }
        } else {
            null
        },
        onMessage = if (!contact.primaryPhone.isNullOrBlank()) {
            {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onMessageContact(contact.primaryPhone)
            }
        } else {
            null
        },
        onPinOrMoveToHome = if (target.homeItemId == null) {
            {
                if (target.folderId != null) {
                    if (stateHolder.moveFolderContactToHome(target.folderId, contact.lookupKey, currentPageIndex, removeFromSourceFolder = false)) {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        callbacks.onShowToast("Pinned '${contact.displayName}' to Page ${currentPageIndex + 1}")
                    } else {
                        callbacks.onShowToast("'${contact.displayName}' is already on this page")
                    }
                } else {
                    val added = stateHolder.addContactToHome(contact, currentPageIndex)
                    callbacks.onShowToast(
                        if (added) "Pinned '${contact.displayName}' to Page ${currentPageIndex + 1}"
                        else "'${contact.displayName}' is already on this page"
                    )
                }
            }
        } else {
            null
        },
        onAddToDrawer = if (!launcherState.isContactInDrawer(contact.lookupKey) && !isInAnyFolder) {
            {
                stateHolder.addContactToDrawer(contact)
                callbacks.onShowToast("Added '${contact.displayName}' to App Drawer")
            }
        } else {
            null
        },
        onMoveToFolder = { folderId ->
            val moved = if (target.homeItemId != null || target.folderId != null || target.isInDrawer) {
                stateHolder.dropContactIntoFolder(
                    folderId = folderId,
                    lookupKey = contact.lookupKey,
                    draggedHomeItemId = target.homeItemId,
                    sourceFolderId = target.folderId,
                    removeFromDrawer = target.isInDrawer
                )
            } else {
                stateHolder.addContactToFolder(contact, folderId)
            }
            if (moved) {
                val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                callbacks.onShowToast("Added '${contact.displayName}' to $fName")
            }
        },
        onRemove = if (canRemove) {
            {
                when {
                    target.canvasContainerId != null && target.canvasIconId != null -> {
                        stateHolder.deleteSmartHubCanvasIcon(target.canvasContainerId, target.canvasIconId)
                        callbacks.onShowToast("Removed '${contact.displayName}' from canvas")
                    }
                    target.homeItemId != null -> {
                        stateHolder.removeHomeItem(target.homeItemId)
                        callbacks.onShowToast("Removed '${contact.displayName}' from Home")
                    }
                    target.folderId != null -> {
                        stateHolder.removeContactFromFolder(target.folderId, contact.lookupKey)
                        callbacks.onShowToast("Removed '${contact.displayName}' from folder")
                    }
                    target.isInDrawer -> {
                        ui.openDialog(LauncherDialog.DeleteContactConfirm(contact.lookupKey))
                    }
                    isInMostUsed || isInRecent -> {
                        if (isInMostUsed) stateHolder.removeFromMostUsed(usageKey)
                        if (recentEntryId != null) stateHolder.removeRecentlyUsedItem(recentEntryId)
                        val sourceLabel = when {
                            isInMostUsed && isInRecent -> "Most Used & Recent"
                            isInMostUsed -> "Most Used"
                            else -> "Recently Used"
                        }
                        callbacks.onShowToast("Removed '${contact.displayName}' from $sourceLabel")
                    }
                }
            }
        } else {
            null
        },
        onDeleteEverywhere = if (
            target.homeItemId != null ||
            target.folderId != null ||
            target.isInDrawer ||
            launcherState.isContactInDrawer(contact.lookupKey) ||
            contact.lookupKey in launcherState.cachedContacts
        ) {
            {
                ui.openDialog(LauncherDialog.DeleteContactConfirm(contact.lookupKey))
            }
        } else {
            null
        },
        isPinnedInDrawer = launcherState.isContactPinnedInDrawer(contact.lookupKey),
        onTogglePinInDrawer = {
            val pinned = stateHolder.togglePinContactInDrawer(contact)
            callbacks.onShowToast(
                if (pinned) "Pinned '${contact.displayName}' in App Drawer"
                else "Unpinned '${contact.displayName}' from App Drawer"
            )
        },
        onReorderPinnedItems = if (launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
            { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) }
        } else {
            null
        },
        isHiddenInDrawer = launcherState.isContactHiddenInDrawer(contact.lookupKey),
        onToggleHideInDrawer = if (
            target.homeItemId == null &&
            target.folderId == null &&
            launcherState.isContactInDrawer(contact.lookupKey)
        ) {
            {
                val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forContact(contact.lookupKey))
                callbacks.onShowToast(
                    if (hidden) "Hidden '${contact.displayName}' from App Drawer"
                    else "Unhidden '${contact.displayName}' in App Drawer"
                )
            }
        } else {
            null
        },
        onResetUsage = if (isTransientMostUsedOrRecent || (!isInMostUsed && recentEntryId == null)) {
            null
        } else {
            {
                stateHolder.resetItemUsage(
                    usageKey = if (isInMostUsed) usageKey else null,
                    recentItemId = recentEntryId
                )
                callbacks.onShowToast("Reset usage for '${contact.displayName}'")
            }
        },
        isEditLocked = launcherState.settings.lockLayoutEditing
    )
}

@Composable
private fun LauncherShortcutMenuOverlay(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    callbacks: LauncherActivityCallbacks,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder
) {
    val target = (ui.activeContextMenu as? ContextMenuTarget.Shortcut)?.target ?: return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val sc = launcherState.pinnedShortcuts[target.shortcutId]
    if (sc == null) {
        LaunchedEffect(target.shortcutId) { ui.activeContextMenu = null }
    } else {
        val resolvedPkg = if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
            sc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() } ?: sc.packageName
        } else {
            sc.packageName
        }
        val parentApp = appsByKey.values.firstOrNull { it.packageName == resolvedPkg }
        val parentIcon = appIconByPackage[resolvedPkg]
        val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
        PinnedShortcutOptionsOverlay(
            shortcut = sc,
            icon = ui.shortcutIcons[sc.id],
            parentAppIcon = parentIcon,
            parentAppLabel = parentApp?.label,
            onOpenParentApp = parentApp?.let { app ->
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                }
            },
            iconShape = launcherState.settings.iconShape,
            isOnHomeContext = target.homeItemId != null,
            isInDrawerContext = target.isInDrawer && target.canvasContainerId == null,
            isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id) ||
                target.folderId != null ||
                launcherState.folders.values.any { sc.id in it.shortcutIds },
            isMostUsedOnly = target.isMostUsedOnly,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            touchPosition = menuTouchPos,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.activeContextMenu = null },
            onOpen = {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                onLaunchPinnedShortcut(sc)
            },
            onMoveToHome = when {
                target.folderId != null -> {
                    {
                        val added = stateHolder.moveFolderShortcutToHome(
                            folderId = target.folderId,
                            shortcutId = sc.id,
                            targetPageIndex = currentPageIndex,
                            removeFromSourceFolder = false
                        )
                        if (added) {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            callbacks.onShowToast("Pinned '${sc.label}' to Page ${currentPageIndex + 1}")
                        } else {
                            callbacks.onShowToast("'${sc.label}' is already on this page")
                        }
                    }
                }
                target.isInDrawer || target.isMostUsedOnly -> {
                    {
                        val added = stateHolder.pinDrawerShortcutToHome(sc.id, currentPageIndex)
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                        callbacks.onShowToast(
                            if (added) "Pinned '${sc.label}' to Page ${currentPageIndex + 1}"
                            else "'${sc.label}' is already on this page"
                        )
                    }
                }
                else -> null
            },
            onAddToDrawer = if (!target.isInDrawer && target.folderId == null && launcherState.folders.values.none { sc.id in it.shortcutIds }) {
                {
                    if (stateHolder.linkPinnedShortcutToDrawer(sc.id)) {
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                        callbacks.onShowToast("Added '${sc.label}' to App Drawer")
                    } else {
                        callbacks.onShowToast("'${sc.label}' is already in App Drawer")
                    }
                }
            } else {
                null
            },
            onMoveToFolder = { folderId ->
                if (stateHolder.dropPinnedShortcutIntoFolder(
                        folderId = folderId,
                        shortcutId = sc.id,
                        draggedHomeItemId = target.homeItemId,
                        removeFromDrawer = target.isInDrawer
                    )
                ) {
                    syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                    val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Moved '${sc.label}' into $fName")
                }
            },
            onRemove = {
                val pkg = sc.packageName
                when {
                    target.canvasContainerId != null && target.canvasIconId != null -> {
                        stateHolder.deleteSmartHubCanvasIcon(target.canvasContainerId, target.canvasIconId)
                        callbacks.onShowToast("Removed '${sc.label}' from canvas")
                    }
                    target.homeItemId != null -> {
                        stateHolder.removeHomeItem(target.homeItemId)
                        callbacks.onShowToast("Removed '${sc.label}' from Home")
                    }
                    target.folderId != null -> {
                        stateHolder.removeShortcutFromFolder(target.folderId, sc.id)
                        callbacks.onShowToast("Removed '${sc.label}' from folder")
                    }
                    target.isMostUsedOnly -> {
                        val scUsageKey = MostUsedKeys.forShortcut(sc.id)
                        val wasInMostUsed = launcherState.hasActiveUsage(scUsageKey)
                        val scRecentId = target.recentlyUsedItemId
                            ?: launcherState.recentlyUsedItems.firstOrNull {
                                it is RecentlyUsedItem.Shortcut && it.shortcutId == sc.id
                            }?.id
                        if (wasInMostUsed) stateHolder.removeFromMostUsed(scUsageKey)
                        if (scRecentId != null) stateHolder.removeRecentlyUsedItem(scRecentId)
                        val sourceLabel = when {
                            wasInMostUsed && scRecentId != null -> "Most Used & Recent"
                            wasInMostUsed -> "Most Used"
                            else -> "Recently Used"
                        }
                        callbacks.onShowToast("Removed '${sc.label}' from $sourceLabel")
                    }
                    target.isInDrawer -> {
                        ui.openDialog(LauncherDialog.DeleteShortcutConfirm(sc.id))
                    }
                }
                if (!target.isInDrawer) {
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                }
            },
            onDeleteEverywhere = {
                ui.openDialog(LauncherDialog.DeleteShortcutConfirm(sc.id))
            },
            isPinnedInDrawer = launcherState.isShortcutPinnedInDrawer(sc.id),
            onTogglePinInDrawer = {
                val pinned = stateHolder.togglePinShortcutInDrawer(sc.id)
                callbacks.onShowToast(
                    if (pinned) "Pinned '${sc.label}' in App Drawer"
                    else "Unpinned '${sc.label}' from App Drawer"
                )
            },
            onReorderPinnedItems = if (launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
                { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) }
            } else {
                null
            },
            isHiddenInDrawer = launcherState.isShortcutHiddenInDrawer(sc.id),
            onToggleHideInDrawer = if (
                target.isInDrawer &&
                launcherState.isShortcutInDrawer(sc.id)
            ) {
                {
                    val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forShortcut(sc.id))
                    callbacks.onShowToast(
                        if (hidden) "Hidden '${sc.label}' from App Drawer"
                        else "Unhidden '${sc.label}' in App Drawer"
                    )
                }
            } else {
                null
            },
            onResetUsage = if (target.isMostUsedOnly && target.canvasContainerId == null && target.homeItemId == null && target.folderId == null && !target.isInDrawer) {
                null
            } else {
                val scUsageKey = MostUsedKeys.forShortcut(sc.id)
                val wasInMostUsed = launcherState.hasActiveUsage(scUsageKey)
                val scRecentId = target.recentlyUsedItemId
                    ?: launcherState.recentlyUsedItems.firstOrNull {
                        it is RecentlyUsedItem.Shortcut && it.shortcutId == sc.id
                    }?.id
                if (wasInMostUsed || scRecentId != null) {
                    {
                        stateHolder.resetItemUsage(
                            usageKey = if (wasInMostUsed) scUsageKey else null,
                            recentItemId = scRecentId
                        )
                        callbacks.onShowToast("Reset usage for '${sc.label}'")
                    }
                } else {
                    null
                }
            },
            onOpenAccessibilitySettings = if (LauncherBuiltinShortcuts.resolveAction(sc)?.needsAccessibility == true && !hasLockAccessibility) {
                callbacks.onOpenAccessibilitySettings
            } else {
                null
            },
            onOpenNotificationAccessSettings = if (LauncherBuiltinShortcuts.resolveAction(sc)?.needsNotificationAccess == true && !hasNotificationAccess) {
                callbacks.onOpenNotificationAccessSettings
            } else {
                null
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }
}
