package com.anu.launcher.ui.components


import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.foundation.border

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.DrawerFilterMode
import androidx.compose.ui.geometry.Offset
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.ui.screens.AZ_PAD_ALL_SENTINEL
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AzPadHitResult
import com.anu.launcher.ui.screens.DrawerAzPadBoundsHolder
import com.anu.launcher.ui.screens.DrawerFilterButton
import com.anu.launcher.ui.screens.DrawerOverflowMenuButton
import com.anu.launcher.ui.screens.DrawerSortButton
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.LaunchedEffect

private class FloatingSearchCoordsHolder {
    var coords: LayoutCoordinates? = null
    var lastRect: Rect? = null
}

private enum class FloatingSearchActiveGestureMode {
    NONE,
    AZ_PAD,
    SCRUB_ACTIONS,
    HANDLED
}

/**
 * Floating Search button inside Smart Hub:
 * - Configurable Tap, Long Press, Swipe Up, and Slide Left/Right gestures
 * - Slide Left/Right (when set to Expand Actions) expands Sort / Filter / 3-Dot Menu in user-defined order
 *   and allows scrubbing continuously across those buttons before lifting the finger to open a menu directly
 * - Drag up (default) opens the unclipped floating A–Z pad
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SmartHubFloatingSearchCluster(
    bridge: SmartHubBridge,
    expandLeft: Boolean,
    isNearTop: Boolean = false,
    isMoveMode: Boolean = false,
    onMoveDrag: (Offset) -> Unit = {},
    onMoveDragEnd: () -> Unit = {},
    onWidgetOptionsClick: () -> Unit,
    isCurrentPage: Boolean = true,
    modifier: Modifier = Modifier
) { /* standalone_floating_search_cluster */
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeUpTriggerPx = with(density) { 14.dp.toPx() }
    val slideTriggerPx = with(density) { 12.dp.toPx() }
    val azPadGapSlopPx = with(density) { 8.dp.toPx() }
    val scrubVerticalSlopPx = with(density) { 18.dp.toPx() }
    val scrubHorizSlopPx = with(density) { 4.dp.toPx() }
    val buttonCoordsHolder = remember { FloatingSearchCoordsHolder() }
    val azBoundsHolder = remember { DrawerAzPadBoundsHolder() }
    val extraButtonRects = remember { HashMap<FloatingSearchExtraButton, Rect>() }

    var showExtraButtons by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var hoveredExtraButton by remember { mutableStateOf<FloatingSearchExtraButton?>(null) }
    var isAzPadActive by remember { mutableStateOf(false) }

    val settings = bridge.launcherState.settings
    val buttonOrder = remember(settings.floatingSearchButtonOrder) {
        FloatingSearchExtraButton.sanitizeOrder(settings.floatingSearchButtonOrder)
    }

    val latestBridge by rememberUpdatedState(bridge)
    val latestAzRows by rememberUpdatedState(bridge.azPadRows)
    val latestTapAction by rememberUpdatedState(settings.floatingSearchTapAction)
    val latestLongPressAction by rememberUpdatedState(settings.floatingSearchLongPressAction)
    val latestSwipeUpAction by rememberUpdatedState(settings.floatingSearchSwipeUpAction)
    val latestSlideAction by rememberUpdatedState(settings.floatingSearchSlideAction)
    val latestButtonOrder by rememberUpdatedState(buttonOrder)
    val latestOnMoveDrag by rememberUpdatedState(onMoveDrag)
    val latestOnMoveDragEnd by rememberUpdatedState(onMoveDragEnd)

    fun collapseSearchCluster() {
        showExtraButtons = false
        sortMenuExpanded = false
        filterMenuExpanded = false
        overflowMenuExpanded = false
        hoveredExtraButton = null
    }

    fun collapseExtrasIfNoMenuOpen() {
        if (!sortMenuExpanded && !filterMenuExpanded && !overflowMenuExpanded) {
            showExtraButtons = false
        }
    }

    LaunchedEffect(showExtraButtons) {
        if (!showExtraButtons) {
            extraButtonRects.clear()
        }
    }

    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(isLauncherStarted, isCurrentPage, isMoveMode) {
        if (!isLauncherStarted || !isCurrentPage || isMoveMode) {
            collapseSearchCluster()
        }
    }

    BackHandler(enabled = isCurrentPage && (showExtraButtons || sortMenuExpanded || filterMenuExpanded || overflowMenuExpanded)) {
        collapseSearchCluster()
    }

    @Composable
    fun SearchCircleButton() {
        val highlighted = isAzPadActive || showExtraButtons || isMoveMode
        val iconShape = LocalLauncherIconShape.current
        val searchBtnShape = remember(iconShape) { iconComposeShape(iconShape) }
        Surface(
            shape = searchBtnShape,
            color = Color.Transparent,
            shadowElevation = if (isConvexIconShape(iconShape)) 8.dp else 0.dp
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .wallpaperBlurBackdrop(
                        shape = searchBtnShape,
                        enabled = !showExtraButtons,
                        ignoreParentBlur = true
                    )
                    .frostedGlassSurface(
                        palette = palette,
                        shape = searchBtnShape,
                        surfaceColor = if (highlighted) palette.primaryContainer else palette.dialogSurface,
                        borderWidth = if (isMoveMode) 2.dp else if (highlighted) 1.5.dp else 1.dp,
                        elevatedSheen = true
                    )
                    .then(
                        if (isMoveMode) Modifier.border(2.dp, palette.primary, searchBtnShape)
                        else Modifier
                    )
                    .onGloballyPositioned { coords ->
                        buttonCoordsHolder.coords = coords
                        buttonCoordsHolder.lastRect = coords.boundsInRoot()
                    }
                    .then(
                        if (isMoveMode) {
                            Modifier.pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = { latestOnMoveDragEnd() },
                                    onDragCancel = { latestOnMoveDragEnd() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        latestOnMoveDrag(dragAmount)
                                    }
                                )
                            }
                        } else {
                            Modifier.pointerInput(swipeUpTriggerPx, slideTriggerPx, azPadGapSlopPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startPos = down.position
                            val startTime = SystemClock.uptimeMillis()
                            val longPressMs = 280L
                            var mode = FloatingSearchActiveGestureMode.NONE
                            var pointerDown = true
                            var hoveredLetter: String? = null
                            var hasEnteredPad = false
                            var openedBtnRect: Rect? = null

                            fun currentButtonRect(): Rect? {
                                val c = buttonCoordsHolder.coords
                                return if (c != null && c.isAttached) c.boundsInRoot() else buttonCoordsHolder.lastRect
                            }

                            fun startAzPadMode(): Boolean {
                                if (latestAzRows.isEmpty()) return false
                                mode = FloatingSearchActiveGestureMode.AZ_PAD
                                isAzPadActive = true
                                showExtraButtons = false
                                sortMenuExpanded = false
                                filterMenuExpanded = false
                                overflowMenuExpanded = false
                                hoveredExtraButton = null
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                openedBtnRect = currentButtonRect()
                                latestBridge.onUpdateAzPadOverlay(
                                    ActiveAzPadOverlayState(
                                        rows = latestAzRows,
                                        hoveredLabel = null,
                                        activeAzLetter = null,
                                        anchorButtonRect = openedBtnRect,
                                        boundsHolder = azBoundsHolder
                                    )
                                )
                                return true
                            }

                            fun executeDiscrete(action: FloatingSearchGestureAction) {
                                when (action) {
                                    FloatingSearchGestureAction.OFF -> Unit
                                    FloatingSearchGestureAction.OPEN_SEARCH -> {
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawerSearch()
                                    }
                                    FloatingSearchGestureAction.OPEN_DRAWER -> {
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawer()
                                    }
                                    FloatingSearchGestureAction.EXPAND_ACTIONS -> {
                                        showExtraButtons = !showExtraButtons
                                        if (!showExtraButtons) {
                                            sortMenuExpanded = false
                                            filterMenuExpanded = false
                                            overflowMenuExpanded = false
                                        }
                                    }
                                    FloatingSearchGestureAction.OPEN_AZ_PAD -> {
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawer()
                                    }
                                    FloatingSearchGestureAction.LOCK_SCREEN -> {
                                        showExtraButtons = false
                                        latestBridge.onLockScreen()
                                    }
                                }
                            }

                            fun startGestureAction(
                                action: FloatingSearchGestureAction,
                                allowScrubOnExpand: Boolean
                            ) {
                                when (action) {
                                    FloatingSearchGestureAction.OFF -> Unit
                                    FloatingSearchGestureAction.OPEN_AZ_PAD -> {
                                        if (!startAzPadMode()) {
                                            mode = FloatingSearchActiveGestureMode.HANDLED
                                        }
                                    }
                                    FloatingSearchGestureAction.EXPAND_ACTIONS -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (allowScrubOnExpand) {
                                            showExtraButtons = true
                                            sortMenuExpanded = false
                                            filterMenuExpanded = false
                                            overflowMenuExpanded = false
                                            hoveredExtraButton = null
                                            mode = FloatingSearchActiveGestureMode.SCRUB_ACTIONS
                                        } else {
                                            showExtraButtons = !showExtraButtons
                                            if (!showExtraButtons) {
                                                sortMenuExpanded = false
                                                filterMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            mode = FloatingSearchActiveGestureMode.HANDLED
                                        }
                                    }
                                    FloatingSearchGestureAction.OPEN_SEARCH -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawerSearch()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                    FloatingSearchGestureAction.OPEN_DRAWER -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawer()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                    FloatingSearchGestureAction.LOCK_SCREEN -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onLockScreen()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                }
                            }

                            fun hitTestExtraButton(rootPos: Offset): FloatingSearchExtraButton? {
                                for (btn in latestButtonOrder) {
                                    val rect = extraButtonRects[btn] ?: continue
                                    if (
                                        rootPos.x >= rect.left - scrubHorizSlopPx &&
                                        rootPos.x <= rect.right + scrubHorizSlopPx &&
                                        rootPos.y >= rect.top - scrubVerticalSlopPx &&
                                        rootPos.y <= rect.bottom + scrubVerticalSlopPx
                                    ) {
                                        return btn
                                    }
                                }
                                return null
                            }

                            try {
                                while (pointerDown && mode == FloatingSearchActiveGestureMode.NONE) {
                                    val lpAction = latestLongPressAction
                                    val event = if (lpAction != FloatingSearchGestureAction.OFF) {
                                        val elapsed = SystemClock.uptimeMillis() - startTime
                                        val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                                        withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    } else {
                                        awaitPointerEvent()
                                    }
                                    if (event == null) {
                                        startGestureAction(
                                            action = lpAction,
                                            allowScrubOnExpand = !showExtraButtons
                                        )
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
                                    val absDx = kotlin.math.abs(dx)
                                    val absDy = kotlin.math.abs(dyUp)

                                    if (
                                        latestSwipeUpAction != FloatingSearchGestureAction.OFF &&
                                        dyUp >= swipeUpTriggerPx &&
                                        dyUp > absDx * 1.15f
                                    ) {
                                        change.consume()
                                        startGestureAction(
                                            action = latestSwipeUpAction,
                                            allowScrubOnExpand = true
                                        )
                                        break
                                    }

                                    if (
                                        latestSlideAction != FloatingSearchGestureAction.OFF &&
                                        absDx >= slideTriggerPx &&
                                        absDx >= absDy
                                    ) {
                                        change.consume()
                                        startGestureAction(
                                            action = latestSlideAction,
                                            allowScrubOnExpand = true
                                        )
                                        break
                                    }
                                }

                                if (mode == FloatingSearchActiveGestureMode.NONE) {
                                    val tapAction = latestTapAction
                                    if (showExtraButtons && (tapAction == FloatingSearchGestureAction.OFF || tapAction == FloatingSearchGestureAction.EXPAND_ACTIONS)) {
                                        showExtraButtons = false
                                        sortMenuExpanded = false
                                        filterMenuExpanded = false
                                        overflowMenuExpanded = false
                                    } else {
                                        executeDiscrete(tapAction)
                                    }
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
                                    val coords = buttonCoordsHolder.coords
                                    if (coords == null || !coords.isAttached) continue
                                    val rootPos = coords.localToRoot(change.position)

                                    when (mode) {
                                        FloatingSearchActiveGestureMode.AZ_PAD -> {
                                            val btnRect = openedBtnRect
                                            when (val hit = azBoundsHolder.hitTest(rootPos, latestAzRows, azPadGapSlopPx)) {
                                                AzPadHitResult.NotLaidOut -> Unit
                                                is AzPadHitResult.Cell -> {
                                                    hasEnteredPad = true
                                                    if (hit.cell.hasMatches && hoveredLetter != hit.cell.label) {
                                                        hoveredLetter = hit.cell.label
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        latestBridge.onUpdateAzPadOverlay(
                                                            ActiveAzPadOverlayState(
                                                                rows = latestAzRows,
                                                                hoveredLabel = hoveredLetter,
                                                                activeAzLetter = hoveredLetter,
                                                                anchorButtonRect = btnRect,
                                                                boundsHolder = azBoundsHolder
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
                                                        latestBridge.onUpdateAzPadOverlay(
                                                            ActiveAzPadOverlayState(
                                                                rows = latestAzRows,
                                                                hoveredLabel = AZ_PAD_ALL_SENTINEL,
                                                                activeAzLetter = null,
                                                                anchorButtonRect = btnRect,
                                                                boundsHolder = azBoundsHolder
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        FloatingSearchActiveGestureMode.SCRUB_ACTIONS -> {
                                            val hitBtn = hitTestExtraButton(rootPos)
                                            if (hitBtn != hoveredExtraButton) {
                                                hoveredExtraButton = hitBtn
                                                if (hitBtn != null) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }

                                when (mode) {
                                    FloatingSearchActiveGestureMode.AZ_PAD -> {
                                        val chosen = hoveredLetter?.takeIf { it != AZ_PAD_ALL_SENTINEL }
                                        if (chosen != null) {
                                            latestBridge.onOpenDrawerWithAzLetter(chosen)
                                        }
                                    }
                                    FloatingSearchActiveGestureMode.SCRUB_ACTIONS -> {
                                        when (hoveredExtraButton) {
                                            FloatingSearchExtraButton.SORT -> {
                                                sortMenuExpanded = true
                                                filterMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            FloatingSearchExtraButton.FILTER -> {
                                                filterMenuExpanded = true
                                                sortMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            FloatingSearchExtraButton.MENU -> {
                                                overflowMenuExpanded = true
                                                sortMenuExpanded = false
                                                filterMenuExpanded = false
                                            }
                                            null -> Unit
                                        }
                                    }
                                    else -> Unit
                                }
                            } finally {
                                hoveredExtraButton = null
                                if (mode == FloatingSearchActiveGestureMode.AZ_PAD) {
                                    isAzPadActive = false
                                    latestBridge.onUpdateAzPadOverlay(null)
                                }
                            }
                        }
                    }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = "Floating Search (configurable tap, hold, swipe up & slide gestures)",
                    tint = if (highlighted) palette.onPrimaryContainer else palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    @Composable
    fun ExtraThreeButtons() {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            buttonOrder.forEach { btn ->
                val isBtnHovered = hoveredExtraButton == btn
                val trackModifier = Modifier.onGloballyPositioned { coords ->
                    extraButtonRects[btn] = coords.boundsInRoot()
                }
                when (btn) {
                    FloatingSearchExtraButton.SORT -> {
                        DrawerSortButton(
                            sortMode = bridge.launcherState.settings.drawerSortMode,
                            isAtTop = isNearTop,
                            expandedOverride = sortMenuExpanded,
                            onExpandedChange = { open ->
                                sortMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            highlighted = isBtnHovered,
                            onSelectSortMode = { mode ->
                                sortMenuExpanded = false
                                showExtraButtons = false
                                bridge.onSelectSortModeAndOpenDrawer(mode)
                            },
                            modifier = trackModifier
                        )
                    }
                    FloatingSearchExtraButton.FILTER -> {
                        DrawerFilterButton(
                            filterMode = DrawerFilterMode.ALL,
                            foldersCount = bridge.foldersCount,
                            addedItemsCount = bridge.addedItemsCount,
                            hiddenItemsCount = bridge.hiddenItemsCount,
                            isAtTop = isNearTop,
                            expandedOverride = filterMenuExpanded,
                            onExpandedChange = { open ->
                                filterMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            highlighted = isBtnHovered,
                            onSelectFilterMode = { mode ->
                                filterMenuExpanded = false
                                showExtraButtons = false
                                bridge.onSelectFilterModeAndOpenDrawer(mode)
                            },
                            modifier = trackModifier
                        )
                    }
                    FloatingSearchExtraButton.MENU -> {
                        DrawerOverflowMenuButton(
                            overflowMenuExpanded = overflowMenuExpanded,
                            onOverflowExpandedChange = { open ->
                                overflowMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            onCreateDrawerFolder = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onCreateDrawerFolder()
                            },
                            isEditLocked = bridge.launcherState.settings.lockLayoutEditing,
                            hasReorderablePinnedItems = bridge.hasReorderablePinnedItems,
                            onReorderPinnedItems = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onReorderPinnedItems()
                            },
                            onAddDrawerShortcut = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onAddDrawerShortcut()
                            },
                            onAddDrawerContact = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onAddDrawerContact()
                            },
                            onCreateContact = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onCreateContact()
                            },
                            onOpenSettings = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onOpenFloatingSearchSettings()
                            },
                            onBackupLayout = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onBackupLayout()
                            },
                            onRestoreLayout = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onRestoreLayout()
                            },
                            onWidgetOptionsClick = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                onWidgetOptionsClick()
                            },
                            isAtTop = isNearTop,
                            highlighted = isBtnHovered,
                            modifier = trackModifier
                        )
                    }
                }
            }
        }
    }

    val cornerRadiusDp = LocalLauncherCornerRadiusDp.current
    val capsuleShape = if (cornerRadiusDp >= 22) {
        RoundedCornerShape(999.dp)
    } else {
        RoundedCornerShape((cornerRadiusDp * 1.1f).roundToInt().coerceIn(0, 26).dp)
    }
    val clusterEnter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.84f)
    val clusterExit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.84f)
    Row(
        modifier = modifier
            .then(
                if (showExtraButtons) {
                    Modifier
                        .wallpaperBlurBackdrop(
                            shape = capsuleShape,
                            enabled = true,
                            ignoreParentBlur = true
                        )
                        .frostedGlassSurface(
                            palette = palette,
                            shape = capsuleShape,
                            surfaceColor = palette.dialogSurface.copy(alpha = 0.94f),
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (expandLeft) {
            AnimatedVisibility(
                visible = showExtraButtons,
                enter = clusterEnter,
                exit = clusterExit
            ) {
                ExtraThreeButtons()
            }
            SearchCircleButton()
        } else {
            SearchCircleButton()
            AnimatedVisibility(
                visible = showExtraButtons,
                enter = clusterEnter,
                exit = clusterExit
            ) {
                ExtraThreeButtons()
            }
        }
    }
}
