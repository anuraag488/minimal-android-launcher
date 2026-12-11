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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface DrawerUnifiedTile {
    val stableKey: String
    val sortLabel: String

    data class AppTile(val app: AppInfo) : DrawerUnifiedTile {
        override val stableKey: String get() = "app_${app.key}"
        override val sortLabel: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : DrawerUnifiedTile {
        override val stableKey: String get() = "shortcut_${shortcut.id}"
        override val sortLabel: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : DrawerUnifiedTile {
        override val stableKey: String get() = "contact_${contact.lookupKey}"
        override val sortLabel: String get() = contact.displayName
    }
}

private sealed interface ResolvedPinnedDrawerTile {
    val stableKey: String

    data class AppTile(val app: AppInfo) : ResolvedPinnedDrawerTile {
        override val stableKey: String get() = "pinned_app_${app.key}"
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : ResolvedPinnedDrawerTile {
        override val stableKey: String get() = "pinned_sc_${shortcut.id}"
    }
}

private sealed interface ResolvedMostUsedTile {
    val stableKey: String

    data class AppTile(val app: AppInfo) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_app_${app.key}"
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_sc_${shortcut.id}"
    }

    data class ContactTile(val contact: CachedContact) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_contact_${contact.lookupKey}"
    }
}

private sealed interface ResolvedRecentSearch {
    val rawItem: RecentSearchItem
    val itemId: String
    val label: String

    data class AppItem(
        override val rawItem: RecentSearchItem.App,
        val app: AppInfo
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = app.label
    }

    data class ShortcutItem(
        override val rawItem: RecentSearchItem.Shortcut,
        val shortcut: PinnedShortcut
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = shortcut.label
    }

    data class FolderItem(
        override val rawItem: RecentSearchItem.Folder,
        val folder: LauncherFolder
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = folder.name
    }

    data class ContactItem(
        override val rawItem: RecentSearchItem.Contact,
        val contact: CachedContact
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = contact.displayName
    }
}

private data class AzLetterFilterResult(
    val letter: String,
    val startsWith: List<DrawerUnifiedTile>,
    val contains: List<DrawerUnifiedTile>
)

private fun drawerUnifiedContentType(tile: DrawerUnifiedTile): String = when (tile) {
    is DrawerUnifiedTile.AppTile -> "app"
    is DrawerUnifiedTile.ShortcutTile -> "shortcut"
    is DrawerUnifiedTile.ContactTile -> "contact"
}

private class EmbeddedSwipeUpTracker {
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


private class AppDrawerChromeState {
    var overflowMenuExpanded by mutableStateOf(false)
    var isSearchFocused by mutableStateOf(false)
    var isOverlaySearchBarOpen by mutableStateOf(false)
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

private class AppDrawerCatalogData(
    val manuallyHiddenAppKeys: Set<String>,
    val manuallyHiddenShortcutIds: Set<String>,
    val manuallyHiddenContactKeys: Set<String>,
    val totalHiddenItemsCount: Int,
    val filteredHiddenFolders: List<LauncherFolder>,
    val filteredHiddenTiles: List<DrawerUnifiedTile>,
    val hasReorderablePinnedItems: Boolean,
    val showOtherAppsSection: Boolean,
    val pinnedDrawerTiles: List<ResolvedPinnedDrawerTile>,
    val notifiedDrawerApps: List<AppInfo>,
    val mostUsedTiles: List<ResolvedMostUsedTile>,
    val drawerFolders: List<LauncherFolder>,
    val unifiedTiles: List<DrawerUnifiedTile>,
    val isSearching: Boolean,
    val resolvedRecentSearches: List<ResolvedRecentSearch>,
    val restUnifiedTiles: List<DrawerUnifiedTile>,
    val visibleAppShortcuts: List<AvailableAppShortcutItem>,
    val visibleContacts: List<ContactInfo>
)

private class AppDrawerAzData(
    val activeOrderedSections: List<DrawerSectionOption>,
    val restStartIndex: Int,
    val azRailEntries: List<DrawerAzEntry>,
    val azFilterResult: AzLetterFilterResult?,
    val showAzRail: Boolean,
    val azPadGridRows: List<List<DrawerAzPadCell>>
)

private class DrawerGridRenderEnv(
    val palette: LauncherPalette,
    val haptic: HapticFeedback,
    val keyboardController: SoftwareKeyboardController?,
    val scope: CoroutineScope,
    val gridState: LazyGridState,
    val state: LauncherState,
    val appsByKey: Map<String, AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val drawerCols: Int,
    val drawerIconSize: Dp,
    val drawerTilePadding: Dp,
    val drawerLabelGap: Dp,
    val iconShape: IconShapeOption,
    val isEmbeddedWidget: Boolean,
    val isTransparentDrawerSurface: Boolean,
    val isSearching: Boolean,
    val showSections: Boolean,
    val widgetHorizScrollBlocker: NestedScrollConnection,
    val draggedAppKey: String?,
    val draggedShortcutId: String?,
    val draggedContactLookupKey: String?,
    val hoverTarget: HoverTarget?,
    val onToggleShowHiddenItems: () -> Unit,
    val onSelectAzLetter: (String?) -> Unit,
    val onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    val onUnregisterDrawerBounds: (key: String) -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (CachedContact) -> Unit,
    val onMessageContact: (CachedContact) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder) -> Unit,
    val onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    val onClearRecentSearches: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onDragDelta: (Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    val onCancelDrag: () -> Unit
)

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
    showHiddenItems: Boolean = false,
    onToggleShowHiddenItems: () -> Unit = {},
    autoFocusSearch: Boolean,
    refreshKey: Int = 0,
    scrollToTopTrigger: Int = 0,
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
    onEmbeddedSwipeDownAtTop: (() -> Unit)? = null,
    onEmbeddedSwipeUpAtBottom: (() -> Unit)? = null,
    onSearchFocusChange: ((Boolean) -> Unit)? = null,
    onExternalAzPadOverlayChange: ((ActiveAzPadOverlayState?) -> Unit)? = null,
    onRegisterScrollController: ((isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    onUnregisterScrollController: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val chrome = remember { AppDrawerChromeState() }
    val isBottomAzPadMode = state.settings.drawerAzRailPosition == DrawerAzRailPosition.PAD
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearSearchFocus: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        if (isBottomAzPadMode) {
            chrome.isOverlaySearchBarOpen = false
        }
    }

    LaunchedEffect(autoFocusSearch, isBottomAzPadMode) {
        if (autoFocusSearch) {
            if (isBottomAzPadMode) {
                chrome.isOverlaySearchBarOpen = true
            }
            delay(80)
            runCatching { chrome.searchFocusRequester.requestFocus() }
            keyboardController?.show()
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
        showHiddenItems = showHiddenItems,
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
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            gridState.fastScrollToTop(drawerCols)
        }
    }
    var prevAzLetter by remember { mutableStateOf(selectedAzLetter) }
    LaunchedEffect(selectedAzLetter) {
        if (prevAzLetter != null && selectedAzLetter == null) {
            gridState.scrollToItem(0)
        }
        prevAzLetter = selectedAzLetter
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
        keyboardController = keyboardController
    )

    val drawerHeightPercent = state.settings.drawerHeightPercent.coerceIn(
        DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
        DrawerLayoutConfig.MAX_HEIGHT_PERCENT
    )
    val isCompactDrawer = drawerHeightPercent < 100
    val isBottomSearch = state.settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM
    val azRailPosition = state.settings.drawerAzRailPosition
    val showSections = !catalog.isSearching && state.settings.showDrawerSections

    val azData = rememberAppDrawerAzData(
        state = state,
        allApps = allApps,
        catalog = catalog,
        selectedAzLetter = selectedAzLetter,
        showHiddenItems = showHiddenItems,
        isAnyDragActive = isAnyDragActive,
        azRailPosition = azRailPosition,
        isBottomAzPadMode = isBottomAzPadMode,
        showSections = showSections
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
                        activeAzLetter = azData.azFilterResult?.letter,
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
    val currentVisibleRailLabelState = remember(
        azData.azRailEntries,
        catalog.restUnifiedTiles,
        azData.restStartIndex,
        hasVisibleOtherAppsSection
    ) {
        derivedStateOf {
            if (azData.azRailEntries.isEmpty()) return@derivedStateOf null
            val firstVis = gridState.firstVisibleItemIndex
            val restEndExclusive = azData.restStartIndex + catalog.restUnifiedTiles.size
            if (hasVisibleOtherAppsSection && catalog.restUnifiedTiles.isNotEmpty() && firstVis in azData.restStartIndex until restEndExclusive) {
                val rel = (firstVis - azData.restStartIndex).coerceIn(0, catalog.restUnifiedTiles.lastIndex)
                val ch = catalog.restUnifiedTiles[rel].sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
            } else if (!hasVisibleOtherAppsSection || azData.restStartIndex > 0 || firstVis >= restEndExclusive) {
                "★"
            } else {
                azData.azRailEntries.first().label
            }
        }
    }

    val topResultLabel = when {
        catalog.unifiedTiles.isNotEmpty() -> catalog.unifiedTiles.first().sortLabel
        catalog.drawerFolders.isNotEmpty() -> catalog.drawerFolders.first().name
        catalog.visibleAppShortcuts.isNotEmpty() -> catalog.visibleAppShortcuts.first().label
        catalog.visibleContacts.isNotEmpty() -> catalog.visibleContacts.first().displayName
        else -> null
    }
    val hintText = when {
        showHiddenItems -> "Showing hidden items • Long-press any item to unhide"
        catalog.isSearching && topResultLabel != null -> "Tap Search on keyboard to open $topResultLabel"
        azData.azFilterResult != null -> if (isBottomAzPadMode) "Filter \"${azData.azFilterResult.letter}\" • Swipe outside pad or tap Show all" else "Letter \"${azData.azFilterResult.letter}\" • Tap ★ or Show all for full drawer"
        else -> if (swipeDownToCloseEnabled) "Swipe down to close • Drag apps together for folders • Drag folders to Home to link" else "Drag apps together for folders • Drag folders to Home to link"
    }

    val onSearchSubmit: () -> Unit = {
        submitTopDrawerSearchResult(
            catalog = catalog,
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
        val fullViewportHeight = maxHeight
        val targetSheetHeight = fullViewportHeight * (drawerHeightPercent / 100f)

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
            val sheetShape = if (!isEmbeddedWidget && isCompactDrawer) {
                RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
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
                                .height(targetSheetHeight)
                                .frostedGlassSurface(
                                    palette = palette,
                                    shape = sheetShape,
                                    surfaceColor = palette.drawerBackground,
                                    borderWidth = 1.dp,
                                    elevatedSheen = true
                                )
                            else -> Modifier
                                .fillMaxSize()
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
                        if (isEmbeddedWidget) Modifier
                        else Modifier.clickable(
                            enabled = !isDraggingOverHome,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                    )
            ) {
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
                    showHiddenItems = showHiddenItems,
                    totalHiddenItemsCount = catalog.totalHiddenItemsCount,
                    hasReorderablePinnedItems = catalog.hasReorderablePinnedItems,
                    clearSearchFocus = clearSearchFocus,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectAzLetter = onSelectAzLetter,
                    onSearchFocusChange = onSearchFocusChange,
                    onSearchSubmit = onSearchSubmit,
                    onToggleShowHiddenItems = onToggleShowHiddenItems,
                    onCreateDrawerFolder = onCreateDrawerFolder,
                    onReorderPinnedItems = onReorderPinnedItems,
                    onAddDrawerShortcut = onAddDrawerShortcut,
                    onAddDrawerContact = onAddDrawerContact,
                    onCreateContact = onCreateContact,
                    onOpenSettings = onOpenSettings,
                    onBackupLayout = onBackupLayout,
                    onRestoreLayout = onRestoreLayout
                )

                val showContactsPermissionBanner = catalog.isSearching && !hasContactsPermission
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (
                        !showHiddenItems &&
                        azData.azFilterResult == null &&
                        azData.activeOrderedSections.isEmpty() &&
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
                            showHiddenItems = showHiddenItems,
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
                            onToggleShowHiddenItems = onToggleShowHiddenItems,
                            onSelectAzLetter = onSelectAzLetter,
                            onRegisterDrawerBounds = onRegisterDrawerBounds,
                            onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                            onLaunchApp = onLaunchApp,
                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                            onLaunchAvailableShortcut = onLaunchAvailableShortcut,
                            onPinAvailableShortcut = onPinAvailableShortcut,
                            onOpenContact = onOpenContact,
                            onDialContact = onDialContact,
                            onMessageContact = onMessageContact,
                            onLongPressContact = onLongPressContact,
                            onFolderClick = onFolderClick,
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
                    showHiddenItems = showHiddenItems,
                    totalHiddenItemsCount = catalog.totalHiddenItemsCount,
                    hasReorderablePinnedItems = catalog.hasReorderablePinnedItems,
                    azFilterResult = azData.azFilterResult,
                    azPadGridRows = azData.azPadGridRows,
                    azPadGapSlopPx = azPadGapSlopPx,
                    swipeUpActionAtBottom = swipeUpActionAtBottom,
                    swipeUpAtBottomEnabled = swipeUpAtBottomEnabled,
                    closeHandleDragThresholdPx = closeHandleDragThresholdPx,
                    clearSearchFocus = clearSearchFocus,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectAzLetter = onSelectAzLetter,
                    onSearchFocusChange = onSearchFocusChange,
                    onSearchSubmit = onSearchSubmit,
                    onToggleShowHiddenItems = onToggleShowHiddenItems,
                    onCreateDrawerFolder = onCreateDrawerFolder,
                    onReorderPinnedItems = onReorderPinnedItems,
                    onAddDrawerShortcut = onAddDrawerShortcut,
                    onAddDrawerContact = onAddDrawerContact,
                    onCreateContact = onCreateContact,
                    onOpenSettings = onOpenSettings,
                    onBackupLayout = onBackupLayout,
                    onRestoreLayout = onRestoreLayout
                )
            }

            if (onExternalAzPadOverlayChange == null && isBottomAzPadMode && chrome.isAzPadOverlayVisible && azData.azPadGridRows.isNotEmpty()) {
                DrawerAzPadOverlay(
                    rows = azData.azPadGridRows,
                    hoveredLabel = chrome.azPadHoveredLabel,
                    activeAzLetter = azData.azFilterResult?.letter,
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
private fun rememberAppDrawerCatalogData(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appShortcutSearchResults: List<AvailableAppShortcutItem>,
    contactSearchResults: List<ContactInfo>,
    hasContactsPermission: Boolean,
    notifications: List<ActiveNotificationItem>,
    searchQuery: String,
    showHiddenItems: Boolean,
    refreshKey: Int,
    drawerCols: Int
): AppDrawerCatalogData {
    val manuallyHiddenAppKeys = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.appKeyFrom(it) }
    }
    val manuallyHiddenFolderIds = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.folderIdFrom(it) }
    }
    val manuallyHiddenShortcutIds = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.shortcutIdFrom(it) }
    }
    val manuallyHiddenContactKeys = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.contactLookupKeyFrom(it) }
    }

    val allHiddenDrawerFolders = remember(state.drawerFolderIds, state.folders, manuallyHiddenFolderIds) {
        if (manuallyHiddenFolderIds.isEmpty()) emptyList()
        else state.drawerFolderIds
            .filter { it in manuallyHiddenFolderIds }
            .mapNotNull { state.folders[it] }
            .sortedBy { it.name.lowercase() }
    }
    val allHiddenDrawerTiles = remember(
        allApps,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys
    ) {
        if (manuallyHiddenAppKeys.isEmpty() && manuallyHiddenShortcutIds.isEmpty() && manuallyHiddenContactKeys.isEmpty()) {
            emptyList()
        } else {
            val hApps = allApps
                .filter { it.key in manuallyHiddenAppKeys }
                .map { DrawerUnifiedTile.AppTile(it) }
            val hShortcuts = state.drawerShortcutIds
                .filter { it in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val hContacts = state.drawerContactLookupKeys
                .filter { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            (hShortcuts + hContacts + hApps).sortedBy { it.sortLabel.lowercase() }
        }
    }
    val totalHiddenItemsCount = allHiddenDrawerFolders.size + allHiddenDrawerTiles.size

    val filteredHiddenFolders = remember(allHiddenDrawerFolders, searchQuery, showHiddenItems) {
        if (!showHiddenItems) emptyList()
        else {
            val q = searchQuery.trim()
            if (q.isEmpty()) allHiddenDrawerFolders
            else allHiddenDrawerFolders.filter { it.name.contains(q, ignoreCase = true) }
        }
    }
    val filteredHiddenTiles = remember(allHiddenDrawerTiles, searchQuery, showHiddenItems) {
        if (!showHiddenItems) emptyList()
        else {
            val q = searchQuery.trim()
            if (q.isEmpty()) allHiddenDrawerTiles
            else allHiddenDrawerTiles.filter { tile ->
                when (tile) {
                    is DrawerUnifiedTile.AppTile ->
                        AppSearchMatcher.labelOrPackageMatchRank(tile.app.label, tile.app.packageName, q) >= 0
                    is DrawerUnifiedTile.ShortcutTile ->
                        AppSearchMatcher.labelOrPackageMatchRank(tile.shortcut.label, tile.shortcut.packageName, q) >= 0
                    is DrawerUnifiedTile.ContactTile ->
                        AppSearchMatcher.labelOrPackageMatchRank(tile.contact.displayName, "", q) >= 0 ||
                            tile.contact.primaryPhone?.contains(q, ignoreCase = true) == true
                }
            }
        }
    }

    val orderedPinnedTokens = remember(
        state.pinnedDrawerAppKeys,
        state.pinnedDrawerShortcutIds,
        state.pinnedDrawerItemOrder
    ) {
        state.orderedPinnedDrawerItemTokens()
    }
    val hasReorderablePinnedItems = orderedPinnedTokens.size >= 2

    val showPinnedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.PINNED)
    val showFoldersSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.FOLDERS)
    val showNotificationsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.NOTIFICATIONS)
    val showMostUsedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.MOST_USED)
    val showRecentSearchesSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.RECENT_SEARCHES)
    val showOtherAppsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.OTHER_APPS)

    val pinnedDrawerTiles = remember(
        orderedPinnedTokens,
        showPinnedSection,
        appsByKey,
        state.pinnedShortcuts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        searchQuery
    ) {
        if (!showPinnedSection || searchQuery.isNotBlank() || orderedPinnedTokens.isEmpty()) {
            emptyList()
        } else {
            buildList<ResolvedPinnedDrawerTile> {
                orderedPinnedTokens.forEach { token ->
                    val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                    val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    when {
                        appKey != null && appKey !in manuallyHiddenAppKeys ->
                            appsByKey[appKey]?.let { add(ResolvedPinnedDrawerTile.AppTile(it)) }
                        scId != null && scId !in manuallyHiddenShortcutIds ->
                            state.pinnedShortcuts[scId]?.let { add(ResolvedPinnedDrawerTile.ShortcutTile(it)) }
                    }
                }
            }
        }
    }
    val pinnedDrawerAppKeySet = remember(pinnedDrawerTiles) {
        pinnedDrawerTiles
            .filterIsInstance<ResolvedPinnedDrawerTile.AppTile>()
            .mapTo(HashSet()) { it.app.key }
    }
    val pinnedDrawerShortcutIdSet = remember(pinnedDrawerTiles) {
        pinnedDrawerTiles
            .filterIsInstance<ResolvedPinnedDrawerTile.ShortcutTile>()
            .mapTo(HashSet()) { it.shortcut.id }
    }

    val hiddenHomeAppsInDrawer = remember(
        state.pages,
        state.folders,
        state.settings.hideHomeAppsInDrawer
    ) {
        if (state.settings.hideHomeAppsInDrawer) state.homeScreenAppKeys() else emptySet()
    }
    val hiddenFolderItemsInDrawer = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.hideFolderAppsMode
    ) {
        state.folderItemsHiddenInDrawer()
    }
    val hiddenAppsInDrawer = remember(hiddenHomeAppsInDrawer, hiddenFolderItemsInDrawer, manuallyHiddenAppKeys) {
        buildSet {
            addAll(hiddenHomeAppsInDrawer)
            addAll(hiddenFolderItemsInDrawer.appKeys)
            addAll(manuallyHiddenAppKeys)
        }
    }
    val hiddenShortcutsInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenShortcutIds) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.shortcutIds)
            addAll(manuallyHiddenShortcutIds)
        }
    }
    val hiddenContactsInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenContactKeys) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.contactLookupKeys)
            addAll(manuallyHiddenContactKeys)
        }
    }
    val hiddenFoldersInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenFolderIds) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.nestedFolderIds)
            addAll(manuallyHiddenFolderIds)
        }
    }
    val hiddenAppsInHighlights = remember(
        hiddenHomeAppsInDrawer,
        hiddenFolderItemsInDrawer,
        manuallyHiddenAppKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenAppKeys)
            addAll(hiddenHomeAppsInDrawer)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.appKeys)
            }
        }
    }
    val hiddenShortcutsInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenShortcutIds,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenShortcutIds)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.shortcutIds)
            }
        }
    }
    val hiddenContactsInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenContactKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenContactKeys)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.contactLookupKeys)
            }
        }
    }
    val hiddenFoldersInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenFolderIds,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenFolderIds)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.nestedFolderIds)
            }
        }
    }

    val nowMillis = remember(state.appUsageStats, refreshKey, searchQuery) {
        System.currentTimeMillis()
    }

    val allNotifiedAppKeys = remember(notifications, allApps) {
        if (notifications.isEmpty()) {
            emptyList()
        } else {
            val latestByPkg = HashMap<String, Long>()
            notifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
                .map { it.key }
        }
    }

    // Apps with active notifications (shown right after Folders and before Most Used when badges are enabled).
    // Includes apps placed inside folders or on Home so active notifications are always immediately reachable.
    val notifiedDrawerApps = remember(
        state.settings.showNotificationBadges,
        showNotificationsSection,
        allNotifiedAppKeys,
        appsByKey,
        manuallyHiddenAppKeys,
        pinnedDrawerAppKeySet,
        searchQuery
    ) {
        if (!showNotificationsSection || !state.settings.showNotificationBadges || searchQuery.isNotBlank() || allNotifiedAppKeys.isEmpty()) {
            emptyList()
        } else {
            allNotifiedAppKeys
                .filter { it !in manuallyHiddenAppKeys && it !in pinnedDrawerAppKeySet }
                .mapNotNull { appsByKey[it] }
        }
    }
    val notifiedDrawerAppKeys = remember(notifiedDrawerApps) {
        notifiedDrawerApps.mapTo(HashSet()) { it.key }
    }

    // Most Used section: up to 2 rows, caching Apps, Shortcuts, and Contacts together
    val mostUsedTiles = remember(
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        showMostUsedSection,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        hiddenAppsInHighlights,
        hiddenShortcutsInHighlights,
        hiddenContactsInHighlights,
        pinnedDrawerAppKeySet,
        pinnedDrawerShortcutIdSet,
        notifiedDrawerAppKeys,
        appsByKey,
        drawerCols,
        searchQuery,
        nowMillis
    ) {
        if (!showMostUsedSection || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            val maxItems = drawerCols * MostUsedConfig.DRAWER_MAX_ROWS
            val eligibleAppKeys = appsByKey.keys - hiddenAppsInHighlights - pinnedDrawerAppKeySet - notifiedDrawerAppKeys
            state.topMostUsedEntries(
                limit = maxItems + hiddenShortcutsInHighlights.size + pinnedDrawerShortcutIdSet.size + hiddenContactsInHighlights.size,
                availableAppKeys = eligibleAppKeys,
                nowMillis = nowMillis
            ).mapNotNull { entry ->
                when (entry) {
                    is MostUsedEntry.App -> appsByKey[entry.appKey]?.let { ResolvedMostUsedTile.AppTile(it) }
                    is MostUsedEntry.Shortcut -> {
                        if (entry.shortcutId in hiddenShortcutsInHighlights || entry.shortcutId in pinnedDrawerShortcutIdSet) null
                        else state.pinnedShortcuts[entry.shortcutId]?.let { ResolvedMostUsedTile.ShortcutTile(it) }
                    }
                    is MostUsedEntry.Contact -> {
                        if (entry.contact.lookupKey in hiddenContactsInHighlights) null
                        else ResolvedMostUsedTile.ContactTile(entry.contact)
                    }
                }
            }.take(maxItems)
        }
    }

    // Folders always come first in the drawer grid (Smart folders first, then user folders sorted A–Z)
    val drawerFolders = remember(
        state.drawerFolderIds,
        state.folders,
        showFoldersSection,
        state.settings.showMostUsedFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedFolderLimit,
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        allNotifiedAppKeys,
        manuallyHiddenFolderIds,
        hiddenFoldersInDrawer,
        appsByKey,
        searchQuery,
        nowMillis
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty() && !showFoldersSection) return@remember emptyList()
        buildList {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    if (q.isEmpty() || smart.name.contains(q, ignoreCase = true)) {
                        add(smart)
                    }
                }
            }
            if (state.settings.showNotificationsFolderInDrawer) {
                state.resolveFolder(
                    folderId = SmartFolders.NOTIFICATIONS_ID,
                    availableAppKeys = appsByKey.keys,
                    nowMillis = nowMillis,
                    notifiedAppKeys = allNotifiedAppKeys
                )?.let { notifSmart ->
                    if (q.isEmpty() || notifSmart.name.contains(q, ignoreCase = true)) {
                        add(notifSmart)
                    }
                }
            }
            if (q.isEmpty()) {
                state.drawerFolderIds
                    .filterNot { it in hiddenFoldersInDrawer }
                    .mapNotNull { state.folders[it] }
                    .sortedBy { it.name.lowercase() }
                    .forEach { add(it) }
            } else {
                // Keep all non-manually-hidden folders (including nested subfolders) searchable
                state.folders.values
                    .filterNot { it.id in manuallyHiddenFolderIds }
                    .filter { it.name.contains(q, ignoreCase = true) }
                    .sortedBy { it.name.lowercase() }
                    .forEach { add(it) }
            }
        }
    }

    // Unified Shortcuts + Pinned Contacts + Apps flowing right after Folders (no section headers)
    val unifiedTiles = remember(
        allApps,
        appsByKey,
        hiddenAppsInDrawer,
        hiddenShortcutsInDrawer,
        hiddenContactsInDrawer,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        searchQuery
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            val shortcuts = state.drawerShortcutIds
                .filterNot { it in hiddenShortcutsInDrawer }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val contacts = state.drawerContactLookupKeys
                .filterNot { it in hiddenContactsInDrawer }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            val apps = allApps
                .filterNot { it.key in hiddenAppsInDrawer }
                .map { DrawerUnifiedTile.AppTile(it) }
            (shortcuts + contacts + apps).sortedBy { it.sortLabel.lowercase() }
        } else {
            val appNameByPkg = allApps.associate { it.packageName to it.label }
            val ranked = mutableListOf<Pair<Int, DrawerUnifiedTile>>()

            state.pinnedShortcuts.values
                .filterNot { it.id in manuallyHiddenShortcutIds }
                .distinctBy { sc ->
                    if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
                }
                .forEach { sc ->
                    val directRank = AppSearchMatcher.labelOrPackageMatchRank(sc.label, sc.packageName, q)
                    val parentLabel = appNameByPkg[sc.packageName]
                    val parentRank = if (!parentLabel.isNullOrBlank()) {
                        when {
                            parentLabel.startsWith(q, ignoreCase = true) ||
                                AppSearchMatcher.hasWordStartingWith(parentLabel, q) -> 3
                            parentLabel.contains(q, ignoreCase = true) -> 4
                            else -> -1
                        }
                    } else {
                        -1
                    }
                    val bestRank = listOf(directRank, parentRank).filter { it >= 0 }.minOrNull()
                    if (bestRank != null) {
                        ranked.add(bestRank to DrawerUnifiedTile.ShortcutTile(sc))
                    }
                }

            val searchableContactKeys = LinkedHashSet<String>().apply {
                addAll(state.drawerContactLookupKeys)
                state.folders.values.forEach { addAll(it.contactLookupKeys) }
            }
            searchableContactKeys
                .filterNot { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .forEach { c ->
                    val nameRank = AppSearchMatcher.labelOrPackageMatchRank(c.displayName, "", q)
                    val phoneRank = if (c.primaryPhone?.contains(q, ignoreCase = true) == true) 3 else -1
                    val bestRank = listOf(nameRank, phoneRank).filter { it >= 0 }.minOrNull()
                    if (bestRank != null) {
                        ranked.add(bestRank to DrawerUnifiedTile.ContactTile(c))
                    }
                }

            allApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .forEach { app ->
                val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                if (rank >= 0) {
                    ranked.add(rank to DrawerUnifiedTile.AppTile(app))
                }
            }

            ranked
                .sortedWith(
                    compareBy<Pair<Int, DrawerUnifiedTile>> { it.first }
                        .thenBy { it.second.sortLabel.lowercase() }
                )
                .map { it.second }
        }
    }

    val isSearching = searchQuery.isNotBlank()

    // Recently Searched merged right after Folders & Most Used (excluding duplicates already shown above)
    val resolvedRecentSearches = remember(
        state.recentSearchItems,
        showRecentSearchesSection,
        state.settings.recentSearchIncludeApps,
        state.settings.recentSearchIncludeShortcuts,
        state.settings.recentSearchIncludeContacts,
        state.settings.recentSearchIncludeFolders,
        state.settings.recentSearchLimit,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        drawerFolders,
        pinnedDrawerAppKeySet,
        pinnedDrawerShortcutIdSet,
        mostUsedTiles,
        notifiedDrawerAppKeys,
        hiddenAppsInHighlights,
        hiddenShortcutsInHighlights,
        hiddenContactsInHighlights,
        hiddenFoldersInHighlights,
        appsByKey,
        isSearching,
        nowMillis
    ) {
        if (!showRecentSearchesSection || isSearching) {
            emptyList()
        } else {
            val shownFolderIds = drawerFolders.mapTo(HashSet()) { it.id }
            val muApps = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().mapTo(HashSet()) { it.app.key }
            val muShortcuts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().mapTo(HashSet()) { it.shortcut.id }
            val muContacts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().mapTo(HashSet()) { it.contact.lookupKey }
            val limit = state.settings.recentSearchLimit.coerceIn(
                RecentSearchConfig.MIN_LIMIT,
                RecentSearchConfig.MAX_LIMIT
            )
            state.recentSearchItems.mapNotNull { item ->
                when (item) {
                    is RecentSearchItem.App -> {
                        if (!state.settings.recentSearchIncludeApps || item.appKey in pinnedDrawerAppKeySet || item.appKey in muApps || item.appKey in notifiedDrawerAppKeys || item.appKey in hiddenAppsInHighlights) null
                        else appsByKey[item.appKey]?.let { ResolvedRecentSearch.AppItem(item, it) }
                    }
                    is RecentSearchItem.Shortcut -> {
                        if (!state.settings.recentSearchIncludeShortcuts || item.shortcutId in pinnedDrawerShortcutIdSet || item.shortcutId in muShortcuts || item.shortcutId in hiddenShortcutsInHighlights) null
                        else state.pinnedShortcuts[item.shortcutId]?.let { ResolvedRecentSearch.ShortcutItem(item, it) }
                    }
                    is RecentSearchItem.Folder -> {
                        if (!state.settings.recentSearchIncludeFolders || item.folderId in shownFolderIds || item.folderId in hiddenFoldersInHighlights) null
                        else state.resolveFolder(
                            folderId = item.folderId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = allNotifiedAppKeys
                        )?.let {
                            ResolvedRecentSearch.FolderItem(item, it)
                        }
                    }
                    is RecentSearchItem.Contact -> {
                        if (!state.settings.recentSearchIncludeContacts || item.lookupKey in muContacts || item.lookupKey in hiddenContactsInHighlights) null
                        else state.cachedContacts[item.lookupKey]?.let { ResolvedRecentSearch.ContactItem(item, it) }
                    }
                }
            }.take(limit)
        }
    }

    // Exclude items already shown in Most Used or Recently Searched so
    // Folders -> Most Used -> Recently Searched -> Rest of Apps has zero duplicates
    val restUnifiedTiles = remember(unifiedTiles, pinnedDrawerAppKeySet, pinnedDrawerShortcutIdSet, notifiedDrawerAppKeys, mostUsedTiles, resolvedRecentSearches, isSearching) {
        if (isSearching || (pinnedDrawerAppKeySet.isEmpty() && pinnedDrawerShortcutIdSet.isEmpty() && notifiedDrawerAppKeys.isEmpty() && mostUsedTiles.isEmpty() && resolvedRecentSearches.isEmpty())) {
            unifiedTiles
        } else {
            val shownApps = HashSet<String>().apply {
                addAll(pinnedDrawerAppKeySet)
                addAll(notifiedDrawerAppKeys)
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().forEach { add(it.app.key) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.AppItem>().forEach { add(it.app.key) }
            }
            val shownShortcuts = HashSet<String>().apply {
                addAll(pinnedDrawerShortcutIdSet)
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().forEach { add(it.shortcut.id) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.ShortcutItem>().forEach { add(it.shortcut.id) }
            }
            val shownContacts = HashSet<String>().apply {
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().forEach { add(it.contact.lookupKey) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.ContactItem>().forEach { add(it.contact.lookupKey) }
            }
            unifiedTiles.filterNot { tile ->
                when (tile) {
                    is DrawerUnifiedTile.AppTile -> tile.app.key in shownApps
                    is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.id in shownShortcuts
                    is DrawerUnifiedTile.ContactTile -> tile.contact.lookupKey in shownContacts
                }
            }
        }
    }
    val visibleAppShortcuts = remember(isSearching, appShortcutSearchResults, unifiedTiles) {
        if (!isSearching || appShortcutSearchResults.isEmpty()) {
            emptyList()
        } else {
            val shownLauncherKeys = unifiedTiles
                .filterIsInstance<DrawerUnifiedTile.ShortcutTile>()
                .mapNotNull { tile ->
                    val sid = tile.shortcut.shortcutId
                    if (!sid.isNullOrBlank()) "${tile.shortcut.packageName}/$sid" else null
                }
                .toSet()
            appShortcutSearchResults.filterNot { item ->
                "${item.packageName}/${item.shortcutInfo.id}" in shownLauncherKeys
            }
        }
    }
    val visibleContacts = if (isSearching && hasContactsPermission) contactSearchResults else emptyList()

    return AppDrawerCatalogData(
        manuallyHiddenAppKeys = manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds = manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys = manuallyHiddenContactKeys,
        totalHiddenItemsCount = totalHiddenItemsCount,
        filteredHiddenFolders = filteredHiddenFolders,
        filteredHiddenTiles = filteredHiddenTiles,
        hasReorderablePinnedItems = hasReorderablePinnedItems,
        showOtherAppsSection = showOtherAppsSection,
        pinnedDrawerTiles = pinnedDrawerTiles,
        notifiedDrawerApps = notifiedDrawerApps,
        mostUsedTiles = mostUsedTiles,
        drawerFolders = drawerFolders,
        unifiedTiles = unifiedTiles,
        isSearching = isSearching,
        resolvedRecentSearches = resolvedRecentSearches,
        restUnifiedTiles = restUnifiedTiles,
        visibleAppShortcuts = visibleAppShortcuts,
        visibleContacts = visibleContacts
    )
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
    keyboardController: SoftwareKeyboardController?
): NestedScrollConnection {
    val swipeDownToCloseConnection = remember(
        swipeDownActionAtTop,
        swipeDownAtTopEnabled,
        swipeUpActionAtBottom,
        swipeUpAtBottomEnabled,
        isAnyDragActive,
        isEmbeddedWidget,
        isBottomAzPadMode,
        isOverlaySearchBarOpen,
        searchQuery,
        isSearchFocused,
        gridState,
        closeGridDragThresholdPx,
        closeGridFlingThresholdPx
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 4f) {
                    if (isEmbeddedWidget && isSearchFocused) {
                        clearSearchFocus()
                    } else if (isBottomAzPadMode && isOverlaySearchBarOpen && searchQuery.isEmpty()) {
                        clearSearchFocus()
                    }
                }
                if (isAnyDragActive) {
                    swipeCloseTracker.invalidate()
                    swipeUpTracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (swipeDownAtTopEnabled && available.y < -2f) {
                        swipeCloseTracker.gestureMovedUp = true
                        swipeCloseTracker.accumulatedDownPx = 0f
                    }
                    if (swipeUpAtBottomEnabled && available.y > 2f) {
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
                if (isAnyDragActive) {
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
                        if (swipeDownAtTopEnabled) {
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
                                    keyboardController?.hide()
                                    swipeDownActionAtTop?.invoke()
                                }
                            }
                        }
                        if (swipeUpAtBottomEnabled) {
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
                                    keyboardController?.hide()
                                    swipeUpActionAtBottom?.invoke()
                                }
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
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
                val shouldTriggerDown = swipeDownAtTopEnabled &&
                    !isAnyDragActive &&
                    swipeCloseTracker.canTrigger() &&
                    consumed.y == 0f &&
                    gridState.firstVisibleItemIndex == 0 &&
                    gridState.firstVisibleItemScrollOffset == 0 &&
                    available.y > closeGridFlingThresholdPx
                val shouldTriggerUp = !shouldTriggerDown &&
                    swipeUpAtBottomEnabled &&
                    !isAnyDragActive &&
                    swipeUpTracker.canTrigger() &&
                    consumed.y == 0f &&
                    !gridState.canScrollForward &&
                    available.y < -closeGridFlingThresholdPx
                swipeCloseTracker.invalidate()
                swipeUpTracker.invalidate()
                if (shouldTriggerDown) {
                    keyboardController?.hide()
                    swipeDownActionAtTop?.invoke()
                } else if (shouldTriggerUp) {
                    keyboardController?.hide()
                    swipeUpActionAtBottom?.invoke()
                }
                return Velocity.Zero
            }
        }
    }
    return swipeDownToCloseConnection
}

@Composable
private fun rememberAppDrawerAzData(
    state: LauncherState,
    allApps: List<AppInfo>,
    catalog: AppDrawerCatalogData,
    selectedAzLetter: String?,
    showHiddenItems: Boolean,
    isAnyDragActive: Boolean,
    azRailPosition: DrawerAzRailPosition,
    isBottomAzPadMode: Boolean,
    showSections: Boolean
): AppDrawerAzData {
    val isSearching = catalog.isSearching
    val showOtherAppsSection = catalog.showOtherAppsSection
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val drawerFolders = catalog.drawerFolders
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    val restUnifiedTiles = catalog.restUnifiedTiles
    val manuallyHiddenAppKeys = catalog.manuallyHiddenAppKeys
    val manuallyHiddenShortcutIds = catalog.manuallyHiddenShortcutIds
    val manuallyHiddenContactKeys = catalog.manuallyHiddenContactKeys

    val effectiveSectionOrder = remember(state.settings.drawerSectionOrder, isSearching) {
        if (isSearching) DrawerSectionOption.DEFAULT_ORDER
        else DrawerSectionOption.sanitizeOrder(state.settings.drawerSectionOrder)
    }
    val activeOrderedSections = remember(
        effectiveSectionOrder,
        isSearching,
        showOtherAppsSection,
        pinnedDrawerTiles.size,
        drawerFolders.size,
        notifiedDrawerApps.size,
        mostUsedTiles.size,
        resolvedRecentSearches.size,
        restUnifiedTiles.size
    ) {
        effectiveSectionOrder.filter { sec ->
            when (sec) {
                DrawerSectionOption.PINNED -> pinnedDrawerTiles.isNotEmpty()
                DrawerSectionOption.FOLDERS -> drawerFolders.isNotEmpty()
                DrawerSectionOption.NOTIFICATIONS -> notifiedDrawerApps.isNotEmpty()
                DrawerSectionOption.MOST_USED -> mostUsedTiles.isNotEmpty()
                DrawerSectionOption.RECENT_SEARCHES -> resolvedRecentSearches.isNotEmpty()
                DrawerSectionOption.OTHER_APPS -> (isSearching || showOtherAppsSection) && restUnifiedTiles.isNotEmpty()
            }
        }
    }

    // Compute exact flat LazyVerticalGrid index where restUnifiedTiles starts
    val restStartIndex = remember(
        activeOrderedSections,
        pinnedDrawerTiles.size,
        resolvedRecentSearches.size,
        state.settings.recentSearchStyle,
        drawerFolders.size,
        notifiedDrawerApps.size,
        mostUsedTiles.size,
        restUnifiedTiles.size,
        showSections
    ) {
        var idx = 0
        for ((sectionPos, section) in activeOrderedSections.withIndex()) {
            if (section == DrawerSectionOption.OTHER_APPS) {
                if (showSections) idx += 1 // header_all_apps
                break
            }
            if (showSections) idx += 1
            idx += when (section) {
                DrawerSectionOption.PINNED -> pinnedDrawerTiles.size
                DrawerSectionOption.FOLDERS -> drawerFolders.size
                DrawerSectionOption.NOTIFICATIONS -> notifiedDrawerApps.size
                DrawerSectionOption.MOST_USED -> mostUsedTiles.size
                DrawerSectionOption.RECENT_SEARCHES -> if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                    resolvedRecentSearches.size
                } else {
                    1
                }
                DrawerSectionOption.OTHER_APPS -> 0
            }
            if (showSections && sectionPos < activeOrderedSections.lastIndex) {
                idx += 1 // divider
            }
        }
        idx
    }

    // Complete A–Z catalog: includes ALL installed apps (even those inside folders/Home) plus
    // shortcuts & contacts from the Drawer and from inside folders (including nested folders).
    val azCatalogTiles = remember(
        allApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        isSearching,
        showHiddenItems,
        azRailPosition
    ) {
        if (azRailPosition == DrawerAzRailPosition.OFF || isSearching || showHiddenItems) {
            emptyList()
        } else {
            val shortcutIds = LinkedHashSet<String>().apply {
                addAll(state.drawerShortcutIds)
                state.folders.values.forEach { addAll(it.shortcutIds) }
            }
            val contactKeys = LinkedHashSet<String>().apply {
                addAll(state.drawerContactLookupKeys)
                state.folders.values.forEach { addAll(it.contactLookupKeys) }
            }
            val shortcuts = shortcutIds
                .filterNot { it in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val contacts = contactKeys
                .filterNot { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            val apps = allApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .map { DrawerUnifiedTile.AppTile(it) }
            (shortcuts + contacts + apps)
                .distinctBy { it.stableKey }
                .sortedBy { it.sortLabel.lowercase() }
        }
    }

    // Build A–Z rail entries for every letter present anywhere in app/folder-item names (starts with OR contains)
    val azRailEntries = remember(azCatalogTiles, isSearching, azRailPosition) {
        if (azRailPosition == DrawerAzRailPosition.OFF || isSearching || azCatalogTiles.isEmpty()) {
            emptyList()
        } else {
            var hasHash = false
            val presentLetters = BooleanArray(26)
            azCatalogTiles.forEach { tile ->
                val trimmed = tile.sortLabel.trimStart()
                val firstCh = trimmed.firstOrNull()?.uppercaseChar()
                if (firstCh != null && firstCh !in 'A'..'Z') {
                    hasHash = true
                }
                for (ch in trimmed) {
                    val up = ch.uppercaseChar()
                    if (up in 'A'..'Z') {
                        presentLetters[up - 'A'] = true
                    } else if (ch.isDigit()) {
                        hasHash = true
                    }
                }
            }
            buildList {
                add(DrawerAzEntry("★"))
                if (hasHash) add(DrawerAzEntry("#"))
                for (i in 0 until 26) {
                    if (presentLetters[i]) {
                        add(DrawerAzEntry(('A' + i).toString()))
                    }
                }
            }
        }
    }

    // Active A–Z letter view: first all items starting with the letter, then all items containing it
    // (including items inside folders & nested folders, prioritizing word-initial matches).
    val azFilterResult = remember(selectedAzLetter, azCatalogTiles, isSearching) {
        val letter = selectedAzLetter?.takeIf { !isSearching && it != "★" }
            ?: return@remember null
        if (letter == "#") {
            val starts = azCatalogTiles
                .filter { tile ->
                    val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                    ch != null && ch !in 'A'..'Z'
                }
                .sortedBy { it.sortLabel.lowercase() }
            val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
            val contains = azCatalogTiles
                .filter { tile ->
                    tile.stableKey !in startsKeys && tile.sortLabel.any { it.isDigit() }
                }
                .sortedBy { it.sortLabel.lowercase() }
            AzLetterFilterResult(letter = letter, startsWith = starts, contains = contains)
        } else {
            val targetChar = letter.firstOrNull()?.uppercaseChar() ?: return@remember null
            val starts = azCatalogTiles
                .filter { tile ->
                    tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar() == targetChar
                }
                .sortedBy { it.sortLabel.lowercase() }
            val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
            val contains = azCatalogTiles
                .filter { tile ->
                    tile.stableKey !in startsKeys &&
                        tile.sortLabel.contains(targetChar, ignoreCase = true)
                }
                .sortedWith(
                    compareByDescending<DrawerUnifiedTile> { tile ->
                        AppSearchMatcher.hasWordStartingWithChar(tile.sortLabel, targetChar)
                    }.thenBy { it.sortLabel.lowercase() }
                )
            AzLetterFilterResult(letter = letter, startsWith = starts, contains = contains)
        }
    }

    val showAzRail = (azRailPosition == DrawerAzRailPosition.LEFT || azRailPosition == DrawerAzRailPosition.RIGHT) &&
        !isSearching &&
        !showHiddenItems &&
        !isAnyDragActive &&
        azRailEntries.size >= 2

    val azPadGridRows = remember(azCatalogTiles, isBottomAzPadMode, isSearching) {
        if (!isBottomAzPadMode || isSearching || azCatalogTiles.isEmpty()) {
            emptyList()
        } else {
            val presentLetters = BooleanArray(26)
            val leadingDigits = BooleanArray(10)
            var hasLeadingSymbol = false
            azCatalogTiles.forEach { tile ->
                val trimmed = tile.sortLabel.trimStart()
                val first = trimmed.firstOrNull()
                if (first != null) {
                    when {
                        first in '0'..'9' -> leadingDigits[first - '0'] = true
                        !first.isLetter() -> hasLeadingSymbol = true
                    }
                }
                for (ch in trimmed) {
                    val up = ch.uppercaseChar()
                    if (up in 'A'..'Z') {
                        presentLetters[up - 'A'] = true
                    }
                }
            }
            fun letterRow(chars: CharRange): List<DrawerAzPadCell> = chars.map { c ->
                DrawerAzPadCell(
                    label = c.toString(),
                    hasMatches = presentLetters[c - 'A']
                )
            }
            buildList {
                val activeLeadingDigits = ('0'..'9').filter { d -> leadingDigits[d - '0'] }
                if (activeLeadingDigits.isNotEmpty()) {
                    add(
                        activeLeadingDigits.map { d ->
                            DrawerAzPadCell(
                                label = d.toString(),
                                hasMatches = true
                            )
                        }
                    )
                }
                add(letterRow('A'..'G'))
                add(letterRow('H'..'N'))
                add(letterRow('O'..'U'))
                val row4 = buildList {
                    for (c in 'V'..'Z') {
                        add(DrawerAzPadCell(label = c.toString(), hasMatches = presentLetters[c - 'A']))
                    }
                    if (hasLeadingSymbol) {
                        add(DrawerAzPadCell(label = "#", hasMatches = true))
                    }
                }
                add(row4)
            }
        }
    }

    return AppDrawerAzData(
        activeOrderedSections = activeOrderedSections,
        restStartIndex = restStartIndex,
        azRailEntries = azRailEntries,
        azFilterResult = azFilterResult,
        showAzRail = showAzRail,
        azPadGridRows = azPadGridRows
    )
}

private fun submitTopDrawerSearchResult(
    catalog: AppDrawerCatalogData,
    keyboardController: SoftwareKeyboardController?,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit
) {
    val firstTile = catalog.unifiedTiles.firstOrNull()
    val firstFolder = catalog.drawerFolders.firstOrNull()
    val firstAppShortcut = catalog.visibleAppShortcuts.firstOrNull()
    val firstContact = catalog.visibleContacts.firstOrNull()
    when {
        firstTile is DrawerUnifiedTile.AppTile -> {
            keyboardController?.hide()
            onLaunchApp(firstTile.app)
        }
        firstTile is DrawerUnifiedTile.ShortcutTile -> {
            keyboardController?.hide()
            onLaunchPinnedShortcut(firstTile.shortcut)
        }
        firstTile is DrawerUnifiedTile.ContactTile -> {
            keyboardController?.hide()
            onOpenContact(firstTile.contact)
        }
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
    showHiddenItems: Boolean,
    totalHiddenItemsCount: Int,
    hasReorderablePinnedItems: Boolean,
    clearSearchFocus: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onToggleShowHiddenItems: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(if (isHoveringHomeStrip) palette.primary else palette.cardSurfaceElevated)
                    .border(
                        width = 1.5.dp,
                        color = if (isHoveringHomeStrip) palette.onPrimary else palette.primary.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(25.dp)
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
                showHiddenItems = showHiddenItems,
                totalHiddenItemsCount = totalHiddenItemsCount,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                azFilterResult = azFilterResult,
                azPadGridRows = azPadGridRows,
                azPadGapSlopPx = azPadGapSlopPx,
                clearSearchFocus = clearSearchFocus,
                onSearchQueryChange = onSearchQueryChange,
                onSelectAzLetter = onSelectAzLetter,
                onSearchFocusChange = onSearchFocusChange,
                onSearchSubmit = onSearchSubmit,
                onToggleShowHiddenItems = onToggleShowHiddenItems,
                onCreateDrawerFolder = onCreateDrawerFolder,
                onReorderPinnedItems = onReorderPinnedItems,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout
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
                onClearSearchFocus = if (isEmbeddedWidget) clearSearchFocus else null,
                onSearchSubmit = onSearchSubmit,
                showHiddenItems = showHiddenItems,
                hiddenItemsCount = totalHiddenItemsCount,
                onToggleShowHiddenItems = onToggleShowHiddenItems,
                onOverflowExpandedChange = { chrome.overflowMenuExpanded = it },
                onCreateDrawerFolder = onCreateDrawerFolder,
                isEditLocked = state.settings.lockLayoutEditing,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                onReorderPinnedItems = onReorderPinnedItems,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout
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
private fun AppDrawerGridViewport(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    catalog: AppDrawerCatalogData,
    azData: AppDrawerAzData,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    drawerCols: Int,
    isEmbeddedWidget: Boolean,
    isBottomSearch: Boolean,
    isTransparentDrawerSurface: Boolean,
    showSections: Boolean,
    showHiddenItems: Boolean,
    showContactsPermissionBanner: Boolean,
    isAnyDragActive: Boolean,
    azRailPosition: DrawerAzRailPosition,
    currentVisibleRailLabelState: State<String?>,
    swipeCloseTracker: DrawerSwipeCloseTracker,
    swipeUpTracker: EmbeddedSwipeUpTracker,
    swipeDownToCloseConnection: NestedScrollConnection,
    widgetHorizScrollBlocker: NestedScrollConnection,
    draggedAppKey: String?,
    draggedShortcutId: String?,
    draggedContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    clearSearchFocus: () -> Unit,
    onToggleShowHiddenItems: () -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onDialContact: (CachedContact) -> Unit,
    onMessageContact: (CachedContact) -> Unit,
    onLongPressContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    onClearRecentSearches: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    val drawerTilePadding = state.settings.iconTilePaddingDp.dp
    val drawerLabelGap = (drawerTilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
    val drawerHorizontalSpacing = (drawerTilePadding + 4.dp).coerceIn(2.dp, 18.dp)
    val iconShape = state.settings.iconShape
    val scrubState = remember { DrawerAzScrubState() }
    val showAzRail = azData.showAzRail
    val azRailEntries = azData.azRailEntries
    val azFilterResult = azData.azFilterResult

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { scrubState.containerHeightPx = it.height }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showAzRail && azRailPosition == DrawerAzRailPosition.LEFT) {
                DrawerAzFastScrollRail(
                    entries = azRailEntries,
                    visibleRailLabelState = currentVisibleRailLabelState,
                    selectedAzLetter = azFilterResult?.letter,
                    scrubState = scrubState,
                    onScrubChange = { entry, yRatio ->
                        if (isEmbeddedWidget && chrome.isSearchFocused) clearSearchFocus()
                        scrubState.activeLabel = entry.label
                        scrubState.yRatio = yRatio
                        onSelectAzLetter(if (entry.label == "★") null else entry.label)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                    onScrubEnd = { scrubState.activeLabel = null },
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(end = 4.dp, top = 4.dp, bottom = 8.dp)
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val drawerColWidth = ((maxWidth - drawerHorizontalSpacing * (drawerCols - 1)) / drawerCols)
                    .coerceAtLeast(36.dp)
                val maxSafeDrawerIconSize = (drawerColWidth - (drawerTilePadding * 2)).coerceAtLeast(28.dp)
                val baseDrawerIconSize = if (drawerCols >= 6) 42.dp else if (drawerCols == 5) 48.dp else 54.dp
                val drawerIconSize = (baseDrawerIconSize * (state.settings.iconSizePercent / 100f))
                    .coerceIn(28.dp, minOf(92.dp, maxSafeDrawerIconSize))

                val renderEnv = DrawerGridRenderEnv(
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    state = state,
                    appsByKey = appsByKey,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    drawerCols = drawerCols,
                    drawerIconSize = drawerIconSize,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    isEmbeddedWidget = isEmbeddedWidget,
                    isTransparentDrawerSurface = isTransparentDrawerSurface,
                    isSearching = catalog.isSearching,
                    showSections = showSections,
                    widgetHorizScrollBlocker = widgetHorizScrollBlocker,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    onToggleShowHiddenItems = onToggleShowHiddenItems,
                    onSelectAzLetter = onSelectAzLetter,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = onLaunchApp,
                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                    onLaunchAvailableShortcut = onLaunchAvailableShortcut,
                    onPinAvailableShortcut = onPinAvailableShortcut,
                    onOpenContact = onOpenContact,
                    onDialContact = onDialContact,
                    onMessageContact = onMessageContact,
                    onLongPressContact = onLongPressContact,
                    onFolderClick = onFolderClick,
                    onLongPressRecentSearchItem = onLongPressRecentSearchItem,
                    onClearRecentSearches = onClearRecentSearches,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(drawerCols),
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(gridState, swipeCloseTracker, swipeUpTracker) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                swipeCloseTracker.onTouchDown(
                                    isRestingAtTop = gridState.firstVisibleItemIndex == 0 &&
                                        gridState.firstVisibleItemScrollOffset == 0 &&
                                        !gridState.isScrollInProgress
                                )
                                swipeUpTracker.onTouchDown(
                                    isRestingAtBottom = !gridState.canScrollForward &&
                                        !gridState.isScrollInProgress
                                )
                            }
                        }
                        .nestedScroll(swipeDownToCloseConnection),
                    contentPadding = PaddingValues(top = 4.dp, bottom = if (isEmbeddedWidget) 6.dp else if (isBottomSearch) 12.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy((drawerTilePadding * 1.5f + 6.dp).coerceIn(4.dp, 26.dp)),
                    horizontalArrangement = Arrangement.spacedBy(drawerHorizontalSpacing)
                ) {
                    if (showHiddenItems) {
                        drawerHiddenItemsSection(renderEnv, catalog)
                    } else if (azFilterResult != null) {
                        drawerAzFilterSection(renderEnv, azFilterResult)
                    } else {
                        azData.activeOrderedSections.forEachIndexed { sectionIndex, section ->
                            val hasNextSection = sectionIndex < azData.activeOrderedSections.lastIndex
                            when (section) {
                                DrawerSectionOption.PINNED -> drawerPinnedSection(renderEnv, catalog, hasNextSection)
                                DrawerSectionOption.FOLDERS -> drawerFoldersSection(renderEnv, catalog, hasNextSection)
                                DrawerSectionOption.NOTIFICATIONS -> drawerNotificationsSection(renderEnv, catalog, hasNextSection)
                                DrawerSectionOption.MOST_USED -> drawerMostUsedSection(renderEnv, catalog, hasNextSection)
                                DrawerSectionOption.RECENT_SEARCHES -> drawerRecentSearchesSection(renderEnv, catalog, hasNextSection)
                                DrawerSectionOption.OTHER_APPS -> drawerOtherAppsSection(renderEnv, catalog, hasNextSection)
                            }
                        }
                        drawerSearchExtraSections(renderEnv, catalog, showContactsPermissionBanner)
                    }
                }
            }

            if (showAzRail && azRailPosition == DrawerAzRailPosition.RIGHT) {
                DrawerAzFastScrollRail(
                    entries = azRailEntries,
                    visibleRailLabelState = currentVisibleRailLabelState,
                    selectedAzLetter = azFilterResult?.letter,
                    scrubState = scrubState,
                    onScrubChange = { entry, yRatio ->
                        if (isEmbeddedWidget && chrome.isSearchFocused) clearSearchFocus()
                        scrubState.activeLabel = entry.label
                        scrubState.yRatio = yRatio
                        onSelectAzLetter(if (entry.label == "★") null else entry.label)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                    onScrubEnd = { scrubState.activeLabel = null },
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                )
            }
        }

        if (showAzRail) {
            DrawerAzScrubBubble(
                scrubState = scrubState,
                isLeftRail = azRailPosition == DrawerAzRailPosition.LEFT,
                modifier = Modifier.align(
                    if (azRailPosition == DrawerAzRailPosition.LEFT) Alignment.TopStart else Alignment.TopEnd
                )
            )
        }

        val scrollTopPosition = state.settings.drawerScrollTopPosition
        if (!isAnyDragActive && scrollTopPosition != DrawerScrollTopPosition.OFF) {
            val scrollTopAlign = when (scrollTopPosition) {
                DrawerScrollTopPosition.LEFT -> Alignment.BottomStart
                DrawerScrollTopPosition.CENTER -> Alignment.BottomCenter
                DrawerScrollTopPosition.RIGHT -> Alignment.BottomEnd
                DrawerScrollTopPosition.OFF -> Alignment.BottomEnd
            }
            val leftClearance = if (
                scrollTopPosition == DrawerScrollTopPosition.LEFT &&
                showAzRail &&
                azRailPosition == DrawerAzRailPosition.LEFT
            ) 28.dp else 8.dp
            val rightClearance = if (
                scrollTopPosition == DrawerScrollTopPosition.RIGHT &&
                showAzRail &&
                azRailPosition == DrawerAzRailPosition.RIGHT
            ) 28.dp else 8.dp
            DrawerScrollToTopButton(
                gridState = gridState,
                compact = isEmbeddedWidget,
                onClick = {
                    scope.launch { gridState.fastScrollToTop(drawerCols) }
                },
                modifier = Modifier
                    .align(scrollTopAlign)
                    .padding(
                        start = if (scrollTopPosition == DrawerScrollTopPosition.LEFT) leftClearance else 0.dp,
                        end = if (scrollTopPosition == DrawerScrollTopPosition.RIGHT) rightClearance else 0.dp,
                        bottom = 8.dp
                    )
            )
        }
    }
}

private fun LazyGridScope.drawerHiddenItemsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val filteredHiddenFolders = catalog.filteredHiddenFolders
    val filteredHiddenTiles = catalog.filteredHiddenTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "hidden_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val countShown = filteredHiddenFolders.size + filteredHiddenTiles.size
                    Text(
                        text = "Hidden items ($countShown)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show normal",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable(onClick = onToggleShowHiddenItems)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (filteredHiddenFolders.isEmpty() && filteredHiddenTiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "hidden_empty_state", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching hidden items" else "No hidden items",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Long-press any app, folder, shortcut, or contact in App Drawer to hide it",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else {
            if (filteredHiddenFolders.isNotEmpty()) {
                items(
                    items = filteredHiddenFolders,
                    key = { "hidden_folder_${it.id}" },
                    contentType = { "folder" }
                ) { folder ->
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerFolder(folder.id),
                        isBeingDragged = false,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                        boundsKey = "hidden_folder:${folder.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("hidden_folder:${folder.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("hidden_folder:${folder.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onFolderClick(folder)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folder.id),
                            size = drawerIconSize,
                            iconShape = iconShape,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }

            items(
                items = filteredHiddenTiles,
                key = { "hidden_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }
    }
}

private fun LazyGridScope.drawerAzFilterSection(
    env: DrawerGridRenderEnv,
    azFilterResult: AzLetterFilterResult
) {
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "az_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = azFilterResult.letter,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val summaryParts = buildList {
                        if (azFilterResult.startsWith.isNotEmpty()) {
                            add("${azFilterResult.startsWith.size} starting")
                        }
                        if (azFilterResult.contains.isNotEmpty()) {
                            add("${azFilterResult.contains.size} containing")
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" • ").ifEmpty { "No matches" },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.pillBackground)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                        .clickable {
                            onSelectAzLetter(null)
                            scope.launch { gridState.scrollToItem(0) }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (azFilterResult.startsWith.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_starts", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Starts with ${azFilterResult.letter}",
                    titleColor = palette.primary
                )
            }

            items(
                items = azFilterResult.startsWith,
                key = { "az_starts_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }

        if (azFilterResult.startsWith.isNotEmpty() && azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_divider", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        if (azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_contains", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Contains ${azFilterResult.letter}",
                    titleColor = palette.textSecondary
                )
            }

            items(
                items = azFilterResult.contains,
                key = { "az_contains_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }
    }
}

private fun LazyGridScope.drawerPinnedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_pinned_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Pinned",
                    titleColor = palette.primary
                )
            }
        }

        items(
            items = pinnedDrawerTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedPinnedDrawerTile.AppTile -> "app"
                    is ResolvedPinnedDrawerTile.ShortcutTile -> "shortcut"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                        boundsKey = "pinned_app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(
                            app = app,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            showNotificationBadge = true,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedPinnedDrawerTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                        boundsKey = "pinned_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_pinned_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerFoldersSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_folders", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Folders",
                    titleColor = palette.primary
                )
            }
        }

        items(
            items = drawerFolders,
            key = { "folder_${it.id}" },
            contentType = { "folder" }
        ) { folder ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
            DraggableDrawerTile(
                payload = DragPayload.DrawerFolder(folder.id),
                isBeingDragged = false,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                boundsKey = "folder:${folder.id}",
                onBoundsChanged = { rect ->
                    onRegisterDrawerBounds("folder:${folder.id}", rect)
                },
                onDisposeBounds = {
                    onUnregisterDrawerBounds("folder:${folder.id}")
                },
                onClick = {
                    keyboardController?.hide()
                    onFolderClick(folder)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                FolderPreviewIcon(
                    folder = folder,
                    appsByKey = appsByKey,
                    isLinked = state.isFolderLinked(folder.id),
                    size = drawerIconSize,
                    iconShape = iconShape,
                    pinnedShortcuts = state.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = state.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
                    showNotificationBadge = true
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_folders", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerNotificationsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_notified_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Notifications",
                    titleColor = palette.danger
                )
            }
        }

        items(
            items = notifiedDrawerApps,
            key = { "notified_app_${it.key}" },
            contentType = { "app" }
        ) { app ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
            DraggableDrawerTile(
                payload = DragPayload.DrawerApp(app.key),
                isBeingDragged = draggedAppKey == app.key,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                boundsKey = "notified_app:${app.key}",
                onBoundsChanged = { rect ->
                    onRegisterDrawerBounds("notified_app:${app.key}", rect)
                },
                onDisposeBounds = {
                    onUnregisterDrawerBounds("notified_app:${app.key}")
                },
                onClick = {
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                AppIconImage(
                    app = app,
                    size = drawerIconSize,
                    iconShape = iconShape,
                    showNotificationBadge = true
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_notified_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerMostUsedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val mostUsedTiles = catalog.mostUsedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_most_used", contentType = "section_header") {
                DrawerSectionHeader(
                    title = "Most Used",
                    titleColor = palette.tertiary
                )
            }
        }

        items(
            items = mostUsedTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedMostUsedTile.AppTile -> "app"
                    is ResolvedMostUsedTile.ShortcutTile -> "shortcut"
                    is ResolvedMostUsedTile.ContactTile -> "contact"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedMostUsedTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                        boundsKey = "app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                        boundsKey = "most_used_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ContactTile -> {
                    val contact = tile.contact
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerContact(contact.lookupKey),
                        isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                        boundsKey = "most_used_contact:${contact.lookupKey}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_contact:${contact.lookupKey}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_contact:${contact.lookupKey}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onOpenContact(contact)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = drawerIconSize,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_most_used", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.drawerRecentSearchesSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    with(env) {
        val recentRadiusDp = state.settings.recentSearchCornerRadiusDp.coerceIn(
            RecentSearchConfig.MIN_CORNER_RADIUS_DP,
            RecentSearchConfig.MAX_CORNER_RADIUS_DP
        ).dp
        val recentChipShape = RoundedCornerShape(recentRadiusDp)

        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_recent_searches", contentType = "recent_header") {
                DrawerSectionHeader(
                    title = "Recently Searched",
                    titleColor = palette.primary,
                    trailing = {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier
                                .clip(recentChipShape)
                                .clickable(onClick = onClearRecentSearches)
                                .padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                )
            }
        }

        if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
            items(
                items = resolvedRecentSearches,
                key = { "recent_grid_${it.itemId}" },
                contentType = { recent ->
                    when (recent) {
                        is ResolvedRecentSearch.AppItem -> "app"
                        is ResolvedRecentSearch.ShortcutItem -> "shortcut"
                        is ResolvedRecentSearch.FolderItem -> "folder"
                        is ResolvedRecentSearch.ContactItem -> "contact"
                    }
                }
            ) { recent ->
                when (recent) {
                    is ResolvedRecentSearch.AppItem -> {
                        val app = recent.app
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerApp(app.key),
                            isBeingDragged = draggedAppKey == app.key,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                            boundsKey = "recent_app:${app.key}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_app:${app.key}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_app:${app.key}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchApp(app)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.ShortcutItem -> {
                        val sc = recent.shortcut
                        val parentIcon = appIconByPackage[sc.packageName]
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerShortcut(sc.id),
                            isBeingDragged = draggedShortcutId == sc.id,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                            boundsKey = "recent_sc:${sc.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_sc:${sc.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_sc:${sc.id}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchPinnedShortcut(sc)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = drawerIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.FolderItem -> {
                        val folder = recent.folder
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerFolder(folder.id),
                            isBeingDragged = false,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                            boundsKey = "recent_folder:${folder.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_folder:${folder.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_folder:${folder.id}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onFolderClick(folder)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            FolderPreviewIcon(
                                folder = folder,
                                appsByKey = appsByKey,
                                isLinked = state.isFolderLinked(folder.id),
                                size = drawerIconSize,
                                iconShape = iconShape,
                                pinnedShortcuts = state.pinnedShortcuts,
                                shortcutIcons = shortcutIcons,
                                cachedContacts = state.cachedContacts,
                                cachedContactPhotos = cachedContactPhotos,
                                showNotificationBadge = true
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.ContactItem -> {
                        val contact = recent.contact
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerContact(contact.lookupKey),
                            isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                            boundsKey = "recent_contact:${contact.lookupKey}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_contact:${contact.lookupKey}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_contact:${contact.lookupKey}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onOpenContact(contact)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = drawerIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                        }
                    }
                }
            }
        } else {
            item(span = { GridItemSpan(drawerCols) }, key = "recent_searches_chips", contentType = "recent_chips") {
                LazyRow(
                    modifier = if (isEmbeddedWidget) Modifier.nestedScroll(widgetHorizScrollBlocker) else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    lazyRowItems(
                        items = resolvedRecentSearches,
                        key = { "recent_${it.itemId}" }
                    ) { recent ->
                        val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                                .clip(recentChipShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, recentChipShape)
                                .combinedClickable(
                                    onClick = {
                                        keyboardController?.hide()
                                        when (recent) {
                                            is ResolvedRecentSearch.AppItem -> onLaunchApp(recent.app)
                                            is ResolvedRecentSearch.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                            is ResolvedRecentSearch.FolderItem -> onFolderClick(recent.folder)
                                            is ResolvedRecentSearch.ContactItem -> onOpenContact(recent.contact)
                                        }
                                    },
                                    onLongClick = {
                                        keyboardController?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressRecentSearchItem(recent.rawItem, rectHolder.rect)
                                    }
                                )
                                .padding(start = 7.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when (recent) {
                                is ResolvedRecentSearch.AppItem -> {
                                    AppIconImage(
                                        app = recent.app,
                                        size = 24.dp,
                                        iconShape = iconShape
                                    )
                                }
                                is ResolvedRecentSearch.ShortcutItem -> {
                                    val parentIcon = appIconByPackage[recent.shortcut.packageName]
                                    PinnedShortcutIcon(
                                        shortcut = recent.shortcut,
                                        icon = shortcutIcons[recent.shortcut.id],
                                        parentAppIcon = parentIcon,
                                        size = 24.dp,
                                        iconShape = iconShape
                                    )
                                }
                                is ResolvedRecentSearch.FolderItem -> {
                                    FolderPreviewIcon(
                                        folder = recent.folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(recent.folder.id),
                                        size = 24.dp,
                                        iconShape = iconShape,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos
                                    )
                                }
                                is ResolvedRecentSearch.ContactItem -> {
                                    ContactAvatarIcon(
                                        displayName = recent.contact.displayName,
                                        photo = cachedContactPhotos[recent.contact.lookupKey],
                                        size = 24.dp,
                                        iconShape = iconShape,
                                        showBadge = false
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = recent.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_recent_searches", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerOtherAppsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    val restUnifiedTiles = catalog.restUnifiedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_all_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    title = if (pinnedDrawerTiles.isNotEmpty() || notifiedDrawerApps.isNotEmpty() || mostUsedTiles.isNotEmpty() || resolvedRecentSearches.isNotEmpty()) "Other Apps" else "All Apps",
                    titleColor = palette.textSecondary
                )
            }
        }

        items(
            items = restUnifiedTiles,
            key = { it.stableKey },
            contentType = { drawerUnifiedContentType(it) }
        ) { tile ->
            DrawerUnifiedTileCell(
                tile = tile,
                onWallpaper = isTransparentDrawerSurface,
                appIconByPackage = appIconByPackage,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                draggedAppKey = draggedAppKey,
                draggedShortcutId = draggedShortcutId,
                draggedContactLookupKey = draggedContactLookupKey,
                hoverTarget = hoverTarget,
                drawerIconSize = drawerIconSize,
                drawerTilePadding = drawerTilePadding,
                drawerLabelGap = drawerLabelGap,
                iconShape = iconShape,
                onRegisterDrawerBounds = onRegisterDrawerBounds,
                onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                onLaunchApp = { app ->
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    keyboardController?.hide()
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    keyboardController?.hide()
                    onOpenContact(contact)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_all_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerSearchExtraSections(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    showContactsPermissionBanner: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    val unifiedTiles = catalog.unifiedTiles
    val visibleAppShortcuts = catalog.visibleAppShortcuts
    val visibleContacts = catalog.visibleContacts
    with(env) {
        // 3. Matching App Shortcuts when searching
        if (visibleAppShortcuts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_shortcuts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_shortcuts_search") {
                DrawerSectionHeader(
                    title = "Shortcuts",
                    titleColor = palette.primary
                )
            }

            items(
                items = visibleAppShortcuts,
                key = { "app_shortcut_result_${it.packageName}_${it.shortcutInfo.id}" },
                span = { GridItemSpan(drawerCols) }
            ) { shortcutItem ->
                val parentAppIcon = appIconByPackage[shortcutItem.packageName]
                AppShortcutSearchResultRow(
                    shortcut = shortcutItem,
                    parentAppIcon = parentAppIcon,
                    iconShape = iconShape,
                    onLaunch = {
                        keyboardController?.hide()
                        onLaunchAvailableShortcut(shortcutItem)
                    },
                    onPin = {
                        keyboardController?.hide()
                        onPinAvailableShortcut(shortcutItem)
                    }
                )
            }
        }

        // 4. Matching Contacts when searching
        if (visibleContacts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_contacts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_contacts_search") {
                DrawerSectionHeader(
                    title = "Contacts",
                    titleColor = palette.secondary
                )
            }

            items(
                items = visibleContacts,
                key = { "contact_result_${it.lookupKey}" },
                span = { GridItemSpan(drawerCols) }
            ) { contact ->
                ContactSearchResultRow(
                    contact = contact,
                    iconShape = iconShape,
                    onOpen = {
                        keyboardController?.hide()
                        onOpenContact(contact.toCachedContact())
                    },
                    onDial = {
                        keyboardController?.hide()
                        onDialContact(contact.toCachedContact())
                    },
                    onMessage = {
                        keyboardController?.hide()
                        onMessageContact(contact.toCachedContact())
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressContact(contact.toCachedContact())
                    }
                )
            }
        } else if (showContactsPermissionBanner) {
            item(span = { GridItemSpan(drawerCols) }, key = "contacts_permission_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) 8.dp else 0.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestContactsPermission)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Allow Contacts access to search people",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onRequestContactsPermission,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
            }
        }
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
    showHiddenItems: Boolean,
    totalHiddenItemsCount: Int,
    hasReorderablePinnedItems: Boolean,
    azFilterResult: AzLetterFilterResult?,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    azPadGapSlopPx: Float,
    clearSearchFocus: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onToggleShowHiddenItems: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit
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
                if (!focused && wasFocused && searchQuery.isEmpty()) {
                    chrome.isOverlaySearchBarOpen = false
                }
            },
            onClearSearchFocus = clearSearchFocus,
            alwaysShowClearWhenEmpty = true,
            onSearchSubmit = onSearchSubmit,
            showHiddenItems = showHiddenItems,
            hiddenItemsCount = totalHiddenItemsCount,
            onToggleShowHiddenItems = onToggleShowHiddenItems,
            onOverflowExpandedChange = { chrome.overflowMenuExpanded = it },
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
            modifier = Modifier.padding(
                bottom = if (isEmbeddedWidget) 2.dp else if (isAtTop) 4.dp else 10.dp
            )
        )
    } else {
        DrawerBottomSearchPadBar(
            activeAzLetter = azFilterResult?.letter,
            isPadOpen = chrome.isAzPadOverlayVisible,
            overflowMenuExpanded = chrome.overflowMenuExpanded,
            showHiddenItems = showHiddenItems,
            hiddenItemsCount = totalHiddenItemsCount,
            onToggleShowHiddenItems = onToggleShowHiddenItems,
            padPosition = state.settings.drawerAzPadPosition,
            isAtTop = isAtTop,
            compact = isEmbeddedWidget,
            onTapSearch = {
                chrome.isAzPadOverlayVisible = false
                chrome.azPadHoveredLabel = null
                chrome.azPadAnchorRect = null
                chrome.hasEnteredAzPadInGesture = false
                chrome.isOverlaySearchBarOpen = true
                scope.launch {
                    delay(60)
                    runCatching { chrome.searchFocusRequester.requestFocus() }
                    keyboardController?.show()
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
            onOverflowExpandedChange = { chrome.overflowMenuExpanded = it },
            onCreateDrawerFolder = onCreateDrawerFolder,
            isEditLocked = state.settings.lockLayoutEditing,
            hasReorderablePinnedItems = hasReorderablePinnedItems,
            onReorderPinnedItems = onReorderPinnedItems,
            onAddDrawerShortcut = onAddDrawerShortcut,
            onAddDrawerContact = onAddDrawerContact,
            onCreateContact = onCreateContact,
            onOpenSettings = onOpenSettings,
            onBackupLayout = onBackupLayout,
            onRestoreLayout = onRestoreLayout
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
    showHiddenItems: Boolean,
    totalHiddenItemsCount: Int,
    hasReorderablePinnedItems: Boolean,
    azFilterResult: AzLetterFilterResult?,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    azPadGapSlopPx: Float,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    closeHandleDragThresholdPx: Float,
    clearSearchFocus: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onSearchFocusChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    onToggleShowHiddenItems: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onReorderPinnedItems: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit
) {
    if (!isDraggingDrawerAppInDrawer && isBottomSearch) {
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
                showHiddenItems = showHiddenItems,
                totalHiddenItemsCount = totalHiddenItemsCount,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                azFilterResult = azFilterResult,
                azPadGridRows = azPadGridRows,
                azPadGapSlopPx = azPadGapSlopPx,
                clearSearchFocus = clearSearchFocus,
                onSearchQueryChange = onSearchQueryChange,
                onSelectAzLetter = onSelectAzLetter,
                onSearchFocusChange = onSearchFocusChange,
                onSearchSubmit = onSearchSubmit,
                onToggleShowHiddenItems = onToggleShowHiddenItems,
                onCreateDrawerFolder = onCreateDrawerFolder,
                onReorderPinnedItems = onReorderPinnedItems,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout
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
                    onClearSearchFocus = if (isEmbeddedWidget) clearSearchFocus else null,
                    onSearchSubmit = onSearchSubmit,
                    showHiddenItems = showHiddenItems,
                    hiddenItemsCount = totalHiddenItemsCount,
                    onToggleShowHiddenItems = onToggleShowHiddenItems,
                    onOverflowExpandedChange = { chrome.overflowMenuExpanded = it },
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
                    modifier = Modifier.padding(bottom = if (isEmbeddedWidget) 2.dp else 10.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerUnifiedTileCell(
    tile: DrawerUnifiedTile,
    onWallpaper: Boolean = false,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    draggedAppKey: String?,
    draggedShortcutId: String?,
    draggedContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    drawerIconSize: Dp,
    drawerTilePadding: Dp,
    drawerLabelGap: Dp,
    iconShape: IconShapeOption,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    when (tile) {
        is DrawerUnifiedTile.ShortcutTile -> {
            val sc = tile.shortcut
            val parentIcon = appIconByPackage[sc.packageName]
            DraggableDrawerTile(
                payload = DragPayload.DrawerShortcut(sc.id),
                isBeingDragged = draggedShortcutId == sc.id,
                isMergeHighlighted = false,
                tilePadding = drawerTilePadding,
                boundsKey = "shortcut:${sc.id}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("shortcut:${sc.id}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("shortcut:${sc.id}") },
                onClick = { onLaunchPinnedShortcut(sc) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                PinnedShortcutIcon(
                    shortcut = sc,
                    icon = shortcutIcons[sc.id],
                    parentAppIcon = parentIcon,
                    size = drawerIconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(sc.label, onWallpaper = onWallpaper)
            }
        }

        is DrawerUnifiedTile.ContactTile -> {
            val contact = tile.contact
            DraggableDrawerTile(
                payload = DragPayload.DrawerContact(contact.lookupKey),
                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                isMergeHighlighted = false,
                tilePadding = drawerTilePadding,
                boundsKey = "contact:${contact.lookupKey}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("contact:${contact.lookupKey}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("contact:${contact.lookupKey}") },
                onClick = { onOpenContact(contact) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                ContactAvatarIcon(
                    displayName = contact.displayName,
                    photo = cachedContactPhotos[contact.lookupKey],
                    size = drawerIconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(contact.displayName, onWallpaper = onWallpaper)
            }
        }

        is DrawerUnifiedTile.AppTile -> {
            val app = tile.app
            val isHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
            DraggableDrawerTile(
                payload = DragPayload.DrawerApp(app.key),
                isBeingDragged = draggedAppKey == app.key,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                boundsKey = "app:${app.key}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                onClick = { onLaunchApp(app) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(app.label, onWallpaper = onWallpaper)
            }
        }
    }
}

private suspend fun LazyGridState.fastScrollToTop(columns: Int) {
    val jumpIndex = (columns.coerceAtLeast(1) * 2)
    if (firstVisibleItemIndex > jumpIndex) {
        scrollToItem(jumpIndex)
    }
    animateScrollToItem(0)
}

@Composable
private fun DrawerScrollToTopButton(
    gridState: LazyGridState,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isScrolled by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 80
        }
    }
    val btnSize = if (compact) 34.dp else 40.dp
    AnimatedVisibility(
        visible = isScrolled,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = palette.cardSurfaceElevated,
            shadowElevation = 6.dp,
            modifier = Modifier.size(btnSize)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, palette.primary.copy(alpha = 0.65f), CircleShape),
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
private fun DrawerSectionHeader(
    title: String,
    titleColor: Color,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val headerShape = RoundedCornerShape(10.dp)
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
