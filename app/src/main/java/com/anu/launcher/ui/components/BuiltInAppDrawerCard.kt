package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurBackdrop
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay

class AppDrawerWidgetHostBridge(
    val isFullDrawerOpen: Boolean,
    val hasContactsPermission: Boolean,
    val refreshKey: Int,
    val getWidgetSearchQuery: (widgetId: String) -> String,
    val onWidgetSearchQueryChange: (widgetId: String, query: String) -> Unit,
    val getWidgetAzLetter: (widgetId: String) -> String?,
    val onWidgetAzLetterChange: (widgetId: String, letter: String?) -> Unit,
    val getWidgetFilterMode: (widgetId: String) -> DrawerFilterMode = { DrawerFilterMode.ALL },
    val onWidgetSelectFilterMode: (widgetId: String, mode: DrawerFilterMode) -> Unit = { _, _ -> },
    val onSelectSortMode: (DrawerSortMode) -> Unit = {},
    val getIsDraggingOverHome: () -> Boolean,
    val getIsDraggingDrawerAppInDrawer: () -> Boolean,
    val getDraggedAppKey: () -> String?,
    val getDraggedShortcutId: () -> String?,
    val getDraggedContactLookupKey: () -> String?,
    val getHoverTarget: () -> HoverTarget?,
    val onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    val onUnregisterDrawerBounds: (key: String) -> Unit,
    val onRegisterDrawerTopY: (Float) -> Unit,
    val onCreateDrawerFolder: () -> Unit,
    val onReorderPinnedItems: () -> Unit = {},
    val onAddDrawerShortcut: () -> Unit,
    val onAddDrawerContact: () -> Unit,
    val onCreateContact: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onLaunchApp: (app: AppInfo, wasSearch: Boolean) -> Unit,
    val onLaunchPinnedShortcut: (shortcut: PinnedShortcut, wasSearch: Boolean) -> Unit,
    val onLaunchAvailableShortcut: (item: AvailableAppShortcutItem, wasSearch: Boolean) -> Unit,
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onOpenContact: (contact: CachedContact, wasSearch: Boolean) -> Unit,
    val onDialContact: (contact: CachedContact, wasSearch: Boolean) -> Unit,
    val onMessageContact: (contact: CachedContact, wasSearch: Boolean) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (folder: LauncherFolder, wasSearch: Boolean) -> Unit,
    val onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    val onClearRecentSearches: () -> Unit,
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onDragDelta: (Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    val onCancelDrag: () -> Unit,
    val onSwipeDownAtTop: (() -> Unit)? = null,
    val onSwipeUpAtBottom: (() -> Unit)? = null,
    val onWidgetSearchFocusChange: (widgetId: String, focused: Boolean) -> Unit = { _, _ -> },
    val onUpdateWidgetAzPadOverlay: (ActiveAzPadOverlayState?) -> Unit = {},
    val onRegisterWidgetScrollController: (widgetId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit = { _, _, _ -> },
    val onUnregisterWidgetScrollController: (widgetId: String) -> Unit = {},
    val onRegisterWidgetSearchOverlayCloser: (widgetId: String, isOpen: () -> Boolean, close: () -> Unit) -> Unit = { _, _, _ -> },
    val onUnregisterWidgetSearchOverlayCloser: (widgetId: String) -> Unit = {}
)

val LocalAppDrawerWidgetHostBridge = compositionLocalOf<AppDrawerWidgetHostBridge?> { null }

private class AppDrawerWidgetBarOffsetHolder {
    var coords: LayoutCoordinates? = null
    var rootPos: Offset = Offset.Zero
}

/**
 * Resizable built-in Home Screen App Drawer widget.
 * Embeds the exact same [AppDrawerOverlay] layout (top/bottom search bar, 3-dot overflow menu,
 * A–Z fast-scroll rail, Folders, Notifications row, Most Used, Recently Searched, unified apps/shortcuts/contacts,
 * drag-and-drop, and live shortcut/contact search) inside a resizable Home card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInAppDrawerCard(
    item: HomeItem.AppDrawerWidget,
    pageIndex: Int,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifications: List<ActiveNotificationItem>,
    isResizing: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    outerPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onStartDrag: (DragPayload.HomeAppDrawerWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val effectiveState = remember(state, item) {
        if (!item.hasCustomOverrides) {
            state
        } else {
            val s = state.settings
            state.copy(
                settings = s.copy(
                    drawerLayoutStyle = item.layoutStyleOverride ?: s.drawerLayoutStyle,
                    drawerColumns = item.columnsOverride ?: s.drawerColumns,
                    drawerSearchBarPosition = item.searchBarPositionOverride ?: s.drawerSearchBarPosition,
                    showDrawerBottomBar = item.showBottomBarOverride ?: s.showDrawerBottomBar,
                    showDrawerSections = item.showSectionsOverride ?: s.showDrawerSections,
                    hiddenDrawerSections = item.hiddenSectionsOverride ?: s.hiddenDrawerSections,
                    hideHomeAppsInDrawer = item.hideHomeAppsOverride ?: s.hideHomeAppsInDrawer,
                    drawerAzRailPosition = item.azRailPositionOverride ?: s.drawerAzRailPosition
                )
            )
        }
    }
    val showFrostedFrame = palette.isTransparentTheme && state.settings.showWidgetBorders
    val isClearWidgetBg = (palette.isTransparentTheme && !showFrostedFrame) || state.settings.surfaceOpacityPercent == 0
    val showWidgetBorder = state.settings.showWidgetBorders && !palette.isTransparentTheme && state.settings.surfaceOpacityPercent > 0
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val bridge = LocalAppDrawerWidgetHostBridge.current

    DisposableEffect(item.id) {
        onDispose {
            bridge?.onWidgetSearchFocusChange?.invoke(item.id, false)
            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
            bridge?.onUnregisterWidgetScrollController?.invoke(item.id)
            bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(item.id)
        }
    }

    LaunchedEffect(isResizing) {
        if (isResizing) {
            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
        }
    }
    val barPosHolder = remember(item.id) { AppDrawerWidgetBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    var fallbackSearchQuery by remember(item.id) { mutableStateOf("") }
    var fallbackAzLetter by remember(item.id) { mutableStateOf<String?>(null) }
    var fallbackFilterMode by remember(item.id) { mutableStateOf(DrawerFilterMode.ALL) }
    val widgetSearchQuery = bridge?.getWidgetSearchQuery?.invoke(item.id) ?: fallbackSearchQuery
    val widgetAzLetter = bridge?.getWidgetAzLetter?.invoke(item.id) ?: fallbackAzLetter
    val widgetFilterMode = bridge?.getWidgetFilterMode?.invoke(item.id) ?: fallbackFilterMode
    val setWidgetSearchQuery: (String) -> Unit = { q ->
        if (bridge != null) bridge.onWidgetSearchQueryChange(item.id, q) else fallbackSearchQuery = q
    }
    val setWidgetAzLetter: (String?) -> Unit = { letter ->
        if (bridge != null) bridge.onWidgetAzLetterChange(item.id, letter) else fallbackAzLetter = letter
    }
    val selectWidgetFilterMode: (DrawerFilterMode) -> Unit = { mode ->
        if (bridge != null) bridge.onWidgetSelectFilterMode(item.id, mode) else fallbackFilterMode = mode
    }
    var widgetAppShortcuts by remember(item.id) { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var widgetContacts by remember(item.id) { mutableStateOf<List<ContactInfo>>(emptyList()) }

    val hasContactsPermission = bridge?.hasContactsPermission ?: false
    val refreshKey = bridge?.refreshKey ?: 0

    LaunchedEffect(
        widgetSearchQuery,
        state.settings.iconShape,
        state.settings.reshapeLegacyIcons,
        state.settings.normalizeIconSizes,
        refreshKey
    ) {
        val q = widgetSearchQuery.trim()
        if (q.isEmpty()) {
            widgetAppShortcuts = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        widgetAppShortcuts = AppRepository.searchAppShortcuts(
            context = context,
            query = q,
            iconShape = state.settings.iconShape,
            reshapeLegacyIcons = state.settings.reshapeLegacyIcons,
            normalizeIconSizes = state.settings.normalizeIconSizes
        )
    }

    LaunchedEffect(
        widgetSearchQuery,
        hasContactsPermission,
        state.settings.iconShape,
        refreshKey
    ) {
        val q = widgetSearchQuery.trim()
        if (q.isEmpty() || !hasContactsPermission) {
            widgetContacts = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        widgetContacts = ContactsRepository.searchContacts(
            context = context,
            query = q,
            iconShape = state.settings.iconShape
        )
    }

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerShape = RoundedCornerShape(safeRadiusDp.dp)

    val drawerCardHasWallpaperBlur = !isResizing && !isClearWidgetBg && LocalWallpaperBlurBackdrop.current != null
    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalParentHasWallpaperBlur provides drawerCardHasWallpaperBlur) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
                .wallpaperBlurBackdrop(
                    shape = outerShape,
                    enabled = !isResizing && !isClearWidgetBg,
                    ignoreParentBlur = true
                )
                .then(
                    when {
                        isResizing -> Modifier
                            .clip(outerShape)
                            .background(palette.dialogSurface)
                            .border(2.dp, palette.primary, outerShape)
                        showFrostedFrame -> Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = outerShape,
                            surfaceColor = palette.cardSurfaceSubtle.copy(
                                alpha = (palette.cardSurfaceSubtle.alpha * 0.58f).coerceIn(0.08f, 0.34f)
                            ),
                            borderWidth = 1.dp,
                            elevatedSheen = false
                        )
                        isClearWidgetBg -> Modifier
                            .clip(outerShape)
                            .background(Color.Transparent)
                        showWidgetBorder -> Modifier
                            .clip(outerShape)
                            .background(palette.cardSurface)
                            .border(1.dp, palette.borderSubtle, outerShape)
                        else -> Modifier
                            .clip(outerShape)
                            .background(palette.cardSurface)
                    }
                )
                .padding(
                    start = if (isResizing) 10.dp else 6.dp,
                    end = if (isResizing) 10.dp else 6.dp,
                    top = if (isResizing) 11.dp else 4.dp,
                    bottom = if (isResizing) 10.dp else 6.dp
                )
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val canRegisterBounds = bridge != null && !bridge.isFullDrawerOpen && !isResizing
                AppDrawerOverlay(
                    state = effectiveState,
                    allApps = allApps,
                    appsByKey = appsByKey,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    appShortcutSearchResults = widgetAppShortcuts,
                    contactSearchResults = widgetContacts,
                    hasContactsPermission = hasContactsPermission,
                    notifications = notifications,
                    searchQuery = widgetSearchQuery,
                    selectedAzLetter = widgetAzLetter,
                    filterMode = widgetFilterMode,
                    onSelectFilterMode = selectWidgetFilterMode,
                    onSelectSortMode = { mode -> bridge?.onSelectSortMode?.invoke(mode) },
                    autoFocusSearch = false,
                    refreshKey = refreshKey,
                    isDraggingOverHome = bridge?.getIsDraggingOverHome?.invoke() == true,
                    isDraggingDrawerAppInDrawer = bridge != null && !bridge.isFullDrawerOpen && bridge.getIsDraggingDrawerAppInDrawer(),
                    draggedAppKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedAppKey() else null,
                    draggedShortcutId = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedShortcutId() else null,
                    draggedContactLookupKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedContactLookupKey() else null,
                    hoverTarget = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getHoverTarget() else null,
                    onSearchAutoFocusConsumed = {},
                    onRegisterDrawerBounds = { key, rect ->
                        if (canRegisterBounds) bridge?.onRegisterDrawerBounds?.invoke(key, rect)
                    },
                    onUnregisterDrawerBounds = { key ->
                        if (canRegisterBounds) bridge?.onUnregisterDrawerBounds?.invoke(key)
                    },
                    onRegisterDrawerTopY = { topY ->
                        if (canRegisterBounds) bridge?.onRegisterDrawerTopY?.invoke(topY)
                    },
                    onSearchQueryChange = { q ->
                        setWidgetSearchQuery(q)
                        if (q.isNotBlank()) setWidgetAzLetter(null)
                    },
                    onSelectAzLetter = { setWidgetAzLetter(it) },
                    onClose = {
                        setWidgetSearchQuery("")
                        setWidgetAzLetter(null)
                    },
                    onCreateDrawerFolder = { bridge?.onCreateDrawerFolder?.invoke() },
                    onReorderPinnedItems = { bridge?.onReorderPinnedItems?.invoke() },
                    onAddDrawerShortcut = { bridge?.onAddDrawerShortcut?.invoke() },
                    onAddDrawerContact = { bridge?.onAddDrawerContact?.invoke() },
                    onCreateContact = { bridge?.onCreateContact?.invoke() },
                    onOpenSettings = { bridge?.onOpenSettings?.invoke() },
                    onBackupLayout = { bridge?.onBackupLayout?.invoke() },
                    onRestoreLayout = { bridge?.onRestoreLayout?.invoke() },
                    onRequestContactsPermission = { bridge?.onRequestContactsPermission?.invoke() },
                    onLaunchApp = { app ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else if (bridge != null) {
                            bridge.onLaunchApp(app, wasSearch)
                        } else {
                            onLaunchApp(app)
                        }
                    },
                    onLaunchPinnedShortcut = { sc ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else {
                            bridge?.onLaunchPinnedShortcut?.invoke(sc, wasSearch)
                        }
                    },
                    onLaunchAvailableShortcut = { scItem ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else {
                            bridge?.onLaunchAvailableShortcut?.invoke(scItem, wasSearch)
                        }
                    },
                    onPinAvailableShortcut = { scItem ->
                        bridge?.onPinAvailableShortcut?.invoke(scItem)
                    },
                    onOpenContact = { contact ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else {
                            bridge?.onOpenContact?.invoke(contact, wasSearch)
                        }
                    },
                    onDialContact = { contact ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else {
                            bridge?.onDialContact?.invoke(contact, wasSearch)
                        }
                    },
                    onMessageContact = { contact ->
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        setWidgetSearchQuery("")
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        if (isResizing) {
                            onFinishResize()
                        } else {
                            bridge?.onMessageContact?.invoke(contact, wasSearch)
                        }
                    },
                    onLongPressContact = { contact ->
                        bridge?.onLongPressContact?.invoke(contact)
                    },
                    onFolderClick = { folder ->
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        val wasSearch = widgetSearchQuery.isNotBlank()
                        if (isResizing) {
                            onFinishResize()
                        } else if (bridge != null) {
                            bridge.onFolderClick(folder, wasSearch)
                        } else {
                            onFolderClick(folder, null)
                        }
                    },
                    onLongPressRecentSearchItem = { recentItem, rect ->
                        bridge?.onLongPressRecentSearchItem?.invoke(recentItem, rect)
                    },
                    onClearRecentSearches = {
                        bridge?.onClearRecentSearches?.invoke()
                    },
                    onStartDrag = { payload, startPos ->
                        if (!isResizing) {
                            bridge?.onStartDrag?.invoke(payload, startPos)
                        }
                    },
                    onDragDelta = { delta ->
                        if (!isResizing) {
                            bridge?.onDragDelta?.invoke(delta)
                        }
                    },
                    onEndDrag = { wasShort ->
                        if (!isResizing) {
                            bridge?.onEndDrag?.invoke(wasShort)
                        }
                    },
                    onCancelDrag = {
                        bridge?.onCancelDrag?.invoke()
                    },
                    isEmbeddedWidget = true,
                    onEmbeddedWidgetOptionsClick = if (!state.settings.lockLayoutEditing && !isResizing) {
                        {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressCard()
                        }
                    } else {
                        null
                    },
                    onEmbeddedSwipeDownAtTop = if (!isResizing) bridge?.onSwipeDownAtTop else null,
                    onEmbeddedSwipeUpAtBottom = if (!isResizing) bridge?.onSwipeUpAtBottom else null,
                    onSearchFocusChange = { focused ->
                        bridge?.onWidgetSearchFocusChange?.invoke(item.id, focused)
                    },
                    onExternalAzPadOverlayChange = { overlayState ->
                        if (!isResizing) {
                            bridge?.onUpdateWidgetAzPadOverlay?.invoke(overlayState)
                        } else {
                            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
                        }
                    },
                    onRegisterScrollController = { isScrolled, scrollToTop ->
                        bridge?.onRegisterWidgetScrollController?.invoke(item.id, isScrolled, scrollToTop)
                    },
                    onUnregisterScrollController = {
                        bridge?.onUnregisterWidgetScrollController?.invoke(item.id)
                    },
                    onRegisterSearchOverlayCloser = { isOpen, close ->
                        bridge?.onRegisterWidgetSearchOverlayCloser?.invoke(item.id, isOpen, close)
                    },
                    onUnregisterSearchOverlayCloser = {
                        bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(item.id)
                    }
                )
            }
        }
        }

        if (isResizing) {
            // Pure Option 2 resize overlay: drag anywhere inside to move, drag 8 border handles to resize, tap ✓ or outside to finish
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .onGloballyPositioned { coords ->
                        barPosHolder.coords = coords
                        barPosHolder.rootPos = coords.positionInRoot()
                    }
                    .pointerInput(item.id) {
                        var lastRootPos = Offset.Zero
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                val cur = latestItem
                                val startRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (barPosHolder.rootPos + localOffset)
                                lastRootPos = startRoot
                                latestStartDrag(
                                    DragPayload.HomeAppDrawerWidget(
                                        itemId = cur.id,
                                        colSpan = cur.colSpan,
                                        rowSpan = cur.rowSpan,
                                        sourcePageIndex = latestPage
                                    ),
                                    startRoot
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = barPosHolder.coords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                latestDragDelta(rootDelta)
                            },
                            onDragEnd = { latestEndDrag() },
                            onDragCancel = { latestCancelDrag() }
                        )
                    }
            )
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
            WidgetResizeFloatingDoneChip(
                spanLabel = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                onFinish = onFinishResize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
        }
    }
}
