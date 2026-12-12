package com.anu.launcher

import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
import android.util.DisplayMetrics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.anu.launcher.ui.components.NotificationCardContainersSheetDialog
import com.anu.launcher.ui.components.SnoozedNotificationsSheetDialog
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.NotificationCardHubConfigDialog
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
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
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
import com.anu.launcher.ui.components.FolderSettingsDialog
import com.anu.launcher.ui.components.PickExistingFolderDialog
import com.anu.launcher.ui.components.HomeBackgroundMenuDialog
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.LegacyShortcutRequest
import com.anu.launcher.ui.components.LauncherBuiltinShortcutOption
import com.anu.launcher.ui.components.LauncherBuiltinWidgetOption
import com.anu.launcher.ui.components.LauncherSettingsDialog
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.NotificationRuleEditorSheetDialog
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.components.NotificationHistoryDialog
import com.anu.launcher.ui.components.NotificationRulesSheetDialog
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.PickFolderForWidgetDialog
import com.anu.launcher.ui.components.RenameFolderDialog
import com.anu.launcher.ui.components.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.ui.components.ShortcutPickerDialog
import com.anu.launcher.ui.components.WeatherConfigDialog
import com.anu.launcher.ui.components.WidgetPickerDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
        visibleNotifications = visibleNotifications,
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
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(pinned)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${pinned.label}' added to App Drawer"
                            else "'${pinned.label}' is already in App Drawer"
                        )
                    }
                }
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
                    BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                        sizePx = 128,
                        iconShape = launcherState.settings.iconShape,
                        reshapeLegacy = launcherState.settings.reshapeLegacyIcons,
                        normalizeSize = launcherState.settings.normalizeIconSizes
                    )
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
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(sc, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${sc.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(sc, dest.folderId)
                        val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${sc.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(sc)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${sc.label}' added to App Drawer"
                            else "'${sc.label}' is already in App Drawer"
                        )
                    }
                }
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
                stateHolder.addHomePageAtLeft()
                if (pagerState.currentPage != 0) {
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
                callbacks.onShowToast("Added page on left")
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
                it is HomeItem.Widget || it is HomeItem.NotificationCard || it is HomeItem.AppDrawerWidget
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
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
                        page.items.filterIsInstance<HomeItem.NotificationCard>().forEach { card ->
                            NotificationUiRuntimeStore.clearCard(context, card.id)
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
        LauncherSettingsDialog(
            settings = launcherState.settings,
            initialExpandedSection = ui.initialSettingsSection,
            notificationRuleCount = launcherState.notificationRules.count { it.enabled },
            notificationCardContainerCount = launcherState.notificationCardContainers.count { it.enabled },
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            onDismiss = {
                ui.isSettingsOpen = false
                ui.initialSettingsSection = null
            },
            onTogglePageIndicator = { stateHolder.setShowPageIndicator(it) },
            onToggleAutoRemoveEmptyPages = { stateHolder.setAutoRemoveEmptyPages(it) },
            onHomeHorizontalMarginChange = { stateHolder.setHomeHorizontalMarginDp(it) },
            onHomeVerticalMarginChange = { stateHolder.setHomeVerticalMarginDp(it) },
            onIconTilePaddingChange = { stateHolder.setIconTilePaddingDp(it) },
            onWidgetPaddingChange = { stateHolder.setWidgetPaddingDp(it) },
            onResetLayoutSpacing = {
                stateHolder.resetLayoutSpacing()
                callbacks.onShowToast("Margins & padding reset to defaults")
            },
            onHideFolderAppsModeChange = { stateHolder.setHideFolderAppsMode(it) },
            onToggleHideHomeAppsInDrawer = { stateHolder.setHideHomeAppsInDrawer(it) },
            onToggleHideFolderAppsInDrawerHighlights = { stateHolder.setHideFolderAppsInDrawerHighlights(it) },
            onToggleShowFolderSections = { stateHolder.setShowFolderSections(it) },
            onFolderColumnsChange = { stateHolder.setFolderColumns(it) },
            onFolderRowsChange = { stateHolder.setFolderRows(it) },
            onFolderSortModeChange = { stateHolder.setFolderSortMode(it) },
            onToggleSubGridPositioning = { stateHolder.setSubGridPositioning(it) },
            onToggleLockLayoutEditing = { locked ->
                stateHolder.setLockLayoutEditing(locked)
                callbacks.onShowToast(
                    if (locked) "Layout editing locked"
                    else "Layout editing unlocked"
                )
            },
            onToggleShowMostUsedFolderInDrawer = { stateHolder.setShowMostUsedFolderInDrawer(it) },
            onToggleShowNotificationsFolderInDrawer = { stateHolder.setShowNotificationsFolderInDrawer(it) },
            onToggleShowDrawerSections = { stateHolder.setShowDrawerSections(it) },
            onReorderDrawerSections = { order -> stateHolder.setDrawerSectionOrder(order) },
            onToggleDrawerSectionVisibility = { section -> stateHolder.toggleDrawerSectionVisibility(section) },
            onResetDrawerSectionOrder = {
                stateHolder.resetDrawerSectionOrder()
                callbacks.onShowToast("Drawer sections reset to default")
            },
            onToggleShowMostUsedFolderSections = { stateHolder.setShowMostUsedFolderSections(it) },
            onToggleMostUsedIncludeApps = { stateHolder.setMostUsedIncludeApps(it) },
            onToggleMostUsedIncludeShortcuts = { stateHolder.setMostUsedIncludeShortcuts(it) },
            onToggleMostUsedIncludeContacts = { stateHolder.setMostUsedIncludeContacts(it) },
            onMostUsedFolderLimitChange = { stateHolder.setMostUsedFolderLimit(it) },
            onToggleRecentSearchIncludeApps = { stateHolder.setRecentSearchIncludeApps(it) },
            onToggleRecentSearchIncludeShortcuts = { stateHolder.setRecentSearchIncludeShortcuts(it) },
            onToggleRecentSearchIncludeContacts = { stateHolder.setRecentSearchIncludeContacts(it) },
            onToggleRecentSearchIncludeFolders = { stateHolder.setRecentSearchIncludeFolders(it) },
            onRecentSearchLimitChange = { stateHolder.setRecentSearchLimit(it) },
            onRecentSearchStyleChange = { stateHolder.setRecentSearchStyle(it) },
            onRecentSearchCornerRadiusChange = { stateHolder.setRecentSearchCornerRadiusDp(it) },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recent searches cleared")
            },
            onResetMostUsedHistory = {
                stateHolder.clearAppLaunchCounts()
                callbacks.onShowToast("Most-used history cleared")
            },
            onIconSizePercentChange = { stateHolder.setIconSizePercent(it) },
            onIconLabelSizeSpChange = { stateHolder.setIconLabelSizeSp(it) },
            onToggleShowIconLabelBackground = { stateHolder.setShowIconLabelBackground(it) },
            onIconShapeChange = { stateHolder.setIconShape(it) },
            onToggleNormalizeIconSizes = { stateHolder.setNormalizeIconSizes(it) },
            onToggleReshapeLegacyIcons = { stateHolder.setReshapeLegacyIcons(it) },
            onToggleTransparentStatusBar = { stateHolder.setTransparentStatusBar(it) },
            onToggleTransparentNavigationBar = { stateHolder.setTransparentNavigationBar(it) },
            onThemeModeChange = { stateHolder.setThemeMode(it) },
            onWallpaperThemeVariantChange = { stateHolder.setWallpaperThemeVariant(it) },
            onWallpaperColorSourceChange = { stateHolder.setWallpaperColorSource(it) },
            onThemeAccentChange = { stateHolder.setThemeAccent(it) },
            onSurfaceOpacityChange = { stateHolder.setSurfaceOpacityPercent(it) },
            onGlassBlurRadiusChange = { stateHolder.setGlassBlurRadiusDp(it) },
            onToggleShowWidgetBorders = { stateHolder.setShowWidgetBorders(it) },
            onToggleShowNotificationsInCard = { stateHolder.setShowNotificationsInNotificationCard(it) },
            onToggleShowWeatherCalendarCard = { stateHolder.setShowWeatherCalendarCard(it) },
            onTogglePinWeatherCalendarInCard = { stateHolder.setPinWeatherCalendarInNotificationCard(it) },
            onToggleShowNotificationBadges = { stateHolder.setShowNotificationBadges(it) },
            onToggleOpenNotificationDialogOnAppTap = { stateHolder.setOpenNotificationDialogOnAppTap(it) },
            onToggleHideOngoingNotifications = { stateHolder.setHideOngoingNotifications(it) },
            onToggleNotificationDynamicHeight = { stateHolder.setNotificationDynamicHeight(it) },
            onToggleNotificationPushContentBelow = { stateHolder.setNotificationPushContentBelow(it) },
            onNotificationMaxHeightChange = { stateHolder.setNotificationMaxHeightDp(it) },
            onNotificationSwipeLeftActionChange = { stateHolder.setNotificationSwipeLeftAction(it) },
            onNotificationSwipeRightActionChange = { stateHolder.setNotificationSwipeRightAction(it) },
            onNotificationSnoozeMinutesChange = { stateHolder.setNotificationSnoozeMinutes(it) },
            onSetNotificationCloseButtonMode = { show, onLeft ->
                stateHolder.setNotificationCloseButtonMode(show, onLeft)
            },
            onNotificationCornerRadiusChange = { stateHolder.setNotificationCornerRadiusDp(it) },
            onNotificationTextScaleChange = { stateHolder.setNotificationTextScalePercent(it) },
            onNotificationItemSpacingChange = { stateHolder.setNotificationItemSpacingDp(it) },
            onNotificationCardPaddingChange = { stateHolder.setNotificationCardPaddingDp(it) },
            onToggleShowNotificationCardHeader = { stateHolder.setShowNotificationCardHeader(it) },
            onNotificationMaxVisibleCountChange = { stateHolder.setNotificationMaxVisibleCount(it) },
            onToggleAutoCollapseEmptyNotifications = { stateHolder.setAutoCollapseEmptyNotifications(it) },
            onToggleGroupNotificationsByApp = { stateHolder.setGroupNotificationsByApp(it) },
            onToggleNotificationHistoryEnabled = { stateHolder.setNotificationHistoryEnabled(it) },
            onNotificationHistoryLimitChange = { limit ->
                stateHolder.setNotificationHistoryLimit(limit)
                NotificationHistoryStore.trimToLimit(context, limit)
            },
            onOpenNotificationHistory = { ui.isNotificationHistoryOpen = true },
            onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
            onOpenNotificationCardContainers = { ui.isNotificationContainersOpen = true },
            onNotificationCardSearchPositionChange = { pos -> stateHolder.setNotificationCardSearchPosition(pos) },
            onToggleShowWeatherInNotificationCard = { stateHolder.setShowWeatherInNotificationCard(it) },
            onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
            onToggleShowCalendarInNotificationCard = { stateHolder.setShowCalendarInNotificationCard(it) },
            onCalendarEventCountChange = { stateHolder.setCalendarEventCount(it) },
            homePages = launcherState.pages,
            primaryPageIndex = launcherState.safePrimaryPageIndex,
            onTogglePageVerticalScroll = { idx, enabled -> stateHolder.setPageVerticalScrollEnabled(idx, enabled) },
            onHomeGridSizeChange = { cols, rows -> stateHolder.setHomeGridSize(cols, rows) },
            onDrawerColumnsChange = { cols -> stateHolder.setDrawerColumns(cols) },
            onDrawerHeightPercentChange = { pct -> stateHolder.setDrawerHeightPercent(pct) },
            onToggleDrawerScrollToExpandHeight = { enabled -> stateHolder.setDrawerScrollToExpandHeight(enabled) },
            onDrawerScrollModeChange = { mode -> stateHolder.setDrawerScrollMode(mode) },
            onDrawerSearchBarPositionChange = { pos -> stateHolder.setDrawerSearchBarPosition(pos) },
            onDrawerAzRailPositionChange = { pos -> stateHolder.setDrawerAzRailPosition(pos) },
            onDrawerAzPadPositionChange = { pos -> stateHolder.setDrawerAzPadPosition(pos) },
            onDrawerAzPadWidthPercentChange = { pct -> stateHolder.setDrawerAzPadWidthPercent(pct) },
            onToggleDrawerAzPadDimBackground = { dim -> stateHolder.setDrawerAzPadDimBackground(dim) },
            onDrawerScrollTopPositionChange = { pos -> stateHolder.setDrawerScrollTopPosition(pos) },
            onToggleResetDrawerSortOnBack = { stateHolder.setResetDrawerSortOnBack(it) },
            pinnedDrawerItemCount = launcherState.orderedPinnedDrawerItemTokens().size,
            onOpenReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onDoubleTapHomeActionChange = { action -> stateHolder.setDoubleTapHomeAction(action) },
            onSwipeUpHomeActionChange = { action -> stateHolder.setSwipeUpHomeAction(action) },
            onSwipeDownHomeActionChange = { action -> stateHolder.setSwipeDownHomeAction(action) },
            onToggleDrawerSwipeDownToClose = { enabled -> stateHolder.setDrawerSwipeDownToClose(enabled) },
            onResetGestures = {
                stateHolder.resetGesturesToDefaults()
                callbacks.onShowToast("Gestures reset to defaults")
            },
            onOpenNotificationAccessSettings = callbacks.onOpenNotificationAccessSettings,
            onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onBackupLayout = callbacks.onBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onExportErrorLogs = callbacks.onExportErrorLogs,
            onClearCrashLog = callbacks.onClearCrashLog,
            onOpenDefaultHomeSettings = callbacks.onOpenDefaultHomeSettings,
            onRestartLauncher = callbacks.onRestartLauncher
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

    if (ui.isWeatherConfigOpen) {
        WeatherConfigDialog(
            currentApiKey = launcherState.settings.weatherApiKey,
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
            onSave = { key, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset ->
                stateHolder.setWeatherConfig(
                    apiKey = key,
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
            onSnoozeNotification = { key, mins ->
                val targetNotif = allActiveNotifications.firstOrNull { it.key == key }
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    if (targetNotif != null) {
                        NotificationSnoozeStore.recordSnooze(targetNotif, mins)
                    }
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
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
                ui.isAllNotificationsDialogOpen = false
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = { key, mins ->
                val targetNotif = allActiveNotifications.firstOrNull { it.key == key }
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    if (targetNotif != null) {
                        NotificationSnoozeStore.recordSnooze(targetNotif, mins)
                    }
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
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
        NotificationHistoryStore.ensureLoaded(context)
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

    if (ui.isNotificationContainersOpen) {
        NotificationCardContainersSheetDialog(
            containers = launcherState.notificationCardContainers,
            onDismiss = { ui.isNotificationContainersOpen = false },
            onCreatePreset = { preset ->
                stateHolder.addOrUpdateNotificationCardContainer(preset)
                callbacks.onShowToast("Added '${preset.title}' container")
            },
            onCreateCustom = {
                ui.editingNotificationContainer = null
                ui.isCreatingNotificationContainer = true
            },
            onEditContainer = { container ->
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = container
            },
            onToggleContainer = { id, enabled ->
                stateHolder.toggleNotificationCardContainerEnabled(id, enabled)
            },
            onMoveContainer = { id, delta ->
                stateHolder.moveNotificationCardContainer(id, delta)
            },
            onDeleteContainer = { id ->
                stateHolder.deleteNotificationCardContainer(id)
                callbacks.onShowToast("Container deleted")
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
            },
            onSave = { saved ->
                stateHolder.addOrUpdateNotificationCardContainer(saved)
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = null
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
                globalShowNotifications = launcherState.settings.showNotificationsInNotificationCard,
                globalShowWeatherCalendar = launcherState.settings.showWeatherCalendarCard,
                globalPinWeatherCalendar = launcherState.settings.pinWeatherCalendarInNotificationCard,
                globalSearchPosition = launcherState.settings.notificationCardSearchPosition,
                onDismiss = { ui.configuringNotificationCardId = null },
                onManageGlobalContainers = { ui.isNotificationContainersOpen = true },
                onSave = { showNotifOv, showWcOv, pinWcOv, searchPosOv, containerIdsOv ->
                    stateHolder.updateNotificationCardOverrides(
                        itemId = card.id,
                        showNotificationsOverride = showNotifOv,
                        showWeatherCalendarOverride = showWcOv,
                        pinWeatherCalendarOverride = pinWcOv,
                        searchPositionOverride = searchPosOv,
                        enabledContainerIdsOverride = containerIdsOv
                    )
                    ui.configuringNotificationCardId = null
                    callbacks.onShowToast("Updated widget configuration")
                }
            )
        }
    }

    if (ui.isSnoozedQueueOpen) {
        SnoozedNotificationsSheetDialog(
            entries = NotificationSnoozeStore.entries.toList(),
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.isSnoozedQueueOpen = false },
            onRestoreNow = { entry ->
                val ok = NotificationHub.snooze(entry.key, 100L)
                NotificationSnoozeStore.removeByKey(entry.key)
                NotificationHub.refresh()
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
                NotificationSnoozeStore.removeByKey(key)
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
    visibleNotifications: List<ActiveNotificationItem>,
    currentPageIndex: Int,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state
    val notifiedAppKeys = remember(visibleNotifications, ui.allApps) {
        if (visibleNotifications.isEmpty()) {
            emptyList()
        } else {
            val latestByPkg = HashMap<String, Long>()
            visibleNotifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            ui.allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
                .map { it.key }
        }
    }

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
            is WidgetDestination.RebindHomeWidget -> "Restore Widget"
            is WidgetDestination.RebindFolderWidget -> "Restore Folder Widget"
        }
        val builtInWidgets = if (dest is WidgetDestination.HomePageTarget) {
            listOf(
                LauncherBuiltinWidgetOption(
                    id = "launcher_notification_card",
                    label = "Notifications, Weather & Calendar",
                    subtitle = "4×2 cells • Live notifications, weather & calendar",
                    iconRes = R.drawable.ic_notifications,
                    searchKeywords = "notification notifications weather calendar media card",
                    onSelect = {
                        ui.widgetPickerDestination = null
                        stateHolder.addNotificationCardToHome(dest.pageIndex)
                        callbacks.onShowToast("Notification widget added")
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
        }
        val builtInShortcuts = listOf(
            LauncherBuiltinShortcutOption(
                id = "launcher_all_notifications",
                label = "All Notifications",
                subtitle = "Show all active notifications in preview dialog",
                iconRes = R.drawable.ic_notifications,
                searchKeywords = "notification notifications all preview inbox alerts unread",
                onSelect = {
                    ui.shortcutPickerDestination = null
                    val notifSc = LauncherBuiltinShortcuts.allNotificationsShortcut()
                    when (dest) {
                        is PinDestination.HomePageTarget -> {
                            stateHolder.addPinnedShortcutToHome(notifSc, dest.pageIndex)
                            callbacks.onShowToast("Notifications shortcut added to Page ${dest.pageIndex + 1}")
                        }
                        is PinDestination.FolderTarget -> {
                            stateHolder.addPinnedShortcutToFolder(notifSc, dest.folderId)
                            val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Notifications shortcut added to $fName")
                        }
                        PinDestination.DrawerTarget -> {
                            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(notifSc)
                            ui.emitPickerAutoSelect("shortcut:$scId")
                            callbacks.onShowToast(
                                if (added) "Notifications shortcut added to App Drawer"
                                else "Notifications shortcut is already in App Drawer"
                            )
                        }
                    }
                }
            ),
            LauncherBuiltinShortcutOption(
                id = "launcher_notification_history",
                label = "Notification History",
                subtitle = "Search and review past notifications",
                iconRes = R.drawable.ic_history,
                searchKeywords = "notification history log past dismissed alerts",
                onSelect = {
                    ui.shortcutPickerDestination = null
                    val histSc = LauncherBuiltinShortcuts.notificationHistoryShortcut()
                    when (dest) {
                        is PinDestination.HomePageTarget -> {
                            stateHolder.addPinnedShortcutToHome(histSc, dest.pageIndex)
                            callbacks.onShowToast("Notification History shortcut added to Page ${dest.pageIndex + 1}")
                        }
                        is PinDestination.FolderTarget -> {
                            stateHolder.addPinnedShortcutToFolder(histSc, dest.folderId)
                            val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Notification History shortcut added to $fName")
                        }
                        PinDestination.DrawerTarget -> {
                            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(histSc)
                            ui.emitPickerAutoSelect("shortcut:$scId")
                            callbacks.onShowToast(
                                if (added) "Notification History shortcut added to App Drawer"
                                else "Notification History shortcut is already in App Drawer"
                            )
                        }
                    }
                }
            ),
            LauncherBuiltinShortcutOption(
                id = "launcher_lock_screen",
                label = "Lock Screen",
                subtitle = "Lock device screen with one tap",
                iconRes = R.drawable.ic_lock,
                searchKeywords = "lock screen sleep power",
                onSelect = {
                    ui.shortcutPickerDestination = null
                    val lockSc = LauncherBuiltinShortcuts.lockScreenShortcut()
                    when (dest) {
                        is PinDestination.HomePageTarget -> {
                            stateHolder.addPinnedShortcutToHome(lockSc, dest.pageIndex)
                            callbacks.onShowToast("Lock Screen shortcut added to Page ${dest.pageIndex + 1}")
                        }
                        is PinDestination.FolderTarget -> {
                            stateHolder.addPinnedShortcutToFolder(lockSc, dest.folderId)
                            val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Lock Screen shortcut added to $fName")
                        }
                        PinDestination.DrawerTarget -> {
                            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(lockSc)
                            ui.emitPickerAutoSelect("shortcut:$scId")
                            callbacks.onShowToast(
                                if (added) "Lock Screen shortcut added to App Drawer"
                                else "Lock Screen shortcut is already in App Drawer"
                            )
                        }
                    }
                }
            )
        )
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
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(pinned)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${pinned.label}' added to App Drawer"
                            else "'${pinned.label}' is already in App Drawer"
                        )
                    }
                }
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                ui.shortcutPickerDestination = null
                callbacks.onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    ui.contactPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Contact to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Contact to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Contact to App Drawer"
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
                }
            }
        )
    }
}
