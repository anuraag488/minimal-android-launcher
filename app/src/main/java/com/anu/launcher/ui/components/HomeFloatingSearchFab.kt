package com.anu.launcher.ui.components

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DockTokens
import com.anu.launcher.ui.screens.AZ_PAD_ALL_SENTINEL
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AzPadHitResult
import com.anu.launcher.ui.screens.DrawerAzPadBoundsHolder
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.screens.DrawerFilterButton
import com.anu.launcher.ui.screens.DrawerOverflowMenuButton
import com.anu.launcher.ui.screens.DrawerSortButton
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop

private class DockSearchCoordsHolder {
    var coords: LayoutCoordinates? = null
    var lastRect: Rect? = null
}

/**
 * Customizable docked bottom bar for built-in widgets.
 * Supports dock controls (Search with swipe-up A–Z pad, App Drawer, Sort, Filter, Menu),
 * Launcher Actions (Lock Screen, Pull Notification, Status Bar, Recents, Notifications,
 * Notification History, Settings, Lock Apps Now), and Launcher Items (Apps, Folders,
 * Pinned Shortcuts, Contacts) in user-defined order.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LauncherBottomDockRow(
    state: LauncherState,
    azPadRows: List<List<DrawerAzPadCell>>,
    onLongPressDock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val widgetBridge = LocalBuiltinWidgetBridge.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = remember(iconShape) { iconComposeShape(iconShape) }
    val swipeUpTriggerPx = with(density) { 14.dp.toPx() }
    val azPadGapSlopPx = with(density) { 8.dp.toPx() }
    val coordsHolder = remember { DockSearchCoordsHolder() }
    val azBoundsHolder = remember { DrawerAzPadBoundsHolder() }
    var isAzPadActive by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }

    val latestAzRows by rememberUpdatedState(azPadRows)
    val latestDispatch by rememberUpdatedState(dispatch)
    val isEditLocked = state.settings.lockLayoutEditing

    val foldersCount = remember(state.folders) {
        state.folders.values.count { !SmartFolders.isSmartFolder(it.id) }
    }
    val addedItemsCount = remember(
        state.pinnedShortcuts,
        state.cachedContacts,
        state.drawerShortcutIds,
        state.pinnedDrawerItemOrder,
        state.drawerContactLookupKeys,
        state.folders,
        state.pages
    ) {
        state.collectAddedShortcuts().size + state.collectAddedContacts().size
    }
    val hiddenItemsCount = state.hiddenDrawerItemKeys.size
    val hasReorderableFavourites = remember(
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.cachedContacts
    ) {
        state.orderedPinnedDrawerItemTokens().size >= 2
    }

    val resolvedDockTokens = remember(
        state.settings.dockTokens,
        widgetBridge.appsByKey,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts
    ) {
        DockTokens.sanitize(state.settings.dockTokens).filter { tok ->
            when {
                tok in DockTokens.ALL_DOCK_CONTROLS -> true
                tok == DockTokens.ACTION_NOTIFICATION_HISTORY -> true
                DockTokens.actionFrom(tok) != null -> true
                DockTokens.appKeyFrom(tok) != null -> DockTokens.appKeyFrom(tok) in widgetBridge.appsByKey
                DockTokens.folderIdFrom(tok) != null -> {
                    val fid = DockTokens.folderIdFrom(tok)!!
                    fid in state.folders || SmartFolders.isSmartFolder(fid)
                }
                DockTokens.shortcutIdFrom(tok) != null -> DockTokens.shortcutIdFrom(tok) in state.pinnedShortcuts
                DockTokens.contactLookupKeyFrom(tok) != null -> DockTokens.contactLookupKeyFrom(tok) in state.cachedContacts
                else -> false
            }
        }.ifEmpty { DockTokens.DEFAULT_TOKENS }
    }

    val dockScale = DockAppearanceConfig.sanitizeIconSizePercent(state.settings.dockIconSizePercent) / 100f
    val btnSize = (44.dp * dockScale).coerceIn(30.dp, 58.dp)
    val glyphSize = (20.dp * dockScale).coerceIn(14.dp, 28.dp)
    val itemIconSize = (40.dp * dockScale).coerceIn(26.dp, 54.dp)

    val openDockCustomizer: () -> Unit = {
        if (!isEditLocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (onLongPressDock != null) onLongPressDock() else dispatch(LauncherCommand.OpenDockEditor)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val neededWidth = (btnSize + 6.dp) * resolvedDockTokens.size
        val needsHorizontalScroll = resolvedDockTokens.size > 6 || neededWidth > maxWidth
        val rowModifier = if (needsHorizontalScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (needsHorizontalScroll) {
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.SpaceEvenly
        }
    ) {
        resolvedDockTokens.forEach { token ->
            when {
                token == DockTokens.DOCK_SEARCH -> {
                    DockSearchButton(
                        btnShape = btnShape,
                        btnSize = btnSize,
                        glyphSize = glyphSize,
                        isAzPadActive = isAzPadActive,
                        onAzPadActiveChange = { isAzPadActive = it },
                        coordsHolder = coordsHolder,
                        azBoundsHolder = azBoundsHolder,
                        swipeUpTriggerPx = swipeUpTriggerPx,
                        azPadGapSlopPx = azPadGapSlopPx,
                        latestAzRows = { latestAzRows },
                        latestDispatch = { latestDispatch },
                        onLongPressDock = onLongPressDock,
                        isEditLocked = isEditLocked
                    )
                }

                token == DockTokens.DOCK_DRAWER -> {
                    DockIconButton(
                        iconRes = R.drawable.ic_apps,
                        contentDescription = "Open App Drawer (hold to customize dock)",
                        btnShape = btnShape,
                        btnSize = btnSize,
                        glyphSize = glyphSize,
                        onClick = { dispatch(LauncherCommand.OpenDrawer()) },
                        onLongClick = openDockCustomizer
                    )
                }

                token == DockTokens.DOCK_SORT -> {
                    DrawerSortButton(
                        sortMode = state.settings.drawerSortMode,
                        isAtTop = false,
                        btnSize = btnSize,
                        iconSize = glyphSize,
                        onSelectSortMode = { mode -> dispatch(LauncherCommand.OpenDrawer(sortMode = mode)) },
                        modifier = Modifier.wallpaperBlurBackdrop(shape = btnShape, enabled = true)
                    )
                }

                token == DockTokens.DOCK_FILTER -> {
                    DrawerFilterButton(
                        filterMode = DrawerFilterMode.ALL,
                        foldersCount = foldersCount,
                        addedItemsCount = addedItemsCount,
                        hiddenItemsCount = hiddenItemsCount,
                        isAtTop = false,
                        btnSize = btnSize,
                        iconSize = glyphSize,
                        onSelectFilterMode = { mode -> dispatch(LauncherCommand.OpenDrawer(filterMode = mode)) },
                        modifier = Modifier.wallpaperBlurBackdrop(shape = btnShape, enabled = true)
                    )
                }

                token == DockTokens.DOCK_MENU -> {
                    DrawerOverflowMenuButton(
                        overflowMenuExpanded = overflowMenuExpanded,
                        onOverflowExpandedChange = { overflowMenuExpanded = it },
                        onCreateDrawerFolder = { dispatch(LauncherCommand.OpenCreateDrawerFolder) },
                        isEditLocked = isEditLocked,
                        hasReorderablePinnedItems = hasReorderableFavourites,
                        onReorderPinnedItems = { dispatch(LauncherCommand.OpenReorderFavourites) },
                        onAddDrawerShortcut = { dispatch(LauncherCommand.OpenAddDrawerShortcut) },
                        onAddDrawerContact = { dispatch(LauncherCommand.OpenAddDrawerContact) },
                        onCreateContact = { dispatch(LauncherCommand.RequestCreateContact) },
                        onCustomizeDock = { dispatch(LauncherCommand.OpenDockEditor) },
                        onOpenSettings = { dispatch(LauncherCommand.OpenSettings()) },
                        onBackupLayout = { dispatch(LauncherCommand.RequestBackupLayout) },
                        onRestoreLayout = { dispatch(LauncherCommand.RequestRestoreLayout) },
                        isAtTop = false,
                        btnSize = btnSize,
                        iconSize = glyphSize,
                        modifier = Modifier.wallpaperBlurBackdrop(shape = btnShape, enabled = true)
                    )
                }

                token == DockTokens.ACTION_NOTIFICATION_HISTORY -> {
                    DockIconButton(
                        iconRes = R.drawable.ic_history,
                        contentDescription = "Notification History (hold to customize dock)",
                        btnShape = btnShape,
                        btnSize = btnSize,
                        glyphSize = glyphSize,
                        onClick = { dispatch(LauncherCommand.OpenNotificationHistory) },
                        onLongClick = openDockCustomizer
                    )
                }

                DockTokens.actionFrom(token) != null -> {
                    val action = DockTokens.actionFrom(token)!!
                    DockIconButton(
                        iconRes = launcherActionIconRes(action),
                        contentDescription = "${action.label} (hold to customize dock)",
                        btnShape = btnShape,
                        btnSize = btnSize,
                        glyphSize = glyphSize,
                        onClick = { dispatch(LauncherCommand.ExecuteLauncherAction(action)) },
                        onLongClick = openDockCustomizer
                    )
                }

                DockTokens.appKeyFrom(token) != null -> {
                    val appKey = DockTokens.appKeyFrom(token)!!
                    val app = widgetBridge.appsByKey[appKey]
                    if (app != null) {
                        var itemRect by remember(token) { mutableStateOf<Rect?>(null) }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(btnShape)
                                .onGloballyPositioned { itemRect = it.boundsInRoot() }
                                .combinedClickable(
                                    onClick = { widgetBridge.onLaunchApp(app) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        widgetBridge.longPressTile(ItemsWidgetTile.AppTile(app, false), itemRect)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIconImage(
                                app = app,
                                size = itemIconSize,
                                iconShape = iconShape,
                                showNotificationBadge = true
                            )
                        }
                    }
                }

                DockTokens.folderIdFrom(token) != null -> {
                    val folderId = DockTokens.folderIdFrom(token)!!
                    val effectiveKeys = if (folderId == SmartFolders.OTHER_APPS_ID) {
                        SmartFolders.personalAndCloneAppKeys(widgetBridge.appsByKey)
                    } else {
                        widgetBridge.appsByKey.keys
                    }
                    val folder = state.resolveFolder(
                        folderId = folderId,
                        availableAppKeys = effectiveKeys,
                        notifiedAppKeys = widgetBridge.notifiedAppKeys
                    )
                    if (folder != null) {
                        var itemRect by remember(token) { mutableStateOf<Rect?>(null) }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(btnShape)
                                .onGloballyPositioned { itemRect = it.boundsInRoot() }
                                .combinedClickable(
                                    onClick = { widgetBridge.onOpenFolder(folder, itemRect) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        widgetBridge.longPressTile(ItemsWidgetTile.FolderTile(folder, state.isFolderLinked(folder.id)), itemRect)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            FolderPreviewIcon(
                                folder = folder,
                                appsByKey = widgetBridge.appsByKey,
                                isLinked = state.isFolderLinked(folder.id),
                                size = itemIconSize,
                                iconShape = iconShape,
                                pinnedShortcuts = state.pinnedShortcuts,
                                shortcutIcons = widgetBridge.shortcutIcons,
                                cachedContacts = state.cachedContacts,
                                cachedContactPhotos = widgetBridge.cachedContactPhotos,
                                showNotificationBadge = true
                            )
                        }
                    }
                }

                DockTokens.shortcutIdFrom(token) != null -> {
                    val scId = DockTokens.shortcutIdFrom(token)!!
                    val sc = state.pinnedShortcuts[scId]
                    if (sc != null) {
                        var itemRect by remember(token) { mutableStateOf<Rect?>(null) }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(btnShape)
                                .onGloballyPositioned { itemRect = it.boundsInRoot() }
                                .combinedClickable(
                                    onClick = { widgetBridge.onLaunchShortcut(sc) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        widgetBridge.longPressTile(ItemsWidgetTile.ShortcutTile(sc, false), itemRect)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = widgetBridge.shortcutIcons[sc.id],
                                parentAppIcon = widgetBridge.appIconByPackage[sc.packageName],
                                size = itemIconSize,
                                iconShape = iconShape
                            )
                        }
                    }
                }

                DockTokens.contactLookupKeyFrom(token) != null -> {
                    val lk = DockTokens.contactLookupKeyFrom(token)!!
                    val contact = state.cachedContacts[lk]
                    if (contact != null) {
                        var itemRect by remember(token) { mutableStateOf<Rect?>(null) }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(btnShape)
                                .onGloballyPositioned { itemRect = it.boundsInRoot() }
                                .combinedClickable(
                                    onClick = { widgetBridge.onOpenContact(contact) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        widgetBridge.longPressTile(ItemsWidgetTile.ContactTile(contact), itemRect)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = widgetBridge.cachedContactPhotos[contact.lookupKey],
                                size = itemIconSize,
                                iconShape = iconShape,
                                contactLookupKey = contact.lookupKey
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockIconButton(
    iconRes: Int,
    contentDescription: String,
    btnShape: Shape,
    btnSize: Dp = 44.dp,
    glyphSize: Dp = 20.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .size(btnSize)
            .wallpaperBlurBackdrop(shape = btnShape, enabled = true)
            .then(
                if (palette.isTransparentTheme) {
                    Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = btnShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = 1.dp,
                        elevatedSheen = false
                    )
                } else {
                    Modifier
                        .clip(btnShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(1.dp, palette.borderSubtle, btnShape)
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(glyphSize)
        )
    }
}

@Composable
private fun DockSearchButton(
    btnShape: Shape,
    btnSize: Dp = 44.dp,
    glyphSize: Dp = 20.dp,
    isAzPadActive: Boolean,
    onAzPadActiveChange: (Boolean) -> Unit,
    coordsHolder: DockSearchCoordsHolder,
    azBoundsHolder: DrawerAzPadBoundsHolder,
    swipeUpTriggerPx: Float,
    azPadGapSlopPx: Float,
    latestAzRows: () -> List<List<DrawerAzPadCell>>,
    latestDispatch: () -> (LauncherCommand) -> Unit,
    onLongPressDock: (() -> Unit)? = null,
    isEditLocked: Boolean
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val latestIsLocked by rememberUpdatedState(isEditLocked)
    val latestOnLongPressDock by rememberUpdatedState(onLongPressDock)
    Box(
        modifier = Modifier
            .size(btnSize)
            .wallpaperBlurBackdrop(shape = btnShape, enabled = true)
            .then(
                if (palette.isTransparentTheme) {
                    Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = btnShape,
                        surfaceColor = if (isAzPadActive) palette.primaryContainer else palette.cardSurfaceSubtle,
                        borderWidth = if (isAzPadActive) 1.5.dp else 1.dp,
                        elevatedSheen = false
                    )
                } else {
                    Modifier
                        .clip(btnShape)
                        .background(if (isAzPadActive) palette.primaryContainer else palette.cardSurfaceSubtle)
                        .border(
                            width = if (isAzPadActive) 1.5.dp else 1.dp,
                            color = if (isAzPadActive) palette.primary else palette.borderSubtle,
                            shape = btnShape
                        )
                }
            )
            .onGloballyPositioned { coords ->
                coordsHolder.coords = coords
                coordsHolder.lastRect = coords.boundsInRoot()
            }
            .pointerInput(swipeUpTriggerPx, azPadGapSlopPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startPos = down.position
                    val startTime = SystemClock.uptimeMillis()
                    val longPressMs = 320L
                    var pointerDown = true
                    var inAzPad = false
                    var handled = false
                    var hoveredLetter: String? = null
                    var hasEnteredPad = false
                    var openedBtnRect: Rect? = null

                    fun currentButtonRect(): Rect? {
                        val c = coordsHolder.coords
                        return if (c != null && c.isAttached) c.boundsInRoot() else coordsHolder.lastRect
                    }

                    try {
                        while (pointerDown && !inAzPad && !handled) {
                            val elapsed = SystemClock.uptimeMillis() - startTime
                            val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                            val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                            if (event == null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!latestIsLocked) {
                                    val lp = latestOnLongPressDock
                                    if (lp != null) lp() else latestDispatch()(LauncherCommand.OpenDockEditor)
                                } else {
                                    latestDispatch()(LauncherCommand.OpenSettings(LauncherSettingsSection.HOME))
                                }
                                handled = true
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                change?.consume()
                                pointerDown = false
                                break
                            }
                            val dx = change.position.x - startPos.x
                            val dyUp = startPos.y - change.position.y
                            if (dyUp >= swipeUpTriggerPx && dyUp > kotlin.math.abs(dx) * 1.15f) {
                                change.consume()
                                val rows = latestAzRows()
                                if (rows.isNotEmpty()) {
                                    inAzPad = true
                                    onAzPadActiveChange(true)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openedBtnRect = currentButtonRect()
                                    latestDispatch()(
                                        LauncherCommand.UpdateAzPadOverlay(
                                            ActiveAzPadOverlayState(
                                                rows = rows,
                                                hoveredLabel = null,
                                                activeAzLetter = null,
                                                anchorButtonRect = openedBtnRect,
                                                boundsHolder = azBoundsHolder
                                            )
                                        )
                                    )
                                } else {
                                    latestDispatch()(LauncherCommand.OpenDrawer(autoFocusSearch = true))
                                    handled = true
                                }
                                break
                            }
                        }

                        if (!inAzPad && !handled) {
                            latestDispatch()(LauncherCommand.OpenDrawer(autoFocusSearch = true))
                            return@awaitEachGesture
                        }

                        while (pointerDown) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                change?.consume()
                                pointerDown = false
                                break
                            }
                            change.consume()
                            if (!inAzPad) continue
                            val coords = coordsHolder.coords
                            if (coords == null || !coords.isAttached) continue
                            val rootPos = coords.localToRoot(change.position)
                            val btnRect = openedBtnRect
                            val rows = latestAzRows()
                            when (val hit = azBoundsHolder.hitTest(rootPos, rows, azPadGapSlopPx)) {
                                AzPadHitResult.NotLaidOut -> Unit
                                is AzPadHitResult.Cell -> {
                                    hasEnteredPad = true
                                    if (hit.cell.hasMatches && hoveredLetter != hit.cell.label) {
                                        hoveredLetter = hit.cell.label
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestDispatch()(
                                            LauncherCommand.UpdateAzPadOverlay(
                                                ActiveAzPadOverlayState(
                                                    rows = rows,
                                                    hoveredLabel = hoveredLetter,
                                                    activeAzLetter = hoveredLetter,
                                                    anchorButtonRect = btnRect,
                                                    boundsHolder = azBoundsHolder
                                                )
                                            )
                                        )
                                    }
                                }
                                AzPadHitResult.InsideEmpty -> {
                                    hasEnteredPad = true
                                }
                                AzPadHitResult.OutsidePad -> {
                                    val padRect = azBoundsHolder.padRect
                                    val swipedAway = padRect != null && (
                                        rootPos.x < padRect.left ||
                                            rootPos.x > padRect.right ||
                                            rootPos.y < padRect.top ||
                                            (btnRect != null && rootPos.y > btnRect.bottom)
                                        )
                                    if ((hasEnteredPad || swipedAway) && hoveredLetter != AZ_PAD_ALL_SENTINEL) {
                                        hoveredLetter = AZ_PAD_ALL_SENTINEL
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestDispatch()(
                                            LauncherCommand.UpdateAzPadOverlay(
                                                ActiveAzPadOverlayState(
                                                    rows = rows,
                                                    hoveredLabel = AZ_PAD_ALL_SENTINEL,
                                                    activeAzLetter = null,
                                                    anchorButtonRect = btnRect,
                                                    boundsHolder = azBoundsHolder
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        if (inAzPad) {
                            val chosen = hoveredLetter?.takeIf { it != AZ_PAD_ALL_SENTINEL }
                            if (chosen != null) {
                                latestDispatch()(LauncherCommand.OpenDrawer(azLetter = chosen))
                            }
                        }
                    } finally {
                        if (inAzPad) {
                            onAzPadActiveChange(false)
                            latestDispatch()(LauncherCommand.UpdateAzPadOverlay(null))
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = "Search (tap to search, swipe up for A–Z pad, hold to customize dock)",
            tint = if (isAzPadActive) palette.onPrimaryContainer else palette.textPrimary,
            modifier = Modifier.size(glyphSize)
        )
    }
}
