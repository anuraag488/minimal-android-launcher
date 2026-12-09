package com.example.minimallauncher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.AvailableAppShortcutItem
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.ContactInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.DrawerAzRailPosition
import com.example.minimallauncher.model.DrawerLayoutConfig
import com.example.minimallauncher.model.DrawerSearchBarPosition
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.MostUsedConfig
import com.example.minimallauncher.model.RecentSearchConfig
import com.example.minimallauncher.model.RecentSearchStyleOption
import com.example.minimallauncher.model.MostUsedEntry
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.RecentSearchItem
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.ContactAvatarIcon
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel
import com.example.minimallauncher.ui.components.PinnedShortcutIcon
import com.example.minimallauncher.ui.components.iconComposeShape
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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

@OptIn(ExperimentalFoundationApi::class)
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
    searchQuery: String,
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
    onClose: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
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
    onCancelDrag: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            delay(80)
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
            onSearchAutoFocusConsumed()
        }
    }

    val drawerCols = state.settings.drawerColumns
    val appIconByPackage = remember(allApps) {
        allApps.associate { it.packageName to it.icon }
    }

    val hiddenInFolders = remember(state.drawerFolderIds, state.folders, state.settings.hideAppsInDrawerFolders) {
        state.appsHiddenInDrawer()
    }

    val nowMillis = remember(state.appUsageStats, refreshKey, searchQuery) {
        System.currentTimeMillis()
    }

    // Most Used section: up to 2 rows, caching Apps, Shortcuts, and Contacts together
    val mostUsedTiles = remember(
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        state.settings.showMostUsedAppsInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        appsByKey,
        drawerCols,
        searchQuery,
        nowMillis
    ) {
        if (!state.settings.showMostUsedAppsInDrawer || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            val maxItems = drawerCols * MostUsedConfig.DRAWER_MAX_ROWS
            state.topMostUsedEntries(
                limit = maxItems,
                availableAppKeys = appsByKey.keys,
                nowMillis = nowMillis
            ).mapNotNull { entry ->
                when (entry) {
                    is MostUsedEntry.App -> appsByKey[entry.appKey]?.let { ResolvedMostUsedTile.AppTile(it) }
                    is MostUsedEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let {
                        ResolvedMostUsedTile.ShortcutTile(it)
                    }
                    is MostUsedEntry.Contact -> ResolvedMostUsedTile.ContactTile(entry.contact)
                }
            }
        }
    }

    // Folders always come first in the drawer grid (no separate "Folders" header)
    val drawerFolders = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.showMostUsedFolderInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedFolderLimit,
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        appsByKey,
        searchQuery,
        nowMillis
    ) {
        val q = searchQuery.trim()
        buildList {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    if (q.isEmpty() || smart.name.contains(q, ignoreCase = true)) {
                        add(smart)
                    }
                }
            }
            state.drawerFolderIds
                .mapNotNull { state.folders[it] }
                .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                .forEach { add(it) }
        }
    }

    // Unified Shortcuts + Pinned Contacts + Apps flowing right after Folders (no section headers)
    val unifiedTiles = remember(
        allApps,
        appsByKey,
        hiddenInFolders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        searchQuery
    ) {
        val q = searchQuery.trim()
        val shortcuts = if (q.isEmpty()) {
            state.drawerShortcutIds
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
        } else {
            val appNameByPkg = allApps.associate { it.packageName to it.label }
            state.pinnedShortcuts.values
                .filter { sc ->
                    sc.label.contains(q, ignoreCase = true) ||
                        (appNameByPkg[sc.packageName]?.contains(q, ignoreCase = true) == true)
                }
                .distinctBy { sc ->
                    if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
                }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
        }

        val contacts = state.drawerContactLookupKeys
            .mapNotNull { state.cachedContacts[it] }
            .filter {
                q.isEmpty() ||
                    it.displayName.contains(q, ignoreCase = true) ||
                    (it.primaryPhone?.contains(q, ignoreCase = true) == true)
            }
            .map { DrawerUnifiedTile.ContactTile(it) }

        val apps = if (q.isEmpty()) {
            allApps.filterNot { it.key in hiddenInFolders }
        } else {
            allApps.filter { it.label.contains(q, ignoreCase = true) }
        }.map { DrawerUnifiedTile.AppTile(it) }

        val combined = shortcuts + contacts + apps
        if (q.isEmpty()) {
            combined.sortedBy { it.sortLabel.lowercase() }
        } else {
            val starts = combined
                .filter { it.sortLabel.startsWith(q, ignoreCase = true) }
                .sortedBy { it.sortLabel.lowercase() }
            val contains = combined
                .filter { !it.sortLabel.startsWith(q, ignoreCase = true) }
                .sortedBy { it.sortLabel.lowercase() }
            starts + contains
        }
    }

    val isSearching = searchQuery.isNotBlank()

    // Exclude items already shown in Most Used so Folders -> Most Used -> Rest of Apps has no duplicates
    val restUnifiedTiles = remember(unifiedTiles, mostUsedTiles, isSearching) {
        if (isSearching || mostUsedTiles.isEmpty()) {
            unifiedTiles
        } else {
            val muApps = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().map { it.app.key }.toSet()
            val muShortcuts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().map { it.shortcut.id }.toSet()
            val muContacts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().map { it.contact.lookupKey }.toSet()
            unifiedTiles.filterNot { tile ->
                when (tile) {
                    is DrawerUnifiedTile.AppTile -> tile.app.key in muApps
                    is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.id in muShortcuts
                    is DrawerUnifiedTile.ContactTile -> tile.contact.lookupKey in muContacts
                }
            }
        }
    }

    val resolvedRecentSearches = remember(
        state.recentSearchItems,
        state.settings.showRecentSearchesInDrawer,
        state.settings.recentSearchLimit,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        appsByKey,
        isSearching,
        nowMillis
    ) {
        if (!state.settings.showRecentSearchesInDrawer || isSearching) {
            emptyList()
        } else {
            val limit = state.settings.recentSearchLimit.coerceIn(
                RecentSearchConfig.MIN_LIMIT,
                RecentSearchConfig.MAX_LIMIT
            )
            state.recentSearchItems.mapNotNull { item ->
                when (item) {
                    is RecentSearchItem.App -> appsByKey[item.appKey]?.let {
                        ResolvedRecentSearch.AppItem(item, it)
                    }
                    is RecentSearchItem.Shortcut -> state.pinnedShortcuts[item.shortcutId]?.let {
                        ResolvedRecentSearch.ShortcutItem(item, it)
                    }
                    is RecentSearchItem.Folder -> state.resolveFolder(item.folderId, appsByKey.keys, nowMillis)?.let {
                        ResolvedRecentSearch.FolderItem(item, it)
                    }
                    is RecentSearchItem.Contact -> state.cachedContacts[item.lookupKey]?.let {
                        ResolvedRecentSearch.ContactItem(item, it)
                    }
                }
            }.take(limit)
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

    val isAnyDragActive = isDraggingOverHome ||
        isDraggingDrawerAppInDrawer ||
        draggedAppKey != null ||
        draggedShortcutId != null ||
        draggedContactLookupKey != null

    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val closeGridDragThresholdPx = with(density) { 72.dp.toPx() }
    val closeGridFlingThresholdPx = with(density) { 420.dp.toPx() }
    val closeHandleDragThresholdPx = with(density) { 56.dp.toPx() }

    val swipeCloseTracker = remember { DrawerSwipeCloseTracker() }

    // Swipe down at the top of the app grid to close the drawer — only when the gesture
    // started cleanly at rest at row 0, never scrolled the grid, and never reversed upward.
    val swipeDownToCloseConnection = remember(
        onClose,
        isAnyDragActive,
        gridState,
        closeGridDragThresholdPx,
        closeGridFlingThresholdPx
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isAnyDragActive) {
                    swipeCloseTracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput && available.y < -2f) {
                    swipeCloseTracker.gestureMovedUp = true
                    swipeCloseTracker.accumulatedDownPx = 0f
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
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        swipeCloseTracker.gestureScrolledGrid = true
                        swipeCloseTracker.accumulatedDownPx = 0f
                    } else if (available.y < 0f) {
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
                            keyboardController?.hide()
                            onClose()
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
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val shouldClose = !isAnyDragActive &&
                    swipeCloseTracker.canTrigger() &&
                    consumed.y == 0f &&
                    gridState.firstVisibleItemIndex == 0 &&
                    gridState.firstVisibleItemScrollOffset == 0 &&
                    available.y > closeGridFlingThresholdPx
                swipeCloseTracker.invalidate()
                if (shouldClose) {
                    keyboardController?.hide()
                    onClose()
                }
                return Velocity.Zero
            }
        }
    }

    val drawerHeightPercent = state.settings.drawerHeightPercent.coerceIn(
        DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
        DrawerLayoutConfig.MAX_HEIGHT_PERCENT
    )
    val isCompactDrawer = drawerHeightPercent < 100
    val isBottomSearch = state.settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM
    val azRailPosition = state.settings.drawerAzRailPosition
    val showSections = !isSearching && state.settings.showDrawerSections

    // Compute exact flat LazyVerticalGrid index where restUnifiedTiles starts
    val restStartIndex = remember(
        resolvedRecentSearches.size,
        state.settings.recentSearchStyle,
        drawerFolders.size,
        mostUsedTiles.size,
        restUnifiedTiles.size,
        showSections
    ) {
        var idx = 0
        if (resolvedRecentSearches.isNotEmpty()) {
            idx += 1 // header_recent_searches
            idx += if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                resolvedRecentSearches.size
            } else {
                1 // recent_searches_chips
            }
            idx += 1 // divider_recent_searches
        }
        if (drawerFolders.isNotEmpty()) {
            if (showSections) idx += 1 // header_folders
            idx += drawerFolders.size
            if (showSections && (mostUsedTiles.isNotEmpty() || restUnifiedTiles.isNotEmpty())) idx += 1 // divider_folders
        }
        if (mostUsedTiles.isNotEmpty()) {
            if (showSections) idx += 1 // header_most_used
            idx += mostUsedTiles.size
            if (showSections && restUnifiedTiles.isNotEmpty()) idx += 1 // divider_most_used
        }
        if (restUnifiedTiles.isNotEmpty() && showSections) {
            idx += 1 // header_all_apps
        }
        idx
    }

    val azRailEntries = remember(restUnifiedTiles, restStartIndex, isSearching, azRailPosition) {
        if (azRailPosition == DrawerAzRailPosition.OFF || isSearching || restUnifiedTiles.isEmpty()) {
            emptyList()
        } else {
            val firstIndexByBucket = linkedMapOf<String, Int>()
            restUnifiedTiles.forEachIndexed { i, tile ->
                val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                val bucket = if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
                if (bucket !in firstIndexByBucket) {
                    firstIndexByBucket[bucket] = restStartIndex + i
                }
            }
            buildList {
                if (restStartIndex > 0) {
                    add(DrawerAzEntry("★", 0))
                }
                firstIndexByBucket["#"]?.let { add(DrawerAzEntry("#", it)) }
                for (c in 'A'..'Z') {
                    val key = c.toString()
                    firstIndexByBucket[key]?.let { add(DrawerAzEntry(key, it)) }
                }
            }
        }
    }

    val showAzRail = azRailPosition != DrawerAzRailPosition.OFF &&
        !isSearching &&
        !isAnyDragActive &&
        azRailEntries.size >= 2

    // Kept as a State<String?> (NOT delegated with `by` here) so reading firstVisibleItemIndex
    // only recomposes DrawerAzFastScrollRail and NEVER recomposes AppDrawerOverlay or LazyVerticalGrid.
    val currentVisibleRailLabelState = remember(azRailEntries, restUnifiedTiles, restStartIndex) {
        derivedStateOf {
            if (azRailEntries.isEmpty()) return@derivedStateOf null
            val firstVis = gridState.firstVisibleItemIndex
            if (firstVis < restStartIndex && restStartIndex > 0) {
                "★"
            } else if (restUnifiedTiles.isNotEmpty()) {
                val rel = (firstVis - restStartIndex).coerceIn(0, restUnifiedTiles.lastIndex)
                val ch = restUnifiedTiles[rel].sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
            } else {
                azRailEntries.first().label
            }
        }
    }

    val topResultLabel = when {
        unifiedTiles.isNotEmpty() -> unifiedTiles.first().sortLabel
        drawerFolders.isNotEmpty() -> drawerFolders.first().name
        visibleAppShortcuts.isNotEmpty() -> visibleAppShortcuts.first().label
        visibleContacts.isNotEmpty() -> visibleContacts.first().displayName
        else -> null
    }
    val hintText = if (isSearching && topResultLabel != null) {
        "Tap Search on keyboard to open $topResultLabel"
    } else {
        "Swipe down to close • Drag apps together for folders • Drag folders to Home to link"
    }

    val onSearchSubmit: () -> Unit = {
        val firstTile = unifiedTiles.firstOrNull()
        val firstFolder = drawerFolders.firstOrNull()
        val firstAppShortcut = visibleAppShortcuts.firstOrNull()
        val firstContact = visibleContacts.firstOrNull()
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isDraggingOverHome) 0f else 1f)
    ) {
        val fullViewportHeight = maxHeight
        val targetSheetHeight = fullViewportHeight * (drawerHeightPercent / 100f)

        // Dimmed tap-outside backdrop when drawer is compact (< 100%)
        if (isCompactDrawer) {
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
                .statusBarsPadding()
                .imePadding()
        ) {
            val sheetShape = if (isCompactDrawer) {
                RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            } else {
                RoundedCornerShape(0.dp)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(
                        if (isCompactDrawer) {
                            Modifier
                                .height(targetSheetHeight)
                                .clip(sheetShape)
                                .background(palette.drawerBackground)
                                .border(1.dp, palette.borderSubtle, sheetShape)
                        } else {
                            Modifier
                                .fillMaxSize()
                                .background(palette.drawerBackground)
                        }
                    )
                    .onGloballyPositioned { coords ->
                        onRegisterDrawerTopY(coords.positionInRoot().y)
                    }
                    .navigationBarsPadding()
                    .padding(horizontal = if (showAzRail) 10.dp else 16.dp)
                    .clickable(
                        enabled = !isDraggingOverHome,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
            // Top handle & header (swiping down here also closes the drawer)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(onClose, isAnyDragActive, closeHandleDragThresholdPx) {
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
                                        onClose()
                                    }
                                }
                            }
                        )
                    }
            ) {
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
                } else if (!isBottomSearch) {
                    DrawerSearchAndOverflowRow(
                        searchQuery = searchQuery,
                        isSearchFocused = isSearchFocused,
                        searchFocusRequester = searchFocusRequester,
                        overflowMenuExpanded = overflowMenuExpanded,
                        onSearchQueryChange = onSearchQueryChange,
                        onSearchFocusChanged = { isSearchFocused = it },
                        onSearchSubmit = onSearchSubmit,
                        onOverflowExpandedChange = { overflowMenuExpanded = it },
                        onCreateDrawerFolder = onCreateDrawerFolder,
                        onAddDrawerShortcut = onAddDrawerShortcut,
                        onAddDrawerContact = onAddDrawerContact,
                        onCreateContact = onCreateContact,
                        onOpenSettings = onOpenSettings,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSearching && topResultLabel != null) palette.primary else palette.textHint,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                } else if (isSearching && topResultLabel != null) {
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            val showContactsPermissionBanner = isSearching && !hasContactsPermission
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
            if (
                drawerFolders.isEmpty() &&
                unifiedTiles.isEmpty() &&
                visibleAppShortcuts.isEmpty() &&
                visibleContacts.isEmpty() &&
                !showContactsPermissionBanner
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(onClose, closeHandleDragThresholdPx) {
                            var pullDown = 0f
                            var reversedUp = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    pullDown = 0f
                                    reversedUp = false
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount < -2f) {
                                        reversedUp = true
                                        pullDown = 0f
                                    } else if (!reversedUp && dragAmount > 0f) {
                                        pullDown += dragAmount
                                        if (pullDown >= closeHandleDragThresholdPx) {
                                            pullDown = 0f
                                            reversedUp = true
                                            keyboardController?.hide()
                                            onClose()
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
            } else {
                val drawerTilePadding = state.settings.iconTilePaddingDp.dp
                val drawerLabelGap = (drawerTilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
                val drawerHorizontalSpacing = (drawerTilePadding + 4.dp).coerceIn(2.dp, 18.dp)
                val iconShape = state.settings.iconShape
                val scrubState = remember { DrawerAzScrubState() }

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
                                scrubState = scrubState,
                                onScrubChange = { entry, yRatio ->
                                    scrubState.activeLabel = entry.label
                                    scrubState.yRatio = yRatio
                                    scope.launch { gridState.scrollToItem(entry.gridIndex) }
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

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(drawerCols),
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(gridState, swipeCloseTracker) {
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
                                }
                            }
                            .nestedScroll(swipeDownToCloseConnection),
                        contentPadding = PaddingValues(top = 4.dp, bottom = if (isBottomSearch) 12.dp else 24.dp),
                        verticalArrangement = Arrangement.spacedBy((drawerTilePadding * 1.5f + 6.dp).coerceIn(4.dp, 26.dp)),
                        horizontalArrangement = Arrangement.spacedBy(drawerHorizontalSpacing)
                    ) {
                        // 0. Recently Searched (multi-row Icon Grid like Most Used, or Compact Chips with configurable corner radius)
                        if (resolvedRecentSearches.isNotEmpty()) {
                            val recentRadiusDp = state.settings.recentSearchCornerRadiusDp.coerceIn(
                                RecentSearchConfig.MIN_CORNER_RADIUS_DP,
                                RecentSearchConfig.MAX_CORNER_RADIUS_DP
                            ).dp
                            val recentChipShape = RoundedCornerShape(recentRadiusDp)
                            val recentGridItems = resolvedRecentSearches

                            item(span = { GridItemSpan(drawerCols) }, key = "header_recent_searches", contentType = "recent_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Recently Searched",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary
                                    )
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        modifier = Modifier
                                            .clip(recentChipShape)
                                            .clickable(onClick = onClearRecentSearches)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                                items(
                                    items = recentGridItems,
                                    key = { "recent_grid_${it.itemId}" },
                                    contentType = { "recent_grid" }
                                ) { recent ->
                                    val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                                            .clip(recentChipShape)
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
                                            .padding(horizontal = 2.dp, vertical = drawerTilePadding),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        when (recent) {
                                            is ResolvedRecentSearch.AppItem -> {
                                                AppIconImage(
                                                    app = recent.app,
                                                    size = drawerIconSize,
                                                    iconShape = iconShape
                                                )
                                            }
                                            is ResolvedRecentSearch.ShortcutItem -> {
                                                val parentIcon = appIconByPackage[recent.shortcut.packageName]
                                                PinnedShortcutIcon(
                                                    shortcut = recent.shortcut,
                                                    icon = shortcutIcons[recent.shortcut.id],
                                                    parentAppIcon = parentIcon,
                                                    size = drawerIconSize,
                                                    iconShape = iconShape
                                                )
                                            }
                                            is ResolvedRecentSearch.FolderItem -> {
                                                FolderPreviewIcon(
                                                    folder = recent.folder,
                                                    appsByKey = appsByKey,
                                                    isLinked = state.isFolderLinked(recent.folder.id),
                                                    size = drawerIconSize,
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
                                                    size = drawerIconSize,
                                                    iconShape = iconShape
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(drawerLabelGap))
                                        GridTileLabel(recent.label)
                                    }
                                }
                            } else {
                                item(span = { GridItemSpan(drawerCols) }, key = "recent_searches_chips", contentType = "recent_chips") {
                                    LazyRow(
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

                            item(span = { GridItemSpan(drawerCols) }, key = "divider_recent_searches", contentType = "divider") {
                                HorizontalDivider(
                                    color = palette.divider,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }

                        // 1. Folders first
                        if (drawerFolders.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(drawerCols) }, key = "header_folders", contentType = "section_header") {
                                    Text(
                                        text = "Folders",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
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
                                        cachedContactPhotos = cachedContactPhotos
                                    )
                                    Spacer(modifier = Modifier.height(drawerLabelGap))
                                    GridTileLabel(folder.name)
                                }
                            }

                            if (showSections && (mostUsedTiles.isNotEmpty() || restUnifiedTiles.isNotEmpty())) {
                                item(span = { GridItemSpan(drawerCols) }, key = "divider_folders", contentType = "divider") {
                                    HorizontalDivider(
                                        color = palette.divider,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // 2. Most Used (merged right after Folders)
                        if (mostUsedTiles.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(drawerCols) }, key = "header_most_used", contentType = "section_header") {
                                    Text(
                                        text = "Most Used",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.tertiary,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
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
                                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape)
                                            Spacer(modifier = Modifier.height(drawerLabelGap))
                                            GridTileLabel(app.label)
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
                                            GridTileLabel(sc.label)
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
                                            GridTileLabel(contact.displayName)
                                        }
                                    }
                                }
                            }

                            if (showSections && restUnifiedTiles.isNotEmpty()) {
                                item(span = { GridItemSpan(drawerCols) }, key = "divider_most_used", contentType = "divider") {
                                    HorizontalDivider(
                                        color = palette.divider,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // 3. Rest of Apps, Shortcuts & Contacts
                        if (restUnifiedTiles.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(drawerCols) }, key = "header_all_apps", contentType = "section_header") {
                                    Text(
                                        text = if (mostUsedTiles.isNotEmpty()) "Other Apps" else "All Apps",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                                    )
                                }
                            }

                            items(
                                items = restUnifiedTiles,
                                key = { it.stableKey },
                                contentType = { tile ->
                                    when (tile) {
                                        is DrawerUnifiedTile.AppTile -> "app"
                                        is DrawerUnifiedTile.ShortcutTile -> "shortcut"
                                        is DrawerUnifiedTile.ContactTile -> "contact"
                                    }
                                }
                            ) { tile ->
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
                                            onBoundsChanged = { rect ->
                                                onRegisterDrawerBounds("shortcut:${sc.id}", rect)
                                            },
                                            onDisposeBounds = {
                                                onUnregisterDrawerBounds("shortcut:${sc.id}")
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
                                            GridTileLabel(sc.label)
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
                                            onBoundsChanged = { rect ->
                                                onRegisterDrawerBounds("contact:${contact.lookupKey}", rect)
                                            },
                                            onDisposeBounds = {
                                                onUnregisterDrawerBounds("contact:${contact.lookupKey}")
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
                                            GridTileLabel(contact.displayName)
                                        }
                                    }

                                    is DrawerUnifiedTile.AppTile -> {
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
                                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape)
                                            Spacer(modifier = Modifier.height(drawerLabelGap))
                                            GridTileLabel(app.label)
                                        }
                                    }
                                }
                            }
                        }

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
                                Text(
                                    text = "Shortcuts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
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
                                Text(
                                    text = "Contacts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.secondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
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

                        if (showAzRail && azRailPosition == DrawerAzRailPosition.RIGHT) {
                            DrawerAzFastScrollRail(
                                entries = azRailEntries,
                                visibleRailLabelState = currentVisibleRailLabelState,
                                scrubState = scrubState,
                                onScrubChange = { entry, yRatio ->
                                    scrubState.activeLabel = entry.label
                                    scrubState.yRatio = yRatio
                                    scope.launch { gridState.scrollToItem(entry.gridIndex) }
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
                }
            }
            }

            // Bottom-docked Search Bar + Overflow Menu for one-handed reach
            if (isBottomSearch && !isDraggingDrawerAppInDrawer) {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                DrawerSearchAndOverflowRow(
                    searchQuery = searchQuery,
                    isSearchFocused = isSearchFocused,
                    searchFocusRequester = searchFocusRequester,
                    overflowMenuExpanded = overflowMenuExpanded,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchFocusChanged = { isSearchFocused = it },
                    onSearchSubmit = onSearchSubmit,
                    onOverflowExpandedChange = { overflowMenuExpanded = it },
                    onCreateDrawerFolder = onCreateDrawerFolder,
                    onAddDrawerShortcut = onAddDrawerShortcut,
                    onAddDrawerContact = onAddDrawerContact,
                    onCreateContact = onCreateContact,
                    onOpenSettings = onOpenSettings,
                    onBackupLayout = onBackupLayout,
                    onRestoreLayout = onRestoreLayout,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            }
        }
    }
}

private class DrawerSwipeCloseTracker {
    var gestureStartedAtTop: Boolean = false
    var gestureScrolledGrid: Boolean = false
    var gestureMovedUp: Boolean = false
    var accumulatedDownPx: Float = 0f

    fun onTouchDown(isRestingAtTop: Boolean) {
        gestureStartedAtTop = isRestingAtTop
        gestureScrolledGrid = false
        gestureMovedUp = false
        accumulatedDownPx = 0f
    }

    fun canTrigger(): Boolean =
        gestureStartedAtTop && !gestureScrolledGrid && !gestureMovedUp

    fun invalidate() {
        gestureStartedAtTop = false
        gestureScrolledGrid = true
        gestureMovedUp = true
        accumulatedDownPx = 0f
    }
}

private data class DrawerAzEntry(
    val label: String,
    val gridIndex: Int
)

private class DrawerRectHolder {
    var rect: Rect? = null
}

private class DrawerTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var lastBounds: Rect? = null
}

private class DrawerAzScrubState {
    var activeLabel by mutableStateOf<String?>(null)
    var yRatio by mutableFloatStateOf(0f)
    var containerHeightPx by mutableIntStateOf(0)
}

@Composable
private fun DrawerAzScrubBubble(
    scrubState: DrawerAzScrubState,
    isLeftRail: Boolean,
    modifier: Modifier = Modifier
) {
    val bubbleLetter = scrubState.activeLabel ?: return
    val containerHeightPx = scrubState.containerHeightPx
    if (containerHeightPx <= 0) return

    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val bubbleSizePx = with(density) { 54.dp.roundToPx() }
    val maxOffsetY = (containerHeightPx - bubbleSizePx).coerceAtLeast(0)
    val bubbleY = ((scrubState.yRatio * containerHeightPx) - bubbleSizePx / 2f)
        .roundToInt()
        .coerceIn(0, maxOffsetY)
    val bubbleOffsetX = with(density) { (if (isLeftRail) 36.dp else (-36).dp).roundToPx() }

    Surface(
        modifier = modifier
            .offset { IntOffset(x = bubbleOffsetX, y = bubbleY) }
            .size(54.dp),
        shape = CircleShape,
        color = palette.primaryContainer,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(1.5.dp, palette.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = bubbleLetter,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun DrawerAzFastScrollRail(
    entries: List<DrawerAzEntry>,
    visibleRailLabelState: State<String?>,
    scrubState: DrawerAzScrubState,
    onScrubChange: (entry: DrawerAzEntry, yRatio: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val latestEntries by rememberUpdatedState(entries)
    val latestOnScrubChange by rememberUpdatedState(onScrubChange)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)
    val scrubLabel = scrubState.activeLabel
    val isScrubbing = scrubLabel != null
    val activeLabel = scrubLabel ?: visibleRailLabelState.value

    val railShape = RoundedCornerShape(12.dp)
    val fontSize = when {
        entries.size > 24 -> 9.sp
        entries.size > 18 -> 10.sp
        else -> 11.sp
    }

    Column(
        modifier = modifier
            .width(24.dp)
            .clip(railShape)
            .background(
                if (isScrubbing) palette.cardSurfaceElevated else palette.cardSurfaceSubtle.copy(alpha = 0.72f)
            )
            .border(
                width = if (isScrubbing) 1.dp else 0.5.dp,
                color = if (isScrubbing) palette.primary.copy(alpha = 0.7f) else palette.borderSubtle,
                shape = railShape
            )
            .pointerInput(entries) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val list = latestEntries
                    if (list.isEmpty() || size.height <= 0) return@awaitEachGesture

                    var lastIdx = -1
                    fun dispatchAt(yPx: Float) {
                        val clampedRatio = (yPx / size.height.toFloat()).coerceIn(0f, 0.9999f)
                        val idx = (clampedRatio * list.size).toInt().coerceIn(0, list.lastIndex)
                        if (idx != lastIdx) {
                            lastIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnScrubChange(list[idx], clampedRatio)
                        }
                    }

                    down.consume()
                    dispatchAt(down.position.y)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        dispatchAt(change.position.y)
                    }
                    latestOnScrubEnd()
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        entries.forEach { entry ->
            val isActive = entry.label == activeLabel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.label,
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) palette.primary else palette.textMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DrawerSearchAndOverflowRow(
    searchQuery: String,
    isSearchFocused: Boolean,
    searchFocusRequester: FocusRequester,
    overflowMenuExpanded: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    onOverflowExpandedChange: (Boolean) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (isSearchFocused) palette.cardSurfaceElevated else palette.cardSurfaceSubtle)
                .border(
                    width = if (isSearchFocused) 1.5.dp else 1.dp,
                    color = if (isSearchFocused) palette.primary else palette.borderSubtle,
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = if (isSearchFocused) palette.primary else palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_apps_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .onFocusChanged { onSearchFocusChanged(it.isFocused) }
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(palette.borderSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.cancel),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Box {
            IconButton(
                onClick = { onOverflowExpandedChange(true) },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(1.dp, palette.borderSubtle, CircleShape)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.more_options),
                    tint = palette.textPrimary
                )
            }

            DropdownMenu(
                expanded = overflowMenuExpanded,
                onDismissRequest = { onOverflowExpandedChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.new_folder)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder_add),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onCreateDrawerFolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.add_shortcut)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_shortcut),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onAddDrawerShortcut()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.add_contact)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onAddDrawerContact()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.create_contact)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onCreateContact()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onOpenSettings()
                    }
                )
                HorizontalDivider(color = palette.divider)
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.backup_layout)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_backup),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onBackupLayout()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.restore_layout)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_restore),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onRestoreLayout()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppShortcutSearchResultRow(
    shortcut: AvailableAppShortcutItem,
    parentAppIcon: ImageBitmap?,
    iconShape: IconShapeOption,
    onLaunch: () -> Unit,
    onPin: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onLaunch,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPin()
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp)) {
            if (shortcut.icon != null) {
                Image(
                    bitmap = shortcut.icon,
                    contentDescription = shortcut.label,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(containerShape)
                        .background(palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = shortcut.label,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (parentAppIcon != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.cardSurfaceElevated)
                        .border(1.dp, palette.borderStrong, CircleShape)
                        .padding(1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = parentAppIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = shortcut.appName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onPin,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = "Place ${shortcut.label}",
                tint = palette.primary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactSearchResultRow(
    contact: ContactInfo,
    iconShape: IconShapeOption,
    onOpen: () -> Unit,
    onDial: () -> Unit,
    onMessage: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatarIcon(
            displayName = contact.displayName,
            photo = contact.photo,
            size = 40.dp,
            iconShape = iconShape,
            showBadge = false
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!contact.primaryPhone.isNullOrBlank()) {
                Text(
                    text = contact.primaryPhone,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!contact.primaryPhone.isNullOrBlank()) {
            IconButton(
                onClick = onDial,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_call),
                    contentDescription = "Dial ${contact.displayName}",
                    tint = palette.secondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onMessage,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_message),
                    contentDescription = "Message ${contact.displayName}",
                    tint = palette.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun DraggableDrawerTile(
    payload: DragPayload,
    boundsKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val posHolder = remember(boundsKey) { DrawerTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)
    val latestDispose by rememberUpdatedState(onDisposeBounds)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)

    DisposableEffect(boundsKey) {
        onDispose { latestDispose() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.rootPosition = coords.positionInRoot()
                val bounds = coords.boundsInRoot()
                if (bounds != posHolder.lastBounds) {
                    posHolder.lastBounds = bounds
                    latestBoundsChanged(bounds)
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                        .border(2.dp, LocalLauncherPalette.current.secondary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .pointerInput(boundsKey) {
                var movedDistance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestStart(latestPayload, posHolder.rootPosition + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        movedDistance += dragAmount.getDistance()
                        latestDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
