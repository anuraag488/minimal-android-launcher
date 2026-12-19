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
    val hasAnyOpen = ui.isHomeAddItemPickerOpen ||
        ui.movingWidgetToFolderId != null ||
        ui.creatingFolderLocation != null ||
        ui.manageAppsFolderId != null ||
        ui.creatingSubfolderParentId != null ||
        ui.movingFolderToParentId != null ||
        ui.folderSettingsFolderId != null ||
        ui.folderIconPickerFolderId != null ||
        ui.renameFolderId != null
    if (!hasAnyOpen) return
    val launcherState = stateHolder.state
    val notifiedAppKeys = LocalNotifiedAppKeys.current

    if (ui.isHomeAddItemPickerOpen) {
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
            onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onDismiss = { ui.isHomeAddItemPickerOpen = false },
            onConfirm = { _, selection ->
                ui.isHomeAddItemPickerOpen = false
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

    ui.movingWidgetToFolderId?.let { widgetItemId ->
        PickFolderForWidgetDialog(
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.movingWidgetToFolderId = null },
            onSelectFolder = { folder ->
                if (ui.resizingWidgetId == widgetItemId) ui.resizingWidgetId = null
                if (stateHolder.moveHomeWidgetToFolder(widgetItemId, folder.id)) {
                    callbacks.onShowToast("Moved widget into ${folder.name}")
                }
            }
        )
    }

    ui.creatingFolderLocation?.let { location ->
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
            onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onDismiss = { ui.creatingFolderLocation = null },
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
                ui.creatingFolderLocation = null
            }
        )
    }

    ui.manageAppsFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.manageAppsFolderId = null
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
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.manageAppsFolderId = null },
                onConfirm = { _, selection ->
                    stateHolder.updateFolderContents(
                        folderId = folderId,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.manageAppsFolderId = null
                }
            )
        }
    }

    ui.creatingSubfolderParentId?.let { parentId ->
        val parent = launcherState.folders[parentId]
        if (parent == null) {
            ui.creatingSubfolderParentId = null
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
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.creatingSubfolderParentId = null },
                onConfirm = { name, selection ->
                    val created = stateHolder.createNestedFolder(
                        parentFolderId = parentId,
                        name = name,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.creatingSubfolderParentId = null
                    if (created != null) {
                        callbacks.onShowToast("Created '${created.name}' inside ${parent.name}")
                    }
                }
            )
        }
    }

    ui.movingFolderToParentId?.let { childId ->
        val child = launcherState.folders[childId]
        if (child == null) {
            ui.movingFolderToParentId = null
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
                onDismiss = { ui.movingFolderToParentId = null },
                onSelectFolder = { targetParent ->
                    val homeItemId = launcherState.pages
                        .asSequence()
                        .flatMap { it.items.asSequence() }
                        .firstOrNull { it is com.anu.launcher.model.HomeItem.FolderRef && it.folderId == childId }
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

    ui.folderSettingsFolderId?.let { folderId ->
        val installedKeys = remember(ui.allApps) { ui.allApps.mapTo(HashSet()) { it.key } }
        val folder = launcherState.resolveFolder(folderId, installedKeys)
        if (folder == null) {
            ui.folderSettingsFolderId = null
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
                onDismiss = { ui.folderSettingsFolderId = null },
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
                    ui.isSettingsOpen = true
                }
            )
        }
    }

    ui.folderIconPickerFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.folderIconPickerFolderId = null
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
                onDismiss = { ui.folderIconPickerFolderId = null },
                onSave = { iconCategory, iconColorArgb ->
                    stateHolder.updateFolderIcon(folder.id, iconCategory, iconColorArgb)
                    ui.folderIconPickerFolderId = null
                    callbacks.onShowToast(
                        if (iconCategory != null) "Updated icon for '${folder.name}'"
                        else "Reset '${folder.name}' to 2×2 grid"
                    )
                }
            )
        }
    }

    ui.renameFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.renameFolderId = null
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { ui.renameFolderId = null },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    ui.renameFolderId = null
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
    val hasAnyOpen = ui.widgetPickerDestination != null ||
        ui.shortcutPickerDestination != null ||
        ui.launcherActionPickerDestination != null ||
        ui.contactPickerDestination != null
    if (!hasAnyOpen) return
    val context = LocalContext.current
    val launcherState = stateHolder.state

    ui.widgetPickerDestination?.let { dest ->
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
                        ui.widgetPickerDestination = null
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
                        ui.widgetPickerDestination = null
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
                        ui.widgetPickerDestination = null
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
                        ui.widgetPickerDestination = null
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
            onDismiss = { ui.widgetPickerDestination = null },
            onSelectWidget = { item ->
                ui.widgetPickerDestination = null
                callbacks.onRequestAddWidget(item, dest)
            }
        )
    }

    ui.shortcutPickerDestination?.let { dest ->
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
                        ui.shortcutPickerDestination = null
                        ui.widgetPickerDestination = WidgetDestination.PopupWidgetShortcutTarget(dest)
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
                            ui.shortcutPickerDestination = null
                            ui.launcherActionPickerDestination = dest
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
                        ui.shortcutPickerDestination = null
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
            onDismiss = { ui.shortcutPickerDestination = null },
            onSelectAppShortcut = { item ->
                ui.shortcutPickerDestination = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                placeShortcutAtDestination(
                    shortcut = pinned,
                    dest = dest,
                    ui = ui,
                    stateHolder = stateHolder,
                    onShowToast = callbacks.onShowToast
                )
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                ui.shortcutPickerDestination = null
                callbacks.onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    ui.launcherActionPickerDestination?.let { dest ->
        val palette = LocalLauncherPalette.current
        val actionIconShape = remember(launcherState.settings.iconShape) {
            iconComposeShape(launcherState.settings.iconShape)
        }
        LauncherBottomSheetDialog(
            onDismiss = { ui.launcherActionPickerDestination = null },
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
                                ui.launcherActionPickerDestination = null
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
                                painter = painterResource(com.anu.launcher.ui.components.launcherActionIconRes(action)),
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

    ui.contactPickerDestination?.let { dest ->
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
            onDismiss = { ui.contactPickerDestination = null },
            onRequestPermission = callbacks.onRequestContactsPermission,
            onCreateNewContact = {
                ui.contactPickerDestination = null
                callbacks.onRequestCreateContact(dest)
            },
            onSelectContact = { contact ->
                ui.contactPickerDestination = null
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
