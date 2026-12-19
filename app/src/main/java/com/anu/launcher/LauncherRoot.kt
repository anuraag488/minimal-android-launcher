package com.anu.launcher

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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.components.LocalAppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.components.LocalIsLauncherStarted
import com.anu.launcher.ui.components.LocalWidgetThemeEpoch
import com.anu.launcher.ui.components.LocalAppPackageRefreshEpoch
import com.anu.launcher.ui.components.LocalWidgetPackageRefreshEpochs
import com.anu.launcher.ui.components.LocalNotificationCardBehavior
import com.anu.launcher.ui.components.LocalNotificationCardQuickHubBridge
import com.anu.launcher.ui.components.buildNotificationCardAzPadRows
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.computeNotifiedAppKeys
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.LocalWeatherDisplayOptions
import com.anu.launcher.ui.components.NotificationCardBehaviorConfig
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.WeatherDisplayOptions
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.DrawerAzPadOverlay
import com.anu.launcher.ui.screens.HomeScreen
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordRecentSearchItem
import com.anu.launcher.data.recordShortcutLaunch
import com.anu.launcher.data.resizeWidgetRect
import androidx.compose.runtime.mutableStateOf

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
    val haptic = LocalHapticFeedback.current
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
            ui.activeContextMenu = null
            ui.activeDrag = null
        }
    }

    LaunchedEffect(isActivityStarted) {
        if (!isActivityStarted) {
            ui.editingSmartHubWidgetId = null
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

    val pendingLegacyPinRequest by LegacyPinShortcutHub.pendingRequest.collectAsState()
    val legacyPersistVersion by LegacyPinShortcutHub.backgroundPersistVersion.collectAsState()
    LaunchedEffect(legacyPersistVersion) {
        if (legacyPersistVersion > 0) {
            stateHolder.reloadFromStorageSuspending()
            LegacyPinShortcutHub.drainBackgroundPersistedShortcuts().forEach { sc ->
                stateHolder.ensureBackgroundPersistedShortcut(sc)
            }
        }
    }
    var activeNotifications by remember { mutableStateOf(NotificationHub.notifications.value) }
    LaunchedEffect(isActivityStarted) {
        if (!isActivityStarted) return@LaunchedEffect
        NotificationHub.notifications.collect { activeNotifications = it }
    }
    LaunchedEffect(activeNotifications) {
        NotificationSnoozeStore.ensureLoadedAsync(context)
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = activeNotifications.mapTo(HashSet()) { it.key },
            context = context
        )
    }

    LaunchedEffect(isActivityStarted, NotificationSnoozeStore.entries.size) {
        if (!isActivityStarted || NotificationSnoozeStore.entries.isEmpty()) return@LaunchedEffect
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
            context = context
        )
        while (NotificationSnoozeStore.entries.isNotEmpty()) {
            delay(15_000L)
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
                context = context
            )
        }
    }
    var ruleTimeWindowTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActivityStarted, launcherState.notificationRules, ruleTimeWindowTick) {
        if (!isActivityStarted) return@LaunchedEffect
        val waitMs = NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(launcherState.notificationRules)
            ?: return@LaunchedEffect
        delay(waitMs + 500L)
        if (isActivityStarted) {
            ruleTimeWindowTick++
        }
    }
    val visibleNotifications = remember(
        activeNotifications,
        launcherState.settings.hideOngoingNotifications,
        launcherState.notificationRules,
        resumeTick,
        ruleTimeWindowTick
    ) {
        val decorated = if (launcherState.notificationRules.isEmpty()) {
            activeNotifications
        } else {
            val nowMs = System.currentTimeMillis()
            activeNotifications.map { notif ->
                val eval = NotificationRuleEngine.evaluateDisplay(
                    notification = notif,
                    rules = launcherState.notificationRules,
                    nowMillis = nowMs
                )
                notif.copy(
                    isRulePinned = eval.isPinned,
                    ruleHighlightColorArgb = eval.highlightColorArgb,
                    isRuleForceIncluded = eval.forceIncludeInCard
                )
            }
        }
        val filtered = if (launcherState.settings.hideOngoingNotifications) {
            decorated.filter {
                it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
            }
        } else {
            decorated
        }
        filtered.sortedWith(
            compareByDescending<ActiveNotificationItem> { it.isRulePinned }
                .thenByDescending { it.isMedia }
                .thenByDescending { it.postTime }
        )
    }
    val hiddenOngoingCount = (activeNotifications.size - visibleNotifications.size).coerceAtLeast(0)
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

    val appsByKey = remember(ui.allApps) { ui.allApps.associateBy { it.key } }
    val notifiedAppKeys = remember(visibleNotifications, ui.allApps) {
        computeNotifiedAppKeys(visibleNotifications, ui.allApps)
    }
    val appIconByPackage = remember(ui.allApps) { ui.allApps.associate { it.packageName to it.icon } }
    val tileDragThresholdPx = with(density) { 10.dp.toPx() }
    val folderDragThresholdPx = with(density) { 7.dp.toPx() }
    val widgetDragThresholdPx = with(density) { 4.dp.toPx() }
    val resolveDragThresholdPx: (DragPayload) -> Float = { payload ->
        when (payload) {
            is DragPayload.HomeResizable -> widgetDragThresholdPx
            is DragPayload.FolderApp, is DragPayload.FolderShortcut, is DragPayload.FolderContact, is DragPayload.FolderSubfolder -> folderDragThresholdPx
            else -> tileDragThresholdPx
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

    LaunchedEffect(launcherState.pages, launcherState.settings.showAppDrawerInSmartHub) {
        val activeWidgetIds = buildSet {
            launcherState.pages.forEach { page ->
                page.items.forEach { item ->
                    when (item) {
                        is HomeItem.AppDrawerWidget -> add(item.id)
                        is HomeItem.NotificationCard -> {
                            if (item.showAppDrawerOverride ?: launcherState.settings.showAppDrawerInSmartHub) {
                                add("hub_drawer_${item.id}")
                            }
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
        val activeNotifCardIds = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            .mapTo(HashSet()) { it.id }
        ui.layout.notifCardScrollControllers.keys.toList().forEach { id ->
            if (id !in activeNotifCardIds) ui.layout.notifCardScrollControllers.remove(id)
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

    val topZoneHeightPx = with(density) { 96.dp.toPx() }
    val effectiveTopRemoveBottomY = if (ui.layout.topActionRowBottomY > 0f) ui.layout.topActionRowBottomY + with(density) { 6.dp.toPx() } else topZoneHeightPx
    val topChromeBlockY = maxOf(effectiveTopRemoveBottomY, with(density) { 148.dp.toPx() })

    val isDragSessionActive by remember(ui) {
        derivedStateOf { ui.activeDrag != null }
    }
    LaunchedEffect(isDragSessionActive) {
        if (!isDragSessionActive) {
            ui.layout.topPagePillBounds.clear()
            ui.layout.topActionRowBottomY = 0f
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen.
    // Generous 42dp edge strip so thumbs don't fight system back gesture or phone case edges.
    val edgeMarginPx = with(density) { 42.dp.toPx() }
    val deepBezelPx = with(density) { 22.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection by remember(ui, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topChromeBlockY) {
        derivedStateOf {
            val drag = ui.activeDrag
            val width = ui.rootSize.width.toFloat()
            if (drag == null || !drag.isOverHomeCanvas || width <= 0f || drag.currentPosition.y < topChromeBlockY) {
                0
            } else if (drag.currentPosition.x < edgeMarginPx) {
                val startedInLeftEdge = drag.startPosition.x < edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x <= deepBezelPx ||
                    (drag.startPosition.x - drag.currentPosition.x) >= edgePushDeltaPx
                if (!startedInLeftEdge || pushedIntentionally) -1 else 0
            } else if (drag.currentPosition.x > width - edgeMarginPx) {
                val startedInRightEdge = drag.startPosition.x > width - edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x >= width - deepBezelPx ||
                    (drag.currentPosition.x - drag.startPosition.x) >= edgePushDeltaPx
                if (!startedInRightEdge || pushedIntentionally) +1 else 0
            } else {
                0
            }
        }
    }

    val latestPages by rememberUpdatedState(launcherState.pages)
    LaunchedEffect(dragEdgeDirection) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        while (true) {
            val pagesNow = latestPages
            val pageCount = pagesNow.size.coerceAtLeast(1)
            val current = pagerState.settledPage.coerceIn(0, pageCount - 1)
            val isCreatingNewPage = (dragEdgeDirection < 0 && current == 0) ||
                (dragEdgeDirection > 0 && current >= pageCount - 1)
            if (isCreatingNewPage && pagesNow.getOrNull(current)?.items.isNullOrEmpty()) {
                break
            }
            delay(if (isCreatingNewPage) 750L else 360L)
            val livePages = latestPages
            val liveCount = livePages.size.coerceAtLeast(1)
            val liveCurrent = pagerState.settledPage.coerceIn(0, liveCount - 1)
            if (dragEdgeDirection < 0) {
                if (liveCurrent > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent - 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(0)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    stateHolder.addHomePageAtLeft()
                    ui.activeDrag = ui.activeDrag?.let { active ->
                        active.copy(payload = shiftHomePayloadPageIndex(active.payload, +1))
                    }
                    callbacks.onShowToast("Added page on left")
                    // Let keyed HorizontalPager shift old Page 1 to index 1, then glide onto the new Page 0
                    delay(16L)
                    pagerState.animateScrollToPage(0)
                    break
                } else {
                    break
                }
            } else if (dragEdgeDirection > 0) {
                if (liveCurrent < liveCount - 1) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent + 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(liveCurrent)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val newIdx = stateHolder.addHomePage()
                    pagerState.animateScrollToPage(newIdx)
                    break
                } else {
                    break
                }
            }
        }
    }
    val drawerDropExtraPx = with(density) { 88.dp.toPx() }
    val getDrawerHomeDropY: () -> Float = {
        val activeDrawerTopY = if (ui.isDrawerOpen) ui.layout.fullDrawerTopY else ui.layout.embeddedDrawerTopY
        maxOf(effectiveTopRemoveBottomY, activeDrawerTopY + drawerDropExtraPx)
    }
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (launcherState.pages.size - 1).coerceAtLeast(0))

    val hoverTarget by remember(
        ui,
        launcherState,
        stateHolder,
        currentPageIndex,
        effectiveTopRemoveBottomY,
        drawerDropExtraPx
    ) {
        derivedStateOf {
            val drag = ui.activeDrag
            if (drag == null || !drag.hasEnteredDragMode) {
                null
            } else {
                val activeDrawerTopY = if (ui.isDrawerOpen) ui.layout.fullDrawerTopY else ui.layout.embeddedDrawerTopY
                val dropY = maxOf(effectiveTopRemoveBottomY, activeDrawerTopY + drawerDropExtraPx)
                computeHoverTarget(
                    drag = drag,
                    state = launcherState,
                    stateHolder = stateHolder,
                    currentPageIndex = currentPageIndex,
                    rootSize = ui.rootSize,
                    topZoneHeightPx = effectiveTopRemoveBottomY,
                    drawerHomeDropY = dropY,
                    gridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex],
                    pageScrollY = ui.layout.pageScrollOffsetsPx[currentPageIndex] ?: 0f,
                    homeTileBounds = ui.layout.homeTileBounds,
                    drawerTileBounds = ui.layout.drawerTileBounds,
                    topPagePillBounds = ui.layout.topPagePillBounds
                )
            }
        }
    }

    // Hovering briefly over a page pill in the Top Page Drop Bar switches to that page
    // so the user can either release immediately (quick move) or drop onto an exact cell.
    val hoveredTopPageIndex = (hoverTarget as? HoverTarget.TopPageDropZone)?.pageIndex
    LaunchedEffect(hoveredTopPageIndex) {
        val targetIdx = hoveredTopPageIndex ?: return@LaunchedEffect
        if (targetIdx == pagerState.currentPage) return@LaunchedEffect
        delay(320L)
        if (targetIdx in latestPages.indices && targetIdx != pagerState.currentPage) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val activeDragFlags by remember(ui) {
        derivedStateOf {
            val drag = ui.activeDrag
            val entered = drag?.hasEnteredDragMode == true
            val payload = if (entered) drag?.payload else null
            val homeId = when (payload) {
                is DragPayload.HomeApp -> payload.itemId
                is DragPayload.HomeFolder -> payload.itemId
                is DragPayload.HomeResizable -> payload.itemId
                is DragPayload.HomePinnedShortcut -> payload.itemId
                is DragPayload.HomeContact -> payload.itemId
                else -> null
            }
            val inDrawer = drag != null && entered && !drag.promotedToHome && (
                payload is DragPayload.DrawerFolder ||
                    payload is DragPayload.DrawerApp ||
                    payload is DragPayload.DrawerShortcut ||
                    payload is DragPayload.DrawerContact ||
                    (payload is DragPayload.FolderApp && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderShortcut && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderContact && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderSubfolder && payload.fromLocation == FolderLocation.DRAWER)
                )
            ActiveDragDerivedFlags(
                isDragActive = entered,
                isOverHomeCanvas = drag?.isOverHomeCanvas == true,
                isDraggingInDrawer = inDrawer,
                draggedHomeItemId = homeId,
                draggedDrawerAppKey = (payload as? DragPayload.DrawerApp)?.appKey,
                draggedDrawerShortcutId = (payload as? DragPayload.DrawerShortcut)?.shortcutId,
                draggedDrawerContactLookupKey = (payload as? DragPayload.DrawerContact)?.lookupKey
            )
        }
    }
    val draggedHomeItemId = activeDragFlags.draggedHomeItemId
    val draggedDrawerAppKey = activeDragFlags.draggedDrawerAppKey
    val draggedDrawerShortcutId = activeDragFlags.draggedDrawerShortcutId
    val draggedDrawerContactLookupKey = activeDragFlags.draggedDrawerContactLookupKey

    val onEndDragAction: (Boolean) -> Unit = { wasShortLongPress ->
        handleLauncherDragEnd(
            wasShortLongPress = wasShortLongPress,
            ui = ui,
            context = context,
            stateHolder = stateHolder,
            pagerState = pagerState,
            scope = scope,
            appsByKey = appsByKey,
            topZoneHeightPx = effectiveTopRemoveBottomY,
            drawerHomeDropY = getDrawerHomeDropY(),
            callbacks = callbacks
        )
    }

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

    val executeLauncherAction: (LauncherActionType) -> Unit = { action ->
        when (action) {
            LauncherActionType.LOCK_SCREEN -> callbacks.onLockScreen()
            LauncherActionType.PULL_NOTIFICATIONS -> callbacks.onPullNotifications()
            LauncherActionType.PULL_STATUS_BAR -> callbacks.onPullStatusBar()
            LauncherActionType.RECENTS -> callbacks.onOpenRecents()
            LauncherActionType.APP_DRAWER -> {
                ui.openFolderTarget = null
                ui.resizingWidgetId = null
                ui.editingSmartHubWidgetId = null
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            }
            LauncherActionType.SEARCH -> {
                ui.openFolderTarget = null
                ui.resizingWidgetId = null
                ui.editingSmartHubWidgetId = null
                ui.drawerSearchQuery = ""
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
                ui.openDialog(LauncherDialog.Settings())
            }
        }
    }

    val executePinnedShortcut: (PinnedShortcut) -> Unit = { sc ->
        stateHolder.recordShortcutLaunch(sc.id)
        val action = LauncherBuiltinShortcuts.resolveAction(sc)
        when {
            LauncherBuiltinShortcuts.isPopupWidget(sc) -> {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                ui.activePopupWidgetShortcutId = sc.id
            }
            action != null -> executeLauncherAction(action)
            LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                ui.openDialog(LauncherDialog.NotificationHistory)
            }
            else -> callbacks.onLaunchPinnedShortcut(sc)
        }
    }

    val triggerHomeGestureAction: (HomeGestureAction, String) -> Unit = { gestureAction, target ->
        when (gestureAction) {
            HomeGestureAction.NONE -> Unit
            HomeGestureAction.LAUNCH_APP -> {
                val app = appsByKey[target]
                if (app != null) {
                    ui.openFolderTarget = null
                    ui.resizingWidgetId = null
                    ui.editingSmartHubWidgetId = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                } else {
                    callbacks.onShowToast("Assigned app is unavailable")
                }
            }
            HomeGestureAction.LAUNCH_SHORTCUT -> {
                val sc = launcherState.pinnedShortcuts[target]
                if (sc != null) {
                    executePinnedShortcut(sc)
                } else {
                    callbacks.onShowToast("Assigned shortcut is unavailable")
                }
            }
            else -> gestureAction.launcherAction?.let(executeLauncherAction)
        }
    }

    val homeSwipeUpCallback: (() -> Unit)? =
        if (launcherState.settings.swipeUpHomeAction != HomeGestureAction.NONE) {
            {
                triggerHomeGestureAction(
                    launcherState.settings.swipeUpHomeAction,
                    launcherState.settings.swipeUpHomeTarget
                )
            }
        } else {
            null
        }
    val homeSwipeDownCallback: (() -> Unit)? =
        if (launcherState.settings.swipeDownHomeAction != HomeGestureAction.NONE) {
            {
                triggerHomeGestureAction(
                    launcherState.settings.swipeDownHomeAction,
                    launcherState.settings.swipeDownHomeTarget
                )
            }
        } else {
            null
        }

    val notificationCardBehavior = remember(
        launcherState.settings.showNotificationsInNotificationCard,
        launcherState.settings.showWeatherCalendarCard,
        launcherState.settings.pinWeatherCalendarInNotificationCard,
        launcherState.settings.pinNotificationsInSmartHub,
        launcherState.settings.notificationIncludePackages,
        launcherState.settings.notificationExcludePackages,
        launcherState.settings.notificationSwipeLeftAction,
        launcherState.settings.notificationSwipeRightAction,
        launcherState.settings.notificationSnoozeMinutes,
        launcherState.settings.swipeUpHomeAction,
        launcherState.settings.swipeUpHomeTarget,
        launcherState.settings.swipeDownHomeAction,
        launcherState.settings.swipeDownHomeTarget,
        launcherState.settings.showWidgetBorders,
        launcherState.settings.notificationTextScalePercent,
        launcherState.settings.notificationHeaderTextScalePercent,
        launcherState.settings.notificationTitleTextScalePercent,
        launcherState.settings.notificationBodyTextScalePercent,
        launcherState.settings.notificationImageScalePercent,
        launcherState.settings.notificationAppIconScalePercent,
        launcherState.settings.notificationThumbScalePercent,
        launcherState.settings.notificationBigPictureScalePercent,
        launcherState.settings.notificationChatPhotoScalePercent,
        launcherState.settings.showNotificationSnoozeButton,
        launcherState.settings.notificationControlButtonScalePercent,
        launcherState.settings.notificationActionButtonScalePercent,
        launcherState.settings.notificationItemSpacingDp,
        launcherState.settings.smartHubContainerSpacingDp,
        launcherState.settings.notificationCardPaddingDp,
        launcherState.settings.hideNotificationCardBackground,
        launcherState.settings.showNotificationCardHeader,
        launcherState.settings.notificationMaxVisibleCount,
        launcherState.settings.autoCollapseEmptyNotifications,
        launcherState.settings.groupNotificationsByApp,
        launcherState.settings.smartHubStickyContainerHeaders,
        launcherState.settings.smartHubPinCollapsedScrolledHeaders,
        NotificationSnoozeStore.entries.size
    ) {
        NotificationCardBehaviorConfig(
            showNotifications = launcherState.settings.showNotificationsInNotificationCard,
            showWeatherCalendarCard = launcherState.settings.showWeatherCalendarCard,
            pinWeatherCalendarAtTop = launcherState.settings.pinWeatherCalendarInNotificationCard,
            pinNotificationsAtTop = launcherState.settings.pinNotificationsInSmartHub,
            includePackages = launcherState.settings.notificationIncludePackages,
            excludePackages = launcherState.settings.notificationExcludePackages,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            onSnoozeNotification = { key, mins ->
                val targetNotif = NotificationHub.notifications.value.firstOrNull { it.key == key }
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    if (targetNotif != null) {
                        NotificationSnoozeStore.recordSnooze(targetNotif, mins, context)
                    }
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
            onSwipeUpHome = homeSwipeUpCallback,
            onSwipeDownHome = homeSwipeDownCallback,
            showWidgetBorders = launcherState.settings.showWidgetBorders,
            textScalePercent = launcherState.settings.notificationTextScalePercent,
            headerTextScalePercent = launcherState.settings.notificationHeaderTextScalePercent,
            titleTextScalePercent = launcherState.settings.notificationTitleTextScalePercent,
            bodyTextScalePercent = launcherState.settings.notificationBodyTextScalePercent,
            imageScalePercent = launcherState.settings.notificationImageScalePercent,
            appIconScalePercent = launcherState.settings.notificationAppIconScalePercent,
            thumbScalePercent = launcherState.settings.notificationThumbScalePercent,
            bigPictureScalePercent = launcherState.settings.notificationBigPictureScalePercent,
            chatPhotoScalePercent = launcherState.settings.notificationChatPhotoScalePercent,
            showSnoozeButton = launcherState.settings.showNotificationSnoozeButton,
            controlButtonScalePercent = launcherState.settings.notificationControlButtonScalePercent,
            actionButtonScalePercent = launcherState.settings.notificationActionButtonScalePercent,
            itemSpacingDp = launcherState.settings.notificationItemSpacingDp,
            containerSpacingDp = launcherState.settings.smartHubContainerSpacingDp,
            cardPaddingDp = launcherState.settings.notificationCardPaddingDp,
            hideCardBackground = launcherState.settings.hideNotificationCardBackground,
            showCardHeader = launcherState.settings.showNotificationCardHeader,
            maxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = launcherState.settings.autoCollapseEmptyNotifications,
            groupNotificationsByApp = launcherState.settings.groupNotificationsByApp,
            stickyContainerHeaders = launcherState.settings.smartHubStickyContainerHeaders,
            pinCollapsedScrolledHeaders = launcherState.settings.smartHubPinCollapsedScrolledHeaders,
            snoozedCount = NotificationSnoozeStore.entries.size,
            onOpenSnoozedQueue = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.SnoozedQueue)
            },
            onOpenNotificationHistory = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationHistory)
            },
            onOpenNotificationRules = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationRules)
            },
            onOpenAllNotifications = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.AllNotifications)
            },
            onOpenSettings = {
                ui.openFolderTarget = null
                ui.openDialog(LauncherDialog.NotificationsSectionSettings())
            },
            onRegisterScrollController = { cardId, isScrolled, scrollToTop ->
                ui.layout.notifCardScrollControllers[cardId] = isScrolled to scrollToTop
            },
            onUnregisterScrollController = { cardId ->
                ui.layout.notifCardScrollControllers.remove(cardId)
            }
        )
    }

    LaunchedEffect(visibleNotifications) {
        NotificationUiRuntimeStore.pruneSeenNotifications(visibleNotifications)
    }

    val notificationBadgesByPackage by remember(
        visibleNotifications,
        launcherState.settings.showNotificationBadges
    ) {
        derivedStateOf {
            if (!launcherState.settings.showNotificationBadges || visibleNotifications.isEmpty()) {
                emptyMap()
            } else {
                val grouped = LinkedHashMap<String, NotificationBadgeInfo>()
                visibleNotifications.forEach { notif ->
                    val unseen = !NotificationUiRuntimeStore.isNotificationSeen(notif)
                    val prev = grouped[notif.packageName]
                    grouped[notif.packageName] = if (prev == null) {
                        NotificationBadgeInfo(count = 1, hasUnseen = unseen)
                    } else {
                        NotificationBadgeInfo(count = prev.count + 1, hasUnseen = prev.hasUnseen || unseen)
                    }
                }
                grouped
            }
        }
    }

    val launchOrPreviewApp: (AppInfo) -> Unit = { app ->
        val appNotifs = visibleNotifications.filter { it.packageName == app.packageName }
        if (launcherState.settings.openNotificationDialogOnAppTap && appNotifs.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(appNotifs)
            ui.openDialog(LauncherDialog.AppNotifications(app))
        } else {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            stateHolder.recordAppLaunch(app.key)
            callbacks.onLaunchApp(app)
        }
    }

    val isDraggingOverHomeGlobal = activeDragFlags.isOverHomeCanvas
    val isDraggingDrawerAppInDrawerGlobal = activeDragFlags.isDraggingInDrawer

    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)

    val requestBackupLayout: () -> Unit = {
        val s = stateHolder.state.settings
        if (s.weatherApiKey.isNotBlank() || s.openWeatherApiKey.isNotBlank()) {
            ui.openDialog(LauncherDialog.BackupExportConfirm)
        } else {
            callbacks.onBackupLayout(false)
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
        resolveDragThresholdPx = resolveDragThresholdPx,
        getDrawerHomeDropY = getDrawerHomeDropY,
        onEndDragAction = onEndDragAction,
        callbacks = callbacks
    )

    val glassBlurEnabled = launcherState.settings.themeMode == ThemeModeOption.TRANSPARENT &&
        launcherState.settings.glassBlurRadiusDp > 0
    val hasExternalPinOverlay = pendingSystemPinRequest != null || pendingLegacyPinRequest != null

    val anyNotifCardHasSearch = remember(launcherState.settings.notificationCardSearchPosition, launcherState.pages) {
        launcherState.settings.notificationCardSearchPosition != NotificationCardSearchPosition.OFF ||
            launcherState.pages.any { p ->
                p.items.any {
                    it is HomeItem.NotificationCard &&
                        it.searchPositionOverride != null &&
                        it.searchPositionOverride != NotificationCardSearchPosition.OFF
                }
            }
    }
    val notifCardAzPadRows = remember(
        anyNotifCardHasSearch,
        ui.allApps,
        launcherState.folders,
        launcherState.pinnedShortcuts,
        launcherState.cachedContacts,
        launcherState.drawerShortcutIds,
        launcherState.drawerContactLookupKeys,
        launcherState.hiddenDrawerItemKeys
    ) {
        if (!anyNotifCardHasSearch) {
            emptyList()
        } else {
            buildNotificationCardAzPadRows(launcherState, ui.allApps)
        }
    }

    val notificationCardQuickHubBridge = rememberQuickHubBridge(
        launcherState = launcherState,
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        notifiedAppKeys = notifiedAppKeys,
        notifCardAzPadRows = notifCardAzPadRows,
        onLaunchApp = { app -> latestLaunchOrPreviewApp(app) },
        onExecutePinnedShortcut = { sc -> executePinnedShortcut(sc) },
        onRequestBackupLayout = requestBackupLayout,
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
        LocalNotificationCardBehavior provides notificationCardBehavior,
        LocalNotificationCardQuickHubBridge provides notificationCardQuickHubBridge,
        LocalNotificationBadgesByPackage provides notificationBadgesByPackage,
        LocalNotifiedAppKeys provides notifiedAppKeys,
        LocalIconLabelSizeSp provides launcherState.settings.iconLabelSizeSp,
        LocalShowIconLabelBackground provides launcherState.settings.showIconLabelBackground,
        LocalIconBadgeAppearance provides iconBadgeAppearance,
        LocalAppDrawerWidgetHostBridge provides appDrawerWidgetBridge,
        LocalIsLauncherStarted provides isActivityStarted,
        LocalWidgetThemeEpoch provides themeConfigTick,
        LocalAppPackageRefreshEpoch provides ui.widgetPackageRefreshEpoch,
        LocalWidgetPackageRefreshEpochs provides ui.widgetPackageEpochs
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
            widgetBlurEnabled = launcherState.settings.widgetBlurEnabled,
            hasExternalPinOverlay = hasExternalPinOverlay,
            isDraggingOverHome = isDraggingOverHomeGlobal,
            onUpdateWindowBackdropBlur = callbacks.onUpdateWindowBackdropBlur
        ) {
        HomeScreen(
            state = launcherState,
            pagerState = pagerState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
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
            resizingWidgetId = ui.resizingWidgetId,
            isEditingSmartHubCanvas = !ui.editingSmartHubWidgetId.isNullOrBlank(),
            draggedHomeItemId = draggedHomeItemId,
            hoverTarget = hoverTarget,
            isDropTargetActive = activeDragFlags.isOverHomeCanvas && hoverTarget != HoverTarget.BottomCancelZone,
            isDragActive = activeDragFlags.isDragActive,
            getDragPositionY = { ui.activeDrag?.takeIf { it.isOverHomeCanvas }?.currentPosition?.y },
            onRegisterGridBounds = { pageIdx, rect -> ui.layout.pageGridBounds[pageIdx] = rect },
            onRegisterPageScrollY = { pageIdx, scrollY -> ui.layout.pageScrollOffsetsPx[pageIdx] = scrollY },
            onRegisterPageScrollController = { pageId, isScrolled, scrollToTop ->
                ui.layout.pageScrollControllers[pageId] = isScrolled to scrollToTop
            },
            onUnregisterPageScrollController = { pageId ->
                ui.layout.pageScrollControllers.remove(pageId)
            },
            onRegisterTileBounds = { pageIdx, itemId, rect -> ui.layout.homeTileBounds["$pageIdx:$itemId"] = rect },
            onUnregisterTileBounds = { pageIdx, itemId -> ui.layout.homeTileBounds.remove("$pageIdx:$itemId") },
            onDoubleTapEmptySpace = {
                triggerHomeGestureAction(
                    launcherState.settings.doubleTapHomeAction,
                    launcherState.settings.doubleTapHomeTarget
                )
            },
            onLongPressEmptySpace = {
                val touch = ui.layout.lastTouchRootPos
                val hitWidget = if (!isEditLocked && touch != null) {
                    launcherState.pages.getOrNull(currentPageIndex)?.items
                        ?.asReversed()
                        ?.firstOrNull { item ->
                            item is HomeItem.Resizable &&
                                ui.layout.homeTileBounds["$currentPageIndex:${item.id}"]?.contains(touch) == true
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
                triggerHomeGestureAction(
                    launcherState.settings.swipeUpHomeAction,
                    launcherState.settings.swipeUpHomeTarget
                )
            },
            onSwipeDownHome = {
                triggerHomeGestureAction(
                    launcherState.settings.swipeDownHomeAction,
                    launcherState.settings.swipeDownHomeTarget
                )
            },
            onLaunchApp = { app ->
                launchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc -> executePinnedShortcut(sc) },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                val anchor = ui.layout.resolveHomeFolderRect(launcherState, currentPageIndex, folder.id)
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.HOME,
                    anchorRect = anchor,
                    touchPosition = ui.layout.lastTouchRootPos
                )
            },
            onStartHomeDrag = { payload, startPos ->
                if (isEditLocked) {
                    ui.resizingWidgetId = null
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                } else {
                    if (payload !is DragPayload.HomeResizable) {
                        ui.resizingWidgetId = null
                    }
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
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
            onEndHomeDrag = onEndDragAction,
            onCancelHomeDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onLongPressWidget = { widgetId ->
                if (isEditLocked) {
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
            onClearAllClearableNotifications = { NotificationHub.clearAllClearable() },
            onClickFolderInWidget = { folder, anchor ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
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
                ui.isPagesOverviewOpen = true
            }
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
                onEndDragAction = onEndDragAction,
                callbacks = callbacks
            )
        }

        LauncherSystemBarScrims(
            transparentStatusBar = launcherState.settings.transparentStatusBar,
            transparentNavigationBar = launcherState.settings.transparentNavigationBar
        )

        LauncherWidgetAzPadOverlayHost(
            ui = ui,
            dimBackground = launcherState.settings.drawerAzPadDimBackground,
            widthPercent = launcherState.settings.drawerAzPadWidthPercent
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
        allActiveNotifications = activeNotifications,
        visibleNotifications = visibleNotifications,
        callbacks = callbacks
    )
    }
}

private data class ActiveDragDerivedFlags(
    val isDragActive: Boolean = false,
    val isOverHomeCanvas: Boolean = false,
    val isDraggingInDrawer: Boolean = false,
    val draggedHomeItemId: String? = null,
    val draggedDrawerAppKey: String? = null,
    val draggedDrawerShortcutId: String? = null,
    val draggedDrawerContactLookupKey: String? = null
)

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
        (hasExternalPinOverlay || ui.hasGlassBackdropOverlay)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val blurPx = animatedHomeBlurDpState.value.toPx()
                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
                    BlurEffect(blurPx, blurPx, TileMode.Decal)
                } else {
                    null
                }
            }
    ) {
        content()
    }
}
