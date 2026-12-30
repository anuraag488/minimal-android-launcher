package com.anu.launcher
import com.anu.launcher.core.ui.BackupExportConfirmDialog

import android.content.pm.LauncherApps
import android.util.DisplayMetrics
import androidx.compose.foundation.layout.size
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.toShapedIconBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.core.ui.ConfirmDeleteItemDialog
import com.anu.launcher.core.ui.UnavailableShortcutDialog
import com.anu.launcher.core.ui.ConfirmExternalPinDialog
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.core.ui.HomeBackgroundMenuDialog
import com.anu.launcher.feature.home.HomeItemPositionSizeSheetDialog
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.feature.weather.WeatherConfigDialog
import com.anu.launcher.feature.weather.WeatherForecastSheetDialog
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.addPinnedShortcutToDrawerReturningId
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.createDrawerFolder
import com.anu.launcher.data.createHomeFolder
import com.anu.launcher.data.deleteContactEverywhere
import com.anu.launcher.data.deleteFolderEverywhere
import com.anu.launcher.data.deleteShortcutEverywhere
import com.anu.launcher.data.removeHomePage
import com.anu.launcher.data.setPageRemovePadding
import com.anu.launcher.data.setPageVerticalScrollEnabled
import com.anu.launcher.data.setPinnedDrawerItemOrder
import com.anu.launcher.data.setPrimaryHomePage
import com.anu.launcher.data.setWeatherConfig
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.model.PinnedShortcut
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.model.ContactActionDetails
import com.anu.launcher.core.ui.ContactActionsDialog
import com.anu.launcher.model.ContactPhoneEntry
import com.anu.launcher.data.setContactDefaultAction
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.feature.settings.ManageLockedAppsDialog
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.togglePinContactInDrawer

@Composable
internal fun LauncherDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean = false,
    allActiveNotifications: List<ActiveNotificationItem>,
    visibleNotifications: List<ActiveNotificationItem>,
    callbacks: LauncherActivityCallbacks
) {
    val createFolderForPicker: (String, FolderLocation) -> LauncherFolder = { name, location ->
        if (location == FolderLocation.DRAWER) {
            stateHolder.createDrawerFolder(name, emptyList())
        } else {
            stateHolder.createHomeFolder(name, emptyList(), currentPageIndex)
        }
    }

    LauncherPinConfirmDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        pendingSystemPinRequest = pendingSystemPinRequest,
        createFolderForPicker = createFolderForPicker,
        callbacks = callbacks
    )

    LauncherHomeAndSettingsDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        hasLocationPermission = hasLocationPermission,
        callbacks = callbacks
    )

    LauncherNotificationsAndRulesDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        hasNotificationAccess = hasNotificationAccess,
        allActiveNotifications = allActiveNotifications,
        visibleNotifications = visibleNotifications,
        callbacks = callbacks
    )

    LauncherWidgetEditorsDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        hasLockAccessibility = hasLockAccessibility,
        callbacks = callbacks
    )

    LauncherFolderManagementDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        createFolderForPicker = createFolderForPicker,
        callbacks = callbacks
    )

    LauncherItemPickerDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appIconByPackage = appIconByPackage,
        hasContactsPermission = hasContactsPermission,
        callbacks = callbacks
    )

    LauncherContactActionsDialogHost(
        ui = ui,
        stateHolder = stateHolder,
        hasCallPhonePermission = hasCallPhonePermission,
        callbacks = callbacks
    )

    LauncherManageLockedAppsDialogHost(
        ui = ui,
        stateHolder = stateHolder,
        callbacks = callbacks
    )
}

@Composable
private fun LauncherManageLockedAppsDialogHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
) {
    val isOpen by remember(ui) {
        derivedStateOf { ui.hasDialog<LauncherDialog.ManageLockedApps>() }
    }
    if (!isOpen) return
    val context = LocalContext.current
    val appLockSlice = stateHolder.appLockSlice
    val iconShape = stateHolder.iconStyleSlice.iconShape
    ManageLockedAppsDialog(
        allApps = ui.allApps,
        lockedAppKeys = appLockSlice.lockedAppKeys,
        iconShape = iconShape,
        onToggleAppLocked = { app, nextLocked ->
            if (nextLocked) {
                if (!AppLockSessionStore.isDeviceSecure(context)) {
                    callbacks.onShowToast("Set up a device screen lock in Android Settings first")
                } else {
                    stateHolder.setAppLocked(app.key, true)
                }
            } else {
                callbacks.onAuthenticateUser(
                    "Unlock ${app.label}",
                    "Verify identity to remove app lock"
                ) {
                    stateHolder.setAppLocked(app.key, false)
                }
            }
        },
        onLockAllSessionsNow = {
            AppLockSessionStore.lockAllNow()
            callbacks.onShowToast("All locked apps & hidden vault re-locked")
        },
        onDismiss = { ui.closeDialog<LauncherDialog.ManageLockedApps>() }
    )
}

@Composable
private fun LauncherContactActionsDialogHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    hasCallPhonePermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val contactDialog by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.ContactActions>() }
    }
    val contact = contactDialog?.contact ?: return
    val context = LocalContext.current
    val iconShape = stateHolder.iconStyleSlice.iconShape
    val contactDefaults = stateHolder.contactDefaultsSlice

    val preloadedSearchContact = remember(contact.lookupKey, contact.contactId, ui.contactSearchResults) {
        ui.contactSearchResults.firstOrNull {
            it.lookupKey == contact.lookupKey || (contact.contactId > 0L && it.contactId == contact.contactId)
        }
    }
    var details by remember(contact.lookupKey, contact.contactId) {
        mutableStateOf(
            preloadedSearchContact
                ?.takeIf { it.dynamicActions.isNotEmpty() }
                ?.let { pre ->
                    val seedPhones = contact.primaryPhone
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { listOf(ContactPhoneEntry(number = it, typeLabel = "Phone")) }
                        .orEmpty()
                    ContactActionDetails(
                        contact = contact,
                        phones = seedPhones,
                        dynamicActions = pre.dynamicActions
                    )
                }
        )
    }
    var isLoading by remember(contact.lookupKey, contact.contactId) {
        mutableStateOf(true)
    }
    var loadedPhoto by remember(contact.lookupKey, contact.photoUri, iconShape) {
        mutableStateOf(
            ui.cachedContactPhotos[contact.lookupKey]
                ?: ui.contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
                ?: contact.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                    ContactsRepository.getCachedPickerPhoto(context, uri, iconShape)
                }
        )
    }

    LaunchedEffect(contact.lookupKey, contact.contactId, iconShape) {
        isLoading = true
        details = ContactsRepository.loadContactActionDetails(
            context = context,
            contact = contact,
            iconShape = iconShape
        )
        isLoading = false
    }

    LaunchedEffect(contact.lookupKey, contact.contactId, contact.photoUri, contact.primaryPhone, iconShape) {
        if (loadedPhoto == null) {
            loadedPhoto = ContactsRepository.loadSingleContactPhoto(
                context = context,
                photoUri = contact.photoUri.orEmpty(),
                iconShape = iconShape,
                contactId = contact.contactId,
                lookupKey = contact.lookupKey,
                primaryPhone = contact.primaryPhone
            )
        }
    }

    fun finishAndDismiss(closeDrawer: Boolean = true) {
        ui.closeDialog<LauncherDialog.ContactActions>()
        ui.openFolderTarget = null
        if (closeDrawer) {
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
        }
        stateHolder.recordContactInteraction(contact)
    }

    val savedDefaultAction = contactDefaults.contactDefaultActions[contact.lookupKey]
    val isDirectCallActive = contactDefaults.directCallContacts && hasCallPhonePermission
    ContactActionsDialog(
        contact = contact,
        photo = loadedPhoto,
        iconShape = iconShape,
        details = details,
        isLoading = isLoading,
        defaultAction = savedDefaultAction,
        directCallEnabled = isDirectCallActive,
        onSetDefaultAction = { nextDefault ->
            stateHolder.setContactDefaultAction(contact.lookupKey, nextDefault)
            callbacks.onShowToast(
                if (nextDefault != null) "Default set: ${nextDefault.displaySummary()}"
                else "Cleared default action for ${contact.displayName}"
            )
        },
        onDial = { phone ->
            finishAndDismiss()
            callbacks.onDialContact(phone)
        },
        onMessage = { phone ->
            finishAndDismiss()
            callbacks.onMessageContact(phone)
        },
        onEmail = { address ->
            finishAndDismiss()
            callbacks.onEmailContact(address)
        },
        onLaunchDynamicAction = { action ->
            finishAndDismiss()
            callbacks.onLaunchContactDynamicAction(action)
        },
        onOpenContactCard = {
            finishAndDismiss()
            callbacks.onOpenContact(contact)
        },
        onCopiedToast = callbacks.onShowToast,
        onDismiss = { ui.closeDialog<LauncherDialog.ContactActions>() }
    )
}

@Composable
private fun LauncherPinConfirmDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.DeleteFolderConfirm ||
                    it is LauncherDialog.DeleteShortcutConfirm ||
                    it is LauncherDialog.UnavailableShortcut ||
                    it is LauncherDialog.DeleteContactConfirm ||
                    it is LauncherDialog.PinSearchShortcutConfirm
            }
        }
    }
    if (!hasOwnDialog && pendingSystemPinRequest == null) return
    val deleteFolderDialog = ui.findDialog<LauncherDialog.DeleteFolderConfirm>()
    val deleteShortcutDialog = ui.findDialog<LauncherDialog.DeleteShortcutConfirm>()
    val unavailableShortcutDialog = ui.findDialog<LauncherDialog.UnavailableShortcut>()
    val deleteContactDialog = ui.findDialog<LauncherDialog.DeleteContactConfirm>()
    val pinSearchShortcutDialog = ui.findDialog<LauncherDialog.PinSearchShortcutConfirm>()
    val context = LocalContext.current
    val launcherState = stateHolder.state

    deleteFolderDialog?.folderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            LaunchedEffect(folderId) { ui.closeDialog<LauncherDialog.DeleteFolderConfirm>() }
        } else {
            val totalItems = folder.appKeys.size +
                folder.shortcutIds.size +
                folder.contactLookupKeys.size +
                folder.childFolderIds.size +
                folder.widgets.size
            val itemLabelText = "$totalItems item${if (totalItems == 1) "" else "s"}"
            ConfirmDeleteItemDialog(
                title = "Delete folder?",
                itemLabel = folder.name,
                itemSubtitle = "Folder • $itemLabelText",
                message = "Delete '${folder.name}' from App Drawer and Home? Apps inside will stay installed on your device.",
                confirmLabel = "Delete",
                previewIcon = {
                    FolderPreviewIcon(
                        folder = folder,
                        appsByKey = appsByKey,
                        isLinked = launcherState.isFolderLinked(folder.id),
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape,
                        pinnedShortcuts = launcherState.pinnedShortcuts,
                        shortcutIcons = ui.shortcutIcons,
                        cachedContacts = launcherState.cachedContacts,
                        cachedContactPhotos = ui.cachedContactPhotos,
                        allFolders = launcherState.folders
                    )
                },
                onDismiss = { ui.closeDialog<LauncherDialog.DeleteFolderConfirm>() },
                onConfirm = {
                    stateHolder.deleteFolderEverywhere(folder.id)
                    if (ui.openFolderStack.any { it.folderId == folder.id }) {
                        ui.openFolderTarget = null
                    }
                    callbacks.onShowToast("Deleted '${folder.name}'")
                }
            )
        }
    }

    deleteShortcutDialog?.shortcutId?.let { shortcutId ->
        val sc = launcherState.pinnedShortcuts[shortcutId]
        if (sc == null) {
            LaunchedEffect(shortcutId) { ui.closeDialog<LauncherDialog.DeleteShortcutConfirm>() }
        } else {
            ConfirmDeleteItemDialog(
                title = "Delete shortcut?",
                itemLabel = sc.label,
                itemSubtitle = "Shortcut",
                message = "Remove '${sc.label}' from App Drawer, Home pages, and all folders?",
                confirmLabel = "Delete",
                previewIcon = {
                    PinnedShortcutIcon(
                        shortcut = sc,
                        icon = ui.shortcutIcons[sc.id],
                        parentAppIcon = appIconByPackage[sc.packageName],
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape
                    )
                },
                onDismiss = { ui.closeDialog<LauncherDialog.DeleteShortcutConfirm>() },
                onConfirm = {
                    val pkg = sc.packageName
                    val serial = sc.userSerialNumber
                    stateHolder.deleteShortcutEverywhere(sc.id)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg, serial)
                    callbacks.onShowToast("Deleted '${sc.label}'")
                }
            )
        }
    }

    unavailableShortcutDialog?.let { dialog ->
        val sc = launcherState.pinnedShortcuts[dialog.shortcutId]
        if (sc == null) {
            LaunchedEffect(dialog.shortcutId) { ui.closeDialog<LauncherDialog.UnavailableShortcut>() }
        } else {
            val parentApp = remember(sc.packageName, sc.userSerialNumber, appsByKey) {
                appsByKey.values.firstOrNull {
                    it.packageName == sc.packageName &&
                        (sc.userSerialNumber < 0L || it.userSerialNumber == sc.userSerialNumber)
                } ?: appsByKey.values.firstOrNull { it.packageName == sc.packageName }
            }
            UnavailableShortcutDialog(
                title = dialog.title,
                itemLabel = sc.label,
                itemSubtitle = parentApp?.label ?: sc.packageName.ifBlank { "Shortcut" },
                message = dialog.message,
                openAppLabel = if (dialog.canOpenParentApp && parentApp != null) "Open ${parentApp.label}" else null,
                previewIcon = {
                    PinnedShortcutIcon(
                        shortcut = sc,
                        icon = ui.shortcutIcons[sc.id],
                        parentAppIcon = appIconByPackage[sc.packageName],
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape
                    )
                },
                onDismiss = { ui.closeDialog<LauncherDialog.UnavailableShortcut>() },
                onOpenParentApp = if (dialog.canOpenParentApp && parentApp != null) {
                    {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        callbacks.onLaunchApp(parentApp)
                    }
                } else {
                    null
                },
                onRemove = {
                    val pkg = sc.packageName
                    val serial = sc.userSerialNumber
                    stateHolder.deleteShortcutEverywhere(sc.id)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg, serial)
                    callbacks.onShowToast("Removed '${sc.label}'")
                }
            )
        }
    }

    deleteContactDialog?.lookupKey?.let { lookupKey ->
        val contact = launcherState.cachedContacts[lookupKey]
        if (contact == null) {
            LaunchedEffect(lookupKey) { ui.closeDialog<LauncherDialog.DeleteContactConfirm>() }
        } else {
            ConfirmDeleteItemDialog(
                title = "Delete contact?",
                itemLabel = contact.displayName,
                itemSubtitle = contact.primaryPhone ?: "Contact",
                message = "Remove '${contact.displayName}' from App Drawer, Home pages, and all folders? Your device contact will not be deleted.",
                confirmLabel = "Delete",
                previewIcon = {
                    ContactAvatarIcon(
                        displayName = contact.displayName,
                        photo = ui.cachedContactPhotos[contact.lookupKey],
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape
                    )
                },
                onDismiss = { ui.closeDialog<LauncherDialog.DeleteContactConfirm>() },
                onConfirm = {
                    stateHolder.deleteContactEverywhere(contact.lookupKey)
                    callbacks.onShowToast("Deleted '${contact.displayName}'")
                }
            )
        }
    }

    // Pin an app shortcut directly from App Drawer search results
    pinSearchShortcutDialog?.item?.let { item ->
        ConfirmExternalPinDialog(
            isWidget = false,
            title = item.label,
            sourceAppName = item.appName,
            previewIcon = item.icon,
            currentPageIndex = currentPageIndex,
            folders = remember(launcherState.folders) { launcherState.folders.values.sortedBy { it.name.lowercase() } },
            defaultFolderLocation = if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.closeDialog<LauncherDialog.PinSearchShortcutConfirm>() },
            onConfirm = { dest ->
                ui.closeDialog<LauncherDialog.PinSearchShortcutConfirm>()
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
            }
        )
    }

    // External app Pin Shortcut / Pin Widget confirmation dialog (Android O+ PinItemRequest)
    pendingSystemPinRequest?.let { req ->
        val isWidget = req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET
        val pm = context.packageManager
        val previewInfo = remember(req, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons, launcherState.settings.normalizeIconSizes) {
            if (isWidget) {
                val info = req.getAppWidgetProviderInfo(context)
                val label = info?.loadLabel(pm)?.trim().orEmpty().ifEmpty { "Widget" }
                val pkg = info?.provider?.packageName.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val drawable = runCatching {
                    info?.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                        ?: info?.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
                }.getOrNull()
                Triple(label, appName, drawable?.toImageBitmap(128))
            } else {
                val info = req.shortcutInfo
                val label = (info?.shortLabel ?: info?.longLabel)?.toString()?.trim().orEmpty().ifEmpty { "Shortcut" }
                val pkg = info?.`package`.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val launcherApps = context.getSystemService(LauncherApps::class.java)
                val drawable = if (info != null && launcherApps != null) {
                    runCatching {
                        launcherApps.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)
                    }.getOrNull()
                } else {
                    null
                }
                val bmp = drawable?.toShapedIconBitmap(
                    sizePx = 128,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacy = launcherState.settings.reshapeLegacyIcons,
                    normalizeSize = launcherState.settings.normalizeIconSizes
                )
                Triple(label, appName, bmp)
            }
        }

        ConfirmExternalPinDialog(
            isWidget = isWidget,
            title = previewInfo.first,
            sourceAppName = previewInfo.second,
            previewIcon = previewInfo.third,
            currentPageIndex = currentPageIndex,
            folders = remember(launcherState.folders) { launcherState.folders.values.sortedBy { it.name.lowercase() } },
            defaultFolderLocation = FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = callbacks.onDismissSystemPinRequest,
            onConfirm = { dest -> callbacks.onAcceptSystemPinRequest(req, dest) }
        )
    }
}

@Composable
private fun LauncherHomeAndSettingsDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    hasLocationPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.HomeMenu ||
                    it is LauncherDialog.HomeItemPositionSize ||
                    it is LauncherDialog.RemovePageConfirm ||
                    it is LauncherDialog.ReorderPinnedDrawer ||
                    it is LauncherDialog.BackupExportConfirm ||
                    it is LauncherDialog.WeatherConfig ||
                    it is LauncherDialog.WeatherForecast
            }
        }
    }
    if (!hasOwnDialog) return
    val context = LocalContext.current
    val homeMenuOpen = ui.hasDialog<LauncherDialog.HomeMenu>()
    val positionSizeDialog = ui.findDialog<LauncherDialog.HomeItemPositionSize>()
    val removePageDialog = ui.findDialog<LauncherDialog.RemovePageConfirm>()
    val reorderPinnedOpen = ui.hasDialog<LauncherDialog.ReorderPinnedDrawer>()
    val backupConfirmOpen = ui.hasDialog<LauncherDialog.BackupExportConfirm>()
    val weatherConfigOpen = ui.hasDialog<LauncherDialog.WeatherConfig>()
    val weatherForecastOpen = ui.hasDialog<LauncherDialog.WeatherForecast>()
    val launcherState = stateHolder.state

    if (homeMenuOpen) {
        val activePage = launcherState.pages.getOrNull(currentPageIndex)
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            isPrimaryPage = currentPageIndex == launcherState.safePrimaryPageIndex,
            isVerticalScrollEnabled = activePage?.verticalScrollEnabled == true,
            isRemovePaddingEnabled = activePage?.removePadding == true,
            isOverlapEnabled = launcherState.settings.allowOverlappingWidgets,
            isFreeformSnapEnabled = launcherState.settings.freeformSnapEnabled,
            isHighlightWidgetBordersEnabled = ui.highlightWidgetBorders,
            isEditLocked = launcherState.settings.lockLayoutEditing,
            onDismiss = { ui.closeDialog<LauncherDialog.HomeMenu>() },
            onAddItem = { ui.openDialog(LauncherDialog.HomeAddItemPicker) },
            onAddWidget = { ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.HomePageTarget(currentPageIndex))) },
            onAddFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.HOME)) },
            onAddPageLeft = {
                if (stateHolder.addHomePageAtLeft()) {
                    scope.launch {
                        withFrameNanos { }
                        pagerState.animateScrollToPage(0)
                    }
                    callbacks.onShowToast("Added page on left")
                }
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.animateScrollToPage(newIdx) }
                callbacks.onShowToast("Added page")
            },
            onSetAsPrimaryPage = {
                stateHolder.setPrimaryHomePage(currentPageIndex)
                callbacks.onShowToast("Page ${currentPageIndex + 1} set as main Home page")
            },
            onToggleVerticalScroll = { enabled ->
                stateHolder.setPageVerticalScrollEnabled(currentPageIndex, enabled)
                callbacks.onShowToast(
                    if (enabled) "Vertical scroll enabled on Page ${currentPageIndex + 1}"
                    else "Vertical scroll disabled on Page ${currentPageIndex + 1}"
                )
            },
            onToggleRemovePadding = { enabled ->
                stateHolder.setPageRemovePadding(currentPageIndex, enabled)
                callbacks.onShowToast(
                    if (enabled) "Removed padding on Page ${currentPageIndex + 1} (0dp)"
                    else "Restored padding on Page ${currentPageIndex + 1}"
                )
            },
            onToggleAllowOverlapping = { enabled ->
                stateHolder.updateSettings { copy(allowOverlappingWidgets = enabled) }
                callbacks.onShowToast(
                    if (enabled) "Overlapping enabled"
                    else "Overlapping disabled"
                )
            },
            onToggleFreeformSnap = { enabled ->
                stateHolder.updateSettings { copy(freeformSnapEnabled = enabled) }
                callbacks.onShowToast(
                    if (enabled) "Magnetic snap guides enabled"
                    else "Magnetic snap guides off (raw freeform)"
                )
            },
            onToggleHighlightWidgetBorders = { enabled ->
                ui.highlightWidgetBorders = enabled
                callbacks.onShowToast(
                    if (enabled) "Widget borders highlighted (press Back to hide)"
                    else "Widget border highlight off"
                )
            },
            onToggleLockLayoutEditing = { locked ->
                stateHolder.updateSettings { copy(lockLayoutEditing = locked) }
                callbacks.onShowToast(
                    if (locked) "Layout editing locked"
                    else "Layout editing unlocked"
                )
            },
            onRemoveCurrentPage = {
                val targetPage = currentPageIndex
                val page = launcherState.pages.getOrNull(targetPage)
                if (page != null && launcherState.pages.size > 1) {
                    if (page.items.isNotEmpty()) {
                        ui.openDialog(LauncherDialog.RemovePageConfirm(targetPage))
                    } else if (stateHolder.removeHomePage(targetPage)) {
                        scope.launch { pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0)) }
                    }
                }
            },
            onChangeWallpaper = callbacks.onChangeWallpaper,
            onOpenThemeEditor = { LauncherSettingsActivity.launch(context, openThemeEditor = true) },
            onOpenSettings = { LauncherSettingsActivity.launch(context) }
        )
    }

    positionSizeDialog?.let { dlg ->
        val ownerPageIdx = launcherState.pages.indexOfFirst { p -> p.items.any { it.id == dlg.itemId } }
        val targetItem = launcherState.pages.getOrNull(ownerPageIdx)?.items?.firstOrNull { it.id == dlg.itemId }
        if (targetItem == null) {
            LaunchedEffect(dlg.itemId) { ui.closeDialog<LauncherDialog.HomeItemPositionSize>() }
        } else {
            val gridRect = ui.layout.pageGridBounds[ownerPageIdx] ?: ui.layout.pageGridBounds[-1]
            val safeDensity = ui.layout.densityScale.coerceAtLeast(0.5f)
            val viewportHeightDp = (gridRect?.height?.div(safeDensity))?.coerceAtLeast(320f) ?: 640f
            val itemLabel = when (targetItem) {
                is HomeItem.AppShortcut -> appsByKey[targetItem.appKey]?.label ?: "App"
                is HomeItem.FolderRef -> launcherState.folders[targetItem.folderId]?.name ?: "Folder"
                is HomeItem.PinnedShortcutRef -> launcherState.pinnedShortcuts[targetItem.shortcutId]?.label ?: "Shortcut"
                is HomeItem.ContactRef -> launcherState.cachedContacts[targetItem.lookupKey]?.displayName ?: "Contact"
                is HomeItem.BuiltinWidget -> when (targetItem.type) {
                    BuiltinWidgetType.ITEMS -> targetItem.itemsConfig?.title?.takeIf { it.isNotBlank() } ?: BuiltinWidgetType.ITEMS.defaultTitle
                    else -> targetItem.type.defaultTitle
                }
                is HomeItem.Widget -> targetItem.providerComponent?.substringAfterLast('/')?.substringAfterLast('.') ?: "App Widget"
            }
            HomeItemPositionSizeSheetDialog(
                item = targetItem,
                itemLabel = itemLabel,
                pageIndex = ownerPageIdx,
                viewportHeightDp = viewportHeightDp,
                stateHolder = stateHolder,
                onOpenResizeHandles = { ui.resizingWidgetId = targetItem.id },
                onShowToast = callbacks.onShowToast,
                onDismiss = { ui.closeDialog<LauncherDialog.HomeItemPositionSize>() }
            )
        }
    }

    removePageDialog?.pageIndex?.let { targetPageIdx ->
        val page = launcherState.pages.getOrNull(targetPageIdx)
        if (page == null || launcherState.pages.size <= 1) {
            LaunchedEffect(targetPageIdx, launcherState.pages.size) {
                ui.closeDialog<LauncherDialog.RemovePageConfirm>()
            }
        } else {
            val palette = LocalLauncherPalette.current
            val otherGridPageIdx = remember(launcherState.pages, targetPageIdx) {
                val preferred = if (targetPageIdx > 0) targetPageIdx - 1 else 1
                preferred.takeIf { idx ->
                    idx in launcherState.pages.indices && idx != targetPageIdx
                } ?: launcherState.pages.indices.firstOrNull { idx ->
                    idx != targetPageIdx
                }
            }
            val canMoveToAnotherGridPage = otherGridPageIdx != null
            var removePageContents by remember(targetPageIdx, canMoveToAnotherGridPage) {
                mutableStateOf(!canMoveToAnotherGridPage)
            }
            val widgetCount = page.items.count { it is HomeItem.Resizable }
            val iconCount = (page.items.size - widgetCount).coerceAtLeast(0)
            val contentSummary = buildList {
                if (widgetCount > 0) add("$widgetCount widget${if (widgetCount == 1) "" else "s"}")
                if (iconCount > 0) add("$iconCount item${if (iconCount == 1) "" else "s"}")
            }.joinToString(" • ").ifEmpty { "${page.items.size} items" }
            val destPageNumber = otherGridPageIdx?.let { idx ->
                if (idx > targetPageIdx) idx else idx + 1
            } ?: 1
            val effectiveRemoveContents = removePageContents || !canMoveToAnotherGridPage
            ConfirmDeleteItemDialog(
                title = "Remove Page ${targetPageIdx + 1}?",
                itemLabel = "Page ${targetPageIdx + 1}",
                itemSubtitle = contentSummary,
                message = if (effectiveRemoveContents) {
                    "This page contains $contentSummary. All items and widgets on this page will be permanently removed from Home."
                } else {
                    "This page contains $contentSummary. Removing it will move them to Page $destPageNumber."
                },
                confirmLabel = "Remove",
                checkboxLabel = if (canMoveToAnotherGridPage) "Remove page contents" else null,
                checkboxChecked = effectiveRemoveContents,
                onCheckboxCheckedChange = { removePageContents = it },
                previewIcon = {
                    val pageIconShape = remember(launcherState.settings.iconShape) {
                        iconComposeShape(launcherState.settings.iconShape)
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(pageIconShape)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                onDismiss = { ui.closeDialog<LauncherDialog.RemovePageConfirm>() },
                onConfirm = {
                    if (stateHolder.removeHomePage(targetPageIdx, removeContents = effectiveRemoveContents)) {
                        scope.launch { pagerState.scrollToPage((targetPageIdx - 1).coerceAtLeast(0)) }
                        callbacks.onShowToast(
                            if (effectiveRemoveContents) "Removed Page ${targetPageIdx + 1} and its contents"
                            else "Removed Page ${targetPageIdx + 1}"
                        )
                    }
                }
            )
        }
    }

    if (reorderPinnedOpen) {
        ReorderPinnedDrawerItemsDialog(
            orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            iconShape = launcherState.settings.iconShape,
            onReorderTokens = { tokens -> stateHolder.setPinnedDrawerItemOrder(tokens) },
            onUnpinToken = { token ->
                val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                val lookupKey = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                when {
                    appKey != null -> stateHolder.togglePinAppInDrawer(appKey)
                    scId != null -> stateHolder.togglePinShortcutInDrawer(scId)
                    lookupKey != null -> stateHolder.togglePinContactInDrawer(lookupKey)
                }
            },
            onDismiss = { ui.closeDialog<LauncherDialog.ReorderPinnedDrawer>() }
        )
    }

    if (backupConfirmOpen) {
        BackupExportConfirmDialog(
            hasSavedWeatherKey = launcherState.settings.hasAnyWeatherApiKey,
            onDismiss = { ui.closeDialog<LauncherDialog.BackupExportConfirm>() },
            onExport = { includeApiKeys -> callbacks.onBackupLayout(includeApiKeys) }
        )
    }

    if (weatherConfigOpen) {
        WeatherConfigDialog(
            currentProvider = launcherState.settings.weatherProvider,
            currentApiKey = launcherState.settings.weatherApiKey,
            currentOpenWeatherApiKey = launcherState.settings.openWeatherApiKey,
            currentManualLocation = launcherState.settings.weatherManualLocation,
            currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
            currentUpdateIntervalMinutes = launcherState.settings.weatherUpdateIntervalMinutes,
            currentShowFeelsLike = launcherState.settings.weatherShowFeelsLike,
            currentShowHighLow = launcherState.settings.weatherShowHighLow,
            currentShowHumidity = launcherState.settings.weatherShowHumidity,
            currentShowPrecipitation = launcherState.settings.weatherShowPrecipitation,
            currentShowWind = launcherState.settings.weatherShowWind,
            currentShowSunrise = launcherState.settings.weatherShowSunrise,
            currentShowSunset = launcherState.settings.weatherShowSunset,
            currentIconStyle = launcherState.settings.weatherIconStyle,
            currentTapAction = launcherState.settings.weatherTapAction,
            currentTapAppKey = launcherState.settings.weatherTapAppKey,
            allApps = ui.allApps,
            hasLocationPermission = hasLocationPermission,
            onDismiss = { ui.closeDialog<LauncherDialog.WeatherConfig>() },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onSave = { provider, googleKey, owmKey, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset, iconStyle, tapAction, tapAppKey ->
                stateHolder.setWeatherConfig(
                    provider = provider,
                    apiKey = googleKey,
                    openWeatherApiKey = owmKey,
                    manualLocation = location,
                    useFahrenheit = fahrenheit,
                    updateIntervalMinutes = intervalMinutes,
                    showFeelsLike = showFeelsLike,
                    showHighLow = showHighLow,
                    showHumidity = showHumidity,
                    showPrecipitation = showPrecipitation,
                    showWind = showWind,
                    showSunrise = showSunrise,
                    showSunset = showSunset,
                    iconStyle = iconStyle,
                    tapAction = tapAction,
                    tapAppKey = tapAppKey
                )
                ui.weatherRefreshTick++
            }
        )
    }

    if (weatherForecastOpen) {
        val activeSnapshot = when (val ws = ui.weatherState) {
            is WeatherUiState.Loaded -> ws.snapshot
            is WeatherUiState.Loading -> ws.previous
            is WeatherUiState.Error -> ws.previous
            else -> null
        }
        if (activeSnapshot == null) {
            LaunchedEffect(Unit) { ui.closeDialog<LauncherDialog.WeatherForecast>() }
        } else {
            WeatherForecastSheetDialog(
                snapshot = activeSnapshot,
                provider = launcherState.settings.weatherProvider,
                apiKey = launcherState.settings.activeWeatherApiKey,
                useFahrenheit = launcherState.settings.weatherUseFahrenheit,
                iconStyle = launcherState.settings.weatherIconStyle,
                onRefreshCurrent = { ui.weatherRefreshTick++ },
                onOpenSettings = {
                    ui.closeDialog<LauncherDialog.WeatherForecast>()
                    ui.openDialog(LauncherDialog.WeatherConfig)
                },
                onOpenWeatherApp = {
                    LauncherSystemIntentHelper.openWeatherApp(
                        context = context,
                        configuredAppKey = launcherState.settings.weatherTapAppKey,
                        allApps = ui.allApps,
                        onLaunchApp = callbacks.onLaunchApp,
                        onFallback = {
                            LauncherSystemIntentHelper.openWeatherDetails(
                                context = context,
                                locationName = activeSnapshot.locationName,
                                onShowToast = callbacks.onShowToast,
                                latitude = activeSnapshot.latitude,
                                longitude = activeSnapshot.longitude
                            )
                        },
                        onShowToast = callbacks.onShowToast
                    )
                },
                onOpenWebForecast = {
                    LauncherSystemIntentHelper.openWeatherDetails(
                        context = context,
                        locationName = activeSnapshot.locationName,
                        onShowToast = callbacks.onShowToast,
                        latitude = activeSnapshot.latitude,
                        longitude = activeSnapshot.longitude
                    )
                },
                onDismiss = { ui.closeDialog<LauncherDialog.WeatherForecast>() }
            )
        }
    }
}

internal fun placeShortcutAtDestination(
    shortcut: PinnedShortcut,
    dest: PinDestination,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    onShowToast: (String) -> Unit
) {
    when (dest) {
        is PinDestination.HomePageTarget -> {
            stateHolder.addPinnedShortcutToHome(shortcut, dest.pageIndex)
            onShowToast("Shortcut '${shortcut.label}' added to Page ${dest.pageIndex + 1}")
        }
        is PinDestination.FolderTarget -> {
            stateHolder.addPinnedShortcutToFolder(shortcut, dest.folderId)
            val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
            onShowToast("Shortcut '${shortcut.label}' added to $fName")
        }
        PinDestination.DrawerTarget -> {
            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(shortcut)
            ui.emitPickerAutoSelect("shortcut:$scId")
            onShowToast(
                if (added) "Shortcut '${shortcut.label}' added to App Drawer"
                else "'${shortcut.label}' is already in App Drawer"
            )
        }
        is PinDestination.GestureTarget -> {
            stateHolder.assignPinnedShortcutToGesture(dest.slot, shortcut)
            onShowToast("Shortcut '${shortcut.label}' set for ${dest.slot.label}")
        }
    }
}


