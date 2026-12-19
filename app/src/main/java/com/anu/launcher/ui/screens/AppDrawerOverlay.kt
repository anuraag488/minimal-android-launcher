package com.anu.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.components.BoundaryOverscrollTracker
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.ui.components.LocalOnLaunchContactDynamicAction
import com.anu.launcher.model.AppProfileType

internal class AppDrawerChromeState {
    var overflowMenuExpanded by mutableStateOf(false)
    var isSearchFocused by mutableStateOf(false)
    var isOverlaySearchBarOpen by mutableStateOf(false)
    var isBuiltInKeyboardVisible by mutableStateOf(false)
    var activeKeyboardModeOverride by mutableStateOf<DrawerKeyboardMode?>(null)
    var systemKeyboardRequestTick by mutableIntStateOf(0)
    var isPendingSystemKeyboardFocus by mutableStateOf(false)
    var isAzPadOverlayVisible by mutableStateOf(false)
    var azPadHoveredLabel by mutableStateOf<String?>(null)
    var azPadAnchorRect by mutableStateOf<Rect?>(null)
    var hasEnteredAzPadInGesture by mutableStateOf(false)
    var pendingAzPadCommitJob: Job? = null
    val azPadBoundsHolder = DrawerAzPadBoundsHolder()
    val searchFocusRequester = FocusRequester()

    fun cancelPendingAzCommit() {
        pendingAzPadCommitJob?.cancel()
        pendingAzPadCommitJob = null
    }

    fun closeAzPad() {
        cancelPendingAzCommit()
        isAzPadOverlayVisible = false
        azPadHoveredLabel = null
        azPadAnchorRect = null
        hasEnteredAzPadInGesture = false
    }
}

@Composable
fun AppDrawerOverlay(
    state: LauncherState,
    data: AppDrawerData,
    drag: AppDrawerDragState,
    actions: AppDrawerActions,
    embedded: AppDrawerEmbeddedHost = AppDrawerEmbeddedHost()
) {
    val allApps = data.allApps
    val appsByKey = data.appsByKey
    val shortcutIcons = data.shortcutIcons
    val cachedContactPhotos = data.cachedContactPhotos
    val appShortcutSearchResults = data.appShortcutSearchResults
    val contactSearchResults = data.contactSearchResults
    val hasContactsPermission = data.hasContactsPermission
    val notifications = data.notifications
    val searchQuery = data.searchQuery
    val selectedAzLetter = data.selectedAzLetter
    val filterMode = data.filterMode
    val autoFocusSearch = data.autoFocusSearch
    val refreshKey = data.refreshKey
    val isDraggingOverHome = drag.isDraggingOverHome
    val isDraggingDrawerAppInDrawer = drag.isDraggingDrawerAppInDrawer
    val draggedAppKey = drag.draggedAppKey
    val draggedShortcutId = drag.draggedShortcutId
    val draggedContactLookupKey = drag.draggedContactLookupKey
    val hoverTarget = drag.hoverTarget
    val onSelectFilterMode = actions.onSelectFilterMode
    val onSelectSortMode = actions.onSelectSortMode
    val onSearchAutoFocusConsumed = actions.onSearchAutoFocusConsumed
    val onRegisterDrawerBounds = actions.onRegisterDrawerBounds
    val onUnregisterDrawerBounds = actions.onUnregisterDrawerBounds
    val onRegisterDrawerTopY = actions.onRegisterDrawerTopY
    val onSearchQueryChange = actions.onSearchQueryChange
    val onSelectAzLetter = actions.onSelectAzLetter
    val onClose = actions.onClose
    val onCreateDrawerFolder = actions.onCreateDrawerFolder
    val onReorderPinnedItems = actions.onReorderPinnedItems
    val onAddDrawerShortcut = actions.onAddDrawerShortcut
    val onAddDrawerContact = actions.onAddDrawerContact
    val onCreateContact = actions.onCreateContact
    val onOpenSettings = actions.onOpenSettings
    val onBackupLayout = actions.onBackupLayout
    val onRestoreLayout = actions.onRestoreLayout
    val onRequestContactsPermission = actions.onRequestContactsPermission
    val onLaunchApp = actions.onLaunchApp
    val onLaunchPinnedShortcut = actions.onLaunchPinnedShortcut
    val onLaunchAvailableShortcut = actions.onLaunchAvailableShortcut
    val onPinAvailableShortcut = actions.onPinAvailableShortcut
    val onOpenContact = actions.onOpenContact
    val onDialContact = actions.onDialContact
    val onMessageContact = actions.onMessageContact
    val onLongPressContact = actions.onLongPressContact
    val onFolderClick = actions.onFolderClick
    val onLongPressRecentSearchItem = actions.onLongPressRecentSearchItem
    val onClearRecentSearches = actions.onClearRecentSearches
    val onStartDrag = actions.onStartDrag
    val onDragDelta = actions.onDragDelta
    val onEndDrag = actions.onEndDrag
    val onCancelDrag = actions.onCancelDrag
    val isEmbeddedWidget = embedded.isEmbeddedWidget
    val onEmbeddedWidgetOptionsClick = embedded.onEmbeddedWidgetOptionsClick
    val onEmbeddedSwipeDownAtTop = embedded.onEmbeddedSwipeDownAtTop
    val onEmbeddedSwipeUpAtBottom = embedded.onEmbeddedSwipeUpAtBottom
    val onSearchFocusChange = embedded.onSearchFocusChange
    val onExternalAzPadOverlayChange = embedded.onExternalAzPadOverlayChange
    val onRegisterScrollController = embedded.onRegisterScrollController
    val onUnregisterScrollController = embedded.onUnregisterScrollController
    val onRegisterSearchOverlayCloser = embedded.onRegisterSearchOverlayCloser
    val onUnregisterSearchOverlayCloser = embedded.onUnregisterSearchOverlayCloser
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val chrome = remember { AppDrawerChromeState() }
    val isBottomAzPadMode = state.settings.drawerAzRailPosition == DrawerAzRailPosition.PAD
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.settings.drawerKeyboardMode) {
        chrome.activeKeyboardModeOverride = null
        chrome.isPendingSystemKeyboardFocus = false
        if (state.settings.drawerKeyboardMode == DrawerKeyboardMode.SYSTEM) {
            chrome.isBuiltInKeyboardVisible = false
        }
    }
    val effectiveKeyboardMode = chrome.activeKeyboardModeOverride ?: state.settings.drawerKeyboardMode
    val useBuiltInKeyboard = effectiveKeyboardMode != DrawerKeyboardMode.SYSTEM

    val clearSearchFocus: () -> Unit = {
        chrome.isPendingSystemKeyboardFocus = false
        chrome.activeKeyboardModeOverride = null
        keyboardController?.hide()
        focusManager.clearFocus()
        chrome.isBuiltInKeyboardVisible = false
        chrome.isSearchFocused = false
        onSearchFocusChange?.invoke(false)
        if (isBottomAzPadMode) {
            chrome.isOverlaySearchBarOpen = false
        }
    }

    val activateBuiltInKeyboard: () -> Unit = {
        chrome.isPendingSystemKeyboardFocus = false
        keyboardController?.hide()
        focusManager.clearFocus()
        if (isBottomAzPadMode) {
            chrome.isOverlaySearchBarOpen = true
        }
        chrome.isBuiltInKeyboardVisible = true
        chrome.isSearchFocused = true
        onSearchFocusChange?.invoke(true)
    }

    val requestSystemKeyboard: () -> Unit = {
        chrome.isPendingSystemKeyboardFocus = true
        chrome.isSearchFocused = false
        chrome.isBuiltInKeyboardVisible = false
        if (isBottomAzPadMode) {
            chrome.isOverlaySearchBarOpen = true
        }
        chrome.systemKeyboardRequestTick++
    }

    val switchKeyboardMode: (DrawerKeyboardMode) -> Unit = { nextMode ->
        if (nextMode == DrawerKeyboardMode.SYSTEM) {
            chrome.activeKeyboardModeOverride = DrawerKeyboardMode.SYSTEM
            requestSystemKeyboard()
        } else {
            val resolvedNext = if (
                chrome.activeKeyboardModeOverride == DrawerKeyboardMode.SYSTEM &&
                state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM
            ) {
                state.settings.drawerKeyboardMode
            } else {
                nextMode
            }
            chrome.activeKeyboardModeOverride = if (resolvedNext == state.settings.drawerKeyboardMode) null else resolvedNext
            activateBuiltInKeyboard()
        }
    }

    LaunchedEffect(chrome.systemKeyboardRequestTick) {
        if (chrome.systemKeyboardRequestTick <= 0 || useBuiltInKeyboard) return@LaunchedEffect
        try {
            // Let DrawerBuiltInKeyboard collapse and BasicTextField attach its FocusRequester.
            // Request focus directly on searchFocusRequester (avoiding root-view focus search
            // across HomeScreen's HorizontalPager) and show IME cleanly once.
            withFrameNanos { }
            withFrameNanos { }
            var focused = false
            repeat(6) { attempt ->
                val requested = runCatching {
                    chrome.searchFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                withFrameNanos { }
                if (requested && chrome.isSearchFocused) {
                    focused = true
                    return@repeat
                }
                if (attempt < 5) delay(25L)
            }
            if (focused || chrome.isSearchFocused) {
                keyboardController?.show()
            }
        } finally {
            chrome.isPendingSystemKeyboardFocus = false
        }
    }

    LaunchedEffect(autoFocusSearch, isBottomAzPadMode, useBuiltInKeyboard) {
        if (autoFocusSearch) {
            if (isBottomAzPadMode) {
                chrome.isOverlaySearchBarOpen = true
            }
            if (useBuiltInKeyboard) {
                activateBuiltInKeyboard()
            } else {
                requestSystemKeyboard()
            }
            onSearchAutoFocusConsumed()
        }
    }

    val drawerCols = state.settings.drawerColumns
    val isTransparentDrawerSurface = isEmbeddedWidget &&
        state.settings.surfaceOpacityPercent == 0 &&
        !state.settings.showWidgetBorders &&
        !state.settings.widgetBlurEnabled
    val deviceProfiles = LocalDeviceProfiles.current
    val onToggleProfileQuietMode = LocalOnToggleProfileQuietMode.current
    val onOpenPrivateSpaceSettings = LocalOnOpenPrivateSpaceSettings.current
    val onLongPressProfileApp = LocalOnLongPressProfileApp.current
    val workProfile = remember(deviceProfiles) {
        deviceProfiles.firstOrNull { it.type == AppProfileType.WORK }
    }
    val privateProfile = remember(deviceProfiles) {
        deviceProfiles.firstOrNull { it.type == AppProfileType.PRIVATE }
    }
    val personalApps = remember(allApps) {
        allApps.filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
    }
    val workApps = remember(allApps) {
        allApps.filter { it.profileType == AppProfileType.WORK }
    }
    val privateApps = remember(allApps, privateProfile) {
        if (privateProfile != null && !privateProfile.isQuietMode) {
            allApps.filter { it.profileType == AppProfileType.PRIVATE }
        } else {
            emptyList()
        }
    }
    val hasWorkProfile = workProfile != null || workApps.isNotEmpty()
    var selectedProfileTab by remember { mutableStateOf(DrawerProfileTab.PERSONAL) }
    LaunchedEffect(hasWorkProfile) {
        if (!hasWorkProfile && selectedProfileTab != DrawerProfileTab.PERSONAL) {
            selectedProfileTab = DrawerProfileTab.PERSONAL
        }
    }
    val drawerEffectiveApps = remember(
        personalApps,
        workApps,
        privateApps,
        hasWorkProfile,
        selectedProfileTab,
        searchQuery
    ) {
        if (searchQuery.isNotBlank()) {
            personalApps + workApps.filterNot { it.isProfilePaused } + privateApps
        } else if (hasWorkProfile && selectedProfileTab == DrawerProfileTab.WORK) {
            workApps
        } else {
            personalApps
        }
    }
    val showPrivateSpaceCard = remember(
        privateProfile,
        state.settings.hidePrivateSpaceInDrawer,
        filterMode,
        selectedAzLetter,
        selectedProfileTab,
        searchQuery
    ) {
        val pp = privateProfile ?: return@remember false
        if (filterMode != DrawerFilterMode.ALL || selectedAzLetter != null || selectedProfileTab != DrawerProfileTab.PERSONAL) {
            return@remember false
        }
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            "private space".contains(q, ignoreCase = true) || q.equals("private", ignoreCase = true)
        } else {
            !state.settings.hidePrivateSpaceInDrawer && !pp.isEntryPointHidden
        }
    }
    val appIconByPackage = remember(allApps) {
        allApps.associate { it.packageName to it.icon }
    }

    val catalog = rememberAppDrawerCatalogData(
        state = state,
        allApps = drawerEffectiveApps,
        appsByKey = appsByKey,
        appShortcutSearchResults = appShortcutSearchResults,
        contactSearchResults = contactSearchResults,
        hasContactsPermission = hasContactsPermission,
        notifications = notifications,
        searchQuery = searchQuery,
        selectedAzLetter = selectedAzLetter,
        filterMode = filterMode,
        sortMode = state.settings.drawerSortMode,
        refreshKey = refreshKey,
        drawerCols = drawerCols
    )

    val isAnyDragActive = isDraggingOverHome ||
        isDraggingDrawerAppInDrawer ||
        draggedAppKey != null ||
        draggedShortcutId != null ||
        draggedContactLookupKey != null

    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    DisposableEffect(gridState, scope, drawerCols, onRegisterScrollController, onUnregisterScrollController) {
        onRegisterScrollController?.invoke(
            { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 },
            { scope.launch { gridState.fastScrollToTop(drawerCols) } }
        )
        onDispose {
            onUnregisterScrollController?.invoke()
        }
    }
    DisposableEffect(chrome, isBottomAzPadMode, onRegisterSearchOverlayCloser, onUnregisterSearchOverlayCloser) {
        onRegisterSearchOverlayCloser?.invoke(
            { chrome.isBuiltInKeyboardVisible || (isBottomAzPadMode && chrome.isOverlaySearchBarOpen) },
            { clearSearchFocus() }
        )
        onDispose {
            onUnregisterSearchOverlayCloser?.invoke()
        }
    }
    var prevAzLetter by remember { mutableStateOf(selectedAzLetter) }
    LaunchedEffect(selectedAzLetter) {
        if (prevAzLetter != null && selectedAzLetter == null) {
            gridState.scrollToItem(0)
        }
        prevAzLetter = selectedAzLetter
    }
    LaunchedEffect(filterMode, state.settings.drawerSortMode) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.scrollToItem(0)
        }
    }

    val density = LocalDensity.current
    val closeGridDragThresholdPx = with(density) { 72.dp.toPx() }
    val closeGridFlingThresholdPx = with(density) { 420.dp.toPx() }
    val closeHandleDragThresholdPx = with(density) { 56.dp.toPx() }

    val swipeDownToCloseEnabled = !isEmbeddedWidget && state.settings.drawerSwipeDownToClose
    val swipeDownActionAtTop: (() -> Unit)? = if (isEmbeddedWidget) {
        onEmbeddedSwipeDownAtTop
    } else if (swipeDownToCloseEnabled) {
        onClose
    } else {
        null
    }
    val swipeDownAtTopEnabled = swipeDownActionAtTop != null
    val swipeUpActionAtBottom: (() -> Unit)? = if (isEmbeddedWidget) onEmbeddedSwipeUpAtBottom else null
    val swipeUpAtBottomEnabled = swipeUpActionAtBottom != null
    val widgetHorizScrollBlocker = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(x = available.x, y = 0f)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(x = available.x, y = 0f)
        }
    }
    val drawerHeightPercent = state.settings.drawerHeightPercent.coerceIn(
        DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
        DrawerLayoutConfig.MAX_HEIGHT_PERCENT
    )
    val isCompactDrawer = drawerHeightPercent < 100
    val baseSheetFraction = (drawerHeightPercent / 100f).coerceIn(0.45f, 1f)
    val scrollToExpandEnabled = !isEmbeddedWidget && isCompactDrawer && state.settings.drawerScrollToExpandHeight
    val sheetFractionState = remember(drawerHeightPercent) { mutableFloatStateOf(baseSheetFraction) }
    val sheetSettleJobHolder = remember { arrayOfNulls<Job>(1) }
    val viewportHeightPxHolder = remember { FloatArray(1) }
    LaunchedEffect(scrollToExpandEnabled, baseSheetFraction) {
        if (!scrollToExpandEnabled) {
            sheetSettleJobHolder[0]?.cancel()
            sheetSettleJobHolder[0] = null
            sheetFractionState.floatValue = baseSheetFraction
        }
    }

    val boundaryTracker = remember { BoundaryOverscrollTracker() }

    val swipeDownToCloseConnection = rememberDrawerBoundarySwipeConnection(
        swipeDownActionAtTop = swipeDownActionAtTop,
        swipeDownAtTopEnabled = swipeDownAtTopEnabled,
        swipeUpActionAtBottom = swipeUpActionAtBottom,
        swipeUpAtBottomEnabled = swipeUpAtBottomEnabled,
        isAnyDragActive = isAnyDragActive,
        isEmbeddedWidget = isEmbeddedWidget,
        isBottomAzPadMode = isBottomAzPadMode,
        isOverlaySearchBarOpen = chrome.isOverlaySearchBarOpen,
        searchQuery = searchQuery,
        isSearchFocused = chrome.isSearchFocused,
        gridState = gridState,
        closeGridDragThresholdPx = closeGridDragThresholdPx,
        closeGridFlingThresholdPx = closeGridFlingThresholdPx,
        boundaryTracker = boundaryTracker,
        clearSearchFocus = clearSearchFocus,
        keyboardController = keyboardController,
        canExpandSheetOnScroll = scrollToExpandEnabled,
        baseSheetFraction = baseSheetFraction,
        getSheetFraction = { sheetFractionState.floatValue },
        onSheetFractionSnap = { nextFrac ->
            sheetSettleJobHolder[0]?.cancel()
            sheetSettleJobHolder[0] = null
            sheetFractionState.floatValue = nextFrac
        },
        onSheetFractionSettle = { targetFrac, initialVelFracPerSec ->
            sheetSettleJobHolder[0]?.cancel()
            sheetSettleJobHolder[0] = scope.launch {
                animate(
                    initialValue = sheetFractionState.floatValue,
                    targetValue = targetFrac,
                    initialVelocity = initialVelFracPerSec,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { value, _ ->
                    sheetFractionState.floatValue = value.coerceIn(baseSheetFraction, 1f)
                }
            }
        },
        getViewportHeightPx = { viewportHeightPxHolder[0] }
    )
    val isBottomSearch = state.settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM
    val azRailPosition = state.settings.drawerAzRailPosition
    val showSections = !catalog.isSearching && state.settings.showDrawerSections

    val azData = rememberAppDrawerAzData(
        state = state,
        allApps = allApps,
        catalog = catalog,
        selectedAzLetter = selectedAzLetter,
        filterMode = filterMode,
        isAnyDragActive = isAnyDragActive,
        azRailPosition = azRailPosition,
        isBottomAzPadMode = isBottomAzPadMode
    )

    LaunchedEffect(isAnyDragActive, catalog.isSearching, isBottomAzPadMode) {
        if ((!isBottomAzPadMode || isAnyDragActive || catalog.isSearching) && chrome.isAzPadOverlayVisible) {
            chrome.closeAzPad()
        }
    }

    val azPadGapSlopPx = with(density) { 10.dp.toPx() }
    if (onExternalAzPadOverlayChange != null) {
        DrawerExternalAzPadSyncEffect(
            chrome = chrome,
            isBottomAzPadMode = isBottomAzPadMode,
            azPadGridRows = azData.azPadGridRows,
            activeAzLetter = azData.azFilterResult?.letter ?: selectedAzLetter?.takeIf { !catalog.isSearching && it != "★" },
            onExternalAzPadOverlayChange = onExternalAzPadOverlayChange
        )
    }

    val hasVisibleOtherAppsSection = DrawerSectionOption.OTHER_APPS in azData.activeOrderedSections
    val isFlatSortedMode = !catalog.isSearching && state.settings.drawerSortMode != DrawerSortMode.SMART
    val restTilesByStableKey = remember(catalog.restUnifiedTiles) {
        catalog.restUnifiedTiles.associateBy { it.stableKey }
    }
    val sortedTilesByStableKey = remember(catalog.sortedFlatTiles) {
        catalog.sortedFlatTiles.associateBy { it.stableKey }
    }
    val currentVisibleRailLabelState = remember(
        azData.azRailEntries,
        restTilesByStableKey,
        sortedTilesByStableKey,
        hasVisibleOtherAppsSection,
        isFlatSortedMode
    ) {
        derivedStateOf {
            if (azData.azRailEntries.isEmpty()) return@derivedStateOf null
            if (isFlatSortedMode) {
                if (sortedTilesByStableKey.isEmpty()) return@derivedStateOf "★"
                val visibleItems = gridState.layoutInfo.visibleItemsInfo
                for (info in visibleItems) {
                    val keyStr = info.key as? String ?: continue
                    val tile = when {
                        keyStr.startsWith("sorted_chip_row_") -> {
                            val restPart = keyStr.removePrefix("sorted_chip_row_")
                            val firstUnderscore = restPart.indexOf('_')
                            if (firstUnderscore >= 0) sortedTilesByStableKey[restPart.substring(firstUnderscore + 1)] else null
                        }
                        keyStr.startsWith("sorted_") -> sortedTilesByStableKey[keyStr.removePrefix("sorted_")]
                        else -> null
                    }
                    if (tile != null) {
                        val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                        return@derivedStateOf if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
                    }
                }
                return@derivedStateOf "★"
            }
            if (!hasVisibleOtherAppsSection || restTilesByStableKey.isEmpty()) return@derivedStateOf "★"
            val visibleItems = gridState.layoutInfo.visibleItemsInfo
            for (info in visibleItems) {
                val keyStr = info.key as? String ?: continue
                val direct = restTilesByStableKey[keyStr]
                val tile = direct ?: if (keyStr.startsWith("other_apps_chip_row_")) {
                    val restPart = keyStr.removePrefix("other_apps_chip_row_")
                    val firstUnderscore = restPart.indexOf('_')
                    if (firstUnderscore >= 0) restTilesByStableKey[restPart.substring(firstUnderscore + 1)] else null
                } else {
                    null
                }
                if (tile != null) {
                    val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                    return@derivedStateOf if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
                }
            }
            "★"
        }
    }

    val topResultLabel = when (filterMode) {
        DrawerFilterMode.FOLDERS -> catalog.filteredAllFolders.firstOrNull()?.name
        DrawerFilterMode.ADDED -> catalog.filteredAddedTiles.firstOrNull()?.sortLabel
        DrawerFilterMode.RECENTLY_UPDATED -> catalog.filteredRecentlyUpdatedTiles.firstOrNull()?.sortLabel
        DrawerFilterMode.HIDDEN -> catalog.filteredHiddenTiles.firstOrNull()?.sortLabel
            ?: catalog.filteredHiddenFolders.firstOrNull()?.name
        DrawerFilterMode.ALL -> when {
            catalog.unifiedTiles.isNotEmpty() -> catalog.unifiedTiles.first().sortLabel
            catalog.drawerFolders.isNotEmpty() -> catalog.drawerFolders.first().name
            catalog.visibleAppShortcuts.isNotEmpty() -> catalog.visibleAppShortcuts.first().label
            catalog.visibleContacts.isNotEmpty() -> catalog.visibleContacts.first().displayName
            else -> null
        }
    }
    val hintText = when {
        catalog.isSearching && topResultLabel != null -> if (useBuiltInKeyboard) {
            "Tap Go to open $topResultLabel"
        } else {
            "Tap Search on keyboard to open $topResultLabel"
        }
        filterMode == DrawerFilterMode.HIDDEN -> "Showing hidden items • Long-press any item to unhide"
        filterMode == DrawerFilterMode.FOLDERS -> "Showing all created folders • Tap Show all to reset"
        filterMode == DrawerFilterMode.ADDED -> "Showing added shortcuts & contacts • Tap Show all to reset"
        filterMode == DrawerFilterMode.RECENTLY_UPDATED -> "Showing apps updated in the last 7 days • Tap Show all to reset"
        azData.azFilterResult != null -> if (isBottomAzPadMode) "Filter \"${azData.azFilterResult.letter}\" • Swipe outside pad or tap Show all" else "Letter \"${azData.azFilterResult.letter}\" • Tap ★ or Show all for full drawer"
        else -> if (swipeDownToCloseEnabled) "Swipe down to close • Drag apps together for folders • Drag folders to Home to link" else "Drag apps together for folders • Drag folders to Home to link"
    }

    val onSearchSubmit: () -> Unit = {
        chrome.isBuiltInKeyboardVisible = false
        submitTopDrawerSearchResult(
            catalog = catalog,
            filterMode = filterMode,
            keyboardController = keyboardController,
            onLaunchApp = onLaunchApp,
            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
            onOpenContact = onOpenContact,
            onFolderClick = onFolderClick,
            onLaunchAvailableShortcut = onLaunchAvailableShortcut
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (!isEmbeddedWidget && isDraggingOverHome) 0f else 1f)
    ) {
        val isSheetFullyExpanded by remember(sheetFractionState, isCompactDrawer, isEmbeddedWidget) {
            derivedStateOf {
                isEmbeddedWidget || !isCompactDrawer || sheetFractionState.floatValue >= 0.992f
            }
        }

        if (!isEmbeddedWidget && isCompactDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrimOverlayLight)
                    .clickable(
                        enabled = !isAnyDragActive,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        keyboardController?.hide()
                        onClose()
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isEmbeddedWidget) Modifier
                    else Modifier
                        .statusBarsPadding()
                        .imePadding()
                )
        ) {
            val drawerTopRadius = (LocalLauncherCornerRadiusDp.current * 1.18f).roundToInt().coerceIn(0, 32).dp
            val sheetShape = if (!isSheetFullyExpanded) {
                RoundedCornerShape(topStart = drawerTopRadius, topEnd = drawerTopRadius)
            } else {
                RoundedCornerShape(0.dp)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(
                        when {
                            isEmbeddedWidget -> Modifier.fillMaxSize()
                            isCompactDrawer -> Modifier
                                .layout { measurable, constraints ->
                                    val maxH = constraints.maxHeight
                                    if (maxH > 0) {
                                        viewportHeightPxHolder[0] = maxH.toFloat()
                                    }
                                    val frac = sheetFractionState.floatValue.coerceIn(baseSheetFraction, 1f)
                                    val targetH = (maxH * frac).roundToInt().coerceIn(1, maxH.coerceAtLeast(1))
                                    val placeable = measurable.measure(
                                        constraints.copy(minHeight = targetH, maxHeight = targetH)
                                    )
                                    layout(placeable.width, placeable.height) {
                                        placeable.place(0, 0)
                                    }
                                }
                                .wallpaperBlurBackdrop(
                                    shape = sheetShape,
                                    ignoreParentBlur = true
                                )
                                .frostedGlassSurface(
                                    palette = palette,
                                    shape = sheetShape,
                                    surfaceColor = palette.drawerBackground,
                                    borderWidth = if (isSheetFullyExpanded) 0.dp else 1.dp,
                                    elevatedSheen = !isSheetFullyExpanded
                                )
                            else -> Modifier
                                .fillMaxSize()
                                .wallpaperBlurBackdrop(
                                    shape = sheetShape,
                                    ignoreParentBlur = true
                                )
                                .frostedGlassSurface(
                                    palette = palette,
                                    shape = sheetShape,
                                    surfaceColor = palette.drawerBackground,
                                    borderWidth = 0.dp,
                                    elevatedSheen = false
                                )
                        }
                    )
                    .onGloballyPositioned { coords ->
                        onRegisterDrawerTopY(coords.positionInRoot().y)
                    }
                    .then(if (isEmbeddedWidget) Modifier else Modifier.navigationBarsPadding())
                    .padding(
                        horizontal = when {
                            isEmbeddedWidget && azData.showAzRail -> 2.dp
                            isEmbeddedWidget -> 4.dp
                            azData.showAzRail -> 10.dp
                            else -> 16.dp
                        }
                    )
                    .then(
                        if (isEmbeddedWidget) {
                            if (onEmbeddedWidgetOptionsClick != null) {
                                @OptIn(ExperimentalFoundationApi::class)
                                Modifier.combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                    onLongClick = onEmbeddedWidgetOptionsClick
                                )
                            } else {
                                Modifier
                            }
                        } else {
                            Modifier.clickable(
                                enabled = !isDraggingOverHome,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                        }
                    )
            ) {
                val chromeData = DrawerChromeData(
                    searchQuery = searchQuery,
                    selectedAzLetter = selectedAzLetter,
                    isSearching = catalog.isSearching,
                    isEmbeddedWidget = isEmbeddedWidget,
                    filterMode = filterMode,
                    foldersCount = catalog.totalCreatedFoldersCount,
                    addedItemsCount = catalog.totalAddedItemsCount,
                    recentlyUpdatedCount = catalog.totalRecentlyUpdatedCount,
                    totalHiddenItemsCount = catalog.totalHiddenItemsCount,
                    sortMode = state.settings.drawerSortMode,
                    hasReorderablePinnedItems = catalog.hasReorderablePinnedItems,
                    azFilterResult = azData.azFilterResult,
                    azPadGridRows = azData.azPadGridRows,
                    azPadGapSlopPx = azPadGapSlopPx,
                    useBuiltInKeyboard = useBuiltInKeyboard,
                    effectiveKeyboardMode = effectiveKeyboardMode
                )
                val chromeCallbacks = DrawerChromeCallbacks(
                    clearSearchFocus = clearSearchFocus,
                    onActivateBuiltInKeyboard = activateBuiltInKeyboard,
                    onSwitchKeyboardMode = switchKeyboardMode,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectAzLetter = onSelectAzLetter,
                    onSearchFocusChange = onSearchFocusChange,
                    onSearchSubmit = onSearchSubmit,
                    onSelectFilterMode = onSelectFilterMode,
                    onSelectSortMode = onSelectSortMode,
                    onCreateDrawerFolder = onCreateDrawerFolder,
                    onReorderPinnedItems = onReorderPinnedItems,
                    onAddDrawerShortcut = onAddDrawerShortcut,
                    onAddDrawerContact = onAddDrawerContact,
                    onCreateContact = onCreateContact,
                    onOpenSettings = onOpenSettings,
                    onBackupLayout = onBackupLayout,
                    onRestoreLayout = onRestoreLayout,
                    onWidgetOptionsClick = onEmbeddedWidgetOptionsClick
                )
                val sheetHasWallpaperBlur = LocalParentHasWallpaperBlur.current ||
                    (!isEmbeddedWidget && LocalWallpaperBlurRenderState.current.isEnabled)
                val parentLaunchContactDynamicAction = LocalOnLaunchContactDynamicAction.current
                val latestClearSearchFocus by rememberUpdatedState(clearSearchFocus)
                val latestParentLaunchDynamic by rememberUpdatedState(parentLaunchContactDynamicAction)
                val drawerLaunchContactDynamicAction: ((CachedContact, ContactDynamicAction) -> Unit)? = remember(
                    parentLaunchContactDynamicAction != null
                ) {
                    if (parentLaunchContactDynamicAction != null) {
                        { contact, action ->
                            latestClearSearchFocus()
                            latestParentLaunchDynamic?.invoke(contact, action)
                        }
                    } else {
                        null
                    }
                }
                CompositionLocalProvider(
                    LocalParentHasWallpaperBlur provides sheetHasWallpaperBlur,
                    LocalOnLaunchContactDynamicAction provides drawerLaunchContactDynamicAction
                ) {
                DrawerTopHeaderSection(
                    state = state,
                    chrome = chrome,
                    data = chromeData,
                    cb = chromeCallbacks,
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    isBottomSearch = isBottomSearch,
                    isBottomAzPadMode = isBottomAzPadMode,
                    isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                    isAnyDragActive = isAnyDragActive,
                    hoverTarget = hoverTarget,
                    swipeDownActionAtTop = swipeDownActionAtTop,
                    swipeDownAtTopEnabled = swipeDownAtTopEnabled,
                    closeHandleDragThresholdPx = closeHandleDragThresholdPx,
                    topResultLabel = topResultLabel,
                    hintText = hintText
                )

                if (hasWorkProfile && !catalog.isSearching && filterMode == DrawerFilterMode.ALL) {
                    DrawerProfileTabBar(
                        selectedTab = selectedProfileTab,
                        workAppsCount = workApps.size,
                        workProfile = workProfile,
                        onSelectTab = { tab ->
                            selectedProfileTab = tab
                            if (selectedAzLetter != null) onSelectAzLetter(null)
                            scope.launch { gridState.scrollToItem(0) }
                        },
                        onToggleWorkQuietMode = workProfile?.let { wp ->
                            onToggleProfileQuietMode?.let { toggle ->
                                { enableQuiet -> toggle(wp.serialNumber, enableQuiet) }
                            }
                        }
                    )
                    if (selectedProfileTab == DrawerProfileTab.WORK && workProfile?.isQuietMode == true) {
                        WorkProfilePausedBanner(
                            onResumeWorkProfile = {
                                onToggleProfileQuietMode?.invoke(workProfile.serialNumber, false)
                            }
                        )
                    }
                }

                val showContactsPermissionBanner = catalog.isSearching && !hasContactsPermission
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val isFlatSorted = !catalog.isSearching && state.settings.drawerSortMode != DrawerSortMode.SMART
                    if (
                        filterMode == DrawerFilterMode.ALL &&
                        azData.azFilterResult == null &&
                        (if (isFlatSorted) catalog.sortedFlatTiles.isEmpty() else azData.activeOrderedSections.isEmpty()) &&
                        catalog.visibleAppShortcuts.isEmpty() &&
                        catalog.visibleContacts.isEmpty() &&
                        !showContactsPermissionBanner &&
                        !showPrivateSpaceCard
                    ) {
                        DrawerEmptyState(
                            palette = palette,
                            keyboardController = keyboardController,
                            swipeDownActionAtTop = swipeDownActionAtTop,
                            swipeDownAtTopEnabled = swipeDownAtTopEnabled,
                            swipeUpActionAtBottom = swipeUpActionAtBottom,
                            swipeUpAtBottomEnabled = swipeUpAtBottomEnabled,
                            closeHandleDragThresholdPx = closeHandleDragThresholdPx
                        )
                    } else {
                        AppDrawerGridViewport(
                            state = state,
                            chrome = chrome,
                            catalog = catalog,
                            azData = azData,
                            palette = palette,
                            haptic = haptic,
                            keyboardController = keyboardController,
                            scope = scope,
                            gridState = gridState,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos,
                            drawerCols = drawerCols,
                            isEmbeddedWidget = isEmbeddedWidget,
                            isBottomSearch = isBottomSearch,
                            isTransparentDrawerSurface = isTransparentDrawerSurface,
                            showSections = showSections,
                            filterMode = filterMode,
                            sortMode = state.settings.drawerSortMode,
                            showContactsPermissionBanner = showContactsPermissionBanner,
                            privateProfile = if (showPrivateSpaceCard) privateProfile else null,
                            privateApps = privateApps,
                            onTogglePrivateSpaceLock = { lock ->
                                privateProfile?.let { pp -> onToggleProfileQuietMode?.invoke(pp.serialNumber, lock) }
                            },
                            onOpenPrivateSpaceSettings = { onOpenPrivateSpaceSettings?.invoke() },
                            onLongPressPrivateApp = onLongPressProfileApp,
                            isAnyDragActive = isAnyDragActive,
                            azRailPosition = azRailPosition,
                            currentVisibleRailLabelState = currentVisibleRailLabelState,
                            boundaryTracker = boundaryTracker,
                            swipeDownToCloseConnection = swipeDownToCloseConnection,
                            widgetHorizScrollBlocker = widgetHorizScrollBlocker,
                            draggedAppKey = draggedAppKey,
                            draggedShortcutId = draggedShortcutId,
                            draggedContactLookupKey = draggedContactLookupKey,
                            hoverTarget = hoverTarget,
                            clearSearchFocus = clearSearchFocus,
                            onSelectFilterMode = onSelectFilterMode,
                            onSelectSortMode = onSelectSortMode,
                            onSelectAzLetter = onSelectAzLetter,
                            onRegisterDrawerBounds = onRegisterDrawerBounds,
                            onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                            onLaunchApp = { app ->
                                clearSearchFocus()
                                onLaunchApp(app)
                            },
                            onLaunchPinnedShortcut = { sc ->
                                clearSearchFocus()
                                onLaunchPinnedShortcut(sc)
                            },
                            onLaunchAvailableShortcut = { scItem ->
                                clearSearchFocus()
                                onLaunchAvailableShortcut(scItem)
                            },
                            onPinAvailableShortcut = onPinAvailableShortcut,
                            onOpenContact = { contact ->
                                clearSearchFocus()
                                onOpenContact(contact)
                            },
                            onDialContact = { contact ->
                                clearSearchFocus()
                                onDialContact(contact)
                            },
                            onMessageContact = { contact ->
                                clearSearchFocus()
                                onMessageContact(contact)
                            },
                            onLongPressContact = onLongPressContact,
                            onFolderClick = { folder ->
                                clearSearchFocus()
                                onFolderClick(folder)
                            },
                            onLongPressRecentSearchItem = onLongPressRecentSearchItem,
                            onClearRecentSearches = onClearRecentSearches,
                            onRequestContactsPermission = onRequestContactsPermission,
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        )
                    }
                }

                DrawerBottomControlsSection(
                    state = state,
                    chrome = chrome,
                    data = chromeData,
                    cb = chromeCallbacks,
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    isBottomSearch = isBottomSearch,
                    isBottomAzPadMode = isBottomAzPadMode,
                    isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                    isAnyDragActive = isAnyDragActive,
                    swipeUpActionAtBottom = swipeUpActionAtBottom,
                    swipeUpAtBottomEnabled = swipeUpAtBottomEnabled,
                    closeHandleDragThresholdPx = closeHandleDragThresholdPx
                )

                if (useBuiltInKeyboard && chrome.isBuiltInKeyboardVisible && !isAnyDragActive) {
                    DrawerBuiltInKeyboard(
                        mode = effectiveKeyboardMode,
                        hasQuery = searchQuery.isNotEmpty(),
                        topResultLabel = topResultLabel,
                        compact = isEmbeddedWidget,
                        onAppend = { ch ->
                            if (selectedAzLetter != null) {
                                onSelectAzLetter(null)
                            }
                            onSearchQueryChange(searchQuery + ch)
                        },
                        onBackspace = {
                            if (searchQuery.isNotEmpty()) {
                                onSearchQueryChange(searchQuery.dropLast(1))
                            }
                        },
                        onClear = {
                            if (searchQuery.isNotEmpty()) {
                                onSearchQueryChange("")
                            }
                        },
                        onSubmit = onSearchSubmit,
                        onSwitchMode = switchKeyboardMode,
                        onHide = clearSearchFocus,
                        modifier = Modifier.padding(
                            top = if (isEmbeddedWidget) 3.dp else 4.dp,
                            bottom = if (isEmbeddedWidget) 2.dp else 8.dp
                        )
                    )
                }
                }
            }

            if (onExternalAzPadOverlayChange == null && isBottomAzPadMode && azData.azPadGridRows.isNotEmpty()) {
                DrawerInternalAzPadHost(
                    chrome = chrome,
                    rows = azData.azPadGridRows,
                    activeAzLetter = azData.azFilterResult?.letter ?: selectedAzLetter?.takeIf { !catalog.isSearching && it != "★" },
                    dimBackground = state.settings.drawerAzPadDimBackground,
                    widthPercent = state.settings.drawerAzPadWidthPercent,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun rememberDrawerBoundarySwipeConnection(
    swipeDownActionAtTop: (() -> Unit)?,
    swipeDownAtTopEnabled: Boolean,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    isAnyDragActive: Boolean,
    isEmbeddedWidget: Boolean,
    isBottomAzPadMode: Boolean,
    isOverlaySearchBarOpen: Boolean,
    searchQuery: String,
    isSearchFocused: Boolean,
    gridState: LazyGridState,
    closeGridDragThresholdPx: Float,
    closeGridFlingThresholdPx: Float,
    boundaryTracker: BoundaryOverscrollTracker,
    clearSearchFocus: () -> Unit,
    keyboardController: SoftwareKeyboardController?,
    canExpandSheetOnScroll: Boolean = false,
    baseSheetFraction: Float = 1f,
    getSheetFraction: () -> Float = { 1f },
    onSheetFractionSnap: (Float) -> Unit = {},
    onSheetFractionSettle: (targetFraction: Float, initialVelocityFracPerSec: Float) -> Unit = { _, _ -> },
    getViewportHeightPx: () -> Float = { 0f }
): NestedScrollConnection {
    val latestSwipeDownAction by rememberUpdatedState(swipeDownActionAtTop)
    val latestSwipeDownEnabled by rememberUpdatedState(swipeDownAtTopEnabled)
    val latestSwipeUpAction by rememberUpdatedState(swipeUpActionAtBottom)
    val latestSwipeUpEnabled by rememberUpdatedState(swipeUpAtBottomEnabled)
    val latestAnyDragActive by rememberUpdatedState(isAnyDragActive)
    val latestEmbedded by rememberUpdatedState(isEmbeddedWidget)
    val latestBottomAzPad by rememberUpdatedState(isBottomAzPadMode)
    val latestOverlaySearchOpen by rememberUpdatedState(isOverlaySearchBarOpen)
    val latestSearchQuery by rememberUpdatedState(searchQuery)
    val latestSearchFocused by rememberUpdatedState(isSearchFocused)
    val latestClearSearchFocus by rememberUpdatedState(clearSearchFocus)
    val latestKeyboardController by rememberUpdatedState(keyboardController)
    val latestCanExpandSheet by rememberUpdatedState(canExpandSheetOnScroll)
    val latestBaseSheetFraction by rememberUpdatedState(baseSheetFraction)
    val latestGetSheetFraction by rememberUpdatedState(getSheetFraction)
    val latestOnSheetSnap by rememberUpdatedState(onSheetFractionSnap)
    val latestOnSheetSettle by rememberUpdatedState(onSheetFractionSettle)
    val latestGetViewportHeight by rememberUpdatedState(getViewportHeightPx)

    return remember(
        gridState,
        boundaryTracker,
        closeGridDragThresholdPx,
        closeGridFlingThresholdPx
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 4f) {
                    if (latestEmbedded && latestSearchFocused) {
                        latestClearSearchFocus()
                    } else if (latestBottomAzPad && latestOverlaySearchOpen && latestSearchQuery.isEmpty()) {
                        latestClearSearchFocus()
                    }
                }
                if (latestAnyDragActive) {
                    boundaryTracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput && latestCanExpandSheet) {
                    val vpH = latestGetViewportHeight()
                    if (vpH > 1f) {
                        val baseFrac = latestBaseSheetFraction
                        val curFrac = latestGetSheetFraction()
                        if (available.y < 0f && curFrac < 0.999f) {
                            val neededPx = (1f - curFrac) * vpH
                            val consumeUp = minOf(-available.y, neededPx)
                            val nextFrac = (curFrac + consumeUp / vpH).coerceIn(baseFrac, 1f)
                            latestOnSheetSnap(nextFrac)
                            boundaryTracker.markMovedUp()
                            return Offset(0f, -consumeUp)
                        } else if (
                            available.y > 0f &&
                            curFrac > baseFrac + 0.001f &&
                            gridState.firstVisibleItemIndex == 0 &&
                            gridState.firstVisibleItemScrollOffset == 0
                        ) {
                            val shrinkablePx = (curFrac - baseFrac) * vpH
                            val consumeDown = minOf(available.y, shrinkablePx)
                            val nextFrac = (curFrac - consumeDown / vpH).coerceIn(baseFrac, 1f)
                            latestOnSheetSnap(nextFrac)
                            boundaryTracker.invalidate()
                            return Offset(0f, consumeDown)
                        }
                    }
                }
                if (source == NestedScrollSource.UserInput) {
                    if (latestSwipeDownEnabled && available.y < -2f) boundaryTracker.markMovedUp()
                    if (latestSwipeUpEnabled && available.y > 2f) boundaryTracker.markMovedDown()
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (latestAnyDragActive) {
                    boundaryTracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        boundaryTracker.markScrolled()
                    } else {
                        if (latestSwipeDownEnabled) {
                            if (available.y < 0f) {
                                boundaryTracker.markMovedUp()
                            } else if (
                                available.y > 0f &&
                                boundaryTracker.canTriggerDown() &&
                                gridState.firstVisibleItemIndex == 0 &&
                                gridState.firstVisibleItemScrollOffset == 0
                            ) {
                                boundaryTracker.accumulatedDownPx += available.y
                                if (boundaryTracker.accumulatedDownPx >= closeGridDragThresholdPx) {
                                    boundaryTracker.invalidate()
                                    latestKeyboardController?.hide()
                                    latestSwipeDownAction?.invoke()
                                }
                            }
                        }
                        if (latestSwipeUpEnabled) {
                            if (available.y > 0f) {
                                boundaryTracker.markMovedDown()
                            } else if (
                                available.y < 0f &&
                                boundaryTracker.canTriggerUp() &&
                                !gridState.canScrollForward
                            ) {
                                boundaryTracker.accumulatedUpPx += -available.y
                                if (boundaryTracker.accumulatedUpPx >= closeGridDragThresholdPx) {
                                    boundaryTracker.invalidate()
                                    latestKeyboardController?.hide()
                                    latestSwipeUpAction?.invoke()
                                }
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (latestCanExpandSheet && !latestAnyDragActive) {
                    val vpH = latestGetViewportHeight()
                    val baseFrac = latestBaseSheetFraction
                    val curFrac = latestGetSheetFraction()
                    if (vpH > 1f && curFrac > baseFrac + 0.002f && curFrac < 0.998f) {
                        val midFrac = baseFrac + (1f - baseFrac) * 0.35f
                        val expand = when {
                            available.y < -180f -> true
                            available.y > 180f -> false
                            else -> curFrac >= midFrac
                        }
                        val target = if (expand) 1f else baseFrac
                        val velFrac = (-available.y / vpH).coerceIn(-6f, 6f)
                        latestOnSheetSettle(target, velFrac)
                        boundaryTracker.invalidate()
                        return Velocity(0f, available.y)
                    } else if (vpH > 1f && curFrac <= baseFrac + 0.002f && available.y < -600f) {
                        val velFrac = (-available.y / vpH).coerceIn(-6f, 6f)
                        latestOnSheetSettle(1f, velFrac)
                        boundaryTracker.markMovedUp()
                        return Velocity(0f, available.y * 0.5f)
                    }
                }
                if (available.y <= 0f) boundaryTracker.markMovedUp()
                if (available.y >= 0f) boundaryTracker.markMovedDown()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val shouldTriggerDown = latestSwipeDownEnabled &&
                    !latestAnyDragActive &&
                    boundaryTracker.canTriggerDown() &&
                    consumed.y == 0f &&
                    gridState.firstVisibleItemIndex == 0 &&
                    gridState.firstVisibleItemScrollOffset == 0 &&
                    available.y > closeGridFlingThresholdPx
                val shouldTriggerUp = !shouldTriggerDown &&
                    latestSwipeUpEnabled &&
                    !latestAnyDragActive &&
                    boundaryTracker.canTriggerUp() &&
                    consumed.y == 0f &&
                    !gridState.canScrollForward &&
                    available.y < -closeGridFlingThresholdPx
                boundaryTracker.invalidate()
                if (shouldTriggerDown) {
                    latestKeyboardController?.hide()
                    latestSwipeDownAction?.invoke()
                } else if (shouldTriggerUp) {
                    latestKeyboardController?.hide()
                    latestSwipeUpAction?.invoke()
                }
                return Velocity.Zero
            }
        }
    }
}

private fun submitTopDrawerSearchResult(
    catalog: AppDrawerCatalogData,
    filterMode: DrawerFilterMode,
    keyboardController: SoftwareKeyboardController?,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit
) {
    fun launchTile(tile: DrawerUnifiedTile) {
        keyboardController?.hide()
        when (tile) {
            is DrawerUnifiedTile.AppTile -> onLaunchApp(tile.app)
            is DrawerUnifiedTile.ShortcutTile -> onLaunchPinnedShortcut(tile.shortcut)
            is DrawerUnifiedTile.ContactTile -> onOpenContact(tile.contact)
        }
    }

    when (filterMode) {
        DrawerFilterMode.FOLDERS -> {
            catalog.filteredAllFolders.firstOrNull()?.let { folder ->
                keyboardController?.hide()
                onFolderClick(folder)
            }
            return
        }
        DrawerFilterMode.ADDED -> {
            catalog.filteredAddedTiles.firstOrNull()?.let { launchTile(it) }
            return
        }
        DrawerFilterMode.RECENTLY_UPDATED -> {
            catalog.filteredRecentlyUpdatedTiles.firstOrNull()?.let { launchTile(it) }
            return
        }
        DrawerFilterMode.HIDDEN -> {
            val firstHiddenTile = catalog.filteredHiddenTiles.firstOrNull()
            if (firstHiddenTile != null) {
                launchTile(firstHiddenTile)
            } else {
                catalog.filteredHiddenFolders.firstOrNull()?.let { folder ->
                    keyboardController?.hide()
                    onFolderClick(folder)
                }
            }
            return
        }
        DrawerFilterMode.ALL -> Unit
    }

    val firstTile = catalog.unifiedTiles.firstOrNull()
    val firstFolder = catalog.drawerFolders.firstOrNull()
    val firstAppShortcut = catalog.visibleAppShortcuts.firstOrNull()
    val firstContact = catalog.visibleContacts.firstOrNull()
    when {
        firstTile != null -> launchTile(firstTile)
        firstFolder != null -> {
            keyboardController?.hide()
            onFolderClick(firstFolder)
        }
        firstAppShortcut != null -> {
            keyboardController?.hide()
            onLaunchAvailableShortcut(firstAppShortcut)
        }
        firstContact != null -> {
            keyboardController?.hide()
            onOpenContact(firstContact.toCachedContact())
        }
    }
}

internal suspend fun LazyGridState.fastScrollToTop(columns: Int) {
    val jumpIndex = (columns.coerceAtLeast(1) * 2)
    if (firstVisibleItemIndex > jumpIndex) {
        scrollToItem(jumpIndex)
    }
    animateScrollToItem(0)
}
