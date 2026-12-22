package com.anu.launcher

import com.anu.launcher.ui.components.LauncherSettingsSection

import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.LocalAppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.ui.components.LocalIsLauncherStarted
import com.anu.launcher.ui.components.LocalWidgetThemeEpoch
import com.anu.launcher.ui.components.LocalAppPackageRefreshEpoch
import com.anu.launcher.ui.components.LocalWidgetPackageRefreshEpochs
import com.anu.launcher.ui.components.LocalSmartHubBehavior
import com.anu.launcher.ui.components.LocalSmartHubBridge
import com.anu.launcher.ui.components.buildSmartHubAzPadRows
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.LocalWeatherDisplayOptions
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.WeatherDisplayOptions
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.DrawerAzPadOverlay
import com.anu.launcher.ui.screens.HomeScreen
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlin.math.roundToInt
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordRecentlyUsedItem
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
import com.anu.launcher.ui.screens.HomeScreenFeedCallbacks
import com.anu.launcher.ui.screens.HomeScreenInteractionCallbacks
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.ui.components.LocalFolderPreviewStyle
import com.anu.launcher.ui.components.FolderPreviewSortContext
import com.anu.launcher.ui.components.LocalFolderPreviewSortContext
import com.anu.launcher.ui.components.LocalIconSizePercent

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    homeButtonPressTick: Int = 0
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
            ui.editingSmartHubWidgetId = null
            ui.isMovingFloatingSearch = false
            ui.activeContextMenu = null
            ui.activeDrag = null
        }
    }

    LaunchedEffect(isActivityStarted) {
        if (!isActivityStarted) {
            ui.editingSmartHubWidgetId = null
            ui.isMovingFloatingSearch = false
            if (stateHolder.state.settings.lockHiddenItemsVault) {
                ui.widgetFilterModes.entries
                    .filter { it.value == DrawerFilterMode.HIDDEN }
                    .map { it.key }
                    .forEach { ui.widgetFilterModes.remove(it) }
            }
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
    val smartHubBehavior = notifUi.smartHubBehavior
    val notificationBadgesByPackage = notifUi.notificationBadgesByPackage

    val hasNotificationAccess = remember(resumeTick, activeNotifications) {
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
    val appIconByPackage = remember(ui.allApps) { ui.allApps.associate { it.packageName to it.icon } }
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

    LaunchedEffect(pagerState.currentPage) {
        ui.activeWidgetAzPadOverlay = null
        ui.editingSmartHubWidgetId = null
        val prevFocused = ui.focusedDrawerWidgetId
        if (prevFocused != null) {
            ui.focusedDrawerWidgetId = null
            keyboardController?.hide()
            focusManager.clearFocus()
            ui.layout.drawerWidgetSearchOverlayClosers[prevFocused]?.second?.invoke()
        }
    }

    LaunchedEffect(launcherState.pages, launcherState.smartHubBuiltins) {
        val activeWidgetIds = buildSet {
            launcherState.pages.forEach { page ->
                page.items.forEach { item ->
                    when (item) {
                        is HomeItem.BuiltinWidget -> if (item.type == BuiltinWidgetType.APP_DRAWER) add(item.id)
                        is HomeItem.SmartHub -> {
                            launcherState.activeBuiltinsForHub(item)
                                .filter { it.type == BuiltinWidgetType.APP_DRAWER }
                                .forEach { bw -> add("hub_drawer_${item.id}_${bw.id}") }
                        }
                        else -> Unit
                    }
                }
            }
        }
        ui.widgetSearchQueries.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetSearchQueries.remove(id)
        }
        ui.widgetAzFilterLetters.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetAzFilterLetters.remove(id)
        }
        ui.widgetFilterModes.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetFilterModes.remove(id)
        }
        ui.layout.drawerWidgetScrollControllers.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.layout.drawerWidgetScrollControllers.remove(id)
        }
        ui.layout.drawerWidgetSearchOverlayClosers.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.layout.drawerWidgetSearchOverlayClosers.remove(id)
        }
        val activeSmartHubIds = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filter { it is HomeItem.SmartHub || (it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.NOTIFICATIONS) }
            .mapTo(HashSet()) { it.id }
        ui.layout.smartHubScrollControllers.keys.toList().forEach { id ->
            if (id !in activeSmartHubIds) ui.layout.smartHubScrollControllers.remove(id)
        }
        if (stateHolder.isStateLoaded) {
            NotificationUiRuntimeStore.pruneOrphanedCardStates(context, activeSmartHubIds)
        }
        val activePageIds = launcherState.pages.mapTo(HashSet()) { it.id }
        ui.layout.pageScrollControllers.keys.toList().forEach { pid ->
            if (pid !in activePageIds) ui.layout.pageScrollControllers.remove(pid)
        }
    }

    LauncherBackHandler(
        ui = ui,
        launcherState = launcherState,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        keyboardController = keyboardController,
        focusManager = focusManager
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
    val activeDragFlags = dragSession.flags
    val getDrawerHomeDropY = dragSession.getDrawerHomeDropY
    val onEndDragAction = dragSession.onEndDragAction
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
        launcherState.settings.weatherShowSunset
    ) {
        WeatherDisplayOptions(
            showFeelsLike = launcherState.settings.weatherShowFeelsLike,
            showHighLow = launcherState.settings.weatherShowHighLow,
            showHumidity = launcherState.settings.weatherShowHumidity,
            showPrecipitation = launcherState.settings.weatherShowPrecipitation,
            showWind = launcherState.settings.weatherShowWind,
            showSunrise = launcherState.settings.weatherShowSunrise,
            showSunset = launcherState.settings.weatherShowSunset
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
            if (s.weatherApiKey.isNotBlank() || s.openWeatherApiKey.isNotBlank()) {
                ui.openDialog(LauncherDialog.BackupExportConfirm)
            } else {
                callbacks.onBackupLayout(false)
            }
        }
    }

    val appDrawerWidgetBridge = rememberAppDrawerWidgetBridge(
        ui = ui,
        stateHolder = stateHolder,
        hasContactsPermission = hasContactsPermission,
        resumeTick = resumeTick,
        homeSwipeDownCallback = homeSwipeDownCallback,
        homeSwipeUpCallback = homeSwipeUpCallback,
        isDraggingOverHomeGlobal = isDraggingOverHomeGlobal,
        isDraggingDrawerAppInDrawerGlobal = isDraggingDrawerAppInDrawerGlobal,
        draggedDrawerAppKey = draggedDrawerAppKey,
        draggedDrawerShortcutId = draggedDrawerShortcutId,
        draggedDrawerContactLookupKey = draggedDrawerContactLookupKey,
        hoverTarget = hoverTarget,
        appsByKey = appsByKey,
        requestBackupLayout = requestBackupLayout,
        launchOrPreviewApp = launchOrPreviewApp,
        executePinnedShortcut = executePinnedShortcut,
        onOpenContact = handleContactTap,
        resolveDragThresholdPx = resolveDragThresholdPx,
        getDrawerHomeDropY = getDrawerHomeDropY,
        onEndDragAction = onEndDragAction,
        callbacks = callbacks
    )

    val glassBlurEnabled = launcherState.settings.transparentSurfaces &&
        launcherState.settings.glassBlurRadiusDp > 0
    val hasExternalPinOverlay = pendingSystemPinRequest != null || pendingLegacyPinRequest != null

    val anySmartHubHasSearch = launcherState.settings.floatingSearchEnabled /* standalone_floating_search_az */
    val smartHubAzPadRows = remember(
        anySmartHubHasSearch,
        ui.allApps,
        launcherState.folders,
        launcherState.pinnedShortcuts,
        launcherState.cachedContacts,
        launcherState.drawerShortcutIds,
        launcherState.drawerContactLookupKeys,
        launcherState.pinnedDrawerItemOrder,
        launcherState.hiddenDrawerItemKeys
    ) {
        if (!anySmartHubHasSearch) {
            emptyList()
        } else {
            buildSmartHubAzPadRows(launcherState, ui.allApps)
        }
    }

    val smartHubBridge = rememberSmartHubBridge(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        notifiedAppKeys = notifiedAppKeys,
        smartHubAzPadRows = smartHubAzPadRows,
        onLaunchApp = launchOrPreviewApp,
        onExecutePinnedShortcut = executePinnedShortcut,
        onOpenContact = handleContactTap,
        onRequestBackupLayout = requestBackupLayout,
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

    CompositionLocalProvider(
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
        LocalSmartHubBehavior provides smartHubBehavior,
        LocalSmartHubBridge provides smartHubBridge,
        LocalNotificationBadgesByPackage provides notificationBadgesByPackage,
        LocalNotifiedAppKeys provides notifiedAppKeys,
        LocalIconLabelSizeSp provides launcherState.settings.iconLabelSizeSp,
        LocalShowIconLabelBackground provides launcherState.settings.showIconLabelBackground,
        LocalIconBadgeAppearance provides iconBadgeAppearance,
        LocalLockedAppKeys provides stateHolder.appLockSlice.lockedAppKeys,
        LocalContactDefaultActions provides stateHolder.contactDefaultsSlice.contactDefaultActions,
        LocalAppDrawerWidgetHostBridge provides appDrawerWidgetBridge,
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
                    ui.layout.lastTouchRootPos = down.position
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
        val homeGridLocked = stateHolder.homeGridSettingsSlice.lockLayoutEditing
        val latestGestureSettings by rememberUpdatedState(gestureSettings)
        val latestHomeGridLocked by rememberUpdatedState(homeGridLocked)
        val latestCurrentPageIndex by rememberUpdatedState(currentPageIndex)
        val latestAppsByKey by rememberUpdatedState(appsByKey)
        val latestTriggerHomeGesture by rememberUpdatedState(triggerHomeGestureAction)
        val latestExecutePinnedShortcut by rememberUpdatedState(executePinnedShortcut)
        val latestHandleContactTap by rememberUpdatedState(handleContactTap)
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
            ) /* clean_home_bounds_cb */
        }
        val homeInteractionCallbacks = remember(ui, stateHolder, callbacks, launchOrPreviewApp) {
            HomeScreenInteractionCallbacks(
                onDoubleTapEmptySpace = {
                    val gs = latestGestureSettings
                    latestTriggerHomeGesture(gs.doubleTapHomeAction, gs.doubleTapHomeTarget)
                },
                onLongPressEmptySpace = {
                    val touch = ui.layout.lastTouchRootPos
                    val pageIdx = latestCurrentPageIndex
                    val hitWidget = if (!latestHomeGridLocked && touch != null) {
                        stateHolder.state.pages.getOrNull(pageIdx)?.items
                            ?.asReversed()
                            ?.firstOrNull { item ->
                                item is HomeItem.Resizable && /* pure_math_empty_lp */
                                    ui.layout.resolveHomeItemBounds(stateHolder.state, pageIdx, item)
                                        ?.contains(touch) == true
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
                onLaunchApp = launchOrPreviewApp,
                onLaunchPinnedShortcut = { sc -> latestExecutePinnedShortcut(sc) },
                onOpenContact = { contact -> latestHandleContactTap(contact) },
                onFolderClick = { folder ->
                    stateHolder.recordRecentlyUsedItem(RecentlyUsedItem.Folder(folder.id))
                    val anchor = ui.layout.resolveHomeFolderRect(stateHolder.state, latestCurrentPageIndex, folder.id)
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = folder.id,
                        location = FolderLocation.HOME,
                        anchorRect = anchor,
                        touchPosition = ui.layout.lastTouchRootPos
                    )
                },
                onStartHomeDrag = { payload, startPos ->
                    if (latestHomeGridLocked) {
                        ui.resizingWidgetId = null
                        ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
                    } else {
                        if (payload !is DragPayload.HomeResizable) {
                            ui.resizingWidgetId = null
                        }
                        ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = latestResolveDragThresholdPx(payload))
                        ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
                    }
                },
                onHomeDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val next = current.copy(
                            currentPosition = current.currentPosition + delta,
                            totalDistancePx = nextDist
                        )
                        if (next.hasEnteredDragMode) {
                            ui.dismissImmediateOverlays()
                        }
                        next
                    }
                },
                onEndHomeDrag = { wasShort -> latestOnEndDragAction(wasShort) },
                onCancelHomeDrag = {
                    val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                    ui.activeDrag = null
                    if (wasDragging) {
                        ui.dismissImmediateOverlays()
                        stateHolder.pruneEmptyPagesIfEnabled()
                    }
                },
                onLongPressWidget = { widgetId ->
                    if (latestHomeGridLocked) {
                        callbacks.onShowToast("Layout editing is locked")
                    } else {
                        ui.resizingWidgetId = null
                        ui.activeContextMenu = ContextMenuTarget.HomeWidget(widgetId)
                    }
                },
                onFinishResizeWidget = { ui.resizingWidgetId = null },
                onResizeWidgetRect = { id, newRect -> stateHolder.resizeWidgetRect(id, newRect) },
                onRebindHomeWidgetClick = { widgetItem ->
                    widgetItem.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(widgetItem.id))
                    }
                },
                onClickFolderInWidget = { folder, anchor ->
                    stateHolder.recordRecentlyUsedItem(RecentlyUsedItem.Folder(folder.id))
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = folder.id,
                        location = FolderLocation.DRAWER,
                        anchorRect = anchor,
                        touchPosition = ui.layout.lastTouchRootPos
                    )
                },
                onOpenPagesOverview = {
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.editingSmartHubWidgetId = null
                    ui.isMovingFloatingSearch = false
                    ui.isPagesOverviewOpen = true
                },
                onOpenFloatingSearchSettings = {
                    ui.isMovingFloatingSearch = false
                    ui.openSettings(LauncherSettingsSection.FLOATING_SEARCH)
                },
                onEnterMoveFloatingSearch = {
                    if (latestHomeGridLocked) {
                        callbacks.onShowToast("Layout editing is locked")
                    } else {
                        ui.resizingWidgetId = null
                        ui.editingSmartHubWidgetId = null
                        ui.isMovingFloatingSearch = true
                    }
                },
                onMoveFloatingSearchFraction = { xFrac, yFrac ->
                    stateHolder.updateSettings {
                        copy(
                            floatingSearchPosXFraction = xFrac.coerceIn(0f, 1f),
                            floatingSearchPosYFraction = yFrac.coerceIn(0f, 1f)
                        )
                    }
                },
                onFinishMoveFloatingSearch = { ui.isMovingFloatingSearch = false }
            )
        }
        val homeFeedCallbacks = remember(ui, callbacks) {
            HomeScreenFeedCallbacks(
                onRefreshWeather = { ui.weatherRefreshTick++ },
                onConfigureWeather = { ui.openDialog(LauncherDialog.WeatherConfig) },
                onRequestLocationPermission = callbacks.onRequestLocationPermission,
                onOpenWeatherDetails = {
                    val loc = when (val ws = ui.weatherState) {
                        is WeatherUiState.Loaded -> ws.snapshot.locationName
                        is WeatherUiState.Loading -> ws.previous?.locationName
                        is WeatherUiState.Error -> ws.previous?.locationName
                        else -> null
                    }
                    callbacks.onOpenWeatherDetails(loc)
                },
                onRequestCalendarPermission = callbacks.onRequestCalendarPermission,
                onOpenCalendarEvent = callbacks.onOpenCalendarEvent,
                onOpenCalendarApp = callbacks.onOpenCalendarApp,
                onRequestNotificationAccess = callbacks.onOpenNotificationAccessSettings,
                onOpenNotification = callbacks.onOpenNotification,
                onTriggerNotificationAction = callbacks.onTriggerNotificationAction,
                onSendDirectReply = callbacks.onSendDirectReply,
                onDismissNotification = { key -> NotificationHub.dismiss(key) },
                onCreateRuleFromNotification = { notif ->
                    ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromNotification = notif)))
                },
                onClearAllClearableNotifications = { NotificationHub.clearAllClearable() }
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
                upcomingCalendarEvents = ui.upcomingCalendarEvents
            ),
            drag = HomeScreenDragState(
                resizingWidgetId = ui.resizingWidgetId,
                isEditingSmartHubCanvas = !ui.editingSmartHubWidgetId.isNullOrBlank(),
                isMovingFloatingSearch = ui.isMovingFloatingSearch,
                draggedHomeItemId = draggedHomeItemId,
                hoverTarget = hoverTarget,
                isDropTargetActive = activeDragFlags.isOverHomeCanvas && hoverTarget != HoverTarget.BottomCancelZone,
                isDragActive = activeDragFlags.isDragActive,
                getDragPositionY = getDragPositionY
            ),
            bounds = homeBoundsCallbacks,
            interactions = homeInteractionCallbacks,
            feeds = homeFeedCallbacks
        )
        }

        if (ui.isDrawerOpen) {
            LauncherAppDrawerOverlayHost(
                ui = ui,
                stateHolder = stateHolder,
                launcherState = launcherState,
                appsByKey = appsByKey,
                hasContactsPermission = hasContactsPermission,
                visibleNotifications = visibleNotifications,
                resumeTick = resumeTick,
                isDraggingOverHomeGlobal = isDraggingOverHomeGlobal,
                isDraggingDrawerAppInDrawerGlobal = isDraggingDrawerAppInDrawerGlobal,
                draggedDrawerAppKey = draggedDrawerAppKey,
                draggedDrawerShortcutId = draggedDrawerShortcutId,
                draggedDrawerContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                isEditLocked = isEditLocked,
                resolveDragThresholdPx = resolveDragThresholdPx,
                getDrawerHomeDropY = getDrawerHomeDropY,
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

        val drawerSettingsSlice = stateHolder.appDrawerSettingsSlice
        LauncherWidgetAzPadOverlayHost(
            ui = ui,
            dimBackground = drawerSettingsSlice.azPadDimBackground,
            widthPercent = drawerSettingsSlice.azPadWidthPercent
        )

        if (dragEdgeDirection != 0) {
            LauncherDragEdgeIndicator(
                dragEdgeDirection = dragEdgeDirection,
                currentPageIndex = currentPageIndex,
                launcherState = launcherState
            )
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

        if (ui.isPagesOverviewOpen) {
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
            getTopZoneHeightPx = getDrawerHomeDropY,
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
    val padState = ui.activeWidgetAzPadOverlay ?: return
    if (ui.isDrawerOpen) return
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val animatedHomeBlurDpState = animateDpAsState(
        targetValue = targetGlassBlurDp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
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
