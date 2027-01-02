package com.anu.launcher.feature.drawer
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.core.runQuietly

import androidx.compose.ui.input.pointer.PointerEventPass

import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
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
import androidx.compose.foundation.combinedClickable
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DrawerBarTokens
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.core.ui.launcherActionIconRes
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.core.ui.LauncherPopupMenu
import com.anu.launcher.core.ui.LauncherPopupMenuDivider
import com.anu.launcher.core.ui.LauncherPopupMenuItem
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration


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
    azPadRowsProvider: (() -> List<List<DrawerAzPadCell>>)? = null,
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
    var isAzPadDragging by remember { mutableStateOf(false) }

    val latestAzRows by rememberUpdatedState(azPadRows)
    val latestAzRowsProvider by rememberUpdatedState(azPadRowsProvider)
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
                            dyUp >= swipeUpTriggerPx &&
                            dyUp > kotlin.math.abs(dx) * 1.15f
                        ) {
                            val resolvedRows = latestAzRowsProvider?.invoke() ?: latestAzRows
                            if (resolvedRows.isNotEmpty()) {
                                change.consume()
                                inAzPad = true
                                isAzPadDragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val c = searchBarCoordsHolder[0]
                                openedBarRect = if (c != null && c.isAttached) c.boundsInRoot() else null
                                latestOnUpdateAzPadOverlay?.invoke(
                                    ActiveAzPadOverlayState(
                                        rows = resolvedRows,
                                        hoveredLabel = null,
                                        activeAzLetter = latestActiveAzLetter,
                                        anchorButtonRect = openedBarRect,
                                        boundsHolder = azBoundsHolder
                                    )
                                )
                                break
                            }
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
                            readRows = { latestAzRowsProvider?.invoke() ?: latestAzRows },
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

    @Composable
    fun RenderSortBtn() = DrawerSortButton(
        sortMode, isAtTop, btnSize = barHeight, iconSize = iconSize,
        btnShapeOverride = compactBtnShape, onSelectSortMode = onSelectSortMode
    )

    @Composable
    fun RenderFilterBtn() = DrawerFilterButton(
        filterMode, foldersCount, addedItemsCount, hiddenItemsCount, isAtTop,
        btnSize = barHeight, iconSize = iconSize, btnShapeOverride = compactBtnShape,
        onSelectFilterMode = onSelectFilterMode
    )

    @Composable
    fun RenderOverflowBtn() = DrawerOverflowMenuButton(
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

    if (!showExpandedField) {
        val barScreenCfg = LocalConfiguration.current
        var barWidthPx by remember { mutableIntStateOf(0) }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .onSizeChanged { if (it.width > 0 && it.width != barWidthPx) barWidthPx = it.width }
        ) {
            val barAvailWidth = if (barWidthPx > 0) with(density) { barWidthPx.toDp() } else barScreenCfg.screenWidthDp.dp
            val neededW = barHeight * resolvedBarTokens.size + 8.dp * (resolvedBarTokens.size - 1).coerceAtLeast(0)
            val needsScroll = neededW > barAvailWidth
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
                                    .onPlaced { coords -> searchBarCoordsHolder[0] = coords }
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
                        tok == DrawerBarTokens.DRAWER_SORT -> RenderSortBtn()
                        tok == DrawerBarTokens.DRAWER_FILTER -> RenderFilterBtn()
                        tok == DrawerBarTokens.DRAWER_MENU -> RenderOverflowBtn()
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
                    .onPlaced { coords -> searchBarCoordsHolder[0] = coords }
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
            CompactIconButton(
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
        if (DrawerBarTokens.DRAWER_SORT in resolvedBarTokens) RenderSortBtn()
        if (DrawerBarTokens.DRAWER_FILTER in resolvedBarTokens) RenderFilterBtn()
        if (DrawerBarTokens.DRAWER_MENU in resolvedBarTokens) RenderOverflowBtn()
    }
}

@Composable
private fun DrawerBarMenuButton(
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    highlighted: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isAtTop: Boolean,
    btnSize: Dp,
    iconSize: Dp,
    btnShapeOverride: Shape?,
    animLabel: String,
    modifier: Modifier = Modifier,
    badgeOverlay: (@Composable BoxScope.() -> Unit)? = null,
    menuContent: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = btnShapeOverride ?: remember(iconShape) { iconComposeShape(iconShape) }
    val transitions = LocalLauncherTransitions.current
    val bgColor by animateColorAsState(
        targetValue = if (isActive) palette.primaryContainer else palette.cardSurfaceSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "${animLabel}_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "${animLabel}_border"
    )
    Box(modifier = modifier.size(btnSize)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(btnShape)
                .background(bgColor)
                .border(if (highlighted) 2.dp else if (isActive) 1.5.dp else 1.dp, borderColor, btnShape)
                .clickable { onExpandedChange(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (isActive) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
        badgeOverlay?.invoke(this)
        LauncherPopupMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            alignment = if (isAtTop) Alignment.TopEnd else Alignment.BottomEnd,
            content = menuContent
        )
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
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = { next -> if (onExpandedChange != null) onExpandedChange(next) else internalExpanded = next }
    DrawerBarMenuButton(
        iconRes = R.drawable.ic_sort,
        contentDescription = "Sort apps (${sortMode.label})",
        isActive = highlighted || expanded || sortMode != DrawerSortMode.SMART,
        highlighted = highlighted,
        expanded = expanded,
        onExpandedChange = setExpanded,
        isAtTop = isAtTop,
        btnSize = btnSize,
        iconSize = iconSize,
        btnShapeOverride = btnShapeOverride,
        animLabel = "drawer_sort",
        modifier = modifier
    ) {
        DrawerSortMode.entries.forEach { mode ->
            val iconRes = when (mode) {
                DrawerSortMode.SMART -> R.drawable.ic_star
                DrawerSortMode.NAME -> R.drawable.ic_sort
                DrawerSortMode.RECENTLY_INSTALLED -> R.drawable.ic_add
                DrawerSortMode.RECENTLY_UPDATED -> R.drawable.ic_refresh
            }
            LauncherPopupMenuItem(mode.label, iconRes, selected = sortMode == mode) {
                setExpanded(false)
                onSelectSortMode(mode)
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
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = { next -> if (onExpandedChange != null) onExpandedChange(next) else internalExpanded = next }
    val isActive = highlighted || expanded || filterMode != DrawerFilterMode.ALL
    DrawerBarMenuButton(
        iconRes = R.drawable.ic_filter_list,
        contentDescription = "Filter drawer (${filterMode.label})",
        isActive = isActive,
        highlighted = highlighted,
        expanded = expanded,
        onExpandedChange = setExpanded,
        isAtTop = isAtTop,
        btnSize = btnSize,
        iconSize = iconSize,
        btnShapeOverride = btnShapeOverride,
        animLabel = "drawer_filter",
        modifier = modifier,
        badgeOverlay = if (isActive || hiddenItemsCount > 0) {
            {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isActive) palette.onPrimaryContainer else palette.primary)
                )
            }
        } else null
    ) {
        val filterEntries = listOf(
            Triple(DrawerFilterMode.ALL, R.drawable.ic_apps, null),
            Triple(DrawerFilterMode.FOLDERS, R.drawable.ic_folder, foldersCount.toString()),
            Triple(DrawerFilterMode.ADDED, R.drawable.ic_shortcut, addedItemsCount.toString()),
            Triple(DrawerFilterMode.HIDDEN, R.drawable.ic_visibility_off, hiddenItemsCount.toString())
        )
        filterEntries.forEach { (mode, iconRes, badge) ->
            LauncherPopupMenuItem(mode.label, iconRes, selected = filterMode == mode, badgeText = badge) {
                setExpanded(false)
                onSelectFilterMode(mode)
            }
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
    DrawerBarMenuButton(
        iconRes = R.drawable.ic_more_vert,
        contentDescription = stringResource(R.string.more_options),
        isActive = highlighted || overflowMenuExpanded,
        highlighted = highlighted,
        expanded = overflowMenuExpanded,
        onExpandedChange = onOverflowExpandedChange,
        isAtTop = isAtTop,
        btnSize = btnSize,
        iconSize = iconSize,
        btnShapeOverride = btnShapeOverride,
        animLabel = "drawer_overflow",
        modifier = modifier
    ) {
        @Composable
        fun MenuAction(text: String, iconRes: Int, action: () -> Unit) {
            LauncherPopupMenuItem(text = text, iconRes = iconRes) {
                onOverflowExpandedChange(false)
                action()
            }
        }
        if (!isEditLocked && hasReorderablePinnedItems) MenuAction("Reorder favourites", R.drawable.ic_drag_handle, onReorderPinnedItems)
        if (!isEditLocked) {
            MenuAction(stringResource(R.string.new_folder), R.drawable.ic_folder_add, onCreateDrawerFolder)
            MenuAction(stringResource(R.string.add_shortcut), R.drawable.ic_shortcut, onAddDrawerShortcut)
            MenuAction(stringResource(R.string.add_contact), R.drawable.ic_person, onAddDrawerContact)
        }
        MenuAction(stringResource(R.string.create_contact), R.drawable.ic_add, onCreateContact)
        if (!isEditLocked && onCustomizeDock != null) MenuAction("Customize dock", R.drawable.ic_edit, onCustomizeDock)
        if (!isEditLocked && onCustomizeDrawerBar != null) MenuAction("Customize drawer bar", R.drawable.ic_edit, onCustomizeDrawerBar)
        if (drawerViewType != null && onSelectViewType != null) {
            val nextView = if (drawerViewType == DrawerViewType.GRID) DrawerViewType.APP_LIBRARY else DrawerViewType.GRID
            MenuAction("Switch to ${nextView.label} view", if (nextView == DrawerViewType.APP_LIBRARY) R.drawable.ic_folder else R.drawable.ic_apps) {
                onSelectViewType(nextView)
            }
        }
        if (onOpenDrawerSections != null) MenuAction("Drawer sections", R.drawable.ic_filter_list, onOpenDrawerSections)
        MenuAction(stringResource(R.string.settings), R.drawable.ic_settings, onOpenSettings)
        LauncherPopupMenuDivider()
        MenuAction(stringResource(R.string.backup_layout), R.drawable.ic_backup, onBackupLayout)
        MenuAction(stringResource(R.string.restore_layout), R.drawable.ic_restore, onRestoreLayout)
    }
}

