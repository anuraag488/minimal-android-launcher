package com.anu.launcher.feature.drawer
import com.anu.launcher.core.ui.suppressHomeGesturesWhileScrollable
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.core.runQuietly

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.LauncherCommand
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.feature.notifications.LocalNotificationWidgetBehavior
import com.anu.launcher.feature.home.LocalBuiltinWidgetBridge
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.feature.home.BuiltinWidgetBridge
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
                azPadRows = catalog.azPadRows,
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

                val embCtx = EmbeddedDrawerRenderContext(
                    widgetId = item.id,
                    bridge = bridge,
                    iconSize = iconSize,
                    tilePadding = tilePadding,
                    labelGap = labelGap,
                    iconShape = iconShape,
                    clearSearchFocus = clearSearchFocus,
                    onLaunchTile = launchTile
                )

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(cols),
                    userScrollEnabled = !isResizing,
                    modifier = Modifier
                        .fillMaxSize()
                        .suppressHomeGesturesWhileScrollable(
                            isScrollable = { gridState.canScrollForward || gridState.canScrollBackward },
                            isScrolling = { gridState.isScrollInProgress }
                        ),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(vSpacing),
                    horizontalArrangement = Arrangement.spacedBy(hSpacing)
                ) {
                    when {
                        filterMode == DrawerFilterMode.FOLDERS -> {
                            sharedDrawerBannerItem(cols, "emb_folders_hdr", R.drawable.ic_folder, "Folders (${catalog.filteredFolders.size})", "Back", compact = true) {
                                filterMode = DrawerFilterMode.ALL
                            }
                            if (state.settings.drawerViewType == DrawerViewType.APP_LIBRARY) {
                                embeddedAppLibraryFolderItems(catalog.filteredFolders, cols, "emb_filt_lib_", embCtx)
                            } else {
                                embeddedFolderItems(catalog.filteredFolders, "emb_filt_f_", embCtx)
                            }
                        }

                        filterMode == DrawerFilterMode.ADDED -> {
                            sharedDrawerBannerItem(cols, "emb_added_hdr", R.drawable.ic_shortcut, "Added (${catalog.filteredAddedTiles.size})", "Back", compact = true) {
                                filterMode = DrawerFilterMode.ALL
                            }
                            embeddedTileItems(catalog.filteredAddedTiles, "emb_added_", embCtx)
                        }

                        catalog.azResult != null -> {
                            val az = catalog.azResult
                            sharedDrawerBannerItem(cols, "emb_az_hdr", R.drawable.ic_search, "Letter ${az.letter}", "Clear", compact = true) {
                                selectedAzLetter = null
                            }
                            if (az.startsWith.isNotEmpty()) {
                                sharedDrawerSectionHeaderItem(cols, "emb_az_s", "Starts with ${az.letter}", cardPalette.primary, sectionHeaderCornerRadius, compact = true)
                                embeddedTileItems(az.startsWith, "emb_az_st_", embCtx)
                            }
                            if (az.contains.isNotEmpty()) {
                                sharedDrawerSectionHeaderItem(cols, "emb_az_c", "Contains ${az.letter}", cardPalette.textSecondary, sectionHeaderCornerRadius, compact = true)
                                embeddedTileItems(az.contains, "emb_az_ct_", embCtx)
                            }
                        }

                        catalog.isSearching -> {
                            if (catalog.searchMatchingFolders.isNotEmpty()) {
                                sharedDrawerSectionHeaderItem(cols, "emb_srch_f", "Folders", cardPalette.primary, sectionHeaderCornerRadius, compact = true)
                                embeddedFolderItems(catalog.searchMatchingFolders, "emb_srch_f_", embCtx)
                            }
                            if (catalog.searchMatchingTiles.isNotEmpty()) {
                                if (catalog.searchMatchingFolders.isNotEmpty()) {
                                    sharedDrawerSectionHeaderItem(cols, "emb_srch_items", "Apps & Items", cardPalette.textSecondary, sectionHeaderCornerRadius, compact = true)
                                }
                                embeddedTileItems(catalog.searchMatchingTiles, "emb_srch_t_", embCtx)
                            }
                            if (catalog.visibleAppShortcuts.isNotEmpty()) {
                                sharedDrawerSectionHeaderItem(cols, "emb_srch_sc", "Shortcuts", cardPalette.primary, sectionHeaderCornerRadius, compact = true)
                                items(
                                    items = catalog.visibleAppShortcuts,
                                    key = { "emb_sc_${it.packageName}_${it.shortcutInfo.id}" },
                                    span = { GridItemSpan(cols) },
                                    contentType = { "shortcut_search_row" }
                                ) { shortcutItem ->
                                    AppShortcutSearchResultRow(
                                        shortcut = shortcutItem,
                                        parentAppIcon = bridge.appIconByPackage[shortcutItem.packageName],
                                        iconShape = iconShape,
                                        onLaunch = {
                                            clearSearchFocus()
                                            dispatch(LauncherCommand.LaunchAvailableShortcut(shortcutItem))
                                        },
                                        onPin = {
                                            clearSearchFocus()
                                            dispatch(LauncherCommand.PinAvailableShortcut(shortcutItem))
                                        },
                                        onStartDrag = { payload, startPos ->
                                            clearSearchFocus()
                                            bridge.onStartDrag?.invoke(payload, startPos)
                                        },
                                        onEndDrag = { short -> bridge.onEndDrag?.invoke(short) }
                                    )
                                }
                            }
                            if (catalog.visibleContacts.isNotEmpty()) {
                                sharedDrawerSectionHeaderItem(cols, "emb_srch_contacts", "Contacts", cardPalette.secondary, sectionHeaderCornerRadius, compact = true)
                                items(
                                    items = catalog.visibleContacts,
                                    key = { "emb_contact_${it.lookupKey}" },
                                    span = { GridItemSpan(cols) },
                                    contentType = { "contact_search_row" }
                                ) { contact ->
                                    ContactSearchResultRow(
                                        contact = contact,
                                        iconShape = iconShape,
                                        onOpen = {
                                            clearSearchFocus()
                                            bridge.onOpenContact(contact.toCachedContact())
                                        },
                                        onDial = {
                                            clearSearchFocus()
                                            dispatch(LauncherCommand.DialContact(contact.toCachedContact()))
                                        },
                                        onMessage = {
                                            clearSearchFocus()
                                            dispatch(LauncherCommand.MessageContact(contact.toCachedContact()))
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dispatch(LauncherCommand.LongPressSearchContact(contact.toCachedContact()))
                                        },
                                        onStartDrag = { payload, startPos ->
                                            clearSearchFocus()
                                            bridge.onStartDrag?.invoke(payload, startPos)
                                        },
                                        onEndDrag = { short -> bridge.onEndDrag?.invoke(short) }
                                    )
                                }
                            } else if (!hasContactsPermission) {
                                item(span = { GridItemSpan(cols) }, key = "emb_contacts_perm") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .background(cardPalette.cardSurfaceSubtle)
                                            .border(0.75.dp, cardPalette.borderSubtle, MaterialTheme.shapes.medium)
                                            .clickable { dispatch(LauncherCommand.RequestContactsPermission) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                                tint = cardPalette.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Allow Contacts access to search people",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cardPalette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = { dispatch(LauncherCommand.RequestContactsPermission) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("Allow", style = MaterialTheme.typography.labelSmall, color = cardPalette.primary)
                                        }
                                    }
                                }
                            }
                            if (
                                catalog.searchMatchingFolders.isEmpty() &&
                                catalog.searchMatchingTiles.isEmpty() &&
                                catalog.visibleAppShortcuts.isEmpty() &&
                                catalog.visibleContacts.isEmpty() &&
                                hasContactsPermission
                            ) {
                                item(span = { GridItemSpan(cols) }, key = "emb_srch_empty") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No matching results",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cardPalette.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        state.settings.drawerSortMode != DrawerSortMode.SMART -> {
                            sharedDrawerBannerItem(cols, "emb_sort_hdr", R.drawable.ic_sort, "All Apps • ${state.settings.drawerSortMode.label}", "Smart", compact = true) {
                                dispatch(LauncherCommand.SetDrawerSortMode(DrawerSortMode.SMART))
                            }
                            embeddedTileItems(catalog.sortedBrowseTiles, "emb_sorted_", embCtx)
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

                            if (!showHeaders && !isAppLibraryView) {
                                val seenKeys = HashSet<String>()
                                val orderedFlat = buildList<DrawerTile> {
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
                                embeddedTileItems(orderedFlat, "emb_flat_", embCtx)
                            } else {
                                val flatSeen = if (!showHeaders) HashSet<String>() else null
                                fun filterFlat(list: List<DrawerTile>): List<DrawerTile> =
                                    if (flatSeen == null) list else list.filter { flatSeen.add(it.stableKey) }

                                visibleSections.forEach { section ->
                                    when (section) {
                                        DrawerBrowseSection.NEWLY_INSTALLED -> {
                                            val list = filterFlat(catalog.newlyInstalledTiles)
                                            if (list.isNotEmpty()) {
                                                if (showHeaders) sharedDrawerSectionHeaderItem(cols, "emb_hdr_new", "Newly Installed", cardPalette.secondary, sectionHeaderCornerRadius, compact = true)
                                                embeddedTileItems(list, "emb_new_", embCtx)
                                            }
                                        }
                                        DrawerBrowseSection.NOTIFICATIONS -> {
                                            val list = filterFlat(catalog.notifiedTiles)
                                            if (list.isNotEmpty()) {
                                                if (showHeaders) sharedDrawerSectionHeaderItem(cols, "emb_hdr_notif", "Notifications (${list.size})", cardPalette.primary, sectionHeaderCornerRadius, compact = true)
                                                embeddedTileItems(list, "emb_notif_", embCtx)
                                            }
                                        }
                                        DrawerBrowseSection.FAVOURITES -> {
                                            val list = filterFlat(catalog.favouriteTiles)
                                            if (list.isNotEmpty()) {
                                                if (showHeaders) sharedDrawerSectionHeaderItem(cols, "emb_hdr_fav", "Favourites", cardPalette.primary, sectionHeaderCornerRadius, compact = true)
                                                embeddedTileItems(list, "emb_fav_", embCtx)
                                            }
                                        }
                                        DrawerBrowseSection.FREQUENT -> {
                                            val list = filterFlat(catalog.frequentTiles)
                                            if (list.isNotEmpty()) {
                                                if (showHeaders) {
                                                    sharedDrawerSectionHeaderItem(
                                                        cols = cols,
                                                        key = "emb_hdr_frequent",
                                                        title = "Frequent",
                                                        titleColor = cardPalette.primary,
                                                        cornerRadius = sectionHeaderCornerRadius,
                                                        compact = true,
                                                        trailing = {
                                                            Text(
                                                                text = "Clear",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = cardPalette.textMuted,
                                                                modifier = Modifier
                                                                    .clip(PillShape)
                                                                    .clickable { dispatch(LauncherCommand.ClearUsageSuggestions) }
                                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    )
                                                }
                                                embeddedTileItems(list, "emb_rec_", embCtx)
                                            }
                                        }
                                        DrawerBrowseSection.FOLDERS -> {
                                            val foldersList = if (flatSeen == null) catalog.browseFolders
                                            else catalog.browseFolders.filter { flatSeen.add("folder_${it.id}") }
                                            if (foldersList.isNotEmpty()) {
                                                if (showHeaders) {
                                                    sharedDrawerSectionHeaderItem(
                                                        cols = cols,
                                                        key = "emb_hdr_fold",
                                                        title = if (isAppLibraryView) "App Library" else "Folders",
                                                        titleColor = cardPalette.textSecondary,
                                                        cornerRadius = sectionHeaderCornerRadius,
                                                        compact = true
                                                    )
                                                }
                                                if (isAppLibraryView) {
                                                    embeddedAppLibraryFolderItems(foldersList, cols, "emb_lib_", embCtx)
                                                } else {
                                                    embeddedFolderItems(foldersList, "emb_fold_", embCtx)
                                                }
                                            }
                                        }
                                        DrawerBrowseSection.APPS -> {
                                            val list = filterFlat(catalog.uncategorizedTiles)
                                            if (list.isNotEmpty()) {
                                                if (showHeaders && nonEmptyCount > 1) {
                                                    sharedDrawerSectionHeaderItem(
                                                        cols = cols,
                                                        key = "emb_hdr_apps",
                                                        title = if (state.settings.showOtherAppsFolderInDrawer && !foldersHidden) "Shortcuts & Contacts" else "Apps",
                                                        titleColor = cardPalette.textSecondary,
                                                        cornerRadius = sectionHeaderCornerRadius,
                                                        compact = true
                                                    )
                                                }
                                                embeddedTileItems(list, "emb_app_", embCtx)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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

private class EmbeddedDrawerRenderContext(
    val widgetId: String,
    val bridge: BuiltinWidgetBridge,
    val iconSize: Dp,
    val tilePadding: Dp,
    val labelGap: Dp,
    val iconShape: com.anu.launcher.model.IconShapeOption,
    val clearSearchFocus: () -> Unit,
    val onLaunchTile: (DrawerTile) -> Unit
)

private fun LazyGridScope.embeddedFolderItems(
    folders: List<LauncherFolder>,
    keyPrefix: String,
    ctx: EmbeddedDrawerRenderContext
) {
    items(
        items = folders,
        key = { "$keyPrefix${it.id}" },
        contentType = { "drawer_folder_tile" }
    ) { folder ->
        val state = ctx.bridge.launcherState
        val bKey = "${ctx.widgetId}:$keyPrefix${folder.id}"
        val boundsBox = remember(bKey) { DrawerBoundsBox() }
        val isMergeHighlighted = ctx.bridge.getHoveredFolderId() == folder.id
        DraggableDrawerTile(
            payload = DragPayload.DrawerFolder(folder.id),
            boundsKey = bKey,
            isBeingDragged = false,
            isMergeHighlighted = isMergeHighlighted,
            tilePadding = ctx.tilePadding,
            onBoundsChanged = { rect ->
                boundsBox.rect = rect
                ctx.bridge.onRegisterFolderBounds(bKey, folder.id, rect)
            },
            onDisposeBounds = { ctx.bridge.onUnregisterFolderBounds(bKey) },
            onClick = {
                ctx.clearSearchFocus()
                ctx.bridge.onOpenFolder(folder, boundsBox.rect)
            },
            onStartDrag = { payload, startPos ->
                ctx.clearSearchFocus()
                ctx.bridge.onStartDrag?.invoke(payload, startPos)
            },
            onEndDrag = { short -> ctx.bridge.onEndDrag?.invoke(short) }
        ) {
            FolderPreviewIcon(
                folder = folder,
                appsByKey = ctx.bridge.appsByKey,
                isLinked = state.isFolderLinked(folder.id),
                size = ctx.iconSize,
                iconShape = ctx.iconShape,
                pinnedShortcuts = state.pinnedShortcuts,
                shortcutIcons = ctx.bridge.shortcutIcons,
                cachedContacts = state.cachedContacts,
                cachedContactPhotos = ctx.bridge.cachedContactPhotos,
                showNotificationBadge = true
            )
            Spacer(modifier = Modifier.height(ctx.labelGap))
            GridTileLabel(folder.name, onWallpaper = false)
        }
    }
}

private fun LazyGridScope.embeddedTileItems(
    tiles: List<DrawerTile>,
    keyPrefix: String,
    ctx: EmbeddedDrawerRenderContext
) {
    items(
        items = tiles,
        key = { "$keyPrefix${it.stableKey}" },
        contentType = { it::class }
    ) { tile ->
        val state = ctx.bridge.launcherState
        val bKey = "${ctx.widgetId}:$keyPrefix${tile.stableKey}"
        val boundsBox = remember(bKey) { DrawerBoundsBox() }
        val payload: DragPayload = when (tile) {
            is DrawerTile.AppTile -> DragPayload.DrawerApp(tile.app.key)
            is DrawerTile.ShortcutTile -> DragPayload.DrawerShortcut(tile.shortcut.id)
            is DrawerTile.ContactTile -> DragPayload.DrawerContact(tile.contact.lookupKey)
            is DrawerTile.FolderTile -> DragPayload.DrawerFolder(tile.folder.id)
        }
        val isMergeHighlighted = tile is DrawerTile.FolderTile && ctx.bridge.getHoveredFolderId() == tile.folder.id
        DraggableDrawerTile(
            payload = payload,
            boundsKey = bKey,
            isBeingDragged = false,
            isMergeHighlighted = isMergeHighlighted,
            tilePadding = ctx.tilePadding,
            onBoundsChanged = { rect ->
                boundsBox.rect = rect
                if (tile is DrawerTile.FolderTile) {
                    ctx.bridge.onRegisterFolderBounds(bKey, tile.folder.id, rect)
                }
            },
            onDisposeBounds = {
                if (tile is DrawerTile.FolderTile) {
                    ctx.bridge.onUnregisterFolderBounds(bKey)
                }
            },
            onClick = {
                if (tile is DrawerTile.FolderTile) {
                    ctx.clearSearchFocus()
                    ctx.bridge.onOpenFolder(tile.folder, boundsBox.rect)
                } else {
                    ctx.onLaunchTile(tile)
                }
            },
            onStartDrag = { p, startPos ->
                ctx.clearSearchFocus()
                ctx.bridge.onStartDrag?.invoke(p, startPos)
            },
            onEndDrag = { short -> ctx.bridge.onEndDrag?.invoke(short) }
        ) {
            when (tile) {
                is DrawerTile.AppTile -> AppIconImage(
                    app = tile.app,
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    showNotificationBadge = true,
                    isPinnedBadge = state.isAppPinnedInDrawer(tile.app.key)
                )
                is DrawerTile.ShortcutTile -> PinnedShortcutIcon(
                    shortcut = tile.shortcut,
                    icon = ctx.bridge.shortcutIcons[tile.shortcut.id],
                    parentAppIcon = ctx.bridge.appIconByPackage[tile.shortcut.packageName],
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    isPinnedBadge = state.isShortcutPinnedInDrawer(tile.shortcut.id)
                )
                is DrawerTile.ContactTile -> ContactAvatarIcon(
                    displayName = tile.contact.displayName,
                    photo = ctx.bridge.cachedContactPhotos[tile.contact.lookupKey],
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    contactLookupKey = tile.contact.lookupKey,
                    isPinnedBadge = state.isContactPinnedInDrawer(tile.contact.lookupKey)
                )
                is DrawerTile.FolderTile -> FolderPreviewIcon(
                    folder = tile.folder,
                    appsByKey = ctx.bridge.appsByKey,
                    isLinked = state.isFolderLinked(tile.folder.id),
                    size = ctx.iconSize,
                    iconShape = ctx.iconShape,
                    pinnedShortcuts = state.pinnedShortcuts,
                    shortcutIcons = ctx.bridge.shortcutIcons,
                    cachedContacts = state.cachedContacts,
                    cachedContactPhotos = ctx.bridge.cachedContactPhotos,
                    showNotificationBadge = true
                )
            }
            Spacer(modifier = Modifier.height(ctx.labelGap))
            GridTileLabel(tile.sortLabel, onWallpaper = false)
        }
    }
}

private fun LazyGridScope.embeddedAppLibraryFolderItems(
    folders: List<LauncherFolder>,
    gridCols: Int,
    keyPrefix: String,
    ctx: EmbeddedDrawerRenderContext
) {
    val state = ctx.bridge.launcherState
    val appLibCols = state.settings.appLibraryFolderColumns.coerceIn(2, 3)
    sharedAppLibraryFolderItems(
        folderRows = folders.chunked(appLibCols),
        appLibCols = appLibCols,
        gridCols = gridCols,
        keyPrefix = keyPrefix,
        boundsKeyFor = { "${ctx.widgetId}:$keyPrefix${it.id}" },
        state = state,
        appsByKey = ctx.bridge.appsByKey,
        appIconByPackage = ctx.bridge.appIconByPackage,
        shortcutIcons = ctx.bridge.shortcutIcons,
        cachedContactPhotos = ctx.bridge.cachedContactPhotos,
        iconShape = ctx.iconShape,
        labelGap = 4.dp,
        isMergeHighlighted = { fid -> ctx.bridge.getHoveredFolderId() == fid },
        onRegisterBounds = { bKey, fid, rect -> ctx.bridge.onRegisterFolderBounds(bKey, fid, rect) },
        onUnregisterBounds = { bKey -> ctx.bridge.onUnregisterFolderBounds(bKey) },
        clearSearchFocus = ctx.clearSearchFocus,
        onOpenFolder = { folder, rect -> ctx.bridge.onOpenFolder(folder, rect) },
        onLaunchApp = { app -> ctx.bridge.onLaunchApp(app) },
        onLaunchShortcut = { sc -> ctx.bridge.onLaunchShortcut(sc) },
        onOpenContact = { c -> ctx.bridge.onOpenContact(c) },
        onStartDrag = { payload, startPos ->
            ctx.clearSearchFocus()
            ctx.bridge.onStartDrag?.invoke(payload, startPos)
        },
        onEndDrag = { short -> ctx.bridge.onEndDrag?.invoke(short) }
    )
}
