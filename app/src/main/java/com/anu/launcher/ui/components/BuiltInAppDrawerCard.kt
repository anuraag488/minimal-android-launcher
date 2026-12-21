package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Stable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.ui.screens.AppDrawerActions
import com.anu.launcher.ui.screens.AppDrawerData
import com.anu.launcher.ui.screens.AppDrawerDragState
import com.anu.launcher.ui.screens.AppDrawerEmbeddedHost

@Stable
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
    val onLaunchApp: (app: AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (shortcut: PinnedShortcut) -> Unit,
    val onLaunchAvailableShortcut: (item: AvailableAppShortcutItem) -> Unit,
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onOpenContact: (contact: CachedContact) -> Unit,
    val onDialContact: (contact: CachedContact) -> Unit,
    val onMessageContact: (contact: CachedContact) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (folder: LauncherFolder) -> Unit,
    val onLongPressRecentlyUsedItem: (RecentlyUsedItem, Rect?) -> Unit,
    val onClearRecentlyUsed: () -> Unit,
    val onClearMostUsed: () -> Unit = {},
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
val LocalIsCurrentHomePage = compositionLocalOf { true }

/**
 * Shared embedded App Drawer host used by both the standalone Home App Drawer widget
 * and the Smart Hub's embedded App Drawer section.
 */
@Composable
internal fun EmbeddedAppDrawerHost(
    widgetId: String,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifications: List<ActiveNotificationItem>,
    isResizing: Boolean,
    enableBoundarySwipes: Boolean,
    isClearBackground: Boolean = false,
    onFallbackLaunchApp: (AppInfo) -> Unit,
    onFallbackLaunchShortcut: (PinnedShortcut) -> Unit = {},
    onFallbackOpenContact: (CachedContact) -> Unit = {},
    onFallbackFolderClick: (LauncherFolder) -> Unit,
    onWidgetOptionsClick: () -> Unit,
    onFinishResize: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val bridge = LocalAppDrawerWidgetHostBridge.current

    DisposableEffect(widgetId) {
        onDispose {
            bridge?.onWidgetSearchFocusChange?.invoke(widgetId, false)
            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
            bridge?.onUnregisterWidgetScrollController?.invoke(widgetId)
            bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(widgetId)
        }
    }

    LaunchedEffect(isResizing) {
        if (isResizing) {
            bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
        }
    }

    var fallbackSearchQuery by remember(widgetId) { mutableStateOf("") }
    var fallbackAzLetter by remember(widgetId) { mutableStateOf<String?>(null) }
    var fallbackFilterMode by remember(widgetId) { mutableStateOf(DrawerFilterMode.ALL) }
    val widgetSearchQuery = bridge?.getWidgetSearchQuery?.invoke(widgetId) ?: fallbackSearchQuery
    val widgetAzLetter = bridge?.getWidgetAzLetter?.invoke(widgetId) ?: fallbackAzLetter
    val widgetFilterMode = bridge?.getWidgetFilterMode?.invoke(widgetId) ?: fallbackFilterMode
    val setWidgetSearchQuery: (String) -> Unit = { q ->
        if (bridge != null) bridge.onWidgetSearchQueryChange(widgetId, q) else fallbackSearchQuery = q
    }
    val setWidgetAzLetter: (String?) -> Unit = { letter ->
        if (bridge != null) bridge.onWidgetAzLetterChange(widgetId, letter) else fallbackAzLetter = letter
    }
    val selectWidgetFilterMode: (DrawerFilterMode) -> Unit = { mode ->
        if (bridge != null) bridge.onWidgetSelectFilterMode(widgetId, mode) else fallbackFilterMode = mode
    }
    var widgetAppShortcuts by remember(widgetId) { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var widgetContacts by remember(widgetId) { mutableStateOf<List<ContactInfo>>(emptyList()) }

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

    val parentLaunchContactDynamicAction = LocalOnLaunchContactDynamicAction.current
    val latestSetWidgetSearchQuery by rememberUpdatedState(setWidgetSearchQuery)
    val latestIsResizing by rememberUpdatedState(isResizing)
    val latestOnFinishResize by rememberUpdatedState(onFinishResize)
    val latestParentLaunchDynamic by rememberUpdatedState(parentLaunchContactDynamicAction)
    val embeddedLaunchContactDynamicAction: (CachedContact, ContactDynamicAction) -> Unit = remember(
        keyboardController,
        focusManager,
        context
    ) {
        { contact, action ->
            latestSetWidgetSearchQuery("")
            keyboardController?.hide()
            focusManager.clearFocus()
            if (latestIsResizing) {
                latestOnFinishResize?.invoke()
            } else {
                val parent = latestParentLaunchDynamic
                if (parent != null) {
                    parent(contact, action)
                } else {
                    ContactsRepository.launchContactDynamicAction(context, action)
                }
            }
        }
    }

    val isCurrentHomePage = LocalIsCurrentHomePage.current
    val canRegisterBounds = isCurrentHomePage && bridge != null && !bridge.isFullDrawerOpen && !isResizing
    val registeredBoundsKeys = remember(widgetId) { HashSet<String>() }
    DisposableEffect(widgetId, canRegisterBounds, bridge) {
        if (!canRegisterBounds && registeredBoundsKeys.isNotEmpty()) {
            registeredBoundsKeys.forEach { bridge?.onUnregisterDrawerBounds?.invoke(it) }
            registeredBoundsKeys.clear()
        }
        onDispose {
            if (registeredBoundsKeys.isNotEmpty()) {
                registeredBoundsKeys.forEach { bridge?.onUnregisterDrawerBounds?.invoke(it) }
                registeredBoundsKeys.clear()
            }
        }
    }
    CompositionLocalProvider(LocalOnLaunchContactDynamicAction provides embeddedLaunchContactDynamicAction) {
    AppDrawerOverlay(
        state = state,
        data = AppDrawerData(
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
            autoFocusSearch = false,
            refreshKey = refreshKey
        ),
        drag = AppDrawerDragState(
            isDraggingOverHome = bridge?.getIsDraggingOverHome?.invoke() == true,
            isDraggingDrawerAppInDrawer = bridge != null && !bridge.isFullDrawerOpen && bridge.getIsDraggingDrawerAppInDrawer(),
            draggedAppKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedAppKey() else null,
            draggedShortcutId = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedShortcutId() else null,
            draggedContactLookupKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getDraggedContactLookupKey() else null,
            hoverTarget = if (bridge != null && !bridge.isFullDrawerOpen) bridge.getHoverTarget() else null
        ),
        actions = AppDrawerActions(
            onSelectFilterMode = selectWidgetFilterMode,
            onSelectSortMode = { mode -> bridge?.onSelectSortMode?.invoke(mode) },
            onSearchAutoFocusConsumed = {},
            onRegisterDrawerBounds = { key, rect ->
                if (canRegisterBounds) {
                    registeredBoundsKeys.add(key)
                    bridge?.onRegisterDrawerBounds?.invoke(key, rect)
                }
            },
            onUnregisterDrawerBounds = { key ->
                registeredBoundsKeys.remove(key)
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
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else if (bridge != null) {
                    bridge.onLaunchApp(app)
                } else {
                    onFallbackLaunchApp(app)
                }
            },
            onLaunchPinnedShortcut = { sc ->
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else if (bridge != null) {
                    bridge.onLaunchPinnedShortcut(sc)
                } else {
                    onFallbackLaunchShortcut(sc)
                }
            },
            onLaunchAvailableShortcut = { scItem ->
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else {
                    bridge?.onLaunchAvailableShortcut?.invoke(scItem)
                }
            },
            onPinAvailableShortcut = { scItem ->
                bridge?.onPinAvailableShortcut?.invoke(scItem)
            },
            onOpenContact = { contact ->
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else if (bridge != null) {
                    bridge.onOpenContact(contact)
                } else {
                    onFallbackOpenContact(contact)
                }
            },
            onDialContact = { contact ->
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else {
                    bridge?.onDialContact?.invoke(contact)
                }
            },
            onMessageContact = { contact ->
                setWidgetSearchQuery("")
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else {
                    bridge?.onMessageContact?.invoke(contact)
                }
            },
            onLongPressContact = { contact ->
                bridge?.onLongPressContact?.invoke(contact)
            },
            onFolderClick = { folder ->
                keyboardController?.hide()
                focusManager.clearFocus()
                if (isResizing) {
                    onFinishResize?.invoke()
                } else if (bridge != null) {
                    bridge.onFolderClick(folder)
                } else {
                    onFallbackFolderClick(folder)
                }
            },
            onLongPressRecentlyUsedItem = { recentItem, rect ->
                bridge?.onLongPressRecentlyUsedItem?.invoke(recentItem, rect)
            },
            onClearRecentlyUsed = {
                bridge?.onClearRecentlyUsed?.invoke()
            },
            onClearMostUsed = {
                bridge?.onClearMostUsed?.invoke()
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
            }
        ),
        embedded = AppDrawerEmbeddedHost(
            isEmbeddedWidget = true,
            isClearBackground = isClearBackground,
            onEmbeddedWidgetOptionsClick = if (!state.settings.lockLayoutEditing && !isResizing) {
                {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onWidgetOptionsClick()
                }
            } else {
                null
            },
            onEmbeddedSwipeDownAtTop = if (enableBoundarySwipes && !isResizing) bridge?.onSwipeDownAtTop else null,
            onEmbeddedSwipeUpAtBottom = if (enableBoundarySwipes && !isResizing) bridge?.onSwipeUpAtBottom else null,
            onSearchFocusChange = { focused ->
                bridge?.onWidgetSearchFocusChange?.invoke(widgetId, focused)
            },
            onExternalAzPadOverlayChange = { overlayState ->
                if (!isResizing) {
                    bridge?.onUpdateWidgetAzPadOverlay?.invoke(overlayState)
                } else {
                    bridge?.onUpdateWidgetAzPadOverlay?.invoke(null)
                }
            },
            onRegisterScrollController = { isScrolled, scrollToTop ->
                bridge?.onRegisterWidgetScrollController?.invoke(widgetId, isScrolled, scrollToTop)
            },
            onUnregisterScrollController = {
                bridge?.onUnregisterWidgetScrollController?.invoke(widgetId)
            },
            onRegisterSearchOverlayCloser = { isOpen, close ->
                bridge?.onRegisterWidgetSearchOverlayCloser?.invoke(widgetId, isOpen, close)
            },
            onUnregisterSearchOverlayCloser = {
                bridge?.onUnregisterWidgetSearchOverlayCloser?.invoke(widgetId)
            }
        )
    )
    }
}

/**
 * Resizable built-in Home Screen App Drawer widget.
 * Embeds the exact same [AppDrawerOverlay] layout (top/bottom search bar, 3-dot overflow menu,
 * A–Z fast-scroll rail, Folders, Notifications row, Most Used, Recently Used, unified apps/shortcuts/contacts,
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
    val isClearWidgetBg = (palette.isTransparentTheme && !showFrostedFrame) ||
        (!palette.isTransparentTheme && state.settings.surfaceOpacityPercent == 0)
    val showWidgetBorder = state.settings.showWidgetBorders && !palette.isTransparentTheme && state.settings.surfaceOpacityPercent > 0
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerShape = RoundedCornerShape(safeRadiusDp.dp)

    val drawerCardHasWallpaperBlur = !isResizing && !isClearWidgetBg && LocalWallpaperBlurRenderState.current.current != null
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
                            surfaceColor = palette.cardSurfaceElevated,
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
                EmbeddedAppDrawerHost(
                    widgetId = item.id,
                    state = effectiveState,
                    allApps = allApps,
                    appsByKey = appsByKey,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    notifications = notifications,
                    isResizing = isResizing,
                    enableBoundarySwipes = true,
                    isClearBackground = isClearWidgetBg,
                    onFallbackLaunchApp = onLaunchApp,
                    onFallbackFolderClick = { folder -> onFolderClick(folder, null) },
                    onWidgetOptionsClick = onLongPressCard,
                    onFinishResize = onFinishResize
                )
            }
        }
        }

        if (isResizing) {
            HomeWidgetResizeFrame(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onFinishResize = onFinishResize,
                onResizeRect = onResizeRect,
                onStartDrag = { startRoot ->
                    val cur = latestItem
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
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }
    }
}
