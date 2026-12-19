package com.anu.launcher

import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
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
    val hasAnyOpen = ui.pendingDeleteFolderId != null ||
        ui.pendingDeleteShortcutId != null ||
        ui.pendingDeleteContactLookupKey != null ||
        ui.pendingPinSearchShortcut != null ||
        pendingSystemPinRequest != null ||
        pendingLegacyPinRequest != null
    if (!hasAnyOpen) return
    val context = LocalContext.current
    val launcherState = stateHolder.state

    ui.pendingDeleteFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.pendingDeleteFolderId = null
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
                onDismiss = { ui.pendingDeleteFolderId = null },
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

    ui.pendingDeleteShortcutId?.let { shortcutId ->
        val sc = launcherState.pinnedShortcuts[shortcutId]
        if (sc == null) {
            ui.pendingDeleteShortcutId = null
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
                onDismiss = { ui.pendingDeleteShortcutId = null },
                onConfirm = {
                    val pkg = sc.packageName
                    stateHolder.deleteShortcutEverywhere(sc.id)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    callbacks.onShowToast("Deleted '${sc.label}'")
                }
            )
        }
    }

    ui.pendingDeleteContactLookupKey?.let { lookupKey ->
        val contact = launcherState.cachedContacts[lookupKey]
        if (contact == null) {
            ui.pendingDeleteContactLookupKey = null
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
                onDismiss = { ui.pendingDeleteContactLookupKey = null },
                onConfirm = {
                    stateHolder.deleteContactEverywhere(contact.lookupKey)
                    callbacks.onShowToast("Deleted '${contact.displayName}'")
                }
            )
        }
    }

    // Pin an app shortcut directly from App Drawer search results
    ui.pendingPinSearchShortcut?.let { item ->
        ConfirmExternalPinDialog(
            isWidget = false,
            title = item.label,
            sourceAppName = item.appName,
            previewIcon = item.icon,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.pendingPinSearchShortcut = null },
            onConfirm = { dest ->
                ui.pendingPinSearchShortcut = null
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
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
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
    callbacks: LauncherActivityCallbacks
) {
    val hasAnyOpen = ui.isHomeMenuOpen ||
        ui.pendingRemovePageIndex != null ||
        ui.isSettingsOpen ||
        ui.isReorderPinnedDrawerOpen ||
        ui.isBackupExportConfirmOpen ||
        ui.isWeatherConfigOpen
    if (!hasAnyOpen) return
    val context = LocalContext.current
    val launcherState = stateHolder.state

    if (ui.isHomeMenuOpen) {
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            isPrimaryPage = currentPageIndex == launcherState.safePrimaryPageIndex,
            isVerticalScrollEnabled = launcherState.pages.getOrNull(currentPageIndex)?.verticalScrollEnabled == true,
            isEditLocked = launcherState.settings.lockLayoutEditing,
            onDismiss = { ui.isHomeMenuOpen = false },
            onAddItem = { ui.isHomeAddItemPickerOpen = true },
            onAddWidget = { ui.widgetPickerDestination = WidgetDestination.HomePageTarget(currentPageIndex) },
            onAddFolder = { ui.creatingFolderLocation = FolderLocation.HOME },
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
                    ui.pendingRemovePageIndex = targetPage
                } else if (stateHolder.removeHomePage(targetPage)) {
                    scope.launch { pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0)) }
                }
            },
            onChangeWallpaper = callbacks.onChangeWallpaper,
            onOpenSettings = { ui.isSettingsOpen = true }
        )
    }

    ui.pendingRemovePageIndex?.let { targetPageIdx ->
        val page = launcherState.pages.getOrNull(targetPageIdx)
        if (page == null || launcherState.pages.size <= 1) {
            ui.pendingRemovePageIndex = null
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
                onDismiss = { ui.pendingRemovePageIndex = null },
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

    if (ui.isSettingsOpen) {
        val settingsUiCallbacks = remember(ui, callbacks) {
            LauncherSettingsUiCallbacks(
                onOpenReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
                onOpenNotificationHistory = { ui.isNotificationHistoryOpen = true },
                onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
                onOpenSmartHubSectionsForCard = { cardId -> ui.openNotificationContainers(cardId) },
                onCustomizeSmartHubCard = { cardId -> ui.configuringNotificationCardId = cardId },
                onOpenNotificationsContainerSettings = { ui.openNotificationsSectionSettings(null) },
                onOpenWeatherCalendarContainerSettings = { ui.openWeatherCalendarSectionSettings(null) },
                onPickGestureShortcut = { slot -> ui.shortcutPickerDestination = PinDestination.GestureTarget(slot) },
                onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
                onOpenNotificationAccessSettings = callbacks.onOpenNotificationAccessSettings,
                onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
                onRequestWallpaperBlurPermission = callbacks.onRequestWallpaperBlurPermission,
                onRequestContactsPermission = callbacks.onRequestContactsPermission,
                onBackupLayout = {
                    val s = stateHolder.state.settings
                    if (s.weatherApiKey.isNotBlank() || s.openWeatherApiKey.isNotBlank()) {
                        ui.isBackupExportConfirmOpen = true
                    } else {
                        callbacks.onBackupLayout(false)
                    }
                },
                onRestoreLayout = callbacks.onRestoreLayout,
                onOpenLogViewer = { ui.isLogViewerOpen = true },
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
            initialExpandedSection = ui.initialSettingsSection,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            uiCallbacks = settingsUiCallbacks,
            allApps = ui.allApps,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            onDismiss = {
                ui.isSettingsOpen = false
                ui.initialSettingsSection = null
            }
        )
    }

    if (ui.isReorderPinnedDrawerOpen) {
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
            onDismiss = { ui.isReorderPinnedDrawerOpen = false }
        )
    }

    if (ui.isBackupExportConfirmOpen) {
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
            onDismiss = { ui.isBackupExportConfirmOpen = false },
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
                        onClick = { ui.isBackupExportConfirmOpen = false }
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
                            ui.isBackupExportConfirmOpen = false
                            callbacks.onBackupLayout(exportWithKeys)
                        },
                        menuOptions = listOf(
                            SplitButtonMenuOption(
                                label = "Export without API keys",
                                iconRes = R.drawable.ic_backup,
                                onClick = {
                                    ui.isBackupExportConfirmOpen = false
                                    callbacks.onBackupLayout(false)
                                }
                            ),
                            SplitButtonMenuOption(
                                label = "Export with API keys",
                                iconRes = R.drawable.ic_settings,
                                onClick = {
                                    ui.isBackupExportConfirmOpen = false
                                    callbacks.onBackupLayout(true)
                                }
                            )
                        )
                    )
                }
            }
        }
    }

    if (ui.isWeatherConfigOpen) {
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
            onDismiss = { ui.isWeatherConfigOpen = false },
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
    shortcut: com.anu.launcher.model.PinnedShortcut,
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
