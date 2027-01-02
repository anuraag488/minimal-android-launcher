package com.anu.launcher.feature.drawer
import com.anu.launcher.core.ui.guardHomeGesturesForScrollableWidget
import com.anu.launcher.core.runQuietly

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.feature.notifications.LocalNotificationWidgetBehavior
import com.anu.launcher.feature.home.LocalBuiltinWidgetBridge
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.rememberSurfaceCornerRadiusDp
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

/**
 * Embedded Home Screen App Drawer widget synced with global App Drawer settings
 * (sections, section order, Grid vs App Library view, Sort, Filter, inline Search & A–Z pad).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmbeddedAppDrawerWidgetCard(
    item: HomeItem.BuiltinWidget,
    hasContactsPermission: Boolean = false,
    isResizing: Boolean,
    cornerRadiusDp: Int,
    outerPaddingDp: Int,
    onLongPressCard: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationWidgetBehavior.current
    val baseBridge = LocalBuiltinWidgetBridge.current
    val dispatch = LocalLauncherDispatch.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val state = baseBridge.liveStateProvider()
    val bridge = remember(baseBridge, state) {
        if (state === baseBridge.launcherState) baseBridge else baseBridge.withLauncherState(state)
    }

    val drawerSurfaceOverride = LocalSurfaceColorOverrides.current.appDrawer
    val safeRadiusDp = rememberSurfaceCornerRadiusDp(LauncherSurfaceTarget.APP_DRAWER, cornerRadiusDp)
    val outerRadius = safeRadiusDp.dp
    val outerShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val padDp = outerPaddingDp.coerceIn(
        LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
        LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
    ).dp
    val sectionHeaderCornerRadius = (safeRadiusDp * 0.54f).roundToInt().dp
    val cardPalette = remember(palette, drawerSurfaceOverride) {
        palette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, drawerSurfaceOverride)
    }
    val drawerWidgetBlurred = LocalWallpaperBlurRenderState.current.isEnabled

    var searchQuery by remember(item.id) { mutableStateOf("") }
    var isSearchExpanded by remember(item.id) { mutableStateOf(false) }
    var isSearchFocused by remember(item.id) { mutableStateOf(false) }
    var selectedAzLetter by remember(item.id) { mutableStateOf<String?>(null) }
    var filterMode by remember(item.id) { mutableStateOf(DrawerFilterMode.ALL) }
    var overflowMenuExpanded by remember(item.id) { mutableStateOf(false) }
    var appShortcutSearchResults by remember(item.id) { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var contactSearchResults by remember(item.id) { mutableStateOf<List<ContactInfo>>(emptyList()) }
    val searchFocusRequester = remember(item.id) { FocusRequester() }
    var searchFocusTick by remember(item.id) { mutableIntStateOf(0) }
    LaunchedEffect(searchFocusTick) {
        if (searchFocusTick <= 0) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        runQuietly { searchFocusRequester.requestFocus() }
        keyboardController?.show()
    }
    val gridState = rememberLazyGridState()

    LaunchedEffect(
        searchQuery,
        state.settings.iconShape,
        state.settings.reshapeLegacyIcons,
        state.settings.normalizeIconSizes
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            appShortcutSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        appShortcutSearchResults = AppRepository.searchAppShortcuts(
            context = context.applicationContext,
            query = q,
            iconShape = state.settings.iconShape,
            reshapeLegacyIcons = state.settings.reshapeLegacyIcons,
            normalizeIconSizes = state.settings.normalizeIconSizes
        )
    }

    LaunchedEffect(
        searchQuery,
        hasContactsPermission,
        state.settings.iconShape
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty() || !hasContactsPermission) {
            contactSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        contactSearchResults = ContactsRepository.searchContacts(
            context = context.applicationContext,
            query = q,
            iconShape = state.settings.iconShape
        )
    }

    val clearSearchFocus: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        isSearchFocused = false
    }

    val latestState by rememberUpdatedState(state)
    val canResetOnBack: () -> Boolean = {
        searchQuery.isNotEmpty() ||
            isSearchExpanded ||
            selectedAzLetter != null ||
            filterMode != DrawerFilterMode.ALL ||
            latestState.settings.drawerSortMode != DrawerSortMode.SMART
    }
    val resetOnBack: () -> Unit = {
        clearSearchFocus()
        searchQuery = ""
        isSearchExpanded = false
        selectedAzLetter = null
        filterMode = DrawerFilterMode.ALL
        if (latestState.settings.drawerSortMode != DrawerSortMode.SMART) {
            dispatch(LauncherCommand.SetDrawerSortMode(DrawerSortMode.SMART))
        }
        scope.launch { gridState.scrollToItem(0) }
    }

    DisposableEffect(item.id, gridState, scope, behavior.onRegisterScrollController, behavior.onUnregisterScrollController) {
        behavior.onRegisterScrollController?.invoke(
            item.id,
            { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 },
            { scope.launch { gridState.animateScrollToItem(0) } }
        )
        onDispose { behavior.onUnregisterScrollController?.invoke(item.id) }
    }
    DisposableEffect(item.id, behavior.onRegisterBackHandler, behavior.onUnregisterBackHandler) {
        behavior.onRegisterBackHandler?.invoke(item.id, canResetOnBack, resetOnBack)
        onDispose { behavior.onUnregisterBackHandler?.invoke(item.id) }
    }

    val personalApps = remember(bridge.allApps) {
        bridge.allApps.filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
    }
    val deviceProfiles = LocalProfileContext.current.profiles
    val isPrivateSpaceUnlocked = remember(deviceProfiles) {
        deviceProfiles.any { it.type == AppProfileType.PRIVATE && !it.isQuietMode }
    }
    val effectiveApps = remember(personalApps, bridge.allApps, searchQuery, isPrivateSpaceUnlocked) {
        if (searchQuery.isNotBlank()) {
            bridge.allApps.filter { app ->
                !app.isProfilePaused &&
                    (app.profileType != AppProfileType.PRIVATE || isPrivateSpaceUnlocked)
            }
        } else {
            personalApps
        }
    }
    val cols = state.settings.drawerColumns.coerceIn(3, 6)
    val catalog = rememberAppDrawerCatalog(
        state = state,
        effectiveApps = effectiveApps,
        allApps = bridge.allApps,
        appsByKey = bridge.appsByKey,
        appShortcutSearchResults = appShortcutSearchResults,
        contactSearchResults = contactSearchResults,
        hasContactsPermission = hasContactsPermission,
        searchQuery = searchQuery,
        selectedAzLetter = selectedAzLetter,
        filterMode = filterMode,
        sortMode = state.settings.drawerSortMode,
        isWorkTabBrowsing = false,
        refreshKey = 0,
        columns = cols
    )

    val launchTile: (DrawerTile) -> Unit = { tile ->
        clearSearchFocus()
        when (tile) {
            is DrawerTile.AppTile -> bridge.onLaunchApp(tile.app)
            is DrawerTile.ShortcutTile -> bridge.onLaunchShortcut(tile.shortcut)
            is DrawerTile.ContactTile -> bridge.onOpenContact(tile.contact)
            is DrawerTile.FolderTile -> bridge.onOpenFolder(tile.folder, null)
        }
    }

    val onSearchSubmit: () -> Unit = {
        clearSearchFocus()
        when (filterMode) {
            DrawerFilterMode.FOLDERS -> catalog.filteredFolders.firstOrNull()?.let { bridge.onOpenFolder(it, null) }
            DrawerFilterMode.ADDED -> catalog.filteredAddedTiles.firstOrNull()?.let(launchTile)
            DrawerFilterMode.HIDDEN -> Unit
            DrawerFilterMode.ALL -> when {
                catalog.searchMatchingTiles.isNotEmpty() -> launchTile(catalog.searchMatchingTiles.first())
                catalog.searchMatchingFolders.isNotEmpty() -> bridge.onOpenFolder(catalog.searchMatchingFolders.first(), null)
                catalog.visibleAppShortcuts.isNotEmpty() -> dispatch(LauncherCommand.LaunchAvailableShortcut(catalog.visibleAppShortcuts.first()))
                catalog.visibleContacts.isNotEmpty() -> bridge.onOpenContact(catalog.visibleContacts.first().toCachedContact())
            }
        }
    }

    val showMenuBar = !state.settings.hideAppDrawerWidgetMenuBar
    val isBottomSearch = state.settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM

    ProvideSurfaceTextScale(LauncherSurfaceTarget.APP_DRAWER) {
    com.anu.launcher.ui.theme.ProvideSurfacePalette(cardPalette) {
    CompositionLocalProvider(
        LocalParentHasWallpaperBlur provides drawerWidgetBlurred
    ) {
        @Composable
        fun EmbeddedControlBar(isAtTop: Boolean) {
            DrawerSearchAndOverflowRow(
                barTokens = state.settings.drawerBarTokens,
                barIconSizePercent = state.settings.drawerBarIconSizePercent,
                onCustomizeDrawerBar = { dispatch(LauncherCommand.OpenDrawerBarEditor) },
                onCloseDrawer = {
                    clearSearchFocus()
                    searchQuery = ""
                    isSearchExpanded = false
                    selectedAzLetter = null
                },
                onExecuteLauncherAction = { act ->
                    clearSearchFocus()
                    dispatch(LauncherCommand.ExecuteLauncherAction(act))
                },
                onOpenNotificationHistory = {
                    clearSearchFocus()
                    dispatch(LauncherCommand.OpenNotificationHistory)
                },
                searchQuery = searchQuery,
                isSearchExpanded = isSearchExpanded,
                onExpandSearch = {
                    isSearchExpanded = true
                    searchFocusTick++
                },
                onCollapseSearch = {
                    clearSearchFocus()
                    searchQuery = ""
                    isSearchExpanded = false
                },
                isSearchFocused = isSearchFocused,
                searchFocusRequester = searchFocusRequester,
                overflowMenuExpanded = overflowMenuExpanded,
                onSearchQueryChange = { q ->
                    searchQuery = q
                    if (q.isNotBlank()) selectedAzLetter = null
                },
                onSearchFocusChanged = { isSearchFocused = it },
                onClearSearchFocus = clearSearchFocus,
                onSearchSubmit = onSearchSubmit,
                azPadRowsProvider = catalog.azPadRowsProvider,
                activeAzLetter = selectedAzLetter,
                onSelectAzLetter = { letter ->
                    clearSearchFocus()
                    searchQuery = ""
                    selectedAzLetter = letter
                    scope.launch { gridState.scrollToItem(0) }
                },
                onUpdateAzPadOverlay = { overlay ->
                    if (overlay != null) clearSearchFocus()
                    dispatch(LauncherCommand.UpdateAzPadOverlay(overlay))
                },
                filterMode = filterMode,
                foldersCount = catalog.totalFoldersCount,
                addedItemsCount = catalog.totalAddedCount,
                hiddenItemsCount = catalog.totalHiddenCount,
                onSelectFilterMode = { mode ->
                    if (mode == DrawerFilterMode.HIDDEN) {
                        clearSearchFocus()
                        dispatch(LauncherCommand.OpenDrawer(filterMode = DrawerFilterMode.HIDDEN))
                    } else {
                        filterMode = mode
                        if (mode != DrawerFilterMode.ALL) selectedAzLetter = null
                        scope.launch { gridState.scrollToItem(0) }
                    }
                },
                sortMode = state.settings.drawerSortMode,
                onSelectSortMode = { mode -> dispatch(LauncherCommand.SetDrawerSortMode(mode)) },
                isAtTop = isAtTop,
                onOverflowExpandedChange = { expanded ->
                    if (expanded) clearSearchFocus()
                    overflowMenuExpanded = expanded
                },
                onCreateDrawerFolder = { dispatch(LauncherCommand.OpenCreateDrawerFolder) },
                isEditLocked = state.settings.lockLayoutEditing,
                hasReorderablePinnedItems = catalog.hasReorderableFavourites,
                onReorderPinnedItems = { dispatch(LauncherCommand.OpenReorderFavourites) },
                onAddDrawerShortcut = { dispatch(LauncherCommand.OpenAddDrawerShortcut) },
                onAddDrawerContact = { dispatch(LauncherCommand.OpenAddDrawerContact) },
                onCreateContact = { dispatch(LauncherCommand.RequestCreateContact) },
                drawerViewType = state.settings.drawerViewType,
                onSelectViewType = { viewType -> dispatch(LauncherCommand.SetDrawerViewType(viewType)) },
                onOpenDrawerSections = { dispatch(LauncherCommand.OpenSettings(LauncherSettingsSection.APP_DRAWER)) },
                onOpenSettings = { dispatch(LauncherCommand.OpenSettings()) },
                onBackupLayout = { dispatch(LauncherCommand.RequestBackupLayout) },
                onRestoreLayout = { dispatch(LauncherCommand.RequestRestoreLayout) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padDp)
                .wallpaperBlurBackdrop(
                    shape = outerShape,
                    enabled = true,
                    ignoreParentBlur = true
                )
                .frostedGlassSurface(
                    palette = cardPalette,
                    shape = outerShape,
                    surfaceColor = cardPalette.drawerBackground,
                    borderWidth = if (
                        drawerSurfaceOverride.borderOpacityPercent != 0 &&
                        (behavior.showWidgetBorders || drawerSurfaceOverride.border != null || (drawerSurfaceOverride.borderOpacityPercent ?: 0) > 0)
                    ) 1.dp else 0.dp,
                    elevatedSheen = false
                )
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = onLongPressCard
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (showMenuBar && !isBottomSearch) {
                EmbeddedControlBar(isAtTop = true)
                Spacer(modifier = Modifier.height(6.dp))
            }

            val embDensity = LocalDensity.current
            val embScreenConfig = LocalConfiguration.current
            var embGridWidthPx by remember(item.id) { mutableIntStateOf(0) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { if (it.width > 0 && it.width != embGridWidthPx) embGridWidthPx = it.width }
            ) {
                val embGridWidthDp = if (embGridWidthPx > 0) {
                    with(embDensity) { embGridWidthPx.toDp() }
                } else {
                    (embScreenConfig.screenWidthDp.dp - 32.dp).coerceAtLeast(220.dp)
                }
                val metrics = computeDrawerGridMetrics(embGridWidthDp, cols, state.settings)
                val embGridCtx = DrawerGridRenderContext(
                    state = state,
                    appsByKey = bridge.appsByKey,
                    appIconByPackage = bridge.appIconByPackage,
                    shortcutIcons = bridge.shortcutIcons,
                    cachedContactPhotos = bridge.cachedContactPhotos,
                    iconSize = metrics.iconSize,
                    tilePadding = metrics.tilePadding,
                    labelGap = metrics.labelGap,
                    iconShape = state.settings.iconShape,
                    boundsNamespace = "${item.id}:",
                    appLibraryLabelGap = 4.dp,
                    isFolderMergeHighlighted = { fid -> bridge.getHoveredFolderId() == fid },
                    onRegisterBounds = { bKey, fid, rect ->
                        if (fid != null) bridge.onRegisterFolderBounds(bKey, fid, rect)
                    },
                    onUnregisterBounds = { bKey, fid ->
                        if (fid != null) bridge.onUnregisterFolderBounds(bKey)
                    },
                    onLaunchApp = { app -> bridge.onLaunchApp(app) },
                    onLaunchPinnedShortcut = { sc -> bridge.onLaunchShortcut(sc) },
                    onOpenContact = { c -> bridge.onOpenContact(c) },
                    onFolderClick = { folder, rect -> bridge.onOpenFolder(folder, rect) },
                    onStartDrag = { payload, startPos ->
                        clearSearchFocus()
                        bridge.onStartDrag?.invoke(payload, startPos)
                    },
                    onEndDrag = { short -> bridge.onEndDrag?.invoke(short) },
                    clearSearchFocus = clearSearchFocus
                )

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(cols),
                    userScrollEnabled = !isResizing,
                    modifier = Modifier
                        .fillMaxSize()
                        .guardHomeGesturesForScrollableWidget(
                            canScrollBackward = { gridState.canScrollBackward },
                            canScrollForward = { gridState.canScrollForward }
                        ),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(metrics.vSpacing),
                    horizontalArrangement = Arrangement.spacedBy(metrics.hSpacing)
                ) {
                    appDrawerGridContent(
                        cols = cols,
                        filterMode = filterMode,
                        catalog = catalog,
                        gridCtx = embGridCtx,
                        palette = cardPalette,
                        sectionHeaderCornerRadius = sectionHeaderCornerRadius,
                        compact = true,
                        keyNamespace = "emb_",
                        showContactsPermissionBanner = !hasContactsPermission,
                        showEmptySearchNotice = true,
                        showEmptySectionsNotice = false,
                        onSelectFilterMode = { filterMode = it },
                        onSelectSortMode = { dispatch(LauncherCommand.SetDrawerSortMode(it)) },
                        onSelectAzLetter = { selectedAzLetter = it },
                        onClearUsageSuggestions = { dispatch(LauncherCommand.ClearUsageSuggestions) },
                        onLaunchAvailableShortcut = { dispatch(LauncherCommand.LaunchAvailableShortcut(it)) },
                        onPinAvailableShortcut = { dispatch(LauncherCommand.PinAvailableShortcut(it)) },
                        onDialContact = { dispatch(LauncherCommand.DialContact(it)) },
                        onMessageContact = { dispatch(LauncherCommand.MessageContact(it)) },
                        onLongClickSearchContact = { dispatch(LauncherCommand.LongPressSearchContact(it)) },
                        onRequestContactsPermission = { dispatch(LauncherCommand.RequestContactsPermission) },
                        onStartSearchItemDrag = { payload, startPos -> clearSearchFocus(); bridge.onStartDrag?.invoke(payload, startPos) },
                        haptic = haptic
                    )
                }
            }

            if (showMenuBar && isBottomSearch) {
                HorizontalDivider(
                    color = cardPalette.divider,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )
                EmbeddedControlBar(isAtTop = false)
            }
        }
    }
    }
    }
}

