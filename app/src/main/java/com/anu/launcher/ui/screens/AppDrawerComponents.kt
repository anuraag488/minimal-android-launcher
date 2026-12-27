package com.anu.launcher.ui.screens
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.runQuietly

import androidx.compose.ui.input.pointer.PointerEventPass

import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DrawerBarTokens
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.ui.components.launcherActionIconRes
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.launcherLongPressDrag
import com.anu.launcher.ui.components.LauncherPopupMenu
import com.anu.launcher.ui.components.LauncherPopupMenuDivider
import com.anu.launcher.ui.components.LauncherPopupMenuItem
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.frostedGlassSurface
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.ContactDynamicActionKind
import com.anu.launcher.ui.components.LocalOnLaunchContactDynamicAction

private class DrawerTilePositionHolder {
    var coords: LayoutCoordinates? = null
    var rootPosition: Offset = Offset.Zero
    var lastBounds: Rect? = null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerSearchAndOverflowRow(
    searchQuery: String,
    isSearchExpanded: Boolean = true,
    onExpandSearch: () -> Unit = {},
    onCollapseSearch: () -> Unit = {},
    isSearchFocused: Boolean,
    searchFocusRequester: FocusRequester,
    overflowMenuExpanded: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onClearSearchFocus: (() -> Unit)? = null,
    useBuiltInKeyboard: Boolean = false,
    activeKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    isBuiltInKeyboardOpen: Boolean = false,
    canSwitchToBuiltInKeyboard: Boolean = false,
    onActivateBuiltInKeyboard: (() -> Unit)? = null,
    onSwitchBuiltInKeyboardMode: ((DrawerKeyboardMode) -> Unit)? = null,
    onSearchSubmit: () -> Unit,
    azPadRows: List<List<DrawerAzPadCell>> = emptyList(),
    activeAzLetter: String? = null,
    onSelectAzLetter: ((String?) -> Unit)? = null,
    onUpdateAzPadOverlay: ((ActiveAzPadOverlayState?) -> Unit)? = null,
    filterMode: DrawerFilterMode = DrawerFilterMode.ALL,
    foldersCount: Int = 0,
    addedItemsCount: Int = 0,
    hiddenItemsCount: Int = 0,
    onSelectFilterMode: (DrawerFilterMode) -> Unit = {},
    sortMode: DrawerSortMode = DrawerSortMode.SMART,
    onSelectSortMode: (DrawerSortMode) -> Unit = {},
    isAtTop: Boolean = true,
    onOverflowExpandedChange: (Boolean) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    isEditLocked: Boolean = false,
    hasReorderablePinnedItems: Boolean = false,
    onReorderPinnedItems: () -> Unit = {},
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    drawerViewType: DrawerViewType? = null,
    onSelectViewType: ((DrawerViewType) -> Unit)? = null,
    onOpenDrawerSections: (() -> Unit)? = null,
    onCustomizeDrawerBar: (() -> Unit)? = null,
    onCloseDrawer: (() -> Unit)? = null,
    onExecuteLauncherAction: ((LauncherActionType) -> Unit)? = null,
    onOpenNotificationHistory: (() -> Unit)? = null,
    barTokens: List<String> = DrawerBarTokens.DEFAULT_TOKENS,
    barIconSizePercent: Int = DockAppearanceConfig.DEFAULT_ICON_SIZE_PERCENT,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val iconShape = LocalLauncherIconShape.current
    val appDrawerCornerOverrideDp = LocalSurfaceColorOverrides.current.appDrawer.cornerRadiusDp
    val compactBtnShape = remember(iconShape, appDrawerCornerOverrideDp) {
        appDrawerCornerOverrideDp?.let { RoundedCornerShape(it.coerceIn(0, 32).dp) }
            ?: iconComposeShape(iconShape)
    }
    val searchBarRadiusDp = (appDrawerCornerOverrideDp ?: LocalLauncherCornerRadiusDp.current).coerceIn(0, 22)
    val searchBarShape = remember(searchBarRadiusDp) { RoundedCornerShape(searchBarRadiusDp.dp) }
    val resolvedBarTokens = remember(barTokens) { DrawerBarTokens.sanitize(barTokens) }
    val barScale = DockAppearanceConfig.sanitizeIconSizePercent(barIconSizePercent) / 100f
    val barHeight = (44.dp * barScale).coerceIn(32.dp, 58.dp)
    val iconSize = (20.dp * barScale).coerceIn(14.dp, 28.dp)
    val swipeUpTriggerPx = with(density) { 16.dp.toPx() }
    val azPadGapSlopPx = with(density) { 8.dp.toPx() }
    val azBoundsHolder = remember { DrawerAzPadBoundsHolder() }
    val searchBarCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val searchBarRectHolder = remember { arrayOfNulls<Rect>(1) }
    var isAzPadDragging by remember { mutableStateOf(false) }

    val latestAzRows by rememberUpdatedState(azPadRows)
    val latestActiveAzLetter by rememberUpdatedState(activeAzLetter)
    val latestOnSelectAzLetter by rememberUpdatedState(onSelectAzLetter)
    val latestOnUpdateAzPadOverlay by rememberUpdatedState(onUpdateAzPadOverlay)
    val azSwipeEnabled = onSelectAzLetter != null && onUpdateAzPadOverlay != null
    val azSwipeModifier = if (azSwipeEnabled) {
        Modifier.pointerInput(swipeUpTriggerPx, azPadGapSlopPx) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                val startPos = down.position
                var inAzPad = false
                var openedBarRect: Rect? = null

                try {
                    while (!inAzPad) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val dx = change.position.x - startPos.x
                        val dyUp = startPos.y - change.position.y
                        if (
                            latestAzRows.isNotEmpty() &&
                            dyUp >= swipeUpTriggerPx &&
                            dyUp > kotlin.math.abs(dx) * 1.15f
                        ) {
                            change.consume()
                            inAzPad = true
                            isAzPadDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val c = searchBarCoordsHolder[0]
                            openedBarRect = if (c != null && c.isAttached) c.boundsInRoot() else searchBarRectHolder[0]
                            latestOnUpdateAzPadOverlay?.invoke(
                                ActiveAzPadOverlayState(
                                    rows = latestAzRows,
                                    hoveredLabel = null,
                                    activeAzLetter = latestActiveAzLetter,
                                    anchorButtonRect = openedBarRect,
                                    boundsHolder = azBoundsHolder
                                )
                            )
                            break
                        }
                    }

                    if (inAzPad) {
                        val chosen = trackAzPadSelection(
                            pointerId = down.id,
                            pass = PointerEventPass.Initial,
                            azBoundsHolder = azBoundsHolder,
                            anchorRect = openedBarRect,
                            gapSlopPx = azPadGapSlopPx,
                            haptic = haptic,
                            readCoords = { searchBarCoordsHolder[0] },
                            readRows = { latestAzRows },
                            onUpdateOverlay = { overlay -> latestOnUpdateAzPadOverlay?.invoke(overlay) }
                        )
                        if (chosen != null) {
                            latestOnSelectAzLetter?.invoke(chosen)
                        }
                    }
                } finally {
                    if (inAzPad) {
                        isAzPadDragging = false
                        latestOnUpdateAzPadOverlay?.invoke(null)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val showExpandedField = isSearchExpanded || searchQuery.isNotEmpty() || isSearchFocused

    @Composable
    fun RenderQuickActionButton(
        iconRes: Int,
        contentDescription: String,
        onClick: () -> Unit
    ) {
        Box(
            modifier = Modifier
                .size(barHeight)
                .clip(compactBtnShape)
                .background(palette.cardSurfaceSubtle)
                .border(1.dp, palette.borderSubtle, compactBtnShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        if (!isEditLocked && onCustomizeDrawerBar != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCustomizeDrawerBar()
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
    }

    if (!showExpandedField) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val neededW = barHeight * resolvedBarTokens.size + 8.dp * (resolvedBarTokens.size - 1).coerceAtLeast(0)
            val needsScroll = neededW > maxWidth
            Row(
                modifier = if (needsScroll) {
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (needsScroll) {
                    Arrangement.spacedBy(8.dp)
                } else {
                    Arrangement.SpaceEvenly
                }
            ) {
                resolvedBarTokens.forEach { tok ->
                    key(tok) {
                    when {
                        tok == DrawerBarTokens.DRAWER_SEARCH -> {
                            val searchBtnActive = isAzPadDragging || activeAzLetter != null
                            Box(
                                modifier = Modifier
                                    .size(barHeight)
                                    .clip(compactBtnShape)
                                    .background(if (searchBtnActive) palette.primaryContainer else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (searchBtnActive) 1.5.dp else 1.dp,
                                        color = if (searchBtnActive) palette.primary else palette.borderSubtle,
                                        shape = compactBtnShape
                                    )
                                    .onGloballyPositioned { coords ->
                                        searchBarCoordsHolder[0] = coords
                                        searchBarRectHolder[0] = coords.boundsInRoot()
                                    }
                                    .then(azSwipeModifier)
                                    .clickable { onExpandSearch() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_search),
                                    contentDescription = "Search (tap to search, swipe up for A–Z pad)",
                                    tint = if (searchBtnActive) palette.onPrimaryContainer else palette.textPrimary,
                                    modifier = Modifier.size(iconSize)
                                )
                            }
                        }
                        tok == DrawerBarTokens.DRAWER_SORT -> {
                            DrawerSortButton(
                                sortMode = sortMode,
                                isAtTop = isAtTop,
                                btnSize = barHeight,
                                iconSize = iconSize,
                                btnShapeOverride = compactBtnShape,
                                onSelectSortMode = onSelectSortMode
                            )
                        }
                        tok == DrawerBarTokens.DRAWER_FILTER -> {
                            DrawerFilterButton(
                                filterMode = filterMode,
                                foldersCount = foldersCount,
                                addedItemsCount = addedItemsCount,
                                hiddenItemsCount = hiddenItemsCount,
                                isAtTop = isAtTop,
                                btnSize = barHeight,
                                iconSize = iconSize,
                                btnShapeOverride = compactBtnShape,
                                onSelectFilterMode = onSelectFilterMode
                            )
                        }
                        tok == DrawerBarTokens.DRAWER_MENU -> {
                            DrawerOverflowMenuButton(
                                overflowMenuExpanded = overflowMenuExpanded,
                                onOverflowExpandedChange = onOverflowExpandedChange,
                                onCreateDrawerFolder = onCreateDrawerFolder,
                                isEditLocked = isEditLocked,
                                hasReorderablePinnedItems = hasReorderablePinnedItems,
                                onReorderPinnedItems = onReorderPinnedItems,
                                onAddDrawerShortcut = onAddDrawerShortcut,
                                onAddDrawerContact = onAddDrawerContact,
                                onCreateContact = onCreateContact,
                                onCustomizeDrawerBar = onCustomizeDrawerBar,
                                drawerViewType = drawerViewType,
                                onSelectViewType = onSelectViewType,
                                onOpenDrawerSections = onOpenDrawerSections,
                                onOpenSettings = onOpenSettings,
                                onBackupLayout = onBackupLayout,
                                onRestoreLayout = onRestoreLayout,
                                isAtTop = isAtTop,
                                btnSize = barHeight,
                                iconSize = iconSize,
                                btnShapeOverride = compactBtnShape
                            )
                        }
                        tok == DrawerBarTokens.DRAWER_CLOSE -> {
                            RenderQuickActionButton(
                                iconRes = R.drawable.ic_close,
                                contentDescription = "Close App Drawer",
                                onClick = { onCloseDrawer?.invoke() }
                            )
                        }
                        tok == DrawerBarTokens.ACTION_NOTIFICATION_HISTORY -> {
                            RenderQuickActionButton(
                                iconRes = R.drawable.ic_history,
                                contentDescription = "Notification History",
                                onClick = { onOpenNotificationHistory?.invoke() }
                            )
                        }
                        DrawerBarTokens.actionFrom(tok) != null -> {
                            val action = DrawerBarTokens.actionFrom(tok)!!
                            RenderQuickActionButton(
                                iconRes = launcherActionIconRes(action),
                                contentDescription = action.label,
                                onClick = { onExecuteLauncherAction?.invoke(action) }
                            )
                        }
                    }
                    }
                }
            }
        }
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .clip(searchBarShape)
                    .background(
                        when {
                            isAzPadDragging -> palette.primaryContainer
                            isSearchFocused -> palette.cardSurfaceElevated
                            else -> palette.cardSurfaceSubtle
                        }
                    )
                    .border(
                        width = if (isSearchFocused || isAzPadDragging) 1.5.dp else 1.dp,
                        color = if (isSearchFocused || isAzPadDragging) palette.primary else palette.borderSubtle,
                        shape = searchBarShape
                    )
                    .onGloballyPositioned { coords ->
                        searchBarCoordsHolder[0] = coords
                        searchBarRectHolder[0] = coords.boundsInRoot()
                    }
                    .then(azSwipeModifier)
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = "Search (tap to type, swipe up for A–Z pad)",
                tint = if (isSearchFocused || isAzPadDragging) palette.primary else palette.textMuted,
                modifier = Modifier
                    .size(iconSize)
                    .clickable {
                        if (useBuiltInKeyboard && onActivateBuiltInKeyboard != null) {
                            onActivateBuiltInKeyboard()
                        } else {
                            runQuietly { searchFocusRequester.requestFocus() }
                        }
                    }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (useBuiltInKeyboard && onActivateBuiltInKeyboard != null) {
                            Modifier.clickable(onClick = onActivateBuiltInKeyboard)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                if (useBuiltInKeyboard) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = if (activeKeyboardMode == DrawerKeyboardMode.T9) {
                                    "T9 search apps, contacts…"
                                } else {
                                    stringResource(R.string.search_apps_placeholder)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textHint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = searchQuery,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isBuiltInKeyboardOpen) {
                            Spacer(modifier = Modifier.width(1.dp))
                            Box(
                                modifier = Modifier
                                    .width(1.75.dp)
                                    .height(17.dp)
                                    .background(palette.primary)
                            )
                        }
                    }
                } else {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_apps_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val textFieldState = rememberTextFieldState(initialText = searchQuery)
                    val latestSearchQuery by rememberUpdatedState(searchQuery)
                    val latestOnSearchQueryChange by rememberUpdatedState(onSearchQueryChange)
                    LaunchedEffect(searchQuery) {
                        if (textFieldState.text.toString() != searchQuery) {
                            textFieldState.setTextAndPlaceCursorAtEnd(searchQuery)
                        }
                    }
                    LaunchedEffect(textFieldState) {
                        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
                            if (typed != latestSearchQuery) {
                                latestOnSearchQueryChange(typed)
                            }
                        }
                    }
                    BasicTextField(
                        state = textFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = { onSearchSubmit() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .onFocusChanged { onSearchFocusChanged(it.isFocused) }
                    )
                }
            }
            if (onSwitchBuiltInKeyboardMode != null && (useBuiltInKeyboard || canSwitchToBuiltInKeyboard)) {
                val pillLabel = when (activeKeyboardMode) {
                    DrawerKeyboardMode.T9 -> "T9"
                    DrawerKeyboardMode.QWERTY -> "ABC"
                    DrawerKeyboardMode.SYSTEM -> "KB"
                }
                val nextMode = when (activeKeyboardMode) {
                    DrawerKeyboardMode.T9 -> DrawerKeyboardMode.QWERTY
                    DrawerKeyboardMode.QWERTY -> DrawerKeyboardMode.T9
                    DrawerKeyboardMode.SYSTEM -> DrawerKeyboardMode.QWERTY
                }
                Box(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(if (useBuiltInKeyboard && isBuiltInKeyboardOpen) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = 0.75.dp,
                            color = if (useBuiltInKeyboard && isBuiltInKeyboardOpen) palette.primary else palette.borderSubtle,
                            shape = PillShape
                        )
                        .clickable { onSwitchBuiltInKeyboardMode(nextMode) }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (useBuiltInKeyboard && isBuiltInKeyboardOpen) palette.onPrimaryContainer else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
            IconButton(
                onClick = {
                    if (searchQuery.isNotEmpty()) {
                        onSearchQueryChange("")
                    } else {
                        onClearSearchFocus?.invoke()
                        onCollapseSearch()
                    }
                },
                modifier = Modifier.size(32.dp)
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
                        contentDescription = if (searchQuery.isNotEmpty()) {
                            stringResource(R.string.cancel)
                        } else {
                            "Close search"
                        },
                        tint = palette.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        if (DrawerBarTokens.DRAWER_SORT in resolvedBarTokens) {
            DrawerSortButton(
                sortMode = sortMode,
                isAtTop = isAtTop,
                btnSize = barHeight,
                iconSize = iconSize,
                btnShapeOverride = compactBtnShape,
                onSelectSortMode = onSelectSortMode
            )
        }
        if (DrawerBarTokens.DRAWER_FILTER in resolvedBarTokens) {
            DrawerFilterButton(
                filterMode = filterMode,
                foldersCount = foldersCount,
                addedItemsCount = addedItemsCount,
                hiddenItemsCount = hiddenItemsCount,
                isAtTop = isAtTop,
                btnSize = barHeight,
                iconSize = iconSize,
                btnShapeOverride = compactBtnShape,
                onSelectFilterMode = onSelectFilterMode
            )
        }
        if (DrawerBarTokens.DRAWER_MENU in resolvedBarTokens) {
            DrawerOverflowMenuButton(
                overflowMenuExpanded = overflowMenuExpanded,
                onOverflowExpandedChange = onOverflowExpandedChange,
                onCreateDrawerFolder = onCreateDrawerFolder,
                isEditLocked = isEditLocked,
                hasReorderablePinnedItems = hasReorderablePinnedItems,
                onReorderPinnedItems = onReorderPinnedItems,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onCustomizeDrawerBar = onCustomizeDrawerBar,
                drawerViewType = drawerViewType,
                onSelectViewType = onSelectViewType,
                onOpenDrawerSections = onOpenDrawerSections,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout,
                isAtTop = isAtTop,
                btnSize = barHeight,
                iconSize = iconSize,
                btnShapeOverride = compactBtnShape
            )
        }
    }
}

@Composable
internal fun DrawerSortButton(
    sortMode: DrawerSortMode,
    isAtTop: Boolean = false,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    highlighted: Boolean = false,
    btnSize: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    btnShapeOverride: Shape? = null,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = btnShapeOverride ?: remember(iconShape) { iconComposeShape(iconShape) }
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    fun setExpanded(next: Boolean) {
        if (onExpandedChange != null) {
            onExpandedChange(next)
        } else {
            internalExpanded = next
        }
    }
    val transitions = LocalLauncherTransitions.current
    val isActive = highlighted || expanded || sortMode != DrawerSortMode.SMART
    val bgColor by animateColorAsState(
        targetValue = if (isActive) palette.primaryContainer else palette.cardSurfaceSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_sort_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_sort_border"
    )

    Box(modifier = modifier.size(btnSize)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (palette.isTransparentTheme && !isActive) {
                        Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = btnShape,
                            surfaceColor = bgColor,
                            borderWidth = 1.dp,
                            elevatedSheen = false
                        )
                    } else {
                        Modifier
                            .clip(btnShape)
                            .background(bgColor)
                            .border(
                                width = if (highlighted) 2.dp else if (isActive) 1.5.dp else 1.dp,
                                color = borderColor,
                                shape = btnShape
                            )
                    }
                )
                .clickable { setExpanded(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sort),
                contentDescription = "Sort apps (${sortMode.label})",
                tint = if (isActive) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }

        LauncherPopupMenu(
            expanded = expanded,
            onDismissRequest = { setExpanded(false) },
            alignment = if (isAtTop) Alignment.TopEnd else Alignment.BottomEnd
        ) {
            DrawerSortMode.entries.forEach { mode ->
                val iconRes = when (mode) {
                    DrawerSortMode.SMART -> R.drawable.ic_star
                    DrawerSortMode.NAME -> R.drawable.ic_sort
                    DrawerSortMode.RECENTLY_INSTALLED -> R.drawable.ic_add
                    DrawerSortMode.RECENTLY_UPDATED -> R.drawable.ic_refresh
                }
                LauncherPopupMenuItem(
                    text = mode.label,
                    iconRes = iconRes,
                    selected = sortMode == mode,
                    onClick = {
                        setExpanded(false)
                        onSelectSortMode(mode)
                    }
                )
            }
        }
    }
}

@Composable
internal fun DrawerFilterButton(
    filterMode: DrawerFilterMode,
    foldersCount: Int,
    addedItemsCount: Int,
    hiddenItemsCount: Int,
    isAtTop: Boolean = false,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    highlighted: Boolean = false,
    btnSize: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    btnShapeOverride: Shape? = null,
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = btnShapeOverride ?: remember(iconShape) { iconComposeShape(iconShape) }
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    fun setExpanded(next: Boolean) {
        if (onExpandedChange != null) {
            onExpandedChange(next)
        } else {
            internalExpanded = next
        }
    }
    val transitions = LocalLauncherTransitions.current
    val isActive = highlighted || expanded || filterMode != DrawerFilterMode.ALL
    val bgColor by animateColorAsState(
        targetValue = if (isActive) palette.primaryContainer else palette.cardSurfaceSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_filter_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_filter_border"
    )

    Box(modifier = modifier.size(btnSize)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (palette.isTransparentTheme && !isActive) {
                        Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = btnShape,
                            surfaceColor = bgColor,
                            borderWidth = 1.dp,
                            elevatedSheen = false
                        )
                    } else {
                        Modifier
                            .clip(btnShape)
                            .background(bgColor)
                            .border(
                                width = if (highlighted) 2.dp else if (isActive) 1.5.dp else 1.dp,
                                color = borderColor,
                                shape = btnShape
                            )
                    }
                )
                .clickable { setExpanded(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_filter_list),
                contentDescription = "Filter drawer (${filterMode.label})",
                tint = if (isActive) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
        if (isActive || hiddenItemsCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isActive) palette.onPrimaryContainer else palette.primary)
            )
        }

        LauncherPopupMenu(
            expanded = expanded,
            onDismissRequest = { setExpanded(false) },
            alignment = if (isAtTop) Alignment.TopEnd else Alignment.BottomEnd
        ) {
            LauncherPopupMenuItem(
                text = DrawerFilterMode.ALL.label,
                iconRes = R.drawable.ic_apps,
                selected = filterMode == DrawerFilterMode.ALL,
                onClick = {
                    setExpanded(false)
                    onSelectFilterMode(DrawerFilterMode.ALL)
                }
            )
            LauncherPopupMenuItem(
                text = DrawerFilterMode.FOLDERS.label,
                iconRes = R.drawable.ic_folder,
                selected = filterMode == DrawerFilterMode.FOLDERS,
                badgeText = foldersCount.toString(),
                onClick = {
                    setExpanded(false)
                    onSelectFilterMode(DrawerFilterMode.FOLDERS)
                }
            )
            LauncherPopupMenuItem(
                text = DrawerFilterMode.ADDED.label,
                iconRes = R.drawable.ic_shortcut,
                selected = filterMode == DrawerFilterMode.ADDED,
                badgeText = addedItemsCount.toString(),
                onClick = {
                    setExpanded(false)
                    onSelectFilterMode(DrawerFilterMode.ADDED)
                }
            )
            LauncherPopupMenuItem(
                text = DrawerFilterMode.HIDDEN.label,
                iconRes = R.drawable.ic_visibility_off,
                selected = filterMode == DrawerFilterMode.HIDDEN,
                badgeText = hiddenItemsCount.toString(),
                onClick = {
                    setExpanded(false)
                    onSelectFilterMode(DrawerFilterMode.HIDDEN)
                }
            )
        }
    }
}

@Composable
internal fun DrawerOverflowMenuButton(
    overflowMenuExpanded: Boolean,
    onOverflowExpandedChange: (Boolean) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    isEditLocked: Boolean = false,
    hasReorderablePinnedItems: Boolean = false,
    onReorderPinnedItems: () -> Unit = {},
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onCustomizeDock: (() -> Unit)? = null,
    onCustomizeDrawerBar: (() -> Unit)? = null,
    drawerViewType: DrawerViewType? = null,
    onSelectViewType: ((DrawerViewType) -> Unit)? = null,
    onOpenDrawerSections: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    isAtTop: Boolean = false,
    highlighted: Boolean = false,
    btnSize: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    btnShapeOverride: Shape? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = btnShapeOverride ?: remember(iconShape) { iconComposeShape(iconShape) }
    val transitions = LocalLauncherTransitions.current
    val isActive = highlighted || overflowMenuExpanded
    val bgColor by animateColorAsState(
        targetValue = if (isActive) palette.primaryContainer else palette.cardSurfaceSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_overflow_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "drawer_overflow_border"
    )
    Box(modifier = modifier.size(btnSize)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (palette.isTransparentTheme && !isActive) {
                        Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = btnShape,
                            surfaceColor = bgColor,
                            borderWidth = 1.dp,
                            elevatedSheen = false
                        )
                    } else {
                        Modifier
                            .clip(btnShape)
                            .background(bgColor)
                            .border(
                                width = if (highlighted) 2.dp else if (isActive) 1.5.dp else 1.dp,
                                color = borderColor,
                                shape = btnShape
                            )
                    }
                )
                .clickable { onOverflowExpandedChange(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint = if (isActive) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }

        LauncherPopupMenu(
            expanded = overflowMenuExpanded,
            onDismissRequest = { onOverflowExpandedChange(false) },
            alignment = if (isAtTop) Alignment.TopEnd else Alignment.BottomEnd
        ) {
            if (!isEditLocked && hasReorderablePinnedItems) {
                LauncherPopupMenuItem(
                    text = "Reorder favourites",
                    iconRes = R.drawable.ic_drag_handle,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onReorderPinnedItems()
                    }
                )
            }
            if (!isEditLocked) {
                LauncherPopupMenuItem(
                    text = stringResource(R.string.new_folder),
                    iconRes = R.drawable.ic_folder_add,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onCreateDrawerFolder()
                    }
                )
                LauncherPopupMenuItem(
                    text = stringResource(R.string.add_shortcut),
                    iconRes = R.drawable.ic_shortcut,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onAddDrawerShortcut()
                    }
                )
                LauncherPopupMenuItem(
                    text = stringResource(R.string.add_contact),
                    iconRes = R.drawable.ic_person,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onAddDrawerContact()
                    }
                )
            }
            LauncherPopupMenuItem(
                text = stringResource(R.string.create_contact),
                iconRes = R.drawable.ic_add,
                onClick = {
                    onOverflowExpandedChange(false)
                    onCreateContact()
                }
            )
            if (!isEditLocked && onCustomizeDock != null) {
                LauncherPopupMenuItem(
                    text = "Customize dock",
                    iconRes = R.drawable.ic_edit,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onCustomizeDock()
                    }
                )
            }
            if (!isEditLocked && onCustomizeDrawerBar != null) {
                LauncherPopupMenuItem(
                    text = "Customize drawer bar",
                    iconRes = R.drawable.ic_edit,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onCustomizeDrawerBar()
                    }
                )
            }
            if (drawerViewType != null && onSelectViewType != null) {
                val nextView = if (drawerViewType == DrawerViewType.GRID) DrawerViewType.APP_LIBRARY else DrawerViewType.GRID
                LauncherPopupMenuItem(
                    text = "Switch to ${nextView.label} view",
                    iconRes = if (nextView == DrawerViewType.APP_LIBRARY) R.drawable.ic_folder else R.drawable.ic_apps,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onSelectViewType(nextView)
                    }
                )
            }
            if (onOpenDrawerSections != null) {
                LauncherPopupMenuItem(
                    text = "Drawer sections",
                    iconRes = R.drawable.ic_filter_list,
                    onClick = {
                        onOverflowExpandedChange(false)
                        onOpenDrawerSections()
                    }
                )
            }
            LauncherPopupMenuItem(
                text = stringResource(R.string.settings),
                iconRes = R.drawable.ic_settings,
                onClick = {
                    onOverflowExpandedChange(false)
                    onOpenSettings()
                }
            )
            LauncherPopupMenuDivider()
            LauncherPopupMenuItem(
                text = stringResource(R.string.backup_layout),
                iconRes = R.drawable.ic_backup,
                onClick = {
                    onOverflowExpandedChange(false)
                    onBackupLayout()
                }
            )
            LauncherPopupMenuItem(
                text = stringResource(R.string.restore_layout),
                iconRes = R.drawable.ic_restore,
                onClick = {
                    onOverflowExpandedChange(false)
                    onRestoreLayout()
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppShortcutSearchResultRow(
    shortcut: AvailableAppShortcutItem,
    parentAppIcon: ImageBitmap?,
    iconShape: IconShapeOption,
    onLaunch: () -> Unit,
    onPin: () -> Unit,
    onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    onEndDrag: ((Boolean) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val dragKey = "${shortcut.packageName}_${shortcut.shortcutInfo.id}"
    val posHolder = remember(dragKey) { DrawerTilePositionHolder() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onLaunch)
            .launcherLongPressDrag(
                dragKey = dragKey,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot ->
                    if (onStartDrag != null) {
                        onStartDrag(DragPayload.SearchAppShortcut(shortcut), startRoot)
                    } else {
                        onPin()
                    }
                },
                onDragEnd = { wasShort ->
                    if (onStartDrag != null) {
                        onEndDrag?.invoke(wasShort)
                    }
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
                        tint = palette.onPrimaryContainer,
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
internal fun ContactSearchResultRow(
    contact: ContactInfo,
    iconShape: IconShapeOption,
    onOpen: () -> Unit,
    onDial: () -> Unit,
    onMessage: () -> Unit,
    onLongClick: () -> Unit,
    onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    onEndDrag: ((Boolean) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launchDynamicAction = LocalOnLaunchContactDynamicAction.current
    val posHolder = remember(contact.lookupKey) { DrawerTilePositionHolder() }
    val primaryPerApp = remember(contact.dynamicActions) {
        if (contact.dynamicActions.isEmpty()) {
            emptyList()
        } else {
            contact.dynamicActions
                .groupBy { it.packageName }
                .values
                .map { group -> group.minBy { it.kind.ordinal } }
        }
    }
    val extraActionCount = (contact.dynamicActions.size - primaryPerApp.size).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen)
            .launcherLongPressDrag(
                dragKey = contact.lookupKey,
                performHaptic = onStartDrag != null,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot ->
                    if (onStartDrag != null) {
                        onStartDrag(DragPayload.SearchContact(contact), startRoot)
                    } else {
                        onLongClick()
                    }
                },
                onDragEnd = { wasShort ->
                    if (onStartDrag != null) {
                        onEndDrag?.invoke(wasShort)
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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

        if (primaryPerApp.isNotEmpty()) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                primaryPerApp.forEach { action ->
                    val pillLabel = when (action.kind) {
                        ContactDynamicActionKind.MESSAGE -> action.appName
                        ContactDynamicActionKind.VOICE_CALL -> "${action.appName} • Call"
                        ContactDynamicActionKind.VIDEO_CALL -> "${action.appName} • Video"
                        ContactDynamicActionKind.OTHER -> action.appName
                    }
                    Row(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.cardSurfaceElevated)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable {
                                if (launchDynamicAction != null) {
                                    launchDynamicAction(contact.toCachedContact(), action)
                                } else {
                                    ContactsRepository.launchContactDynamicAction(context, action)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (action.appIcon != null) {
                            Image(
                                bitmap = action.appIcon,
                                contentDescription = action.appName,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_apps),
                                contentDescription = action.appName,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = pillLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (extraActionCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.cardSurfaceElevated)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable(onClick = onOpen)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "+$extraActionCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DraggableDrawerTile(
    payload: DragPayload,
    boundsKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    tileHeight: Dp? = null,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val posHolder = remember(boundsKey) { DrawerTilePositionHolder() }
    val latestOnDisposeBounds by rememberUpdatedState(onDisposeBounds)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)

    DisposableEffect(boundsKey) {
        onDispose { latestOnDisposeBounds() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
                val bounds = coords.boundsInRoot()
                if (bounds != posHolder.lastBounds) {
                    posHolder.lastBounds = bounds
                    latestBoundsChanged(bounds)
                }
            }
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                        .border(2.dp, LocalLauncherPalette.current.secondary, MaterialTheme.shapes.medium)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .launcherLongPressDrag(
                dragKey = boundsKey,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot -> onStartDrag(payload, startRoot) },
                onDragEnd = onEndDrag
            )
            .padding(tilePadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
internal fun Modifier.drawerTileClickAndDrag(
    dragKey: String,
    payload: DragPayload,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit
): Modifier {
    val posHolder = remember(dragKey) { DrawerTilePositionHolder() }
    return this
        .onGloballyPositioned { coords ->
            posHolder.coords = coords
            posHolder.rootPosition = coords.positionInRoot()
        }
        .clickable(onClick = onClick)
        .launcherLongPressDrag(
            dragKey = dragKey,
            resolveStartRoot = { localOffset ->
                posHolder.coords
                    ?.takeIf { it.isAttached }
                    ?.localToRoot(localOffset)
                    ?: (posHolder.rootPosition + localOffset)
            },
            onDragStart = { startRoot -> onStartDrag(payload, startRoot) },
            onDragEnd = onEndDrag
        )
}
