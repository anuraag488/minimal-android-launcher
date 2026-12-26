package com.anu.launcher


import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WeatherTapAction
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.ui.components.LocalIsLauncherStarted
import com.anu.launcher.ui.components.LocalWidgetThemeEpoch
import com.anu.launcher.ui.components.LocalAppPackageRefreshEpoch
import com.anu.launcher.ui.components.LocalWidgetPackageRefreshEpochs
import com.anu.launcher.ui.components.LocalNotificationWidgetBehavior
import com.anu.launcher.ui.components.LocalBuiltinWidgetBridge
import com.anu.launcher.ui.components.buildDockAzPadRows
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.LocalWeatherDisplayOptions
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.WeatherDisplayOptions
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.DrawerAzPadOverlay
import com.anu.launcher.ui.screens.HomeScreen
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlin.math.roundToInt
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.data.clearUsageHistory
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordFolderOpen
import com.anu.launcher.data.resizeWidgetRect
import androidx.compose.ui.graphics.RenderEffect
import kotlin.math.abs
import com.anu.launcher.ui.components.LocalOnLaunchContactDynamicAction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.ui.screens.LocalDeviceProfiles
import com.anu.launcher.ui.screens.LocalOnLongPressProfileApp
import com.anu.launcher.ui.screens.LocalOnOpenPrivateSpaceSettings
import com.anu.launcher.ui.screens.LocalOnToggleProfileQuietMode
import com.anu.launcher.ui.components.LocalContactDefaultActions
import com.anu.launcher.ui.components.LocalLockedAppKeys
import com.anu.launcher.ui.screens.HomeScreenBoundsCallbacks
import com.anu.launcher.ui.screens.HomeScreenData
import com.anu.launcher.ui.screens.HomeScreenDragState
import com.anu.launcher.ui.components.LauncherCommand
import com.anu.launcher.ui.components.LocalLauncherDispatch
import com.anu.launcher.ui.screens.HomeScreenInteractionCallbacks
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.ui.components.LocalFolderPreviewStyle
import com.anu.launcher.ui.components.FolderPreviewSortContext
import com.anu.launcher.ui.components.LocalFolderPreviewSortContext
import com.anu.launcher.ui.components.LocalIconSizePercent

@Composable
internal fun LauncherRoot(
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    callbacks: LauncherActivityCallbacks,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    resumeTick: Int,
    themeConfigTick: Int = 0,
    isActivityStarted: Boolean,
    permissionTick: Int,
    homeButtonPressTick: Int = 0,
    returnToLauncherTick: Int = 0
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val launcherState = stateHolder.state
    val ui = remember { LauncherUiState() }

    val pagerState = rememberPagerState(
        initialPage = launcherState.safePrimaryPageIndex,
        pageCount = { launcherState.pages.size.coerceAtLeast(1) }
    )

    LaunchedEffect(launcherState.pages.size) {
        val maxPage = (launcherState.pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    val isEditLocked = launcherState.settings.lockLayoutEditing
    LaunchedEffect(isEditLocked) {
        if (isEditLocked) {
            ui.resizingWidgetId = null
            ui.highlightWidgetBorders = false
            ui.activeContextMenu = null
            ui.activeDrag = null
        }
    }

    LaunchedEffect(ui.isDrawerOpen) {
        if (ui.isDrawerOpen) {
            ui.activeWidgetAzPadOverlay = null
        } else {
            ui.drawerAzFilterLetter = null
            ui.drawerFilterMode = DrawerFilterMode.ALL
        }
    }

    val pendingLegacyPinRequest by LegacyPinShortcutHub.pendingRequest.collectAsStateWithLifecycle()
    val appsByKey = remember(ui.allApps) { ui.allApps.associateBy { it.key } }
    val actionHandlers = rememberLauncherActionHandlers(
        ui = ui,
        launcherState = launcherState,
        stateHolder = stateHolder,
        scope = scope,
        appsByKey = appsByKey,
        callbacks = callbacks
    )
    val executeLauncherAction = actionHandlers.executeLauncherAction
    val executePinnedShortcut = actionHandlers.executePinnedShortcut
    val triggerHomeGestureAction = actionHandlers.triggerHomeGestureAction
    val handleContactTap = actionHandlers.handleContactTap
    val homeSwipeUpCallback = actionHandlers.homeSwipeUpCallback
    val homeSwipeDownCallback = actionHandlers.homeSwipeDownCallback

    val notifUi = rememberLauncherNotificationUiState(
        ui = ui,
        launcherState = launcherState,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        homeSwipeUpCallback = homeSwipeUpCallback,
        homeSwipeDownCallback = homeSwipeDownCallback,
        callbacks = callbacks
    )
    val activeNotifications = notifUi.activeNotifications
    val visibleNotifications = notifUi.visibleNotifications
    val hiddenOngoingCount = notifUi.hiddenOngoingCount
    val notifiedAppKeys = notifUi.notifiedAppKeys
    val notificationWidgetBehavior = notifUi.notificationWidgetBehavior
    val notificationBadgesByPackage = notifUi.notificationBadgesByPackage

    val hasActiveNotifications = activeNotifications.isNotEmpty()
    val hasNotificationAccess = remember(resumeTick, hasActiveNotifications) {
        NotificationHub.hasNotificationAccess(context)
    }
    val hasLockAccessibility = remember(resumeTick) {
        LauncherAccessibilityService.isServiceEnabled()
    }
    val hasCalendarPermission = remember(resumeTick, permissionTick) {
        CalendarRepository.hasCalendarPermission(context)
    }
    val hasLocationPermission = remember(resumeTick, permissionTick) {
        WeatherRepository.hasLocationPermission(context)
    }
    val hasContactsPermission = remember(resumeTick, permissionTick) {
        ContactsRepository.hasContactsPermission(context)
    }
    val hasCallPhonePermission = remember(resumeTick, permissionTick) {
        ContactsRepository.hasCallPhonePermission(context)
    }
    val appIconByPackage = remember(ui.allApps) { AppRepository.buildAppIconByPackageMap(ui.allApps) }
    val tileDragThresholdPx = with(density) { 10.dp.toPx() }
    val folderDragThresholdPx = with(density) { 7.dp.toPx() }
    val widgetDragThresholdPx = with(density) { 4.dp.toPx() }
    val resolveDragThresholdPx: (DragPayload) -> Float = remember(
        tileDragThresholdPx,
        folderDragThresholdPx,
        widgetDragThresholdPx
    ) {
        { payload ->
            when (payload) {
                is DragPayload.HomeResizable -> widgetDragThresholdPx
                is DragPayload.FolderApp, is DragPayload.FolderShortcut, is DragPayload.FolderContact, is DragPayload.FolderSubfolder -> folderDragThresholdPx
                else -> tileDragThresholdPx
            }
        }
    }

    LauncherDataEffects(
        ui = ui,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        callbacks = callbacks,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        permissionTick = permissionTick,
        hasLocationPermission = hasLocationPermission,
        hasCalendarPermission = hasCalendarPermission,
        hasContactsPermission = hasContactsPermission
    )

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(homeButtonPressTick) {
        if (homeButtonPressTick <= 0) return@LaunchedEffect
        val hadOverlay = ui.hasAnyModalOverlayOpen()
        ui.dismissAllModalOverlays()
        keyboardController?.hide()
        focusManager.clearFocus()
        if (!hadOverlay && pagerState.currentPage != launcherState.safePrimaryPageIndex) {
            pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
        }
    }

    LaunchedEffect(returnToLauncherTick) {
        if (returnToLauncherTick <= 0 || !stateHolder.state.settings.resetViewOnReturnToLauncher) {
            return@LaunchedEffect
        }
        ui.dismissAllModalOverlays()
        ui.highlightWidgetBorders = false
        keyboardController?.hide()
        focusManager.clearFocus()
        if (
            stateHolder.state.settings.resetDrawerSortOnBack &&
            stateHolder.state.settings.drawerSortMode != DrawerSortMode.SMART
        ) {
            stateHolder.updateSettings { copy(drawerSortMode = DrawerSortMode.SMART) }
        }
        ui.layout.embeddedDrawerBackHandlers.values.toList().forEach { (canReset, resetAction) ->
            if (canReset()) resetAction()
        }
        val allBuiltinWidgetIds = buildSet {
            stateHolder.state.pages.forEach { page ->
                page.items.forEach { item ->
                    if (item is HomeItem.BuiltinWidget) add(item.id)
                }
            }
        }
        if (allBuiltinWidgetIds.isNotEmpty()) {
            NotificationUiRuntimeStore.collapseAllAutoCollapseSections(allBuiltinWidgetIds)
        }
        ui.layout.widgetScrollControllers.values.toList().forEach { (isScrolled, scrollToTop) ->
            if (isScrolled()) scrollToTop()
        }
        ui.layout.pageScrollControllers.values.toList().forEach { (isScrolled, scrollToTop) ->
            if (isScrolled()) scrollToTop()
        }
        val primaryIdx = stateHolder.state.safePrimaryPageIndex
        if (pagerState.currentPage != primaryIdx) {
            pagerState.scrollToPage(primaryIdx)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        ui.activeWidgetAzPadOverlay = null
    }

    LaunchedEffect(launcherState.pages) {
        val activeCardIds = buildSet {
            launcherState.pages.forEach { page ->
                page.items.forEach { item ->
                    if (item is HomeItem.BuiltinWidget) add(item.id)
                }
            }
        }
        ui.layout.widgetScrollControllers.keys.toList().forEach { id ->
            if (id !in activeCardIds) ui.layout.widgetScrollControllers.remove(id)
        }
        ui.layout.embeddedDrawerBackHandlers.keys.toList().forEach { id ->
            if (id !in activeCardIds) ui.layout.embeddedDrawerBackHandlers.remove(id)
        }
        if (stateHolder.isStateLoaded) {
            NotificationUiRuntimeStore.pruneOrphanedCardStates(context, activeCardIds)
        }
        val activePageIds = launcherState.pages.mapTo(HashSet()) { it.id }
        ui.layout.pageScrollControllers.keys.toList().forEach { pid ->
            if (pid !in activePageIds) ui.layout.pageScrollControllers.remove(pid)
        }
        val pageCount = launcherState.pages.size
        ui.layout.pageGridBounds.keys.toList().forEach { idx ->
            if (idx >= 0 && idx >= pageCount) ui.layout.pageGridBounds.remove(idx)
        }
        ui.layout.pageScrollOffsetProviders.keys.toList().forEach { idx ->
            if (idx >= pageCount) ui.layout.pageScrollOffsetProviders.remove(idx)
        }
    }

    LauncherBackHandler(
        ui = ui,
        launcherState = launcherState,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope
    )

    val currentPageIndex = pagerState.currentPage.coerceIn(0, (launcherState.pages.size - 1).coerceAtLeast(0))
    val dragSession = rememberLauncherDragSession(
        ui = ui,
        launcherState = launcherState,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        appsByKey = appsByKey,
        currentPageIndex = currentPageIndex,
        callbacks = callbacks
    )
    val isDragSessionActive = dragSession.isDragSessionActive
    val dragEdgeDirection = dragSession.dragEdgeDirection
    val hoverTarget = dragSession.hoverTarget
    val previewReflowPositions = dragSession.previewReflowPositions
    val activeDragFlags = dragSession.flags
    val onEndDragAction = dragSession.onEndDragAction
    val latestRootOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val draggedHomeItemId = activeDragFlags.draggedHomeItemId
    val draggedDrawerAppKey = activeDragFlags.draggedDrawerAppKey
    val draggedDrawerShortcutId = activeDragFlags.draggedDrawerShortcutId
    val draggedDrawerContactLookupKey = activeDragFlags.draggedDrawerContactLookupKey

    val weatherDisplayOptions = remember(
        launcherState.settings.weatherShowFeelsLike,
        launcherState.settings.weatherShowHighLow,
        launcherState.settings.weatherShowHumidity,
        launcherState.settings.weatherShowPrecipitation,
        launcherState.settings.weatherShowWind,
        launcherState.settings.weatherShowSunrise,
        launcherState.settings.weatherShowSunset,
        launcherState.settings.weatherIconStyle
    ) {
        WeatherDisplayOptions(
            showFeelsLike = launcherState.settings.weatherShowFeelsLike,
            showHighLow = launcherState.settings.weatherShowHighLow,
            showHumidity = launcherState.settings.weatherShowHumidity,
            showPrecipitation = launcherState.settings.weatherShowPrecipitation,
            showWind = launcherState.settings.weatherShowWind,
            showSunrise = launcherState.settings.weatherShowSunrise,
            showSunset = launcherState.settings.weatherShowSunset,
            iconStyle = launcherState.settings.weatherIconStyle
        )
    }

    val latestVisibleNotifications by rememberUpdatedState(visibleNotifications)
    val launchOrPreviewApp: (AppInfo) -> Unit = remember(ui, stateHolder, callbacks) {
        { app ->
            val liveState = stateHolder.state
            val appNotifs = latestVisibleNotifications.filter { it.notificationBadgeKey == app.notificationBadgeKey }
            if (liveState.settings.openNotificationDialogOnAppTap && appNotifs.isNotEmpty()) {
                stateHolder.runWithAppUnlock(
                    app = app,
                    subtitle = "Verify identity to view ${app.label} notifications",
                    callbacks = callbacks
                ) {
                    NotificationUiRuntimeStore.markNotificationsSeen(appNotifs)
                    ui.openDialog(LauncherDialog.AppNotifications(app))
                }
            } else {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordAppLaunch(app.key)
                callbacks.onLaunchApp(app)
            }
        }
    }

    val isDraggingOverHomeGlobal = activeDragFlags.isOverHomeCanvas
    val isDraggingDrawerAppInDrawerGlobal = activeDragFlags.isDraggingInDrawer

    val requestBackupLayout: () -> Unit = remember(ui, stateHolder, callbacks) {
        {
            val s = stateHolder.state.settings
            if (s.hasAnyWeatherApiKey) {
                ui.openDialog(LauncherDialog.BackupExportConfirm)
            } else {
                callbacks.onBackupLayout(false)
            }
        }
    }

    val glassBlurEnabled = launcherState.settings.transparentSurfaces &&
        launcherState.settings.glassBlurRadiusDp > 0
    val hasExternalPinOverlay = pendingSystemPinRequest != null || pendingLegacyPinRequest != null

    val hasDockWidgetOnAnyPage = remember(launcherState.pages) {
        launcherState.pages.any { page ->
            page.items.any { it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.DOCK }
        }
    }
    val dockAzPadRows = remember(
        hasDockWidgetOnAnyPage,
        ui.allApps,
        launcherState.folders,
        launcherState.pinnedShortcuts,
        launcherState.cachedContacts,
        launcherState.drawerShortcutIds,
        launcherState.drawerContactLookupKeys,
        launcherState.pinnedDrawerItemOrder,
        launcherState.hiddenDrawerItemKeys,
        launcherState.settings.showFrequentFolderInDrawer,
        launcherState.settings.showNotificationsFolderInDrawer,
        launcherState.settings.showOtherAppsFolderInDrawer
    ) {
        if (!hasDockWidgetOnAnyPage) {
            emptyList()
        } else {
            buildDockAzPadRows(launcherState, ui.allApps)
        }
    }

    val builtinWidgetBridge = rememberBuiltinWidgetBridge(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        notifiedAppKeys = notifiedAppKeys,
        onLaunchApp = launchOrPreviewApp,
        onExecutePinnedShortcut = executePinnedShortcut,
        onOpenContact = handleContactTap,
        resolveDragThresholdPx = resolveDragThresholdPx,
        onEndDragAction = onEndDragAction,
        callbacks = callbacks
    )

    val iconBadgeAppearance = remember(
        launcherState.settings.iconBadgeSizePercent,
        launcherState.settings.iconBadgeOrder,
        launcherState.settings.pinBadgeCorner,
        launcherState.settings.countBadgeCorner,
        launcherState.settings.linkBadgeCorner,
        launcherState.settings.shortcutBadgeCorner,
        launcherState.settings.showShortcutOwnerBadge
    ) {
        IconBadgeAppearance(
            badgeSizePercent = launcherState.settings.iconBadgeSizePercent,
            badgeOrder = launcherState.settings.iconBadgeOrder,
            pinCorner = launcherState.settings.pinBadgeCorner,
            countCorner = launcherState.settings.countBadgeCorner,
            linkCorner = launcherState.settings.linkBadgeCorner,
            shortcutCorner = launcherState.settings.shortcutBadgeCorner,
            showShortcutOwnerBadge = launcherState.settings.showShortcutOwnerBadge
        )
    }

    val latestCurrentPageIndexForDispatch by rememberUpdatedState(currentPageIndex)
    val latestHomeGridLockedForDispatch by rememberUpdatedState(isEditLocked)
    val latestExecuteLauncherActionForDispatch by rememberUpdatedState(executeLauncherAction)
    val latestExecutePinnedShortcutForDispatch by rememberUpdatedState(executePinnedShortcut)
    val latestHandleContactTapForDispatch by rememberUpdatedState(handleContactTap)
    val launcherDispatch: (LauncherCommand) -> Unit = remember(ui, stateHolder, callbacks, launchOrPreviewApp, requestBackupLayout) {
        { cmd ->
            when (cmd) {
                is LauncherCommand.OpenDrawer -> {
                    ui.resizingWidgetId = null
                    if (cmd.sortMode != null) {
                        stateHolder.updateSettings { copy(drawerSortMode = cmd.sortMode) }
                    }
                    if (cmd.filterMode == DrawerFilterMode.HIDDEN) {
                        stateHolder.runWithHiddenVaultUnlock(callbacks) {
                            ui.drawerSearchQuery = ""
                            ui.drawerAzFilterLetter = cmd.azLetter
                            ui.drawerFilterMode = DrawerFilterMode.HIDDEN
                            ui.drawerAutoFocusSearch = cmd.autoFocusSearch
                            ui.isDrawerOpen = true
                        }
                    } else {
                        ui.drawerSearchQuery = ""
                        ui.drawerAzFilterLetter = cmd.azLetter
                        ui.drawerFilterMode = cmd.filterMode
                        ui.drawerAutoFocusSearch = cmd.autoFocusSearch
                        ui.isDrawerOpen = true
                    }
                }
                is LauncherCommand.SetDrawerSortMode -> stateHolder.updateSettings { copy(drawerSortMode = cmd.mode) }
                is LauncherCommand.SetDrawerViewType -> stateHolder.updateSettings { copy(drawerViewType = cmd.viewType) }
                LauncherCommand.ClearUsageSuggestions -> {
                    stateHolder.clearUsageHistory()
                    callbacks.onShowToast("Cleared Frequent history")
                }
                is LauncherCommand.UpdateAzPadOverlay -> ui.activeWidgetAzPadOverlay = cmd.state
                LauncherCommand.OpenDockEditor -> ui.openDialog(LauncherDialog.DockEditor)
                LauncherCommand.OpenDrawerBarEditor -> ui.openDialog(LauncherDialog.DrawerBarEditor)
                LauncherCommand.OpenPagesOverview -> {
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.isPagesOverviewOpen = true
                }
                LauncherCommand.OpenCreateDrawerFolder -> ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER))
                LauncherCommand.OpenReorderFavourites -> ui.openDialog(LauncherDialog.ReorderPinnedDrawer)
                LauncherCommand.OpenAddDrawerShortcut -> ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget))
                LauncherCommand.OpenAddDrawerContact -> ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget))
                LauncherCommand.RequestCreateContact -> callbacks.onRequestCreateContact(null)
                is LauncherCommand.ExecuteLauncherAction -> latestExecuteLauncherActionForDispatch(cmd.action)
                LauncherCommand.OpenSnoozedQueue -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.SnoozedQueue)
                }
                LauncherCommand.OpenAllNotifications -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.AllNotifications)
                }
                LauncherCommand.OpenNotificationHistory -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.NotificationHistory)
                }
                LauncherCommand.OpenNotificationRules -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.NotificationRules)
                }

                LauncherCommand.OpenNotificationsSectionSettings -> {
                    ui.openFolderTarget = null
                    ui.openNotificationsSectionSettings()
                }
                LauncherCommand.OpenWeatherCalendarSectionSettings -> ui.openWeatherCalendarSectionSettings()
                LauncherCommand.OpenManageLockedApps -> ui.openDialog(LauncherDialog.ManageLockedApps)
                LauncherCommand.OpenLogViewer -> ui.openDialog(LauncherDialog.LogViewer)
                is LauncherCommand.OpenSettings -> {
                    LauncherSettingsActivity.launch(context, initialSection = cmd.section)
                }
                LauncherCommand.OpenThemeEditor -> {
                    LauncherSettingsActivity.launch(context, openThemeEditor = true)
                }
                LauncherCommand.RequestBackupLayout -> requestBackupLayout()
                LauncherCommand.RequestRestoreLayout -> callbacks.onRestoreLayout()

                is LauncherCommand.LaunchApp -> launchOrPreviewApp(cmd.app)
                is LauncherCommand.LaunchPinnedShortcut -> latestExecutePinnedShortcutForDispatch(cmd.shortcut)
                is LauncherCommand.LaunchAvailableShortcut -> {
                    launchAvailableShortcutRespectingLock(
                        context = context,
                        item = cmd.item,
                        stateHolder = stateHolder,
                        callbacks = callbacks,
                        beforeLaunch = { ui.openFolderTarget = null }
                    )
                }
                is LauncherCommand.PinAvailableShortcut -> {
                    ui.openDialog(LauncherDialog.PinSearchShortcutConfirm(cmd.item))
                }
                is LauncherCommand.OpenContact -> latestHandleContactTapForDispatch(cmd.contact)
                is LauncherCommand.DialContact -> {
                    ui.openFolderTarget = null
                    stateHolder.recordContactInteraction(cmd.contact)
                    val phone = cmd.contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(cmd.contact) else callbacks.onDialContact(phone)
                }
                is LauncherCommand.MessageContact -> {
                    ui.openFolderTarget = null
                    stateHolder.recordContactInteraction(cmd.contact)
                    val phone = cmd.contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(cmd.contact) else callbacks.onMessageContact(phone)
                }
                is LauncherCommand.LongPressSearchContact -> {
                    openDrawerContactContextMenu(ui, stateHolder.state, cmd.contact)
                }
                LauncherCommand.RequestContactsPermission -> callbacks.onRequestContactsPermission()
                is LauncherCommand.OpenHomeFolder -> {
                    stateHolder.recordFolderOpen(cmd.folder.id)
                    val anchor = ui.layout.resolveHomeFolderRect(stateHolder.state, latestCurrentPageIndexForDispatch, cmd.folder.id)
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = cmd.folder.id,
                        location = FolderLocation.HOME,
                        anchorRect = anchor,
                        touchPosition = ui.layout.lastTouchRootPos
                    )
                }
                is LauncherCommand.LongPressWidget -> {
                    if (latestHomeGridLockedForDispatch) {
                        callbacks.onShowToast("Layout editing is locked")
                    } else {
                        ui.resizingWidgetId = null
                        ui.activeContextMenu = ContextMenuTarget.HomeWidget(cmd.itemId)
                    }
                }

                LauncherCommand.FinishResizeWidget -> ui.resizingWidgetId = null
                is LauncherCommand.RebindHomeWidget -> {
                    cmd.widget.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(cmd.widget.id))
                    }
                }

                LauncherCommand.RefreshWeather -> ui.weatherRefreshTick++
                LauncherCommand.ConfigureWeather -> ui.openDialog(LauncherDialog.WeatherConfig)
                LauncherCommand.RequestLocationPermission -> callbacks.onRequestLocationPermission()
                LauncherCommand.OpenWeatherDetails -> {
                    val snap = when (val ws = ui.weatherState) {
                        is WeatherUiState.Loaded -> ws.snapshot
                        is WeatherUiState.Loading -> ws.previous
                        is WeatherUiState.Error -> ws.previous
                        else -> null
                    }
                    when (stateHolder.state.settings.weatherTapAction) {
                        WeatherTapAction.FORECAST_SHEET -> {
                            if (snap != null) ui.openDialog(LauncherDialog.WeatherForecast)
                            else ui.openDialog(LauncherDialog.WeatherConfig)
                        }
                        WeatherTapAction.WEATHER_APP -> {
                            LauncherSystemIntentHelper.openWeatherApp(
                                context = context,
                                configuredAppKey = stateHolder.state.settings.weatherTapAppKey,
                                allApps = ui.allApps,
                                onLaunchApp = launchOrPreviewApp,
                                onFallback = {
                                    if (snap != null) ui.openDialog(LauncherDialog.WeatherForecast)
                                    else LauncherSystemIntentHelper.openWeatherDetails(context, null, callbacks.onShowToast)
                                },
                                onShowToast = callbacks.onShowToast
                            )
                        }
                        WeatherTapAction.WEB_FORECAST -> {
                            LauncherSystemIntentHelper.openWeatherDetails(
                                context = context,
                                locationName = snap?.locationName,
                                onShowToast = callbacks.onShowToast,
                                latitude = snap?.latitude,
                                longitude = snap?.longitude
                            )
                        }
                        WeatherTapAction.REFRESH -> {
                            ui.weatherRefreshTick++
                            callbacks.onShowToast("Refreshing weather…")
                        }
                    }
                }
                LauncherCommand.RequestCalendarPermission -> callbacks.onRequestCalendarPermission()
                is LauncherCommand.OpenCalendarEvent -> callbacks.onOpenCalendarEvent(cmd.event)
                LauncherCommand.OpenCalendarApp -> callbacks.onOpenCalendarApp()

                LauncherCommand.RequestNotificationAccess -> callbacks.onOpenNotificationAccessSettings()
                is LauncherCommand.OpenNotification -> callbacks.onOpenNotification(cmd.item)
                is LauncherCommand.TriggerNotificationAction -> callbacks.onTriggerNotificationAction(cmd.item, cmd.action)
                is LauncherCommand.SendDirectReply -> callbacks.onSendDirectReply(cmd.item, cmd.action, cmd.text, cmd.dismissAfter)
                is LauncherCommand.DismissNotification -> NotificationHub.dismiss(cmd.key)
                is LauncherCommand.CreateRuleFromNotification -> {
                    ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromNotification = cmd.item)))
                }
                LauncherCommand.ClearAllClearableNotifications -> NotificationHub.clearAllClearable()
            }
        }
    }

    CompositionLocalProvider(
        LocalLauncherDispatch provides launcherDispatch,
        LocalWeatherDisplayOptions provides weatherDisplayOptions,
        LocalLauncherFolders provides launcherState.folders,
        LocalFolderPreviewStyle provides launcherState.settings.folderPreviewStyle,
        LocalIconSizePercent provides launcherState.settings.iconSizePercent,
        LocalFolderPreviewSortContext provides remember(
            launcherState.settings.folderSortMode,
            launcherState.usageStats
        ) {
            FolderPreviewSortContext(
                defaultSortMode = launcherState.settings.folderSortMode,
                usageStats = launcherState.usageStats
            )
        },
        LocalNotificationWidgetBehavior provides notificationWidgetBehavior,
        LocalBuiltinWidgetBridge provides builtinWidgetBridge,
        LocalNotificationBadgesByPackage provides notificationBadgesByPackage,
        LocalNotifiedAppKeys provides notifiedAppKeys,
        LocalIconLabelSizeSp provides launcherState.settings.iconLabelSizeSp,
        LocalShowIconLabelBackground provides launcherState.settings.showIconLabelBackground,
        LocalIconBadgeAppearance provides iconBadgeAppearance,
        LocalLockedAppKeys provides stateHolder.appLockSlice.lockedAppKeys,
        LocalContactDefaultActions provides stateHolder.contactDefaultsSlice.contactDefaultActions,
        LocalIsLauncherStarted provides isActivityStarted,
        LocalWidgetThemeEpoch provides themeConfigTick,
        LocalAppPackageRefreshEpoch provides ui.widgetPackageRefreshEpoch,
        LocalWidgetPackageRefreshEpochs provides ui.widgetPackageEpochs,
        LocalDeviceProfiles provides ui.deviceProfiles,
        LocalOnToggleProfileQuietMode provides callbacks.onToggleProfileQuietMode,
        LocalOnOpenPrivateSpaceSettings provides callbacks.onOpenPrivateSpaceSettings,
        LocalOnLongPressProfileApp provides remember(ui) {
            { app: AppInfo ->
                ui.activeContextMenu = ContextMenuTarget.App(
                    AppMenuTarget(app = app, homeItemId = null, isInDrawer = true)
                )
            }
        },
        LocalOnLaunchContactDynamicAction provides remember(ui, stateHolder, callbacks) {
            { contact: CachedContact, action: ContactDynamicAction ->
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onLaunchContactDynamicAction(action)
            }
        }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { ui.rootSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    var lastPos = down.position
                    ui.layout.lastTouchRootPos = lastPos
                    var rootOwnedDrag = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            val drag = ui.activeDrag
                            if (change == null || !change.pressed) {
                                if (drag != null) {
                                    if (rootOwnedDrag || drag.hasEnteredDragMode) {
                                        change?.consume()
                                    }
                                    latestRootOnEndDragAction(!drag.hasEnteredDragMode)
                                }
                                break
                            }
                            val pos = change.position
                            val delta = pos - lastPos
                            lastPos = pos
                            ui.layout.lastTouchRootPos = pos
                            if (drag != null) {
                                val nextDist = drag.totalDistancePx + delta.getDistance()
                                val enteredNow = nextDist >= drag.dragThresholdPx
                                // AOSP Launcher3 DragLayer: once movement crosses touch slop from ANY
                                // origin (App Drawer, Folder, Items Widget, or Home), immediately promote
                                // onto the zoomed-out Home workspace and own the entire pointer stream!
                                val next = drag.copy(
                                    currentPosition = pos,
                                    totalDistancePx = nextDist,
                                    promotedToHome = drag.promotedToHome || enteredNow
                                )
                                ui.activeDrag = next
                                if (enteredNow) {
                                    if (!rootOwnedDrag) {
                                        rootOwnedDrag = true
                                        ui.dismissImmediateOverlays()
                                    }
                                    change.consume()
                                }
                            }
                        }
                    } finally {
                        val remaining = ui.activeDrag
                        if (remaining != null) {
                            val wasDragging = remaining.hasEnteredDragMode
                            ui.activeDrag = null
                            if (wasDragging) {
                                ui.dismissImmediateOverlays()
                                stateHolder.pruneEmptyPagesIfEnabled()
                            }
                        }
                    }
                }
            }
    ) {
        LauncherGlassBlurContainer(
            ui = ui,
            glassBlurEnabled = glassBlurEnabled,
            glassBlurRadiusDp = launcherState.settings.glassBlurRadiusDp,
            blurBehindFolder = launcherState.settings.blurBehindFolder,
            blurBehindAppDrawer = launcherState.settings.blurBehindAppDrawer,
            widgetBlurEnabled = launcherState.settings.widgetBlurEnabled,
            hasExternalPinOverlay = hasExternalPinOverlay,
            isDraggingOverHome = isDraggingOverHomeGlobal,
            onUpdateWindowBackdropBlur = callbacks.onUpdateWindowBackdropBlur
        ) {
        val gestureSettings = stateHolder.gestureSettingsSlice
        val homeGridLocked = isEditLocked
        val latestGestureSettings by rememberUpdatedState(gestureSettings)
        val latestHomeGridLocked by rememberUpdatedState(homeGridLocked)
        val latestCurrentPageIndex by rememberUpdatedState(currentPageIndex)
        val latestAppsByKey by rememberUpdatedState(appsByKey)
        val latestTriggerHomeGesture by rememberUpdatedState(triggerHomeGestureAction)
        val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
        val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)

        val getDragPositionY = remember(ui) {
            { ui.activeDrag?.takeIf { it.isOverHomeCanvas }?.currentPosition?.y }
        }
        val homeBoundsCallbacks = remember(ui) {
            HomeScreenBoundsCallbacks(
                onRegisterGridBounds = { pageIdx, rect -> ui.layout.pageGridBounds[pageIdx] = rect },
                onRegisterPageScrollProvider = { pageIdx, provider ->
                    if (provider != null) {
                        ui.layout.pageScrollOffsetProviders[pageIdx] = provider
                    } else {
                        ui.layout.pageScrollOffsetProviders.remove(pageIdx)
                    }
                },
                onRegisterPageScrollController = { pageId, isScrolled, scrollToTop ->
                    ui.layout.pageScrollControllers[pageId] = isScrolled to scrollToTop
                },
                onUnregisterPageScrollController = { pageId ->
                    ui.layout.pageScrollControllers.remove(pageId)
                }
            )
        }
        val homeInteractionCallbacks = remember(ui, stateHolder) {
            HomeScreenInteractionCallbacks(
                onDoubleTapEmptySpace = {
                    val gs = latestGestureSettings
                    latestTriggerHomeGesture(gs.doubleTapHomeAction, gs.doubleTapHomeTarget)
                },
                onLongPressEmptySpace = {
                    val touch = ui.layout.lastTouchRootPos
                    val pageIdx = latestCurrentPageIndex
                    val hitWidget = if (!latestHomeGridLocked && touch != null) {
                        val live = stateHolder.state
                        val allPagesPinnedHit = live.pages
                            .asSequence()
                            .flatMap { it.items.asSequence() }
                            .filter { it is HomeItem.Resizable && it.pinMode == HomeItemPinMode.ALL_PAGES }
                            .lastOrNull { item ->
                                ui.layout.resolveHomeItemBounds(live, pageIdx, item)?.contains(touch) == true
                            }
                        val curPageItems = live.pages.getOrNull(pageIdx)?.items.orEmpty()
                        val pagePinnedHit = curPageItems
                            .asReversed()
                            .firstOrNull { item ->
                                item is HomeItem.Resizable &&
                                    item.pinMode == HomeItemPinMode.THIS_PAGE &&
                                    ui.layout.resolveHomeItemBounds(live, pageIdx, item)?.contains(touch) == true
                            }
                        allPagesPinnedHit ?: pagePinnedHit ?: curPageItems
                            .asReversed()
                            .firstOrNull { item ->
                                item is HomeItem.Resizable &&
                                    item.pinMode == HomeItemPinMode.NONE &&
                                    ui.layout.resolveHomeItemBounds(live, pageIdx, item)?.contains(touch) == true
                            }
                    } else {
                        null
                    }
                    if (hitWidget != null) {
                        ui.resizingWidgetId = null
                        ui.activeContextMenu = ContextMenuTarget.HomeWidget(hitWidget.id)
                    } else {
                        ui.openDialog(LauncherDialog.HomeMenu)
                    }
                },
                onSwipeUpHome = {
                    val gs = latestGestureSettings
                    latestTriggerHomeGesture(gs.swipeUpHomeAction, gs.swipeUpHomeTarget)
                },
                onSwipeDownHome = {
                    val gs = latestGestureSettings
                    latestTriggerHomeGesture(gs.swipeDownHomeAction, gs.swipeDownHomeTarget)
                },
                onStartHomeDrag = { payload, startPos ->
                    if (latestHomeGridLocked) {
                        ui.resizingWidgetId = null
                        ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
                    } else {
                        if (payload !is DragPayload.HomeResizable) {
                            ui.resizingWidgetId = null
                        }
                        val rootStart = ui.layout.lastTouchRootPos ?: startPos
                        ui.activeDrag = ActiveDrag(
                            payload = payload,
                            currentPosition = rootStart,
                            startPosition = rootStart,
                            dragThresholdPx = latestResolveDragThresholdPx(payload)
                        )
                        ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, rootStart)
                    }
                },
                onEndHomeDrag = { wasShort -> latestOnEndDragAction(wasShort) },
                onResizeWidgetRect = { id, newRect -> stateHolder.resizeWidgetRect(id, newRect) }
            )
        }

        HomeScreen(
            state = launcherState,
            pagerState = pagerState,
            data = HomeScreenData(
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                notifications = visibleNotifications,
                hiddenOngoingCount = hiddenOngoingCount,
                hasNotificationAccess = hasNotificationAccess,
                weatherState = ui.weatherState,
                hasCalendarPermission = hasCalendarPermission,
                upcomingCalendarEvents = ui.upcomingCalendarEvents,
                hasContactsPermission = hasContactsPermission,
                dockAzPadRows = dockAzPadRows
            ),
            drag = HomeScreenDragState(
                resizingWidgetId = ui.resizingWidgetId,
                draggedHomeItemId = draggedHomeItemId,
                hoverTarget = hoverTarget,
                previewReflowPositions = previewReflowPositions,
                isDropTargetActive = activeDragFlags.isOverHomeCanvas && hoverTarget != HoverTarget.BottomCancelZone,
                isDragActive = activeDragFlags.isDragActive,
                highlightWidgetBorders = ui.highlightWidgetBorders,
                getDragPositionY = getDragPositionY
            ),
            bounds = homeBoundsCallbacks,
            interactions = homeInteractionCallbacks
        )
        }

        val transitions = LocalLauncherTransitions.current
        AnimatedVisibility(
            visible = ui.isDrawerOpen,
            enter = transitions.drawerEnter(),
            exit = if (isDraggingOverHomeGlobal) ExitTransition.None else transitions.drawerExit()
        ) {
            LauncherAppDrawerOverlayHost(
                ui = ui,
                stateHolder = stateHolder,
                launcherState = launcherState,
                appsByKey = appsByKey,
                hasContactsPermission = hasContactsPermission,
                resumeTick = resumeTick,
                isDraggingOverHomeGlobal = isDraggingOverHomeGlobal,
                isDraggingDrawerAppInDrawerGlobal = isDraggingDrawerAppInDrawerGlobal,
                draggedDrawerAppKey = draggedDrawerAppKey,
                draggedDrawerShortcutId = draggedDrawerShortcutId,
                draggedDrawerContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                isEditLocked = isEditLocked,
                resolveDragThresholdPx = resolveDragThresholdPx,
                requestBackupLayout = requestBackupLayout,
                launchOrPreviewApp = launchOrPreviewApp,
                executePinnedShortcut = executePinnedShortcut,
                onOpenContact = handleContactTap,
                onEndDragAction = onEndDragAction,
                callbacks = callbacks
            )
        }

        LauncherSystemBarScrims(
            transparentStatusBar = launcherState.settings.transparentStatusBar,
            transparentNavigationBar = launcherState.settings.transparentNavigationBar
        )

        val azPadSettings = stateHolder.azPadSettingsSlice
        LauncherWidgetAzPadOverlayHost(
            ui = ui,
            dimBackground = azPadSettings.azPadDimBackground,
            widthPercent = azPadSettings.azPadWidthPercent
        )

        val lastEdgeDirHolder = remember { IntArray(1) { 1 } }
        if (dragEdgeDirection != 0) lastEdgeDirHolder[0] = dragEdgeDirection
        val renderedEdgeDir = if (dragEdgeDirection != 0) dragEdgeDirection else lastEdgeDirHolder[0]
        AnimatedVisibility(
            visible = dragEdgeDirection != 0,
            enter = transitions.edgeIndicatorEnter(renderedEdgeDir),
            exit = transitions.edgeIndicatorExit(renderedEdgeDir),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LauncherDragEdgeIndicator(
                    dragEdgeDirection = renderedEdgeDir,
                    currentPageIndex = currentPageIndex,
                    launcherState = launcherState
                )
            }
        }

        if (isDragSessionActive) {
            LauncherDragChromeOverlay(
                ui = ui,
                launcherState = launcherState,
                currentPageIndex = currentPageIndex,
                hoverTarget = hoverTarget,
                appsByKey = appsByKey,
                notifiedAppKeys = notifiedAppKeys,
                resumeTick = resumeTick
            )
        }

        AnimatedVisibility(
            visible = ui.isPagesOverviewOpen,
            enter = transitions.pagesOverviewEnter(),
            exit = transitions.pagesOverviewExit()
        ) {
            LauncherPagesOverviewHost(
                ui = ui,
                stateHolder = stateHolder,
                launcherState = launcherState,
                pagerState = pagerState,
                scope = scope,
                currentPageIndex = currentPageIndex,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                callbacks = callbacks
            )
        }

        LauncherInWindowOverlays(
            ui = ui,
            stateHolder = stateHolder,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            resolveDragThresholdPx = resolveDragThresholdPx,
            currentPageIndex = currentPageIndex,
            notifiedAppKeys = notifiedAppKeys,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            resumeTick = resumeTick,
            callbacks = callbacks,
            onLaunchOrPreviewApp = launchOrPreviewApp,
            onLaunchPinnedShortcut = executePinnedShortcut,
            onOpenContact = handleContactTap,
            onEndDrag = onEndDragAction
        )
    }

    if (ui.activePopupWidgetShortcutId != null) {
        LauncherPopupWidgetDialogHost(
            ui = ui,
            stateHolder = stateHolder,
            launcherState = launcherState,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            callbacks = callbacks
        )
    }

    LauncherDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        pendingSystemPinRequest = pendingSystemPinRequest,
        pendingLegacyPinRequest = pendingLegacyPinRequest,
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        hasLocationPermission = hasLocationPermission,
        hasContactsPermission = hasContactsPermission,
        hasCallPhonePermission = hasCallPhonePermission,
        allActiveNotifications = activeNotifications,
        visibleNotifications = visibleNotifications,
        callbacks = callbacks
    )
    }
}

@Composable
private fun LauncherWidgetAzPadOverlayHost(
    ui: LauncherUiState,
    dimBackground: Boolean,
    widthPercent: Int
) {
    val transitions = LocalLauncherTransitions.current
    val livePad = ui.activeWidgetAzPadOverlay?.takeIf { !ui.isDrawerOpen }
    val lastPadHolder = remember { arrayOfNulls<ActiveAzPadOverlayState>(1) }
    if (livePad != null) lastPadHolder[0] = livePad
    AnimatedVisibility(
        visible = livePad != null,
        enter = EnterTransition.None,
        exit = transitions.azPadExit()
    ) {
        DisposableEffect(Unit) {
            onDispose {
                if (ui.activeWidgetAzPadOverlay == null || ui.isDrawerOpen) {
                    lastPadHolder[0] = null
                }
            }
        }
        val padState = livePad ?: lastPadHolder[0] ?: return@AnimatedVisibility
        DrawerAzPadOverlay(
            rows = padState.rows,
            activeAzLetter = padState.activeAzLetter,
            anchorButtonRect = padState.anchorButtonRect,
            boundsHolder = padState.boundsHolder,
            dimBackground = dimBackground,
            widthPercent = widthPercent,
            hoveredLabelProvider = { ui.activeWidgetAzPadOverlay?.hoveredLabel },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun LauncherGlassBlurContainer(
    ui: LauncherUiState,
    glassBlurEnabled: Boolean,
    glassBlurRadiusDp: Int,
    blurBehindFolder: Boolean,
    blurBehindAppDrawer: Boolean,
    widgetBlurEnabled: Boolean,
    hasExternalPinOverlay: Boolean,
    isDraggingOverHome: Boolean,
    onUpdateWindowBackdropBlur: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val targetGlassBlurDp = if (
        glassBlurEnabled &&
        !isDraggingOverHome &&
        (hasExternalPinOverlay || ui.shouldBlurHomeBackdrop(blurBehindFolder, blurBehindAppDrawer))
    ) {
        glassBlurRadiusDp.dp
    } else {
        0.dp
    }
    val transitions = LocalLauncherTransitions.current
    val animatedHomeBlurDpState = animateDpAsState(
        targetValue = targetGlassBlurDp,
        animationSpec = transitions.effectsSpec(0.85f),
        label = "transparent_home_blur"
    )
    val targetWindowBlurPx = if (widgetBlurEnabled) {
        0
    } else {
        with(density) { (targetGlassBlurDp * 1.35f).toPx().roundToInt() }
    }
    LaunchedEffect(targetWindowBlurPx) {
        onUpdateWindowBackdropBlur(targetWindowBlurPx)
    }

    val blurEffectCache = remember { CachedBlurEffectHolder() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val blurPx = animatedHomeBlurDpState.value.toPx()
                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
                    if (blurEffectCache.effect == null || abs(blurEffectCache.radiusPx - blurPx) > 0.25f) {
                        blurEffectCache.radiusPx = blurPx
                        blurEffectCache.effect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                    }
                    blurEffectCache.effect
                } else {
                    blurEffectCache.radiusPx = -1f
                    blurEffectCache.effect = null
                    null
                }
            }
    ) {
        content()
    }
}

private class CachedBlurEffectHolder {
    var radiusPx: Float = -1f
    var effect: RenderEffect? = null
}


