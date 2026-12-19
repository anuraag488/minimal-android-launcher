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
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordRecentSearchItem
import com.anu.launcher.data.setSmartHubCanvasDynamicHeight
import com.anu.launcher.data.toggleSmartHubWidgetSlotPadding
import com.anu.launcher.data.updateSmartHubCanvasGridSize
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.NotificationCardQuickHubBridge
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.QuickHubTileItem
import com.anu.launcher.ui.screens.DrawerAzPadCell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
                    is HomeItem.NotificationCard -> {
                        if (item.showAppDrawerOverride ?: launcherState.settings.showAppDrawerInSmartHub) {
                            add("hub_drawer_${item.id}")
                        }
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
        val currentPageNotifCardIds = currentPage
            ?.items
            ?.filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            ?.mapTo(HashSet()) { it.id }
            .orEmpty()
        val hasExpandedAutoCollapseOnPage = launcherState.settings.collapseAutoCollapseContainersOnBack &&
            currentPageNotifCardIds.isNotEmpty() &&
            NotificationUiRuntimeStore.hasExpandedAutoCollapseSections(currentPageNotifCardIds)
        val scrolledNotifCardAction = currentPage
            ?.items
            ?.filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            ?.firstNotNullOfOrNull { card ->
                val controller = ui.layout.notifCardScrollControllers[card.id]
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
                NotificationUiRuntimeStore.collapseAllAutoCollapseSections(currentPageNotifCardIds)
            }
            scrolledNotifCardAction != null -> scrolledNotifCardAction()
            scrolledVerticalPageAction != null -> scrolledVerticalPageAction()
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch {
                pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
            }
        }
    }
}

@Composable
internal fun rememberQuickHubBridge(
    launcherState: LauncherState,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    notifiedAppKeys: List<String>,
    notifCardAzPadRows: List<List<DrawerAzPadCell>>,
    onLaunchApp: (AppInfo) -> Unit,
    onExecutePinnedShortcut: (PinnedShortcut) -> Unit,
    onRequestBackupLayout: () -> Unit,
    callbacks: LauncherActivityCallbacks
): NotificationCardQuickHubBridge = remember(
    launcherState,
    ui.allApps,
    appsByKey,
    appIconByPackage,
    ui.shortcutIcons,
    ui.cachedContactPhotos,
    notifiedAppKeys,
    notifCardAzPadRows,
    ui.editingSmartHubWidgetId
) {
    val foldersCount = launcherState.countCreatedFolders()
    val addedCount = launcherState.countAddedShortcutsAndContacts()
    val hiddenCount = launcherState.hiddenDrawerItemKeys.size
    NotificationCardQuickHubBridge(
        launcherState = launcherState,
        allApps = ui.allApps,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        shortcutIcons = ui.shortcutIcons,
        cachedContactPhotos = ui.cachedContactPhotos,
        notifiedAppKeys = notifiedAppKeys,
        searchPosition = launcherState.settings.notificationCardSearchPosition,
        containers = launcherState.notificationCardContainers,
        smartHubWidgets = launcherState.smartHubWidgets,
        editingSmartHubWidgetId = ui.editingSmartHubWidgetId,
        azPadRows = notifCardAzPadRows,
        foldersCount = foldersCount,
        addedItemsCount = addedCount,
        hiddenItemsCount = hiddenCount,
        hasReorderablePinnedItems = launcherState.orderedPinnedDrawerItemTokens().size >= 2,
        onLaunchApp = onLaunchApp,
        onLongPressApp = { app, anchor ->
            val recentId = stateHolder.state.recentSearchItems.firstOrNull {
                it is RecentSearchItem.App && it.appKey == app.key
            }?.id
            ui.activeContextMenu = ContextMenuTarget.App(
                AppMenuTarget(
                    app = app,
                    homeItemId = null,
                    isInDrawer = true,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            )
        },
        onLaunchShortcut = onExecutePinnedShortcut,
        onLongPressShortcut = { sc, anchor ->
            val live = stateHolder.state
            val inDrawer = live.isShortcutInDrawer(sc.id)
            val recentId = live.recentSearchItems.firstOrNull {
                it is RecentSearchItem.Shortcut && it.shortcutId == sc.id
            }?.id
            ui.activeContextMenu = ContextMenuTarget.Shortcut(
                PinnedShortcutMenuTarget(
                    shortcutId = sc.id,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            )
        },
        onOpenContact = { contact ->
            stateHolder.recordContactInteraction(contact)
            callbacks.onOpenContact(contact)
        },
        onLongPressContact = { contact, anchor ->
            val live = stateHolder.state
            val inDrawer = live.isContactInDrawer(contact.lookupKey)
            val recentId = live.recentSearchItems.firstOrNull {
                it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
            }?.id
            ui.activeContextMenu = ContextMenuTarget.Contact(
                ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats || recentId != null),
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            )
        },
        onOpenFolder = { folder, anchor ->
            stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
            val folderLoc = if (stateHolder.state.isFolderInDrawer(folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
            ui.openFolderTarget = FolderContextTarget(
                folderId = folder.id,
                location = folderLoc,
                anchorRect = anchor,
                touchPosition = ui.layout.lastTouchRootPos
            )
        },
        onLongPressFolder = { folder, anchor ->
            val recentId = stateHolder.state.recentSearchItems.firstOrNull {
                it is RecentSearchItem.Folder && it.folderId == folder.id
            }?.id
            val folderLoc = if (stateHolder.state.isFolderInDrawer(folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
            ui.activeContextMenu = ContextMenuTarget.Folder(
                FolderContextTarget(
                    folderId = folder.id,
                    location = folderLoc,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            )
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
            ui.resizingWidgetId = null
            ui.drawerAzFilterLetter = null
            ui.drawerFilterMode = mode
            ui.drawerAutoFocusSearch = false
            ui.isDrawerOpen = true
        },
        onCreateDrawerFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER)) },
        onReorderPinnedItems = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
        onAddDrawerShortcut = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
        onAddDrawerContact = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
        onCreateContact = { callbacks.onRequestCreateContact(null) },
        onOpenSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
        onBackupLayout = onRequestBackupLayout,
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
                is QuickHubTileItem.AppTile -> {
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
                is QuickHubTileItem.ShortcutTile -> {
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
                is QuickHubTileItem.ContactTile -> {
                    val live = stateHolder.state
                    val inDrawer = live.isContactInDrawer(tile.contact.lookupKey)
                    ui.activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = tile.contact,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(tile.contact.lookupKey) in live.appUsageStats),
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    )
                }
                is QuickHubTileItem.FolderTile -> {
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
        }
    )
}
