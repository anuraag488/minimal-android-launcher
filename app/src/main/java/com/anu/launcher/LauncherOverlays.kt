package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.AppLongPressMenuOverlay
import com.anu.launcher.ui.components.ContactOptionsOverlay
import com.anu.launcher.ui.components.DragFloatingPreview
import com.anu.launcher.ui.components.FolderOpenOverlay
import com.anu.launcher.ui.components.FolderOptionsOverlay
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.PinnedShortcutOptionsOverlay
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.WidgetOptionsOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlin.math.roundToInt
import com.anu.launcher.data.addAppToFolder
import com.anu.launcher.data.addAppToHome
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.clearAppLaunchCounts
import com.anu.launcher.data.createDrawerFolder
import com.anu.launcher.data.createHomeFolder
import com.anu.launcher.data.deleteNotificationCardContainer
import com.anu.launcher.data.deleteSmartHubCanvasIcon
import com.anu.launcher.data.deleteSmartHubWidget
import com.anu.launcher.data.deleteSmartHubWidgetSlot
import com.anu.launcher.data.dropContactIntoFolder
import com.anu.launcher.data.dropPinnedShortcutIntoFolder
import com.anu.launcher.data.linkFolderToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.linkPinnedShortcutToDrawer
import com.anu.launcher.data.moveFolderContactToHome
import com.anu.launcher.data.moveFolderShortcutToHome
import com.anu.launcher.data.moveFolderWidgetToHome
import com.anu.launcher.data.pinDrawerShortcutToHome
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.removeAppFromFolder
import com.anu.launcher.data.removeChildFolderFromParent
import com.anu.launcher.data.removeContactFromFolder
import com.anu.launcher.data.removeFromMostUsed
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.removeRecentSearchItem
import com.anu.launcher.data.removeShortcutFromFolder
import com.anu.launcher.data.removeWidgetFromFolder
import com.anu.launcher.data.resizeFolderWidget
import com.anu.launcher.data.toggleFolderWidgetPadding
import com.anu.launcher.data.toggleHideDrawerItem
import com.anu.launcher.data.toggleHomeWidgetPadding
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.data.toggleSmartHubWidgetSlotPadding
import com.anu.launcher.data.unlinkFolderFromDrawer
import com.anu.launcher.data.unlinkFolderFromHome
import com.anu.launcher.data.updateFolderCustomOrder
import com.anu.launcher.data.updateNotificationCard
import com.anu.launcher.data.updateNotificationsWidgetOverrides
import com.anu.launcher.data.updateWeatherCalendarWidgetOverrides
import com.anu.launcher.data.removeSmartHubContainerForHub
import com.anu.launcher.data.removeSmartHubWidgetForHub

@Composable
internal fun BoxScope.LauncherDragChromeOverlay(
    ui: LauncherUiState,
    launcherState: LauncherState,
    currentPageIndex: Int,
    hoverTarget: HoverTarget?,
    appsByKey: Map<String, AppInfo>,
    notifiedAppKeys: List<String>,
    resumeTick: Int
) {
    val palette = LocalLauncherPalette.current
    val drag = ui.activeDrag ?: return

    val isDrawerToHomeDrag = drag.isOverHomeCanvas && (
        drag.payload is DragPayload.DrawerFolder ||
            drag.payload is DragPayload.DrawerApp ||
            drag.payload is DragPayload.DrawerShortcut ||
            drag.payload is DragPayload.DrawerContact
        )
    val isFolderToHomeDrag = drag.isDraggingOutOfFolder && drag.isOverHomeCanvas
    val isHomeItemDrag = drag.payload is DragPayload.HomeApp ||
        drag.payload is DragPayload.HomeFolder ||
        drag.payload is DragPayload.HomeResizable ||
        drag.payload is DragPayload.HomePinnedShortcut ||
        drag.payload is DragPayload.HomeContact

    if (drag.hasEnteredDragMode && (isHomeItemDrag || isFolderToHomeDrag || isDrawerToHomeDrag)) {
        val pageCount = launcherState.pages.size
        val canAddLeft = pageCount < HomeGridConfig.MAX_PAGES && launcherState.pages.firstOrNull()?.items?.isNotEmpty() == true
        val canAddRight = pageCount < HomeGridConfig.MAX_PAGES && launcherState.pages.lastOrNull()?.items?.isNotEmpty() == true

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        ui.topActionRowBottomY = coords.boundsInRoot().bottom
                    },
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                when {
                    isDrawerToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    isFolderToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_delete,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        if (drag.payload is DragPayload.HomeApp) {
                            TopDropZonePill(
                                iconRes = R.drawable.ic_delete,
                                label = "Uninstall",
                                isActive = hoverTarget == HoverTarget.TopUninstallZone,
                                activeColor = Color(0xDDB91C1C),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Interactive Page Drop Bar: drop on a page pill to move directly, or hover 0.3s to flip pages
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.dialogSurface.copy(alpha = 0.94f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DisposableEffect(canAddLeft, canAddRight, pageCount) {
                    if (!canAddLeft) ui.topPagePillBounds.remove("new_left")
                    if (!canAddRight) ui.topPagePillBounds.remove("new_right")
                    ui.topPagePillBounds.keys.toList().forEach { key ->
                        if (key.startsWith("page:")) {
                            val idx = key.removePrefix("page:").toIntOrNull()
                            if (idx == null || idx !in 0 until pageCount) {
                                ui.topPagePillBounds.remove(key)
                            }
                        }
                    }
                    onDispose {}
                }

                if (canAddLeft) {
                    val isHoveredLeft = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = true)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredLeft,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["new_left"] = coords.boundsInRoot()
                        }
                    )
                }

                for (idx in 0 until pageCount) {
                    val isHoveredPage = hoverTarget == HoverTarget.TopPageDropZone(idx)
                    TopPageDropPill(
                        label = "P${idx + 1}",
                        isCurrent = idx == currentPageIndex,
                        isHovered = isHoveredPage,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["page:$idx"] = coords.boundsInRoot()
                        }
                    )
                }

                if (canAddRight) {
                    val isHoveredRight = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = false)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredRight,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["new_right"] = coords.boundsInRoot()
                        }
                    )
                }
            }
        }
    }

    if (drag.hasEnteredDragMode) {
        val foldersWithSmart = remember(launcherState.folders, launcherState.appUsageStats, appsByKey, notifiedAppKeys, resumeTick) {
            buildMap {
                putAll(launcherState.folders)
                launcherState.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { put(it.id, it) }
                launcherState.resolveFolder(
                    SmartFolders.NOTIFICATIONS_ID,
                    appsByKey.keys,
                    notifiedAppKeys = notifiedAppKeys
                )?.let { put(it.id, it) }
            }
        }
        DragFloatingPreview(
            payload = drag.payload,
            hoverTarget = hoverTarget,
            folders = foldersWithSmart,
            appsByKey = appsByKey,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            iconShape = launcherState.settings.iconShape,
            modifier = Modifier.offset {
                IntOffset(
                    x = (drag.currentPosition.x - 170f).roundToInt().coerceAtLeast(16),
                    y = (drag.currentPosition.y - 125f).roundToInt().coerceAtLeast(16)
                )
            }
        )
    }
}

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
    onEndDrag: (Boolean) -> Unit
) {
    val hasItemMenu = ui.appMenuTarget != null ||
        ui.folderOptionsTarget != null ||
        ui.contactMenuTarget != null
    val hasAnyOverlay = hasItemMenu ||
        ui.openFolderTarget != null ||
        ui.shortcutMenuTarget != null ||
        ui.widgetMenuTargetId != null ||
        ui.canvasWidgetMenuTarget != null
    if (!hasAnyOverlay) return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = hasItemMenu && ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val createFolderForPicker: (String, FolderLocation) -> LauncherFolder = { name, location ->
        if (location == FolderLocation.DRAWER) {
            stateHolder.createDrawerFolder(name, emptyList())
        } else {
            stateHolder.createHomeFolder(name, emptyList(), currentPageIndex)
        }
    }

    // In-window Open Folder overlay
    LauncherInWindowOverlaysPart1(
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
        onEndDrag = onEndDrag
    )

    // In-window App Long-Press overlay
    ui.appMenuTarget?.let { target ->
        val menuTouchPos = remember(target) { target.touchPosition ?: ui.lastTouchRootPos }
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
            onDismiss = { ui.appMenuTarget = null },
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
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                callbacks.onLaunchShortcut(shortcut)
            },
            onPinShortcutToHome = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
            },
            onPinShortcutToDrawer = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                val added = stateHolder.addPinnedShortcutToDrawer(pinned)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast(
                    if (added) "Added '${pinned.label}' to App Drawer"
                    else "'${pinned.label}' is already in App Drawer"
                )
            },
            onPinShortcutToFolder = { shortcut, folderId ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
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
            onTogglePinInDrawer = if (target.isInDrawer) {
                {
                    val pinned = stateHolder.togglePinAppInDrawer(target.app.key)
                    callbacks.onShowToast(
                        if (pinned) "Pinned '${target.app.label}' in App Drawer"
                        else "Unpinned '${target.app.label}' from App Drawer"
                    )
                }
            } else {
                null
            },
            onReorderPinnedItems = if (target.isInDrawer && launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
                { ui.isReorderPinnedDrawerOpen = true }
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
            onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                {
                    stateHolder.removeRecentSearchItem(recentId)
                    callbacks.onShowToast("Removed from recently used")
                }
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }

    // In-window Folder Long-Press overlay
    ui.folderOptionsTarget?.let { target ->
        val folder = launcherState.resolveFolder(
            folderId = target.folderId,
            availableAppKeys = appsByKey.keys,
            notifiedAppKeys = notifiedAppKeys
        )
        if (folder == null) {
            ui.folderOptionsTarget = null
        } else {
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val isMostUsedSmart = SmartFolders.isMostUsedFolder(folder.id)
            val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
            val parentFolder = target.parentFolderId?.let { launcherState.folders[it] }
            val currentCanvasTitle = target.canvasContainerId?.let { cid ->
                launcherState.smartHubWidgets.firstOrNull { it.id == cid }?.title ?: "Canvas"
            }
            val menuTouchPos = remember(target) { target.touchPosition ?: ui.lastTouchRootPos }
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
                onDismiss = { ui.folderOptionsTarget = null },
                onOpen = {
                    if (target.parentFolderId != null && ui.openFolderTarget?.folderId == target.parentFolderId) {
                        ui.pushNestedFolder(folder.id)
                    } else {
                        ui.openFolderTarget = target.copy(touchPosition = menuTouchPos)
                    }
                },
                onFolderSettings = { ui.folderSettingsFolderId = folder.id },
                onCreateSubfolder = if (!isSmart) {
                    { ui.creatingSubfolderParentId = folder.id }
                } else {
                    null
                },
                onMoveToFolder = if (!isSmart) {
                    { ui.movingFolderToParentId = folder.id }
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
                onAddWidget = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                onRename = { ui.renameFolderId = folder.id },
                onManageApps = { ui.manageAppsFolderId = folder.id },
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
                    ui.pendingDeleteFolderId = folder.id
                },
                onResetMostUsed = if (isMostUsedSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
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
                        ui.isAllNotificationsDialogOpen = true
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
                onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recently used")
                    }
                },
                isEditLocked = launcherState.settings.lockLayoutEditing
            )
        }
    }

    // In-window Pinned Shortcut Long-Press overlay
    LauncherInWindowOverlaysPart2(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        callbacks = callbacks,
        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
        createFolderForPicker = createFolderForPicker
    )

    // In-window Contact Long-Press overlay
    ui.contactMenuTarget?.let { target ->
        val contact = target.contact
        val usageKey = MostUsedKeys.forContact(contact.lookupKey)
        val isInMostUsed = usageKey in launcherState.appUsageStats
        val recentEntryId = target.recentSearchItemId
            ?: launcherState.recentSearchItems.firstOrNull {
                it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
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

        val menuTouchPos = remember(target) { target.touchPosition ?: ui.lastTouchRootPos }
        ContactOptionsOverlay(
            contact = contact,
            photo = photo,
            iconShape = launcherState.settings.iconShape,
            isOnHomeContext = target.homeItemId != null,
            isInDrawerContext = target.isInDrawer && !isFromCanvas,
            isInFolderContext = target.folderId != null,
            isAlreadyInDrawer = launcherState.isContactInDrawer(contact.lookupKey),
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            touchPosition = menuTouchPos,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.contactMenuTarget = null },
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
                        if (stateHolder.moveFolderContactToHome(target.folderId, contact.lookupKey, currentPageIndex)) {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            callbacks.onShowToast("Moved '${contact.displayName}' to Page ${currentPageIndex + 1}")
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
            onAddToDrawer = if (!target.isInDrawer && !launcherState.isContactInDrawer(contact.lookupKey)) {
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
                            ui.pendingDeleteContactLookupKey = contact.lookupKey
                        }
                        isInMostUsed || isInRecent -> {
                            if (isInMostUsed) stateHolder.removeFromMostUsed(usageKey)
                            if (recentEntryId != null) stateHolder.removeRecentSearchItem(recentEntryId)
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
                    ui.pendingDeleteContactLookupKey = contact.lookupKey
                }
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
            onRemoveFromRecentSearches = if (isTransientMostUsedOrRecent) {
                null
            } else {
                recentEntryId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recently used")
                    }
                }
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }

    // Option 2: Contextual Popup Menu on long-pressing any Home widget
    LauncherInWindowOverlaysPart3(
        ui = ui,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        appsByKey = appsByKey,
        currentPageIndex = currentPageIndex,
        callbacks = callbacks
    )
}

@Composable
private fun LauncherInWindowOverlaysPart1(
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
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    if (ui.openFolderTarget == null) return
    val launcherState = stateHolder.state
    ui.openFolderTarget?.let { target ->
        val folder = launcherState.resolveFolder(
            folderId = target.folderId,
            availableAppKeys = appsByKey.keys,
            notifiedAppKeys = notifiedAppKeys
        )
        if (folder == null) {
            ui.openFolderTarget = null
        } else {
            val isLinked = launcherState.isFolderLinked(folder.id)
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val isMostUsedSmart = SmartFolders.isMostUsedFolder(folder.id)
            val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
            val smartEntries = remember(
                isSmart,
                launcherState.appUsageStats,
                launcherState.pinnedShortcuts,
                launcherState.cachedContacts,
                launcherState.settings.mostUsedIncludeApps,
                launcherState.settings.mostUsedIncludeShortcuts,
                launcherState.settings.mostUsedIncludeContacts,
                launcherState.settings.mostUsedFolderLimit,
                appsByKey,
                resumeTick
            ) {
                if (isMostUsedSmart) {
                    launcherState.topMostUsedEntries(
                        limit = launcherState.settings.mostUsedFolderLimit,
                        availableAppKeys = appsByKey.keys
                    )
                } else {
                    emptyList()
                }
            }
            val heldFolderTileKey = when (val p = ui.activeDrag?.payload) {
                is DragPayload.FolderApp -> "folder_app:${p.folderId}:${p.appKey}"
                is DragPayload.FolderShortcut -> "folder_sc:${p.folderId}:${p.shortcutId}"
                is DragPayload.FolderContact -> "folder_contact:${p.folderId}:${p.lookupKey}"
                is DragPayload.FolderSubfolder -> "folder_sub:${p.parentFolderId}:${p.childFolderId}"
                else -> null
            }
            val parentFolderName = target.parentFolderId?.let { launcherState.folders[it]?.name }
            FolderOpenOverlay(
                folder = folder,
                launcherState = launcherState,
                isLinked = isLinked,
                location = target.location,
                parentFolderName = parentFolderName,
                onNavigateBackToParent = if (ui.openFolderStack.size > 1) {
                    { ui.popFolder() }
                } else {
                    null
                },
                isDraggingOutOfFolder = ui.activeDrag?.isDraggingOutOfFolder == true,
                heldFolderTileKey = heldFolderTileKey,
                anchorRect = target.anchorRect,
                touchPosition = target.touchPosition,
                smartMostUsedEntries = smartEntries,
                showFolderSections = launcherState.settings.showFolderSections,
                showSmartFolderSections = launcherState.settings.showMostUsedFolderSections,
                defaultFolderColumns = launcherState.settings.folderColumns,
                defaultFolderRows = launcherState.settings.folderRows,
                defaultFolderSortMode = launcherState.settings.folderSortMode,
                iconSizePercent = launcherState.settings.iconSizePercent,
                iconShape = launcherState.settings.iconShape,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                pinnedShortcuts = launcherState.pinnedShortcuts,
                shortcutIcons = ui.shortcutIcons,
                cachedContacts = launcherState.cachedContacts,
                cachedContactPhotos = ui.cachedContactPhotos,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                initialReorderMode = ui.pendingReorderFolderId == folder.id,
                onReorderModeConsumed = {
                    if (ui.pendingReorderFolderId == folder.id) ui.pendingReorderFolderId = null
                },
                onDismiss = { ui.openFolderTarget = null },
                onLaunchApp = { app ->
                    onLaunchOrPreviewApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onOpenSubfolder = { sub ->
                    ui.pushNestedFolder(sub.id)
                },
                onStartFolderDrag = { payload, startPos ->
                    ui.dismissImmediateOverlays()
                    if (launcherState.settings.lockLayoutEditing) {
                        ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                    } else {
                        ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    }
                },
                onFolderDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val p = current.payload
                        val isDrawerFolderItem =
                            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
                        val shouldPromote = current.promotedToHome ||
                            (isDrawerFolderItem && nextDist >= current.dragThresholdPx && nextPos.y < getTopZoneHeightPx())
                        current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                    }
                },
                onEndFolderDrag = onEndDrag,
                onCancelFolderDrag = { ui.activeDrag = null },
                onRenameClick = { ui.renameFolderId = folder.id },
                onManageAppsClick = { ui.manageAppsFolderId = folder.id },
                onCreateSubfolderClick = if (!isSmart) {
                    { ui.creatingSubfolderParentId = folder.id }
                } else {
                    null
                },
                onFolderSettingsClick = { ui.folderSettingsFolderId = folder.id },
                onChangeFolderIconClick = if (!isSmart) { { ui.folderIconPickerFolderId = folder.id } } else null,
                onUpdateCustomOrder = { tokens -> stateHolder.updateFolderCustomOrder(folder.id, tokens) },
                onAddWidgetClick = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                defaultWidgetPaddingDp = launcherState.settings.widgetPaddingDp,
                onResizeFolderWidget = { fwId, deltaDp -> stateHolder.resizeFolderWidget(folder.id, fwId, deltaDp) },
                onOpenFolderWidgetSettings = { appWidgetId -> callbacks.onOpenWidgetSettings(appWidgetId) },
                onToggleFolderWidgetPadding = { fwId -> stateHolder.toggleFolderWidgetPadding(folder.id, fwId) },
                onMoveFolderWidgetToHome = { fwId ->
                    if (stateHolder.moveFolderWidgetToHome(folder.id, fwId, currentPageIndex)) {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        callbacks.onShowToast("Moved widget to Page ${currentPageIndex + 1}")
                    }
                },
                onRebindFolderWidget = { fw ->
                    fw.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindFolderWidget(folder.id, fw.id)
                        )
                    }
                },
                onRemoveFolderWidget = { fwId -> stateHolder.removeWidgetFromFolder(folder.id, fwId) },
                onLinkToggle = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                            callbacks.onShowToast("Pinned '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            callbacks.onShowToast("Shown '${folder.name}' in App Drawer")
                        }
                    }
                },
                onDeleteOrUnlinkClick = {
                    if (isLinked || isSmart) {
                        ui.openFolderTarget = null
                        if (target.location == FolderLocation.HOME) {
                            stateHolder.unlinkFolderFromHome(folder.id)
                            callbacks.onShowToast("Removed '${folder.name}' from Home")
                        } else {
                            stateHolder.unlinkFolderFromDrawer(folder.id)
                            callbacks.onShowToast("Hidden '${folder.name}' from Drawer")
                        }
                    } else {
                        ui.pendingDeleteFolderId = folder.id
                    }
                },
                onDeleteEverywhereClick = if (!isSmart) {
                    {
                        ui.pendingDeleteFolderId = folder.id
                    }
                } else {
                    null
                },
                onResetMostUsedClick = if (isMostUsedSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
                        callbacks.onShowToast("Most-used history cleared")
                    }
                } else {
                    null
                },
                hasNotificationAccess = hasNotificationAccess,
                onPreviewAllNotificationsClick = if (isNotifSmart) {
                    {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.isAllNotificationsDialogOpen = true
                    }
                } else {
                    null
                },
                onClearAllNotificationsClick = if (isNotifSmart) {
                    {
                        NotificationHub.clearAllClearable()
                        callbacks.onShowToast("Cleared notifications")
                    }
                } else {
                    null
                },
                onRequestNotificationAccessClick = if (isNotifSmart) {
                    callbacks.onOpenNotificationAccessSettings
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun LauncherInWindowOverlaysPart2(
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
    if (ui.shortcutMenuTarget == null) return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    ui.shortcutMenuTarget?.let { target ->
        val sc = launcherState.pinnedShortcuts[target.shortcutId]
        if (sc == null) {
            ui.shortcutMenuTarget = null
        } else {
            val resolvedPkg = if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
                sc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() } ?: sc.packageName
            } else {
                sc.packageName
            }
            val parentApp = appsByKey.values.firstOrNull { it.packageName == resolvedPkg }
            val parentIcon = appIconByPackage[resolvedPkg]
            val menuTouchPos = remember(target) { target.touchPosition ?: ui.lastTouchRootPos }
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
                isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id),
                isMostUsedOnly = target.isMostUsedOnly,
                isPointerStillDown = isLongPressHeld,
                anchorRect = target.anchorRect,
                touchPosition = menuTouchPos,
                folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                currentPageIndex = currentPageIndex,
                defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
                onCreateFolder = createFolderForPicker,
                onDismiss = { ui.shortcutMenuTarget = null },
                onOpen = {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    onLaunchPinnedShortcut(sc)
                },
                onMoveToHome = when {
                    target.folderId != null -> {
                        {
                            if (stateHolder.moveFolderShortcutToHome(target.folderId, sc.id, currentPageIndex)) {
                                ui.openFolderTarget = null
                                ui.isDrawerOpen = false
                                callbacks.onShowToast("Moved '${sc.label}' to Page ${currentPageIndex + 1}")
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
                onAddToDrawer = if (!target.isInDrawer) {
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
                            val wasInMostUsed = scUsageKey in launcherState.appUsageStats
                            val scRecentId = target.recentSearchItemId
                                ?: launcherState.recentSearchItems.firstOrNull {
                                    it is RecentSearchItem.Shortcut && it.shortcutId == sc.id
                                }?.id
                            if (wasInMostUsed) stateHolder.removeFromMostUsed(scUsageKey)
                            if (scRecentId != null) stateHolder.removeRecentSearchItem(scRecentId)
                            val sourceLabel = when {
                                wasInMostUsed && scRecentId != null -> "Most Used & Recent"
                                wasInMostUsed -> "Most Used"
                                else -> "Recently Used"
                            }
                            callbacks.onShowToast("Removed '${sc.label}' from $sourceLabel")
                        }
                        target.isInDrawer -> {
                            ui.pendingDeleteShortcutId = sc.id
                        }
                    }
                    if (!target.isInDrawer) {
                        syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    }
                },
                onDeleteEverywhere = {
                    ui.pendingDeleteShortcutId = sc.id
                },
                isPinnedInDrawer = launcherState.isShortcutPinnedInDrawer(sc.id),
                onTogglePinInDrawer = if (target.isInDrawer) {
                    {
                        val pinned = stateHolder.togglePinShortcutInDrawer(sc.id)
                        callbacks.onShowToast(
                            if (pinned) "Pinned '${sc.label}' in App Drawer"
                            else "Unpinned '${sc.label}' from App Drawer"
                        )
                    }
                } else {
                    null
                },
                onReorderPinnedItems = if (target.isInDrawer && launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
                    { ui.isReorderPinnedDrawerOpen = true }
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
                onRemoveFromRecentSearches = if (target.isMostUsedOnly && target.canvasContainerId == null && target.homeItemId == null && target.folderId == null && !target.isInDrawer) {
                    null
                } else {
                    target.recentSearchItemId?.let { recentId ->
                        {
                            stateHolder.removeRecentSearchItem(recentId)
                            callbacks.onShowToast("Removed from recently used")
                        }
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
}

@Composable
private fun LauncherInWindowOverlaysPart3(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
) {
    if (ui.widgetMenuTargetId == null && ui.canvasWidgetMenuTarget == null) return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    ui.widgetMenuTargetId?.let { targetId ->
        val page = launcherState.pages.getOrNull(currentPageIndex)
        val item = page?.items?.firstOrNull { it.id == targetId }
            ?: launcherState.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == targetId }
        if (item == null) {
            ui.widgetMenuTargetId = null
        } else {
            val anchor = remember(targetId) {
                resolveWidgetPopupAnchor(
                    widgetBounds = ui.homeTileBounds["$currentPageIndex:$targetId"],
                    touch = ui.lastTouchRootPos
                )
            }
            val spanSub = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)} cells"
            when (item) {
                is HomeItem.Widget -> {
                    val info = remember(item.appWidgetId) {
                        if (item.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                        else appWidgetManager.getAppWidgetInfo(item.appWidgetId)
                    }
                    val label = remember(info, item.providerComponent) {
                        runCatching { info?.loadLabel(context.packageManager)?.trim() }.getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?: item.providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                            ?: "App Widget"
                    }
                    val hasConfigure = info?.configure != null
                    val canRestore = info == null && !item.providerComponent.isNullOrBlank()
                    val effectivePad = when (item.removePadding) {
                        true -> 0
                        false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                        null -> launcherState.settings.widgetPaddingDp
                    }
                    val widgetPkg = info?.provider?.packageName
                        ?: item.providerComponent?.substringBefore('/')?.takeIf { it.isNotBlank() }
                    val (openWidgetAppLabel, onOpenWidgetApp) = rememberWidgetParentAppAction(
                        widgetPkg = widgetPkg,
                        appsByKey = appsByKey,
                        context = context,
                        stateHolder = stateHolder,
                        callbacks = callbacks
                    )
                    WidgetOptionsOverlay(
                        title = label,
                        spanSubtitle = spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        isZeroPadding = effectivePad == 0,
                        onDismiss = { ui.widgetMenuTargetId = null },
                        openAppLabel = openWidgetAppLabel,
                        onOpenApp = onOpenWidgetApp,
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onWidgetSettings = if (hasConfigure) {
                            { callbacks.onOpenWidgetSettings(item.appWidgetId) }
                        } else {
                            null
                        },
                        onTogglePadding = { stateHolder.toggleHomeWidgetPadding(item.id) },
                        onMoveToFolder = { ui.movingWidgetToFolderId = item.id },
                        onRestoreWidget = if (canRestore) {
                            {
                                item.providerComponent?.let { comp ->
                                    callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(item.id))
                                }
                            }
                        } else {
                            null
                        },
                        onPageOptions = { ui.isHomeMenuOpen = true },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Widget removed")
                        }
                    )
                }

                is HomeItem.NotificationCard -> {
                    val hubCount = remember(launcherState.pages) {
                        launcherState.pages.sumOf { p -> p.items.count { it is HomeItem.NotificationCard } }
                    }
                    val togglePerWidgetOverride = item.showWeatherCalendarOverride != null || hubCount > 1
                    val pressedToken = ui.widgetMenuSmartHubContainerToken
                    val pressedQuickContainer = pressedToken?.let { SmartHubSectionKeys.containerIdFrom(it) }
                        ?.let { cid -> launcherState.notificationCardContainers.firstOrNull { it.id == cid } }
                    val pressedCanvasWidget = pressedToken?.let { SmartHubSectionKeys.widgetIdFrom(it) }
                        ?.let { wid -> launcherState.smartHubWidgets.firstOrNull { it.id == wid } }

                    val editContainerLabel: String? = when {
                        pressedQuickContainer != null -> "Edit '${pressedQuickContainer.title}'"
                        pressedCanvasWidget != null -> "Edit '${pressedCanvasWidget.title}' canvas"
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> "Weather & Calendar settings"
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> "Notifications settings"
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> "App Drawer settings"
                        else -> null
                    }
                    val onEditContainerAction: (() -> Unit)? = when {
                        pressedQuickContainer != null -> {
                            {
                                ui.isCreatingNotificationContainer = false
                                if (item.hasCustomOverrides || hubCount > 1) {
                                    ui.notificationContainersTargetCardId = item.id
                                    ui.editingNotificationContainer = pressedQuickContainer.copy(enabled = true)
                                } else {
                                    ui.notificationContainersTargetCardId = null
                                    ui.editingNotificationContainer = pressedQuickContainer
                                }
                            }
                        }
                        pressedCanvasWidget != null -> {
                            { ui.editingSmartHubWidgetId = "canvas:${pressedCanvasWidget.id}" }
                        }
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openWeatherCalendarSectionSettings(scopeId)
                            }
                        }
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openNotificationsSectionSettings(scopeId)
                            }
                        }
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openAppDrawerSectionSettings(scopeId)
                            }
                        }
                        else -> null
                    }
                    val removeContainerLabel: String? = when {
                        pressedQuickContainer != null -> "Remove '${pressedQuickContainer.title}'"
                        pressedCanvasWidget != null -> "Remove '${pressedCanvasWidget.title}'"
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> "Remove Weather & Calendar"
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> "Remove Notifications"
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> "Remove App Drawer"
                        else -> null
                    }
                    fun applyHubOverride(
                        showNotif: Boolean? = item.showNotificationsOverride,
                        showWc: Boolean? = item.showWeatherCalendarOverride,
                        showAppDrawer: Boolean? = item.showAppDrawerOverride,
                        containerIds: List<String>? = item.enabledContainerIdsOverride,
                        hubWidgetIds: List<String>? = item.enabledHubWidgetIdsOverride
                    ) {
                        stateHolder.updateNotificationCard(item.id) { card ->
                            card.copy(
                                showNotificationsOverride = showNotif,
                                showWeatherCalendarOverride = showWc,
                                showAppDrawerOverride = showAppDrawer,
                                enabledContainerIdsOverride = containerIds,
                                enabledHubWidgetIdsOverride = hubWidgetIds
                            )
                        }
                    }
                    val onRemoveContainerAction: (() -> Unit)? = when {
                        pressedQuickContainer != null -> {
                            {
                                val scoped = stateHolder.removeSmartHubContainerForHub(item.id, pressedQuickContainer.id)
                                callbacks.onShowToast(
                                    if (scoped) "Removed '${pressedQuickContainer.title}' from this Smart Hub"
                                    else "Removed '${pressedQuickContainer.title}' container"
                                )
                            }
                        }
                        pressedCanvasWidget != null -> {
                            {
                                val wid = pressedCanvasWidget.id
                                if (ui.editingSmartHubWidgetId?.contains(wid) == true) {
                                    ui.editingSmartHubWidgetId = null
                                }
                                val scoped = stateHolder.removeSmartHubWidgetForHub(item.id, wid)
                                callbacks.onShowToast(
                                    if (scoped) "Removed '${pressedCanvasWidget.title}' from this Smart Hub"
                                    else "Removed '${pressedCanvasWidget.title}' canvas"
                                )
                            }
                        }
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                            {
                                if (togglePerWidgetOverride) {
                                    applyHubOverride(showWc = false)
                                    callbacks.onShowToast("Removed Weather & Calendar from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showWeatherCalendarCard = false) }
                                    callbacks.onShowToast("Weather & Calendar removed")
                                }
                            }
                        }
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> {
                            {
                                if (item.showNotificationsOverride != null || hubCount > 1) {
                                    applyHubOverride(showNotif = false)
                                    callbacks.onShowToast("Removed Notifications from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showNotificationsInNotificationCard = false) }
                                    callbacks.onShowToast("Notifications removed")
                                }
                            }
                        }
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> {
                            {
                                if (item.showAppDrawerOverride != null || hubCount > 1) {
                                    applyHubOverride(showAppDrawer = false)
                                    callbacks.onShowToast("Removed App Drawer from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showAppDrawerInSmartHub = false) }
                                    callbacks.onShowToast("App Drawer removed from Smart Hub")
                                }
                            }
                        }
                        else -> null
                    }

                    val showsNotificationsInThisHub =
                        item.showNotificationsOverride ?: launcherState.settings.showNotificationsInNotificationCard
                    val showNotificationHistoryAction = showsNotificationsInThisHub &&
                        (pressedToken == null || pressedToken == SmartHubSectionKeys.NOTIFICATIONS)

                    WidgetOptionsOverlay(
                        title = pressedQuickContainer?.title
                            ?: pressedCanvasWidget?.title
                            ?: when (pressedToken) {
                                SmartHubSectionKeys.WEATHER_CALENDAR -> "Weather & Calendar"
                                SmartHubSectionKeys.NOTIFICATIONS -> "Notifications"
                                SmartHubSectionKeys.APP_DRAWER -> "App Drawer"
                                else -> "Smart Hub"
                            },
                        spanSubtitle = if (pressedToken != null) {
                            "Smart Hub container • $spanSub"
                        } else if (item.hasCustomOverrides) {
                            "$spanSub • Custom"
                        } else {
                            spanSub
                        },
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = when {
                            pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> R.drawable.ic_weather
                            pressedToken == SmartHubSectionKeys.APP_DRAWER -> R.drawable.ic_apps
                            pressedCanvasWidget != null -> R.drawable.ic_widgets
                            pressedQuickContainer != null -> R.drawable.ic_apps
                            showsNotificationsInThisHub -> R.drawable.ic_notifications
                            else -> R.drawable.ic_widgets
                        },
                        onDismiss = {
                            ui.widgetMenuTargetId = null
                            ui.widgetMenuSmartHubContainerToken = null
                        },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        editContainerLabel = editContainerLabel,
                        onEditContainer = onEditContainerAction,
                        onCustomizeHubWidget = { ui.configuringNotificationCardId = item.id },
                        onWidgetSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
                        widgetSettingsLabel = "Smart Hub settings",
                        onManageQuickContainers = { ui.openNotificationContainers(item.id) },
                        onNotificationHistory = if (showNotificationHistoryAction) {
                            { ui.isNotificationHistoryOpen = true }
                        } else {
                            null
                        },
                        removeContainerLabel = removeContainerLabel,
                        onRemoveContainer = onRemoveContainerAction,
                        onPageOptions = { ui.isHomeMenuOpen = true },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            NotificationUiRuntimeStore.clearCard(context, item.id)
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Smart Hub removed")
                        }
                    )
                }

                is HomeItem.WeatherCalendarWidget -> {
                    val showW = item.showWeatherOverride ?: launcherState.settings.showWeatherInNotificationCard
                    val showC = item.showCalendarOverride ?: launcherState.settings.showCalendarInNotificationCard
                    WidgetOptionsOverlay(
                        title = "Weather & Calendar",
                        spanSubtitle = spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_weather,
                        onDismiss = { ui.widgetMenuTargetId = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        editContainerLabel = if (showW) "Hide Weather on this widget" else "Show Weather on this widget",
                        onEditContainer = {
                            stateHolder.updateWeatherCalendarWidgetOverrides(
                                itemId = item.id,
                                showWeatherOverride = !showW,
                                showCalendarOverride = item.showCalendarOverride
                            )
                        },
                        isWeatherCalendarVisible = showC,
                        toggleSecondaryLabel = if (showC) "Hide Calendar on this widget" else "Show Calendar on this widget",
                        toggleSecondaryIconRes = if (showC) R.drawable.ic_visibility_off else R.drawable.ic_calendar,
                        onToggleWeatherCalendarCard = {
                            stateHolder.updateWeatherCalendarWidgetOverrides(
                                itemId = item.id,
                                showWeatherOverride = item.showWeatherOverride,
                                showCalendarOverride = !showC
                            )
                        },
                        onWidgetSettings = { ui.isEditingWeatherCalendarContainer = true },
                        widgetSettingsLabel = "Weather & Calendar settings",
                        onPageOptions = { ui.isHomeMenuOpen = true },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Weather & Calendar widget removed")
                        }
                    )
                }

                is HomeItem.NotificationsWidget -> {
                    val showHeader = item.showCardHeaderOverride ?: launcherState.settings.showNotificationCardHeader
                    val hideBg = item.hideCardBackgroundOverride ?: launcherState.settings.hideNotificationCardBackground
                    WidgetOptionsOverlay(
                        title = "Notifications",
                        spanSubtitle = if (item.hasCustomOverrides) "$spanSub • Custom" else spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_notifications,
                        onDismiss = { ui.widgetMenuTargetId = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onCustomizeHubWidget = { ui.configuringNotificationsWidgetId = item.id },
                        editContainerLabel = if (showHeader) "Hide header bar" else "Show header bar",
                        onEditContainer = {
                            stateHolder.updateNotificationsWidgetOverrides(
                                itemId = item.id,
                                showCardHeaderOverride = !showHeader,
                                hideCardBackgroundOverride = item.hideCardBackgroundOverride,
                                notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                                notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                                groupNotificationsOverride = item.groupNotificationsOverride,
                                maxVisibleCountOverride = item.maxVisibleCountOverride
                            )
                        },
                        isWeatherCalendarVisible = !hideBg,
                        toggleSecondaryLabel = if (hideBg) "Show card background" else "Hide card background",
                        toggleSecondaryIconRes = if (hideBg) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
                        onToggleWeatherCalendarCard = {
                            stateHolder.updateNotificationsWidgetOverrides(
                                itemId = item.id,
                                showCardHeaderOverride = item.showCardHeaderOverride,
                                hideCardBackgroundOverride = !hideBg,
                                notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                                notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                                groupNotificationsOverride = item.groupNotificationsOverride,
                                maxVisibleCountOverride = item.maxVisibleCountOverride
                            )
                        },
                        onWidgetSettings = { ui.isEditingNotificationsContainer = true },
                        widgetSettingsLabel = "Notifications settings",
                        onNotificationHistory = { ui.isNotificationHistoryOpen = true },
                        onPageOptions = { ui.isHomeMenuOpen = true },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            NotificationUiRuntimeStore.clearCard(context, item.id)
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Notifications widget removed")
                        }
                    )
                }

                is HomeItem.AppDrawerWidget -> {
                    WidgetOptionsOverlay(
                        title = "App Drawer Widget",
                        spanSubtitle = if (item.hasCustomOverrides) "$spanSub • Custom" else spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_apps,
                        onDismiss = { ui.widgetMenuTargetId = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onCustomizeHubWidget = { ui.configuringAppDrawerWidgetId = item.id },
                        onWidgetSettings = { ui.openSettings(LauncherSettingsSection.APP_DRAWER) },
                        widgetSettingsLabel = "App Drawer settings",
                        onPageOptions = { ui.isHomeMenuOpen = true },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("App Drawer widget removed")
                        }
                    )
                }

                else -> {
                    ui.widgetMenuTargetId = null
                }
            }
        }
    }

    ui.canvasWidgetMenuTarget?.let { target ->
        val canvas = launcherState.smartHubWidgets.firstOrNull { it.id == target.containerId }
        val slot = canvas?.slots?.firstOrNull { it.id == target.slotId }
        if (canvas == null || slot == null) {
            ui.canvasWidgetMenuTarget = null
        } else {
            val anchor = remember(target.containerId, target.slotId, target.anchorRect) {
                resolveWidgetPopupAnchor(
                    widgetBounds = target.anchorRect,
                    touch = ui.lastTouchRootPos
                )
            }
            val info = remember(slot.appWidgetId) {
                if (slot.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                else appWidgetManager.getAppWidgetInfo(slot.appWidgetId)
            }
            val label = remember(info, slot.providerComponent, slot.label) {
                runCatching { info?.loadLabel(context.packageManager)?.trim() }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: slot.label.ifBlank {
                        slot.providerComponent?.substringAfterLast('/')?.substringAfterLast('.') ?: "App Widget"
                    }
            }
            val hasConfigure = info?.configure != null
            val canRestore = info == null && !slot.providerComponent.isNullOrBlank()
            val effectivePad = when (slot.removePadding ?: canvas.removePadding) {
                true -> 0
                false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                null -> launcherState.settings.widgetPaddingDp
            }
            val widgetPkg = info?.provider?.packageName
                ?: slot.providerComponent?.substringBefore('/')?.takeIf { it.isNotBlank() }
            val (openWidgetAppLabel, onOpenWidgetApp) = rememberWidgetParentAppAction(
                widgetPkg = widgetPkg,
                appsByKey = appsByKey,
                context = context,
                stateHolder = stateHolder,
                callbacks = callbacks
            )
            val spanSub = "${HomeGridConfig.formatSubSpan(slot.colSpan)}×${HomeGridConfig.formatSubSpan(slot.rowSpan)} cells • ${canvas.title}"
            WidgetOptionsOverlay(
                title = label,
                spanSubtitle = spanSub,
                anchorRect = anchor,
                touchPosition = target.touchPosition ?: anchor?.center,
                isZeroPadding = effectivePad == 0,
                onDismiss = { ui.canvasWidgetMenuTarget = null },
                openAppLabel = openWidgetAppLabel,
                onOpenApp = onOpenWidgetApp,
                onResizeAndMove = {
                    ui.editingSmartHubWidgetId = "${canvas.id}:slot:${slot.id}"
                },
                onWidgetSettings = if (hasConfigure) {
                    { callbacks.onOpenWidgetSettings(slot.appWidgetId) }
                } else {
                    null
                },
                onTogglePadding = {
                    stateHolder.toggleSmartHubWidgetSlotPadding(canvas.id, slot.id)
                },
                onRestoreWidget = if (canRestore) {
                    {
                        slot.providerComponent?.let { comp ->
                            callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindSmartHubWidget(canvas.id, slot.id))
                        }
                    }
                } else {
                    null
                },
                onPageOptions = { ui.isHomeMenuOpen = true },
                onRemove = {
                    if (ui.editingSmartHubWidgetId == "${canvas.id}:slot:${slot.id}") {
                        ui.editingSmartHubWidgetId = null
                    }
                    stateHolder.deleteSmartHubWidgetSlot(canvas.id, slot.id)
                    callbacks.onShowToast("Removed widget from ${canvas.title}")
                }
            )
        }
    }
}


private fun resolveWidgetPopupAnchor(
    widgetBounds: Rect?,
    touch: androidx.compose.ui.geometry.Offset?
): Rect? = when {
    touch != null && widgetBounds != null -> {
        val cx = touch.x.coerceIn(widgetBounds.left, widgetBounds.right)
        val cy = touch.y.coerceIn(widgetBounds.top, widgetBounds.bottom)
        Rect(cx - 24f, cy - 24f, cx + 24f, cy + 24f)
    }
    touch != null -> Rect(touch.x - 24f, touch.y - 24f, touch.x + 24f, touch.y + 24f)
    widgetBounds != null -> {
        val c = widgetBounds.center
        Rect(c.x - 24f, c.y - 24f, c.x + 24f, c.y + 24f)
    }
    else -> null
}

@Composable
private fun rememberWidgetParentAppAction(
    widgetPkg: String?,
    appsByKey: Map<String, AppInfo>,
    context: android.content.Context,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
): Pair<String?, (() -> Unit)?> {
    val parentWidgetApp = remember(widgetPkg, appsByKey) {
        widgetPkg?.let { pkg -> appsByKey.values.firstOrNull { it.packageName == pkg } }
    }
    val fallbackLaunchIntent = remember(widgetPkg, parentWidgetApp) {
        if (parentWidgetApp == null && !widgetPkg.isNullOrBlank()) {
            runCatching { context.packageManager.getLaunchIntentForPackage(widgetPkg) }.getOrNull()
        } else {
            null
        }
    }
    val openLabel = remember(parentWidgetApp, fallbackLaunchIntent, widgetPkg) {
        when {
            parentWidgetApp != null -> "Open ${parentWidgetApp.label}"
            fallbackLaunchIntent != null && !widgetPkg.isNullOrBlank() -> runCatching {
                val pm = context.packageManager
                val appLabel = pm.getApplicationLabel(pm.getApplicationInfo(widgetPkg, 0)).toString()
                "Open $appLabel"
            }.getOrDefault("Open app")
            else -> null
        }
    }
    val openAction: (() -> Unit)? = when {
        parentWidgetApp != null -> {
            {
                stateHolder.recordAppLaunch(parentWidgetApp.key)
                callbacks.onLaunchApp(parentWidgetApp)
            }
        }
        fallbackLaunchIntent != null -> {
            {
                runCatching { context.startActivity(fallbackLaunchIntent) }
            }
        }
        else -> null
    }
    return openLabel to openAction
}

@Composable
private fun TopDropZonePill(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fg = if (isActive) Color.White else palette.textPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isActive) activeColor else palette.dialogSurface)
            .border(
                width = 1.5.dp,
                color = if (isActive) Color.White else palette.borderStrong,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg
        )
    }
}

@Composable
private fun TopPageDropPill(
    label: String,
    isCurrent: Boolean,
    isHovered: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val bg = when {
        isHovered -> palette.primary
        isCurrent -> palette.primaryContainer
        else -> palette.cardSurfaceSubtle
    }
    val borderColor = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.primary
        else -> palette.borderSubtle
    }
    val fg = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.onPrimaryContainer
        else -> palette.textPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(if (isHovered || isCurrent) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isHovered || isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}
