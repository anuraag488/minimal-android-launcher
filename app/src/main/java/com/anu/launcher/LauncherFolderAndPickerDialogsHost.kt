package com.anu.launcher

import androidx.compose.foundation.layout.size
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.remember
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.ui.components.ContactPickerDialog
import com.anu.launcher.ui.components.DrawerItemPickerDialog
import com.anu.launcher.ui.components.FolderIconPickerDialog
import com.anu.launcher.ui.components.FolderSettingsDialog
import com.anu.launcher.ui.components.PickExistingFolderDialog
import com.anu.launcher.ui.components.LauncherBuiltinShortcutOption
import com.anu.launcher.ui.components.LauncherBuiltinWidgetOption
import com.anu.launcher.ui.components.LauncherBottomSheetDialog
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.components.PickFolderForWidgetDialog
import com.anu.launcher.ui.components.RenameFolderDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.anu.launcher.ui.components.ShortcutPickerDialog
import com.anu.launcher.ui.components.WidgetPickerDialog
import com.anu.launcher.data.addAppDrawerWidgetToHome
import com.anu.launcher.data.addContactToDrawerReturningKey
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addExistingFolderToFolder
import com.anu.launcher.data.addItemsToHomePage
import com.anu.launcher.data.addNotificationCardToHome
import com.anu.launcher.data.addNotificationsWidgetToHome
import com.anu.launcher.data.addWeatherCalendarWidgetToHome
import com.anu.launcher.data.createDrawerFolder
import com.anu.launcher.data.createHomeFolder
import com.anu.launcher.data.createNestedFolder
import com.anu.launcher.data.forgetUninstalledAppInFolder
import com.anu.launcher.data.moveHomeWidgetToFolder
import com.anu.launcher.data.renameFolder
import com.anu.launcher.data.updateFolderContents
import com.anu.launcher.data.updateFolderIcon
import com.anu.launcher.data.updateFolderSettings
import com.anu.launcher.ui.components.launcherActionIconRes
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.data.hydrateShortcutIconAsync

@Composable
internal fun LauncherFolderManagementDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.HomeAddItemPicker ||
                    it is LauncherDialog.MoveWidgetToFolder ||
                    it is LauncherDialog.CreateFolder ||
                    it is LauncherDialog.ManageFolderApps ||
                    it is LauncherDialog.CreateSubfolder ||
                    it is LauncherDialog.MoveFolderToParent ||
                    it is LauncherDialog.FolderSettings ||
                    it is LauncherDialog.FolderIconPicker ||
                    it is LauncherDialog.RenameFolder
            }
        }
    }
    if (!hasOwnDialog) return
    val homeAddPickerOpen = ui.hasDialog<LauncherDialog.HomeAddItemPicker>()
    val moveWidgetDialog = ui.findDialog<LauncherDialog.MoveWidgetToFolder>()
    val createFolderDialog = ui.findDialog<LauncherDialog.CreateFolder>()
    val manageAppsDialog = ui.findDialog<LauncherDialog.ManageFolderApps>()
    val createSubfolderDialog = ui.findDialog<LauncherDialog.CreateSubfolder>()
    val moveFolderDialog = ui.findDialog<LauncherDialog.MoveFolderToParent>()
    val folderSettingsDialog = ui.findDialog<LauncherDialog.FolderSettings>()
    val folderIconDialog = ui.findDialog<LauncherDialog.FolderIconPicker>()
    val renameFolderDialog = ui.findDialog<LauncherDialog.RenameFolder>()
    val launcherState = stateHolder.state
    val notifiedAppKeys = LocalNotifiedAppKeys.current

    if (homeAddPickerOpen) {
        val currentPageItems = launcherState.pages.getOrNull(currentPageIndex)?.items.orEmpty()
        val pageAppKeys = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.AppShortcut>().mapTo(HashSet()) { it.appKey }
        }
        val pageShortcutIds = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.PinnedShortcutRef>().mapTo(HashSet()) { it.shortcutId }
        }
        val pageContactKeys = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.ContactRef>().mapTo(HashSet()) { it.lookupKey }
        }
        val homeFolderIds = remember(launcherState.pages) {
            launcherState.pages
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<HomeItem.FolderRef>()
                .mapTo(HashSet()) { it.folderId }
        }
        DrawerItemPickerDialog(
            title = "Add to Page ${currentPageIndex + 1}",
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifiedAppKeys = notifiedAppKeys,
            initialName = null,
            editingFolderId = null,
            allowSmartFolders = true,
            alreadyPlacedAppKeys = pageAppKeys,
            alreadyPlacedShortcutIds = pageShortcutIds,
            alreadyPlacedContactKeys = pageContactKeys,
            alreadyPlacedFolderIds = homeFolderIds,
            alreadyPlacedBadgeText = "On page",
            requireNonEmptySelection = true,
            confirmLabel = "Add",
            autoSelectTokenEvent = ui.pickerAutoSelectToken,
            onCreateShortcutClick = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
            onCreateContactClick = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
            onDismiss = { ui.closeDialog<LauncherDialog.HomeAddItemPicker>() },
            onConfirm = { _, selection ->
                ui.closeDialog<LauncherDialog.HomeAddItemPicker>()
                val added = stateHolder.addItemsToHomePage(
                    pageIndex = currentPageIndex,
                    appKeys = selection.appKeys,
                    shortcutIds = selection.shortcutIds,
                    contactLookupKeys = selection.contactLookupKeys,
                    folderIds = selection.folderIds
                )
                if (added > 0) {
                    callbacks.onShowToast("Added $added item${if (added == 1) "" else "s"} to Page ${currentPageIndex + 1}")
                }
            }
        )
    }

    moveWidgetDialog?.widgetItemId?.let { widgetItemId ->
        PickFolderForWidgetDialog(
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.closeDialog<LauncherDialog.MoveWidgetToFolder>() },
            onSelectFolder = { folder ->
                if (ui.resizingWidgetId == widgetItemId) ui.resizingWidgetId = null
                if (stateHolder.moveHomeWidgetToFolder(widgetItemId, folder.id)) {
                    callbacks.onShowToast("Moved widget into ${folder.name}")
                }
            }
        )
    }

    createFolderDialog?.location?.let { location ->
        DrawerItemPickerDialog(
            title = if (location == FolderLocation.DRAWER) "New Folder" else "New Home Folder",
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            initialName = "",
            confirmLabel = "Create",
            autoSelectTokenEvent = ui.pickerAutoSelectToken,
            onCreateShortcutClick = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
            onCreateContactClick = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
            onDismiss = { ui.closeDialog<LauncherDialog.CreateFolder>() },
            onConfirm = { name, selection ->
                if (location == FolderLocation.DRAWER) {
                    stateHolder.createDrawerFolder(
                        name = name,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                } else {
                    stateHolder.createHomeFolder(
                        name = name,
                        appKeys = selection.appKeys,
                        pageIndex = currentPageIndex,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                }
                ui.closeDialog<LauncherDialog.CreateFolder>()
            }
        )
    }

    manageAppsDialog?.folderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            LaunchedEffect(folderId) { ui.closeDialog<LauncherDialog.ManageFolderApps>() }
        } else {
            DrawerItemPickerDialog(
                title = "Items in ${folder.name}",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                initialName = null,
                editingFolderId = folder.id,
                initialSelectedAppKeys = folder.appKeys.toSet(),
                initialSelectedShortcutIds = folder.shortcutIds.toSet(),
                initialSelectedContactKeys = folder.contactLookupKeys.toSet(),
                initialSelectedFolderIds = folder.childFolderIds.toSet(),
                confirmLabel = "Save",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
                onCreateContactClick = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
                onDismiss = { ui.closeDialog<LauncherDialog.ManageFolderApps>() },
                onConfirm = { _, selection ->
                    stateHolder.updateFolderContents(
                        folderId = folderId,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.closeDialog<LauncherDialog.ManageFolderApps>()
                }
            )
        }
    }

    createSubfolderDialog?.parentFolderId?.let { parentId ->
        val parent = launcherState.folders[parentId]
        if (parent == null) {
            LaunchedEffect(parentId) { ui.closeDialog<LauncherDialog.CreateSubfolder>() }
        } else {
            DrawerItemPickerDialog(
                title = "New Subfolder in ${parent.name}",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                initialName = "",
                editingFolderId = parentId,
                confirmLabel = "Create",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
                onCreateContactClick = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
                onDismiss = { ui.closeDialog<LauncherDialog.CreateSubfolder>() },
                onConfirm = { name, selection ->
                    val created = stateHolder.createNestedFolder(
                        parentFolderId = parentId,
                        name = name,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.closeDialog<LauncherDialog.CreateSubfolder>()
                    if (created != null) {
                        callbacks.onShowToast("Created '${created.name}' inside ${parent.name}")
                    }
                }
            )
        }
    }

    moveFolderDialog?.childFolderId?.let { childId ->
        val child = launcherState.folders[childId]
        if (child == null) {
            LaunchedEffect(childId) { ui.closeDialog<LauncherDialog.MoveFolderToParent>() }
        } else {
            val prevParent = launcherState.parentFolderIdOf(childId)
            val eligibleParents = launcherState.folders.values
                .filter { candidate ->
                    candidate.id != childId &&
                        candidate.id != prevParent &&
                        !SmartFolders.isSmartFolder(candidate.id) &&
                        !launcherState.isDescendantFolder(childId, candidate.id)
                }
                .sortedBy { it.name.lowercase() }
            PickExistingFolderDialog(
                title = "Nest '${child.name}' Inside…",
                subtitle = "Choose a parent folder",
                folders = eligibleParents,
                emptyMessage = "No other eligible parent folders found.",
                onDismiss = { ui.closeDialog<LauncherDialog.MoveFolderToParent>() },
                onSelectFolder = { targetParent ->
                    val homeItemId = launcherState.pages
                        .asSequence()
                        .flatMap { it.items.asSequence() }
                        .firstOrNull { it is HomeItem.FolderRef && it.folderId == childId }
                        ?.id
                    if (stateHolder.addExistingFolderToFolder(
                            parentFolderId = targetParent.id,
                            childFolderId = childId,
                            sourceParentFolderId = prevParent,
                            removeFromDrawer = true,
                            draggedHomeItemId = homeItemId
                        )
                    ) {
                        if (ui.openFolderTarget?.folderId == childId) {
                            ui.openFolderTarget = null
                        }
                        callbacks.onShowToast("Moved '${child.name}' into ${targetParent.name}")
                    }
                }
            )
        }
    }

    folderSettingsDialog?.folderId?.let { folderId ->
        val installedKeys = remember(ui.allApps) { ui.allApps.mapTo(HashSet()) { it.key } }
        val folder = launcherState.resolveFolder(folderId, installedKeys)
        if (folder == null) {
            LaunchedEffect(folderId) { ui.closeDialog<LauncherDialog.FolderSettings>() }
        } else {
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val uninstalledPairs = remember(folder.appKeys, installedKeys, launcherState.rememberedAppLabels) {
                if (isSmart) emptyList()
                else folder.appKeys
                    .filter { it !in installedKeys }
                    .map { key -> key to (launcherState.rememberedAppLabels[key] ?: key.substringBefore('/')) }
            }
            FolderSettingsDialog(
                folder = folder,
                isSmart = isSmart,
                defaultFolderColumns = launcherState.settings.folderColumns,
                defaultFolderRows = launcherState.settings.folderRows,
                defaultFolderSortMode = launcherState.settings.folderSortMode,
                defaultShowFolderSections = launcherState.settings.showFolderSections,
                uninstalledRememberedApps = uninstalledPairs,
                onDismiss = { ui.closeDialog<LauncherDialog.FolderSettings>() },
                onUpdateFolderSettings = { cols, rows, sort, sections ->
                    stateHolder.updateFolderSettings(folder.id, cols, rows, sort, sections)
                },
                onStartReorder = if (!isSmart) {
                    {
                        ui.pendingReorderFolderId = folder.id
                        if (ui.openFolderTarget?.folderId != folder.id) {
                            ui.openFolderTarget = FolderContextTarget(
                                folderId = folder.id,
                                location = if (launcherState.isFolderOnHome(folder.id)) FolderLocation.HOME else FolderLocation.DRAWER
                            )
                        }
                    }
                } else {
                    null
                },
                onForgetUninstalledApp = { appKey ->
                    stateHolder.forgetUninstalledAppInFolder(folder.id, appKey)
                },
                onOpenGlobalSettings = {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.Settings())
                }
            )
        }
    }

    folderIconDialog?.folderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            LaunchedEffect(folderId) { ui.closeDialog<LauncherDialog.FolderIconPicker>() }
        } else {
            FolderIconPickerDialog(
                folder = folder,
                isLinked = launcherState.isFolderLinked(folder.id),
                iconShape = launcherState.settings.iconShape,
                appsByKey = appsByKey,
                pinnedShortcuts = launcherState.pinnedShortcuts,
                shortcutIcons = ui.shortcutIcons,
                cachedContacts = launcherState.cachedContacts,
                cachedContactPhotos = ui.cachedContactPhotos,
                onDismiss = { ui.closeDialog<LauncherDialog.FolderIconPicker>() },
                onSave = { iconCategory, iconColorArgb ->
                    stateHolder.updateFolderIcon(folder.id, iconCategory, iconColorArgb)
                    ui.closeDialog<LauncherDialog.FolderIconPicker>()
                    callbacks.onShowToast(
                        if (iconCategory != null) "Updated icon for '${folder.name}'"
                        else "Reset '${folder.name}' to 2×2 grid"
                    )
                }
            )
        }
    }

    renameFolderDialog?.folderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            LaunchedEffect(folderId) { ui.closeDialog<LauncherDialog.RenameFolder>() }
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { ui.closeDialog<LauncherDialog.RenameFolder>() },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    ui.closeDialog<LauncherDialog.RenameFolder>()
                }
            )
        }
    }
}

@Composable
internal fun LauncherItemPickerDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasContactsPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.WidgetPicker ||
                    it is LauncherDialog.ShortcutPicker ||
                    it is LauncherDialog.LauncherActionPicker ||
                    it is LauncherDialog.ContactPicker
            }
        }
    }
    if (!hasOwnDialog) return
    val widgetPickerDialog = ui.findDialog<LauncherDialog.WidgetPicker>()
    val shortcutPickerDialog = ui.findDialog<LauncherDialog.ShortcutPicker>()
    val actionPickerDialog = ui.findDialog<LauncherDialog.LauncherActionPicker>()
    val contactPickerDialog = ui.findDialog<LauncherDialog.ContactPicker>()
    val context = LocalContext.current
    val launcherState = stateHolder.state

    widgetPickerDialog?.destination?.let { dest ->
        val pickerTitle = when (dest) {
            is WidgetDestination.HomePageTarget -> "Add Widget to Page ${dest.pageIndex + 1}"
            is WidgetDestination.FolderTarget -> "Add Widget to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"

            is WidgetDestination.SmartHubContainerTarget -> "Add Widget to ${launcherState.smartHubWidgets.firstOrNull { it.id == dest.containerId }?.title ?: "Widget Container"}"
            is WidgetDestination.SmartHubDirectWidgetTarget -> "Add Widget to Smart Hub"
            is WidgetDestination.RebindHomeWidget -> "Restore Widget"
            is WidgetDestination.RebindFolderWidget -> "Restore Folder Widget"
            is WidgetDestination.RebindSmartHubWidget -> "Restore Smart Hub Widget"
            is WidgetDestination.PopupWidgetShortcutTarget -> "Choose Popup Widget"
            is WidgetDestination.RebindPopupWidgetShortcut -> "Restore Popup Widget"
        }
        val builtInWidgets = if (dest is WidgetDestination.HomePageTarget) {
            listOf(
                LauncherBuiltinWidgetOption(
                    id = "launcher_notification_card",
                    label = "Smart Hub",
                    subtitle = "4×2 cells • Multi-section hub for built-in widgets, containers & canvases",
                    iconRes = R.drawable.ic_widgets,
                    searchKeywords = "smart hub dashboard notification notifications weather calendar drawer card containers widgets",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.WidgetPicker>()
                        val hadHub = launcherState.pages.any { p -> p.items.any { it is HomeItem.NotificationCard } }
                        stateHolder.addNotificationCardToHome(dest.pageIndex)
                        callbacks.onShowToast(if (hadHub) "Empty Smart Hub added" else "Smart Hub added")
                    }
                ),
                LauncherBuiltinWidgetOption(
                    id = "launcher_weather_calendar_widget",
                    label = "Weather & Calendar",
                    subtitle = "4×1.5 cells • Standalone live weather & upcoming events",
                    iconRes = R.drawable.ic_weather,
                    searchKeywords = "weather forecast temperature calendar events schedule agenda date",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.WidgetPicker>()
                        stateHolder.addWeatherCalendarWidgetToHome(dest.pageIndex)
                        callbacks.onShowToast("Weather & Calendar widget added")
                    }
                ),
                LauncherBuiltinWidgetOption(
                    id = "launcher_notifications_widget",
                    label = "Notifications",
                    subtitle = "4×2 cells • Standalone notifications, media & quick replies",
                    iconRes = R.drawable.ic_notifications,
                    searchKeywords = "notifications alerts messages media reply snooze",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.WidgetPicker>()
                        stateHolder.addNotificationsWidgetToHome(dest.pageIndex)
                        callbacks.onShowToast("Notifications widget added")
                    }
                ),
                LauncherBuiltinWidgetOption(
                    id = "launcher_app_drawer_widget",
                    label = "App Drawer",
                    subtitle = "4×3 cells • Searchable apps, folders & A–Z rail",
                    iconRes = R.drawable.ic_apps,
                    searchKeywords = "app drawer search folders apps grid",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.WidgetPicker>()
                        stateHolder.addAppDrawerWidgetToHome(dest.pageIndex)
                        callbacks.onShowToast("App Drawer widget added")
                    }
                )
            )
        } else {
            emptyList()
        }
        WidgetPickerDialog(
            title = pickerTitle,
            builtInWidgets = builtInWidgets,
            widgets = ui.availableWidgets,
            appIconsByPackage = appIconByPackage,
            isLoading = ui.isLoadingWidgets,
            onDismiss = { ui.closeDialog<LauncherDialog.WidgetPicker>() },
            onSelectWidget = { item ->
                ui.closeDialog<LauncherDialog.WidgetPicker>()
                callbacks.onRequestAddWidget(item, dest)
            }
        )
    }

    shortcutPickerDialog?.destination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Shortcut to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Shortcut to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Shortcut to App Drawer"
            is PinDestination.GestureTarget -> "Shortcut for ${dest.slot.label}"
        }
        val builtInShortcuts = buildList {
            add(
                LauncherBuiltinShortcutOption(
                    id = "launcher_popup_widget",
                    label = "Popup Widget",
                    subtitle = "Launch any 3rd-party widget inside a floating popup",
                    iconRes = R.drawable.ic_widgets,
                    searchKeywords = "popup widget floating 3rd party third party appwidget",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.ShortcutPicker>()
                        ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.PopupWidgetShortcutTarget(dest)))
                    }
                )
            )
            if (dest !is PinDestination.GestureTarget) {
                add(
                    LauncherBuiltinShortcutOption(
                        id = "launcher_action_picker",
                        label = "Launcher Action",
                        subtitle = "Lock Screen, App Drawer, Settings, Search, Notifications, Recents & more",
                        iconRes = R.drawable.ic_star,
                        searchKeywords = "launcher action lock screen app drawer settings pull notification status bar quick settings recents search notifications",
                        onSelect = {
                            ui.closeDialog<LauncherDialog.ShortcutPicker>()
                            ui.openDialog(LauncherDialog.LauncherActionPicker(dest))
                        }
                    )
                )
            }
            add(
                LauncherBuiltinShortcutOption(
                    id = "launcher_notification_history",
                    label = "Notification History",
                    subtitle = "Search and review past notifications",
                    iconRes = R.drawable.ic_history,
                    searchKeywords = "notification history log past dismissed alerts",
                    onSelect = {
                        ui.closeDialog<LauncherDialog.ShortcutPicker>()
                        placeShortcutAtDestination(
                            shortcut = LauncherBuiltinShortcuts.notificationHistoryShortcut(),
                            dest = dest,
                            ui = ui,
                            stateHolder = stateHolder,
                            onShowToast = callbacks.onShowToast
                        )
                    }
                )
            )
        }
        ShortcutPickerDialog(
            title = pickerTitle,
            builtInShortcuts = builtInShortcuts,
            appShortcuts = ui.availableAppShortcuts,
            createActivities = ui.availableCreateShortcuts,
            appIconsByPackage = appIconByPackage,
            hasShortcutPermission = ui.shortcutPickerHasHostPerm,
            isLoading = ui.isLoadingShortcuts,
            onDismiss = { ui.closeDialog<LauncherDialog.ShortcutPicker>() },
            onSelectAppShortcut = { item ->
                ui.closeDialog<LauncherDialog.ShortcutPicker>()
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                placeShortcutAtDestination(
                    shortcut = pinned,
                    dest = dest,
                    ui = ui,
                    stateHolder = stateHolder,
                    onShowToast = callbacks.onShowToast
                )
                stateHolder.hydrateShortcutIconAsync(context, item.shortcutInfo)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                ui.closeDialog<LauncherDialog.ShortcutPicker>()
                callbacks.onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    actionPickerDialog?.destination?.let { dest ->
        val palette = LocalLauncherPalette.current
        val actionIconShape = remember(launcherState.settings.iconShape) {
            iconComposeShape(launcherState.settings.iconShape)
        }
        LauncherBottomSheetDialog(
            onDismiss = { ui.closeDialog<LauncherDialog.LauncherActionPicker>() },
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                androidx.compose.material3.Text(
                    text = "Launcher Action",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMediumEmphasized,
                    color = palette.textPrimary
                )
                androidx.compose.material3.Text(
                    text = "Choose a launcher action shortcut to pin",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.HorizontalDivider(color = palette.divider)
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                LauncherActionType.entries.forEach { action ->
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                            .clickable {
                                ui.closeDialog<LauncherDialog.LauncherActionPicker>()
                                placeShortcutAtDestination(
                                    shortcut = LauncherBuiltinShortcuts.actionShortcut(action),
                                    dest = dest,
                                    ui = ui,
                                    stateHolder = stateHolder,
                                    onShowToast = callbacks.onShowToast
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(actionIconShape)
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(launcherActionIconRes(action)),
                                contentDescription = action.label,
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))
                        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                            androidx.compose.material3.Text(
                                text = action.label,
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = palette.textPrimary
                            )
                            androidx.compose.material3.Text(
                                text = action.subtitle,
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    contactPickerDialog?.destination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Contact to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Contact to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Contact to App Drawer"
            is PinDestination.GestureTarget -> "Contact"
        }
        ContactPickerDialog(
            title = pickerTitle,
            contacts = ui.availableContacts,
            hasContactsPermission = hasContactsPermission,
            isLoading = ui.isLoadingContacts,
            iconShape = launcherState.settings.iconShape,
            onDismiss = { ui.closeDialog<LauncherDialog.ContactPicker>() },
            onRequestPermission = callbacks.onRequestContactsPermission,
            onCreateNewContact = {
                ui.closeDialog<LauncherDialog.ContactPicker>()
                callbacks.onRequestCreateContact(dest)
            },
            onSelectContact = { contact ->
                ui.closeDialog<LauncherDialog.ContactPicker>()
                val cached = contact.toCachedContact()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        val added = stateHolder.addContactToHome(cached, dest.pageIndex)
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to Page ${dest.pageIndex + 1}"
                            else "'${cached.displayName}' is already on this page"
                        )
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addContactToFolder(cached, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Contact '${cached.displayName}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (lk, added) = stateHolder.addContactToDrawerReturningKey(cached)
                        if (lk.isNotBlank()) ui.emitPickerAutoSelect("contact:$lk")
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to App Drawer"
                            else "'${cached.displayName}' is already in App Drawer"
                        )
                    }
                    is PinDestination.GestureTarget -> Unit
                }
            }
        )
    }
}
