package com.anu.launcher.overlays

import android.appwidget.AppWidgetManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.anu.launcher.ui.theme.LocalLauncherTransitions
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
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.feature.notifications.LocalNotificationLiveFeed
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.core.ui.AppLongPressMenuOverlay
import com.anu.launcher.core.ui.ContactOptionsOverlay
import com.anu.launcher.feature.folder.FolderOptionsOverlay
import com.anu.launcher.core.ui.PinnedShortcutOptionsOverlay
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.data.addAppToFolder
import com.anu.launcher.data.addAppToHome
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.bringHomeItemToFront
import com.anu.launcher.data.clearUsageHistory
import com.anu.launcher.data.sendHomeItemToBack
import com.anu.launcher.data.createDrawerFolder
import com.anu.launcher.data.createHomeFolder
import com.anu.launcher.data.dropContactIntoFolder
import com.anu.launcher.data.dropPinnedShortcutIntoFolder
import com.anu.launcher.data.linkFolderToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.linkPinnedShortcutToDrawer
import com.anu.launcher.data.moveFolderContactToHome
import com.anu.launcher.data.moveFolderShortcutToHome
import com.anu.launcher.data.pinDrawerShortcutToHome
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.removeAppFromFolder
import com.anu.launcher.data.removeChildFolderFromParent
import com.anu.launcher.data.removeContactFromFolder
import com.anu.launcher.data.removeFromFrequent
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.removeShortcutFromFolder
import com.anu.launcher.data.toggleHideDrawerItem
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.data.unlinkFolderFromDrawer
import com.anu.launcher.data.unlinkFolderFromHome
import com.anu.launcher.data.setContactDefaultAction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.data.AppLockSessionStore
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.resetItemUsage
import com.anu.launcher.data.togglePinContactInDrawer
import com.anu.launcher.model.HomeItem
import com.anu.launcher.shell.AppMenuTarget
import com.anu.launcher.shell.ContactMenuTarget
import com.anu.launcher.shell.ContextMenuTarget
import com.anu.launcher.shell.FolderContextTarget
import com.anu.launcher.shell.LauncherActivityCallbacks
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LauncherDialog
import com.anu.launcher.shell.LauncherUiState
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.shell.PinnedShortcutMenuTarget
import com.anu.launcher.shell.syncPinnedShortcutsForPkg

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
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    val transitions = LocalLauncherTransitions.current
    val liveFolderTarget = ui.openFolderTarget
    val isDraggingOutOfFolder = remember(ui) {
        androidx.compose.runtime.derivedStateOf { ui.activeDrag?.isDraggingOutOfFolder == true }
    }.value
    val hasEnteredDragMode = remember(ui) {
        androidx.compose.runtime.derivedStateOf { ui.activeDrag?.hasEnteredDragMode == true }
    }.value
    val lastFolderHolder = remember { arrayOfNulls<FolderContextTarget>(1) }
    val wasDraggingFolderOutHolder = remember { BooleanArray(1) }
    if (liveFolderTarget != null) {
        lastFolderHolder[0] = liveFolderTarget
        wasDraggingFolderOutHolder[0] = isDraggingOutOfFolder
    }

    // In-window Open Folder overlay with smooth exit transition
    AnimatedVisibility(
        visible = liveFolderTarget != null,
        enter = EnterTransition.None,
        exit = if (wasDraggingFolderOutHolder[0]) ExitTransition.None else transitions.popupExit()
    ) {
        DisposableEffect(Unit) {
            onDispose {
                if (ui.openFolderTarget == null) {
                    lastFolderHolder[0] = null
                    wasDraggingFolderOutHolder[0] = false
                }
            }
        }
        val target = liveFolderTarget ?: lastFolderHolder[0] ?: return@AnimatedVisibility
        LauncherFolderOverlayHost(
            target = target,
            ui = ui,
            stateHolder = stateHolder,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            resolveDragThresholdPx = resolveDragThresholdPx,
            currentPageIndex = currentPageIndex,
            hasNotificationAccess = hasNotificationAccess,
            resumeTick = resumeTick,
            callbacks = callbacks,
            onLaunchOrPreviewApp = onLaunchOrPreviewApp,
            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
            onOpenContact = onOpenContact,
            onEndDrag = onEndDrag
        )
    }

    val activeMenu = ui.activeContextMenu
    val lastMenuHolder = remember { arrayOfNulls<ContextMenuTarget>(1) }
    if (activeMenu != null) {
        lastMenuHolder[0] = activeMenu
    }
    AnimatedVisibility(
        visible = activeMenu != null,
        enter = EnterTransition.None,
        exit = if (hasEnteredDragMode) ExitTransition.None else transitions.popupExit()
    ) {
        DisposableEffect(Unit) {
            onDispose {
                if (ui.activeContextMenu == null) {
                    lastMenuHolder[0] = null
                }
            }
        }
        when (val menu = activeMenu ?: lastMenuHolder[0]) {
            is ContextMenuTarget.App -> LauncherAppMenuOverlay(
                target = menu.target,
                ui = ui,
                stateHolder = stateHolder,
                currentPageIndex = currentPageIndex,
                callbacks = callbacks
            )
            is ContextMenuTarget.Folder -> LauncherFolderMenuOverlay(
                target = menu.target,
                ui = ui,
                stateHolder = stateHolder,
                appsByKey = appsByKey,
                currentPageIndex = currentPageIndex,
                callbacks = callbacks
            )
            is ContextMenuTarget.Shortcut -> LauncherShortcutMenuOverlay(
                target = menu.target,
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
                target = menu.target,
                ui = ui,
                stateHolder = stateHolder,
                currentPageIndex = currentPageIndex,
                callbacks = callbacks
            )
            is ContextMenuTarget.HomeWidget -> LauncherWidgetMenusOverlay(
                targetItemId = menu.itemId,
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
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.stateWithUsage
    val isLongPressHeld = remember(ui) {
        androidx.compose.runtime.derivedStateOf {
            ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
        }
    }.value
    val createFolderForPicker = createFolderForPickerLambda(stateHolder, currentPageIndex)
    val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
    val currentFolder = target.folderId?.let { launcherState.folders[it] }
    val sortedFolders = remember(launcherState.folders) {
        launcherState.folders.values.sortedBy { it.name.lowercase() }
    }
    AppLongPressMenuOverlay(
        app = target.app,
        shortcuts = ui.appMenuShortcuts,
        createShortcuts = ui.appMenuCreateShortcuts,
        appWidgets = ui.appMenuWidgets,
        hasShortcutPermission = ui.hasShortcutPermission,
        isOnHomeContext = target.homeItemId != null,
        inUserFolderName = currentFolder?.name,
        isPointerStillDown = isLongPressHeld,
        anchorRect = target.anchorRect,
        touchPosition = menuTouchPos,
        iconShape = launcherState.settings.iconShape,
        folders = sortedFolders,
        defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
        onCreateFolder = createFolderForPicker,
        onDismiss = { ui.activeContextMenu = null },
        onLaunchApp = {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            callbacks.onLaunchApp(target.app)
        },
        onLaunchShortcut = { shortcut ->
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            callbacks.onLaunchShortcut(shortcut)
        },
        onPinShortcutToHome = { shortcut ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
            stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName, pinned.userSerialNumber)
            callbacks.onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
        },
        onPinShortcutToDrawer = { shortcut ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            val added = stateHolder.addPinnedShortcutToDrawer(pinned)
            stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName, pinned.userSerialNumber)
            callbacks.onShowToast(
                if (added) "Added '${pinned.label}' to App Drawer"
                else "'${pinned.label}' is already in App Drawer"
            )
        },
        onPinShortcutToFolder = { shortcut, folderId ->
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
            if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
                stateHolder.hydrateShortcutIconAsync(context, shortcut.shortcutInfo)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName, pinned.userSerialNumber)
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
        onRemoveFromCurrentFolder = if (currentFolder != null) {
            {
                stateHolder.removeAppFromFolder(currentFolder.id, target.app.key)
                callbacks.onShowToast("Removed from ${currentFolder.name}")
            }
        } else {
            null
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
        onAppInfo = { dispatch(LauncherCommand.OpenAppInfo(target.app)) },
        onOpenInStore = { dispatch(LauncherCommand.OpenInStore(target.app)) },
        onUninstall = if (remember(target.app.key, target.app.isSystemApp) { AppRepository.canUninstallApp(context, target.app) }) {
            { dispatch(LauncherCommand.UninstallApp(target.app)) }
        } else {
            null
        },
        isPinnedInDrawer = launcherState.isAppPinnedInDrawer(target.app.key),
        onTogglePinInDrawer = { toggleFavouriteWithToast(target.app.label, callbacks) { stateHolder.togglePinAppInDrawer(target.app.key) } },
        onReorderPinnedItems = reorderPinnedDrawerAction(launcherState, ui),
        isHiddenInDrawer = launcherState.isAppHiddenInDrawer(target.app.key),
        onToggleHideInDrawer = toggleHideDrawerAction(target.isInDrawer, DrawerHiddenItemKeys.forApp(target.app.key), target.app.label, stateHolder, callbacks),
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
        onResetUsage = resetUsageAction(launcherState.hasActiveUsage(target.app.key), target.app.key, target.app.label, stateHolder, callbacks),
        onResize = target.homeItemId?.let { homeId -> { ui.resizingWidgetId = homeId } },
        onBringToFront = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = true, stateHolder = stateHolder, callbacks = callbacks),
        onSendToBack = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = false, stateHolder = stateHolder, callbacks = callbacks),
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
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.stateWithUsage
    val notifiedAppKeys = if (SmartFolders.isNotificationsFolder(target.folderId)) {
        LocalNotificationLiveFeed.current.notifiedAppKeys
    } else {
        emptyList()
    }
    val isLongPressHeld = remember(ui) {
        androidx.compose.runtime.derivedStateOf {
            ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
        }
    }.value
    val effectiveKeys = if (target.folderId == SmartFolders.OTHER_APPS_ID) {
        SmartFolders.personalAndCloneAppKeys(appsByKey)
    } else {
        appsByKey.keys
    }
    val folder = launcherState.resolveFolder(
        folderId = target.folderId,
        availableAppKeys = effectiveKeys,
        notifiedAppKeys = notifiedAppKeys
    )
    if (folder == null) {
        LaunchedEffect(target.folderId) { ui.activeContextMenu = null }
    } else {
        val isSmart = SmartFolders.isSmartFolder(folder.id)
        val isFrequentSmart = SmartFolders.isFrequentFolder(folder.id)
        val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
        val parentFolder = target.parentFolderId?.let { launcherState.folders[it] }
        val menuTouchPos = remember(target) { target.touchPosition ?: ui.layout.lastTouchRootPos }
        val homeFolderItemId = remember(target.homeItemId, target.location, target.folderId, launcherState.pages) {
            target.homeItemId ?: if (target.location == FolderLocation.HOME && target.parentFolderId == null) {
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
            parentFolderName = parentFolder?.name,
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
            onResizeHomeFolder = if (homeFolderItemId != null && target.parentFolderId == null) {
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
            onRemoveFromParentFolder = if (parentFolder != null) {
                {
                    stateHolder.removeChildFolderFromParent(parentFolder.id, folder.id)
                    callbacks.onShowToast("Removed '${folder.name}' from ${parentFolder.name}")
                }
            } else {
                null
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
            onResetFrequent = if (isFrequentSmart) {
                {
                    stateHolder.clearUsageHistory()
                    callbacks.onShowToast("Frequent history cleared")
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
            onRemoveFromFrequent = if (!isSmart && launcherState.hasActiveUsage(UsageKeys.forFolder(folder.id))) {
                {
                    stateHolder.removeFromFrequent(UsageKeys.forFolder(folder.id))
                    callbacks.onShowToast("Removed '${folder.name}' from Frequent")
                }
            } else {
                null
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
    val launcherState = stateHolder.stateWithUsage
    val isLongPressHeld = remember(ui) {
        androidx.compose.runtime.derivedStateOf {
            ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
        }
    }.value
    val createFolderForPicker = createFolderForPickerLambda(stateHolder, currentPageIndex)
    val contact = target.contact
    val usageKey = UsageKeys.forContact(contact.lookupKey)
    val isInFrequent = launcherState.hasActiveUsage(usageKey)
    val photo = ui.cachedContactPhotos[contact.lookupKey]
        ?: ui.contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
    val isTransientFrequent = target.homeItemId == null &&
        target.folderId == null &&
        !target.isInDrawer
    val canRemove = target.homeItemId != null ||
        target.folderId != null ||
        target.isInDrawer ||
        (isTransientFrequent && isInFrequent)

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
        isInDrawerContext = target.isInDrawer,
        isInFolderContext = target.folderId != null,
        isAlreadyInDrawer = launcherState.isContactInDrawer(contact.lookupKey) || isInAnyFolder,
        isPointerStillDown = isLongPressHeld,
        anchorRect = target.anchorRect,
        touchPosition = menuTouchPos,
        folders = remember(launcherState.folders) { launcherState.folders.values.sortedBy { it.name.lowercase() } },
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
        onDial = contact.primaryPhone?.takeIf { it.isNotBlank() }?.let { phone ->
            {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onDialContact(phone)
            }
        },
        onMessage = contact.primaryPhone?.takeIf { it.isNotBlank() }?.let { phone ->
            {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onMessageContact(phone)
            }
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
                    isInFrequent -> {
                        stateHolder.removeFromFrequent(usageKey)
                        callbacks.onShowToast("Removed '${contact.displayName}' from Frequent")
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
        onTogglePinInDrawer = { toggleFavouriteWithToast(contact.displayName, callbacks) { stateHolder.togglePinContactInDrawer(contact) } },
        onReorderPinnedItems = reorderPinnedDrawerAction(launcherState, ui),
        isHiddenInDrawer = launcherState.isContactHiddenInDrawer(contact.lookupKey),
        onToggleHideInDrawer = toggleHideDrawerAction(
            target.homeItemId == null && target.folderId == null && launcherState.isContactInDrawer(contact.lookupKey),
            DrawerHiddenItemKeys.forContact(contact.lookupKey), contact.displayName, stateHolder, callbacks
        ),
        onResetUsage = resetUsageAction(!isTransientFrequent && isInFrequent, usageKey, contact.displayName, stateHolder, callbacks),
        onResize = target.homeItemId?.let { homeId -> { ui.resizingWidgetId = homeId } },
        onBringToFront = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = true, stateHolder = stateHolder, callbacks = callbacks),
        onSendToBack = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = false, stateHolder = stateHolder, callbacks = callbacks),
        isEditLocked = launcherState.settings.lockLayoutEditing
    )
}

@Composable
private fun LauncherShortcutMenuOverlay(
    target: PinnedShortcutMenuTarget,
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
    val context = LocalContext.current
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.stateWithUsage
    val isLongPressHeld = remember(ui) {
        androidx.compose.runtime.derivedStateOf {
            ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
        }
    }.value
    val sc = launcherState.pinnedShortcuts[target.shortcutId]
    if (sc == null) {
        LaunchedEffect(target.shortcutId) { ui.activeContextMenu = null }
    } else {
        val resolvedPkg = if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
            sc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() } ?: sc.packageName
        } else {
            sc.packageName
        }
        val parentApp = appsByKey.values.firstOrNull {
            it.packageName == resolvedPkg &&
                (if (sc.userSerialNumber < 0L) it.isPersonalProfile else it.userSerialNumber == sc.userSerialNumber)
        } ?: appsByKey.values.firstOrNull { it.packageName == resolvedPkg }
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
                    callbacks.onLaunchApp(app)
                }
            },
            onOpenInStore = parentApp?.let { app ->
                { dispatch(LauncherCommand.OpenInStore(app)) }
            },
            iconShape = launcherState.settings.iconShape,
            isOnHomeContext = target.homeItemId != null,
            isInDrawerContext = target.isInDrawer,
            isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id) ||
                target.folderId != null ||
                launcherState.folders.values.any { sc.id in it.shortcutIds },
            isFrequentOnly = target.isFrequentOnly,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            touchPosition = menuTouchPos,
            folders = remember(launcherState.folders) { launcherState.folders.values.sortedBy { it.name.lowercase() } },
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
                target.isInDrawer || target.isFrequentOnly -> {
                    {
                        val added = stateHolder.pinDrawerShortcutToHome(sc.id, currentPageIndex)
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName, sc.userSerialNumber)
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
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName, sc.userSerialNumber)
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
                    syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName, sc.userSerialNumber)
                    val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Moved '${sc.label}' into $fName")
                }
            },
            onRemove = {
                val pkg = sc.packageName
                val serial = sc.userSerialNumber
                when {
                    target.homeItemId != null -> {
                        stateHolder.removeHomeItem(target.homeItemId)
                        callbacks.onShowToast("Removed '${sc.label}' from Home")
                    }
                    target.folderId != null -> {
                        stateHolder.removeShortcutFromFolder(target.folderId, sc.id)
                        callbacks.onShowToast("Removed '${sc.label}' from folder")
                    }
                    target.isFrequentOnly -> {
                        val scUsageKey = UsageKeys.forShortcut(sc.id)
                        stateHolder.removeFromFrequent(scUsageKey)
                        callbacks.onShowToast("Removed '${sc.label}' from Frequent")
                    }
                    target.isInDrawer -> {
                        ui.openDialog(LauncherDialog.DeleteShortcutConfirm(sc.id))
                    }
                }
                if (!target.isInDrawer) {
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg, serial)
                }
            },
            onDeleteEverywhere = {
                ui.openDialog(LauncherDialog.DeleteShortcutConfirm(sc.id))
            },
            isPinnedInDrawer = launcherState.isShortcutPinnedInDrawer(sc.id),
            onTogglePinInDrawer = { toggleFavouriteWithToast(sc.label, callbacks) { stateHolder.togglePinShortcutInDrawer(sc.id) } },
            onReorderPinnedItems = reorderPinnedDrawerAction(launcherState, ui),
            isHiddenInDrawer = launcherState.isShortcutHiddenInDrawer(sc.id),
            onToggleHideInDrawer = toggleHideDrawerAction(
                target.isInDrawer && launcherState.isShortcutInDrawer(sc.id),
                DrawerHiddenItemKeys.forShortcut(sc.id), sc.label, stateHolder, callbacks
            ),
            onResetUsage = run {
                val allowReset = !(target.isFrequentOnly && target.homeItemId == null && target.folderId == null && !target.isInDrawer)
                val scUsageKey = UsageKeys.forShortcut(sc.id)
                resetUsageAction(allowReset && launcherState.hasActiveUsage(scUsageKey), scUsageKey, sc.label, stateHolder, callbacks)
            },
            onOpenAccessibilitySettings = if (LauncherBuiltinShortcuts.resolveAction(sc)?.needsAccessibility == true && !hasLockAccessibility) ({ dispatch(LauncherCommand.OpenAccessibilitySettings) }) else null,
            onOpenNotificationAccessSettings = if (LauncherBuiltinShortcuts.resolveAction(sc)?.needsNotificationAccess == true && !hasNotificationAccess) ({ dispatch(LauncherCommand.RequestNotificationAccess) }) else null,
            onResize = target.homeItemId?.let { homeId -> { ui.resizingWidgetId = homeId } },
            onBringToFront = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = true, stateHolder = stateHolder, callbacks = callbacks),
            onSendToBack = resolveHomeLayerAction(launcherState, target.homeItemId, bringToFront = false, stateHolder = stateHolder, callbacks = callbacks),
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }
}

private fun resolveHomeLayerAction(
    launcherState: com.anu.launcher.model.LauncherState,
    homeItemId: String?,
    bringToFront: Boolean,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
): (() -> Unit)? {
    if (homeItemId == null) return null
    val page = launcherState.pages.firstOrNull { p -> p.items.any { it.id == homeItemId } } ?: return null
    val item = page.items.firstOrNull { it.id == homeItemId } ?: return null
    val sameTier = page.items.filter { it.pinMode == item.pinMode }
    val bounds = item.freeform
    val hasOverlap = sameTier.any {
        it.id != item.id && it.freeform.overlaps(bounds)
    }
    if (!hasOverlap) return null
    return if (bringToFront) {
        if (sameTier.lastOrNull()?.id != item.id) {
            {
                stateHolder.bringHomeItemToFront(item.id)
                callbacks.onShowToast("Brought to front")
            }
        } else null
    } else {
        if (sameTier.firstOrNull()?.id != item.id) {
            {
                stateHolder.sendHomeItemToBack(item.id)
                callbacks.onShowToast("Sent to back")
            }
        } else null
    }
}

private inline fun toggleFavouriteWithToast(label: String, callbacks: LauncherActivityCallbacks, toggle: () -> Boolean) {
    val pinned = toggle()
    callbacks.onShowToast(if (pinned) "Added '$label' to Favourites" else "Removed '$label' from Favourites")
}

private fun reorderPinnedDrawerAction(launcherState: com.anu.launcher.model.LauncherState, ui: LauncherUiState): (() -> Unit)? =
    if (launcherState.orderedPinnedDrawerItemTokens().size >= 2) ({ ui.openDialog(LauncherDialog.ReorderPinnedDrawer) }) else null

private fun toggleHideDrawerAction(
    enabled: Boolean,
    hiddenKey: String,
    label: String,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
): (() -> Unit)? = if (enabled) {
    {
        val hidden = stateHolder.toggleHideDrawerItem(hiddenKey)
        callbacks.onShowToast(if (hidden) "Hidden '$label' from App Drawer" else "Unhidden '$label' in App Drawer")
    }
} else null

private fun resetUsageAction(
    enabled: Boolean,
    usageKey: String,
    label: String,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
): (() -> Unit)? = if (enabled) {
    {
        stateHolder.resetItemUsage(usageKey)
        callbacks.onShowToast("Reset usage for '$label'")
    }
} else null


