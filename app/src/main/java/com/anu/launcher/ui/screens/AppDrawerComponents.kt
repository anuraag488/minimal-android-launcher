package com.anu.launcher.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzPadThemeOption
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

internal class DrawerSwipeCloseTracker {
    var gestureStartedAtTop: Boolean = false
    var gestureScrolledGrid: Boolean = false
    var gestureMovedUp: Boolean = false
    var accumulatedDownPx: Float = 0f

    fun onTouchDown(isRestingAtTop: Boolean) {
        gestureStartedAtTop = isRestingAtTop
        gestureScrolledGrid = false
        gestureMovedUp = false
        accumulatedDownPx = 0f
    }

    fun canTrigger(): Boolean =
        gestureStartedAtTop && !gestureScrolledGrid && !gestureMovedUp

    fun invalidate() {
        gestureStartedAtTop = false
        gestureScrolledGrid = true
        gestureMovedUp = true
        accumulatedDownPx = 0f
    }
}

internal data class DrawerAzEntry(
    val label: String
)

internal class DrawerRectHolder {
    var rect: Rect? = null
}

private class DrawerTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var lastBounds: Rect? = null
}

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
            .pointerInput(entries) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val list = latestEntries
                    if (list.isEmpty() || size.height <= 0) return@awaitEachGesture

                    var lastIdx = -1
                    fun dispatchAt(yPx: Float) {
                        val clampedRatio = (yPx / size.height.toFloat()).coerceIn(0f, 0.9999f)
                        val idx = (clampedRatio * list.size).toInt().coerceIn(0, list.lastIndex)
                        if (idx != lastIdx) {
                            lastIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnScrubChange(list[idx], clampedRatio)
                        }
                    }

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
                    latestOnScrubEnd()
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

@Composable
internal fun DrawerSearchAndOverflowRow(
    searchQuery: String,
    isSearchFocused: Boolean,
    searchFocusRequester: FocusRequester,
    overflowMenuExpanded: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onClearSearchFocus: (() -> Unit)? = null,
    alwaysShowClearWhenEmpty: Boolean = false,
    onSearchSubmit: () -> Unit,
    showHiddenItems: Boolean = false,
    hiddenItemsCount: Int = 0,
    onToggleShowHiddenItems: () -> Unit = {},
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
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (isSearchFocused) palette.cardSurfaceElevated else palette.cardSurfaceSubtle)
                .border(
                    width = if (isSearchFocused) 1.5.dp else 1.dp,
                    color = if (isSearchFocused) palette.primary else palette.borderSubtle,
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = if (isSearchFocused) palette.primary else palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_apps_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .onFocusChanged { onSearchFocusChanged(it.isFocused) }
                )
            }
            if (searchQuery.isNotEmpty() || (onClearSearchFocus != null && (isSearchFocused || alwaysShowClearWhenEmpty))) {
                IconButton(
                    onClick = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange("")
                        } else {
                            onClearSearchFocus?.invoke()
                        }
                    },
                    modifier = Modifier.size(34.dp)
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
                                "Unfocus search"
                            },
                            tint = palette.textPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        DrawerHiddenFilterButton(
            showHiddenItems = showHiddenItems,
            hiddenItemsCount = hiddenItemsCount,
            onClick = onToggleShowHiddenItems
        )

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
            onOpenSettings = onOpenSettings,
            onBackupLayout = onBackupLayout,
            onRestoreLayout = onRestoreLayout
        )
    }
}

@Composable
internal fun DrawerHiddenFilterButton(
    showHiddenItems: Boolean,
    hiddenItemsCount: Int,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val btnSize = if (compact) 42.dp else 46.dp
    Box(modifier = modifier.size(btnSize)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (showHiddenItems) palette.primaryContainer else palette.cardSurfaceSubtle)
                .border(
                    width = if (showHiddenItems) 1.5.dp else 1.dp,
                    color = if (showHiddenItems) palette.primary else palette.borderSubtle,
                    shape = CircleShape
                )
        ) {
            Icon(
                painter = painterResource(if (showHiddenItems) R.drawable.ic_visibility else R.drawable.ic_filter_list),
                contentDescription = if (showHiddenItems) "Show normal apps" else "Show hidden items",
                tint = if (showHiddenItems) palette.onPrimaryContainer else palette.textPrimary,
                modifier = Modifier.size(if (compact) 19.dp else 21.dp)
            )
        }
        if (hiddenItemsCount > 0 && !showHiddenItems) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(palette.primary)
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
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Box(modifier = modifier) {
        IconButton(
            onClick = { onOverflowExpandedChange(true) },
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.cardSurfaceSubtle)
                .border(1.dp, palette.borderSubtle, CircleShape)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint = palette.textPrimary
            )
        }

        DropdownMenu(
            expanded = overflowMenuExpanded,
            onDismissRequest = { onOverflowExpandedChange(false) }
        ) {
            if (!isEditLocked && hasReorderablePinnedItems) {
                DropdownMenuItem(
                    text = { Text("Reorder pinned items") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onOverflowExpandedChange(false)
                        onReorderPinnedItems()
                    }
                )
            }
            if (!isEditLocked) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_folder)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder_add),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onCreateDrawerFolder()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_shortcut)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onAddDrawerShortcut()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_contact)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onAddDrawerContact()
                }
            )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.create_contact)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onCreateContact()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onOpenSettings()
                }
            )
            HorizontalDivider(color = palette.divider)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.backup_layout)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_backup),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onBackupLayout()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.restore_layout)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_restore),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    onOverflowExpandedChange(false)
                    onRestoreLayout()
                }
            )
        }
    }
}

internal const val AZ_PAD_ALL_SENTINEL = "__ALL__"

data class DrawerAzPadCell(
    val label: String,
    val displayText: String = label,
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
@Composable
internal fun DrawerBottomSearchPadBar(
    activeAzLetter: String?,
    isPadOpen: Boolean,
    overflowMenuExpanded: Boolean,
    showHiddenItems: Boolean = false,
    hiddenItemsCount: Int = 0,
    onToggleShowHiddenItems: () -> Unit = {},
    padPosition: DrawerAzPadPosition = DrawerAzPadPosition.BOTTOM_CENTER,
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

    val buttonSize = if (compact) 44.dp else 52.dp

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
        Surface(
            modifier = btnModifier
                .size(buttonSize)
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
                                    latestOnPadOpen(currentButtonRect())
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    pointerDown = false
                                    break
                                }
                                val dyUp = startPos.y - change.position.y
                                val dist = (change.position - startPos).getDistance()
                                if (dyUp >= swipeUpTriggerPx || dist >= dragTriggerPx) {
                                    change.consume()
                                    padOpened = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val btnRect = currentButtonRect()
                                    latestOnPadOpen(btnRect)
                                    val coords = buttonCoordsHolder.coords
                                    if (coords != null && coords.isAttached) {
                                        latestOnPadMove(coords.localToRoot(change.position), btnRect)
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
                                    latestOnPadMove(coords.localToRoot(change.position), currentButtonRect())
                                }
                            }
                        } finally {
                            if (padOpened) {
                                latestOnPadClose()
                            }
                        }
                    }
                },
            shape = CircleShape,
            color = if (isPadOpen) palette.primaryContainer else palette.cardSurfaceElevated,
            shadowElevation = if (isPadOpen) 10.dp else 4.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = if (isPadOpen) 1.5.dp else 1.dp,
                        color = if (isPadOpen || activeAzLetter != null) palette.primary else palette.borderStrong,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = stringResource(R.string.search_apps_placeholder),
                    tint = if (isPadOpen || activeAzLetter != null) palette.primary else palette.textPrimary,
                    modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (compact) 2.dp else 4.dp, bottom = if (compact) 2.dp else 10.dp)
    ) {
        when (padPosition) {
            DrawerAzPadPosition.BOTTOM_LEFT -> {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchPadCircleButton()
                    if (activeAzLetter != null && !isPadOpen) {
                        ClearFilterPill()
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerHiddenFilterButton(
                        showHiddenItems = showHiddenItems,
                        hiddenItemsCount = hiddenItemsCount,
                        compact = compact,
                        onClick = onToggleShowHiddenItems
                    )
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
                        onOpenSettings = onOpenSettings,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout
                    )
                }
            }

            DrawerAzPadPosition.BOTTOM_CENTER -> {
                if (activeAzLetter != null && !isPadOpen) {
                    Box(modifier = Modifier.align(Alignment.CenterStart)) {
                        ClearFilterPill()
                    }
                }
                SearchPadCircleButton(btnModifier = Modifier.align(Alignment.Center))
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerHiddenFilterButton(
                        showHiddenItems = showHiddenItems,
                        hiddenItemsCount = hiddenItemsCount,
                        compact = compact,
                        onClick = onToggleShowHiddenItems
                    )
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
                        onOpenSettings = onOpenSettings,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout
                    )
                }
            }

            DrawerAzPadPosition.BOTTOM_RIGHT -> {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerHiddenFilterButton(
                        showHiddenItems = showHiddenItems,
                        hiddenItemsCount = hiddenItemsCount,
                        compact = compact,
                        onClick = onToggleShowHiddenItems
                    )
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
                        onOpenSettings = onOpenSettings,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeAzLetter != null && !isPadOpen) {
                        ClearFilterPill()
                    }
                    SearchPadCircleButton()
                }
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
    hoveredLabel: String?,
    activeAzLetter: String?,
    anchorButtonRect: Rect?,
    boundsHolder: DrawerAzPadBoundsHolder,
    padTheme: DrawerAzPadThemeOption = DrawerAzPadThemeOption.MATCH_THEME,
    dimBackground: Boolean = false,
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
    val padShape = RoundedCornerShape(24.dp)

    val padSurfaceColor = when (padTheme) {
        DrawerAzPadThemeOption.MATCH_THEME -> palette.dialogSurface
        DrawerAzPadThemeOption.DARK -> Color(0xF2111622)
        DrawerAzPadThemeOption.AMOLED -> Color(0xFA000000)
        DrawerAzPadThemeOption.LIGHT -> Color(0xF6F8FAFC)
        DrawerAzPadThemeOption.ACCENT -> lerp(palette.dialogSurface, palette.primaryContainer, 0.58f)
        DrawerAzPadThemeOption.GLASS -> palette.dialogSurface.copy(alpha = 0.68f)
    }
    val padBorderColor = when (padTheme) {
        DrawerAzPadThemeOption.LIGHT -> Color(0x330F172A)
        DrawerAzPadThemeOption.AMOLED -> Color(0x44FFFFFF)
        DrawerAzPadThemeOption.ACCENT -> palette.primary.copy(alpha = 0.78f)
        else -> palette.primary.copy(alpha = 0.45f)
    }
    val padCellActiveBg = when (padTheme) {
        DrawerAzPadThemeOption.MATCH_THEME -> palette.cardSurfaceSubtle
        DrawerAzPadThemeOption.DARK -> Color(0xFF1F2737)
        DrawerAzPadThemeOption.AMOLED -> Color(0xFF141820)
        DrawerAzPadThemeOption.LIGHT -> Color(0xFFE2E8F0)
        DrawerAzPadThemeOption.ACCENT -> palette.primaryContainer.copy(alpha = 0.72f)
        DrawerAzPadThemeOption.GLASS -> palette.cardSurfaceSubtle.copy(alpha = 0.55f)
    }
    val padCellTextColor = when (padTheme) {
        DrawerAzPadThemeOption.MATCH_THEME -> palette.textPrimary
        DrawerAzPadThemeOption.DARK, DrawerAzPadThemeOption.AMOLED -> Color(0xFFF8FAFC)
        DrawerAzPadThemeOption.LIGHT -> Color(0xFF0F172A)
        DrawerAzPadThemeOption.ACCENT -> palette.onPrimaryContainer
        DrawerAzPadThemeOption.GLASS -> palette.textPrimary
    }
    val padCellInactiveTextColor = when (padTheme) {
        DrawerAzPadThemeOption.LIGHT -> Color(0x4D0F172A)
        DrawerAzPadThemeOption.DARK, DrawerAzPadThemeOption.AMOLED -> Color(0x4DF8FAFC)
        else -> palette.textHint.copy(alpha = 0.30f)
    }
    val padIdlePillTextColor = when (padTheme) {
        DrawerAzPadThemeOption.LIGHT -> Color(0xFF334155)
        DrawerAzPadThemeOption.DARK, DrawerAzPadThemeOption.AMOLED -> Color(0xFFCBD5E1)
        DrawerAzPadThemeOption.ACCENT -> palette.onPrimaryContainer
        else -> palette.textSecondary
    }

    DisposableEffect(rows, boundsHolder) {
        boundsHolder.cellRects.clear()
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
                val isAllHovered = hoveredLabel == AZ_PAD_ALL_SENTINEL
                val isLetterHovered = hoveredLabel != null && !isAllHovered
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLetterHovered || isAllHovered) palette.primaryContainer else padSurfaceColor,
                    shadowElevation = 8.dp
                ) {
                    Box(
                        modifier = Modifier
                            .border(
                                width = if (isLetterHovered || isAllHovered) 1.5.dp else 1.dp,
                                color = if (isLetterHovered || isAllHovered) palette.primary else padBorderColor,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                isAllHovered -> "All apps"
                                isLetterHovered -> hoveredLabel!!
                                else -> "Slide over letters • Outside for all"
                            },
                            style = if (isLetterHovered) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                            fontWeight = if (isLetterHovered || isAllHovered) FontWeight.Bold else FontWeight.Medium,
                            color = if (isLetterHovered || isAllHovered) palette.onPrimaryContainer else padIdlePillTextColor,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = padShape,
                    color = padSurfaceColor,
                    shadowElevation = 16.dp
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, padBorderColor, padShape)
                            .onGloballyPositioned { coords ->
                                boundsHolder.padRect = coords.boundsInRoot()
                            }
                            .padding(8.dp)
                    ) {
                        val padInnerWidth = maxWidth
                        val cellGap = 4.dp
                        val fixedCellWidth = ((padInnerWidth - cellGap * 6) / 7f).coerceAtLeast(30.dp)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(cellGap)
                        ) {
                            rows.forEach { row ->
                                val isWideDigitRow = row.size > 7
                                val rowCellWidth = if (isWideDigitRow) {
                                    ((padInnerWidth - cellGap * (row.size - 1)) / row.size.toFloat()).coerceAtLeast(24.dp)
                                } else {
                                    fixedCellWidth
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isWideDigitRow) 38.dp else 44.dp),
                                    horizontalArrangement = Arrangement.spacedBy(cellGap, Alignment.CenterHorizontally)
                                ) {
                                    row.forEach { cell ->
                                        val isHovered = hoveredLabel == cell.label
                                        val isSelected = !isHovered && activeAzLetter == cell.label
                                        val cellShape = RoundedCornerShape(12.dp)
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
                                                text = cell.displayText,
                                                fontSize = when {
                                                    isHovered -> 17.sp
                                                    isWideDigitRow -> 13.sp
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
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val containerW = constraints.maxWidth.coerceAtLeast(1)
        val containerH = constraints.maxHeight.coerceAtLeast(1)
        val safeTop = (statusTopPx + verticalMarginPx).coerceIn(0, containerH)
        val safeBottom = (containerH - bottomInsetPx - verticalMarginPx).coerceIn(safeTop + 1, containerH)
        val availW = (containerW - sideMarginPx * 2).coerceAtLeast(1).coerceAtMost(maxPadWidthPx)
        val availH = (safeBottom - safeTop).coerceAtLeast(1)

        val placeable = measurables.first().measure(
            Constraints(minWidth = 0, maxWidth = availW, minHeight = 0, maxHeight = availH)
        )
        val popW = placeable.width
        val popH = placeable.height
        val placeX = ((containerW - popW) / 2).coerceIn(sideMarginPx, (containerW - sideMarginPx - popW).coerceAtLeast(sideMarginPx))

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppShortcutSearchResultRow(
    shortcut: AvailableAppShortcutItem,
    parentAppIcon: ImageBitmap?,
    iconShape: IconShapeOption,
    onLaunch: () -> Unit,
    onPin: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onLaunch,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPin()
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
                        tint = palette.primary,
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
    onLongClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
}

@Composable
internal fun DraggableDrawerTile(
    payload: DragPayload,
    boundsKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val posHolder = remember(boundsKey) { DrawerTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)
    val latestDispose by rememberUpdatedState(onDisposeBounds)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)

    DisposableEffect(boundsKey) {
        onDispose { latestDispose() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.rootPosition = coords.positionInRoot()
                val bounds = coords.boundsInRoot()
                if (bounds != posHolder.lastBounds) {
                    posHolder.lastBounds = bounds
                    latestBoundsChanged(bounds)
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                        .border(2.dp, LocalLauncherPalette.current.secondary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .pointerInput(boundsKey) {
                var movedDistance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestStart(latestPayload, posHolder.rootPosition + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        movedDistance += dragAmount.getDistance()
                        latestDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
