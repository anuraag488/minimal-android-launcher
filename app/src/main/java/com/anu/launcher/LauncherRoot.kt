package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.components.AppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LocalAppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.components.LocalIsLauncherStarted
import com.anu.launcher.ui.components.LocalWidgetThemeEpoch
import com.anu.launcher.ui.components.LocalAppPackageRefreshEpoch
import com.anu.launcher.ui.components.LocalNotificationCardBehavior
import com.anu.launcher.ui.components.LocalNotificationCardQuickHubBridge
import com.anu.launcher.ui.components.NotificationCardQuickHubBridge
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
import com.anu.launcher.ui.components.HomePagesOverviewOverlay
import com.anu.launcher.ui.components.PopupWidgetDialog
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.screens.DrawerAzPadOverlay
import com.anu.launcher.ui.screens.HomeScreen
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance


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
    val palette = LocalLauncherPalette.current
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
            ui.widgetMenuTargetId = null
            ui.widgetMenuSmartHubContainerToken = null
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
            stateHolder.reloadFromStorage()
            LegacyPinShortcutHub.drainBackgroundPersistedShortcuts().forEach { sc ->
                stateHolder.ensureBackgroundPersistedShortcut(sc)
            }
        }
    }
    val activeNotifications by NotificationHub.notifications.collectAsState()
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
    val visibleNotifications = remember(
        activeNotifications,
        launcherState.settings.hideOngoingNotifications,
        launcherState.notificationRules,
        resumeTick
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
        launcherState = launcherState,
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
            ui.drawerWidgetSearchOverlayClosers[prevFocused]?.second?.invoke()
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
        ui.drawerWidgetScrollControllers.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.drawerWidgetScrollControllers.remove(id)
        }
        ui.drawerWidgetSearchOverlayClosers.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.drawerWidgetSearchOverlayClosers.remove(id)
        }
        val activeNotifCardIds = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            .mapTo(HashSet()) { it.id }
        ui.notifCardScrollControllers.keys.toList().forEach { id ->
            if (id !in activeNotifCardIds) ui.notifCardScrollControllers.remove(id)
        }
        val activePageIds = launcherState.pages.mapTo(HashSet()) { it.id }
        ui.pageScrollControllers.keys.toList().forEach { pid ->
            if (pid !in activePageIds) ui.pageScrollControllers.remove(pid)
        }
    }

    BackHandler(enabled = true) {
        val currentPage = launcherState.pages.getOrNull(pagerState.currentPage)
        val currentPageDrawerWidgetIds = buildList {
            currentPage?.items?.forEach { item ->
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
        val activeSearchWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            !ui.widgetSearchQueries[id].isNullOrEmpty()
        }
        val activeAzWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            !ui.widgetAzFilterLetters[id].isNullOrEmpty()
        }
        val activeFilteredWidgetId = currentPageDrawerWidgetIds.firstOrNull { id ->
            val m = ui.widgetFilterModes[id]
            m != null && m != DrawerFilterMode.ALL
        }
        val closeFullDrawerSearchOverlayAction = ui.fullDrawerSearchOverlayCloser
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val closeWidgetSearchOverlayAction = currentPageDrawerWidgetIds.firstNotNullOfOrNull { id ->
            val closer = ui.drawerWidgetSearchOverlayClosers[id]
            if (closer != null && closer.first()) closer.second else null
        }
        val scrolledFullDrawerAction = ui.fullDrawerScrollController
            ?.takeIf { ui.isDrawerOpen && it.first() }
            ?.second
        val scrolledDrawerWidgetAction = currentPageDrawerWidgetIds.firstNotNullOfOrNull { id ->
            val controller = ui.drawerWidgetScrollControllers[id]
            if (controller != null && controller.first()) controller.second else null
        }
        val currentPageNotifCardIds = currentPage
            ?.items
            ?.filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            ?.mapTo(HashSet()) { it.id }
            .orEmpty()
        val hasExpandedAutoCollapseOnPage = launcherState.settings.collapseAutoCollapseContainersOnBack &&
            currentPageNotifCardIds.isNotEmpty() &&
            NotificationUiRuntimeStore.hasExpandedAutoCollapseSections(currentPageNotifCardIds)
        val scrolledNotifCardAction = currentPage
            ?.items
            ?.filter { it is HomeItem.NotificationCard || it is HomeItem.NotificationsWidget }
            ?.firstNotNullOfOrNull { card ->
                val controller = ui.notifCardScrollControllers[card.id]
                if (controller != null && controller.first()) controller.second else null
            }
        val scrolledVerticalPageAction = currentPage
            ?.let { page ->
                val controller = ui.pageScrollControllers[page.id]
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
            ui.widgetMenuTargetId != null -> {
                ui.widgetMenuTargetId = null
                ui.widgetMenuSmartHubContainerToken = null
            }
            ui.canvasWidgetMenuTarget != null -> ui.canvasWidgetMenuTarget = null
            ui.contactMenuTarget != null -> ui.contactMenuTarget = null
            ui.shortcutMenuTarget != null -> ui.shortcutMenuTarget = null
            ui.appMenuTarget != null -> ui.appMenuTarget = null
            ui.folderOptionsTarget != null -> ui.folderOptionsTarget = null
            ui.openFolderStack.size > 1 -> ui.popFolder()
            ui.openFolderTarget != null -> ui.openFolderTarget = null
            ui.editingSmartHubWidgetId != null -> ui.editingSmartHubWidgetId = null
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
                stateHolder.setDrawerSortMode(DrawerSortMode.SMART)
            }
            scrolledFullDrawerAction != null -> {
                scrolledFullDrawerAction()
            }
            ui.isDrawerOpen -> {
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            }
            activeSearchWidgetId != null -> {
                ui.widgetSearchQueries.remove(activeSearchWidgetId)
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
                ui.drawerWidgetSearchOverlayClosers[activeSearchWidgetId]?.second?.invoke()
            }
            ui.focusedDrawerWidgetId != null -> {
                val prevFocused = ui.focusedDrawerWidgetId
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
                if (prevFocused != null) {
                    ui.drawerWidgetSearchOverlayClosers[prevFocused]?.second?.invoke()
                }
            }
            closeWidgetSearchOverlayAction != null -> closeWidgetSearchOverlayAction()
            activeAzWidgetId != null -> {
                ui.widgetAzFilterLetters.remove(activeAzWidgetId)
            }
            activeFilteredWidgetId != null -> {
                ui.widgetFilterModes.remove(activeFilteredWidgetId)
            }
            currentPageDrawerWidgetIds.isNotEmpty() &&
                launcherState.settings.resetDrawerSortOnBack &&
                launcherState.settings.drawerSortMode != DrawerSortMode.SMART -> {
                stateHolder.setDrawerSortMode(DrawerSortMode.SMART)
            }
            scrolledDrawerWidgetAction != null -> {
                scrolledDrawerWidgetAction()
            }
            hasExpandedAutoCollapseOnPage -> {
                NotificationUiRuntimeStore.collapseAllAutoCollapseSections(currentPageNotifCardIds)
            }
            scrolledNotifCardAction != null -> {
                scrolledNotifCardAction()
            }
            scrolledVerticalPageAction != null -> {
                scrolledVerticalPageAction()
            }
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch {
                pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
            }
        }
    }

    val topZoneHeightPx = with(density) { 96.dp.toPx() }
    val effectiveTopRemoveBottomY = if (ui.topActionRowBottomY > 0f) ui.topActionRowBottomY + with(density) { 6.dp.toPx() } else topZoneHeightPx
    val topChromeBlockY = maxOf(effectiveTopRemoveBottomY, with(density) { 148.dp.toPx() })

    LaunchedEffect(ui.activeDrag == null) {
        if (ui.activeDrag == null) {
            ui.topPagePillBounds.clear()
            ui.topActionRowBottomY = 0f
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen.
    // Generous 42dp edge strip so thumbs don't fight system back gesture or phone case edges.
    val edgeMarginPx = with(density) { 42.dp.toPx() }
    val deepBezelPx = with(density) { 22.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection = remember(ui.activeDrag, ui.rootSize, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topChromeBlockY) {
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
        val activeDrawerTopY = if (ui.isDrawerOpen) ui.fullDrawerTopY else ui.embeddedDrawerTopY
        maxOf(effectiveTopRemoveBottomY, activeDrawerTopY + drawerDropExtraPx)
    }
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (launcherState.pages.size - 1).coerceAtLeast(0))

    val activeDrag = ui.activeDrag
    val hoverTarget = if (activeDrag == null || !activeDrag.hasEnteredDragMode) {
        null
    } else {
        computeHoverTarget(
            drag = activeDrag,
            state = launcherState,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            rootSize = ui.rootSize,
            topZoneHeightPx = effectiveTopRemoveBottomY,
            drawerHomeDropY = getDrawerHomeDropY(),
            gridBounds = ui.pageGridBounds[-1] ?: ui.pageGridBounds[currentPageIndex],
            pageScrollY = ui.pageScrollOffsetsPx[currentPageIndex] ?: 0f,
            homeTileBounds = ui.homeTileBounds,
            drawerTileBounds = ui.drawerTileBounds,
            topPagePillBounds = ui.topPagePillBounds
        )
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

    val draggedHomeItemId = when (val payload = ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.HomeApp -> payload.itemId
        is DragPayload.HomeFolder -> payload.itemId
        is DragPayload.HomeResizable -> payload.itemId
        is DragPayload.HomePinnedShortcut -> payload.itemId
        is DragPayload.HomeContact -> payload.itemId
        else -> null
    }
    val draggedDrawerAppKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerApp)?.appKey
    val draggedDrawerShortcutId = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerShortcut)?.shortcutId
    val draggedDrawerContactLookupKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerContact)?.lookupKey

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
                ui.isAllNotificationsDialogOpen = true
            }
            LauncherActionType.SETTINGS -> {
                ui.openFolderTarget = null
                ui.resizingWidgetId = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.isSettingsOpen = true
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
                ui.isNotificationHistoryOpen = true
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
                ui.isSnoozedQueueOpen = true
            },
            onOpenNotificationHistory = {
                ui.openFolderTarget = null
                ui.isNotificationHistoryOpen = true
            },
            onOpenNotificationRules = {
                ui.openFolderTarget = null
                ui.isNotificationRulesOpen = true
            },
            onOpenAllNotifications = {
                ui.openFolderTarget = null
                ui.isAllNotificationsDialogOpen = true
            },
            onOpenSettings = {
                ui.openFolderTarget = null
                ui.isEditingNotificationsContainer = true
            },
            onRegisterScrollController = { cardId, isScrolled, scrollToTop ->
                ui.notifCardScrollControllers[cardId] = isScrolled to scrollToTop
            },
            onUnregisterScrollController = { cardId ->
                ui.notifCardScrollControllers.remove(cardId)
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
            ui.appNotificationDialogTarget = app
        } else {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            stateHolder.recordAppLaunch(app.key)
            callbacks.onLaunchApp(app)
        }
    }

    val isDraggingOverHomeGlobal = ui.activeDrag?.isOverHomeCanvas == true
    val isDraggingDrawerAppInDrawerGlobal = ui.activeDrag?.let {
        val p = it.payload
        it.hasEnteredDragMode && !it.promotedToHome && (
            p is DragPayload.DrawerFolder ||
                p is DragPayload.DrawerApp ||
                p is DragPayload.DrawerShortcut ||
                p is DragPayload.DrawerContact ||
                (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
            )
    } == true

    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val latestGetDrawerHomeDropY by rememberUpdatedState(getDrawerHomeDropY)
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestHomeSwipeDown by rememberUpdatedState(homeSwipeDownCallback)
    val latestHomeSwipeUp by rememberUpdatedState(homeSwipeUpCallback)
    val latestIsDraggingOverHomeState = rememberUpdatedState(isDraggingOverHomeGlobal)
    val latestIsDraggingDrawerAppState = rememberUpdatedState(isDraggingDrawerAppInDrawerGlobal)
    val latestDraggedAppKeyState = rememberUpdatedState(draggedDrawerAppKey)
    val latestDraggedShortcutIdState = rememberUpdatedState(draggedDrawerShortcutId)
    val latestDraggedContactKeyState = rememberUpdatedState(draggedDrawerContactLookupKey)
    val latestHoverTargetState = rememberUpdatedState(hoverTarget)

    val requestBackupLayout: () -> Unit = {
        val s = stateHolder.state.settings
        if (s.weatherApiKey.isNotBlank() || s.openWeatherApiKey.isNotBlank()) {
            ui.isBackupExportConfirmOpen = true
        } else {
            callbacks.onBackupLayout(false)
        }
    }

    val appDrawerWidgetBridge = remember(
        ui.isDrawerOpen,
        hasContactsPermission,
        resumeTick,
        homeSwipeDownCallback != null,
        homeSwipeUpCallback != null
    ) {
        AppDrawerWidgetHostBridge(
            isFullDrawerOpen = ui.isDrawerOpen,
            hasContactsPermission = hasContactsPermission,
            refreshKey = resumeTick,
            getWidgetSearchQuery = { id -> ui.widgetSearchQueries[id].orEmpty() },
            onWidgetSearchQueryChange = { id, q ->
                if (q.isEmpty()) ui.widgetSearchQueries.remove(id) else ui.widgetSearchQueries[id] = q
            },
            getWidgetAzLetter = { id -> ui.widgetAzFilterLetters[id] },
            onWidgetAzLetterChange = { id, letter ->
                if (letter.isNullOrEmpty()) ui.widgetAzFilterLetters.remove(id) else ui.widgetAzFilterLetters[id] = letter
            },
            getWidgetFilterMode = { id -> ui.widgetFilterModes[id] ?: DrawerFilterMode.ALL },
            onWidgetSelectFilterMode = { id, mode ->
                if (mode == DrawerFilterMode.ALL) {
                    ui.widgetFilterModes.remove(id)
                } else {
                    ui.widgetAzFilterLetters.remove(id)
                    ui.widgetFilterModes[id] = mode
                }
            },
            onSelectSortMode = { mode -> stateHolder.setDrawerSortMode(mode) },
            getIsDraggingOverHome = { latestIsDraggingOverHomeState.value },
            getIsDraggingDrawerAppInDrawer = { latestIsDraggingDrawerAppState.value },
            getDraggedAppKey = { latestDraggedAppKeyState.value },
            getDraggedShortcutId = { latestDraggedShortcutIdState.value },
            getDraggedContactLookupKey = { latestDraggedContactKeyState.value },
            getHoverTarget = { latestHoverTargetState.value },
            onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.embeddedDrawerTopY = topY },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.isSettingsOpen = true },
            onBackupLayout = requestBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app ->
                latestLaunchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc -> executePinnedShortcut(sc) },
            onLaunchAvailableShortcut = { item ->
                val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                stateHolder.recordAppShortcutLaunch(cached)
                if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                    callbacks.onShowToast("Unable to open shortcut")
                }
            },
            onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onDialContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
            },
            onMessageContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
            },
            onLongPressContact = { contact ->
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(contact.lookupKey)
                val recentId = live.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
                }?.id
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats || recentId != null),
                    recentSearchItemId = recentId
                )
            },
            onFolderClick = { folder ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressRecentSearchItem = { recentItem, anchorRect ->
                val live = stateHolder.state
                when (recentItem) {
                    is RecentSearchItem.App -> {
                        latestAppsByKey[recentItem.appKey]?.let { app ->
                            ui.appMenuTarget = AppMenuTarget(
                                app = app,
                                homeItemId = null,
                                isInDrawer = true,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                    is RecentSearchItem.Folder -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = recentItem.folderId,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Shortcut -> {
                        val inDrawer = live.isShortcutInDrawer(recentItem.shortcutId)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = recentItem.shortcutId,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Contact -> {
                        live.cachedContacts[recentItem.lookupKey]?.let { contact ->
                            val inDrawer = live.isContactInDrawer(contact.lookupKey)
                            ui.contactMenuTarget = ContactMenuTarget(
                                contact = contact,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats),
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                }
            },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recently used cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!stateHolder.state.settings.lockLayoutEditing) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                }
                ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerFolder ||
                            current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact
                    val shouldPromote = current.promotedToHome ||
                        (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < latestGetDrawerHomeDropY())
                    val next = current.copy(
                        currentPosition = nextPos,
                        totalDistancePx = nextDist,
                        promotedToHome = shouldPromote
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) },
            onCancelDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onSwipeDownAtTop = if (homeSwipeDownCallback != null) ({ latestHomeSwipeDown?.invoke() }) else null,
            onSwipeUpAtBottom = if (homeSwipeUpCallback != null) ({ latestHomeSwipeUp?.invoke() }) else null,
            onWidgetSearchFocusChange = { widgetId, focused ->
                if (focused) {
                    ui.focusedDrawerWidgetId = widgetId
                } else if (ui.focusedDrawerWidgetId == widgetId) {
                    ui.focusedDrawerWidgetId = null
                }
            },
            onUpdateWidgetAzPadOverlay = { overlayState ->
                ui.activeWidgetAzPadOverlay = overlayState
            },
            onRegisterWidgetScrollController = { widgetId, isScrolled, scrollToTop ->
                ui.drawerWidgetScrollControllers[widgetId] = isScrolled to scrollToTop
            },
            onUnregisterWidgetScrollController = { widgetId ->
                ui.drawerWidgetScrollControllers.remove(widgetId)
            },
            onRegisterWidgetSearchOverlayCloser = { widgetId, isOpen, close ->
                ui.drawerWidgetSearchOverlayClosers[widgetId] = isOpen to close
            },
            onUnregisterWidgetSearchOverlayCloser = { widgetId ->
                ui.drawerWidgetSearchOverlayClosers.remove(widgetId)
            }
        )
    }

    val isAnyGlassOverlayOpen = ui.isDrawerOpen ||
        ui.openFolderTarget != null ||
        ui.activeWidgetAzPadOverlay != null ||
        ui.isHomeMenuOpen ||
        ui.isPagesOverviewOpen ||
        ui.activePopupWidgetShortcutId != null ||
        ui.launcherActionPickerDestination != null ||
        ui.isBackupExportConfirmOpen ||
        ui.isHomeAddItemPickerOpen ||
        ui.pickingCanvasIconsContainerId != null ||
        ui.isSettingsOpen ||
        ui.isWeatherConfigOpen ||
        ui.isNotificationRulesOpen ||
        ui.notificationRuleEditorSeed != null ||
        ui.isNotificationContainersOpen ||
        ui.isEditingWeatherCalendarContainer ||
        ui.isEditingNotificationsContainer ||
        ui.isEditingAppDrawerContainer ||
        ui.editingNotificationContainer != null ||
        ui.isCreatingNotificationContainer ||
        ui.configuringNotificationCardId != null ||
        ui.configuringNotificationsWidgetId != null ||
        ui.configuringAppDrawerWidgetId != null ||
        ui.isSnoozedQueueOpen ||
        ui.appNotificationDialogTarget != null ||
        ui.isAllNotificationsDialogOpen ||
        ui.isNotificationHistoryOpen ||
        ui.isLogViewerOpen ||
        ui.isReorderPinnedDrawerOpen ||
        ui.renameFolderId != null ||
        ui.manageAppsFolderId != null ||
        ui.folderSettingsFolderId != null ||
        ui.folderIconPickerFolderId != null ||
        ui.creatingFolderLocation != null ||
        ui.creatingSubfolderParentId != null ||
        ui.movingFolderToParentId != null ||
        ui.movingWidgetToFolderId != null ||
        ui.widgetPickerDestination != null ||
        ui.shortcutPickerDestination != null ||
        ui.contactPickerDestination != null ||
        ui.pendingPinSearchShortcut != null ||
        ui.pendingDeleteFolderId != null ||
        ui.pendingDeleteShortcutId != null ||
        ui.pendingDeleteContactLookupKey != null ||
        ui.pendingRemovePageIndex != null ||
        pendingSystemPinRequest != null ||
        pendingLegacyPinRequest != null

    val targetGlassBlurDp = if (
        launcherState.settings.themeMode == ThemeModeOption.TRANSPARENT &&
        launcherState.settings.glassBlurRadiusDp > 0 &&
        isAnyGlassOverlayOpen &&
        !isDraggingOverHomeGlobal
    ) {
        launcherState.settings.glassBlurRadiusDp.dp
    } else {
        0.dp
    }
    val animatedHomeBlurDp by animateDpAsState(
        targetValue = targetGlassBlurDp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "transparent_home_blur"
    )
    val targetWindowBlurPx = if (launcherState.settings.widgetBlurEnabled) {
        0
    } else {
        with(density) { (targetGlassBlurDp * 1.35f).toPx().roundToInt() }
    }
    LaunchedEffect(targetWindowBlurPx) {
        callbacks.onUpdateWindowBackdropBlur(targetWindowBlurPx)
    }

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

    val notificationCardQuickHubBridge = remember(
        launcherState,
        ui.allApps,
        appsByKey,
        appIconByPackage,
        ui.shortcutIcons,
        ui.cachedContactPhotos,
        notifiedAppKeys,
        notifCardAzPadRows,
        ui.editingSmartHubWidgetId
    ) {
        val foldersCount = launcherState.countCreatedFolders()
        val addedCount = launcherState.countAddedShortcutsAndContacts()
        val hiddenCount = launcherState.hiddenDrawerItemKeys.size
        NotificationCardQuickHubBridge(
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifiedAppKeys = notifiedAppKeys,
            searchPosition = launcherState.settings.notificationCardSearchPosition,
            containers = launcherState.notificationCardContainers,
            smartHubWidgets = launcherState.smartHubWidgets,
            editingSmartHubWidgetId = ui.editingSmartHubWidgetId,
            azPadRows = notifCardAzPadRows,
            foldersCount = foldersCount,
            addedItemsCount = addedCount,
            hiddenItemsCount = hiddenCount,
            hasReorderablePinnedItems = launcherState.orderedPinnedDrawerItemTokens().size >= 2,
            onLaunchApp = { app -> latestLaunchOrPreviewApp(app) },
            onLongPressApp = { app, anchor ->
                val recentId = stateHolder.state.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.App && it.appKey == app.key
                }?.id
                ui.appMenuTarget = AppMenuTarget(
                    app = app,
                    homeItemId = null,
                    isInDrawer = true,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            },
            onLaunchShortcut = { sc -> executePinnedShortcut(sc) },
            onLongPressShortcut = { sc, anchor ->
                val live = stateHolder.state
                val inDrawer = live.isShortcutInDrawer(sc.id)
                val recentId = live.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Shortcut && it.shortcutId == sc.id
                }?.id
                ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = sc.id,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onLongPressContact = { contact, anchor ->
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(contact.lookupKey)
                val recentId = live.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
                }?.id
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats || recentId != null),
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            },
            onOpenFolder = { folder, anchor ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressFolder = { folder, anchor ->
                val recentId = stateHolder.state.recentSearchItems.firstOrNull {
                    it is RecentSearchItem.Folder && it.folderId == folder.id
                }?.id
                ui.folderOptionsTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            },
            onOpenDrawer = {
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = DrawerFilterMode.ALL
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onOpenDrawerSearch = {
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = DrawerFilterMode.ALL
                ui.drawerAutoFocusSearch = true
                ui.isDrawerOpen = true
            },
            onOpenDrawerWithAzLetter = { letter ->
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerFilterMode = DrawerFilterMode.ALL
                ui.drawerAzFilterLetter = letter
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onLockScreen = callbacks.onLockScreen,
            onUpdateAzPadOverlay = { overlay ->
                ui.activeWidgetAzPadOverlay = overlay
            },
            onSelectSortModeAndOpenDrawer = { mode ->
                stateHolder.setDrawerSortMode(mode)
                ui.resizingWidgetId = null
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onSelectFilterModeAndOpenDrawer = { mode ->
                ui.resizingWidgetId = null
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = mode
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
            onBackupLayout = requestBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onSetEditingSmartHubWidgetId = { tok -> ui.editingSmartHubWidgetId = tok },
            onAddWidgetToSmartHubContainer = { containerId ->
                ui.widgetPickerDestination = WidgetDestination.SmartHubContainerTarget(containerId)
            },
            onToggleSmartHubWidgetSlotPadding = { containerId, slotId ->
                stateHolder.toggleSmartHubWidgetSlotPadding(containerId, slotId)
            },
            onOpenSmartHubWidgetSettings = { appWidgetId -> callbacks.onOpenWidgetSettings(appWidgetId) },
            onRebindSmartHubWidgetSlot = { containerId, slot ->
                slot.providerComponent?.let { comp ->
                    callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindSmartHubWidget(containerId, slot.id))
                }
            },
            onDeleteSmartHubWidgetSlot = { containerId, slotId ->
                if (ui.editingSmartHubWidgetId == "$containerId:slot:$slotId") {
                    ui.editingSmartHubWidgetId = null
                }
                stateHolder.deleteSmartHubWidgetSlot(containerId, slotId)
                callbacks.onShowToast("Removed widget from container")
            },
            onAddIconsToSmartHubCanvas = { containerId ->
                ui.pickingCanvasIconsContainerId = containerId
            },
            onMoveOrResizeSmartHubCanvasWidget = { containerId, slotId, newRect ->
                stateHolder.moveOrResizeSmartHubCanvasWidget(containerId, slotId, newRect)
            },
            onMoveSmartHubCanvasIcon = { containerId, iconId, targetCol, targetRow ->
                stateHolder.moveSmartHubCanvasIcon(containerId, iconId, targetCol, targetRow)
            },
            onDeleteSmartHubCanvasIcon = { containerId, iconId ->
                if (ui.editingSmartHubWidgetId == "$containerId:icon:$iconId") {
                    ui.editingSmartHubWidgetId = "canvas:$containerId"
                }
                stateHolder.deleteSmartHubCanvasIcon(containerId, iconId)
                callbacks.onShowToast("Removed icon from canvas")
            },
            onUpdateSmartHubCanvasGridSize = { containerId, gridCols, gridRows ->
                val ok = stateHolder.updateSmartHubCanvasGridSize(containerId, gridCols, gridRows)
                if (!ok) {
                    callbacks.onShowToast("Move or remove items at the edge before shrinking grid")
                }
                ok
            },
            onSetSmartHubCanvasDynamicHeight = { containerId, dynamicHeight ->
                stateHolder.setSmartHubCanvasDynamicHeight(containerId, dynamicHeight)
            },
            onLongPressCanvasIcon = { containerId, iconId, tile, anchor ->
                when (tile) {
                    is com.anu.launcher.ui.components.QuickHubTileItem.AppTile -> {
                        ui.appMenuTarget = AppMenuTarget(
                            app = tile.app,
                            homeItemId = null,
                            isInDrawer = true,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    }
                    is com.anu.launcher.ui.components.QuickHubTileItem.ShortcutTile -> {
                        val inDrawer = stateHolder.state.isShortcutInDrawer(tile.shortcut.id)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = tile.shortcut.id,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    }
                    is com.anu.launcher.ui.components.QuickHubTileItem.ContactTile -> {
                        val live = stateHolder.state
                        val inDrawer = live.isContactInDrawer(tile.contact.lookupKey)
                        ui.contactMenuTarget = ContactMenuTarget(
                            contact = tile.contact,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(tile.contact.lookupKey) in live.appUsageStats),
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    }
                    is com.anu.launcher.ui.components.QuickHubTileItem.FolderTile -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = tile.folder.id,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchor,
                            canvasContainerId = containerId,
                            canvasIconId = iconId
                        )
                    }
                }
            },
            onLongPressCanvasWidget = { containerId, slotId, anchor ->
                if (stateHolder.state.settings.lockLayoutEditing) {
                    callbacks.onShowToast("Layout editing is locked")
                } else {
                    ui.canvasWidgetMenuTarget = CanvasWidgetMenuTarget(
                        containerId = containerId,
                        slotId = slotId,
                        anchorRect = anchor
                    )
                }
            },
            onLongPressSmartHubContainer = { cardId, sectionToken ->
                if (stateHolder.state.settings.lockLayoutEditing) {
                    callbacks.onShowToast("Layout editing is locked")
                } else {
                    ui.widgetMenuSmartHubContainerToken = sectionToken
                    ui.widgetMenuTargetId = cardId
                }
            }
        )
    }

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
        LocalAppPackageRefreshEpoch provides ui.refreshTrigger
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
                    ui.lastTouchRootPos = down.position
                }
            }
    ) {
        val animatedHomeBlurPx = with(density) { animatedHomeBlurDp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animatedHomeBlurPx > 0.5f) {
                        BlurEffect(animatedHomeBlurPx, animatedHomeBlurPx, TileMode.Decal)
                    } else {
                        null
                    }
                }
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
            isDropTargetActive = ui.activeDrag?.isOverHomeCanvas == true && hoverTarget != HoverTarget.BottomCancelZone,
            isDragActive = ui.activeDrag?.hasEnteredDragMode == true,
            getDragPositionY = { ui.activeDrag?.takeIf { it.isOverHomeCanvas }?.currentPosition?.y },
            onRegisterGridBounds = { pageIdx, rect -> ui.pageGridBounds[pageIdx] = rect },
            onRegisterPageScrollY = { pageIdx, scrollY -> ui.pageScrollOffsetsPx[pageIdx] = scrollY },
            onRegisterPageScrollController = { pageId, isScrolled, scrollToTop ->
                ui.pageScrollControllers[pageId] = isScrolled to scrollToTop
            },
            onUnregisterPageScrollController = { pageId ->
                ui.pageScrollControllers.remove(pageId)
            },
            onRegisterTileBounds = { pageIdx, itemId, rect -> ui.homeTileBounds["$pageIdx:$itemId"] = rect },
            onUnregisterTileBounds = { pageIdx, itemId -> ui.homeTileBounds.remove("$pageIdx:$itemId") },
            onDoubleTapEmptySpace = {
                triggerHomeGestureAction(
                    launcherState.settings.doubleTapHomeAction,
                    launcherState.settings.doubleTapHomeTarget
                )
            },
            onLongPressEmptySpace = {
                val touch = ui.lastTouchRootPos
                val hitWidget = if (!isEditLocked && touch != null) {
                    launcherState.pages.getOrNull(currentPageIndex)?.items
                        ?.asReversed()
                        ?.firstOrNull { item ->
                            item is HomeItem.Resizable &&
                                ui.homeTileBounds["$currentPageIndex:${item.id}"]?.contains(touch) == true
                        }
                } else {
                    null
                }
                if (hitWidget != null) {
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.widgetMenuSmartHubContainerToken = null
                    ui.widgetMenuTargetId = hitWidget.id
                } else {
                    ui.isHomeMenuOpen = true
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
                val anchor = ui.resolveHomeFolderRect(launcherState, currentPageIndex, folder.id)
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.HOME,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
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
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.widgetMenuSmartHubContainerToken = null
                    ui.widgetMenuTargetId = widgetId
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
            onConfigureWeather = { ui.isWeatherConfigOpen = true },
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
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            },
            onClearAllClearableNotifications = { NotificationHub.clearAllClearable() },
            onClickFolderInWidget = { folder, anchor ->
                stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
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
            val isDraggingOverHome = isDraggingOverHomeGlobal
            val isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawerGlobal

            AppDrawerOverlay(
                state = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                appShortcutSearchResults = ui.appShortcutSearchResults,
                contactSearchResults = ui.contactSearchResults,
                hasContactsPermission = hasContactsPermission,
                notifications = visibleNotifications,
                searchQuery = ui.drawerSearchQuery,
                selectedAzLetter = ui.drawerAzFilterLetter,
                filterMode = ui.drawerFilterMode,
                onSelectFilterMode = { mode ->
                    ui.drawerFilterMode = mode
                    if (mode != DrawerFilterMode.ALL) ui.drawerAzFilterLetter = null
                },
                onSelectSortMode = { mode -> stateHolder.setDrawerSortMode(mode) },
                autoFocusSearch = ui.drawerAutoFocusSearch,
                refreshKey = resumeTick,
                isDraggingOverHome = isDraggingOverHome,
                isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                draggedAppKey = draggedDrawerAppKey,
                draggedShortcutId = draggedDrawerShortcutId,
                draggedContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
                onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
                onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
                onRegisterDrawerTopY = { topY -> ui.fullDrawerTopY = topY },
                onSearchQueryChange = { q ->
                    ui.drawerSearchQuery = q
                    if (q.isNotBlank()) ui.drawerAzFilterLetter = null
                },
                onSelectAzLetter = { ui.drawerAzFilterLetter = it },
                onClose = {
                    ui.drawerSearchQuery = ""
                    ui.drawerAutoFocusSearch = false
                    ui.isDrawerOpen = false
                },
                onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
                onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
                onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onCreateContact = { callbacks.onRequestCreateContact(null) },
                onOpenSettings = { ui.isSettingsOpen = true },
                onBackupLayout = requestBackupLayout,
                onRestoreLayout = callbacks.onRestoreLayout,
                onRequestContactsPermission = callbacks.onRequestContactsPermission,
                onLaunchApp = { app ->
                    launchOrPreviewApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    executePinnedShortcut(sc)
                },
                onLaunchAvailableShortcut = { item ->
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    stateHolder.recordAppShortcutLaunch(cached)
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        callbacks.onShowToast("Unable to open shortcut")
                    }
                },
                onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
                onOpenContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onDialContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
                },
                onMessageContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
                },
                onLongPressContact = { contact ->
                    val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                    val recentId = launcherState.recentSearchItems.firstOrNull {
                        it is RecentSearchItem.Contact && it.lookupKey == contact.lookupKey
                    }?.id
                    ui.contactMenuTarget = ContactMenuTarget(
                        contact = contact,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats || recentId != null),
                        recentSearchItemId = recentId
                    )
                },
                onFolderClick = { folder ->
                    stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                    val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = folder.id,
                        location = FolderLocation.DRAWER,
                        anchorRect = anchor,
                        touchPosition = ui.lastTouchRootPos
                    )
                },
                onLongPressRecentSearchItem = { recentItem, anchorRect ->
                    when (recentItem) {
                        is RecentSearchItem.App -> {
                            appsByKey[recentItem.appKey]?.let { app ->
                                ui.appMenuTarget = AppMenuTarget(
                                    app = app,
                                    homeItemId = null,
                                    isInDrawer = true,
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                        is RecentSearchItem.Folder -> {
                            ui.folderOptionsTarget = FolderContextTarget(
                                folderId = recentItem.folderId,
                                location = FolderLocation.DRAWER,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Shortcut -> {
                            val inDrawer = launcherState.isShortcutInDrawer(recentItem.shortcutId)
                            ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                                shortcutId = recentItem.shortcutId,
                                homeItemId = null,
                                folderId = null,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Contact -> {
                            launcherState.cachedContacts[recentItem.lookupKey]?.let { contact ->
                                val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                                ui.contactMenuTarget = ContactMenuTarget(
                                    contact = contact,
                                    isInDrawer = inDrawer,
                                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                    }
                },
                onClearRecentSearches = {
                    stateHolder.clearRecentSearchItems()
                    callbacks.onShowToast("Recently used cleared")
                },
                onStartDrag = { payload, startPos ->
                    if (!isEditLocked) {
                        ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    }
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                },
                onDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val isPromotableDrawerItem =
                            current.payload is DragPayload.DrawerFolder ||
                                current.payload is DragPayload.DrawerApp ||
                                current.payload is DragPayload.DrawerShortcut ||
                                current.payload is DragPayload.DrawerContact
                        val shouldPromote = current.promotedToHome ||
                            (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < getDrawerHomeDropY())
                        val next = current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                        if (next.hasEnteredDragMode) {
                            ui.dismissImmediateOverlays()
                        }
                        next
                    }
                },
                onEndDrag = onEndDragAction,
                onCancelDrag = {
                    val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                    ui.activeDrag = null
                    if (wasDragging) {
                        ui.dismissImmediateOverlays()
                        stateHolder.pruneEmptyPagesIfEnabled()
                    }
                },
                onRegisterScrollController = { isScrolled, scrollToTop ->
                    ui.fullDrawerScrollController = isScrolled to scrollToTop
                },
                onUnregisterScrollController = {
                    ui.fullDrawerScrollController = null
                },
                onRegisterSearchOverlayCloser = { isOpen, close ->
                    ui.fullDrawerSearchOverlayCloser = isOpen to close
                },
                onUnregisterSearchOverlayCloser = {
                    ui.fullDrawerSearchOverlayCloser = null
                }
            )
        }

        if (!launcherState.settings.transparentStatusBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Color.Black)
            )
        }

        if (!launcherState.settings.transparentNavigationBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(Color.Black)
            )
        }

        ui.activeWidgetAzPadOverlay?.let { padState ->
            if (!ui.isDrawerOpen) {
                DrawerAzPadOverlay(
                    rows = padState.rows,
                    hoveredLabel = padState.hoveredLabel,
                    activeAzLetter = padState.activeAzLetter,
                    anchorButtonRect = padState.anchorButtonRect,
                    boundsHolder = padState.boundsHolder,
                    dimBackground = launcherState.settings.drawerAzPadDimBackground,
                    widthPercent = launcherState.settings.drawerAzPadWidthPercent,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (dragEdgeDirection != 0) {
            val canHopExisting = (dragEdgeDirection < 0 && currentPageIndex > 0) ||
                (dragEdgeDirection > 0 && currentPageIndex < launcherState.pages.lastIndex)
            val currentPageHasItems = launcherState.pages.getOrNull(currentPageIndex)?.items?.isNotEmpty() == true
            val canCreateNew = !canHopExisting && launcherState.pages.size < HomeGridConfig.MAX_PAGES && currentPageHasItems
            if (canHopExisting || canCreateNew) {
                val edgeShape = if (dragEdgeDirection < 0) {
                    RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                } else {
                    RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                }
                Box(
                    modifier = Modifier
                        .align(if (dragEdgeDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                        .width(34.dp)
                        .height(112.dp)
                        .clip(edgeShape)
                        .background(palette.primary.copy(alpha = 0.90f))
                        .border(1.5.dp, palette.onPrimary.copy(alpha = 0.8f), edgeShape)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            canCreateNew -> "+"
                            dragEdgeDirection < 0 -> "‹P$currentPageIndex"
                            else -> "P${currentPageIndex + 2}›"
                        },
                        color = palette.onPrimary,
                        fontSize = if (canCreateNew) 22.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        LauncherDragChromeOverlay(
            ui = ui,
            launcherState = launcherState,
            currentPageIndex = currentPageIndex,
            hoverTarget = hoverTarget,
            appsByKey = appsByKey,
            notifiedAppKeys = notifiedAppKeys,
            resumeTick = resumeTick
        )

        if (ui.isPagesOverviewOpen) {
            HomePagesOverviewOverlay(
                state = launcherState,
                currentPageIndex = currentPageIndex,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                onSelectPage = { idx ->
                    ui.isPagesOverviewOpen = false
                    scope.launch { pagerState.animateScrollToPage(idx) }
                },
                onSetPrimaryPage = { idx ->
                    stateHolder.setPrimaryHomePage(idx)
                    callbacks.onShowToast("Page ${idx + 1} set as main Home page")
                },
                onMovePage = { fromIdx, toIdx ->
                    if (stateHolder.moveHomePage(fromIdx, toIdx)) {
                        scope.launch { pagerState.scrollToPage(toIdx) }
                    }
                },
                onAddPageLeft = {
                    if (stateHolder.addHomePageAtLeft()) {
                        scope.launch { pagerState.scrollToPage(0) }
                        callbacks.onShowToast("Added page on left")
                    }
                },
                onAddPageRight = {
                    val newIdx = stateHolder.addHomePage()
                    scope.launch { pagerState.scrollToPage(newIdx) }
                    callbacks.onShowToast("Added Page ${newIdx + 1}")
                },
                onRemovePage = { targetIdx ->
                    val targetPage = launcherState.pages.getOrNull(targetIdx)
                    if (targetPage != null && targetPage.items.isNotEmpty()) {
                        ui.pendingRemovePageIndex = targetIdx
                    } else if (stateHolder.removeHomePage(targetIdx)) {
                        scope.launch { pagerState.scrollToPage((targetIdx - 1).coerceAtLeast(0)) }
                    }
                },
                onDismiss = { ui.isPagesOverviewOpen = false }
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

    ui.activePopupWidgetShortcutId?.let { scId ->
        val popupSc = launcherState.pinnedShortcuts[scId]
        if (popupSc == null || !LauncherBuiltinShortcuts.isPopupWidget(popupSc)) {
            ui.activePopupWidgetShortcutId = null
        } else {
            val widgetPkg = remember(popupSc.popupWidgetId, popupSc.popupWidgetProvider) {
                val liveInfo = if (popupSc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    appWidgetManager.getAppWidgetInfo(popupSc.popupWidgetId)
                } else null
                liveInfo?.provider?.packageName
                    ?: popupSc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() }
            }
            val parentApp = remember(widgetPkg, appsByKey) {
                widgetPkg?.let { pkg -> appsByKey.values.firstOrNull { it.packageName == pkg } }
            }
            PopupWidgetDialog(
                shortcut = popupSc,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                openAppLabel = parentApp?.let { "Open ${it.label}" },
                onOpenApp = parentApp?.let { app ->
                    {
                        stateHolder.recordAppLaunch(app.key)
                        callbacks.onLaunchApp(app)
                    }
                },
                onWidgetSettings = { callbacks.onOpenWidgetSettings(popupSc.popupWidgetId) },
                onRestoreWidget = popupSc.popupWidgetProvider?.let { comp ->
                    {
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindPopupWidgetShortcut(popupSc.id)
                        )
                    }
                },
                onAdjustHeightDp = { nextH ->
                    stateHolder.updatePopupWidgetShortcutHeight(popupSc.id, nextH)
                },
                onDismiss = { ui.activePopupWidgetShortcutId = null }
            )
        }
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
