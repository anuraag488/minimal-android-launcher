package com.anu.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.SoftwareKeyboardController
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.deleteSmartHubCanvasIcon
import com.anu.launcher.data.deleteSmartHubWidgetSlot
import com.anu.launcher.data.moveOrResizeSmartHubCanvasWidget
import com.anu.launcher.data.moveSmartHubCanvasIcon
import com.anu.launcher.data.recordRecentlyUsedItem
import com.anu.launcher.data.setSmartHubCanvasDynamicHeight
import com.anu.launcher.data.toggleSmartHubWidgetSlotPadding
import com.anu.launcher.data.updateSmartHubCanvasGridSize
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.SmartHubBridge
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.SmartHubTileItem
import com.anu.launcher.ui.screens.DrawerAzPadCell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordShortcutLaunch
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.SmartHubBehaviorConfig
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.computeNotifiedAppKeys
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactDefaultActionType
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.model.AppProfileType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.DragPayload

@Composable
internal fun LauncherBackHandler(
    ui: LauncherUiState,
    launcherState: LauncherState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    keyboardController: SoftwareKeyboardController?,
    focusManager: FocusManager
) {
    BackHandler(enabled = true) {
        val currentPage = launcherState.pages.getOrNull(pagerState.currentPage)
        val currentPageDrawerWidgetIds = buildList {
            currentPage?.items?.forEach { item ->
                when (item) {
                    is HomeItem.AppDrawerWidget -> add(item.id)
                    is HomeItem.SmartHub -> {
                        launcherState.activeBuiltinsForHub(item)
                            .filter { it.type == BuiltinWidgetType.APP_DRAWER }
                            .forEach { bw -> add("hub_drawer_${item.id}_${bw.id}") }
                    }
                    else -> Unit
                }
            }
        }
        val activeSearchWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            !ui.widgetSearchQueries[id].isNullOrEmpty()
        }
        val activeAzWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            !ui.widgetAzFilterLetters[id].isNullOrEmpty()
        }
        val activeFilteredWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            val m = ui.widgetFilterModes[id]
            m != null && m != DrawerFilterMode.ALL
        }
        val closeFullDrawerSearchOverlayAction = ui.layout.fullDrawerSearchOverlayCloser
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val closeWidgetSearchOverlayAction = currentPageDrawerWidgetIds.firstNotNullOfOrNull { id ->
            val closer = ui.layout.drawerWidgetSearchOverlayClosers[id]
            if (closer != null && closer.first()) closer.second else null
        }
        val scrolledFullDrawerAction = ui.layout.fullDrawerScrollController
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val scrolledDrawerWidgetAction = currentPageDrawerWidgetIds.firstNotNullOfOrNull { id ->
            val controller = ui.layout.drawerWidgetScrollControllers[id]
            if (controller != null && controller.first()) controller.second else null
        }
        val currentPageSmartHubIds = currentPage
            ?.items
            ?.filter { it is HomeItem.SmartHub || it is HomeItem.NotificationsWidget }
            ?.mapTo(HashSet()) { it.id }
            .orEmpty()
        val hasExpandedAutoCollapseOnPage = launcherState.settings.collapseAutoCollapseContainersOnBack &&
            currentPageSmartHubIds.isNotEmpty() &&
            NotificationUiRuntimeStore.hasExpandedAutoCollapseSections(currentPageSmartHubIds)
        val scrolledSmartHubAction = currentPage
            ?.items
            ?.filter { it is HomeItem.SmartHub || it is HomeItem.NotificationsWidget }
            ?.firstNotNullOfOrNull { card ->
                val controller = ui.layout.smartHubScrollControllers[card.id]
                if (controller != null && controller.first()) controller.second else null
            }
        val scrolledVerticalPageAction = currentPage
            ?.let { page ->
                val controller = ui.layout.pageScrollControllers[page.id]
                if (controller != null && controller.first()) controller.second else null
            }

        when {
            ui.activeDrag != null -> {
                ui.activeDrag = null
                ui.dismissImmediateOverlays()
            }
            ui.activePopupWidgetShortcutId != null -> ui.activePopupWidgetShortcutId = null
            ui.isPagesOverviewOpen -> ui.isPagesOverviewOpen = false
            ui.activeWidgetAzPadOverlay != null -> ui.activeWidgetAzPadOverlay = null
            ui.activeContextMenu != null -> ui.activeContextMenu = null
            ui.openFolderStack.size > 1 -> ui.popFolder()
            ui.openFolderTarget != null -> ui.openFolderTarget = null
            ui.editingSmartHubWidgetId != null -> ui.editingSmartHubWidgetId = null
            ui.resizingWidgetId != null -> ui.resizingWidgetId = null
            ui.drawerSearchQuery.isNotEmpty() -> {
                ui.drawerSearchQuery = ""
                closeFullDrawerSearchOverlayAction?.invoke()
            }
            closeFullDrawerSearchOverlayAction != null -> closeFullDrawerSearchOverlayAction()
            ui.drawerAzFilterLetter != null -> ui.drawerAzFilterLetter = null
            ui.drawerFilterMode != DrawerFilterMode.ALL -> ui.drawerFilterMode = DrawerFilterMode.ALL
            ui.isDrawerOpen &&
                launcherState.settings.resetDrawerSortOnBack &&
                launcherState.settings.drawerSortMode != DrawerSortMode.SMART -> {
                stateHolder.updateSettings { copy(drawerSortMode = DrawerSortMode.SMART) }
            }
            scrolledFullDrawerAction != null -> scrolledFullDrawerAction()
            ui.isDrawerOpen -> {
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            }
            activeSearchWidgetId != null -> {
                ui.widgetSearchQueries.remove(activeSearchWidgetId)
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
                ui.layout.drawerWidgetSearchOverlayClosers[activeSearchWidgetId]?.second?.invoke()
            }
            ui.focusedDrawerWidgetId != null -> {
                val prevFocused = ui.focusedDrawerWidgetId
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
                if (prevFocused != null) {
                    ui.layout.drawerWidgetSearchOverlayClosers[prevFocused]?.second?.invoke()
                }
            }
            closeWidgetSearchOverlayAction != null -> closeWidgetSearchOverlayAction()
            activeAzWidgetId != null -> ui.widgetAzFilterLetters.remove(activeAzWidgetId)
            activeFilteredWidgetId != null -> ui.widgetFilterModes.remove(activeFilteredWidgetId)
            currentPageDrawerWidgetIds.isNotEmpty() &&
                launcherState.settings.resetDrawerSortOnBack &&
                launcherState.settings.drawerSortMode != DrawerSortMode.SMART -> {
                stateHolder.updateSettings { copy(drawerSortMode = DrawerSortMode.SMART) }
            }
            scrolledDrawerWidgetAction != null -> scrolledDrawerWidgetAction()
            hasExpandedAutoCollapseOnPage -> {
                NotificationUiRuntimeStore.collapseAllAutoCollapseSections(currentPageSmartHubIds)
            }
            scrolledSmartHubAction != null -> scrolledSmartHubAction()
            scrolledVerticalPageAction != null -> scrolledVerticalPageAction()
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch {
                pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
            }
        }
    }
}

@Composable
internal fun rememberSmartHubBridge(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    notifiedAppKeys: List<String>,
    smartHubAzPadRows: List<List<DrawerAzPadCell>>,
    onLaunchApp: (AppInfo) -> Unit,
    onExecutePinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onRequestBackupLayout: () -> Unit,
    resolveDragThresholdPx: (DragPayload) -> Float,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
): SmartHubBridge {
    val smartHubSlice = stateHolder.smartHubBridgeSlice
    val latestOnLaunchApp by rememberUpdatedState(onLaunchApp)
    val latestOnExecutePinnedShortcut by rememberUpdatedState(onExecutePinnedShortcut)
    val latestOnOpenContact by rememberUpdatedState(onOpenContact)
    val latestOnRequestBackupLayout by rememberUpdatedState(onRequestBackupLayout)
    val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    return remember(
        smartHubSlice,
        ui.allApps,
        appsByKey,
        appIconByPackage,
        ui.shortcutIcons,
        ui.cachedContactPhotos,
        notifiedAppKeys,
        smartHubAzPadRows,
        ui.editingSmartHubWidgetId
    ) {
        val liveState = stateHolder.state
        val foldersCount = liveState.countCreatedFolders()
        val addedCount = liveState.countAddedShortcutsAndContacts()
        val hiddenCount = smartHubSlice.hiddenDrawerItemKeys.size
        SmartHubBridge(
            launcherState = liveState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifiedAppKeys = notifiedAppKeys,
            searchPosition = smartHubSlice.searchPosition,
            containers = smartHubSlice.smartHubContainers,
            smartHubWidgets = smartHubSlice.smartHubWidgets,
            smartHubBuiltins = smartHubSlice.smartHubBuiltins,
            editingSmartHubWidgetId = ui.editingSmartHubWidgetId,
            azPadRows = smartHubAzPadRows,
            foldersCount = foldersCount,
            addedItemsCount = addedCount,
            hiddenItemsCount = hiddenCount,
            hasReorderablePinnedItems = liveState.orderedPinnedDrawerItemTokens().size >= 2,
            onLaunchApp = { app -> latestOnLaunchApp(app) },
            onLongPressApp = { app, anchor ->
                val recentId = stateHolder.state.recentlyUsedItems.firstOrNull {
                    it is RecentlyUsedItem.App && it.appKey == app.key
                }?.id
                ui.activeContextMenu = ContextMenuTarget.App(
                    AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        isInDrawer = true,
                        anchorRect = anchor,
                        recentlyUsedItemId = recentId
                    )
                )
            },
            onLaunchShortcut = { sc -> latestOnExecutePinnedShortcut(sc) },
            onLongPressShortcut = { sc, anchor ->
                val live = stateHolder.state
                val inDrawer = live.isShortcutInDrawer(sc.id)
                val recentId = live.recentlyUsedItems.firstOrNull {
                    it is RecentlyUsedItem.Shortcut && it.shortcutId == sc.id
                }?.id
                ui.activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = sc.id,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer,
                        anchorRect = anchor,
                        recentlyUsedItemId = recentId
                    )
                )
            },
            onOpenContact = { contact -> latestOnOpenContact(contact) },
        onLongPressContact = { contact, anchor ->
            val live = stateHolder.state
            val inDrawer = live.isContactInDrawer(contact.lookupKey)
            val recentId = live.recentlyUsedItems.firstOrNull {
                it is RecentlyUsedItem.Contact && it.lookupKey == contact.lookupKey
            }?.id
            ui.activeContextMenu = ContextMenuTarget.Contact(
                ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (live.hasActiveUsage(MostUsedKeys.forContact(contact.lookupKey)) || recentId != null),
                    anchorRect = anchor,
                    recentlyUsedItemId = recentId
                )
            )
        },
        onOpenFolder = { folder, anchor ->
            stateHolder.recordRecentlyUsedItem(RecentlyUsedItem.Folder(folder.id))
            val folderLoc = if (stateHolder.state.isFolderInDrawer(folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
            ui.openFolderTarget = FolderContextTarget(
                folderId = folder.id,
                location = folderLoc,
                anchorRect = anchor,
                touchPosition = ui.layout.lastTouchRootPos
            )
        },
        onLongPressFolder = { folder, anchor ->
            val recentId = stateHolder.state.recentlyUsedItems.firstOrNull {
                it is RecentlyUsedItem.Folder && it.folderId == folder.id
            }?.id
            val folderLoc = if (stateHolder.state.isFolderInDrawer(folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
            ui.activeContextMenu = ContextMenuTarget.Folder(
                FolderContextTarget(
                    folderId = folder.id,
                    location = folderLoc,
                    anchorRect = anchor,
                    recentlyUsedItemId = recentId
                )
            )
        },
        onLongPressFolderItem = { folderId, tile, anchor ->
            val live = stateHolder.state
            val userFolderId = folderId.takeIf { it in live.folders }
            val folderLoc = if (live.isFolderInDrawer(folderId)) FolderLocation.DRAWER else FolderLocation.HOME
            when (tile) {
                is SmartHubTileItem.AppTile -> {
                    ui.activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = tile.app,
                            homeItemId = null,
                            folderId = userFolderId,
                            isInDrawer = userFolderId == null,
                            anchorRect = anchor
                        )
                    )
                }
                is SmartHubTileItem.ShortcutTile -> {
                    val inDrawer = live.isShortcutInDrawer(tile.shortcut.id)
                    ui.activeContextMenu = ContextMenuTarget.Shortcut(
                        PinnedShortcutMenuTarget(
                            shortcutId = tile.shortcut.id,
                            homeItemId = null,
                            folderId = userFolderId,
                            isInDrawer = userFolderId == null && inDrawer,
                            isMostUsedOnly = userFolderId == null && !inDrawer,
                            anchorRect = anchor
                        )
                    )
                }
                is SmartHubTileItem.ContactTile -> {
                    val inDrawer = live.isContactInDrawer(tile.contact.lookupKey)
                    ui.activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = tile.contact,
                            homeItemId = null,
                            folderId = userFolderId,
                            isInDrawer = userFolderId == null && inDrawer,
                            anchorRect = anchor
                        )
                    )
                }
                is SmartHubTileItem.FolderTile -> {
                    ui.activeContextMenu = ContextMenuTarget.Folder(
                        FolderContextTarget(
                            folderId = tile.folder.id,
                            location = folderLoc,
                            parentFolderId = userFolderId,
                            anchorRect = anchor
                        )
                    )
                }
            }
        },
        onOpenDrawer = {
            ui.resizingWidgetId = null
            ui.drawerSearchQuery = ""
            ui.drawerAzFilterLetter = null
            ui.drawerFilterMode = DrawerFilterMode.ALL
            ui.drawerAutoFocusSearch = false
            ui.isDrawerOpen = true
        },
        onOpenDrawerSearch = {
            ui.resizingWidgetId = null
            ui.drawerSearchQuery = ""
            ui.drawerAzFilterLetter = null
            ui.drawerFilterMode = DrawerFilterMode.ALL
            ui.drawerAutoFocusSearch = true
            ui.isDrawerOpen = true
        },
        onOpenDrawerWithAzLetter = { letter ->
            ui.resizingWidgetId = null
            ui.drawerSearchQuery = ""
            ui.drawerFilterMode = DrawerFilterMode.ALL
            ui.drawerAzFilterLetter = letter
            ui.drawerAutoFocusSearch = false
            ui.isDrawerOpen = true
        },
        onLockScreen = callbacks.onLockScreen,
        onUpdateAzPadOverlay = { overlay ->
            ui.activeWidgetAzPadOverlay = overlay
        },
        onSelectSortModeAndOpenDrawer = { mode ->
            stateHolder.updateSettings { copy(drawerSortMode = mode) }
            ui.resizingWidgetId = null
            ui.drawerAutoFocusSearch = false
            ui.isDrawerOpen = true
        },
        onSelectFilterModeAndOpenDrawer = { mode ->
            val openFiltered = {
                ui.resizingWidgetId = null
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = mode
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            }
            if (
                mode == DrawerFilterMode.HIDDEN &&
                stateHolder.state.settings.lockHiddenItemsVault &&
                !AppLockSessionStore.isHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
            ) {
                callbacks.onAuthenticateUser(
                    "Unlock Hidden Vault",
                    "Verify identity to view hidden items"
                ) {
                    AppLockSessionStore.markHiddenVaultUnlocked(stateHolder.state.settings.appLockTimeoutSeconds)
                    openFiltered()
                }
            } else {
                openFiltered()
            }
        },
        onCreateDrawerFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER)) },
        onReorderPinnedItems = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
        onAddDrawerShortcut = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
        onAddDrawerContact = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
        onCreateContact = { callbacks.onRequestCreateContact(null) },
        onOpenSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
        onBackupLayout = { latestOnRequestBackupLayout() },
        onRestoreLayout = callbacks.onRestoreLayout,
        onSetEditingSmartHubWidgetId = { tok -> ui.editingSmartHubWidgetId = tok },
        onAddWidgetToSmartHubContainer = { containerId ->
            ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.SmartHubContainerTarget(containerId)))
        },
        onToggleSmartHubWidgetSlotPadding = { containerId, slotId ->
            stateHolder.toggleSmartHubWidgetSlotPadding(containerId, slotId)
        },
        onOpenSmartHubWidgetSettings = { appWidgetId -> callbacks.onOpenWidgetSettings(appWidgetId) },
        onRebindSmartHubWidgetSlot = { containerId, slot ->
            slot.providerComponent?.let { comp ->
                callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindSmartHubWidget(containerId, slot.id))
            }
        },
        onDeleteSmartHubWidgetSlot = { containerId, slotId ->
            if (ui.editingSmartHubWidgetId == "$containerId:slot:$slotId") {
                ui.editingSmartHubWidgetId = null
            }
            stateHolder.deleteSmartHubWidgetSlot(containerId, slotId)
            callbacks.onShowToast("Removed widget from container")
        },
        onAddIconsToSmartHubCanvas = { containerId ->
            ui.openDialog(LauncherDialog.PickingCanvasIcons(containerId))
        },
        onMoveOrResizeSmartHubCanvasWidget = { containerId, slotId, newRect ->
            stateHolder.moveOrResizeSmartHubCanvasWidget(containerId, slotId, newRect)
        },
        onMoveSmartHubCanvasIcon = { containerId, iconId, targetCol, targetRow ->
            stateHolder.moveSmartHubCanvasIcon(containerId, iconId, targetCol, targetRow)
        },
        onDeleteSmartHubCanvasIcon = { containerId, iconId ->
            if (ui.editingSmartHubWidgetId == "$containerId:icon:$iconId") {
                ui.editingSmartHubWidgetId = "canvas:$containerId"
            }
            stateHolder.deleteSmartHubCanvasIcon(containerId, iconId)
            callbacks.onShowToast("Removed icon from canvas")
        },
        onUpdateSmartHubCanvasGridSize = { containerId, gridCols, gridRows ->
            val ok = stateHolder.updateSmartHubCanvasGridSize(containerId, gridCols, gridRows)
            if (!ok) {
                callbacks.onShowToast("Move or remove items at the edge before shrinking grid")
            }
            ok
        },
        onSetSmartHubCanvasDynamicHeight = { containerId, dynamicHeight ->
            stateHolder.setSmartHubCanvasDynamicHeight(containerId, dynamicHeight)
        },
        onLongPressCanvasIcon = { containerId, iconId, tile, anchor ->
            when (tile) {
                is SmartHubTileItem.AppTile -> {
                    ui.activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = tile.app,
                            homeItemId = null,
                            isInDrawer = true,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    )
                }
                is SmartHubTileItem.ShortcutTile -> {
                    val inDrawer = stateHolder.state.isShortcutInDrawer(tile.shortcut.id)
                    ui.activeContextMenu = ContextMenuTarget.Shortcut(
                        PinnedShortcutMenuTarget(
                            shortcutId = tile.shortcut.id,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    )
                }
                is SmartHubTileItem.ContactTile -> {
                    val live = stateHolder.state
                    val inDrawer = live.isContactInDrawer(tile.contact.lookupKey)
                    ui.activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = tile.contact,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer && live.hasActiveUsage(MostUsedKeys.forContact(tile.contact.lookupKey)),
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    )
                }
                is SmartHubTileItem.FolderTile -> {
                    val folderLoc = if (stateHolder.state.isFolderInDrawer(tile.folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
                    ui.activeContextMenu = ContextMenuTarget.Folder(
                        FolderContextTarget(
                            folderId = tile.folder.id,
                            location = folderLoc,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    )
                }
            }
        },
        onLongPressCanvasWidget = { containerId, slotId, anchor ->
            if (stateHolder.state.settings.lockLayoutEditing) {
                callbacks.onShowToast("Layout editing is locked")
            } else {
                ui.activeContextMenu = ContextMenuTarget.CanvasWidget(
                    CanvasWidgetMenuTarget(
                        containerId = containerId,
                        slotId = slotId,
                        anchorRect = anchor
                    )
                )
            }
        },
        onLongPressSmartHubContainer = { cardId, sectionToken ->
            if (stateHolder.state.settings.lockLayoutEditing) {
                callbacks.onShowToast("Layout editing is locked")
            } else {
                ui.activeContextMenu = ContextMenuTarget.HomeWidget(
                    itemId = cardId,
                    smartHubContainerToken = sectionToken
                )
            }
        },
        onEditSmartHubBuiltin = { cardId, builtinId ->
            val allHubs = stateHolder.state.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.SmartHub>() }
            val targetCard = allHubs.firstOrNull { it.id == cardId }
            val scopeId = if (targetCard != null && (targetCard.hasCustomOverrides || allHubs.size > 1)) cardId else null
            ui.openSmartHubBuiltinEditor(builtinId, scopeId)
        },
        getHoveredFolderId = { ui.layout.hoveredFolderDropId },
        onRegisterFolderBounds = { key, folderId, rect ->
            ui.layout.smartHubFolderBounds[key] = folderId to rect
        },
        onUnregisterFolderBounds = { key ->
            ui.layout.smartHubFolderBounds.remove(key)
        },
        onStartDrag = { payload, startPos ->
            val locked = stateHolder.state.settings.lockLayoutEditing
            if (!locked) {
                ui.resizingWidgetId = null
                ui.activeDrag = ActiveDrag(
                    payload = payload,
                    currentPosition = startPos,
                    promotedToHome = true,
                    dragThresholdPx = latestResolveDragThresholdPx(payload)
                )
            }
            ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
        },
        onDragDelta = { delta ->
            ui.activeDrag = ui.activeDrag?.let { current ->
                val nextDist = current.totalDistancePx + delta.getDistance()
                val next = current.copy(
                    currentPosition = current.currentPosition + delta,
                    totalDistancePx = nextDist,
                    promotedToHome = true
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
}

@Stable
internal class LauncherActionHandlers(
    val executeLauncherAction: (LauncherActionType) -> Unit,
    val executePinnedShortcut: (PinnedShortcut) -> Unit,
    val triggerHomeGestureAction: (HomeGestureAction, String) -> Unit,
    val handleContactTap: (CachedContact) -> Unit,
    val homeSwipeUpCallback: (() -> Unit)?,
    val homeSwipeDownCallback: (() -> Unit)?
)

@Composable
internal fun rememberLauncherActionHandlers(
    ui: LauncherUiState,
    launcherState: LauncherState,
    stateHolder: LauncherStateHolder,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    callbacks: LauncherActivityCallbacks
): LauncherActionHandlers {
    val context = LocalContext.current
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val executeLauncherAction: (LauncherActionType) -> Unit = remember(ui, callbacks) {
        { action ->
            when (action) {
                LauncherActionType.LOCK_SCREEN -> callbacks.onLockScreen()
                LauncherActionType.PULL_NOTIFICATIONS -> callbacks.onPullNotifications()
                LauncherActionType.PULL_STATUS_BAR -> callbacks.onPullStatusBar()
                LauncherActionType.RECENTS -> callbacks.onOpenRecents()
                LauncherActionType.APP_DRAWER -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.editingSmartHubWidgetId = null
                    ui.drawerAutoFocusSearch = false
                    ui.isDrawerOpen = true
                }
                LauncherActionType.SEARCH -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.editingSmartHubWidgetId = null
                    ui.drawerSearchQuery = ""
                    ui.drawerAutoFocusSearch = true
                    ui.isDrawerOpen = true
                }
                LauncherActionType.NOTIFICATIONS -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.openDialog(LauncherDialog.AllNotifications)
                }
                LauncherActionType.SETTINGS -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.openDialog(LauncherDialog.Settings())
                }
                LauncherActionType.LOCK_ALL_APPS -> {
                    AppLockSessionStore.lockAllNow()
                    if (ui.drawerFilterMode == DrawerFilterMode.HIDDEN) {
                        ui.drawerFilterMode = DrawerFilterMode.ALL
                    }
                    ui.widgetFilterModes.entries
                        .filter { it.value == DrawerFilterMode.HIDDEN }
                        .map { it.key }
                        .forEach { ui.widgetFilterModes.remove(it) }
                    callbacks.onShowToast("Re-locked all protected apps & hidden vault")
                }
            }
        }
    }

    val executePinnedShortcut: (PinnedShortcut) -> Unit = remember(ui, stateHolder, callbacks, executeLauncherAction) {
        { sc ->
            stateHolder.recordShortcutLaunch(sc.id)
            val action = LauncherBuiltinShortcuts.resolveAction(sc)
            when {
                LauncherBuiltinShortcuts.isPopupWidget(sc) -> {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    ui.activePopupWidgetShortcutId = sc.id
                }
                action != null -> executeLauncherAction(action)
                LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    ui.openDialog(LauncherDialog.NotificationHistory)
                }
                else -> callbacks.onLaunchPinnedShortcut(sc)
            }
        }
    }

    val triggerHomeGestureAction: (HomeGestureAction, String) -> Unit = remember(
        ui,
        stateHolder,
        callbacks,
        executeLauncherAction,
        executePinnedShortcut
    ) {
        { gestureAction, target ->
            when (gestureAction) {
                HomeGestureAction.NONE -> Unit
                HomeGestureAction.LAUNCH_APP -> {
                    val app = latestAppsByKey[target]
                    if (app != null) {
                        ui.openFolderTarget = null
                        ui.resizingWidgetId = null
                        ui.editingSmartHubWidgetId = null
                        ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.drawerSearchQuery = ""
                        stateHolder.recordAppLaunch(app.key)
                        callbacks.onLaunchApp(app)
                    } else {
                        callbacks.onShowToast("Assigned app is unavailable")
                    }
                }
                HomeGestureAction.LAUNCH_SHORTCUT -> {
                    val sc = stateHolder.state.pinnedShortcuts[target]
                    if (sc != null) {
                        executePinnedShortcut(sc)
                    } else {
                        callbacks.onShowToast("Assigned shortcut is unavailable")
                    }
                }
                else -> gestureAction.launcherAction?.let(executeLauncherAction)
            }
        }
    }

    val gestureSettings = stateHolder.gestureSettingsSlice
    val homeSwipeUpCallback: (() -> Unit)? = remember(
        gestureSettings.swipeUpHomeAction,
        gestureSettings.swipeUpHomeTarget,
        triggerHomeGestureAction
    ) {
        if (gestureSettings.swipeUpHomeAction != HomeGestureAction.NONE) {
            {
                triggerHomeGestureAction(
                    gestureSettings.swipeUpHomeAction,
                    gestureSettings.swipeUpHomeTarget
                )
            }
        } else {
            null
        }
    }
    val homeSwipeDownCallback: (() -> Unit)? = remember(
        gestureSettings.swipeDownHomeAction,
        gestureSettings.swipeDownHomeTarget,
        triggerHomeGestureAction
    ) {
        if (gestureSettings.swipeDownHomeAction != HomeGestureAction.NONE) {
            {
                triggerHomeGestureAction(
                    gestureSettings.swipeDownHomeAction,
                    gestureSettings.swipeDownHomeTarget
                )
            }
        } else {
            null
        }
    }

    val handleContactTap: (CachedContact) -> Unit = remember(ui, stateHolder, scope, context, callbacks) {
        { contact ->
            val defaultAction = stateHolder.state.contactDefaultActions[contact.lookupKey]
            if (defaultAction == null) {
                ui.openDialog(LauncherDialog.ContactActions(contact))
            } else {
                fun dismissAndRecord() {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                }
                when (defaultAction.type) {
                    ContactDefaultActionType.CALL -> {
                        val phone = defaultAction.phoneNumber?.takeIf { it.isNotBlank() } ?: contact.primaryPhone
                        if (!phone.isNullOrBlank()) {
                            dismissAndRecord()
                            callbacks.onDialContact(phone)
                        } else {
                            ui.openDialog(LauncherDialog.ContactActions(contact))
                        }
                    }
                    ContactDefaultActionType.SMS -> {
                        val phone = defaultAction.phoneNumber?.takeIf { it.isNotBlank() } ?: contact.primaryPhone
                        if (!phone.isNullOrBlank()) {
                            dismissAndRecord()
                            callbacks.onMessageContact(phone)
                        } else {
                            ui.openDialog(LauncherDialog.ContactActions(contact))
                        }
                    }
                    ContactDefaultActionType.EMAIL -> {
                        val email = defaultAction.emailAddress?.takeIf { it.isNotBlank() }
                        if (!email.isNullOrBlank()) {
                            dismissAndRecord()
                            callbacks.onEmailContact(email)
                        } else {
                            ui.openDialog(LauncherDialog.ContactActions(contact))
                        }
                    }
                    ContactDefaultActionType.OPEN_CARD -> {
                        dismissAndRecord()
                        callbacks.onOpenContact(contact)
                    }
                    ContactDefaultActionType.DYNAMIC_APP -> {
                        val pkg = defaultAction.packageName.orEmpty()
                        val mime = defaultAction.mimeType.orEmpty()
                        val cachedAction = ui.contactSearchResults
                            .firstOrNull { it.lookupKey == contact.lookupKey || (contact.contactId > 0L && it.contactId == contact.contactId) }
                            ?.dynamicActions
                            ?.firstOrNull { it.packageName == pkg && it.mimeType.equals(mime, ignoreCase = true) }
                        if (cachedAction != null) {
                            dismissAndRecord()
                            callbacks.onLaunchContactDynamicAction(cachedAction)
                        } else if (pkg.isNotBlank() && mime.isNotBlank()) {
                            scope.launch {
                                val resolved = ContactsRepository.resolveDynamicActionForDefault(
                                    context = context,
                                    contact = contact,
                                    packageName = pkg,
                                    mimeType = mime,
                                    iconShape = stateHolder.state.settings.iconShape
                                )
                                if (resolved != null) {
                                    dismissAndRecord()
                                    callbacks.onLaunchContactDynamicAction(resolved)
                                } else {
                                    callbacks.onShowToast("Saved default action unavailable — choose another")
                                    ui.openDialog(LauncherDialog.ContactActions(contact))
                                }
                            }
                        } else {
                            ui.openDialog(LauncherDialog.ContactActions(contact))
                        }
                    }
                }
            }
        }
    }

    return remember(
        executeLauncherAction,
        executePinnedShortcut,
        triggerHomeGestureAction,
        handleContactTap,
        homeSwipeUpCallback,
        homeSwipeDownCallback
    ) {
        LauncherActionHandlers(
            executeLauncherAction = executeLauncherAction,
            executePinnedShortcut = executePinnedShortcut,
            triggerHomeGestureAction = triggerHomeGestureAction,
            handleContactTap = handleContactTap,
            homeSwipeUpCallback = homeSwipeUpCallback,
            homeSwipeDownCallback = homeSwipeDownCallback
        )
    }
}

@Stable
internal class LauncherNotificationUiState(
    val activeNotifications: List<ActiveNotificationItem>,
    val visibleNotifications: List<ActiveNotificationItem>,
    val hiddenOngoingCount: Int,
    val notifiedAppKeys: List<String>,
    val smartHubBehavior: SmartHubBehaviorConfig,
    val notificationBadgesByPackage: Map<String, NotificationBadgeInfo>
)

@Composable
internal fun rememberLauncherNotificationUiState(
    ui: LauncherUiState,
    launcherState: LauncherState,
    isActivityStarted: Boolean,
    resumeTick: Int,
    homeSwipeUpCallback: (() -> Unit)?,
    homeSwipeDownCallback: (() -> Unit)?,
    callbacks: LauncherActivityCallbacks
): LauncherNotificationUiState {
    val context = LocalContext.current

    val activeNotifications by NotificationHub.notifications.collectAsStateWithLifecycle()
    val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
    LaunchedEffect(activeNotifications) {
        NotificationSnoozeStore.ensureLoadedAsync(context)
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = activeNotifications.mapTo(HashSet()) { it.key },
            context = context
        )
    }

    LaunchedEffect(isActivityStarted, NotificationSnoozeStore.entries.size) {
        if (!isActivityStarted || NotificationSnoozeStore.entries.isEmpty()) return@LaunchedEffect
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
            context = context
        )
        while (NotificationSnoozeStore.entries.isNotEmpty()) {
            delay(15_000L)
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
                context = context
            )
        }
    }

    var ruleTimeWindowTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActivityStarted, launcherState.notificationRules, ruleTimeWindowTick) {
        if (!isActivityStarted) return@LaunchedEffect
        val waitMs = NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(launcherState.notificationRules)
            ?: return@LaunchedEffect
        delay(waitMs + 500L)
        if (isActivityStarted) {
            ruleTimeWindowTick++
        }
    }

    val isPrivateSpaceLocked = remember(ui.deviceProfiles) {
        ui.deviceProfiles.firstOrNull { it.type == AppProfileType.PRIVATE }?.isQuietMode == true
    }
    val visibleNotifications = remember(
        activeNotifications,
        isPrivateSpaceLocked,
        launcherState.settings.hideOngoingNotifications,
        launcherState.settings.redactLockedAppNotifications,
        launcherState.settings.appLockTimeoutSeconds,
        launcherState.lockedAppKeys,
        launcherState.notificationRules,
        resumeTick,
        ruleTimeWindowTick,
        appLockSessionTick
    ) {
        val profileFiltered = if (isPrivateSpaceLocked) {
            activeNotifications.filterNot { it.profileType == AppProfileType.PRIVATE }
        } else {
            activeNotifications
        }
        val decorated = if (launcherState.notificationRules.isEmpty()) {
            profileFiltered
        } else {
            val nowMs = System.currentTimeMillis()
            profileFiltered.map { notif ->
                val eval = NotificationRuleEngine.evaluateDisplay(
                    notification = notif,
                    rules = launcherState.notificationRules,
                    nowMillis = nowMs
                )
                notif.copy(
                    isRulePinned = eval.isPinned,
                    ruleHighlightColorArgb = eval.highlightColorArgb,
                    isRuleForceIncluded = eval.forceIncludeInCard
                )
            }
        }
        val filtered = if (launcherState.settings.hideOngoingNotifications) {
            decorated.filter {
                it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
            }
        } else {
            decorated
        }
        val shouldRedact = launcherState.settings.redactLockedAppNotifications &&
            launcherState.lockedAppKeys.isNotEmpty()
        val timeoutSec = launcherState.settings.appLockTimeoutSeconds
        val privacySafe = if (!shouldRedact) {
            filtered
        } else {
            filtered.map { notif ->
                if (
                    launcherState.isPackageLocked(notif.packageName) &&
                    !AppLockSessionStore.isPackageUnlocked(notif.packageName, timeoutSec)
                ) {
                    notif.copy(
                        subText = "Locked",
                        title = notif.appName.ifBlank { "Locked app" },
                        text = "Content hidden — tap to unlock",
                        largeIcon = null,
                        actions = emptyList(),
                        isGroupConversation = false,
                        conversationAvatar = null,
                        bigPicture = null,
                        bigPictureDescription = null,
                        messages = emptyList(),
                        chronometer = null,
                        callInfo = null,
                        progress = null,
                        mediaProgress = null,
                        customContentView = null,
                        customBigContentView = null
                    )
                } else {
                    notif
                }
            }
        }
        privacySafe.sortedWith(
            compareByDescending<ActiveNotificationItem> { it.isRulePinned }
                .thenByDescending { it.isMedia }
                .thenByDescending { it.postTime }
        )
    }
    val hiddenOngoingCount = (activeNotifications.size - visibleNotifications.size).coerceAtLeast(0)
    val notifiedAppKeys = remember(visibleNotifications, ui.allApps) {
        computeNotifiedAppKeys(visibleNotifications, ui.allApps)
    }

    val latestHomeSwipeUp by rememberUpdatedState(homeSwipeUpCallback)
    val latestHomeSwipeDown by rememberUpdatedState(homeSwipeDownCallback)
    val hasHomeSwipeUp = homeSwipeUpCallback != null
    val hasHomeSwipeDown = homeSwipeDownCallback != null

    val smartHubBehavior = remember(
        launcherState.settings.showNotificationsInSmartHub,
        launcherState.settings.showWeatherCalendarInSmartHub,
        launcherState.settings.pinWeatherCalendarInSmartHub,
        launcherState.settings.pinNotificationsInSmartHub,
        launcherState.settings.notificationIncludePackages,
        launcherState.settings.notificationExcludePackages,
        launcherState.settings.notificationSwipeLeftAction,
        launcherState.settings.notificationSwipeRightAction,
        launcherState.settings.notificationSnoozeMinutes,
        hasHomeSwipeUp,
        hasHomeSwipeDown,
        launcherState.settings.showWidgetBorders,
        launcherState.settings.notificationTextScalePercent,
        launcherState.settings.notificationHeaderTextScalePercent,
        launcherState.settings.notificationTitleTextScalePercent,
        launcherState.settings.notificationBodyTextScalePercent,
        launcherState.settings.notificationImageScalePercent,
        launcherState.settings.notificationAppIconScalePercent,
        launcherState.settings.notificationThumbScalePercent,
        launcherState.settings.notificationBigPictureScalePercent,
        launcherState.settings.notificationChatPhotoScalePercent,
        launcherState.settings.showNotificationSnoozeButton,
        launcherState.settings.notificationControlButtonScalePercent,
        launcherState.settings.notificationActionButtonScalePercent,
        launcherState.settings.notificationItemSpacingDp,
        launcherState.settings.smartHubContainerSpacingDp,
        launcherState.settings.smartHubPaddingDp,
        launcherState.settings.hideSmartHubBackground,
        launcherState.settings.blurSmartHubBackground,
        launcherState.settings.showNotificationsHeader,
        launcherState.settings.notificationMaxVisibleCount,
        launcherState.settings.autoCollapseEmptyNotifications,
        launcherState.settings.groupNotificationsByApp,
        launcherState.settings.smartHubStickyContainerHeaders,
        launcherState.settings.smartHubPinCollapsedScrolledHeaders,
        NotificationSnoozeStore.entries.size
    ) {
        SmartHubBehaviorConfig(
            showNotifications = launcherState.settings.showNotificationsInSmartHub,
            showWeatherCalendarInSmartHub = launcherState.settings.showWeatherCalendarInSmartHub,
            pinWeatherCalendarAtTop = launcherState.settings.pinWeatherCalendarInSmartHub,
            pinNotificationsAtTop = launcherState.settings.pinNotificationsInSmartHub,
            includePackages = launcherState.settings.notificationIncludePackages,
            excludePackages = launcherState.settings.notificationExcludePackages,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            onSnoozeNotification = { key, mins ->
                val targetNotif = NotificationHub.notifications.value.firstOrNull { it.key == key }
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    if (targetNotif != null && targetNotif.profileType != AppProfileType.PRIVATE) {
                        NotificationSnoozeStore.recordSnooze(targetNotif, mins, context)
                    }
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
            onSwipeUpHome = if (hasHomeSwipeUp) ({ latestHomeSwipeUp?.invoke() }) else null,
            onSwipeDownHome = if (hasHomeSwipeDown) ({ latestHomeSwipeDown?.invoke() }) else null,
            showWidgetBorders = launcherState.settings.showWidgetBorders,
            textScalePercent = launcherState.settings.notificationTextScalePercent,
            headerTextScalePercent = launcherState.settings.notificationHeaderTextScalePercent,
            titleTextScalePercent = launcherState.settings.notificationTitleTextScalePercent,
            bodyTextScalePercent = launcherState.settings.notificationBodyTextScalePercent,
            imageScalePercent = launcherState.settings.notificationImageScalePercent,
            appIconScalePercent = launcherState.settings.notificationAppIconScalePercent,
            thumbScalePercent = launcherState.settings.notificationThumbScalePercent,
            bigPictureScalePercent = launcherState.settings.notificationBigPictureScalePercent,
            chatPhotoScalePercent = launcherState.settings.notificationChatPhotoScalePercent,
            showSnoozeButton = launcherState.settings.showNotificationSnoozeButton,
            controlButtonScalePercent = launcherState.settings.notificationControlButtonScalePercent,
            actionButtonScalePercent = launcherState.settings.notificationActionButtonScalePercent,
            itemSpacingDp = launcherState.settings.notificationItemSpacingDp,
            containerSpacingDp = launcherState.settings.smartHubContainerSpacingDp,
            cardPaddingDp = launcherState.settings.smartHubPaddingDp,
            hideBackground = launcherState.settings.hideSmartHubBackground,
            blurBackground = launcherState.settings.blurSmartHubBackground,
            showNotificationsHeader = launcherState.settings.showNotificationsHeader,
            maxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = launcherState.settings.autoCollapseEmptyNotifications,
            groupNotificationsByApp = launcherState.settings.groupNotificationsByApp,
            stickyContainerHeaders = launcherState.settings.smartHubStickyContainerHeaders,
            pinCollapsedScrolledHeaders = launcherState.settings.smartHubPinCollapsedScrolledHeaders,
            snoozedCount = NotificationSnoozeStore.entries.size,
            onOpenSnoozedQueue = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.SnoozedQueue)
            },
            onOpenNotificationHistory = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationHistory)
            },
            onOpenNotificationRules = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationRules)
            },
            onOpenAllNotifications = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.AllNotifications)
            },
            onOpenSettings = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationsSectionSettings())
            },
            onRegisterScrollController = { cardId, isScrolled, scrollToTop ->
                ui.layout.smartHubScrollControllers[cardId] = isScrolled to scrollToTop
            },
            onUnregisterScrollController = { cardId ->
                ui.layout.smartHubScrollControllers.remove(cardId)
            }
        )
    }

    LaunchedEffect(visibleNotifications) {
        NotificationUiRuntimeStore.pruneSeenNotifications(visibleNotifications)
    }

    val notificationBadgesByPackage by remember(
        visibleNotifications,
        launcherState.settings.showNotificationBadges
    ) {
        derivedStateOf {
            if (!launcherState.settings.showNotificationBadges || visibleNotifications.isEmpty()) {
                emptyMap()
            } else {
                val grouped = LinkedHashMap<String, NotificationBadgeInfo>()
                visibleNotifications.forEach { notif ->
                    val badgeKey = notif.notificationBadgeKey
                    val unseen = !NotificationUiRuntimeStore.isNotificationSeen(notif)
                    val prev = grouped[badgeKey]
                    grouped[badgeKey] = if (prev == null) {
                        NotificationBadgeInfo(count = 1, hasUnseen = unseen)
                    } else {
                        NotificationBadgeInfo(count = prev.count + 1, hasUnseen = prev.hasUnseen || unseen)
                    }
                }
                grouped
            }
        }
    }

    return remember(
        activeNotifications,
        visibleNotifications,
        hiddenOngoingCount,
        notifiedAppKeys,
        smartHubBehavior,
        notificationBadgesByPackage
    ) {
        LauncherNotificationUiState(
            activeNotifications = activeNotifications,
            visibleNotifications = visibleNotifications,
            hiddenOngoingCount = hiddenOngoingCount,
            notifiedAppKeys = notifiedAppKeys,
            smartHubBehavior = smartHubBehavior,
            notificationBadgesByPackage = notificationBadgesByPackage
        )
    }
}
