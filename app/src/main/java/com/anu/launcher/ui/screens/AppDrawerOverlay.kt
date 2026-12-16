package com.anu.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.ui.unit.Dp

internal class EmbeddedSwipeUpTracker {
    var startedAtBottom: Boolean = false
    var gestureScrolledGrid: Boolean = false
    var gestureMovedDown: Boolean = false
    var accumulatedUpPx: Float = 0f

    fun onTouchDown(isRestingAtBottom: Boolean) {
        startedAtBottom = isRestingAtBottom
        gestureScrolledGrid = false
        gestureMovedDown = false
        accumulatedUpPx = 0f
    }

    fun invalidate() {
        startedAtBottom = false
        accumulatedUpPx = 0f
    }

    fun canTrigger(): Boolean = startedAtBottom && !gestureScrolledGrid && !gestureMovedDown
}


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
    val azPadBoundsHolder = DrawerAzPadBoundsHolder()
    val searchFocusRequester = FocusRequester()

    fun closeAzPad() {
        isAzPadOverlayVisible = false
        azPadHoveredLabel = null
        azPadAnchorRect = null
        hasEnteredAzPadInGesture = false
    }
}

@Composable
fun AppDrawerOverlay(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appShortcutSearchResults: List<AvailableAppShortcutItem> = emptyList(),
    contactSearchResults: List<ContactInfo>,
    hasContactsPermission: Boolean,
    notifications: List<ActiveNotificationItem> = emptyList(),
    searchQuery: String,
    selectedAzLetter: String? = null,
    filterMode: DrawerFilterMode = DrawerFilterMode.ALL,
    onSelectFilterMode: (DrawerFilterMode) -> Unit = {},
    onSelectSortMode: (DrawerSortMode) -> Unit = {},
    autoFocusSearch: Boolean,
    refreshKey: Int = 0,
    isDraggingOverHome: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    draggedAppKey: String?,
    draggedShortcutId: String? = null,
    draggedContactLookupKey: String? = null,
    hoverTarget: HoverTarget?,
    onSearchAutoFocusConsumed: () -> Unit,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onRegisterDrawerTopY: (Float) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit = {},
    onClose: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit = {},
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    onOpenContact: (CachedContact) -> Unit,
    onDialContact: (CachedContact) -> Unit,
    onMessageContact: (CachedContact) -> Unit,
    onLongPressContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    onClearRecentSearches: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    isEmbeddedWidget: Boolean = false,
    onEmbeddedWidgetOptionsClick: (() -> Unit)? = null,
    onEmbeddedSwipeDownAtTop: (() -> Unit)? = null,
    onEmbeddedSwipeUpAtBottom: (() -> Unit)? = null,
    onSearchFocusChange: ((Boolean) -> Unit)? = null,
    onExternalAzPadOverlayChange: ((ActiveAzPadOverlayState?) -> Unit)? = null,
    onRegisterScrollController: ((isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    onUnregisterScrollController: (() -> Unit)? = null,
    onRegisterSearchOverlayCloser: ((isOpen: () -> Boolean, close: () -> Unit) -> Unit)? = null,
    onUnregisterSearchOverlayCloser: (() -> Unit)? = null
) {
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
    val isTransparentDrawerSurface = isEmbeddedWidget && (palette.isTransparentTheme || state.settings.surfaceOpacityPercent == 0)
    val appIconByPackage = remember(allApps) {
        allApps.associate { it.packageName to it.icon }
    }

    val catalog = rememberAppDrawerCatalogData(
        state = state,
        allApps = allApps,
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

    val swipeCloseTracker = remember { DrawerSwipeCloseTracker() }
    val swipeUpTracker = remember { EmbeddedSwipeUpTracker() }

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
        swipeCloseTracker = swipeCloseTracker,
        swipeUpTracker = swipeUpTracker,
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
    LaunchedEffect(
        onExternalAzPadOverlayChange,
        isBottomAzPadMode,
        chrome.isAzPadOverlayVisible,
        azData.azPadGridRows,
        chrome.azPadHoveredLabel,
        azData.azFilterResult?.letter,
        chrome.azPadAnchorRect
    ) {
        if (onExternalAzPadOverlayChange != null) {
            if (isBottomAzPadMode && chrome.isAzPadOverlayVisible && azData.azPadGridRows.isNotEmpty()) {
                onExternalAzPadOverlayChange(
                    ActiveAzPadOverlayState(
                        rows = azData.azPadGridRows,
                        hoveredLabel = chrome.azPadHoveredLabel,
                        activeAzLetter = azData.azFilterResult?.letter ?: selectedAzLetter?.takeIf { !catalog.isSearching && it != "★" },
                        anchorButtonRect = chrome.azPadAnchorRect,
                        boundsHolder = chrome.azPadBoundsHolder
                    )
                )
            } else {
                onExternalAzPadOverlayChange(null)
            }
        }
    }

    DisposableEffect(onExternalAzPadOverlayChange) {
        onDispose {
            onExternalAzPadOverlayChange?.invoke(null)
        }
    }

    val hasVisibleOtherAppsSection = DrawerSectionOption.OTHER_APPS in azData.activeOrderedSections
    val restTilesByStableKey = remember(catalog.restUnifiedTiles) {
        catalog.restUnifiedTiles.associateBy { it.stableKey }
    }
    val currentVisibleRailLabelState = remember(
        azData.azRailEntries,
        restTilesByStableKey,
        hasVisibleOtherAppsSection
    ) {
        derivedStateOf {
            if (azData.azRailEntries.isEmpty()) return@derivedStateOf null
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
                            if (onEmbeddedWidgetOptionsClick != null &&
                                (!state.settings.showDrawerBottomBar || DrawerControlBarButton.MENU in state.settings.hiddenDrawerBottomBarButtons)
                            ) {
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
                val sheetHasWallpaperBlur = LocalParentHasWallpaperBlur.current ||
                    (!isEmbeddedWidget && LocalWallpaperBlurRenderState.current.current != null)
                CompositionLocalProvider(LocalParentHasWallpaperBlur provides sheetHasWallpaperBlur) {
                DrawerTopHeaderSection(
                    state = state,
                    chrome = chrome,
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    searchQuery = searchQuery,
                    selectedAzLetter = selectedAzLetter,
                    isSearching = catalog.isSearching,
                    isEmbeddedWidget = isEmbeddedWidget,
                    isBottomSearch = isBottomSearch,
                    isBottomAzPadMode = isBottomAzPadMode,
                    isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                    isAnyDragActive = isAnyDragActive,
                    hoverTarget = hoverTarget,
                    swipeDownActionAtTop = swipeDownActionAtTop,
                    swipeDownAtTopEnabled = swipeDownAtTopEnabled,
                    closeHandleDragThresholdPx = closeHandleDragThresholdPx,
                    topResultLabel = topResultLabel,
                    hintText = hintText,
                    azFilterResult = azData.azFilterResult,
                    azPadGridRows = azData.azPadGridRows,
                    azPadGapSlopPx = azPadGapSlopPx,
                    filterMode = filterMode,
                    foldersCount = catalog.totalCreatedFoldersCount,
                    addedItemsCount = catalog.totalAddedItemsCount,
                    totalHiddenItemsCount = catalog.totalHiddenItemsCount,
                    sortMode = state.settings.drawerSortMode,
                    hasReorderablePinnedItems = catalog.hasReorderablePinnedItems,
                    clearSearchFocus = clearSearchFocus,
                    useBuiltInKeyboard = useBuiltInKeyboard,
                    effectiveKeyboardMode = effectiveKeyboardMode,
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
                        !showContactsPermissionBanner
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
                            isAnyDragActive = isAnyDragActive,
                            azRailPosition = azRailPosition,
                            currentVisibleRailLabelState = currentVisibleRailLabelState,
                            swipeCloseTracker = swipeCloseTracker,
                            swipeUpTracker = swipeUpTracker,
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
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    searchQuery = searchQuery,
                    selectedAzLetter = selectedAzLetter,
                    isSearching = catalog.isSearching,
                    isEmbeddedWidget = isEmbeddedWidget,
                    isBottomSearch = isBottomSearch,
                    isBottomAzPadMode = isBottomAzPadMode,
                    isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                    isAnyDragActive = isAnyDragActive,
                    filterMode = filterMode,
                    foldersCount = catalog.totalCreatedFoldersCount,
                    addedItemsCount = catalog.totalAddedItemsCount,
                    totalHiddenItemsCount = catalog.totalHiddenItemsCount,
                    sortMode = state.settings.drawerSortMode,
                    hasReorderablePinnedItems = catalog.hasReorderablePinnedItems,
                    azFilterResult = azData.azFilterResult,
                    azPadGridRows = azData.azPadGridRows,
                    azPadGapSlopPx = azPadGapSlopPx,
                    swipeUpActionAtBottom = swipeUpActionAtBottom,
                    swipeUpAtBottomEnabled = swipeUpAtBottomEnabled,
                    closeHandleDragThresholdPx = closeHandleDragThresholdPx,
                    clearSearchFocus = clearSearchFocus,
                    useBuiltInKeyboard = useBuiltInKeyboard,
                    effectiveKeyboardMode = effectiveKeyboardMode,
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

            if (onExternalAzPadOverlayChange == null && isBottomAzPadMode && chrome.isAzPadOverlayVisible && azData.azPadGridRows.isNotEmpty()) {
                DrawerAzPadOverlay(
                    rows = azData.azPadGridRows,
                    hoveredLabel = chrome.azPadHoveredLabel,
                    activeAzLetter = azData.azFilterResult?.letter ?: selectedAzLetter?.takeIf { !catalog.isSearching && it != "★" },
                    anchorButtonRect = chrome.azPadAnchorRect,
                    boundsHolder = chrome.azPadBoundsHolder,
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
    swipeCloseTracker: DrawerSwipeCloseTracker,
    swipeUpTracker: EmbeddedSwipeUpTracker,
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
        swipeCloseTracker,
        swipeUpTracker,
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
                    swipeCloseTracker.invalidate()
                    swipeUpTracker.invalidate()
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
                            swipeCloseTracker.gestureMovedUp = true
                            swipeCloseTracker.accumulatedDownPx = 0f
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
                            swipeCloseTracker.invalidate()
                            return Offset(0f, consumeDown)
                        }
                    }
                }
                if (source == NestedScrollSource.UserInput) {
                    if (latestSwipeDownEnabled && available.y < -2f) {
                        swipeCloseTracker.gestureMovedUp = true
                        swipeCloseTracker.accumulatedDownPx = 0f
                    }
                    if (latestSwipeUpEnabled && available.y > 2f) {
                        swipeUpTracker.gestureMovedDown = true
                        swipeUpTracker.accumulatedUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (latestAnyDragActive) {
                    swipeCloseTracker.invalidate()
                    swipeUpTracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        swipeCloseTracker.gestureScrolledGrid = true
                        swipeCloseTracker.accumulatedDownPx = 0f
                        swipeUpTracker.gestureScrolledGrid = true
                        swipeUpTracker.accumulatedUpPx = 0f
                    } else {
                        if (latestSwipeDownEnabled) {
                            if (available.y < 0f) {
                                swipeCloseTracker.gestureMovedUp = true
                                swipeCloseTracker.accumulatedDownPx = 0f
                            } else if (
                                available.y > 0f &&
                                swipeCloseTracker.canTrigger() &&
                                gridState.firstVisibleItemIndex == 0 &&
                                gridState.firstVisibleItemScrollOffset == 0
                            ) {
                                swipeCloseTracker.accumulatedDownPx += available.y
                                if (swipeCloseTracker.accumulatedDownPx >= closeGridDragThresholdPx) {
                                    swipeCloseTracker.invalidate()
                                    swipeUpTracker.invalidate()
                                    latestKeyboardController?.hide()
                                    latestSwipeDownAction?.invoke()
                                }
                            }
                        }
                        if (latestSwipeUpEnabled) {
                            if (available.y > 0f) {
                                swipeUpTracker.gestureMovedDown = true
                                swipeUpTracker.accumulatedUpPx = 0f
                            } else if (
                                available.y < 0f &&
                                swipeUpTracker.canTrigger() &&
                                !gridState.canScrollForward
                            ) {
                                swipeUpTracker.accumulatedUpPx += -available.y
                                if (swipeUpTracker.accumulatedUpPx >= closeGridDragThresholdPx) {
                                    swipeUpTracker.invalidate()
                                    swipeCloseTracker.invalidate()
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
                        swipeCloseTracker.invalidate()
                        return Velocity(0f, available.y)
                    } else if (vpH > 1f && curFrac <= baseFrac + 0.002f && available.y < -600f) {
                        val velFrac = (-available.y / vpH).coerceIn(-6f, 6f)
                        latestOnSheetSettle(1f, velFrac)
                        swipeCloseTracker.gestureMovedUp = true
                        swipeCloseTracker.accumulatedDownPx = 0f
                        return Velocity(0f, available.y * 0.5f)
                    }
                }
                if (available.y <= 0f) {
                    swipeCloseTracker.gestureMovedUp = true
                    swipeCloseTracker.accumulatedDownPx = 0f
                }
                if (available.y >= 0f) {
                    swipeUpTracker.gestureMovedDown = true
                    swipeUpTracker.accumulatedUpPx = 0f
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val shouldTriggerDown = latestSwipeDownEnabled &&
                    !latestAnyDragActive &&
                    swipeCloseTracker.canTrigger() &&
                    consumed.y == 0f &&
                    gridState.firstVisibleItemIndex == 0 &&
                    gridState.firstVisibleItemScrollOffset == 0 &&
                    available.y > closeGridFlingThresholdPx
                val shouldTriggerUp = !shouldTriggerDown &&
                    latestSwipeUpEnabled &&
                    !latestAnyDragActive &&
                    swipeUpTracker.canTrigger() &&
                    consumed.y == 0f &&
                    !gridState.canScrollForward &&
                    available.y < -closeGridFlingThresholdPx
                swipeCloseTracker.invalidate()
                swipeUpTracker.invalidate()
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

@Composable
private fun DrawerTopHeaderSection(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    searchQuery: String,
    selectedAzLetter: String?,
    isSearching: Boolean,
    isEmbeddedWidget: Boolean,
    isBottomSearch: Boolean,
    isBottomAzPadMode: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    isAnyDragActive: Boolean,
    hoverTarget: HoverTarget?,
    swipeDownActionAtTop: (() -> Unit)?,
    swipeDownAtTopEnabled: Boolean,
    closeHandleDragThresholdPx: Float,
    topResultLabel: String?,
    hintText: String,
    azFilterResult: AzLetterFilterResult?,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    azPadGapSlopPx: Float,
    filterMode: DrawerFilterMode,
    foldersCount: Int,
    addedItemsCount: Int,
    totalHiddenItemsCount: Int,
    sortMode: DrawerSortMode,
    hasReorderablePinnedItems: Boolean,
    clearSearchFocus: () -> Unit,
    useBuiltInKeyboard: Boolean = false,
    effectiveKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    onActivateBuiltInKeyboard: () -> Unit = {},
    onSwitchKeyboardMode: (DrawerKeyboardMode) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onWidgetOptionsClick: (() -> Unit)? = null
) {
    // Top handle & header (swiping down here also closes the drawer)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(swipeDownActionAtTop, isAnyDragActive, swipeDownAtTopEnabled, closeHandleDragThresholdPx) {
                if (!swipeDownAtTopEnabled) return@pointerInput
                var pullDown = 0f
                var reversedUp = false
                detectVerticalDragGestures(
                    onDragStart = {
                        pullDown = 0f
                        reversedUp = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (isAnyDragActive) return@detectVerticalDragGestures
                        if (dragAmount < -2f) {
                            reversedUp = true
                            pullDown = 0f
                        } else if (!reversedUp && dragAmount > 0f) {
                            pullDown += dragAmount
                            if (pullDown >= closeHandleDragThresholdPx) {
                                pullDown = 0f
                                reversedUp = true
                                keyboardController?.hide()
                                swipeDownActionAtTop?.invoke()
                            }
                        }
                    }
                )
            }
    ) {
        if (!isEmbeddedWidget) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = if (isBottomSearch && !isDraggingDrawerAppInDrawer) 4.dp else 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.borderStrong)
                )
            }
        }

        if (isDraggingDrawerAppInDrawer) {
            val isHoveringHomeStrip = hoverTarget == HoverTarget.TopHomeDropZone
            val dropStripShape = RoundedCornerShape(LocalLauncherCornerRadiusDp.current.coerceIn(0, 25).dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(dropStripShape)
                    .background(if (isHoveringHomeStrip) palette.primary else palette.cardSurfaceElevated)
                    .border(
                        width = 1.5.dp,
                        color = if (isHoveringHomeStrip) palette.onPrimary else palette.primary.copy(alpha = 0.65f),
                        shape = dropStripShape
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_home),
                    contentDescription = null,
                    tint = if (isHoveringHomeStrip) palette.onPrimary else palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Drag here to place on Home Screen",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isHoveringHomeStrip) palette.onPrimary else palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        } else if (!isBottomSearch && !(state.settings.showDrawerBottomBar || isSearching || chrome.isOverlaySearchBarOpen || chrome.isBuiltInKeyboardVisible)) {
            // Top bar hidden and not searching
        } else if (!isBottomSearch && isBottomAzPadMode) {
            DrawerAzPadControlCluster(
                state = state,
                chrome = chrome,
                palette = palette,
                haptic = haptic,
                keyboardController = keyboardController,
                scope = scope,
                gridState = gridState,
                searchQuery = searchQuery,
                selectedAzLetter = selectedAzLetter,
                isSearching = isSearching,
                isEmbeddedWidget = isEmbeddedWidget,
                isAtTop = true,
                filterMode = filterMode,
                foldersCount = foldersCount,
                addedItemsCount = addedItemsCount,
                totalHiddenItemsCount = totalHiddenItemsCount,
                sortMode = sortMode,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                azFilterResult = azFilterResult,
                azPadGridRows = azPadGridRows,
                azPadGapSlopPx = azPadGapSlopPx,
                clearSearchFocus = clearSearchFocus,
                useBuiltInKeyboard = useBuiltInKeyboard,
                effectiveKeyboardMode = effectiveKeyboardMode,
                onActivateBuiltInKeyboard = onActivateBuiltInKeyboard,
                onSwitchKeyboardMode = onSwitchKeyboardMode,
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
                onWidgetOptionsClick = onWidgetOptionsClick
            )
            if (isSearching && topResultLabel != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
            )
        } else if (!isBottomSearch) {
            DrawerSearchAndOverflowRow(
                searchQuery = searchQuery,
                isSearchFocused = chrome.isSearchFocused,
                searchFocusRequester = chrome.searchFocusRequester,
                overflowMenuExpanded = chrome.overflowMenuExpanded,
                onSearchQueryChange = onSearchQueryChange,
                onSearchFocusChanged = { focused ->
                    chrome.isSearchFocused = focused
                    onSearchFocusChange?.invoke(focused)
                },
                onClearSearchFocus = if (isEmbeddedWidget || useBuiltInKeyboard) clearSearchFocus else null,
                useBuiltInKeyboard = useBuiltInKeyboard,
                activeKeyboardMode = effectiveKeyboardMode,
                isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
                canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
                onActivateBuiltInKeyboard = onActivateBuiltInKeyboard,
                onSwitchBuiltInKeyboardMode = onSwitchKeyboardMode,
                onSearchSubmit = onSearchSubmit,
                filterMode = filterMode,
                foldersCount = foldersCount,
                addedItemsCount = addedItemsCount,
                hiddenItemsCount = totalHiddenItemsCount,
                onSelectFilterMode = onSelectFilterMode,
                sortMode = sortMode,
                onSelectSortMode = onSelectSortMode,
                isAtTop = true,
                onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
                onCreateDrawerFolder = onCreateDrawerFolder,
                isEditLocked = state.settings.lockLayoutEditing,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                onReorderPinnedItems = onReorderPinnedItems,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout,
                onWidgetOptionsClick = onWidgetOptionsClick,
                controlBarOrder = state.settings.drawerBottomBarOrder,
                hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons
            )

            if (!isEmbeddedWidget || (isSearching && topResultLabel != null) || azFilterResult != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSearching && topResultLabel != null) palette.primary else palette.textHint,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (isEmbeddedWidget) 6.dp else 10.dp))
        } else if (isSearching && topResultLabel != null) {
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun DrawerEmptyState(
    palette: LauncherPalette,
    keyboardController: SoftwareKeyboardController?,
    swipeDownActionAtTop: (() -> Unit)?,
    swipeDownAtTopEnabled: Boolean,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    closeHandleDragThresholdPx: Float
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(
                swipeDownActionAtTop,
                swipeDownAtTopEnabled,
                swipeUpActionAtBottom,
                swipeUpAtBottomEnabled,
                closeHandleDragThresholdPx
            ) {
                if (!swipeDownAtTopEnabled && !swipeUpAtBottomEnabled) return@pointerInput
                var pullDown = 0f
                var pullUp = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        pullDown = 0f
                        pullUp = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (triggered) return@detectVerticalDragGestures
                        if (dragAmount > 0f && swipeDownAtTopEnabled) {
                            pullUp = 0f
                            pullDown += dragAmount
                            if (pullDown >= closeHandleDragThresholdPx) {
                                triggered = true
                                keyboardController?.hide()
                                swipeDownActionAtTop?.invoke()
                            }
                        } else if (dragAmount < 0f && swipeUpAtBottomEnabled) {
                            pullDown = 0f
                            pullUp += -dragAmount
                            if (pullUp >= closeHandleDragThresholdPx) {
                                triggered = true
                                keyboardController?.hide()
                                swipeUpActionAtBottom?.invoke()
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.no_apps_found),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textMuted
        )
    }
}

@Composable
private fun DrawerAzPadControlCluster(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    searchQuery: String,
    selectedAzLetter: String?,
    isSearching: Boolean,
    isEmbeddedWidget: Boolean,
    isAtTop: Boolean,
    filterMode: DrawerFilterMode,
    foldersCount: Int,
    addedItemsCount: Int,
    totalHiddenItemsCount: Int,
    sortMode: DrawerSortMode,
    hasReorderablePinnedItems: Boolean,
    azFilterResult: AzLetterFilterResult?,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    azPadGapSlopPx: Float,
    clearSearchFocus: () -> Unit,
    useBuiltInKeyboard: Boolean = false,
    effectiveKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    onActivateBuiltInKeyboard: () -> Unit = {},
    onSwitchKeyboardMode: (DrawerKeyboardMode) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onWidgetOptionsClick: (() -> Unit)? = null
) {
    if (chrome.isOverlaySearchBarOpen || isSearching) {
        DrawerSearchAndOverflowRow(
            searchQuery = searchQuery,
            isSearchFocused = chrome.isSearchFocused,
            searchFocusRequester = chrome.searchFocusRequester,
            overflowMenuExpanded = chrome.overflowMenuExpanded,
            onSearchQueryChange = onSearchQueryChange,
            onSearchFocusChanged = { focused ->
                val wasFocused = chrome.isSearchFocused
                chrome.isSearchFocused = focused
                onSearchFocusChange?.invoke(focused)
                if (!focused && wasFocused && !chrome.isPendingSystemKeyboardFocus && searchQuery.isEmpty()) {
                    chrome.isOverlaySearchBarOpen = false
                }
            },
            onClearSearchFocus = clearSearchFocus,
            alwaysShowClearWhenEmpty = true,
            useBuiltInKeyboard = useBuiltInKeyboard,
            activeKeyboardMode = effectiveKeyboardMode,
            isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
            canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
            onActivateBuiltInKeyboard = onActivateBuiltInKeyboard,
            onSwitchBuiltInKeyboardMode = onSwitchKeyboardMode,
            onSearchSubmit = onSearchSubmit,
            filterMode = filterMode,
            foldersCount = foldersCount,
            addedItemsCount = addedItemsCount,
            hiddenItemsCount = totalHiddenItemsCount,
            onSelectFilterMode = onSelectFilterMode,
            sortMode = sortMode,
            onSelectSortMode = onSelectSortMode,
            isAtTop = isAtTop,
            onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
            onCreateDrawerFolder = onCreateDrawerFolder,
            isEditLocked = state.settings.lockLayoutEditing,
            hasReorderablePinnedItems = hasReorderablePinnedItems,
            onReorderPinnedItems = onReorderPinnedItems,
            onAddDrawerShortcut = onAddDrawerShortcut,
            onAddDrawerContact = onAddDrawerContact,
            onCreateContact = onCreateContact,
            onOpenSettings = onOpenSettings,
            onBackupLayout = onBackupLayout,
            onRestoreLayout = onRestoreLayout,
            onWidgetOptionsClick = onWidgetOptionsClick,
            controlBarOrder = state.settings.drawerBottomBarOrder,
            hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons,
            modifier = Modifier.padding(
                bottom = if (isEmbeddedWidget) 2.dp else if (isAtTop) 4.dp else 10.dp
            )
        )
    } else {
        DrawerBottomSearchPadBar(
            activeAzLetter = azFilterResult?.letter ?: selectedAzLetter?.takeIf { !isSearching && it != "★" },
            isPadOpen = chrome.isAzPadOverlayVisible,
            overflowMenuExpanded = chrome.overflowMenuExpanded,
            filterMode = filterMode,
            foldersCount = foldersCount,
            addedItemsCount = addedItemsCount,
            hiddenItemsCount = totalHiddenItemsCount,
            onSelectFilterMode = onSelectFilterMode,
            sortMode = sortMode,
            onSelectSortMode = onSelectSortMode,
            padPosition = state.settings.drawerAzPadPosition,
            isAtTop = isAtTop,
            compact = isEmbeddedWidget,
            onTapSearch = {
                chrome.isAzPadOverlayVisible = false
                chrome.azPadHoveredLabel = null
                chrome.azPadAnchorRect = null
                chrome.hasEnteredAzPadInGesture = false
                chrome.isOverlaySearchBarOpen = true
                if (useBuiltInKeyboard) {
                    onActivateBuiltInKeyboard()
                } else {
                    chrome.isPendingSystemKeyboardFocus = true
                    chrome.isSearchFocused = false
                    chrome.isBuiltInKeyboardVisible = false
                    chrome.systemKeyboardRequestTick++
                }
            },
            onClearAzFilter = {
                onSelectAzLetter(null)
                scope.launch { gridState.scrollToItem(0) }
            },
            onPadOpen = { btnRect ->
                if (azPadGridRows.isNotEmpty()) {
                    keyboardController?.hide()
                    chrome.azPadAnchorRect = btnRect
                    chrome.hasEnteredAzPadInGesture = false
                    chrome.azPadHoveredLabel = null
                    chrome.isAzPadOverlayVisible = true
                }
            },
            onPadMove = { rootPos, btnRect ->
                if (btnRect != null) chrome.azPadAnchorRect = btnRect
                when (val hit = chrome.azPadBoundsHolder.hitTest(rootPos, azPadGridRows, azPadGapSlopPx)) {
                    AzPadHitResult.NotLaidOut -> Unit
                    is AzPadHitResult.Cell -> {
                        chrome.hasEnteredAzPadInGesture = true
                        if (hit.cell.hasMatches && chrome.azPadHoveredLabel != hit.cell.label) {
                            chrome.azPadHoveredLabel = hit.cell.label
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAzLetter(hit.cell.label)
                            scope.launch { gridState.scrollToItem(0) }
                        }
                    }
                    AzPadHitResult.InsideEmpty -> {
                        chrome.hasEnteredAzPadInGesture = true
                    }
                    AzPadHitResult.OutsidePad -> {
                        val padRect = chrome.azPadBoundsHolder.padRect
                        val swipedAwayFromButton = padRect != null && (
                            rootPos.x < padRect.left ||
                                rootPos.x > padRect.right ||
                                if (isAtTop) {
                                    rootPos.y > padRect.bottom || (btnRect != null && rootPos.y < btnRect.top)
                                } else {
                                    rootPos.y < padRect.top || (btnRect != null && rootPos.y > btnRect.bottom)
                                }
                            )
                        if (chrome.hasEnteredAzPadInGesture || swipedAwayFromButton) {
                            if (chrome.azPadHoveredLabel != AZ_PAD_ALL_SENTINEL) {
                                chrome.azPadHoveredLabel = AZ_PAD_ALL_SENTINEL
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (selectedAzLetter != null) {
                                    onSelectAzLetter(null)
                                    scope.launch { gridState.scrollToItem(0) }
                                }
                            }
                        }
                    }
                }
            },
            onPadClose = {
                chrome.isAzPadOverlayVisible = false
                chrome.azPadHoveredLabel = null
                chrome.azPadAnchorRect = null
                chrome.hasEnteredAzPadInGesture = false
            },
            onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
            onCreateDrawerFolder = onCreateDrawerFolder,
            isEditLocked = state.settings.lockLayoutEditing,
            hasReorderablePinnedItems = hasReorderablePinnedItems,
            onReorderPinnedItems = onReorderPinnedItems,
            onAddDrawerShortcut = onAddDrawerShortcut,
            onAddDrawerContact = onAddDrawerContact,
            onCreateContact = onCreateContact,
            onOpenSettings = onOpenSettings,
            onBackupLayout = onBackupLayout,
            onRestoreLayout = onRestoreLayout,
            onWidgetOptionsClick = onWidgetOptionsClick,
            controlBarOrder = state.settings.drawerBottomBarOrder,
            hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons
        )
    }
}

@Composable
private fun DrawerBottomControlsSection(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    searchQuery: String,
    selectedAzLetter: String?,
    isSearching: Boolean,
    isEmbeddedWidget: Boolean,
    isBottomSearch: Boolean,
    isBottomAzPadMode: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    isAnyDragActive: Boolean,
    filterMode: DrawerFilterMode,
    foldersCount: Int,
    addedItemsCount: Int,
    totalHiddenItemsCount: Int,
    sortMode: DrawerSortMode,
    hasReorderablePinnedItems: Boolean,
    azFilterResult: AzLetterFilterResult?,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    azPadGapSlopPx: Float,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    closeHandleDragThresholdPx: Float,
    clearSearchFocus: () -> Unit,
    useBuiltInKeyboard: Boolean = false,
    effectiveKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    onActivateBuiltInKeyboard: () -> Unit = {},
    onSwitchKeyboardMode: (DrawerKeyboardMode) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onWidgetOptionsClick: (() -> Unit)? = null
) {
    val showBottomBar = state.settings.showDrawerBottomBar ||
        isSearching ||
        chrome.isOverlaySearchBarOpen ||
        chrome.isBuiltInKeyboardVisible
    if (!isDraggingDrawerAppInDrawer && isBottomSearch && showBottomBar) {
        if (isBottomAzPadMode) {
            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
            )
            DrawerAzPadControlCluster(
                state = state,
                chrome = chrome,
                palette = palette,
                haptic = haptic,
                keyboardController = keyboardController,
                scope = scope,
                gridState = gridState,
                searchQuery = searchQuery,
                selectedAzLetter = selectedAzLetter,
                isSearching = isSearching,
                isEmbeddedWidget = isEmbeddedWidget,
                isAtTop = false,
                filterMode = filterMode,
                foldersCount = foldersCount,
                addedItemsCount = addedItemsCount,
                totalHiddenItemsCount = totalHiddenItemsCount,
                sortMode = sortMode,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                azFilterResult = azFilterResult,
                azPadGridRows = azPadGridRows,
                azPadGapSlopPx = azPadGapSlopPx,
                clearSearchFocus = clearSearchFocus,
                useBuiltInKeyboard = useBuiltInKeyboard,
                effectiveKeyboardMode = effectiveKeyboardMode,
                onActivateBuiltInKeyboard = onActivateBuiltInKeyboard,
                onSwitchKeyboardMode = onSwitchKeyboardMode,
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
                onWidgetOptionsClick = onWidgetOptionsClick
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(swipeUpActionAtBottom, swipeUpAtBottomEnabled, isAnyDragActive, closeHandleDragThresholdPx) {
                        if (!swipeUpAtBottomEnabled) return@pointerInput
                        var pullUp = 0f
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                pullUp = 0f
                                triggered = false
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (triggered || isAnyDragActive) return@detectVerticalDragGestures
                                if (dragAmount < 0f) {
                                    pullUp += -dragAmount
                                    if (pullUp >= closeHandleDragThresholdPx) {
                                        triggered = true
                                        keyboardController?.hide()
                                        swipeUpActionAtBottom?.invoke()
                                    }
                                } else {
                                    pullUp = 0f
                                }
                            }
                        )
                    }
            ) {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                DrawerSearchAndOverflowRow(
                    searchQuery = searchQuery,
                    isSearchFocused = chrome.isSearchFocused,
                    searchFocusRequester = chrome.searchFocusRequester,
                    overflowMenuExpanded = chrome.overflowMenuExpanded,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchFocusChanged = { focused ->
                        chrome.isSearchFocused = focused
                        onSearchFocusChange?.invoke(focused)
                    },
                    onClearSearchFocus = if (isEmbeddedWidget || useBuiltInKeyboard) clearSearchFocus else null,
                    useBuiltInKeyboard = useBuiltInKeyboard,
                    activeKeyboardMode = effectiveKeyboardMode,
                    isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
                    canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
                    onActivateBuiltInKeyboard = onActivateBuiltInKeyboard,
                    onSwitchBuiltInKeyboardMode = onSwitchKeyboardMode,
                    onSearchSubmit = onSearchSubmit,
                    filterMode = filterMode,
                    foldersCount = foldersCount,
                    addedItemsCount = addedItemsCount,
                    hiddenItemsCount = totalHiddenItemsCount,
                    onSelectFilterMode = onSelectFilterMode,
                    sortMode = sortMode,
                    onSelectSortMode = onSelectSortMode,
                    isAtTop = false,
                    onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
                    onCreateDrawerFolder = onCreateDrawerFolder,
                    isEditLocked = state.settings.lockLayoutEditing,
                    hasReorderablePinnedItems = hasReorderablePinnedItems,
                    onReorderPinnedItems = onReorderPinnedItems,
                    onAddDrawerShortcut = onAddDrawerShortcut,
                    onAddDrawerContact = onAddDrawerContact,
                    onCreateContact = onCreateContact,
                    onOpenSettings = onOpenSettings,
                    onBackupLayout = onBackupLayout,
                    onRestoreLayout = onRestoreLayout,
                    onWidgetOptionsClick = onWidgetOptionsClick,
                    controlBarOrder = state.settings.drawerBottomBarOrder,
                    hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons,
                    modifier = Modifier.padding(bottom = if (isEmbeddedWidget) 2.dp else 10.dp)
                )
            }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DrawerScrollToTopButton(
    gridState: LazyGridState,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = remember(iconShape) { iconComposeShape(iconShape) }
    val isScrolled by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 80
        }
    }
    val btnSize = if (compact) 34.dp else 40.dp
    AnimatedVisibility(
        visible = isScrolled,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.82f),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.82f),
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = btnShape,
            color = palette.cardSurfaceElevated,
            shadowElevation = 6.dp,
            modifier = Modifier.size(btnSize)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, palette.primary.copy(alpha = 0.65f), btnShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Scroll to top",
                    tint = palette.primary,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }
        }
    }
}

@Composable
internal fun DrawerSectionHeader(
    title: String,
    titleColor: Color,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val headerShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(headerShape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, headerShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}
