package com.anu.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Dp

internal class DrawerChromeData(
    val searchQuery: String,
    val selectedAzLetter: String?,
    val isSearching: Boolean,
    val isEmbeddedWidget: Boolean,
    val filterMode: DrawerFilterMode,
    val foldersCount: Int,
    val addedItemsCount: Int,
    val recentlyUpdatedCount: Int = 0,
    val totalHiddenItemsCount: Int,
    val sortMode: DrawerSortMode,
    val hasReorderablePinnedItems: Boolean,
    val azFilterResult: AzLetterFilterResult?,
    val azPadGridRows: List<List<DrawerAzPadCell>>,
    val azPadGapSlopPx: Float,
    val useBuiltInKeyboard: Boolean,
    val effectiveKeyboardMode: DrawerKeyboardMode
)

internal class DrawerChromeCallbacks(
    val clearSearchFocus: () -> Unit,
    val onActivateBuiltInKeyboard: () -> Unit,
    val onSwitchKeyboardMode: (DrawerKeyboardMode) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSelectAzLetter: (String?) -> Unit,
    val onSearchFocusChange: ((Boolean) -> Unit)?,
    val onSearchSubmit: () -> Unit,
    val onSelectFilterMode: (DrawerFilterMode) -> Unit,
    val onSelectSortMode: (DrawerSortMode) -> Unit,
    val onCreateDrawerFolder: () -> Unit,
    val onReorderPinnedItems: () -> Unit,
    val onAddDrawerShortcut: () -> Unit,
    val onAddDrawerContact: () -> Unit,
    val onCreateContact: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onWidgetOptionsClick: (() -> Unit)?
)

@Composable
internal fun DrawerTopHeaderSection(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    data: DrawerChromeData,
    cb: DrawerChromeCallbacks,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    isBottomSearch: Boolean,
    isBottomAzPadMode: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    isAnyDragActive: Boolean,
    hoverTarget: HoverTarget?,
    swipeDownActionAtTop: (() -> Unit)?,
    swipeDownAtTopEnabled: Boolean,
    closeHandleDragThresholdPx: Float,
    topResultLabel: String?,
    hintText: String
) {
    // Top handle & header (swiping down here also closes the drawer)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(swipeDownActionAtTop, isAnyDragActive, swipeDownAtTopEnabled, closeHandleDragThresholdPx) {
                if (!swipeDownAtTopEnabled) return@pointerInput
                var pullDown = 0f
                var reversedUp = false
                detectVerticalDragGestures(
                    onDragStart = {
                        pullDown = 0f
                        reversedUp = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (isAnyDragActive) return@detectVerticalDragGestures
                        if (dragAmount < -2f) {
                            reversedUp = true
                            pullDown = 0f
                        } else if (!reversedUp && dragAmount > 0f) {
                            pullDown += dragAmount
                            if (pullDown >= closeHandleDragThresholdPx) {
                                pullDown = 0f
                                reversedUp = true
                                keyboardController?.hide()
                                swipeDownActionAtTop?.invoke()
                            }
                        }
                    }
                )
            }
    ) {
        if (!data.isEmbeddedWidget) {
            Spacer(
                modifier = Modifier.height(
                    if (isBottomSearch && !isDraggingDrawerAppInDrawer) 4.dp else 8.dp
                )
            )
        }

        if (isDraggingDrawerAppInDrawer) {
            val isHoveringHomeStrip = hoverTarget == HoverTarget.TopHomeDropZone
            val dropStripShape = RoundedCornerShape(LocalLauncherCornerRadiusDp.current.coerceIn(0, 25).dp)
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
        } else if (!isBottomSearch && !(state.settings.showDrawerBottomBar || data.isSearching || chrome.isOverlaySearchBarOpen || chrome.isBuiltInKeyboardVisible)) {
            // Top bar hidden and not searching
        } else if (!isBottomSearch && isBottomAzPadMode) {
            DrawerAzPadControlCluster(
                state = state,
                chrome = chrome,
                data = data,
                cb = cb,
                haptic = haptic,
                keyboardController = keyboardController,
                scope = scope,
                gridState = gridState,
                isAtTop = true
            )
            if (data.isSearching && topResultLabel != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
            )
        } else if (!isBottomSearch) {
            DrawerSearchAndOverflowRow(
                searchQuery = data.searchQuery,
                isSearchFocused = chrome.isSearchFocused,
                searchFocusRequester = chrome.searchFocusRequester,
                overflowMenuExpanded = chrome.overflowMenuExpanded,
                onSearchQueryChange = cb.onSearchQueryChange,
                onSearchFocusChanged = { focused ->
                    chrome.isSearchFocused = focused
                    cb.onSearchFocusChange?.invoke(focused)
                },
                onClearSearchFocus = if (data.isEmbeddedWidget || data.useBuiltInKeyboard) cb.clearSearchFocus else null,
                useBuiltInKeyboard = data.useBuiltInKeyboard,
                activeKeyboardMode = data.effectiveKeyboardMode,
                isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
                canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
                onActivateBuiltInKeyboard = cb.onActivateBuiltInKeyboard,
                onSwitchBuiltInKeyboardMode = cb.onSwitchKeyboardMode,
                onSearchSubmit = cb.onSearchSubmit,
                filterMode = data.filterMode,
                foldersCount = data.foldersCount,
                addedItemsCount = data.addedItemsCount,
                recentlyUpdatedCount = data.recentlyUpdatedCount,
                hiddenItemsCount = data.totalHiddenItemsCount,
                onSelectFilterMode = cb.onSelectFilterMode,
                sortMode = data.sortMode,
                onSelectSortMode = cb.onSelectSortMode,
                isAtTop = true,
                onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
                onCreateDrawerFolder = cb.onCreateDrawerFolder,
                isEditLocked = state.settings.lockLayoutEditing,
                hasReorderablePinnedItems = data.hasReorderablePinnedItems,
                onReorderPinnedItems = cb.onReorderPinnedItems,
                onAddDrawerShortcut = cb.onAddDrawerShortcut,
                onAddDrawerContact = cb.onAddDrawerContact,
                onCreateContact = cb.onCreateContact,
                onOpenSettings = cb.onOpenSettings,
                onBackupLayout = cb.onBackupLayout,
                onRestoreLayout = cb.onRestoreLayout,
                onWidgetOptionsClick = cb.onWidgetOptionsClick,
                controlBarOrder = state.settings.drawerBottomBarOrder,
                hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons
            )

            if (!data.isEmbeddedWidget || (data.isSearching && topResultLabel != null) || data.azFilterResult != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (data.isSearching && topResultLabel != null) palette.primary else palette.textHint,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (data.isEmbeddedWidget) 6.dp else 10.dp))
        } else if (data.isSearching && topResultLabel != null) {
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
internal fun DrawerEmptyState(
    palette: LauncherPalette,
    keyboardController: SoftwareKeyboardController?,
    swipeDownActionAtTop: (() -> Unit)?,
    swipeDownAtTopEnabled: Boolean,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    closeHandleDragThresholdPx: Float
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(
                swipeDownActionAtTop,
                swipeDownAtTopEnabled,
                swipeUpActionAtBottom,
                swipeUpAtBottomEnabled,
                closeHandleDragThresholdPx
            ) {
                if (!swipeDownAtTopEnabled && !swipeUpAtBottomEnabled) return@pointerInput
                var pullDown = 0f
                var pullUp = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        pullDown = 0f
                        pullUp = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (triggered) return@detectVerticalDragGestures
                        if (dragAmount > 0f && swipeDownAtTopEnabled) {
                            pullUp = 0f
                            pullDown += dragAmount
                            if (pullDown >= closeHandleDragThresholdPx) {
                                triggered = true
                                keyboardController?.hide()
                                swipeDownActionAtTop?.invoke()
                            }
                        } else if (dragAmount < 0f && swipeUpAtBottomEnabled) {
                            pullDown = 0f
                            pullUp += -dragAmount
                            if (pullUp >= closeHandleDragThresholdPx) {
                                triggered = true
                                keyboardController?.hide()
                                swipeUpActionAtBottom?.invoke()
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.no_apps_found),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textMuted
        )
    }
}

@Composable
private fun DrawerAzPadControlCluster(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    data: DrawerChromeData,
    cb: DrawerChromeCallbacks,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    isAtTop: Boolean
) {
    if (chrome.isOverlaySearchBarOpen || data.isSearching) {
        DrawerSearchAndOverflowRow(
            searchQuery = data.searchQuery,
            isSearchFocused = chrome.isSearchFocused,
            searchFocusRequester = chrome.searchFocusRequester,
            overflowMenuExpanded = chrome.overflowMenuExpanded,
            onSearchQueryChange = cb.onSearchQueryChange,
            onSearchFocusChanged = { focused ->
                val wasFocused = chrome.isSearchFocused
                chrome.isSearchFocused = focused
                cb.onSearchFocusChange?.invoke(focused)
                if (!focused && wasFocused && !chrome.isPendingSystemKeyboardFocus && data.searchQuery.isEmpty()) {
                    chrome.isOverlaySearchBarOpen = false
                }
            },
            onClearSearchFocus = cb.clearSearchFocus,
            alwaysShowClearWhenEmpty = true,
            useBuiltInKeyboard = data.useBuiltInKeyboard,
            activeKeyboardMode = data.effectiveKeyboardMode,
            isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
            canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
            onActivateBuiltInKeyboard = cb.onActivateBuiltInKeyboard,
            onSwitchBuiltInKeyboardMode = cb.onSwitchKeyboardMode,
            onSearchSubmit = cb.onSearchSubmit,
            filterMode = data.filterMode,
            foldersCount = data.foldersCount,
            addedItemsCount = data.addedItemsCount,
            recentlyUpdatedCount = data.recentlyUpdatedCount,
            hiddenItemsCount = data.totalHiddenItemsCount,
            onSelectFilterMode = cb.onSelectFilterMode,
            sortMode = data.sortMode,
            onSelectSortMode = cb.onSelectSortMode,
            isAtTop = isAtTop,
            onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
            onCreateDrawerFolder = cb.onCreateDrawerFolder,
            isEditLocked = state.settings.lockLayoutEditing,
            hasReorderablePinnedItems = data.hasReorderablePinnedItems,
            onReorderPinnedItems = cb.onReorderPinnedItems,
            onAddDrawerShortcut = cb.onAddDrawerShortcut,
            onAddDrawerContact = cb.onAddDrawerContact,
            onCreateContact = cb.onCreateContact,
            onOpenSettings = cb.onOpenSettings,
            onBackupLayout = cb.onBackupLayout,
            onRestoreLayout = cb.onRestoreLayout,
            onWidgetOptionsClick = cb.onWidgetOptionsClick,
            controlBarOrder = state.settings.drawerBottomBarOrder,
            hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons,
            modifier = Modifier.padding(
                bottom = if (data.isEmbeddedWidget) 2.dp else if (isAtTop) 4.dp else 10.dp
            )
        )
    } else {
        DrawerBottomSearchPadBar(
            activeAzLetter = data.azFilterResult?.letter ?: data.selectedAzLetter?.takeIf { !data.isSearching && it != "★" },
            isPadOpen = chrome.isAzPadOverlayVisible,
            overflowMenuExpanded = chrome.overflowMenuExpanded,
            filterMode = data.filterMode,
            foldersCount = data.foldersCount,
            addedItemsCount = data.addedItemsCount,
            recentlyUpdatedCount = data.recentlyUpdatedCount,
            hiddenItemsCount = data.totalHiddenItemsCount,
            onSelectFilterMode = cb.onSelectFilterMode,
            sortMode = data.sortMode,
            onSelectSortMode = cb.onSelectSortMode,
            padPosition = state.settings.drawerAzPadPosition,
            isAtTop = isAtTop,
            compact = data.isEmbeddedWidget,
            onTapSearch = {
                chrome.isAzPadOverlayVisible = false
                chrome.azPadHoveredLabel = null
                chrome.azPadAnchorRect = null
                chrome.hasEnteredAzPadInGesture = false
                chrome.isOverlaySearchBarOpen = true
                if (data.useBuiltInKeyboard) {
                    cb.onActivateBuiltInKeyboard()
                } else {
                    chrome.isPendingSystemKeyboardFocus = true
                    chrome.isSearchFocused = false
                    chrome.isBuiltInKeyboardVisible = false
                    chrome.systemKeyboardRequestTick++
                }
            },
            onClearAzFilter = {
                cb.onSelectAzLetter(null)
                scope.launch { gridState.scrollToItem(0) }
            },
            onPadOpen = { btnRect ->
                if (data.azPadGridRows.isNotEmpty()) {
                    keyboardController?.hide()
                    chrome.cancelPendingAzCommit()
                    chrome.azPadAnchorRect = btnRect
                    chrome.hasEnteredAzPadInGesture = false
                    chrome.azPadHoveredLabel = null
                    chrome.isAzPadOverlayVisible = true
                }
            },
            onPadMove = { rootPos, btnRect ->
                if (btnRect != null && chrome.azPadAnchorRect != btnRect) {
                    chrome.azPadAnchorRect = btnRect
                }
                when (val hit = chrome.azPadBoundsHolder.hitTest(rootPos, data.azPadGridRows, data.azPadGapSlopPx)) {
                    AzPadHitResult.NotLaidOut -> Unit
                    is AzPadHitResult.Cell -> {
                        chrome.hasEnteredAzPadInGesture = true
                        if (hit.cell.hasMatches && chrome.azPadHoveredLabel != hit.cell.label) {
                            val chosen = hit.cell.label
                            chrome.azPadHoveredLabel = chosen
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            chrome.cancelPendingAzCommit()
                            chrome.pendingAzPadCommitJob = scope.launch {
                                delay(85L)
                                cb.onSelectAzLetter(chosen)
                                gridState.scrollToItem(0)
                            }
                        }
                    }
                    AzPadHitResult.InsideEmpty -> {
                        chrome.hasEnteredAzPadInGesture = true
                    }
                    AzPadHitResult.OutsidePad -> {
                        val padRect = chrome.azPadBoundsHolder.padRect
                        val swipedAwayFromButton = padRect != null && (
                            rootPos.x < padRect.left ||
                                rootPos.x > padRect.right ||
                                if (isAtTop) {
                                    rootPos.y > padRect.bottom || (btnRect != null && rootPos.y < btnRect.top)
                                } else {
                                    rootPos.y < padRect.top || (btnRect != null && rootPos.y > btnRect.bottom)
                                }
                            )
                        if (chrome.hasEnteredAzPadInGesture || swipedAwayFromButton) {
                            if (chrome.azPadHoveredLabel != AZ_PAD_ALL_SENTINEL) {
                                chrome.azPadHoveredLabel = AZ_PAD_ALL_SENTINEL
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                chrome.cancelPendingAzCommit()
                                if (data.selectedAzLetter != null) {
                                    chrome.pendingAzPadCommitJob = scope.launch {
                                        delay(85L)
                                        cb.onSelectAzLetter(null)
                                        gridState.scrollToItem(0)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            onPadClose = {
                val finalHover = chrome.azPadHoveredLabel
                chrome.closeAzPad()
                if (finalHover == AZ_PAD_ALL_SENTINEL) {
                    if (data.selectedAzLetter != null) {
                        cb.onSelectAzLetter(null)
                        scope.launch { gridState.scrollToItem(0) }
                    }
                } else if (finalHover != null && finalHover != data.selectedAzLetter) {
                    cb.onSelectAzLetter(finalHover)
                    scope.launch { gridState.scrollToItem(0) }
                }
            },
            onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
            onCreateDrawerFolder = cb.onCreateDrawerFolder,
            isEditLocked = state.settings.lockLayoutEditing,
            hasReorderablePinnedItems = data.hasReorderablePinnedItems,
            onReorderPinnedItems = cb.onReorderPinnedItems,
            onAddDrawerShortcut = cb.onAddDrawerShortcut,
            onAddDrawerContact = cb.onAddDrawerContact,
            onCreateContact = cb.onCreateContact,
            onOpenSettings = cb.onOpenSettings,
            onBackupLayout = cb.onBackupLayout,
            onRestoreLayout = cb.onRestoreLayout,
            onWidgetOptionsClick = cb.onWidgetOptionsClick,
            controlBarOrder = state.settings.drawerBottomBarOrder,
            hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons
        )
    }
}

@Composable
internal fun DrawerBottomControlsSection(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    data: DrawerChromeData,
    cb: DrawerChromeCallbacks,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    isBottomSearch: Boolean,
    isBottomAzPadMode: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    isAnyDragActive: Boolean,
    swipeUpActionAtBottom: (() -> Unit)?,
    swipeUpAtBottomEnabled: Boolean,
    closeHandleDragThresholdPx: Float
) {
    val showBottomBar = state.settings.showDrawerBottomBar ||
        data.isSearching ||
        chrome.isOverlaySearchBarOpen ||
        chrome.isBuiltInKeyboardVisible
    if (!isDraggingDrawerAppInDrawer && isBottomSearch && showBottomBar) {
        if (isBottomAzPadMode) {
            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
            )
            DrawerAzPadControlCluster(
                state = state,
                chrome = chrome,
                data = data,
                cb = cb,
                haptic = haptic,
                keyboardController = keyboardController,
                scope = scope,
                gridState = gridState,
                isAtTop = false
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(swipeUpActionAtBottom, swipeUpAtBottomEnabled, isAnyDragActive, closeHandleDragThresholdPx) {
                        if (!swipeUpAtBottomEnabled) return@pointerInput
                        var pullUp = 0f
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                pullUp = 0f
                                triggered = false
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (triggered || isAnyDragActive) return@detectVerticalDragGestures
                                if (dragAmount < 0f) {
                                    pullUp += -dragAmount
                                    if (pullUp >= closeHandleDragThresholdPx) {
                                        triggered = true
                                        keyboardController?.hide()
                                        swipeUpActionAtBottom?.invoke()
                                    }
                                } else {
                                    pullUp = 0f
                                }
                            }
                        )
                    }
            ) {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                DrawerSearchAndOverflowRow(
                    searchQuery = data.searchQuery,
                    isSearchFocused = chrome.isSearchFocused,
                    searchFocusRequester = chrome.searchFocusRequester,
                    overflowMenuExpanded = chrome.overflowMenuExpanded,
                    onSearchQueryChange = cb.onSearchQueryChange,
                    onSearchFocusChanged = { focused ->
                        chrome.isSearchFocused = focused
                        cb.onSearchFocusChange?.invoke(focused)
                    },
                    onClearSearchFocus = if (data.isEmbeddedWidget || data.useBuiltInKeyboard) cb.clearSearchFocus else null,
                    useBuiltInKeyboard = data.useBuiltInKeyboard,
                    activeKeyboardMode = data.effectiveKeyboardMode,
                    isBuiltInKeyboardOpen = chrome.isBuiltInKeyboardVisible,
                    canSwitchToBuiltInKeyboard = state.settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM,
                    onActivateBuiltInKeyboard = cb.onActivateBuiltInKeyboard,
                    onSwitchBuiltInKeyboardMode = cb.onSwitchKeyboardMode,
                    onSearchSubmit = cb.onSearchSubmit,
                    filterMode = data.filterMode,
                    foldersCount = data.foldersCount,
                    addedItemsCount = data.addedItemsCount,
                    recentlyUpdatedCount = data.recentlyUpdatedCount,
                    hiddenItemsCount = data.totalHiddenItemsCount,
                    onSelectFilterMode = cb.onSelectFilterMode,
                    sortMode = data.sortMode,
                    onSelectSortMode = cb.onSelectSortMode,
                    isAtTop = false,
                    onOverflowExpandedChange = { expanded -> if (expanded) keyboardController?.hide(); chrome.overflowMenuExpanded = expanded },
                    onCreateDrawerFolder = cb.onCreateDrawerFolder,
                    isEditLocked = state.settings.lockLayoutEditing,
                    hasReorderablePinnedItems = data.hasReorderablePinnedItems,
                    onReorderPinnedItems = cb.onReorderPinnedItems,
                    onAddDrawerShortcut = cb.onAddDrawerShortcut,
                    onAddDrawerContact = cb.onAddDrawerContact,
                    onCreateContact = cb.onCreateContact,
                    onOpenSettings = cb.onOpenSettings,
                    onBackupLayout = cb.onBackupLayout,
                    onRestoreLayout = cb.onRestoreLayout,
                    onWidgetOptionsClick = cb.onWidgetOptionsClick,
                    controlBarOrder = state.settings.drawerBottomBarOrder,
                    hiddenControlBarButtons = state.settings.hiddenDrawerBottomBarButtons,
                    modifier = Modifier.padding(bottom = if (data.isEmbeddedWidget) 2.dp else 10.dp)
                )
            }
        }
    }
}

@Composable
internal fun DrawerInternalAzPadHost(
    chrome: AppDrawerChromeState,
    rows: List<List<DrawerAzPadCell>>,
    activeAzLetter: String?,
    dimBackground: Boolean,
    widthPercent: Int,
    modifier: Modifier = Modifier
) {
    if (!chrome.isAzPadOverlayVisible) return
    DrawerAzPadOverlay(
        rows = rows,
        activeAzLetter = activeAzLetter,
        anchorButtonRect = chrome.azPadAnchorRect,
        boundsHolder = chrome.azPadBoundsHolder,
        dimBackground = dimBackground,
        widthPercent = widthPercent,
        hoveredLabelProvider = { chrome.azPadHoveredLabel },
        modifier = modifier
    )
}

@Composable
internal fun DrawerExternalAzPadSyncEffect(
    chrome: AppDrawerChromeState,
    isBottomAzPadMode: Boolean,
    azPadGridRows: List<List<DrawerAzPadCell>>,
    activeAzLetter: String?,
    onExternalAzPadOverlayChange: (ActiveAzPadOverlayState?) -> Unit
) {
    val visible = chrome.isAzPadOverlayVisible
    val hovered = chrome.azPadHoveredLabel
    val anchor = chrome.azPadAnchorRect
    LaunchedEffect(
        onExternalAzPadOverlayChange,
        isBottomAzPadMode,
        visible,
        azPadGridRows,
        hovered,
        activeAzLetter,
        anchor
    ) {
        if (isBottomAzPadMode && visible && azPadGridRows.isNotEmpty()) {
            onExternalAzPadOverlayChange(
                ActiveAzPadOverlayState(
                    rows = azPadGridRows,
                    hoveredLabel = hovered,
                    activeAzLetter = activeAzLetter,
                    anchorButtonRect = anchor,
                    boundsHolder = chrome.azPadBoundsHolder
                )
            )
        } else {
            onExternalAzPadOverlayChange(null)
        }
    }
    DisposableEffect(onExternalAzPadOverlayChange) {
        onDispose {
            onExternalAzPadOverlayChange(null)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DrawerScrollToTopButton(
    gridState: LazyGridState,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = remember(iconShape) { iconComposeShape(iconShape) }
    val isScrolled by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 80
        }
    }
    val btnSize = if (compact) 34.dp else 40.dp
    AnimatedVisibility(
        visible = isScrolled,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.82f),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.82f),
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = btnShape,
            color = palette.cardSurfaceElevated,
            shadowElevation = 6.dp,
            modifier = Modifier.size(btnSize)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, palette.primary.copy(alpha = 0.65f), btnShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Scroll to top",
                    tint = palette.primary,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }
        }
    }
}

@Composable
internal fun DrawerSectionHeader(
    title: String,
    titleColor: Color,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val headerShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(headerShape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, headerShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}
