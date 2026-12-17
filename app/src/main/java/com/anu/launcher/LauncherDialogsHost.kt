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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.anu.launcher.ui.components.NotificationCardContainersSheetDialog
import com.anu.launcher.ui.components.SnoozedNotificationsSheetDialog
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.AppDrawerWidgetConfigDialog
import com.anu.launcher.ui.components.NotificationCardHubConfigDialog
import com.anu.launcher.ui.components.NotificationsWidgetConfigDialog
import com.anu.launcher.ui.components.NotificationCardContainerEditorDialog
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.toShapedIconBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.AllNotificationsSheetDialog
import com.anu.launcher.ui.components.AppNotificationsPreviewDialog
import com.anu.launcher.ui.components.ConfirmDeleteItemDialog
import com.anu.launcher.ui.components.ConfirmExternalPinDialog
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.ContactPickerDialog
import com.anu.launcher.ui.components.DrawerItemPickerDialog
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.FolderIconPickerDialog
import com.anu.launcher.ui.components.FolderSettingsDialog
import com.anu.launcher.ui.components.PickExistingFolderDialog
import com.anu.launcher.ui.components.HomeBackgroundMenuDialog
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.LegacyShortcutRequest
import com.anu.launcher.ui.components.LauncherBuiltinShortcutOption
import com.anu.launcher.ui.components.LauncherBuiltinWidgetOption
import com.anu.launcher.ui.components.LauncherBottomSheetDialog
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.components.SplitButtonMenuOption
import com.anu.launcher.ui.components.LauncherSplitActionButton
import com.anu.launcher.ui.components.LauncherLogViewerDialog
import com.anu.launcher.ui.components.LauncherSettingsDialog
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.LauncherSettingsUiCallbacks
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.NotificationRuleEditorSheetDialog
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.components.NotificationHistoryDialog
import com.anu.launcher.ui.components.NotificationRulesSheetDialog
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.PickFolderForWidgetDialog
import com.anu.launcher.ui.components.RenameFolderDialog
import com.anu.launcher.ui.components.ReorderPinnedDrawerItemsDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.anu.launcher.ui.components.SettingToggleRow
import com.anu.launcher.ui.components.ShortcutPickerDialog
import com.anu.launcher.ui.components.WeatherConfigDialog
import com.anu.launcher.ui.components.WidgetPickerDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.anu.launcher.ui.components.SmartHubAppDrawerSettingsDialog
import com.anu.launcher.ui.components.SmartHubNotificationsSettingsDialog
import com.anu.launcher.ui.components.SmartHubWeatherCalendarSettingsDialog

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

    LauncherNotificationDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        hasNotificationAccess = hasNotificationAccess,
        allActiveNotifications = allActiveNotifications,
        visibleNotifications = visibleNotifications,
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
                    if (pagerState.currentPage != 0) {
                        scope.launch { pagerState.animateScrollToPage(0) }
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
                stateHolder.setLockLayoutEditing(locked)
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
            val widgetCount = page.items.count {
                it is HomeItem.Widget ||
                    it is HomeItem.NotificationCard ||
                    it is HomeItem.WeatherCalendarWidget ||
                    it is HomeItem.NotificationsWidget ||
                    it is HomeItem.AppDrawerWidget
            }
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
                onOpenNotificationCardContainers = { ui.openNotificationContainers(null) },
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
            maxHeightFraction = 0.56f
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

@Composable
private fun LauncherNotificationDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasNotificationAccess: Boolean,
    allActiveNotifications: List<ActiveNotificationItem>,
    visibleNotifications: List<ActiveNotificationItem>,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val handleSnoozeNotification: (String, Int) -> Unit = { key, mins ->
        val targetNotif = allActiveNotifications.firstOrNull { it.key == key }
        val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
        if (ok) {
            if (targetNotif != null) {
                NotificationSnoozeStore.recordSnooze(targetNotif, mins, context)
            }
            callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
        } else {
            callbacks.onShowToast("Unable to snooze notification")
        }
    }

    ui.appNotificationDialogTarget?.let { targetApp ->
        val appNotifications = remember(visibleNotifications, targetApp.packageName) {
            visibleNotifications.filter { it.packageName == targetApp.packageName }
        }
        AppNotificationsPreviewDialog(
            app = targetApp,
            notifications = appNotifications,
            iconShape = launcherState.settings.iconShape,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(appNotifications)
                ui.appNotificationDialogTarget = null
            },
            onLaunchApp = {
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordAppLaunch(targetApp.key)
                callbacks.onLaunchApp(targetApp)
            },
            onOpenNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = handleSnoozeNotification,
            onClearAllForApp = {
                appNotifications
                    .filter { it.isClearable && !it.isMedia && !it.isOngoing }
                    .forEach { NotificationHub.dismiss(it.key) }
            },
            onCreateRuleFromNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            }
        )
    }

    if (ui.isAllNotificationsDialogOpen) {
        AllNotificationsSheetDialog(
            notifications = visibleNotifications,
            hasNotificationAccess = hasNotificationAccess,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
            },
            onRequestNotificationAccess = {
                ui.isAllNotificationsDialogOpen = false
                callbacks.onOpenNotificationAccessSettings()
            },
            onOpenNotification = { notif ->
                NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                ui.isAllNotificationsDialogOpen = false
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = handleSnoozeNotification,
            onClearAllClearable = { NotificationHub.clearAllClearable() },
            onCreateRuleFromNotification = { notif ->
                ui.isAllNotificationsDialogOpen = false
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            },
            onOpenNotificationHistory = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.isNotificationHistoryOpen = true
            },
            onOpenNotificationRules = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.isNotificationRulesOpen = true
            },
            onOpenNotificationSettings = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.openSettings(LauncherSettingsSection.NOTIFICATIONS)
            }
        )
    }

    if (ui.isNotificationHistoryOpen) {
        LaunchedEffect(Unit) {
            NotificationHistoryStore.ensureLoadedAsync(context)
        }
        val historyEntries by NotificationHistoryStore.entries.collectAsState()
        NotificationHistoryDialog(
            entries = historyEntries,
            historyEnabled = launcherState.settings.notificationHistoryEnabled,
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.isNotificationHistoryOpen = false },
            onOpenAppPackage = { pkg ->
                val app = appsByKey.values.firstOrNull { it.packageName == pkg }
                if (app != null) {
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                } else {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    } else {
                        callbacks.onShowToast("App not installed")
                    }
                }
            },
            onCreateRuleFromEntry = { entry ->
                ui.isNotificationHistoryOpen = false
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromHistoryEntry = entry)
            },
            onDeleteEntry = { entryId ->
                NotificationHistoryStore.deleteEntry(context, entryId)
            },
            onClearAll = {
                NotificationHistoryStore.clearAll(context)
                callbacks.onShowToast("Notification history cleared")
            },
            onCopiedToast = { msg -> callbacks.onShowToast(msg) }
        )
    }

    if (ui.isLogViewerOpen) {
        LauncherLogViewerDialog(
            verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onClearLogs = callbacks.onClearCrashLog,
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.isLogViewerOpen = false }
        )
    }

    if (ui.isNotificationRulesOpen) {
        NotificationRulesSheetDialog(
            rules = launcherState.notificationRules,
            onDismiss = { ui.isNotificationRulesOpen = false },
            onCreateRule = {
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed()
            },
            onEditRule = { rule ->
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(existingRule = rule)
            },
            onToggleRule = { ruleId, enabled ->
                stateHolder.toggleNotificationRuleEnabled(ruleId, enabled)
            },
            onDeleteRule = { ruleId ->
                stateHolder.deleteNotificationRule(ruleId)
                callbacks.onShowToast("Rule deleted")
            }
        )
    }

    ui.notificationRuleEditorSeed?.let { seed ->
        NotificationRuleEditorSheetDialog(
            seed = seed,
            allApps = ui.allApps,
            activeNotifications = allActiveNotifications,
            onDismiss = { ui.notificationRuleEditorSeed = null },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                ui.notificationRuleEditorSeed = null
                callbacks.onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }

    fun applyPerHubOverrides(
        hub: HomeItem.NotificationCard,
        showNotif: Boolean? = hub.showNotificationsOverride,
        showWc: Boolean? = hub.showWeatherCalendarOverride,
        showAppDrawer: Boolean? = hub.showAppDrawerOverride,
        containerIds: List<String>? = hub.enabledContainerIdsOverride,
        hubWidgetIds: List<String>? = hub.enabledHubWidgetIdsOverride,
        sectionOrder: List<String>? = hub.sectionOrderOverride
    ) {
        stateHolder.updateNotificationCardOverrides(
            itemId = hub.id,
            showNotificationsOverride = showNotif,
            showWeatherCalendarOverride = showWc,
            pinWeatherCalendarOverride = hub.pinWeatherCalendarOverride,
            searchPositionOverride = hub.searchPositionOverride,
            enabledContainerIdsOverride = containerIds,
            enabledHubWidgetIdsOverride = hubWidgetIds,
            pinNotificationsOverride = hub.pinNotificationsOverride,
            showCardHeaderOverride = hub.showCardHeaderOverride,
            hideCardBackgroundOverride = hub.hideCardBackgroundOverride,
            sectionOrderOverride = sectionOrder,
            notificationIncludePackagesOverride = hub.notificationIncludePackagesOverride,
            notificationExcludePackagesOverride = hub.notificationExcludePackagesOverride,
            showAppDrawerOverride = showAppDrawer,
            groupNotificationsOverride = hub.groupNotificationsOverride,
            maxVisibleCountOverride = hub.maxVisibleCountOverride
        )
    }

    if (ui.isNotificationContainersOpen) {
        val allHubCards = remember(launcherState.pages) {
            launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
        }
        val scopedHubCard = ui.notificationContainersTargetCardId
            ?.let { targetId -> allHubCards.firstOrNull { it.id == targetId } }
            ?.takeIf { it.hasCustomOverrides || allHubCards.size > 1 }
        val effShowWc = if (scopedHubCard != null) {
            scopedHubCard.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard
        } else {
            launcherState.settings.showWeatherCalendarCard
        }
        val effShowNotif = if (scopedHubCard != null) {
            scopedHubCard.showNotificationsOverride ?: launcherState.settings.showNotificationsInNotificationCard
        } else {
            launcherState.settings.showNotificationsInNotificationCard
        }
        val effShowAppDrawer = if (scopedHubCard != null) {
            scopedHubCard.showAppDrawerOverride ?: launcherState.settings.showAppDrawerInSmartHub
        } else {
            launcherState.settings.showAppDrawerInSmartHub
        }
        val effPinWc = if (scopedHubCard != null) {
            scopedHubCard.pinWeatherCalendarOverride ?: launcherState.settings.pinWeatherCalendarInNotificationCard
        } else {
            launcherState.settings.pinWeatherCalendarInNotificationCard
        }
        val effPinNotif = if (scopedHubCard != null) {
            scopedHubCard.pinNotificationsOverride ?: launcherState.settings.pinNotificationsInSmartHub
        } else {
            launcherState.settings.pinNotificationsInSmartHub
        }
        val effShowHeader = if (scopedHubCard != null) {
            scopedHubCard.showCardHeaderOverride ?: launcherState.settings.showNotificationCardHeader
        } else {
            launcherState.settings.showNotificationCardHeader
        }
        val effIncludeCount = if (scopedHubCard != null) {
            (scopedHubCard.notificationIncludePackagesOverride ?: launcherState.settings.notificationIncludePackages).size
        } else {
            launcherState.settings.notificationIncludePackages.size
        }
        val effExcludeCount = if (scopedHubCard != null) {
            (scopedHubCard.notificationExcludePackagesOverride ?: launcherState.settings.notificationExcludePackages).size
        } else {
            launcherState.settings.notificationExcludePackages.size
        }
        val effSectionOrder = if (scopedHubCard != null) {
            scopedHubCard.sectionOrderOverride ?: launcherState.settings.smartHubSectionOrder
        } else {
            launcherState.settings.smartHubSectionOrder
        }
        val effEnabledContainerIds = remember(scopedHubCard, launcherState.notificationCardContainers) {
            if (scopedHubCard != null) {
                (scopedHubCard.enabledContainerIdsOverride
                    ?: launcherState.notificationCardContainers.filter { it.enabled }.map { it.id }).toSet()
            } else {
                emptySet()
            }
        }
        val effEnabledHubWidgetIds = remember(scopedHubCard, launcherState.smartHubWidgets) {
            if (scopedHubCard != null) {
                (scopedHubCard.enabledHubWidgetIdsOverride
                    ?: launcherState.smartHubWidgets.filter { it.enabled }.map { it.id }).toSet()
            } else {
                emptySet()
            }
        }
        val displayedContainers = remember(scopedHubCard, launcherState.notificationCardContainers, effEnabledContainerIds) {
            if (scopedHubCard != null) {
                launcherState.notificationCardContainers
                    .filter { it.id in effEnabledContainerIds }
                    .map { it.copy(enabled = true) }
            } else {
                launcherState.notificationCardContainers
            }
        }
        val reusableContainers = remember(scopedHubCard, allHubCards, launcherState.notificationCardContainers, effEnabledContainerIds) {
            if (scopedHubCard != null) {
                launcherState.notificationCardContainers.filter { c ->
                    c.id !in effEnabledContainerIds && allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledContainerIdsOverride?.contains(c.id) ?: c.enabled
                            )
                    }
                }
            } else {
                emptyList()
            }
        }
        val displayedHubWidgets = remember(scopedHubCard, launcherState.smartHubWidgets, effEnabledHubWidgetIds) {
            if (scopedHubCard != null) {
                launcherState.smartHubWidgets
                    .filter { it.id in effEnabledHubWidgetIds }
                    .map { it.copy(enabled = true) }
            } else {
                launcherState.smartHubWidgets
            }
        }
        val reusableHubWidgets = remember(scopedHubCard, allHubCards, launcherState.smartHubWidgets, effEnabledHubWidgetIds) {
            if (scopedHubCard != null) {
                launcherState.smartHubWidgets.filter { hw ->
                    hw.id !in effEnabledHubWidgetIds && allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledHubWidgetIdsOverride?.contains(hw.id) ?: hw.enabled
                            )
                    }
                }
            } else {
                emptyList()
            }
        }

        NotificationCardContainersSheetDialog(
            containers = displayedContainers,
            hubWidgets = displayedHubWidgets,
            sectionOrder = effSectionOrder,
            showWeatherCalendar = effShowWc,
            showNotifications = effShowNotif,
            showAppDrawer = effShowAppDrawer,
            appDrawerHeightDp = launcherState.settings.smartHubAppDrawerHeightDp,
            pinWeatherCalendar = effPinWc,
            pinNotifications = effPinNotif,
            autoCollapseNotifications = launcherState.settings.autoCollapseEmptyNotifications && effShowHeader,
            notificationIncludeCount = effIncludeCount,
            notificationExcludeCount = effExcludeCount,
            sheetTitle = if (scopedHubCard != null) "This Smart Hub's Sections" else "Smart Hub Sections & Widgets",
            sheetSubtitle = if (scopedHubCard != null) {
                "Add, reorder & remove sections for this Smart Hub only"
            } else {
                "Add & reorder built-in widgets, containers & 3rd-party canvases"
            },
            perHubMode = scopedHubCard != null,
            reusableContainers = reusableContainers,
            reusableHubWidgets = reusableHubWidgets,
            onAttachExistingContainer = { cid ->
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledContainerIds + cid).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forContainer(cid)).distinct()
                    }
                    applyPerHubOverrides(scopedHubCard, containerIds = nextIds, sectionOrder = nextOrder)
                }
            },
            onAttachExistingHubWidget = { wid ->
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledHubWidgetIds + wid).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forWidget(wid)).distinct()
                    }
                    applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds, sectionOrder = nextOrder)
                }
            },
            onToggleWeatherCalendar = { show ->
                if (scopedHubCard != null) {
                    applyPerHubOverrides(scopedHubCard, showWc = show)
                } else {
                    stateHolder.setShowWeatherCalendarCard(show)
                }
            },
            onToggleNotifications = { show ->
                if (scopedHubCard != null) {
                    applyPerHubOverrides(scopedHubCard, showNotif = show)
                } else {
                    stateHolder.setShowNotificationsInNotificationCard(show)
                }
            },
            onToggleAppDrawer = { show ->
                if (scopedHubCard != null) {
                    applyPerHubOverrides(scopedHubCard, showAppDrawer = show)
                } else {
                    stateHolder.setShowAppDrawerInSmartHub(show)
                }
            },
            onChangeAppDrawerHeight = { stateHolder.setSmartHubAppDrawerHeightDp(it) },
            onEditWeatherCalendar = { ui.openWeatherCalendarSectionSettings(scopedHubCard?.id) },
            onEditNotifications = { ui.openNotificationsSectionSettings(scopedHubCard?.id) },
            onEditAppDrawer = { ui.openAppDrawerSectionSettings(scopedHubCard?.id) },
            onMoveSection = { token, delta ->
                if (scopedHubCard != null) {
                    val sanitized = SmartHubSectionKeys.sanitizeOrder(
                        rawOrder = effSectionOrder,
                        containerIds = launcherState.notificationCardContainers.map { it.id },
                        widgetIds = launcherState.smartHubWidgets.map { it.id }
                    ).toMutableList()
                    fun isVisibleHere(tok: String): Boolean = when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> effShowWc
                        tok == SmartHubSectionKeys.NOTIFICATIONS -> effShowNotif
                        tok == SmartHubSectionKeys.APP_DRAWER -> effShowAppDrawer
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            SmartHubSectionKeys.containerIdFrom(tok) in effEnabledContainerIds
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            SmartHubSectionKeys.widgetIdFrom(tok) in effEnabledHubWidgetIds
                        else -> false
                    }
                    val idx = sanitized.indexOf(token)
                    if (idx >= 0 && delta != 0) {
                        val step = if (delta < 0) -1 else 1
                        var targetIdx = idx + step
                        while (targetIdx in sanitized.indices && !isVisibleHere(sanitized[targetIdx])) {
                            targetIdx += step
                        }
                        if (targetIdx in sanitized.indices && targetIdx != idx) {
                            val moved = sanitized.removeAt(idx)
                            sanitized.add(targetIdx, moved)
                            applyPerHubOverrides(scopedHubCard, sectionOrder = sanitized)
                        }
                    }
                } else {
                    stateHolder.moveSmartHubSection(token, delta)
                }
            },
            onResetSectionOrder = {
                if (scopedHubCard != null) {
                    applyPerHubOverrides(scopedHubCard, sectionOrder = null)
                    callbacks.onShowToast("Reset section order for this Smart Hub")
                } else {
                    stateHolder.resetSmartHubSectionOrder()
                    callbacks.onShowToast("Smart Hub section order reset")
                }
            },
            onAddDirectWidgetToSmartHub = {
                ui.widgetPickerDestination = WidgetDestination.SmartHubDirectWidgetTarget(
                    targetHubCardId = scopedHubCard?.id
                )
            },
            onCreateSmartHubCanvas = {
                val created = stateHolder.createSmartHubCanvas(enabled = scopedHubCard == null)
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledHubWidgetIds + created.id).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forWidget(created.id)).distinct()
                    }
                    applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds, sectionOrder = nextOrder)
                }
                ui.editingSmartHubWidgetId = "canvas:${created.id}"
                callbacks.onShowToast("Added '${created.title}' Free-Grid Canvas")
            },
            onAddWidgetToHubContainer = { containerId ->
                ui.widgetPickerDestination = WidgetDestination.SmartHubContainerTarget(containerId)
            },
            onAddIconsToHubCanvas = { containerId ->
                ui.pickingCanvasIconsContainerId = containerId
            },
            onUpdateHubWidget = { updated ->
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.smartHubWidgets.firstOrNull { it.id == updated.id }
                    stateHolder.updateSmartHubWidget(
                        updated.copy(enabled = liveGlobal?.enabled ?: updated.enabled)
                    )
                    val wasEnabledHere = updated.id in effEnabledHubWidgetIds
                    if (updated.enabled != wasEnabledHere) {
                        val nextIds = if (updated.enabled) {
                            (effEnabledHubWidgetIds + updated.id).toList()
                        } else {
                            (effEnabledHubWidgetIds - updated.id).toList()
                        }
                        applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds)
                    }
                } else {
                    stateHolder.updateSmartHubWidget(updated)
                }
                callbacks.onShowToast("Updated '${updated.title}'")
            },
            onToggleHubWidget = { id, enabled ->
                if (scopedHubCard != null) {
                    val nextIds = if (enabled) {
                        (effEnabledHubWidgetIds + id).toList()
                    } else {
                        (effEnabledHubWidgetIds - id).toList()
                    }
                    applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds)
                } else {
                    stateHolder.toggleSmartHubWidgetEnabled(id, enabled)
                }
            },
            onDeleteHubWidget = { id ->
                if (ui.editingSmartHubWidgetId?.contains(id) == true) {
                    ui.editingSmartHubWidgetId = null
                }
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.smartHubWidgets.firstOrNull { it.id == id }
                    val usedByOtherHub = allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledHubWidgetIdsOverride?.contains(id)
                                ?: (liveGlobal?.enabled == true)
                            )
                    }
                    applyPerHubOverrides(scopedHubCard, hubWidgetIds = (effEnabledHubWidgetIds - id).toList())
                    if (!usedByOtherHub) {
                        stateHolder.deleteSmartHubWidget(id)
                    }
                    callbacks.onShowToast("Removed canvas from this Smart Hub")
                } else {
                    stateHolder.deleteSmartHubWidget(id)
                    callbacks.onShowToast("Removed widget container from Smart Hub")
                }
            },
            onDeleteHubWidgetSlot = { containerId, slotId ->
                stateHolder.deleteSmartHubWidgetSlot(containerId, slotId)
                callbacks.onShowToast("Removed widget from container")
            },
            onOpenHubWidgetSettings = { appWidgetId ->
                callbacks.onOpenWidgetSettings(appWidgetId)
            },
            onDismiss = {
                ui.isNotificationContainersOpen = false
                ui.notificationContainersTargetCardId = null
            },
            onCreatePreset = { preset ->
                if (scopedHubCard != null) {
                    stateHolder.addOrUpdateNotificationCardContainer(preset.copy(enabled = false))
                    val nextIds = (effEnabledContainerIds + preset.id).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forContainer(preset.id)).distinct()
                    }
                    applyPerHubOverrides(scopedHubCard, containerIds = nextIds, sectionOrder = nextOrder)
                    callbacks.onShowToast("Added '${preset.title}' to this Smart Hub")
                } else {
                    stateHolder.addOrUpdateNotificationCardContainer(preset)
                    callbacks.onShowToast("Added '${preset.title}' container")
                }
            },
            onCreateCustom = {
                ui.editingNotificationContainer = null
                ui.isCreatingNotificationContainer = true
            },
            onEditContainer = { container ->
                ui.isCreatingNotificationContainer = false
                val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == container.id } ?: container
                ui.editingNotificationContainer = if (scopedHubCard != null) {
                    liveGlobal.copy(enabled = container.id in effEnabledContainerIds)
                } else {
                    liveGlobal
                }
            },
            onToggleContainer = { id, enabled ->
                if (scopedHubCard != null) {
                    val nextIds = if (enabled) {
                        (effEnabledContainerIds + id).toList()
                    } else {
                        (effEnabledContainerIds - id).toList()
                    }
                    applyPerHubOverrides(scopedHubCard, containerIds = nextIds)
                } else {
                    stateHolder.toggleNotificationCardContainerEnabled(id, enabled)
                }
            },
            onDeleteContainer = { id ->
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == id }
                    val usedByOtherHub = allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledContainerIdsOverride?.contains(id)
                                ?: (liveGlobal?.enabled == true)
                            )
                    }
                    applyPerHubOverrides(scopedHubCard, containerIds = (effEnabledContainerIds - id).toList())
                    if (!usedByOtherHub) {
                        stateHolder.deleteNotificationCardContainer(id)
                    }
                    callbacks.onShowToast("Removed container from this Smart Hub")
                } else {
                    stateHolder.deleteNotificationCardContainer(id)
                    callbacks.onShowToast("Container deleted")
                }
            }
        )
    }

    val sectionTargetHub = ui.sectionSettingsTargetCardId?.let { targetId ->
        launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .firstOrNull { it.id == targetId }
    }

    if (ui.isEditingWeatherCalendarContainer) {
        SmartHubWeatherCalendarSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = {
                ui.isEditingWeatherCalendarContainer = false
                if (!ui.isEditingNotificationsContainer && !ui.isEditingAppDrawerContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
            pinAtTopOverride = sectionTargetHub?.pinWeatherCalendarOverride,
            onPinAtTopChange = if (sectionTargetHub != null) {
                { pinned ->
                    stateHolder.updateNotificationCardOverrides(
                        itemId = sectionTargetHub.id,
                        showNotificationsOverride = sectionTargetHub.showNotificationsOverride,
                        showWeatherCalendarOverride = sectionTargetHub.showWeatherCalendarOverride,
                        pinWeatherCalendarOverride = pinned,
                        searchPositionOverride = sectionTargetHub.searchPositionOverride,
                        enabledContainerIdsOverride = sectionTargetHub.enabledContainerIdsOverride,
                        enabledHubWidgetIdsOverride = sectionTargetHub.enabledHubWidgetIdsOverride,
                        pinNotificationsOverride = sectionTargetHub.pinNotificationsOverride,
                        showCardHeaderOverride = sectionTargetHub.showCardHeaderOverride,
                        hideCardBackgroundOverride = sectionTargetHub.hideCardBackgroundOverride,
                        sectionOrderOverride = sectionTargetHub.sectionOrderOverride,
                        notificationIncludePackagesOverride = sectionTargetHub.notificationIncludePackagesOverride,
                        notificationExcludePackagesOverride = sectionTargetHub.notificationExcludePackagesOverride,
                        showAppDrawerOverride = sectionTargetHub.showAppDrawerOverride,
                        groupNotificationsOverride = sectionTargetHub.groupNotificationsOverride,
                        maxVisibleCountOverride = sectionTargetHub.maxVisibleCountOverride
                    )
                }
            } else {
                null
            },
            subtitle = if (sectionTargetHub != null) {
                "Configure Weather, Calendar & Pin for this Smart Hub"
            } else {
                "Configure Weather, Calendar & Pin for Smart Hub"
            }
        )
    }

    if (ui.isEditingNotificationsContainer) {
        SmartHubNotificationsSettingsDialog(
            stateHolder = stateHolder,
            allApps = ui.allApps,
            onDismiss = {
                ui.isEditingNotificationsContainer = false
                if (!ui.isEditingWeatherCalendarContainer && !ui.isEditingAppDrawerContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onOpenNotificationHistory = { ui.isNotificationHistoryOpen = true },
            onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
            scopedHubCard = sectionTargetHub,
            onUpdateScopedHubNotifications = if (sectionTargetHub != null) {
                { pinNotif, showHeader, groupByApp, maxVisible, includePkgs, excludePkgs ->
                    stateHolder.updateNotificationCardOverrides(
                        itemId = sectionTargetHub.id,
                        showNotificationsOverride = sectionTargetHub.showNotificationsOverride,
                        showWeatherCalendarOverride = sectionTargetHub.showWeatherCalendarOverride,
                        pinWeatherCalendarOverride = sectionTargetHub.pinWeatherCalendarOverride,
                        searchPositionOverride = sectionTargetHub.searchPositionOverride,
                        enabledContainerIdsOverride = sectionTargetHub.enabledContainerIdsOverride,
                        enabledHubWidgetIdsOverride = sectionTargetHub.enabledHubWidgetIdsOverride,
                        pinNotificationsOverride = pinNotif,
                        showCardHeaderOverride = showHeader,
                        hideCardBackgroundOverride = sectionTargetHub.hideCardBackgroundOverride,
                        sectionOrderOverride = sectionTargetHub.sectionOrderOverride,
                        notificationIncludePackagesOverride = includePkgs,
                        notificationExcludePackagesOverride = excludePkgs,
                        showAppDrawerOverride = sectionTargetHub.showAppDrawerOverride,
                        groupNotificationsOverride = groupByApp,
                        maxVisibleCountOverride = maxVisible
                    )
                }
            } else {
                null
            }
        )
    }

    if (ui.isEditingAppDrawerContainer) {
        SmartHubAppDrawerSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = {
                ui.isEditingAppDrawerContainer = false
                if (!ui.isEditingWeatherCalendarContainer && !ui.isEditingNotificationsContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onOpenAllDrawerSettings = {
                ui.isNotificationContainersOpen = false
                ui.notificationContainersTargetCardId = null
                ui.openSettings(LauncherSettingsSection.APP_DRAWER)
            }
        )
    }

    if (ui.isCreatingNotificationContainer || ui.editingNotificationContainer != null) {
        NotificationCardContainerEditorDialog(
            existing = ui.editingNotificationContainer,
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onDismiss = {
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = null
                if (!ui.isNotificationContainersOpen) {
                    ui.notificationContainersTargetCardId = null
                }
            },
            onSave = { saved ->
                val isNew = ui.isCreatingNotificationContainer && ui.editingNotificationContainer == null
                val allHubCards = launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
                val scopedTargetHub = ui.notificationContainersTargetCardId
                    ?.let { tid -> allHubCards.firstOrNull { it.id == tid } }
                    ?.takeIf { it.hasCustomOverrides || allHubCards.size > 1 }
                if (scopedTargetHub != null) {
                    val baseIds = scopedTargetHub.enabledContainerIdsOverride
                        ?: launcherState.notificationCardContainers.filter { it.enabled }.map { it.id }
                    if (isNew) {
                        stateHolder.addOrUpdateNotificationCardContainer(saved.copy(enabled = false))
                        val nextOrder = scopedTargetHub.sectionOrderOverride?.let { ord ->
                            (ord + SmartHubSectionKeys.forContainer(saved.id)).distinct()
                        }
                        applyPerHubOverrides(
                            scopedTargetHub,
                            containerIds = (baseIds + saved.id).distinct(),
                            sectionOrder = nextOrder
                        )
                    } else {
                        val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == saved.id }
                        stateHolder.addOrUpdateNotificationCardContainer(
                            saved.copy(enabled = liveGlobal?.enabled ?: saved.enabled)
                        )
                        val wasEnabledHere = saved.id in baseIds
                        if (saved.enabled != wasEnabledHere) {
                            val nextIds = if (saved.enabled) {
                                (baseIds + saved.id).distinct()
                            } else {
                                baseIds.filterNot { it == saved.id }
                            }
                            applyPerHubOverrides(scopedTargetHub, containerIds = nextIds)
                        }
                    }
                } else {
                    stateHolder.addOrUpdateNotificationCardContainer(saved)
                }
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = null
                if (!ui.isNotificationContainersOpen) {
                    ui.notificationContainersTargetCardId = null
                }
                callbacks.onShowToast("Saved '${saved.title}'")
            }
        )
    }

    ui.configuringNotificationCardId?.let { cardId ->
        val card = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .firstOrNull { it.id == cardId }
        if (card == null) {
            ui.configuringNotificationCardId = null
        } else {
            NotificationCardHubConfigDialog(
                card = card,
                allContainers = launcherState.notificationCardContainers,
                allHubWidgets = launcherState.smartHubWidgets,
                allApps = ui.allApps,
                iconShape = launcherState.settings.iconShape,
                globalShowNotifications = launcherState.settings.showNotificationsInNotificationCard,
                globalPinNotifications = launcherState.settings.pinNotificationsInSmartHub,
                globalShowCardHeader = launcherState.settings.showNotificationCardHeader,
                globalShowWeatherCalendar = launcherState.settings.showWeatherCalendarCard,
                globalShowAppDrawer = launcherState.settings.showAppDrawerInSmartHub,
                globalPinWeatherCalendar = launcherState.settings.pinWeatherCalendarInNotificationCard,
                globalHideCardBackground = launcherState.settings.hideNotificationCardBackground,
                globalSearchPosition = launcherState.settings.notificationCardSearchPosition,
                globalSectionOrder = launcherState.settings.smartHubSectionOrder,
                globalIncludePackages = launcherState.settings.notificationIncludePackages,
                globalExcludePackages = launcherState.settings.notificationExcludePackages,
                globalGroupByApp = launcherState.settings.groupNotificationsByApp,
                globalMaxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
                onDismiss = { ui.configuringNotificationCardId = null },
                onManageGlobalContainers = { ui.openNotificationContainers(card.id) },
                onSave = { showNotifOv, pinNotifOv, showHeaderOv, showWcOv, pinWcOv, showAppDrawerOv, hideBgOv, searchPosOv, containerIdsOv, hubWidgetIdsOv, sectionOrderOv, includePkgsOv, excludePkgsOv, groupNotifOv, maxVisOv ->
                    stateHolder.updateNotificationCardOverrides(
                        itemId = card.id,
                        showNotificationsOverride = showNotifOv,
                        showWeatherCalendarOverride = showWcOv,
                        pinWeatherCalendarOverride = pinWcOv,
                        searchPositionOverride = searchPosOv,
                        enabledContainerIdsOverride = containerIdsOv,
                        enabledHubWidgetIdsOverride = hubWidgetIdsOv,
                        pinNotificationsOverride = pinNotifOv,
                        showCardHeaderOverride = showHeaderOv,
                        hideCardBackgroundOverride = hideBgOv,
                        sectionOrderOverride = sectionOrderOv,
                        notificationIncludePackagesOverride = includePkgsOv,
                        notificationExcludePackagesOverride = excludePkgsOv,
                        showAppDrawerOverride = showAppDrawerOv,
                        groupNotificationsOverride = groupNotifOv,
                        maxVisibleCountOverride = maxVisOv
                    )
                    ui.configuringNotificationCardId = null
                    callbacks.onShowToast("Updated Smart Hub configuration")
                }
            )
        }
    }

    ui.configuringNotificationsWidgetId?.let { widgetId ->
        val notifWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationsWidget>()
            .firstOrNull { it.id == widgetId }
        if (notifWidget == null) {
            ui.configuringNotificationsWidgetId = null
        } else {
            NotificationsWidgetConfigDialog(
                widget = notifWidget,
                allApps = ui.allApps,
                iconShape = launcherState.settings.iconShape,
                globalShowCardHeader = launcherState.settings.showNotificationCardHeader,
                globalHideCardBackground = launcherState.settings.hideNotificationCardBackground,
                globalGroupByApp = launcherState.settings.groupNotificationsByApp,
                globalMaxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
                globalIncludePackages = launcherState.settings.notificationIncludePackages,
                globalExcludePackages = launcherState.settings.notificationExcludePackages,
                onDismiss = { ui.configuringNotificationsWidgetId = null },
                onSave = { showHeaderOv, hideBgOv, groupOv, maxVisOv, includePkgsOv, excludePkgsOv ->
                    stateHolder.updateNotificationsWidgetOverrides(
                        itemId = notifWidget.id,
                        showCardHeaderOverride = showHeaderOv,
                        hideCardBackgroundOverride = hideBgOv,
                        notificationIncludePackagesOverride = includePkgsOv,
                        notificationExcludePackagesOverride = excludePkgsOv,
                        groupNotificationsOverride = groupOv,
                        maxVisibleCountOverride = maxVisOv
                    )
                    ui.configuringNotificationsWidgetId = null
                    callbacks.onShowToast("Updated Notifications widget")
                }
            )
        }
    }

    ui.configuringAppDrawerWidgetId?.let { widgetId ->
        val drawerWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.AppDrawerWidget>()
            .firstOrNull { it.id == widgetId }
        if (drawerWidget == null) {
            ui.configuringAppDrawerWidgetId = null
        } else {
            AppDrawerWidgetConfigDialog(
                widget = drawerWidget,
                globalLayoutStyle = launcherState.settings.drawerLayoutStyle,
                globalColumns = launcherState.settings.drawerColumns,
                globalSearchBarPosition = launcherState.settings.drawerSearchBarPosition,
                globalShowBottomBar = launcherState.settings.showDrawerBottomBar,
                globalShowSections = launcherState.settings.showDrawerSections,
                globalHiddenSections = launcherState.settings.hiddenDrawerSections,
                globalHideHomeApps = launcherState.settings.hideHomeAppsInDrawer,
                globalAzRailPosition = launcherState.settings.drawerAzRailPosition,
                onDismiss = { ui.configuringAppDrawerWidgetId = null },
                onSave = { layoutStyleOv, columnsOv, searchPosOv, showBottomBarOv, showSectionsOv, hiddenSectionsOv, hideHomeAppsOv, azRailOv ->
                    stateHolder.updateAppDrawerWidgetOverrides(
                        itemId = drawerWidget.id,
                        layoutStyleOverride = layoutStyleOv,
                        columnsOverride = columnsOv,
                        searchBarPositionOverride = searchPosOv,
                        showBottomBarOverride = showBottomBarOv,
                        showSectionsOverride = showSectionsOv,
                        hiddenSectionsOverride = hiddenSectionsOv,
                        hideHomeAppsOverride = hideHomeAppsOv,
                        azRailPositionOverride = azRailOv
                    )
                    ui.configuringAppDrawerWidgetId = null
                    callbacks.onShowToast("Updated App Drawer widget")
                }
            )
        }
    }

    ui.pickingCanvasIconsContainerId?.let { canvasId ->
        val canvasWidget = launcherState.smartHubWidgets.firstOrNull { it.id == canvasId }
        if (canvasWidget == null) {
            ui.pickingCanvasIconsContainerId = null
        } else {
            val placedApps = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("app:") }
                    .mapTo(HashSet()) { it.token.removePrefix("app:") }
            }
            val placedShortcuts = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("shortcut:") }
                    .mapTo(HashSet()) { it.token.removePrefix("shortcut:") }
            }
            val placedContacts = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("contact:") }
                    .mapTo(HashSet()) { it.token.removePrefix("contact:") }
            }
            val placedFolders = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("folder:") }
                    .mapTo(HashSet()) { it.token.removePrefix("folder:") }
            }
            DrawerItemPickerDialog(
                title = "Add icons to '${canvasWidget.title}'",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                notifiedAppKeys = LocalNotifiedAppKeys.current,
                initialName = null,
                editingFolderId = null,
                allowSmartFolders = true,
                alreadyPlacedAppKeys = placedApps,
                alreadyPlacedShortcutIds = placedShortcuts,
                alreadyPlacedContactKeys = placedContacts,
                alreadyPlacedFolderIds = placedFolders,
                alreadyPlacedBadgeText = "In canvas",
                requireNonEmptySelection = true,
                confirmLabel = "Add",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.pickingCanvasIconsContainerId = null },
                onConfirm = { _, selection ->
                    ui.pickingCanvasIconsContainerId = null
                    val added = stateHolder.addIconsToSmartHubCanvas(
                        containerId = canvasId,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        folderIds = selection.folderIds
                    )
                    if (added > 0) {
                        callbacks.onShowToast("Added $added icon${if (added == 1) "" else "s"} to '${canvasWidget.title}'")
                    } else {
                        callbacks.onShowToast("No free space left in '${canvasWidget.title}'")
                    }
                }
            )
        }
    }

    if (ui.isSnoozedQueueOpen) {
        LaunchedEffect(Unit) {
            NotificationSnoozeStore.ensureLoadedAsync(context)
        }
        SnoozedNotificationsSheetDialog(
            entries = NotificationSnoozeStore.entries.toList(),
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.isSnoozedQueueOpen = false },
            onRestoreNow = { entry ->
                val ok = NotificationHub.unsnoozeNow(entry.key)
                NotificationSnoozeStore.removeByKey(entry.key, context)
                callbacks.onShowToast(
                    if (ok) "Restoring '${entry.appName}' notification"
                    else "Removed from snoozed queue"
                )
            },
            onOpenAppPackage = { pkg ->
                val app = appsByKey.values.firstOrNull { it.packageName == pkg }
                if (app != null) {
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                } else {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    }
                }
            },
            onRemoveEntry = { key ->
                NotificationSnoozeStore.removeByKey(key, context)
            }
        )
    }
}

@Composable
private fun LauncherFolderManagementDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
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
private fun LauncherItemPickerDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasContactsPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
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
            maxHeightFraction = 0.72f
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

private fun placeShortcutAtDestination(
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
