package com.anu.launcher

import android.content.pm.LauncherApps
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.anu.launcher.ui.components.ConfirmDeleteItemDialog
import com.anu.launcher.ui.components.ConfirmExternalPinDialog
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.HomeBackgroundMenuDialog
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.LegacyShortcutRequest
import com.anu.launcher.ui.components.LauncherBottomSheetDialog
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.components.SplitButtonMenuOption
import com.anu.launcher.ui.components.LauncherSplitActionButton
import com.anu.launcher.ui.components.LauncherSettingsDialog
import com.anu.launcher.ui.components.LauncherSettingsUiCallbacks
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.ReorderPinnedDrawerItemsDialog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.anu.launcher.ui.components.SettingToggleRow
import com.anu.launcher.ui.components.WeatherConfigDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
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
import com.anu.launcher.ui.components.ContactActionsDialog
import com.anu.launcher.model.ContactPhoneEntry
import com.anu.launcher.data.setContactDefaultAction
import com.anu.launcher.data.setAppLabelAndAliases
import com.anu.launcher.ui.components.EditAppLabelAndAliasesDialog
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.ui.components.ManageLockedAppsDialog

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
    pendingLegacyPinRequest: LegacyShortcutRequest?,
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
        pendingLegacyPinRequest = pendingLegacyPinRequest,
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
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        hasLocationPermission = hasLocationPermission,
        hasContactsPermission = hasContactsPermission,
        hasCallPhonePermission = hasCallPhonePermission,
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

    LauncherSmartHubContainersManagerHost(
        ui = ui,
        stateHolder = stateHolder,
        callbacks = callbacks
    )

    LauncherSmartHubEditorsDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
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

    LauncherEditAppLabelDialogHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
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
    val launcherState = stateHolder.state
    ManageLockedAppsDialog(
        allApps = ui.allApps,
        lockedAppKeys = launcherState.lockedAppKeys,
        iconShape = launcherState.settings.iconShape,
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
private fun LauncherEditAppLabelDialogHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    callbacks: LauncherActivityCallbacks
) {
    val editDialog by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.EditAppLabelAndAliases>() }
    }
    val appKey = editDialog?.appKey ?: return
    val app = appsByKey[appKey]
    if (app == null) {
        ui.closeDialog<LauncherDialog.EditAppLabelAndAliases>()
        return
    }
    EditAppLabelAndAliasesDialog(
        app = app,
        iconShape = stateHolder.state.settings.iconShape,
        onDismiss = { ui.closeDialog<LauncherDialog.EditAppLabelAndAliases>() },
        onSave = { customLabel, searchAliases ->
            ui.closeDialog<LauncherDialog.EditAppLabelAndAliases>()
            stateHolder.setAppLabelAndAliases(
                appKey = app.key,
                customLabel = customLabel,
                originalLabel = app.originalLabel,
                searchAliases = searchAliases
            )
            val msg = when {
                customLabel == null && searchAliases == null -> "Reset '${app.originalLabel}' to default"
                customLabel != null && searchAliases != null -> "Updated name & aliases for '$customLabel'"
                customLabel != null -> "Renamed to '$customLabel'"
                else -> "Saved search aliases for '${app.originalLabel}'"
            }
            callbacks.onShowToast(msg)
        }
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
    val iconShape = stateHolder.state.settings.iconShape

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

    LaunchedEffect(contact.lookupKey, contact.photoUri, iconShape) {
        if (loadedPhoto == null && !contact.photoUri.isNullOrBlank()) {
            loadedPhoto = ContactsRepository.loadSingleContactPhoto(
                context = context,
                photoUri = contact.photoUri,
                iconShape = iconShape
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

    val savedDefaultAction = stateHolder.state.contactDefaultActions[contact.lookupKey]
    val isDirectCallActive = stateHolder.state.settings.directCallContacts && hasCallPhonePermission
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
    pendingLegacyPinRequest: LegacyShortcutRequest?,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.DeleteFolderConfirm ||
                    it is LauncherDialog.DeleteShortcutConfirm ||
                    it is LauncherDialog.DeleteContactConfirm ||
                    it is LauncherDialog.PinSearchShortcutConfirm
            }
        }
    }
    if (!hasOwnDialog && pendingSystemPinRequest == null && pendingLegacyPinRequest == null) return
    val deleteFolderDialog = ui.findDialog<LauncherDialog.DeleteFolderConfirm>()
    val deleteShortcutDialog = ui.findDialog<LauncherDialog.DeleteShortcutConfirm>()
    val deleteContactDialog = ui.findDialog<LauncherDialog.DeleteContactConfirm>()
    val pinSearchShortcutDialog = ui.findDialog<LauncherDialog.PinSearchShortcutConfirm>()
    val context = LocalContext.current
    val launcherState = stateHolder.state

    deleteFolderDialog?.folderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.closeDialog<LauncherDialog.DeleteFolderConfirm>()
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
            ui.closeDialog<LauncherDialog.DeleteShortcutConfirm>()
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
                    stateHolder.deleteShortcutEverywhere(sc.id)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    callbacks.onShowToast("Deleted '${sc.label}'")
                }
            )
        }
    }

    deleteContactDialog?.lookupKey?.let { lookupKey ->
        val contact = launcherState.cachedContacts[lookupKey]
        if (contact == null) {
            ui.closeDialog<LauncherDialog.DeleteContactConfirm>()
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
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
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
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = callbacks.onDismissSystemPinRequest,
            onConfirm = { dest -> callbacks.onAcceptSystemPinRequest(req, dest) }
        )
    }

    // Legacy INSTALL_SHORTCUT confirmation dialog
    pendingLegacyPinRequest?.let { legacyReq ->
        val sc = legacyReq.shortcut
        val legacyPreview = remember(sc, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons, launcherState.settings.normalizeIconSizes) {
            sc.iconBase64?.let { b64 ->
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val bmp = AppRepository.decodeSampledBitmapFromBytes(bytes, 128) ?: return@runCatching null
                    try {
                        BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                            sizePx = 128,
                            iconShape = launcherState.settings.iconShape,
                            reshapeLegacy = launcherState.settings.reshapeLegacyIcons,
                            normalizeSize = launcherState.settings.normalizeIconSizes
                        )
                    } finally {
                        bmp.recycle()
                    }
                }.getOrNull()
            }
        }
        val sourceApp = remember(sc.packageName) {
            if (sc.packageName.isBlank()) "" else runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(sc.packageName, 0)).toString()
            }.getOrDefault(sc.packageName)
        }
        ConfirmExternalPinDialog(
            isWidget = false,
            title = sc.label,
            sourceAppName = sourceApp,
            previewIcon = legacyPreview,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { LegacyPinShortcutHub.consume() },
            onConfirm = { dest ->
                LegacyPinShortcutHub.consume()
                placeShortcutAtDestination(
                    shortcut = sc,
                    dest = dest,
                    ui = ui,
                    stateHolder = stateHolder,
                    onShowToast = callbacks.onShowToast
                )
            }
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
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.HomeMenu ||
                    it is LauncherDialog.RemovePageConfirm ||
                    it is LauncherDialog.Settings ||
                    it is LauncherDialog.ReorderPinnedDrawer ||
                    it is LauncherDialog.BackupExportConfirm ||
                    it is LauncherDialog.WeatherConfig
            }
        }
    }
    if (!hasOwnDialog) return
    val homeMenuOpen = ui.hasDialog<LauncherDialog.HomeMenu>()
    val removePageDialog = ui.findDialog<LauncherDialog.RemovePageConfirm>()
    val settingsDialog = ui.findDialog<LauncherDialog.Settings>()
    val reorderPinnedOpen = ui.hasDialog<LauncherDialog.ReorderPinnedDrawer>()
    val backupConfirmOpen = ui.hasDialog<LauncherDialog.BackupExportConfirm>()
    val weatherConfigOpen = ui.hasDialog<LauncherDialog.WeatherConfig>()
    val context = LocalContext.current
    val launcherState = stateHolder.state

    if (homeMenuOpen) {
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            isPrimaryPage = currentPageIndex == launcherState.safePrimaryPageIndex,
            isVerticalScrollEnabled = launcherState.pages.getOrNull(currentPageIndex)?.verticalScrollEnabled == true,
            isEditLocked = launcherState.settings.lockLayoutEditing,
            onDismiss = { ui.closeDialog<LauncherDialog.HomeMenu>() },
            onAddItem = { ui.openDialog(LauncherDialog.HomeAddItemPicker) },
            onAddWidget = { ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.HomePageTarget(currentPageIndex))) },
            onAddFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.HOME)) },
            onAddPageLeft = {
                if (stateHolder.addHomePageAtLeft()) {
                    scope.launch {
                        delay(16L)
                        pagerState.animateScrollToPage(0)
                    }
                    callbacks.onShowToast("Added page on left")
                }
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.animateScrollToPage(newIdx) }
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
                if (page != null && page.items.isNotEmpty()) {
                    ui.openDialog(LauncherDialog.RemovePageConfirm(targetPage))
                } else if (stateHolder.removeHomePage(targetPage)) {
                    scope.launch { pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0)) }
                }
            },
            onChangeWallpaper = callbacks.onChangeWallpaper,
            onOpenSettings = { ui.openDialog(LauncherDialog.Settings()) }
        )
    }

    removePageDialog?.pageIndex?.let { targetPageIdx ->
        val page = launcherState.pages.getOrNull(targetPageIdx)
        if (page == null || launcherState.pages.size <= 1) {
            ui.closeDialog<LauncherDialog.RemovePageConfirm>()
        } else {
            val palette = LocalLauncherPalette.current
            var removePageContents by remember(targetPageIdx) { mutableStateOf(false) }
            val widgetCount = page.items.count { it is HomeItem.Resizable }
            val iconCount = (page.items.size - widgetCount).coerceAtLeast(0)
            val contentSummary = buildList {
                if (widgetCount > 0) add("$widgetCount widget${if (widgetCount == 1) "" else "s"}")
                if (iconCount > 0) add("$iconCount item${if (iconCount == 1) "" else "s"}")
            }.joinToString(" • ").ifEmpty { "${page.items.size} items" }
            val destPageNumber = if (targetPageIdx > 0) targetPageIdx else 1
            ConfirmDeleteItemDialog(
                title = "Remove Page ${targetPageIdx + 1}?",
                itemLabel = "Page ${targetPageIdx + 1}",
                itemSubtitle = contentSummary,
                message = if (removePageContents) {
                    "This page contains $contentSummary. All items and widgets on this page will be permanently removed from Home."
                } else {
                    "This page contains $contentSummary. Removing it will move them to Page $destPageNumber."
                },
                confirmLabel = "Remove",
                checkboxLabel = "Remove page contents",
                checkboxChecked = removePageContents,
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
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                onDismiss = { ui.closeDialog<LauncherDialog.RemovePageConfirm>() },
                onConfirm = {
                    if (removePageContents) {
                        page.items.forEach { pageItem ->
                            if (pageItem is HomeItem.NotificationCard || pageItem is HomeItem.NotificationsWidget) {
                                NotificationUiRuntimeStore.clearCard(context, pageItem.id)
                            }
                        }
                    }
                    if (stateHolder.removeHomePage(targetPageIdx, removeContents = removePageContents)) {
                        scope.launch { pagerState.scrollToPage((targetPageIdx - 1).coerceAtLeast(0)) }
                        callbacks.onShowToast(
                            if (removePageContents) "Removed Page ${targetPageIdx + 1} and its contents"
                            else "Removed Page ${targetPageIdx + 1}"
                        )
                    }
                }
            )
        }
    }

    if (settingsDialog != null) {
        val settingsUiCallbacks = remember(ui, callbacks) {
            LauncherSettingsUiCallbacks(
                onOpenReorderPinnedItems = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
                onOpenNotificationHistory = { ui.openDialog(LauncherDialog.NotificationHistory) },
                onOpenNotificationRules = { ui.openDialog(LauncherDialog.NotificationRules) },
                onOpenSmartHubSectionsForCard = { cardId -> ui.openNotificationContainers(cardId) },
                onCustomizeSmartHubCard = { cardId -> ui.openDialog(LauncherDialog.ConfiguringNotificationCard(cardId)) },
                onOpenNotificationsContainerSettings = { ui.openNotificationsSectionSettings(null) },
                onOpenWeatherCalendarContainerSettings = { ui.openWeatherCalendarSectionSettings(null) },
                onPickGestureShortcut = { slot -> ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.GestureTarget(slot))) },
                onConfigureWeatherClick = { ui.openDialog(LauncherDialog.WeatherConfig) },
                onOpenNotificationAccessSettings = callbacks.onOpenNotificationAccessSettings,
                onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
                onRequestWallpaperBlurPermission = callbacks.onRequestWallpaperBlurPermission,
                onRequestContactsPermission = callbacks.onRequestContactsPermission,
                onRequestCallPhonePermission = callbacks.onRequestCallPhonePermission,
                onOpenManageLockedApps = { ui.openDialog(LauncherDialog.ManageLockedApps) },
                onAuthenticateUser = callbacks.onAuthenticateUser,
                onBackupLayout = {
                    val s = stateHolder.state.settings
                    if (s.weatherApiKey.isNotBlank() || s.openWeatherApiKey.isNotBlank()) {
                        ui.openDialog(LauncherDialog.BackupExportConfirm)
                    } else {
                        callbacks.onBackupLayout(false)
                    }
                },
                onRestoreLayout = callbacks.onRestoreLayout,
                onOpenLogViewer = { ui.openDialog(LauncherDialog.LogViewer) },
                onExportDebugLogs = callbacks.onExportDebugLogs,
                onExportErrorLogs = callbacks.onExportErrorLogs,
                onClearCrashLog = callbacks.onClearCrashLog,
                onOpenDefaultHomeSettings = callbacks.onOpenDefaultHomeSettings,
                onRestartLauncher = callbacks.onRestartLauncher,
                onShowToast = callbacks.onShowToast
            )
        }
        LauncherSettingsDialog(
            stateHolder = stateHolder,
            initialExpandedSection = settingsDialog.initialSection,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            hasCallPhonePermission = hasCallPhonePermission,
            uiCallbacks = settingsUiCallbacks,
            allApps = ui.allApps,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            onDismiss = { ui.closeDialog<LauncherDialog.Settings>() }
        )
    }

    if (reorderPinnedOpen) {
        ReorderPinnedDrawerItemsDialog(
            orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            iconShape = launcherState.settings.iconShape,
            onReorderTokens = { tokens -> stateHolder.setPinnedDrawerItemOrder(tokens) },
            onUnpinToken = { token ->
                val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                when {
                    appKey != null -> stateHolder.togglePinAppInDrawer(appKey)
                    scId != null -> stateHolder.togglePinShortcutInDrawer(scId)
                }
            },
            onDismiss = { ui.closeDialog<LauncherDialog.ReorderPinnedDrawer>() }
        )
    }

    if (backupConfirmOpen) {
        val palette = LocalLauncherPalette.current
        var includeApiKeys by remember { mutableStateOf(false) }
        val savedKeyNames = remember(
            launcherState.settings.weatherApiKey,
            launcherState.settings.openWeatherApiKey
        ) {
            buildList {
                if (launcherState.settings.weatherApiKey.isNotBlank()) add("Google Weather")
                if (launcherState.settings.openWeatherApiKey.isNotBlank()) add("OpenWeatherMap")
            }.joinToString(" & ")
        }
        LauncherBottomSheetDialog(
            onDismiss = { ui.closeDialog<LauncherDialog.BackupExportConfirm>() },
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                androidx.compose.material3.Text(
                    text = "Backup layout",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMediumEmphasized,
                    color = palette.textPrimary
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.Text(
                    text = if (savedKeyNames.isNotEmpty()) {
                        "You have saved $savedKeyNames API key(s). Choose whether to include them in this backup file."
                    } else {
                        "Choose whether to include Weather API keys in this backup file."
                    },
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Include Weather API keys",
                    subtitle = "Keep off when sharing backups or storing them in cloud drives",
                    checked = includeApiKeys,
                    onCheckedChange = { includeApiKeys = it }
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.HorizontalDivider(color = palette.divider)
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    androidx.compose.material3.TextButton(
                        onClick = { ui.closeDialog<LauncherDialog.BackupExportConfirm>() }
                    ) {
                        androidx.compose.material3.Text(
                            text = "Cancel",
                            color = palette.textSecondary
                        )
                    }
                    LauncherSplitActionButton(
                        primaryLabel = "Export backup",
                        primaryIconRes = R.drawable.ic_backup,
                        onPrimaryClick = {
                            val exportWithKeys = includeApiKeys
                            ui.closeDialog<LauncherDialog.BackupExportConfirm>()
                            callbacks.onBackupLayout(exportWithKeys)
                        },
                        menuOptions = listOf(
                            SplitButtonMenuOption(
                                label = "Export without API keys",
                                iconRes = R.drawable.ic_backup,
                                onClick = {
                                    ui.closeDialog<LauncherDialog.BackupExportConfirm>()
                                    callbacks.onBackupLayout(false)
                                }
                            ),
                            SplitButtonMenuOption(
                                label = "Export with API keys",
                                iconRes = R.drawable.ic_settings,
                                onClick = {
                                    ui.closeDialog<LauncherDialog.BackupExportConfirm>()
                                    callbacks.onBackupLayout(true)
                                }
                            )
                        )
                    )
                }
            }
        }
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
            hasLocationPermission = hasLocationPermission,
            onDismiss = { ui.closeDialog<LauncherDialog.WeatherConfig>() },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onSave = { provider, googleKey, owmKey, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset ->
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
                    showSunset = showSunset
                )
                ui.weatherRefreshTick++
            }
        )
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
