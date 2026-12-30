package com.anu.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.DockAzPadSlice
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.feature.drawer.DrawerAzPadCell
import com.anu.launcher.feature.drawer.buildAzPadGridRowsFromLabels
import com.anu.launcher.data.recordFolderOpen
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.feature.home.BuiltinWidgetBridge
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore
import com.anu.launcher.feature.home.ItemsWidgetTile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ShortcutLaunchResult
import com.anu.launcher.data.recordShortcutLaunch
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.core.ui.NotificationBadgeInfo
import com.anu.launcher.feature.notifications.NotificationWidgetBehavior
import com.anu.launcher.data.NotificationSnoozeStore
import com.anu.launcher.feature.notifications.computeNotifiedAppKeys
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactDefaultActionType
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.model.AppProfileType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.DragPayload

@Composable
internal fun LauncherBackHandler(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope
) {
    BackHandler(enabled = true) {
        val launcherState = stateHolder.state
        val currentPage = launcherState.pages.getOrNull(pagerState.currentPage)
        val closeFullDrawerSearchOverlayAction = ui.layout.fullDrawerSearchOverlayCloser
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val scrolledFullDrawerAction = ui.layout.fullDrawerScrollController
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val currentPageCardIds = buildSet {
            currentPage?.items?.filterIsInstance<HomeItem.BuiltinWidget>()?.forEach { add(it.id) }
            launcherState.pages.forEach { page ->
                page.items.forEach { item ->
                    if (item is HomeItem.BuiltinWidget && item.pinMode == com.anu.launcher.model.HomeItemPinMode.ALL_PAGES) {
                        add(item.id)
                    }
                }
            }
        }
        val embeddedDrawerBackAction = currentPageCardIds.firstNotNullOfOrNull { cardId ->
            val handler = ui.layout.embeddedDrawerBackHandlers[cardId]
            if (handler != null && handler.first()) handler.second else null
        }
        val hasExpandedAutoCollapseOnPage = launcherState.settings.collapseAutoCollapseWidgetsOnBack &&
            currentPageCardIds.isNotEmpty() &&
            NotificationUiRuntimeStore.hasExpandedAutoCollapseSections(currentPageCardIds)
        val scrolledWidgetAction = currentPageCardIds.firstNotNullOfOrNull { cardId ->
            val controller = ui.layout.widgetScrollControllers[cardId]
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
            embeddedDrawerBackAction != null -> embeddedDrawerBackAction()
            hasExpandedAutoCollapseOnPage -> {
                NotificationUiRuntimeStore.collapseAllAutoCollapseSections(currentPageCardIds)
            }
            scrolledWidgetAction != null -> scrolledWidgetAction()
            scrolledVerticalPageAction != null -> scrolledVerticalPageAction()
            ui.highlightWidgetBorders -> ui.highlightWidgetBorders = false
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch {
                pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
            }
        }
    }
}

@Composable
internal fun rememberBuiltinWidgetBridge(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    notifiedAppKeys: List<String>,
    onLaunchApp: (AppInfo) -> Unit,
    onExecutePinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    resolveDragThresholdPx: (DragPayload) -> Float,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
): BuiltinWidgetBridge {
    val widgetBridgeSlice = stateHolder.builtinWidgetBridgeSlice
    val nonUsageState = stateHolder.nonUsageStateSlice
    val latestOnLaunchApp by rememberUpdatedState(onLaunchApp)
    val latestOnExecutePinnedShortcut by rememberUpdatedState(onExecutePinnedShortcut)
    val latestOnOpenContact by rememberUpdatedState(onOpenContact)
    val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    return remember(
        widgetBridgeSlice,
        nonUsageState,
        ui.allApps,
        appsByKey,
        appIconByPackage,
        ui.shortcutIcons,
        ui.cachedContactPhotos,
        notifiedAppKeys
    ) {
        BuiltinWidgetBridge(
            launcherState = nonUsageState,
            liveStateProvider = { stateHolder.state },
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifiedAppKeys = notifiedAppKeys,
            homeScreenPlacedItems = widgetBridgeSlice.homeScreenPlacedItems,
            onLaunchApp = { app -> latestOnLaunchApp(app) },
            onLaunchShortcut = { sc -> latestOnExecutePinnedShortcut(sc) },
            onOpenContact = { contact -> latestOnOpenContact(contact) },
            onOpenFolder = { folder, anchor ->
                stateHolder.recordFolderOpen(folder.id)
                val folderLoc = if (stateHolder.state.isFolderInDrawer(folder.id)) FolderLocation.DRAWER else FolderLocation.HOME
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = folderLoc,
                    anchorRect = anchor,
                    touchPosition = ui.layout.lastTouchRootPos
                )
            },
            onLongPressTile = { tile, anchor, folderId ->
                val live = stateHolder.state
                val userFolderId = folderId?.takeIf { it in live.folders }
                when (tile) {
                    is ItemsWidgetTile.AppTile -> {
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
                    is ItemsWidgetTile.ShortcutTile -> {
                        val inDrawer = live.isShortcutInDrawer(tile.shortcut.id)
                        ui.activeContextMenu = ContextMenuTarget.Shortcut(
                            PinnedShortcutMenuTarget(
                                shortcutId = tile.shortcut.id,
                                homeItemId = null,
                                folderId = userFolderId,
                                isInDrawer = userFolderId == null && inDrawer,
                                isFrequentOnly = userFolderId == null && !inDrawer,
                                anchorRect = anchor
                            )
                        )
                    }
                    is ItemsWidgetTile.ContactTile -> {
                        val inDrawer = live.isContactInDrawer(tile.contact.lookupKey)
                        ui.activeContextMenu = ContextMenuTarget.Contact(
                            ContactMenuTarget(
                                contact = tile.contact,
                                homeItemId = null,
                                folderId = userFolderId,
                                isInDrawer = userFolderId == null && inDrawer,
                                isFrequentOnly = folderId == null && !inDrawer && live.hasActiveUsage(UsageKeys.forContact(tile.contact.lookupKey)),
                                anchorRect = anchor
                            )
                        )
                    }
                    is ItemsWidgetTile.FolderTile -> {
                        val locId = folderId ?: tile.folder.id
                        val folderLoc = if (live.isFolderInDrawer(locId)) FolderLocation.DRAWER else FolderLocation.HOME
                        ui.activeContextMenu = ContextMenuTarget.Folder(
                            FolderContextTarget(
                                folderId = tile.folder.id,
                                location = folderLoc,
                                anchorRect = anchor,
                                parentFolderId = userFolderId
                            )
                        )
                    }
                }
            },
        getHoveredFolderId = { ui.layout.hoveredFolderDropId },
        onRegisterFolderBounds = { key, folderId, rect ->
            ui.layout.widgetFolderBounds[key] = folderId to rect
        },
        onUnregisterFolderBounds = { key ->
            ui.layout.widgetFolderBounds.remove(key)
        },
        onStartDrag = { payload, startPos ->
            val locked = stateHolder.state.settings.lockLayoutEditing
            val rootStart = ui.layout.lastTouchRootPos ?: startPos
            if (!locked) {
                ui.resizingWidgetId = null
                ui.activeDrag = ActiveDrag(
                    payload = payload,
                    currentPosition = rootStart,
                    startPosition = rootStart,
                    promotedToHome = true,
                    dragThresholdPx = latestResolveDragThresholdPx(payload)
                )
            }
            ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, rootStart)
        },
        onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) }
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
    stateHolder: LauncherStateHolder,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    callbacks: LauncherActivityCallbacks
): LauncherActionHandlers {
    val context = LocalContext.current
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val executeLauncherAction: (LauncherActionType) -> Unit = remember(ui, context, callbacks) {
        { action ->
            when (action) {
                LauncherActionType.LOCK_SCREEN -> callbacks.onLockScreen()
                LauncherActionType.PULL_NOTIFICATIONS -> callbacks.onPullNotifications()
                LauncherActionType.PULL_STATUS_BAR -> callbacks.onPullStatusBar()
                LauncherActionType.RECENTS -> callbacks.onOpenRecents()
                LauncherActionType.APP_DRAWER -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.drawerSearchQuery = ""
                    ui.drawerAzFilterLetter = null
                    ui.drawerFilterMode = DrawerFilterMode.ALL
                    ui.drawerAutoFocusSearch = false
                    ui.isDrawerOpen = true
                }
                LauncherActionType.SEARCH -> {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.drawerSearchQuery = ""
                    ui.drawerAzFilterLetter = null
                    ui.drawerFilterMode = DrawerFilterMode.ALL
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
                    LauncherSettingsActivity.launch(context)
                }
                LauncherActionType.LOCK_ALL_APPS -> {
                    AppLockSessionStore.lockAllNow()
                    if (ui.drawerFilterMode == DrawerFilterMode.HIDDEN) {
                        ui.drawerFilterMode = DrawerFilterMode.ALL
                    }
                    callbacks.onShowToast("Re-locked all protected apps & hidden vault")
                }
            }
        }
    }

    val executePinnedShortcut: (PinnedShortcut) -> Unit = remember(ui, stateHolder, callbacks, executeLauncherAction) {
        { sc ->
            val action = LauncherBuiltinShortcuts.resolveAction(sc)
            when {
                LauncherBuiltinShortcuts.isPopupWidget(sc) -> {
                    stateHolder.recordShortcutLaunch(sc.id)
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    ui.activePopupWidgetShortcutId = sc.id
                }
                action != null -> {
                    stateHolder.recordShortcutLaunch(sc.id)
                    executeLauncherAction(action)
                }
                LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                    stateHolder.recordShortcutLaunch(sc.id)
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    ui.openDialog(LauncherDialog.NotificationHistory)
                }
                else -> {
                    val resolvedPkg = sc.packageName.ifBlank {
                        sc.intentUri?.let { uriStr ->
                            runCatching {
                                val parsed = android.content.Intent.parseUri(
                                    uriStr,
                                    android.content.Intent.URI_INTENT_SCHEME
                                )
                                parsed.component?.packageName
                                    ?: parsed.`package`
                                    ?: context.packageManager.resolveActivity(parsed, 0)?.activityInfo?.packageName
                            }.getOrNull()
                        }.orEmpty()
                    }
                    stateHolder.runWithPackageUnlock(
                        packageName = resolvedPkg,
                        title = "Unlock ${sc.label}",
                        subtitle = "Verify identity to open ${sc.label}",
                        callbacks = callbacks
                    ) {
                        val result = AppRepository.launchPinnedShortcutDetailed(context, sc)
                        when (result) {
                            ShortcutLaunchResult.Success -> {
                                stateHolder.recordShortcutLaunch(sc.id)
                            }
                            ShortcutLaunchResult.ShortcutMissing,
                            is ShortcutLaunchResult.ShortcutDisabled,
                            is ShortcutLaunchResult.AppNotInstalled -> {
                                val parentApp = latestAppsByKey.values.firstOrNull {
                                    it.packageName == sc.packageName &&
                                        (sc.userSerialNumber < 0L || it.userSerialNumber == sc.userSerialNumber)
                                } ?: latestAppsByKey.values.firstOrNull { it.packageName == sc.packageName }
                                val appLabel = parentApp?.label ?: sc.packageName.ifBlank { "the app" }
                                val (dialogTitle, dialogMsg, canOpenApp) = when (result) {
                                    is ShortcutLaunchResult.AppNotInstalled -> Triple(
                                        "App not installed",
                                        "'${sc.label}' can't be opened because its app is no longer installed on this device.",
                                        false
                                    )
                                    is ShortcutLaunchResult.ShortcutDisabled -> Triple(
                                        "Shortcut unavailable",
                                        result.disabledMessage?.takeIf { it.isNotBlank() }
                                            ?: "$appLabel disabled or expired this shortcut. Open $appLabel to re-pin it, or remove this shortcut.",
                                        parentApp != null
                                    )
                                    else -> Triple(
                                        "Shortcut unavailable",
                                        "$appLabel removed or expired this shortcut (or Android cleared it after a restore/reinstall), so it can no longer be started. Open $appLabel to re-pin it, or remove this shortcut.",
                                        parentApp != null
                                    )
                                }
                                ui.openDialog(
                                    LauncherDialog.UnavailableShortcut(
                                        shortcutId = sc.id,
                                        title = dialogTitle,
                                        message = dialogMsg,
                                        canOpenParentApp = canOpenApp
                                    )
                                )
                            }
                            else -> {
                                callbacks.onShowToast(result.userMessage())
                            }
                        }
                    }
                }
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
                            ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.drawerSearchQuery = ""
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
    val notificationWidgetBehavior: NotificationWidgetBehavior,
    val notificationBadgesByPackage: Map<String, NotificationBadgeInfo>
)

@Composable
internal fun rememberLauncherNotificationUiState(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    isActivityStarted: Boolean,
    resumeTick: Int,
    systemTimeChangeTick: Int = 0,
    homeSwipeUpCallback: (() -> Unit)?,
    homeSwipeDownCallback: (() -> Unit)?,
    callbacks: LauncherActivityCallbacks
): LauncherNotificationUiState {
    val context = LocalContext.current
    val appCtx = remember(context) { context.applicationContext }
    val notifSlice = stateHolder.notificationUiSlice
    val notifMonitoringEnabled = stateHolder.notificationConfigSlice.monitoringEnabled

    val activeNotifications by NotificationHub.notifications.collectAsStateWithLifecycle()
    val snoozedEntries by NotificationSnoozeStore.entriesFlow.collectAsStateWithLifecycle()
    val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
    val activeNotificationKeys = remember(activeNotifications) {
        activeNotifications.mapTo(HashSet(activeNotifications.size)) { it.key }
    }
    LaunchedEffect(activeNotificationKeys, notifMonitoringEnabled) {
        if (!notifMonitoringEnabled && activeNotificationKeys.isEmpty()) return@LaunchedEffect
        NotificationSnoozeStore.ensureLoadedAsync(appCtx)
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = activeNotificationKeys,
            context = appCtx
        )
    }

    val shouldRunSnoozeScheduler = isActivityStarted && (notifMonitoringEnabled || snoozedEntries.isNotEmpty())
    DisposableEffect(shouldRunSnoozeScheduler, appCtx) {
        if (shouldRunSnoozeScheduler) {
            NotificationSnoozeStore.setExpirySchedulerActive(
                active = true,
                context = appCtx,
                activeKeysProvider = { NotificationHub.notifications.value.mapTo(HashSet()) { it.key } }
            )
        } else {
            NotificationSnoozeStore.setExpirySchedulerActive(active = false)
        }
        onDispose {
            NotificationSnoozeStore.setExpirySchedulerActive(active = false)
        }
    }

    LaunchedEffect(isActivityStarted, appLockSessionTick) {
        if (!isActivityStarted) return@LaunchedEffect
        AppLockSessionStore.pruneExpiredSessions()
        val waitMs = AppLockSessionStore.nextExpiryDelayMillis() ?: return@LaunchedEffect
        delay(waitMs + 100L)
        if (isActivityStarted) {
            AppLockSessionStore.pruneExpiredSessions()
        }
    }

    var ruleTimeWindowTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActivityStarted, notifSlice.notificationRules, ruleTimeWindowTick, systemTimeChangeTick) {
        if (!isActivityStarted) return@LaunchedEffect
        val waitMs = NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(notifSlice.notificationRules)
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
        notifSlice.hideOngoingNotifications,
        notifSlice.redactLockedAppNotifications,
        notifSlice.appLockTimeoutSeconds,
        notifSlice.lockedAppKeys,
        notifSlice.notificationRules,
        ruleTimeWindowTick,
        systemTimeChangeTick,
        appLockSessionTick
    ) {
        val profileFiltered = if (isPrivateSpaceLocked) {
            activeNotifications.filterNot { it.profileType == AppProfileType.PRIVATE }
        } else {
            activeNotifications
        }
        val decorated = if (notifSlice.notificationRules.isEmpty()) {
            profileFiltered
        } else {
            val nowMs = System.currentTimeMillis()
            profileFiltered.map { notif ->
                val eval = NotificationRuleEngine.evaluateDisplay(
                    notification = notif,
                    rules = notifSlice.notificationRules,
                    nowMillis = nowMs
                )
                notif.copy(
                    isRulePinned = eval.isPinned,
                    ruleHighlightColorArgb = eval.highlightColorArgb,
                    isRuleForceIncluded = eval.forceIncludeInCard
                )
            }
        }
        val filtered = if (notifSlice.hideOngoingNotifications) {
            decorated.filter {
                it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
            }
        } else {
            decorated
        }
        val shouldRedact = notifSlice.redactLockedAppNotifications &&
            notifSlice.lockedAppKeys.isNotEmpty()
        val privacySafe = if (!shouldRedact) {
            filtered
        } else {
            filtered.map { notif ->
                if (notifSlice.shouldRedactPackageNotification(notif.packageName)) {
                    notif.redactedForLockedApp()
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

    val notificationWidgetBehavior = remember(
        notifSlice,
        hasHomeSwipeUp,
        hasHomeSwipeDown,
        snoozedEntries.size
    ) {
        NotificationWidgetBehavior(
            includePackages = notifSlice.notificationIncludePackages,
            excludePackages = notifSlice.notificationExcludePackages,
            swipeLeftAction = notifSlice.notificationSwipeLeftAction,
            swipeRightAction = notifSlice.notificationSwipeRightAction,
            defaultSnoozeMinutes = notifSlice.notificationSnoozeMinutes,
            onSnoozeNotification = { key, mins ->
                snoozeNotificationWithRecord(
                    context = context,
                    key = key,
                    minutes = mins,
                    targetNotification = NotificationHub.notifications.value.firstOrNull { it.key == key },
                    onShowToast = callbacks.onShowToast
                )
            },
            onSwipeUpHome = if (hasHomeSwipeUp) ({ latestHomeSwipeUp?.invoke() }) else null,
            onSwipeDownHome = if (hasHomeSwipeDown) ({ latestHomeSwipeDown?.invoke() }) else null,
            showWidgetBorders = notifSlice.showWidgetBorders,
            textScalePercent = notifSlice.notificationTextScalePercent,
            headerTextScalePercent = notifSlice.notificationHeaderTextScalePercent,
            titleTextScalePercent = notifSlice.notificationTitleTextScalePercent,
            bodyTextScalePercent = notifSlice.notificationBodyTextScalePercent,
            imageScalePercent = notifSlice.notificationImageScalePercent,
            appIconScalePercent = notifSlice.notificationAppIconScalePercent,
            thumbScalePercent = notifSlice.notificationThumbScalePercent,
            bigPictureScalePercent = notifSlice.notificationBigPictureScalePercent,
            chatPhotoScalePercent = notifSlice.notificationChatPhotoScalePercent,
            showSnoozeButton = notifSlice.showNotificationSnoozeButton,
            controlButtonScalePercent = notifSlice.notificationControlButtonScalePercent,
            actionButtonScalePercent = notifSlice.notificationActionButtonScalePercent,
            itemSpacingDp = notifSlice.notificationItemSpacingDp,
            cardPaddingDp = notifSlice.notificationCardPaddingDp,
            hideBackground = notifSlice.hideNotificationsBackground,
            showNotificationsHeader = notifSlice.showNotificationsHeader,
            maxVisibleCount = notifSlice.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = notifSlice.autoCollapseEmptyNotifications,
            groupNotificationsByApp = notifSlice.groupNotificationsByApp,
            stickyGroupHeaders = notifSlice.stickyNotificationGroupHeaders,
            snoozedCount = snoozedEntries.size,
            onRegisterScrollController = { cardId, isScrolled, scrollToTop ->
                ui.layout.widgetScrollControllers[cardId] = isScrolled to scrollToTop
            },
            onUnregisterScrollController = { cardId ->
                ui.layout.widgetScrollControllers.remove(cardId)
            },
            onRegisterBackHandler = { cardId, canHandle, onBack ->
                ui.layout.embeddedDrawerBackHandlers[cardId] = canHandle to onBack
            },
            onUnregisterBackHandler = { cardId ->
                ui.layout.embeddedDrawerBackHandlers.remove(cardId)
            }
        )
    }

    LaunchedEffect(visibleNotifications) {
        NotificationUiRuntimeStore.pruneSeenNotifications(visibleNotifications)
    }

    val notificationBadgesByPackage by remember(
        visibleNotifications,
        notifSlice.showNotificationBadges
    ) {
        derivedStateOf {
            if (!notifSlice.showNotificationBadges || visibleNotifications.isEmpty()) {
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
        notificationWidgetBehavior,
        notificationBadgesByPackage
    ) {
        LauncherNotificationUiState(
            activeNotifications = activeNotifications,
            visibleNotifications = visibleNotifications,
            hiddenOngoingCount = hiddenOngoingCount,
            notifiedAppKeys = notifiedAppKeys,
            notificationWidgetBehavior = notificationWidgetBehavior,
            notificationBadgesByPackage = notificationBadgesByPackage
        )
    }
}

internal fun buildDockAzPadRowsFromSlice(
    slice: DockAzPadSlice,
    allApps: List<AppInfo>
): List<List<DrawerAzPadCell>> {
    if (!slice.enabled) return emptyList()
    val hidden = slice.hiddenDrawerItemKeys
    val shortcutIds = LinkedHashSet<String>().apply {
        addAll(slice.drawerShortcutIds)
        slice.pinnedDrawerItemOrder.forEach { tok ->
            DrawerPinnedItemKeys.shortcutIdFrom(tok)?.takeIf { it in slice.pinnedShortcuts }?.let { add(it) }
        }
        slice.folders.values.forEach { addAll(it.shortcutIds) }
    }
    val contactKeys = LinkedHashSet<String>().apply {
        addAll(slice.drawerContactLookupKeys)
        slice.pinnedDrawerItemOrder.forEach { tok ->
            DrawerPinnedItemKeys.contactLookupKeyFrom(tok)?.let { add(it) }
        }
        slice.folders.values.forEach { addAll(it.contactLookupKeys) }
    }
    val labels = buildList {
        allApps.forEach { if (DrawerHiddenItemKeys.forApp(it.key) !in hidden) add(it.label) }
        shortcutIds.forEach { sid ->
            if (DrawerHiddenItemKeys.forShortcut(sid) !in hidden) {
                slice.pinnedShortcuts[sid]?.label?.let { add(it) }
            }
        }
        contactKeys.forEach { lk ->
            if (DrawerHiddenItemKeys.forContact(lk) !in hidden) {
                slice.cachedContacts[lk]?.displayName?.let { add(it) }
            }
        }
        if (slice.showFrequentFolderInDrawer) add(SmartFolders.FREQUENT_NAME)
        if (slice.showNotificationsFolderInDrawer) add(SmartFolders.NOTIFICATIONS_NAME)
        if (slice.showOtherAppsFolderInDrawer) add(SmartFolders.OTHER_APPS_NAME)
        slice.folders.values.forEach { folder ->
            if (!SmartFolders.isSmartFolder(folder.id) && DrawerHiddenItemKeys.forFolder(folder.id) !in hidden) {
                add(folder.name)
            }
        }
    }
    return buildAzPadGridRowsFromLabels(labels)
}


