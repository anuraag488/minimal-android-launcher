package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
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
import com.anu.launcher.ui.theme.frostedGlassSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class AppDrawerWidgetHostBridge(
    val isFullDrawerOpen: Boolean,
    val hasContactsPermission: Boolean,
    val refreshKey: Int,
    val getWidgetSearchQuery: (widgetId: String) -> String,
    val onWidgetSearchQueryChange: (widgetId: String, query: String) -> Unit,
    val getWidgetAzLetter: (widgetId: String) -> String?,
    val onWidgetAzLetterChange: (widgetId: String, letter: String?) -> Unit,
    val getWidgetShowHidden: (widgetId: String) -> Boolean = { false },
    val onWidgetToggleShowHidden: (widgetId: String) -> Unit = {},
    val isDraggingOverHome: Boolean,
    val isDraggingDrawerAppInDrawer: Boolean,
    val draggedAppKey: String?,
    val draggedShortcutId: String?,
    val draggedContactLookupKey: String?,
    val hoverTarget: HoverTarget?,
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
    val onUnregisterWidgetScrollController: (widgetId: String) -> Unit = {}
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
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeAppDrawerWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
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
    var fallbackShowHidden by remember(item.id) { mutableStateOf(false) }
    var scrollToTopTrigger by remember(item.id) { mutableStateOf(0) }
    val widgetSearchQuery = bridge?.getWidgetSearchQuery?.invoke(item.id) ?: fallbackSearchQuery
    val widgetAzLetter = bridge?.getWidgetAzLetter?.invoke(item.id) ?: fallbackAzLetter
    val widgetShowHidden = bridge?.getWidgetShowHidden?.invoke(item.id) ?: fallbackShowHidden
    val setWidgetSearchQuery: (String) -> Unit = { q ->
        if (bridge != null) bridge.onWidgetSearchQueryChange(item.id, q) else fallbackSearchQuery = q
    }
    val setWidgetAzLetter: (String?) -> Unit = { letter ->
        if (bridge != null) bridge.onWidgetAzLetterChange(item.id, letter) else fallbackAzLetter = letter
    }
    val toggleWidgetShowHidden: () -> Unit = {
        if (bridge != null) bridge.onWidgetToggleShowHidden(item.id) else fallbackShowHidden = !fallbackShowHidden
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
    val headerBarRadius = (safeRadiusDp * 0.6f).roundToInt().coerceIn(0, safeRadiusDp).dp

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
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
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            barPosHolder.coords = coords
                            barPosHolder.rootPos = coords.positionInRoot()
                        }
                        .clip(RoundedCornerShape(headerBarRadius))
                        .background(palette.cardSurfaceElevated)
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
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(item.colSpan - 1, item.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(item.colSpan + 1, item.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(item.colSpan, item.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(item.colSpan, item.rowSpan + 1) }
                        IconButton(onClick = onRemoveCard, modifier = Modifier.size(26.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove App Drawer widget",
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onFinishResize, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                // Sleek App Drawer-style top handle strip: long-press or tap resize icon to resize/move; swipe down triggers Home swipe-down
                val handleSwipeAction = bridge?.onSwipeDownAtTop
                val handleSwipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
                val topStripShape = RoundedCornerShape(headerBarRadius.coerceAtLeast(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(topStripShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, topStripShape)
                        .pointerInput(handleSwipeAction, handleSwipeThresholdPx) {
                            if (handleSwipeAction == null) return@pointerInput
                            var pullDown = 0f
                            var triggered = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    pullDown = 0f
                                    triggered = false
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (triggered) return@detectVerticalDragGestures
                                    if (dragAmount > 0f) {
                                        pullDown += dragAmount
                                        if (pullDown >= handleSwipeThresholdPx) {
                                            triggered = true
                                            handleSwipeAction()
                                        }
                                    } else {
                                        pullDown = 0f
                                    }
                                }
                            )
                        }
                        .combinedClickable(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                scrollToTopTrigger++
                            },
                            onLongClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressCard()
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.borderStrong)
                    )
                    if (!state.settings.lockLayoutEditing) {
                        IconButton(
                            onClick = onLongPressCard,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp)
                                .size(22.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_resize),
                                contentDescription = "Resize or move App Drawer widget",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val canRegisterBounds = bridge != null && !bridge.isFullDrawerOpen && !isResizing
                AppDrawerOverlay(
                    state = state,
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
                    showHiddenItems = widgetShowHidden,
                    onToggleShowHiddenItems = toggleWidgetShowHidden,
                    autoFocusSearch = false,
                    refreshKey = refreshKey,
                    scrollToTopTrigger = scrollToTopTrigger,
                    isDraggingOverHome = bridge?.isDraggingOverHome == true,
                    isDraggingDrawerAppInDrawer = bridge != null && !bridge.isFullDrawerOpen && bridge.isDraggingDrawerAppInDrawer,
                    draggedAppKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.draggedAppKey else null,
                    draggedShortcutId = if (bridge != null && !bridge.isFullDrawerOpen) bridge.draggedShortcutId else null,
                    draggedContactLookupKey = if (bridge != null && !bridge.isFullDrawerOpen) bridge.draggedContactLookupKey else null,
                    hoverTarget = if (bridge != null && !bridge.isFullDrawerOpen) bridge.hoverTarget else null,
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
                    }
                )
            }
        }

        if (isResizing) {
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
        }
    }
}
