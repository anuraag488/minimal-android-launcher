package com.anu.launcher.feature.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.AppRepository
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.core.ui.BoundaryOverscrollTracker
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.core.ui.LocalOnLaunchContactDynamicAction
import com.anu.launcher.core.ui.rememberBoundaryOverscrollConnection
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration

@Composable
fun AppDrawerOverlay(
    state: LauncherState,
    data: AppDrawerOverlayData,
    drag: AppDrawerOverlayDragState,
    actions: AppDrawerOverlayActions
) {
    val basePalette = LocalLauncherPalette.current
    val drawerSurfaceOverride = LocalSurfaceColorOverrides.current.appDrawer
    val palette = remember(basePalette, drawerSurfaceOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, drawerSurfaceOverride)
    }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val searchFocusRequester = remember { FocusRequester() }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var isBuiltInKeyboardVisible by remember { mutableStateOf(false) }
    var activeKeyboardModeOverride by remember { mutableStateOf<DrawerKeyboardMode?>(null) }
    var systemKeyboardRequestTick by remember { mutableIntStateOf(0) }
    var activeAzPadOverlay by remember { mutableStateOf<ActiveAzPadOverlayState?>(null) }
    val activeAzPadHoveredLabel = remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.settings.drawerKeyboardMode) {
        activeKeyboardModeOverride = null
        if (state.settings.drawerKeyboardMode == DrawerKeyboardMode.SYSTEM) {
            isBuiltInKeyboardVisible = false
        }
    }
    val effectiveKeyboardMode = activeKeyboardModeOverride ?: state.settings.drawerKeyboardMode
    val useBuiltInKeyboard = effectiveKeyboardMode != DrawerKeyboardMode.SYSTEM

    val clearSearchFocus: () -> Unit = {
        activeKeyboardModeOverride = null
        keyboardController?.hide()
        focusManager.clearFocus()
        isBuiltInKeyboardVisible = false
        isSearchFocused = false
    }

    val collapseSearch: () -> Unit = {
        clearSearchFocus()
        if (data.searchQuery.isNotEmpty()) actions.onSearchQueryChange("")
        isSearchExpanded = false
    }

    val activateBuiltInKeyboard: () -> Unit = {
        isSearchExpanded = true
        keyboardController?.hide()
        focusManager.clearFocus()
        isBuiltInKeyboardVisible = true
        isSearchFocused = true
    }

    val requestSystemKeyboard: () -> Unit = {
        isSearchExpanded = true
        isSearchFocused = false
        isBuiltInKeyboardVisible = false
        systemKeyboardRequestTick++
    }

    val expandSearch: () -> Unit = {
        if (useBuiltInKeyboard) {
            activateBuiltInKeyboard()
        } else {
            requestSystemKeyboard()
        }
    }

    val switchKeyboardMode: (DrawerKeyboardMode) -> Unit = { nextMode ->
        if (nextMode == DrawerKeyboardMode.SYSTEM) {
            activeKeyboardModeOverride = DrawerKeyboardMode.SYSTEM
            requestSystemKeyboard()
        } else {
            val resolvedNext = if (
                activeKeyboardModeOverride == DrawerKeyboardMode.SYSTEM &&
                state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM
            ) {
                state.settings.drawerKeyboardMode
            } else {
                nextMode
            }
            activeKeyboardModeOverride = if (resolvedNext == state.settings.drawerKeyboardMode) null else resolvedNext
            activateBuiltInKeyboard()
        }
    }

    LaunchedEffect(systemKeyboardRequestTick) {
        if (systemKeyboardRequestTick <= 0 || useBuiltInKeyboard) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        for (attempt in 0 until 4) {
            val ok = runCatching {
                searchFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            withFrameNanos { }
            if (ok && isSearchFocused) break
            if (attempt < 3) withFrameNanos { }
        }
        keyboardController?.show()
    }

    LaunchedEffect(data.autoFocusSearch, useBuiltInKeyboard) {
        if (data.autoFocusSearch) {
            if (useBuiltInKeyboard) {
                activateBuiltInKeyboard()
            } else {
                requestSystemKeyboard()
            }
            actions.onSearchAutoFocusConsumed()
        }
    }

    val cols = state.settings.drawerColumns.coerceIn(3, 6)
    DisposableEffect(gridState, scope, cols, actions.onRegisterScrollController, actions.onUnregisterScrollController) {
        actions.onRegisterScrollController?.invoke(
            { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 },
            { scope.launch { gridState.animateScrollToItem(0) } }
        )
        onDispose { actions.onUnregisterScrollController?.invoke() }
    }
    DisposableEffect(actions.onRegisterSearchOverlayCloser, actions.onUnregisterSearchOverlayCloser) {
        actions.onRegisterSearchOverlayCloser?.invoke(
            { isBuiltInKeyboardVisible || activeAzPadOverlay != null || isSearchExpanded },
            {
                when {
                    activeAzPadOverlay != null -> {
                        activeAzPadHoveredLabel.value = null
                        activeAzPadOverlay = null
                    }
                    isBuiltInKeyboardVisible -> {
                        clearSearchFocus()
                        if (data.searchQuery.isEmpty()) isSearchExpanded = false
                    }
                    isSearchExpanded -> collapseSearch()
                }
            }
        )
        onDispose { actions.onUnregisterSearchOverlayCloser?.invoke() }
    }

    val profileCtx = LocalProfileContext.current
    val deviceProfiles = profileCtx.profiles
    val onToggleProfileQuietMode = profileCtx.onToggleQuietMode
    val onOpenPrivateSpaceSettings = profileCtx.onOpenPrivateSpaceSettings
    val onLongPressProfileApp = profileCtx.onLongPressProfileApp
    val workProfile = remember(deviceProfiles) { deviceProfiles.firstOrNull { it.type == AppProfileType.WORK } }
    val privateProfile = remember(deviceProfiles) { deviceProfiles.firstOrNull { it.type == AppProfileType.PRIVATE } }
    val personalApps = remember(data.allApps) {
        data.allApps.filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
    }
    val workApps = remember(data.allApps) {
        data.allApps.filter { it.profileType == AppProfileType.WORK }
    }
    val privateApps = remember(data.allApps, privateProfile) {
        if (privateProfile != null && !privateProfile.isQuietMode) {
            data.allApps.filter { it.profileType == AppProfileType.PRIVATE }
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
    val effectiveApps = remember(personalApps, workApps, privateApps, hasWorkProfile, selectedProfileTab, data.searchQuery) {
        when {
            data.searchQuery.isNotBlank() -> personalApps + workApps.filterNot { it.isProfilePaused } + privateApps
            hasWorkProfile && selectedProfileTab == DrawerProfileTab.WORK -> workApps
            else -> personalApps
        }
    }
    val showPrivateSpaceCard = remember(
        privateProfile,
        state.settings.hidePrivateSpaceInDrawer,
        data.filterMode,
        data.selectedAzLetter,
        selectedProfileTab,
        data.searchQuery
    ) {
        val pp = privateProfile ?: return@remember false
        if (data.filterMode != DrawerFilterMode.ALL || data.selectedAzLetter != null || selectedProfileTab != DrawerProfileTab.PERSONAL) {
            return@remember false
        }
        val q = data.searchQuery.trim()
        if (q.isNotEmpty()) {
            "private space".contains(q, ignoreCase = true) || q.equals("private", ignoreCase = true)
        } else {
            !state.settings.hidePrivateSpaceInDrawer && !pp.isEntryPointHidden
        }
    }
    val appIconByPackage = remember(data.allApps) {
        AppRepository.buildAppIconByPackageMap(data.allApps)
    }

    val isWorkTabBrowsing = hasWorkProfile &&
        selectedProfileTab == DrawerProfileTab.WORK &&
        data.searchQuery.isBlank() &&
        data.filterMode == DrawerFilterMode.ALL

    val catalog = rememberAppDrawerCatalog(
        state = state,
        effectiveApps = effectiveApps,
        allApps = data.allApps,
        appsByKey = data.appsByKey,
        appShortcutSearchResults = data.appShortcutSearchResults,
        contactSearchResults = data.contactSearchResults,
        hasContactsPermission = data.hasContactsPermission,
        searchQuery = data.searchQuery,
        selectedAzLetter = data.selectedAzLetter,
        filterMode = data.filterMode,
        sortMode = state.settings.drawerSortMode,
        isWorkTabBrowsing = isWorkTabBrowsing,
        refreshKey = data.refreshKey,
        columns = cols
    )

    val isAnyDragActive = drag.isDraggingOverHome ||
        drag.isDraggingInOverlay ||
        drag.draggedAppKey != null ||
        drag.draggedShortcutId != null ||
        drag.draggedContactLookupKey != null

    val topResultLabel = when (data.filterMode) {
        DrawerFilterMode.FOLDERS -> catalog.filteredFolders.firstOrNull()?.name
        DrawerFilterMode.ADDED -> catalog.filteredAddedTiles.firstOrNull()?.sortLabel
        DrawerFilterMode.HIDDEN -> catalog.filteredHiddenTiles.firstOrNull()?.sortLabel
            ?: catalog.filteredHiddenFolders.firstOrNull()?.name
        DrawerFilterMode.ALL -> when {
            catalog.searchMatchingTiles.isNotEmpty() -> catalog.searchMatchingTiles.first().sortLabel
            catalog.searchMatchingFolders.isNotEmpty() -> catalog.searchMatchingFolders.first().name
            catalog.visibleAppShortcuts.isNotEmpty() -> catalog.visibleAppShortcuts.first().label
            catalog.visibleContacts.isNotEmpty() -> catalog.visibleContacts.first().displayName
            else -> null
        }
    }

    val onSearchSubmit: () -> Unit = {
        clearSearchFocus()
        fun launchTile(tile: DrawerTile) {
            when (tile) {
                is DrawerTile.AppTile -> actions.onLaunchApp(tile.app)
                is DrawerTile.ShortcutTile -> actions.onLaunchPinnedShortcut(tile.shortcut)
                is DrawerTile.ContactTile -> actions.onOpenContact(tile.contact)
                is DrawerTile.FolderTile -> actions.onFolderClick(tile.folder)
            }
        }
        when (data.filterMode) {
            DrawerFilterMode.FOLDERS -> catalog.filteredFolders.firstOrNull()?.let(actions.onFolderClick)
            DrawerFilterMode.ADDED -> catalog.filteredAddedTiles.firstOrNull()?.let(::launchTile)
            DrawerFilterMode.HIDDEN -> {
                catalog.filteredHiddenTiles.firstOrNull()?.let(::launchTile)
                    ?: catalog.filteredHiddenFolders.firstOrNull()?.let(actions.onFolderClick)
            }
            DrawerFilterMode.ALL -> {
                when {
                    catalog.searchMatchingTiles.isNotEmpty() -> launchTile(catalog.searchMatchingTiles.first())
                    catalog.searchMatchingFolders.isNotEmpty() -> actions.onFolderClick(catalog.searchMatchingFolders.first())
                    catalog.visibleAppShortcuts.isNotEmpty() -> actions.onLaunchAvailableShortcut(catalog.visibleAppShortcuts.first())
                    catalog.visibleContacts.isNotEmpty() -> actions.onOpenContact(catalog.visibleContacts.first().toCachedContact())
                }
            }
        }
    }

    val oneHandedEnabled = state.settings.drawerOneHandedEnabled
    val oneHandedExpandOnScroll = state.settings.drawerOneHandedExpandOnScroll
    val oneHandedBaseFraction = state.settings.drawerOneHandedHeightPercent.coerceIn(
        DrawerLayoutConfig.MIN_ONE_HANDED_HEIGHT_PERCENT,
        DrawerLayoutConfig.MAX_ONE_HANDED_HEIGHT_PERCENT
    ) / 100f
    val oneHandedSheetState = rememberOneHandedDrawerSheetState(
        oneHandedEnabled = oneHandedEnabled,
        scope = scope
    )
    val forceFullHeight = !oneHandedEnabled ||
        drag.isDraggingInOverlay ||
        isSearchFocused ||
        isBuiltInKeyboardVisible

    val latestForceFullHeight by rememberUpdatedState(forceFullHeight)
    val latestExpandOnScroll by rememberUpdatedState(oneHandedExpandOnScroll)
    val latestSwipeCloseEnabled by rememberUpdatedState(state.settings.drawerSwipeDownToClose)
    val latestAnyDragActive by rememberUpdatedState(isAnyDragActive)

    val transitions = LocalLauncherTransitions.current
    val swipeDownToCloseEnabled = state.settings.drawerSwipeDownToClose
    val closeDragThresholdPx = with(density) { 72.dp.toPx() }
    val closeFlingThresholdPx = with(density) { 420.dp.toPx() }
    val boundaryTracker = remember { BoundaryOverscrollTracker() }
    val boundarySwipeConnection = rememberBoundaryOverscrollConnection(
        tracker = boundaryTracker,
        enableDown = (swipeDownToCloseEnabled || (oneHandedEnabled && oneHandedSheetState.isExpanded)) && !isAnyDragActive,
        enableUp = false,
        dragThresholdPx = closeDragThresholdPx,
        flingThresholdPx = closeFlingThresholdPx,
        isAtTop = {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        },
        isAtBottom = { false },
        onSwipeDown = {
            if (oneHandedSheetState.oneHandedEnabled && oneHandedSheetState.isExpanded) {
                clearSearchFocus()
                oneHandedSheetState.isExpanded = false
            } else if (latestSwipeCloseEnabled) {
                clearSearchFocus()
                actions.onClose()
            }
        },
        onSwipeUp = {}
    )
    val oneHandedScrollExpandConnection = remember(oneHandedSheetState, gridState) {
        oneHandedSheetState.createScrollExpandConnection(
            gridState = gridState,
            expandOnScrollProvider = { latestExpandOnScroll },
            anyDragActiveProvider = { latestAnyDragActive },
            forceFullHeightProvider = { latestForceFullHeight }
        )
    }

    val isBottomSearch = state.settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM
    val sectionHeaderCornerRadius = (
        state.settings.cardCornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        ) * 0.54f
        ).roundToInt().dp

    val parentLaunchContactDynamicAction = LocalOnLaunchContactDynamicAction.current
    val latestClearSearchFocus by rememberUpdatedState(clearSearchFocus)
    val latestParentLaunchDynamic by rememberUpdatedState(parentLaunchContactDynamicAction)
    val drawerLaunchContactDynamicAction: ((com.anu.launcher.model.CachedContact, ContactDynamicAction) -> Unit)? =
        remember(parentLaunchContactDynamicAction != null) {
            if (parentLaunchContactDynamicAction != null) {
                { contact, action ->
                    latestClearSearchFocus()
                    latestParentLaunchDynamic?.invoke(contact, action)
                }
            } else {
                null
            }
        }

    val sheetHasWallpaperBlur = LocalParentHasWallpaperBlur.current ||
        LocalWallpaperBlurRenderState.current.isEnabled

    val drawerDragAlphaState = animateFloatAsState(
        targetValue = if (drag.isDraggingOverHome) 0f else 1f,
        animationSpec = transitions.effectsSpec(0.70f),
        label = "drawer_drag_fade"
    )
    val defaultOneHandedCornerDp = LocalLauncherCornerRadiusDp.current.coerceIn(0, 32)
    val sheetCornerDp = drawerSurfaceOverride.cornerRadiusDp?.coerceIn(0, 32)
        ?: if (oneHandedEnabled) defaultOneHandedCornerDp else 0
    val sheetShape = remember(sheetCornerDp) {
        if (sheetCornerDp > 0) {
            RoundedCornerShape(topStart = sheetCornerDp.dp, topEnd = sheetCornerDp.dp)
        } else {
            RoundedCornerShape(0.dp)
        }
    }
    val drawerHasExplicitBorder = drawerSurfaceOverride.border != null ||
        (drawerSurfaceOverride.borderOpacityPercent ?: 0) > 0
    val drawSheetTopRim = drawerSurfaceOverride.borderOpacityPercent != 0 &&
        (drawerHasExplicitBorder || oneHandedEnabled)
    val sheetTopRimColor = if (palette.isTransparentTheme) palette.glassRimTop else palette.borderSubtle

    val screenConfig = LocalConfiguration.current
    var rootHeightPx by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = drawerDragAlphaState.value }
            .statusBarsPadding()
            .imePadding()
            .onSizeChanged { if (it.height > 0 && it.height != rootHeightPx) rootHeightPx = it.height }
    ) {
        val availableHeightPx = if (rootHeightPx > 0) {
            rootHeightPx.toFloat()
        } else {
            with(density) { screenConfig.screenHeightDp.dp.toPx().coerceAtLeast(1f) }
        }
        val collapsedTopPx = if (oneHandedEnabled) {
            (availableHeightPx * (1f - oneHandedBaseFraction)).coerceAtLeast(0f)
        } else {
            0f
        }
        oneHandedSheetState.collapsedTopPx = collapsedTopPx

        // Layer 1: Draw-phase-only dimmed backdrop above the one-handed sheet (0 recompositions)
        if (oneHandedEnabled && !drag.isDraggingInOverlay) {
            OneHandedDrawerBackdropScrim(
                sheetState = oneHandedSheetState,
                forceFullHeight = forceFullHeight,
                scrimColor = palette.scrimOverlayLight,
                onDismiss = {
                    clearSearchFocus()
                    actions.onClose()
                }
            )
        }

        // Layer 2: Fixed full-size blur + glass backdrop clipped at sheetTopPx in Draw phase
        OneHandedDrawerBackdropSurface(
            sheetState = oneHandedSheetState,
            forceFullHeight = forceFullHeight,
            collapsedTopPx = collapsedTopPx,
            sheetCornerDp = sheetCornerDp,
            sheetShape = sheetShape,
            palette = palette,
            drawerHasExplicitBorder = drawerHasExplicitBorder,
            drawSheetTopRim = drawSheetTopRim,
            sheetTopRimColor = sheetTopRimColor,
            onRegisterTopY = actions.onRegisterTopY
        )

        // Layer 3: Drawer content — upper area moves via Placement-only offset; bottom bar stays pinned
        val extraCollapsedBottomPadDp = if (oneHandedEnabled && !oneHandedSheetState.isExpanded && !forceFullHeight) {
            with(density) { collapsedTopPx.toDp() }
        } else {
            0.dp
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.APP_DRAWER) {
            com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
            CompositionLocalProvider(
                LocalParentHasWallpaperBlur provides sheetHasWallpaperBlur,
                LocalOnLaunchContactDynamicAction provides drawerLaunchContactDynamicAction
            ) {
                val drawerDispatch = LocalLauncherDispatch.current
                @Composable
                fun DrawerControlBar(isAtTop: Boolean) {
                    DrawerSearchAndOverflowRow(
                        barTokens = state.settings.drawerBarTokens,
                        barIconSizePercent = state.settings.drawerBarIconSizePercent,
                        onCustomizeDrawerBar = { drawerDispatch(LauncherCommand.OpenDrawerBarEditor) },
                        onCloseDrawer = {
                            clearSearchFocus()
                            actions.onClose()
                        },
                        onExecuteLauncherAction = { act ->
                            clearSearchFocus()
                            drawerDispatch(LauncherCommand.ExecuteLauncherAction(act))
                        },
                        onOpenNotificationHistory = {
                            clearSearchFocus()
                            drawerDispatch(LauncherCommand.OpenNotificationHistory)
                        },
                        searchQuery = data.searchQuery,
                        isSearchExpanded = isSearchExpanded,
                        onExpandSearch = expandSearch,
                        onCollapseSearch = collapseSearch,
                        isSearchFocused = isSearchFocused,
                        searchFocusRequester = searchFocusRequester,
                        overflowMenuExpanded = overflowMenuExpanded,
                        onSearchQueryChange = { q -> actions.onSearchQueryChange(q) },
                        onSearchFocusChanged = { focused -> isSearchFocused = focused },
                        onClearSearchFocus = clearSearchFocus,
                        useBuiltInKeyboard = useBuiltInKeyboard,
                        activeKeyboardMode = effectiveKeyboardMode,
                        isBuiltInKeyboardOpen = isBuiltInKeyboardVisible,
                        canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
                        onActivateBuiltInKeyboard = activateBuiltInKeyboard,
                        onSwitchBuiltInKeyboardMode = switchKeyboardMode,
                        onSearchSubmit = onSearchSubmit,
                        azPadRowsProvider = catalog.azPadRowsProvider,
                        activeAzLetter = data.selectedAzLetter,
                        onSelectAzLetter = { letter ->
                            clearSearchFocus()
                            if (data.searchQuery.isNotEmpty()) actions.onSearchQueryChange("")
                            actions.onSelectAzLetter(letter)
                            scope.launch { gridState.scrollToItem(0) }
                        },
                        onUpdateAzPadOverlay = { overlay ->
                            if (overlay != null) {
                                clearSearchFocus()
                            }
                            activeAzPadHoveredLabel.value = overlay?.hoveredLabel
                            val nextCore = overlay?.copy(hoveredLabel = null)
                            val curCore = activeAzPadOverlay
                            if (
                                nextCore == null ||
                                curCore == null ||
                                curCore.rows !== nextCore.rows ||
                                curCore.activeAzLetter != nextCore.activeAzLetter ||
                                curCore.anchorButtonRect != nextCore.anchorButtonRect ||
                                curCore.boundsHolder !== nextCore.boundsHolder
                            ) {
                                activeAzPadOverlay = nextCore
                            }
                        },
                        filterMode = data.filterMode,
                        foldersCount = catalog.totalFoldersCount,
                        addedItemsCount = catalog.totalAddedCount,
                        hiddenItemsCount = catalog.totalHiddenCount,
                        onSelectFilterMode = { mode -> actions.onSelectFilterMode(mode) },
                        sortMode = state.settings.drawerSortMode,
                        onSelectSortMode = { mode -> actions.onSelectSortMode(mode) },
                        isAtTop = isAtTop,
                        onOverflowExpandedChange = { expanded ->
                            if (expanded) keyboardController?.hide()
                            overflowMenuExpanded = expanded
                        },
                        onCreateDrawerFolder = actions.onCreateFolder,
                        isEditLocked = state.settings.lockLayoutEditing,
                        hasReorderablePinnedItems = catalog.hasReorderableFavourites,
                        onReorderPinnedItems = actions.onReorderFavourites,
                        onAddDrawerShortcut = actions.onAddShortcut,
                        onAddDrawerContact = actions.onAddContact,
                        onCreateContact = actions.onCreateContact,
                        drawerViewType = state.settings.drawerViewType,
                        onSelectViewType = actions.onSelectViewType,
                        onOpenDrawerSections = actions.onOpenDrawerSections,
                        onOpenSettings = actions.onOpenSettings,
                        onBackupLayout = actions.onBackupLayout,
                        onRestoreLayout = actions.onRestoreLayout
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, oneHandedSheetState.currentTopPx(forceFullHeight).roundToInt()) }
                        .clickable(
                            enabled = !drag.isDraggingOverHome,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                if (oneHandedEnabled && !drag.isDraggingInOverlay) {
                    OneHandedDrawerDragHandle(
                        sheetState = oneHandedSheetState,
                        collapsedTopPx = collapsedTopPx,
                        forceFullHeight = forceFullHeight,
                        swipeCloseEnabled = swipeDownToCloseEnabled,
                        onClearSearchFocus = clearSearchFocus,
                        onClose = actions.onClose
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (drag.isDraggingInOverlay) {
                    val isHoveringHomeStrip = drag.hoverTarget == HoverTarget.TopHomeDropZone
                    val dropStripCornerDp = LocalLauncherCornerRadiusDp.current.coerceIn(0, 25)
                    val dropStripShape = remember(dropStripCornerDp) { RoundedCornerShape(dropStripCornerDp.dp) }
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
                } else if (!isBottomSearch) {
                    DrawerControlBar(isAtTop = true)
                    if (catalog.isSearching && topResultLabel != null) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (useBuiltInKeyboard) "Tap Go to open $topResultLabel" else "Tap Search on keyboard to open $topResultLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                } else if (catalog.isSearching && topResultLabel != null) {
                    Text(
                        text = if (useBuiltInKeyboard) "Tap Go to open $topResultLabel" else "Tap Search on keyboard to open $topResultLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (hasWorkProfile && !catalog.isSearching && data.filterMode == DrawerFilterMode.ALL) {
                    DrawerProfileTabBar(
                        selectedTab = selectedProfileTab,
                        workAppsCount = workApps.size,
                        workProfile = workProfile,
                        onSelectTab = { tab ->
                            selectedProfileTab = tab
                            if (data.selectedAzLetter != null) actions.onSelectAzLetter(null)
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

                var gridWidthPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { if (it.width > 0 && it.width != gridWidthPx) gridWidthPx = it.width }
                ) {
                    val gridWidthDp = if (gridWidthPx > 0) {
                        with(density) { gridWidthPx.toDp() }
                    } else {
                        (screenConfig.screenWidthDp.dp - 24.dp).coerceAtLeast(240.dp)
                    }
                    val metrics = computeDrawerGridMetrics(gridWidthDp, cols, state.settings)
                    val gridCtx = DrawerGridRenderContext(
                        state = state,
                        appsByKey = data.appsByKey,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = data.shortcutIcons,
                        cachedContactPhotos = data.cachedContactPhotos,
                        iconSize = metrics.iconSize,
                        tilePadding = metrics.tilePadding,
                        labelGap = metrics.labelGap,
                        iconShape = state.settings.iconShape,
                        isFolderMergeHighlighted = { fid ->
                            drag.hoverTarget is HoverTarget.DrawerFolder && drag.hoverTarget.folderId == fid
                        },
                        isAppMergeHighlighted = { appKey ->
                            drag.hoverTarget is HoverTarget.DrawerApp && drag.hoverTarget.appKey == appKey
                        },
                        isTileBeingDragged = { tile ->
                            when (tile) {
                                is DrawerTile.AppTile -> drag.draggedAppKey == tile.app.key
                                is DrawerTile.ShortcutTile -> drag.draggedShortcutId == tile.shortcut.id
                                is DrawerTile.ContactTile -> drag.draggedContactLookupKey == tile.contact.lookupKey
                                is DrawerTile.FolderTile -> false
                            }
                        },
                        onRegisterBounds = { bKey, _, rect -> actions.onRegisterBounds(bKey, rect) },
                        onUnregisterBounds = { bKey, _ -> actions.onUnregisterBounds(bKey) },
                        onLaunchApp = actions.onLaunchApp,
                        onLaunchPinnedShortcut = actions.onLaunchPinnedShortcut,
                        onOpenContact = actions.onOpenContact,
                        onFolderClick = { folder, _ -> actions.onFolderClick(folder) },
                        onStartDrag = actions.onStartDrag,
                        onEndDrag = actions.onEndDrag,
                        clearSearchFocus = clearSearchFocus
                    )
                    val showContactsPermissionBanner = catalog.isSearching && !data.hasContactsPermission

                    val isEmptySearchResults = catalog.isSearching &&
                        data.filterMode == DrawerFilterMode.ALL &&
                        catalog.searchMatchingTiles.isEmpty() &&
                        catalog.searchMatchingFolders.isEmpty() &&
                        catalog.visibleAppShortcuts.isEmpty() &&
                        catalog.visibleContacts.isEmpty() &&
                        !showContactsPermissionBanner &&
                        !showPrivateSpaceCard

                    if (isEmptySearchResults) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_apps_found),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(cols),
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(gridState, boundaryTracker) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        boundaryTracker.onTouchDown(
                                            isRestingAtTop = gridState.firstVisibleItemIndex == 0 &&
                                                gridState.firstVisibleItemScrollOffset == 0 &&
                                                !gridState.isScrollInProgress,
                                            isRestingAtBottom = !gridState.canScrollForward && !gridState.isScrollInProgress
                                        )
                                    }
                                }
                                .nestedScroll(oneHandedScrollExpandConnection)
                                .nestedScroll(boundarySwipeConnection),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp + extraCollapsedBottomPadDp),
                            verticalArrangement = Arrangement.spacedBy(metrics.vSpacing),
                            horizontalArrangement = Arrangement.spacedBy(metrics.hSpacing)
                        ) {
                            appDrawerGridContent(
                                cols = cols,
                                filterMode = data.filterMode,
                                catalog = catalog,
                                gridCtx = gridCtx,
                                palette = palette,
                                sectionHeaderCornerRadius = sectionHeaderCornerRadius,
                                compact = false,
                                isWorkTabBrowsing = isWorkTabBrowsing,
                                showContactsPermissionBanner = showContactsPermissionBanner,
                                showEmptySearchNotice = false,
                                showEmptySectionsNotice = true,
                                showPrivateSpaceCard = showPrivateSpaceCard,
                                privateProfile = privateProfile,
                                privateApps = privateApps,
                                onSelectFilterMode = actions.onSelectFilterMode,
                                onSelectSortMode = actions.onSelectSortMode,
                                onSelectAzLetter = actions.onSelectAzLetter,
                                onReorderFavourites = actions.onReorderFavourites,
                                onClearUsageSuggestions = actions.onClearUsageSuggestions,
                                onLaunchAvailableShortcut = actions.onLaunchAvailableShortcut,
                                onPinAvailableShortcut = actions.onPinAvailableShortcut,
                                onDialContact = actions.onDialContact,
                                onMessageContact = actions.onMessageContact,
                                onLongClickSearchContact = actions.onLongPressContact,
                                onRequestContactsPermission = actions.onRequestContactsPermission,
                                onStartSearchItemDrag = { payload, startPos -> keyboardController?.hide(); actions.onStartDrag(payload, startPos) },
                                onToggleProfileQuietMode = onToggleProfileQuietMode,
                                onOpenPrivateSpaceSettings = onOpenPrivateSpaceSettings,
                                onLongPressProfileApp = onLongPressProfileApp,
                                haptic = haptic
                            )
                        }
                    }
                }

                }
                }

                if (!drag.isDraggingInOverlay && isBottomSearch) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = !drag.isDraggingOverHome,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                        )
                        DrawerControlBar(isAtTop = false)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                AnimatedVisibility(
                    visible = useBuiltInKeyboard && isBuiltInKeyboardVisible && !isAnyDragActive,
                    enter = transitions.keyboardEnter(),
                    exit = transitions.keyboardExit()
                ) {
                    DrawerBuiltInKeyboard(
                        mode = effectiveKeyboardMode,
                        hasQuery = data.searchQuery.isNotEmpty(),
                        topResultLabel = topResultLabel,
                        compact = false,
                        onAppend = { ch ->
                            if (data.selectedAzLetter != null) actions.onSelectAzLetter(null)
                            actions.onSearchQueryChange(data.searchQuery + ch)
                        },
                        onBackspace = {
                            if (data.searchQuery.isNotEmpty()) {
                                actions.onSearchQueryChange(data.searchQuery.dropLast(1))
                            }
                        },
                        onClear = {
                            if (data.searchQuery.isNotEmpty()) actions.onSearchQueryChange("")
                        },
                        onSubmit = onSearchSubmit,
                        onSwitchMode = switchKeyboardMode,
                        onHide = clearSearchFocus,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    )
                }
            }
            }
            }
        }

        val lastDrawerAzPad = remember { arrayOfNulls<ActiveAzPadOverlayState>(1) }
        if (activeAzPadOverlay != null) lastDrawerAzPad[0] = activeAzPadOverlay
        AnimatedVisibility(
            visible = activeAzPadOverlay != null,
            enter = EnterTransition.None,
            exit = transitions.azPadExit()
        ) {
            DisposableEffect(Unit) {
                onDispose {
                    if (activeAzPadOverlay == null) {
                        lastDrawerAzPad[0] = null
                    }
                }
            }
            val padState = activeAzPadOverlay ?: lastDrawerAzPad[0] ?: return@AnimatedVisibility
            DrawerAzPadOverlay(
                rows = padState.rows,
                activeAzLetter = padState.activeAzLetter,
                anchorButtonRect = padState.anchorButtonRect,
                boundsHolder = padState.boundsHolder,
                dimBackground = state.settings.drawerAzPadDimBackground,
                widthPercent = state.settings.drawerAzPadWidthPercent,
                hoveredLabelProvider = { activeAzPadHoveredLabel.value },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

