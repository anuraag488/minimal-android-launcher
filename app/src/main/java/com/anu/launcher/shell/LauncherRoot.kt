package com.anu.launcher.shell


import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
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
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.bringHomeItemToFront
import com.anu.launcher.data.nudgeHomeItemFreeform
import com.anu.launcher.data.resizeHomeItemFreeform
import com.anu.launcher.data.sendHomeItemToBack
import com.anu.launcher.data.setFreeformSnapDp
import com.anu.launcher.feature.home.FreeformEditToolbar
import com.anu.launcher.feature.home.ResizeModeBanner
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.core.ui.IconLabelStyle
import com.anu.launcher.core.ui.LocalIconLabelStyle
import com.anu.launcher.feature.folder.LocalLauncherFolders
import com.anu.launcher.core.ui.LocalIsHomeContentVisible
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.core.ui.LocalSystemTimeChangeTick
import com.anu.launcher.feature.home.WidgetRefreshState
import com.anu.launcher.feature.home.LocalWidgetRefreshState
import com.anu.launcher.feature.notifications.LocalNotificationWidgetBehavior
import com.anu.launcher.feature.home.LocalBuiltinWidgetBridge
import com.anu.launcher.core.ui.LocalNotificationBadgesByPackage
import com.anu.launcher.feature.notifications.LocalNotifiedAppKeys
import com.anu.launcher.feature.weather.LocalWeatherDisplayOptions
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore
import com.anu.launcher.feature.weather.WeatherDisplayOptions
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.core.ui.IconBadgeAppearance
import com.anu.launcher.core.ui.LocalIconBadgeAppearance
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.core.ui.LocalOnLaunchContactDynamicAction
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.feature.drawer.DrawerProfileContext
import com.anu.launcher.feature.drawer.LocalProfileContext
import com.anu.launcher.core.ui.LocalContactDefaultActions
import com.anu.launcher.core.ui.LocalLockedAppKeys
import com.anu.launcher.feature.home.HomeScreenBoundsCallbacks
import com.anu.launcher.feature.home.HomeScreenData
import com.anu.launcher.feature.home.HomeScreenDragState
import com.anu.launcher.feature.home.HomeScreenInteractionCallbacks
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.feature.folder.FolderPreviewConfig
import com.anu.launcher.feature.folder.LocalFolderPreviewConfig
import com.anu.launcher.feature.folder.FolderPreviewSortContext
import com.anu.launcher.dialogs.LauncherDialogsHost
import com.anu.launcher.drag.LauncherDragChromeOverlay
import com.anu.launcher.drag.rememberLauncherDragSession
import com.anu.launcher.overlays.LauncherInWindowOverlays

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
    returnToLauncherTick: Int = 0,
    systemTimeChangeTick: Int = 0
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pages = stateHolder.pagesSlice
    val rootChrome = stateHolder.rootChromeSlice
    val ui = remember { LauncherUiState() }
    ui.layout.displayDensity = density.density
    val resizeUndoStack = remember { mutableStateListOf<FreeformBounds>() }
    val resizeRedoStack = remember { mutableStateListOf<FreeformBounds>() }
    var resizeDragStartBounds by remember { mutableStateOf<FreeformBounds?>(null) }
    val pushResizeUndo: (FreeformBounds) -> Unit = remember(resizeUndoStack, resizeRedoStack) {
        { before ->
            if (resizeUndoStack.lastOrNull() != before) {
                resizeUndoStack.add(before)
                if (resizeUndoStack.size > 40) resizeUndoStack.removeAt(0)
            }
            resizeRedoStack.clear()
        }
    }
    LaunchedEffect(ui.resizingWidgetId) {
        resizeUndoStack.clear()
        resizeRedoStack.clear()
        resizeDragStartBounds = null
    }

    val pagerState = rememberPagerState(
        initialPage = rootChrome.safePrimaryPageIndex,
        pageCount = { pages.size.coerceAtLeast(1) }
    )

    LaunchedEffect(stateHolder.isStateLoaded) {
        if (stateHolder.isStateLoaded) {
            val primaryIdx = stateHolder.state.safePrimaryPageIndex
            if (pagerState.currentPage != primaryIdx) {
                pagerState.scrollToPage(primaryIdx)
            }
        }
    }

    LaunchedEffect(pages.size) {
        val maxPage = (pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    val isEditLocked = rootChrome.lockLayoutEditing
    LaunchedEffect(isEditLocked) {
        if (isEditLocked) {
            ui.resizingWidgetId = null
            ui.isResizeModeActive = false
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

    val appsByKey = remember(ui.allApps) { ui.allApps.associateBy { it.key } }
    val actionHandlers = rememberLauncherActionHandlers(
        ui = ui,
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
        stateHolder = stateHolder,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        systemTimeChangeTick = systemTimeChangeTick,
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

    val isNotifServiceConnected by NotificationHub.isConnected.collectAsStateWithLifecycle()
    val hasNotificationAccess = remember(resumeTick, isNotifServiceConnected) {
        isNotifServiceConnected || NotificationHub.hasNotificationAccess(context)
    }
    val hasLockAccessibility by LauncherAccessibilityService.isConnected.collectAsStateWithLifecycle()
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
        systemTimeChangeTick = systemTimeChangeTick,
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
        val primaryIdx = stateHolder.state.safePrimaryPageIndex
        if (!hadOverlay && pagerState.currentPage != primaryIdx) {
            pagerState.animateScrollToPage(primaryIdx)
        }
    }

    LaunchedEffect(returnToLauncherTick) {
        if (returnToLauncherTick <= 0 || !stateHolder.state.settings.resetViewOnReturnToLauncher) {
            return@LaunchedEffect
        }
        ui.dismissAllModalOverlays()
        ui.isResizeModeActive = false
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

    LaunchedEffect(pages) {
        val activeCardIds = buildSet {
            pages.forEach { page ->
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
        val activePageIds = pages.mapTo(HashSet()) { it.id }
        ui.layout.pageScrollControllers.keys.toList().forEach { pid ->
            if (pid !in activePageIds) ui.layout.pageScrollControllers.remove(pid)
        }
        val pageCount = pages.size
        ui.layout.pageGridBounds.keys.toList().forEach { idx ->
            if (idx >= 0 && idx >= pageCount) ui.layout.pageGridBounds.remove(idx)
        }
        ui.layout.pageScrollOffsetProviders.keys.toList().forEach { idx ->
            if (idx >= pageCount) ui.layout.pageScrollOffsetProviders.remove(idx)
        }
    }

    LauncherBackHandler(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope
    )

    val currentPageIndex = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val dragSession = rememberLauncherDragSession(
        ui = ui,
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
    val activeDragFlags = dragSession.flags
    val onEndDragAction = dragSession.onEndDragAction
    val latestRootOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val draggedHomeItemId = activeDragFlags.draggedHomeItemId
    val draggedDrawerAppKey = activeDragFlags.draggedDrawerAppKey
    val draggedDrawerShortcutId = activeDragFlags.draggedDrawerShortcutId
    val draggedDrawerContactLookupKey = activeDragFlags.draggedDrawerContactLookupKey

    val weatherDisplayOptions = remember(
        rootChrome.weatherShowFeelsLike,
        rootChrome.weatherShowHighLow,
        rootChrome.weatherShowHumidity,
        rootChrome.weatherShowPrecipitation,
        rootChrome.weatherShowWind,
        rootChrome.weatherShowSunrise,
        rootChrome.weatherShowSunset,
        rootChrome.weatherIconStyle
    ) {
        WeatherDisplayOptions(
            showFeelsLike = rootChrome.weatherShowFeelsLike,
            showHighLow = rootChrome.weatherShowHighLow,
            showHumidity = rootChrome.weatherShowHumidity,
            showPrecipitation = rootChrome.weatherShowPrecipitation,
            showWind = rootChrome.weatherShowWind,
            showSunrise = rootChrome.weatherShowSunrise,
            showSunset = rootChrome.weatherShowSunset,
            iconStyle = rootChrome.weatherIconStyle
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

    val glassBlurEnabled = rootChrome.transparentSurfaces &&
        rootChrome.glassBlurRadiusDp > 0
    val hasExternalPinOverlay = pendingSystemPinRequest != null

    val dockAzPadSlice = stateHolder.dockAzPadSlice
    val dockAzPadRows = remember(dockAzPadSlice, ui.allApps) {
        if (!dockAzPadSlice.enabled) {
            emptyList()
        } else {
            buildDockAzPadRowsFromSlice(dockAzPadSlice, ui.allApps)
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
        rootChrome.iconBadgeSizePercent,
        rootChrome.iconBadgeOrder,
        rootChrome.pinBadgeCorner,
        rootChrome.countBadgeCorner,
        rootChrome.linkBadgeCorner,
        rootChrome.shortcutBadgeCorner,
        rootChrome.showShortcutOwnerBadge
    ) {
        IconBadgeAppearance(
            badgeSizePercent = rootChrome.iconBadgeSizePercent,
            badgeOrder = rootChrome.iconBadgeOrder,
            pinCorner = rootChrome.pinBadgeCorner,
            countCorner = rootChrome.countBadgeCorner,
            linkCorner = rootChrome.linkBadgeCorner,
            shortcutCorner = rootChrome.shortcutBadgeCorner,
            showShortcutOwnerBadge = rootChrome.showShortcutOwnerBadge
        )
    }

    val launcherDispatch = rememberLauncherCommandDispatcher(
        context = context,
        ui = ui,
        stateHolder = stateHolder,
        currentPageIndex = currentPageIndex,
        isEditLocked = isEditLocked,
        executeLauncherAction = executeLauncherAction,
        executePinnedShortcut = executePinnedShortcut,
        handleContactTap = handleContactTap,
        launchOrPreviewApp = launchOrPreviewApp,
        requestBackupLayout = requestBackupLayout,
        callbacks = callbacks
    )

    CompositionLocalProvider(
        LocalLauncherDispatch provides launcherDispatch,
        LocalWeatherDisplayOptions provides weatherDisplayOptions,
        LocalLauncherFolders provides rootChrome.folders,
        LocalFolderPreviewConfig provides remember(
            rootChrome.folderPreviewStyle,
            rootChrome.iconSizePercent,
            rootChrome.folderSortMode,
            stateHolder
        ) {
            FolderPreviewConfig(
                previewStyle = rootChrome.folderPreviewStyle,
                iconSizePercent = rootChrome.iconSizePercent,
                sortContext = FolderPreviewSortContext(
                    defaultSortMode = rootChrome.folderSortMode,
                    usageStatsProvider = { stateHolder.usageStats }
                )
            )
        },
        LocalNotificationWidgetBehavior provides notificationWidgetBehavior,
        LocalBuiltinWidgetBridge provides builtinWidgetBridge,
        LocalNotificationBadgesByPackage provides notificationBadgesByPackage,
        LocalNotifiedAppKeys provides notifiedAppKeys,
        LocalIconLabelStyle provides remember(
            rootChrome.iconLabelSizeSp,
            rootChrome.showIconLabelBackground
        ) {
            IconLabelStyle(
                sizeSp = rootChrome.iconLabelSizeSp,
                showBackground = rootChrome.showIconLabelBackground
            )
        },
        LocalIconBadgeAppearance provides iconBadgeAppearance,
        LocalLockedAppKeys provides stateHolder.appLockSlice.lockedAppKeys,
        LocalContactDefaultActions provides stateHolder.contactDefaultsSlice.contactDefaultActions,
        LocalIsLauncherStarted provides isActivityStarted,
        LocalIsHomeContentVisible provides isActivityStarted,
        LocalSystemTimeChangeTick provides systemTimeChangeTick,
        LocalWidgetRefreshState provides remember(
            themeConfigTick,
            ui.widgetPackageRefreshEpoch,
            ui.widgetPackageEpochs
        ) {
            WidgetRefreshState(
                themeEpoch = themeConfigTick,
                packageRefreshEpoch = ui.widgetPackageRefreshEpoch,
                packageEpochs = ui.widgetPackageEpochs
            )
        },
        LocalProfileContext provides remember(
            ui.deviceProfiles,
            callbacks.onToggleProfileQuietMode,
            callbacks.onOpenPrivateSpaceSettings,
            ui
        ) {
            DrawerProfileContext(
                profiles = ui.deviceProfiles,
                onToggleQuietMode = callbacks.onToggleProfileQuietMode,
                onOpenPrivateSpaceSettings = callbacks.onOpenPrivateSpaceSettings,
                onLongPressProfileApp = { app: AppInfo ->
                    ui.activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(app = app, homeItemId = null, isInDrawer = true)
                    )
                }
            )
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
            glassBlurRadiusDp = rootChrome.glassBlurRadiusDp,
            blurBehindFolder = rootChrome.blurBehindFolder,
            blurBehindAppDrawer = rootChrome.blurBehindAppDrawer,
            widgetBlurEnabled = rootChrome.widgetBlurEnabled,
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
                        if (payload.homeItemIdOrNull != ui.resizingWidgetId) {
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
                onResizeItemFreeform = { id, bounds, viewportHDp -> stateHolder.resizeHomeItemFreeform(id, bounds, viewportHDp) },
                onCommitFreeformResizeHistory = { id, before -> if (id == ui.resizingWidgetId) pushResizeUndo(before) }
            )
        }

        val isHomeContentVisible = isActivityStarted && !ui.isDrawerOpen && !ui.isPagesOverviewOpen
        CompositionLocalProvider(LocalIsHomeContentVisible provides isHomeContentVisible) {
        LauncherHomeScreenHost(
            stateHolder = stateHolder,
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
                isDropTargetActive = activeDragFlags.isOverHomeCanvas && hoverTarget != HoverTarget.BottomCancelZone,
                isDragActive = activeDragFlags.isDragActive,
                isResizeModeActive = ui.isResizeModeActive,
                getDragPositionY = getDragPositionY
            ),
            bounds = homeBoundsCallbacks,
            interactions = homeInteractionCallbacks
        )
        }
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

        val systemBarSlice = stateHolder.systemBarSlice
        LauncherSystemBarScrims(
            transparentStatusBar = systemBarSlice.transparentStatusBar,
            transparentNavigationBar = systemBarSlice.transparentNavigationBar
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
                    pages = pages
                )
            }
        }

        if (isDragSessionActive) {
            LauncherDragChromeOverlay(
                ui = ui,
                stateHolder = stateHolder,
                currentPageIndex = currentPageIndex,
                hoverTarget = hoverTarget,
                appsByKey = appsByKey,
                notifiedAppKeys = notifiedAppKeys,
                resumeTick = resumeTick
            )
        }

        val activeResizeId = ui.resizingWidgetId
        val isInteractiveLayoutEditing = ui.isResizeModeActive || activeResizeId != null || isDragSessionActive
        DisposableEffect(stateHolder, isInteractiveLayoutEditing) {
            stateHolder.setDeferLayoutSaves(isInteractiveLayoutEditing)
            onDispose {
                if (isInteractiveLayoutEditing) {
                    stateHolder.setDeferLayoutSaves(false)
                }
            }
        }
        LaunchedEffect(isDragSessionActive, activeResizeId) {
            if (activeResizeId == null) {
                resizeDragStartBounds = null
                return@LaunchedEffect
            }
            val live = stateHolder.state
            val currentItem = live.pages.asSequence().flatMap { it.items.asSequence() }
                .firstOrNull { it.id == activeResizeId }
            val currentBounds = currentItem?.freeform
            if (isDragSessionActive) {
                resizeDragStartBounds = currentBounds
            } else {
                val before = resizeDragStartBounds
                resizeDragStartBounds = null
                if (before != null && currentBounds != null && currentBounds != before) {
                    pushResizeUndo(before)
                }
            }
        }
        if (activeResizeId != null && !isDragSessionActive) {
            val liveState = stateHolder.state
            val ownerPageIdx = liveState.pages.indexOfFirst { p -> p.items.any { it.id == activeResizeId } }
            val editingItem = liveState.pages.getOrNull(ownerPageIdx)?.items?.firstOrNull { it.id == activeResizeId }
            if (editingItem != null) {
                val itemBounds = editingItem.freeform
                val sameTier = liveState.pages[ownerPageIdx].items.filter { it.pinMode == editingItem.pinMode }
                val hasOverlap = sameTier.any {
                    it.id != editingItem.id && it.freeform.overlaps(itemBounds)
                }
                val resolvedItemRect = ui.layout.resolveHomeItemBounds(
                    liveState,
                    if (editingItem.pinMode == HomeItemPinMode.ALL_PAGES) currentPageIndex else ownerPageIdx,
                    editingItem
                )
                val dockAtTop = resolvedItemRect != null && ui.rootSize.height > 0 &&
                    resolvedItemRect.center.y > ui.rootSize.height * 0.52f
                val activeSnapDp = liveState.settings.freeformSnapDp
                val ownerPage = liveState.pages[ownerPageIdx]
                val ownerViewportHDp = ui.layout.resolveViewportHeightDp(ownerPageIdx)
                val ownerMaxBottomDp = if (ownerPage.verticalScrollEnabled && !editingItem.pinMode.isPinned) {
                    FreeformConfig.MAX_CANVAS_HEIGHT_DP
                } else {
                    ownerViewportHDp
                }
                FreeformEditToolbar(
                    itemKey = editingItem.id,
                    bounds = itemBounds,
                    minWFrac = editingItem.minFreeformWFrac(),
                    minHDp = editingItem.minFreeformHDp(),
                    viewportHeightDp = ownerViewportHDp,
                    maxBottomDp = ownerMaxBottomDp,
                    snapStepDp = activeSnapDp,
                    dockAtTop = dockAtTop,
                    canUndo = resizeUndoStack.isNotEmpty(),
                    canRedo = resizeRedoStack.isNotEmpty(),
                    canBringToFront = hasOverlap && sameTier.lastOrNull()?.id != editingItem.id,
                    canSendToBack = hasOverlap && sameTier.firstOrNull()?.id != editingItem.id,
                    onUndo = {
                        if (resizeUndoStack.isNotEmpty()) {
                            val previous = resizeUndoStack.removeAt(resizeUndoStack.lastIndex)
                            resizeRedoStack.add(itemBounds)
                            if (resizeRedoStack.size > 40) resizeRedoStack.removeAt(0)
                            stateHolder.resizeHomeItemFreeform(
                                itemId = editingItem.id,
                                targetBounds = previous,
                                viewportHeightDp = ownerViewportHDp
                            )
                        }
                    },
                    onRedo = {
                        if (resizeRedoStack.isNotEmpty()) {
                            val next = resizeRedoStack.removeAt(resizeRedoStack.lastIndex)
                            resizeUndoStack.add(itemBounds)
                            if (resizeUndoStack.size > 40) resizeUndoStack.removeAt(0)
                            stateHolder.resizeHomeItemFreeform(
                                itemId = editingItem.id,
                                targetBounds = next,
                                viewportHeightDp = ownerViewportHDp
                            )
                        }
                    },
                    onNudge = { dx, dy, dw, dh, recordHistory ->
                        val changed = stateHolder.nudgeHomeItemFreeform(
                            itemId = editingItem.id,
                            dxDp = dx,
                            dyDp = dy,
                            dwDp = dw,
                            dhDp = dh,
                            pageWidthDp = ui.layout.resolvePageWidthDp(ownerPageIdx),
                            viewportHeightDp = ownerViewportHDp
                        )
                        if (changed && recordHistory) {
                            pushResizeUndo(itemBounds)
                        }
                    },
                    onSetBounds = { nextBounds ->
                        stateHolder.resizeHomeItemFreeform(
                            itemId = editingItem.id,
                            targetBounds = nextBounds,
                            viewportHeightDp = ownerViewportHDp
                        )
                    },
                    onCommitHistory = { before ->
                        pushResizeUndo(before)
                    },
                    onCycleSnapDp = {
                        val presets = FreeformConfig.SNAP_PRESETS_DP
                        val curIdx = presets.indexOf(activeSnapDp)
                        val nextSnap = presets[(curIdx + 1) % presets.size]
                        stateHolder.setFreeformSnapDp(nextSnap)
                        callbacks.onShowToast("Snap step: ${nextSnap}dp")
                    },
                    onBringToFront = {
                        stateHolder.bringHomeItemToFront(editingItem.id)
                        callbacks.onShowToast("Brought to front")
                    },
                    onSendToBack = {
                        stateHolder.sendHomeItemToBack(editingItem.id)
                        callbacks.onShowToast("Sent to back")
                    },
                    onDone = {
                        ui.resizingWidgetId = null
                        ui.isResizeModeActive = false
                    }
                )
            }
        } else if (ui.isResizeModeActive && !isDragSessionActive) {
            ResizeModeBanner(
                onDone = {
                    ui.resizingWidgetId = null
                    ui.isResizeModeActive = false
                }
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

