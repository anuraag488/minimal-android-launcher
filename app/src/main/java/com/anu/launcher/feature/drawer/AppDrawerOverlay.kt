package com.anu.launcher.feature.drawer

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.AppRepository
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.core.ui.BoundaryOverscrollTracker
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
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
        data.selectedAzLetter == null &&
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = drawerDragAlphaState.value }
            .statusBarsPadding()
            .imePadding()
    ) {
        val availableHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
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
                        azPadRows = catalog.azPadRows,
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

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val tilePadding = state.settings.iconTilePaddingDp.dp
                    val labelGap = (tilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
                    val hSpacing = (tilePadding + 4.dp).coerceIn(2.dp, 18.dp)
                    val vSpacing = (tilePadding * 1.5f + 6.dp).coerceIn(4.dp, 22.dp)
                    val colWidth = ((maxWidth - hSpacing * (cols - 1)) / cols).coerceAtLeast(36.dp)
                    val maxSafeIcon = (colWidth - (tilePadding * 2)).coerceAtLeast(28.dp)
                    val baseIcon = if (cols >= 6) 42.dp else if (cols == 5) 48.dp else 54.dp
                    val iconSize = (baseIcon * (state.settings.iconSizePercent / 100f))
                        .coerceIn(28.dp, minOf(92.dp, maxSafeIcon))
                    val iconShape = state.settings.iconShape
                    val gridCtx = DrawerGridRenderContext(
                        state = state,
                        appsByKey = data.appsByKey,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = data.shortcutIcons,
                        cachedContactPhotos = data.cachedContactPhotos,
                        drag = drag,
                        iconSize = iconSize,
                        tilePadding = tilePadding,
                        labelGap = labelGap,
                        iconShape = iconShape,
                        actions = actions,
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
                            verticalArrangement = Arrangement.spacedBy(vSpacing),
                            horizontalArrangement = Arrangement.spacedBy(hSpacing)
                        ) {
                            when {
                                data.filterMode == DrawerFilterMode.HIDDEN -> {
                                    sharedDrawerBannerItem(
                                        cols = cols,
                                        key = "hidden_banner",
                                        iconRes = R.drawable.ic_visibility_off,
                                        title = "Hidden items (${catalog.filteredHiddenFolders.size + catalog.filteredHiddenTiles.size})",
                                        actionLabel = "Back",
                                        onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
                                    )
                                    if (catalog.filteredHiddenFolders.isEmpty() && catalog.filteredHiddenTiles.isEmpty()) {
                                        sharedDrawerEmptyNoticeItem(
                                            cols = cols,
                                            key = "hidden_empty",
                                            title = if (catalog.isSearching) "No matching hidden items" else "No hidden items",
                                            subtitle = "Long-press an app, folder, shortcut, or contact in App Drawer to hide it"
                                        )
                                    } else {
                                        drawerFolderGridItems(catalog.filteredHiddenFolders, "hidden_folder_", "hidden_folder:", gridCtx)
                                        drawerTileGridItems(catalog.filteredHiddenTiles, "hidden_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    }
                                }

                                data.filterMode == DrawerFilterMode.FOLDERS -> {
                                    sharedDrawerBannerItem(
                                        cols = cols,
                                        key = "folders_banner",
                                        iconRes = R.drawable.ic_folder,
                                        title = "Folders (${catalog.filteredFolders.size})",
                                        actionLabel = "Back",
                                        onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
                                    )
                                    if (catalog.filteredFolders.isEmpty()) {
                                        sharedDrawerEmptyNoticeItem(
                                            cols = cols,
                                            key = "folders_empty",
                                            title = if (catalog.isSearching) "No matching folders" else "No folders created yet",
                                            subtitle = "Create folders from the 3-dot menu or drag apps together on Home"
                                        )
                                    } else if (state.settings.drawerViewType == DrawerViewType.APP_LIBRARY) {
                                        drawerAppLibraryFolderItems(catalog.filteredFolders, cols, "filter_applib_", "folder:", gridCtx)
                                    } else {
                                        drawerFolderGridItems(catalog.filteredFolders, "filter_folder_", "folder:", gridCtx)
                                    }
                                }

                                data.filterMode == DrawerFilterMode.ADDED -> {
                                    sharedDrawerBannerItem(
                                        cols = cols,
                                        key = "added_banner",
                                        iconRes = R.drawable.ic_shortcut,
                                        title = "Added Shortcuts & Contacts (${catalog.filteredAddedTiles.size})",
                                        actionLabel = "Back",
                                        onAction = { actions.onSelectFilterMode(DrawerFilterMode.ALL) }
                                    )
                                    if (catalog.filteredAddedTiles.isEmpty()) {
                                        sharedDrawerEmptyNoticeItem(
                                            cols = cols,
                                            key = "added_empty",
                                            title = if (catalog.isSearching) "No matching added items" else "No shortcuts or contacts added",
                                            subtitle = "Add shortcuts or contacts from the 3-dot menu"
                                        )
                                    } else {
                                        drawerTileGridItems(catalog.filteredAddedTiles, "added_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    }
                                }

                                catalog.azResult != null -> {
                                    val az = catalog.azResult
                                    item(span = { GridItemSpan(cols) }, key = "az_banner") {
                                        val azBannerShape = MaterialTheme.shapes.medium
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(azBannerShape)
                                                .background(palette.cardSurfaceSubtle)
                                                .border(0.75.dp, palette.borderSubtle, azBannerShape)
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
                                                        text = az.letter,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.onPrimaryContainer
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                val parts = buildList {
                                                    if (az.startsWith.isNotEmpty()) add("${az.startsWith.size} starting")
                                                    if (az.contains.isNotEmpty()) add("${az.contains.size} containing")
                                                }
                                                Text(
                                                    text = parts.joinToString(" • ").ifEmpty { "No matches" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.primary,
                                                modifier = Modifier
                                                    .clip(PillShape)
                                                    .background(palette.pillBackground)
                                                    .border(0.75.dp, palette.borderSubtle, PillShape)
                                                    .clickable { actions.onSelectAzLetter(null) }
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (az.startsWith.isNotEmpty()) {
                                        sharedDrawerSectionHeaderItem(
                                            cols = cols,
                                            key = "az_hdr_starts",
                                            title = "Starts with ${az.letter}",
                                            titleColor = palette.primary,
                                            cornerRadius = sectionHeaderCornerRadius
                                        )
                                        drawerTileGridItems(az.startsWith, "az_starts_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    }
                                    if (az.contains.isNotEmpty()) {
                                        sharedDrawerSectionHeaderItem(
                                            cols = cols,
                                            key = "az_hdr_contains",
                                            title = "Contains ${az.letter}",
                                            titleColor = palette.textSecondary,
                                            cornerRadius = sectionHeaderCornerRadius
                                        )
                                        drawerTileGridItems(az.contains, "az_contains_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    }
                                }

                                catalog.isSearching -> {
                                    if (catalog.searchMatchingFolders.isNotEmpty()) {
                                        sharedDrawerSectionHeaderItem(
                                            cols = cols,
                                            key = "search_hdr_folders",
                                            title = "Folders",
                                            titleColor = palette.primary,
                                            cornerRadius = sectionHeaderCornerRadius
                                        )
                                        drawerFolderGridItems(catalog.searchMatchingFolders, "search_folder_", "folder:", gridCtx)
                                    }

                                    if (catalog.searchMatchingTiles.isNotEmpty()) {
                                        if (catalog.searchMatchingFolders.isNotEmpty()) {
                                            sharedDrawerSectionHeaderItem(
                                                cols = cols,
                                                key = "search_hdr_items",
                                                title = "Apps & Items",
                                                titleColor = palette.textSecondary,
                                                cornerRadius = sectionHeaderCornerRadius
                                            )
                                        }
                                        drawerTileGridItems(catalog.searchMatchingTiles, "search_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    }

                                    if (catalog.visibleAppShortcuts.isNotEmpty()) {
                                        sharedDrawerSectionHeaderItem(
                                            cols = cols,
                                            key = "search_hdr_shortcuts",
                                            title = "Shortcuts",
                                            titleColor = palette.primary,
                                            cornerRadius = sectionHeaderCornerRadius
                                        )
                                        items(
                                            items = catalog.visibleAppShortcuts,
                                            key = { "sc_res_${it.packageName}_${it.shortcutInfo.id}" },
                                            span = { GridItemSpan(cols) },
                                            contentType = { "shortcut_search_row" }
                                        ) { shortcutItem ->
                                            AppShortcutSearchResultRow(
                                                shortcut = shortcutItem,
                                                parentAppIcon = appIconByPackage[shortcutItem.packageName],
                                                iconShape = iconShape,
                                                onLaunch = {
                                                    clearSearchFocus()
                                                    actions.onLaunchAvailableShortcut(shortcutItem)
                                                },
                                                onPin = {
                                                    clearSearchFocus()
                                                    actions.onPinAvailableShortcut(shortcutItem)
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    keyboardController?.hide()
                                                    actions.onStartDrag(payload, startPos)
                                                },
                                                onEndDrag = actions.onEndDrag
                                            )
                                        }
                                    }

                                    if (catalog.visibleContacts.isNotEmpty()) {
                                        sharedDrawerSectionHeaderItem(
                                            cols = cols,
                                            key = "search_hdr_contacts",
                                            title = "Contacts",
                                            titleColor = palette.secondary,
                                            cornerRadius = sectionHeaderCornerRadius
                                        )
                                        items(
                                            items = catalog.visibleContacts,
                                            key = { "contact_res_${it.lookupKey}" },
                                            span = { GridItemSpan(cols) },
                                            contentType = { "contact_search_row" }
                                        ) { contact ->
                                            ContactSearchResultRow(
                                                contact = contact,
                                                iconShape = iconShape,
                                                onOpen = {
                                                    clearSearchFocus()
                                                    actions.onOpenContact(contact.toCachedContact())
                                                },
                                                onDial = {
                                                    clearSearchFocus()
                                                    actions.onDialContact(contact.toCachedContact())
                                                },
                                                onMessage = {
                                                    clearSearchFocus()
                                                    actions.onMessageContact(contact.toCachedContact())
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    actions.onLongPressContact(contact.toCachedContact())
                                                },
                                                onStartDrag = { payload, startPos ->
                                                    keyboardController?.hide()
                                                    actions.onStartDrag(payload, startPos)
                                                },
                                                onEndDrag = actions.onEndDrag
                                            )
                                        }
                                    } else if (showContactsPermissionBanner) {
                                        item(span = { GridItemSpan(cols) }, key = "contacts_perm_banner") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(MaterialTheme.shapes.medium)
                                                    .background(palette.cardSurfaceSubtle)
                                                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                                                    .clickable(onClick = actions.onRequestContactsPermission)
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
                                                TextButton(
                                                    onClick = actions.onRequestContactsPermission,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(30.dp)
                                                ) {
                                                    Text("Allow", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                                                }
                                            }
                                        }
                                    }
                                }

                                state.settings.drawerSortMode != DrawerSortMode.SMART || isWorkTabBrowsing -> {
                                    if (!isWorkTabBrowsing && state.settings.drawerSortMode != DrawerSortMode.SMART) {
                                        sharedDrawerBannerItem(
                                            cols = cols,
                                            key = "browse_sorted_banner",
                                            iconRes = R.drawable.ic_sort,
                                            title = "All Apps • ${state.settings.drawerSortMode.label}",
                                            actionLabel = "Smart",
                                            onAction = { actions.onSelectSortMode(DrawerSortMode.SMART) }
                                        )
                                    }
                                    drawerTileGridItems(catalog.sortedBrowseTiles, "sorted_", DrawerBoundsSection.DEFAULT, gridCtx)
                                }

                                else -> {
                                    val showHeaders = state.settings.showDrawerSections
                                    val isAppLibraryView = state.settings.drawerViewType == DrawerViewType.APP_LIBRARY
                                    val hiddenSections = state.settings.hiddenDrawerSections.toSet()
                                    val visibleSections = DrawerBrowseSection.sanitizeOrder(state.settings.drawerSectionOrder)
                                        .filterNot { it in hiddenSections }
                                    val foldersHidden = DrawerBrowseSection.FOLDERS in hiddenSections
                                    val nonEmptyCount = visibleSections.count { sec ->
                                        when (sec) {
                                            DrawerBrowseSection.NOTIFICATIONS -> catalog.notifiedTiles.isNotEmpty()
                                            DrawerBrowseSection.FAVOURITES -> catalog.favouriteTiles.isNotEmpty()
                                            DrawerBrowseSection.FREQUENT -> catalog.frequentTiles.isNotEmpty()
                                            DrawerBrowseSection.NEWLY_INSTALLED -> catalog.newlyInstalledTiles.isNotEmpty()
                                            DrawerBrowseSection.FOLDERS -> catalog.browseFolders.isNotEmpty()
                                            DrawerBrowseSection.APPS -> catalog.uncategorizedTiles.isNotEmpty()
                                        }
                                    }

                                    if (nonEmptyCount == 0) {
                                        sharedDrawerEmptyNoticeItem(
                                            cols = cols,
                                            key = "drawer_all_sections_hidden",
                                            title = "No visible App Drawer sections",
                                            subtitle = "Enable or unhide sections in Menu → Drawer sections"
                                        )
                                    } else if (!showHeaders && !isAppLibraryView) {
                                        val seenKeys = HashSet<String>()
                                        val orderedFlatTiles = buildList<DrawerTile> {
                                            fun appendUnique(list: List<DrawerTile>) {
                                                list.forEach { t -> if (seenKeys.add(t.stableKey)) add(t) }
                                            }
                                            visibleSections.forEach { sec ->
                                                when (sec) {
                                                    DrawerBrowseSection.NEWLY_INSTALLED -> appendUnique(catalog.newlyInstalledTiles)
                                                    DrawerBrowseSection.NOTIFICATIONS -> appendUnique(catalog.notifiedTiles)
                                                    DrawerBrowseSection.FAVOURITES -> appendUnique(catalog.favouriteTiles)
                                                    DrawerBrowseSection.FREQUENT -> appendUnique(catalog.frequentTiles)
                                                    DrawerBrowseSection.FOLDERS -> appendUnique(catalog.browseFolders.map { DrawerTile.FolderTile(it) })
                                                    DrawerBrowseSection.APPS -> appendUnique(catalog.uncategorizedTiles)
                                                }
                                            }
                                        }
                                        drawerTileGridItems(orderedFlatTiles, "flat_", DrawerBoundsSection.DEFAULT, gridCtx)
                                    } else {
                                        val flatSeenKeys = if (!showHeaders) HashSet<String>() else null
                                        fun filterFlat(list: List<DrawerTile>): List<DrawerTile> =
                                            if (flatSeenKeys == null) list else list.filter { flatSeenKeys.add(it.stableKey) }

                                        visibleSections.forEach { section ->
                                            when (section) {
                                                DrawerBrowseSection.NEWLY_INSTALLED -> {
                                                    val items = filterFlat(catalog.newlyInstalledTiles)
                                                    if (items.isNotEmpty()) {
                                                        if (showHeaders) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_newly_installed",
                                                                title = "Newly Installed",
                                                                titleColor = palette.secondary,
                                                                cornerRadius = sectionHeaderCornerRadius
                                                            )
                                                        }
                                                        drawerTileGridItems(items, "new_", DrawerBoundsSection.NEWLY_INSTALLED, gridCtx)
                                                    }
                                                }

                                                DrawerBrowseSection.NOTIFICATIONS -> {
                                                    val items = filterFlat(catalog.notifiedTiles)
                                                    if (items.isNotEmpty()) {
                                                        if (showHeaders) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_notifications",
                                                                title = "Notifications (${items.size})",
                                                                titleColor = palette.primary,
                                                                cornerRadius = sectionHeaderCornerRadius
                                                            )
                                                        }
                                                        drawerTileGridItems(items, "notif_", DrawerBoundsSection.NOTIFIED, gridCtx)
                                                    }
                                                }

                                                DrawerBrowseSection.FAVOURITES -> {
                                                    val items = filterFlat(catalog.favouriteTiles)
                                                    if (items.isNotEmpty()) {
                                                        if (showHeaders) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_favourites",
                                                                title = "Favourites",
                                                                titleColor = palette.primary,
                                                                cornerRadius = sectionHeaderCornerRadius,
                                                                trailing = if (catalog.hasReorderableFavourites && !state.settings.lockLayoutEditing) {
                                                                    {
                                                                        Text(
                                                                            text = "Reorder",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            color = palette.primary,
                                                                            modifier = Modifier
                                                                                .clip(PillShape)
                                                                                .clickable(onClick = actions.onReorderFavourites)
                                                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                                                        )
                                                                    }
                                                                } else {
                                                                    null
                                                                }
                                                            )
                                                        }
                                                        drawerTileGridItems(items, "fav_", DrawerBoundsSection.PINNED, gridCtx)
                                                    }
                                                }

                                                DrawerBrowseSection.FREQUENT -> {
                                                    val items = filterFlat(catalog.frequentTiles)
                                                    if (items.isNotEmpty()) {
                                                        if (showHeaders) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_frequent",
                                                                title = "Frequent",
                                                                titleColor = palette.primary,
                                                                cornerRadius = sectionHeaderCornerRadius,
                                                                trailing = {
                                                                    Text(
                                                                        text = "Clear",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = palette.textMuted,
                                                                        modifier = Modifier
                                                                            .clip(PillShape)
                                                                            .clickable(onClick = actions.onClearUsageSuggestions)
                                                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                            )
                                                        }
                                                        drawerTileGridItems(items, "frequent_", DrawerBoundsSection.FREQUENT, gridCtx)
                                                    }
                                                }

                                                DrawerBrowseSection.FOLDERS -> {
                                                    val foldersList = if (flatSeenKeys == null) {
                                                        catalog.browseFolders
                                                    } else {
                                                        catalog.browseFolders.filter { flatSeenKeys.add("folder_${it.id}") }
                                                    }
                                                    if (foldersList.isNotEmpty()) {
                                                        if (showHeaders) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_folders",
                                                                title = if (isAppLibraryView) "App Library" else "Folders",
                                                                titleColor = palette.textSecondary,
                                                                cornerRadius = sectionHeaderCornerRadius
                                                            )
                                                        }
                                                        if (isAppLibraryView) {
                                                            drawerAppLibraryFolderItems(foldersList, cols, "drawer_applib_", "folder:", gridCtx)
                                                        } else {
                                                            drawerFolderGridItems(foldersList, "drawer_folder_", "folder:", gridCtx)
                                                        }
                                                    }
                                                }

                                                DrawerBrowseSection.APPS -> {
                                                    val items = filterFlat(catalog.uncategorizedTiles)
                                                    if (items.isNotEmpty()) {
                                                        if (showHeaders && nonEmptyCount > 1) {
                                                            sharedDrawerSectionHeaderItem(
                                                                cols = cols,
                                                                key = "drawer_hdr_apps",
                                                                title = if (state.settings.showOtherAppsFolderInDrawer && !foldersHidden) "Shortcuts & Contacts" else "Apps",
                                                                titleColor = palette.textSecondary,
                                                                cornerRadius = sectionHeaderCornerRadius
                                                            )
                                                        }
                                                        drawerTileGridItems(items, "app_", DrawerBoundsSection.DEFAULT, gridCtx)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (showPrivateSpaceCard && privateProfile != null) {
                                item(
                                    key = "private_space_${privateProfile.serialNumber}",
                                    span = { GridItemSpan(cols) }
                                ) {
                                    PrivateSpaceDrawerCard(
                                        profile = privateProfile,
                                        privateApps = privateApps,
                                        columns = cols,
                                        iconShape = iconShape,
                                        onToggleLock = { lock ->
                                            onToggleProfileQuietMode?.invoke(privateProfile.serialNumber, lock)
                                        },
                                        onOpenSettings = { onOpenPrivateSpaceSettings?.invoke() },
                                        onLaunchApp = { app ->
                                            clearSearchFocus()
                                            actions.onLaunchApp(app)
                                        },
                                        onLongPressApp = onLongPressProfileApp
                                    )
                                }
                            }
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

