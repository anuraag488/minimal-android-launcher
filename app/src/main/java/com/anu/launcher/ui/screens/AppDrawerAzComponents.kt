package com.anu.launcher.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlin.math.roundToInt

internal data class DrawerAzEntry(
    val label: String
)

internal class DrawerAzScrubState {
    var activeLabel by mutableStateOf<String?>(null)
    var yRatio by mutableFloatStateOf(0f)
    var containerHeightPx by mutableIntStateOf(0)
}

@Composable
internal fun DrawerAzScrubBubble(
    scrubState: DrawerAzScrubState,
    isLeftRail: Boolean,
    modifier: Modifier = Modifier
) {
    val bubbleLetter = scrubState.activeLabel ?: return
    val containerHeightPx = scrubState.containerHeightPx
    if (containerHeightPx <= 0) return

    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val bubbleSizePx = with(density) { 54.dp.roundToPx() }
    val maxOffsetY = (containerHeightPx - bubbleSizePx).coerceAtLeast(0)
    val bubbleY = ((scrubState.yRatio * containerHeightPx) - bubbleSizePx / 2f)
        .roundToInt()
        .coerceIn(0, maxOffsetY)
    val bubbleOffsetX = with(density) { (if (isLeftRail) 36.dp else (-36).dp).roundToPx() }

    Surface(
        modifier = modifier
            .offset { IntOffset(x = bubbleOffsetX, y = bubbleY) }
            .size(54.dp),
        shape = CircleShape,
        color = palette.primaryContainer,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(1.5.dp, palette.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = bubbleLetter,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onPrimaryContainer
            )
        }
    }
}

@Composable
internal fun DrawerAzFastScrollRail(
    entries: List<DrawerAzEntry>,
    visibleRailLabelState: State<String?>,
    selectedAzLetter: String? = null,
    scrubState: DrawerAzScrubState,
    onScrubChange: (entry: DrawerAzEntry, yRatio: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val latestEntries by rememberUpdatedState(entries)
    val latestOnScrubChange by rememberUpdatedState(onScrubChange)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)
    val scrubLabel = scrubState.activeLabel
    val isScrubbing = scrubLabel != null
    val activeLabel = scrubLabel ?: selectedAzLetter ?: visibleRailLabelState.value

    val railShape = RoundedCornerShape(12.dp)
    val fontSize = when {
        entries.size > 24 -> 9.sp
        entries.size > 18 -> 10.sp
        else -> 11.sp
    }

    Column(
        modifier = modifier
            .width(24.dp)
            .clip(railShape)
            .background(
                if (isScrubbing) palette.cardSurfaceElevated else palette.cardSurfaceSubtle.copy(alpha = 0.72f)
            )
            .border(
                width = if (isScrubbing) 1.dp else 0.5.dp,
                color = if (isScrubbing) palette.primary.copy(alpha = 0.7f) else palette.borderSubtle,
                shape = railShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val list = latestEntries
                    if (list.isEmpty() || size.height <= 0) return@awaitEachGesture

                    var lastIdx = -1
                    fun dispatchAt(yPx: Float) {
                        val currentList = latestEntries
                        if (currentList.isEmpty() || size.height <= 0) return
                        val clampedRatio = (yPx / size.height.toFloat()).coerceIn(0f, 0.9999f)
                        val idx = (clampedRatio * currentList.size).toInt().coerceIn(0, currentList.lastIndex)
                        if (idx != lastIdx) {
                            lastIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnScrubChange(currentList[idx], clampedRatio)
                        }
                    }

                    try {
                        down.consume()
                        dispatchAt(down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            dispatchAt(change.position.y)
                        }
                    } finally {
                        latestOnScrubEnd()
                    }
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        entries.forEach { entry ->
            val isActive = entry.label == activeLabel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.label,
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) palette.primary else palette.textMuted,
                    maxLines = 1
                )
            }
        }
    }
}

internal const val AZ_PAD_ALL_SENTINEL = "__ALL__"

data class DrawerAzPadCell(
    val label: String,
    val hasMatches: Boolean
)

sealed interface AzPadHitResult {
    data object NotLaidOut : AzPadHitResult
    data object OutsidePad : AzPadHitResult
    data object InsideEmpty : AzPadHitResult
    data class Cell(val cell: DrawerAzPadCell) : AzPadHitResult
}

class DrawerAzPadBoundsHolder {
    var padRect: Rect? = null
    val cellRects = HashMap<String, Rect>()

    fun clear() {
        padRect = null
        cellRects.clear()
    }

    fun hitTest(rootPos: Offset, rows: List<List<DrawerAzPadCell>>, gapSlopPx: Float): AzPadHitResult {
        val rect = padRect ?: return AzPadHitResult.NotLaidOut
        if (rows.isEmpty() || rect.width <= 0f || rect.height <= 0f) return AzPadHitResult.NotLaidOut
        if (!rect.contains(rootPos)) return AzPadHitResult.OutsidePad

        var bestCell: DrawerAzPadCell? = null
        var bestDistSq = gapSlopPx * gapSlopPx
        for (row in rows) {
            for (cell in row) {
                val cRect = cellRects[cell.label] ?: continue
                if (cRect.contains(rootPos)) {
                    return AzPadHitResult.Cell(cell)
                }
                val dx = when {
                    rootPos.x < cRect.left -> cRect.left - rootPos.x
                    rootPos.x > cRect.right -> rootPos.x - cRect.right
                    else -> 0f
                }
                val dy = when {
                    rootPos.y < cRect.top -> cRect.top - rootPos.y
                    rootPos.y > cRect.bottom -> rootPos.y - cRect.bottom
                    else -> 0f
                }
                val dSq = dx * dx + dy * dy
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq
                    bestCell = cell
                }
            }
        }
        return if (bestCell != null) AzPadHitResult.Cell(bestCell) else AzPadHitResult.InsideEmpty
    }
}

data class ActiveAzPadOverlayState(
    val rows: List<List<DrawerAzPadCell>>,
    val hoveredLabel: String?,
    val activeAzLetter: String?,
    val anchorButtonRect: Rect?,
    val boundsHolder: DrawerAzPadBoundsHolder
)

private class AzPadButtonCoordsHolder {
    var coords: LayoutCoordinates? = null
    var lastRect: Rect? = null
}

/**
 * Single bottom-center Search button with dual gesture:
 *  - Tap: opens the text search bar and keyboard
 *  - Long-press or swipe up: opens the fixed 4–5 row A–Z overlay pad; glide across letters
 *    without lifting (or swipe outside the pad to show all apps) and release to auto-hide.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerBottomSearchPadBar(
    activeAzLetter: String?,
    isPadOpen: Boolean,
    overflowMenuExpanded: Boolean,
    filterMode: DrawerFilterMode = DrawerFilterMode.ALL,
    foldersCount: Int = 0,
    addedItemsCount: Int = 0,
    recentlyUpdatedCount: Int = 0,
    hiddenItemsCount: Int = 0,
    onSelectFilterMode: (DrawerFilterMode) -> Unit = {},
    sortMode: DrawerSortMode = DrawerSortMode.SMART,
    onSelectSortMode: (DrawerSortMode) -> Unit = {},
    padPosition: DrawerAzPadPosition = DrawerAzPadPosition.BOTTOM_CENTER,
    isAtTop: Boolean = false,
    compact: Boolean = false,
    onTapSearch: () -> Unit,
    onClearAzFilter: () -> Unit,
    onPadOpen: (buttonRect: Rect?) -> Unit,
    onPadMove: (rootPos: Offset, buttonRect: Rect?) -> Unit,
    onPadClose: () -> Unit,
    onOverflowExpandedChange: (Boolean) -> Unit,
    onCreateDrawerFolder: () -> Unit,
    isEditLocked: Boolean = false,
    hasReorderablePinnedItems: Boolean = false,
    onReorderPinnedItems: () -> Unit = {},
    onAddDrawerShortcut: () -> Unit,
    onAddDrawerContact: () -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onWidgetOptionsClick: (() -> Unit)? = null,
    controlBarOrder: List<DrawerControlBarButton> = DrawerControlBarButton.DEFAULT_ORDER,
    hiddenControlBarButtons: Set<DrawerControlBarButton> = emptySet(),
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeUpTriggerPx = with(density) { 14.dp.toPx() }
    val dragTriggerPx = with(density) { 18.dp.toPx() }
    val buttonCoordsHolder = remember { AzPadButtonCoordsHolder() }

    val latestOnTapSearch by rememberUpdatedState(onTapSearch)
    val latestOnPadOpen by rememberUpdatedState(onPadOpen)
    val latestOnPadMove by rememberUpdatedState(onPadMove)
    val latestOnPadClose by rememberUpdatedState(onPadClose)
    val latestIsAtTop by rememberUpdatedState(isAtTop)

    val buttonSize = 44.dp
    val iconSize = 20.dp

    @Composable
    fun ClearFilterPill() {
        val letter = activeAzLetter ?: return
        Row(
            modifier = Modifier
                .height(if (compact) 34.dp else 38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(palette.primaryContainer)
                .border(1.dp, palette.primary.copy(alpha = 0.6f), RoundedCornerShape(19.dp))
                .clickable(onClick = onClearAzFilter)
                .padding(horizontal = if (compact) 9.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Clear filter",
                tint = palette.onPrimaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = letter,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onPrimaryContainer
            )
        }
    }

    @Composable
    fun SearchPadCircleButton(btnModifier: Modifier = Modifier) {
        val isSearchHighlighted = isPadOpen || activeAzLetter != null
        val iconShape = LocalLauncherIconShape.current
        val searchBtnShape = remember(iconShape) { iconComposeShape(iconShape) }
        Box(
            modifier = btnModifier
                .size(buttonSize)
                .clip(searchBtnShape)
                .background(if (isSearchHighlighted) palette.primaryContainer else palette.cardSurfaceSubtle)
                .border(
                    width = if (isSearchHighlighted) 1.5.dp else 1.dp,
                    color = if (isSearchHighlighted) palette.primary else palette.borderSubtle,
                    shape = searchBtnShape
                )
                .onGloballyPositioned { coords ->
                    buttonCoordsHolder.coords = coords
                    buttonCoordsHolder.lastRect = coords.boundsInRoot()
                }
                .pointerInput(swipeUpTriggerPx, dragTriggerPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startPos = down.position
                        val startTime = SystemClock.uptimeMillis()
                        val longPressMs = 260L
                        var padOpened = false
                        var pointerDown = true
                        var openedBtnRect: Rect? = null

                        fun currentButtonRect(): Rect? {
                            val c = buttonCoordsHolder.coords
                            return if (c != null && c.isAttached) c.boundsInRoot() else buttonCoordsHolder.lastRect
                        }

                        try {
                            while (pointerDown && !padOpened) {
                                val elapsed = SystemClock.uptimeMillis() - startTime
                                val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                                val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                if (event == null) {
                                    padOpened = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openedBtnRect = currentButtonRect()
                                    latestOnPadOpen(openedBtnRect)
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    pointerDown = false
                                    break
                                }
                                val dyDirectional = if (latestIsAtTop) {
                                    change.position.y - startPos.y
                                } else {
                                    startPos.y - change.position.y
                                }
                                val dist = (change.position - startPos).getDistance()
                                if (dyDirectional >= swipeUpTriggerPx || dist >= dragTriggerPx) {
                                    change.consume()
                                    padOpened = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openedBtnRect = currentButtonRect()
                                    latestOnPadOpen(openedBtnRect)
                                    val coords = buttonCoordsHolder.coords
                                    if (coords != null && coords.isAttached) {
                                        latestOnPadMove(coords.localToRoot(change.position), openedBtnRect)
                                    }
                                    break
                                }
                            }

                            if (!padOpened) {
                                latestOnTapSearch()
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
                                if (coords != null && coords.isAttached) {
                                    latestOnPadMove(coords.localToRoot(change.position), openedBtnRect)
                                }
                            }
                        } finally {
                            if (padOpened) {
                                latestOnPadClose()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.search_apps_placeholder),
                tint = if (isSearchHighlighted) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
    }

    val visibleButtons = remember(controlBarOrder, hiddenControlBarButtons) {
        DrawerControlBarButton.sanitizeOrder(controlBarOrder).filterNot { it in hiddenControlBarButtons }
    }
    val hasClearPill = activeAzLetter != null && !isPadOpen
    if (visibleButtons.isEmpty() && !hasClearPill) return

    val groupAlignment = when (padPosition) {
        DrawerAzPadPosition.BOTTOM_LEFT -> Alignment.CenterStart
        DrawerAzPadPosition.BOTTOM_CENTER -> Alignment.Center
        DrawerAzPadPosition.BOTTOM_RIGHT -> Alignment.CenterEnd
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onWidgetOptionsClick != null) {
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = onWidgetOptionsClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(
                top = if (compact) 2.dp else if (isAtTop) 2.dp else 4.dp,
                bottom = if (compact) 2.dp else if (isAtTop) 6.dp else 10.dp
            )
    ) {
        Row(
            modifier = Modifier.align(groupAlignment),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (padPosition == DrawerAzPadPosition.BOTTOM_RIGHT && hasClearPill) {
                ClearFilterPill()
            }
            visibleButtons.forEach { btn ->
                when (btn) {
                    DrawerControlBarButton.SEARCH -> SearchPadCircleButton()
                    DrawerControlBarButton.SORT -> DrawerSortButton(
                        sortMode = sortMode,
                        isAtTop = isAtTop,
                        onSelectSortMode = onSelectSortMode
                    )
                    DrawerControlBarButton.FILTER -> DrawerFilterButton(
                        filterMode = filterMode,
                        foldersCount = foldersCount,
                        addedItemsCount = addedItemsCount,
                        recentlyUpdatedCount = recentlyUpdatedCount,
                        hiddenItemsCount = hiddenItemsCount,
                        isAtTop = isAtTop,
                        onSelectFilterMode = onSelectFilterMode
                    )
                    DrawerControlBarButton.MENU -> DrawerOverflowMenuButton(
                        overflowMenuExpanded = overflowMenuExpanded,
                        onOverflowExpandedChange = onOverflowExpandedChange,
                        onCreateDrawerFolder = onCreateDrawerFolder,
                        isEditLocked = isEditLocked,
                        hasReorderablePinnedItems = hasReorderablePinnedItems,
                        onReorderPinnedItems = onReorderPinnedItems,
                        onAddDrawerShortcut = onAddDrawerShortcut,
                        onAddDrawerContact = onAddDrawerContact,
                        onCreateContact = onCreateContact,
                        onOpenSettings = onOpenSettings,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout,
                        onWidgetOptionsClick = onWidgetOptionsClick,
                        isAtTop = isAtTop
                    )
                }
            }
            if (padPosition != DrawerAzPadPosition.BOTTOM_RIGHT && hasClearPill) {
                ClearFilterPill()
            }
        }
    }
}

/**
 * Floating 4–5 row fixed A–Z overlay pad anchored right above (or below if near the top edge)
 * the triggering Search button. Works identically for both the full App Drawer and the Home
 * App Drawer widget (unclipped). Swiping outside the pad shows all apps; lifting auto-hides.
 */
@Composable
internal fun DrawerAzPadOverlay(
    rows: List<List<DrawerAzPadCell>>,
    hoveredLabel: String? = null,
    activeAzLetter: String?,
    anchorButtonRect: Rect?,
    boundsHolder: DrawerAzPadBoundsHolder,
    dimBackground: Boolean = false,
    widthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    hoveredLabelProvider: (() -> String?)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val bottomInsetPx = maxOf(navBottomPx, imeBottomPx)
    val sideMarginPx = with(density) { 10.dp.roundToPx() }
    val verticalMarginPx = with(density) { 10.dp.roundToPx() }
    val anchorGapPx = with(density) { 6.dp.roundToPx() }
    val maxPadWidthPx = with(density) { 416.dp.roundToPx() }
    val minPadWidthPx = with(density) { 216.dp.roundToPx() }
    val clampedWidthPct = widthPercent.coerceIn(
        DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
        DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
    )
    val showPillBelow = anchorButtonRect != null &&
        anchorButtonRect.top < (statusTopPx + with(density) { 240.dp.toPx() })
    val padShape = MaterialTheme.shapes.large
    val readHoveredLabel: () -> String? = hoveredLabelProvider ?: { hoveredLabel }

    val padSurfaceColor = palette.dialogSurface
    val padBorderColor = palette.primary.copy(alpha = 0.45f)
    val padCellActiveBg = palette.cardSurfaceSubtle
    val padCellTextColor = palette.textPrimary
    val padCellInactiveTextColor = palette.textHint.copy(alpha = 0.32f)
    val padIdlePillTextColor = palette.textSecondary

    LaunchedEffect(rows, boundsHolder) {
        val validLabels = HashSet<String>()
        rows.forEach { row -> row.forEach { validLabels.add(it.label) } }
        boundsHolder.cellRects.keys.retainAll(validLabels)
    }

    DisposableEffect(boundsHolder) {
        onDispose {
            boundsHolder.clear()
        }
    }

    Layout(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (dimBackground) Modifier.background(Color(0x88000000)) else Modifier
            ),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                @Composable
                fun PadGridCard() {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = padShape,
                        color = if (palette.isTransparentTheme) Color.Transparent else padSurfaceColor,
                        shadowElevation = if (palette.isTransparentTheme) 0.dp else 16.dp
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wallpaperBlurBackdrop(
                                    shape = padShape,
                                    ignoreParentBlur = true
                                )
                                .then(
                                    if (palette.isTransparentTheme) {
                                        Modifier.frostedGlassSurface(
                                            palette = palette,
                                            shape = padShape,
                                            surfaceColor = padSurfaceColor,
                                            borderWidth = 1.dp,
                                            elevatedSheen = true
                                        )
                                    } else {
                                        Modifier.border(1.dp, padBorderColor, padShape)
                                    }
                                )
                                .onGloballyPositioned { coords ->
                                    boundsHolder.padRect = coords.boundsInRoot()
                                }
                                .padding(if (clampedWidthPct <= 75) 6.dp else 8.dp)
                        ) {
                            val padInnerWidth = maxWidth
                            val isCompactPad = padInnerWidth < 270.dp
                            val cellGap = if (isCompactPad) 3.dp else 4.dp
                            val fixedCellWidth = ((padInnerWidth - cellGap * 6) / 7f).coerceAtLeast(22.dp)
                            val cellShape = remember(isCompactPad) {
                                RoundedCornerShape(if (isCompactPad) 10.dp else 12.dp)
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(cellGap)
                            ) {
                                rows.forEach { row ->
                                    val isWideDigitRow = row.size > 7
                                    val rowCellWidth = if (isWideDigitRow) {
                                        ((padInnerWidth - cellGap * (row.size - 1)) / row.size.toFloat()).coerceAtLeast(18.dp)
                                    } else {
                                        fixedCellWidth
                                    }
                                    val rowHeight = when {
                                        isWideDigitRow && isCompactPad -> 34.dp
                                        isWideDigitRow -> 38.dp
                                        isCompactPad -> 38.dp
                                        else -> 44.dp
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(rowHeight),
                                        horizontalArrangement = Arrangement.spacedBy(cellGap, Alignment.CenterHorizontally)
                                    ) {
                                        row.forEach { cell ->
                                            AzPadCellTile(
                                                cell = cell,
                                                activeAzLetter = activeAzLetter,
                                                readHoveredLabel = readHoveredLabel,
                                                rowCellWidth = rowCellWidth,
                                                isCompactPad = isCompactPad,
                                                isWideDigitRow = isWideDigitRow,
                                                cellShape = cellShape,
                                                padCellActiveBg = padCellActiveBg,
                                                padCellTextColor = padCellTextColor,
                                                padCellInactiveTextColor = padCellInactiveTextColor,
                                                boundsHolder = boundsHolder
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showPillBelow) {
                    PadGridCard()
                    Spacer(modifier = Modifier.height(8.dp))
                    AzPadStatusPill(
                        readHoveredLabel = readHoveredLabel,
                        clampedWidthPct = clampedWidthPct,
                        padSurfaceColor = padSurfaceColor,
                        padBorderColor = padBorderColor,
                        padIdlePillTextColor = padIdlePillTextColor
                    )
                } else {
                    AzPadStatusPill(
                        readHoveredLabel = readHoveredLabel,
                        clampedWidthPct = clampedWidthPct,
                        padSurfaceColor = padSurfaceColor,
                        padBorderColor = padBorderColor,
                        padIdlePillTextColor = padIdlePillTextColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PadGridCard()
                }
            }
        }
    ) { measurables, constraints ->
        val containerW = constraints.maxWidth.coerceAtLeast(1)
        val containerH = constraints.maxHeight.coerceAtLeast(1)
        val safeTop = (statusTopPx + verticalMarginPx).coerceIn(0, (containerH - 1).coerceAtLeast(0))
        val safeBottom = (containerH - bottomInsetPx - verticalMarginPx)
            .coerceIn((safeTop + 1).coerceAtMost(containerH), containerH)
        val maxFullW = (containerW - sideMarginPx * 2).coerceAtLeast(1).coerceAtMost(maxPadWidthPx)
        val availW = (maxFullW * (clampedWidthPct / 100f)).roundToInt()
            .coerceIn(minOf(minPadWidthPx, maxFullW), maxFullW)
        val availH = (safeBottom - safeTop).coerceAtLeast(1)

        val placeable = measurables.firstOrNull()?.measure(
            Constraints(minWidth = 0, maxWidth = availW, minHeight = 0, maxHeight = availH)
        ) ?: return@Layout layout(containerW, containerH) {}
        val popW = placeable.width
        val popH = placeable.height
        val maxX = (containerW - sideMarginPx - popW).coerceAtLeast(sideMarginPx)
        val placeX = if (anchorButtonRect != null) {
            (anchorButtonRect.center.x - popW / 2f).roundToInt().coerceIn(sideMarginPx, maxX)
        } else {
            ((containerW - popW) / 2).coerceIn(sideMarginPx, maxX)
        }

        val placeY = if (anchorButtonRect != null) {
            val aboveY = (anchorButtonRect.top - anchorGapPx - popH).roundToInt()
            val belowY = (anchorButtonRect.bottom + anchorGapPx).roundToInt()
            when {
                aboveY >= safeTop -> aboveY
                belowY + popH <= safeBottom -> belowY
                else -> aboveY.coerceIn(safeTop, (safeBottom - popH).coerceAtLeast(safeTop))
            }
        } else {
            val fallbackBottomGap = with(density) { 64.dp.roundToPx() }
            (safeBottom - fallbackBottomGap - popH).coerceIn(safeTop, (safeBottom - popH).coerceAtLeast(safeTop))
        }

        layout(containerW, containerH) {
            placeable.placeRelative(placeX, placeY)
        }
    }
}

@Composable
private fun AzPadStatusPill(
    readHoveredLabel: () -> String?,
    clampedWidthPct: Int,
    padSurfaceColor: Color,
    padBorderColor: Color,
    padIdlePillTextColor: Color
) {
    val palette = LocalLauncherPalette.current
    val hoveredLabel = readHoveredLabel()
    val isAllHovered = hoveredLabel == AZ_PAD_ALL_SENTINEL
    val isLetterHovered = hoveredLabel != null && !isAllHovered
    val pillShape = RoundedCornerShape(999.dp)

    Surface(
        shape = pillShape,
        color = if (isLetterHovered || isAllHovered) palette.primaryContainer else padSurfaceColor,
        shadowElevation = 8.dp,
        modifier = Modifier.height(34.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .border(
                    width = if (isLetterHovered || isAllHovered) 1.5.dp else 1.dp,
                    color = if (isLetterHovered || isAllHovered) palette.primary else padBorderColor,
                    shape = pillShape
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isAllHovered -> "All apps"
                    isLetterHovered -> hoveredLabel.orEmpty()
                    clampedWidthPct <= 75 -> "Slide letters • Outside = all"
                    else -> "Slide over letters • Outside for all"
                },
                style = if (isLetterHovered) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                fontWeight = if (isLetterHovered || isAllHovered) FontWeight.Bold else FontWeight.Medium,
                color = if (isLetterHovered || isAllHovered) palette.onPrimaryContainer else padIdlePillTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AzPadCellTile(
    cell: DrawerAzPadCell,
    activeAzLetter: String?,
    readHoveredLabel: () -> String?,
    rowCellWidth: Dp,
    isCompactPad: Boolean,
    isWideDigitRow: Boolean,
    cellShape: RoundedCornerShape,
    padCellActiveBg: Color,
    padCellTextColor: Color,
    padCellInactiveTextColor: Color,
    boundsHolder: DrawerAzPadBoundsHolder
) {
    val palette = LocalLauncherPalette.current
    val isHovered = readHoveredLabel() == cell.label
    val isSelected = !isHovered && activeAzLetter == cell.label
    val bgColor = when {
        isHovered -> palette.primary
        isSelected -> palette.primaryContainer
        cell.hasMatches -> padCellActiveBg
        else -> Color.Transparent
    }
    val textColor = when {
        isHovered -> palette.onPrimary
        isSelected -> palette.onPrimaryContainer
        cell.hasMatches -> padCellTextColor
        else -> padCellInactiveTextColor
    }
    Box(
        modifier = Modifier
            .width(rowCellWidth)
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                boundsHolder.cellRects[cell.label] = coords.boundsInRoot()
            }
            .clip(cellShape)
            .background(bgColor)
            .then(
                if (isSelected || isHovered) {
                    Modifier.border(
                        width = if (isHovered) 1.5.dp else 1.dp,
                        color = palette.primary,
                        shape = cellShape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = cell.label,
            fontSize = when {
                isHovered && isCompactPad -> 15.sp
                isHovered -> 17.sp
                isWideDigitRow && isCompactPad -> 11.sp
                isWideDigitRow -> 13.sp
                isCompactPad -> 13.5.sp
                else -> 15.sp
            },
            fontWeight = when {
                isHovered || isSelected -> FontWeight.Bold
                cell.hasMatches -> FontWeight.SemiBold
                else -> FontWeight.Normal
            },
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
