package com.anu.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.model.IconAppearanceConfig
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clipToBounds
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.CompactChipMetrics
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSortMode
import kotlin.math.abs
import kotlin.math.roundToInt
import com.anu.launcher.model.DrawerScrollMode
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.Spring
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.components.CompactChipTrailingBadges
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.ui.components.estimateCompactChipTrailingBadgesWidthDp
import com.anu.launcher.model.NotificationWidgetConfig

internal class DrawerGridRenderEnv(
    val palette: LauncherPalette,
    val haptic: HapticFeedback,
    val keyboardController: SoftwareKeyboardController?,
    val scope: CoroutineScope,
    val gridState: LazyGridState,
    val state: LauncherState,
    val appsByKey: Map<String, AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val drawerCols: Int,
    val drawerIconSize: Dp,
    val drawerTileHeight: Dp,
    val drawerTilePadding: Dp,
    val drawerLabelGap: Dp,
    val isCompactChipsMode: Boolean,
    val drawerChipColumns: Int,
    val chipMetrics: CompactChipMetrics,
    val drawerWidthPx: Float,
    val drawerDensity: Float,
    val chipTextMeasurer: TextMeasurer,
    val chipTextStyle: TextStyle,
    val notificationBadgesByPackage: Map<String, NotificationBadgeInfo>,
    val badgeAppearance: IconBadgeAppearance,
    val iconShape: IconShapeOption,
    val isEmbeddedWidget: Boolean,
    val isTransparentDrawerSurface: Boolean,
    val isSearching: Boolean,
    val showSections: Boolean,
    val sectionHeaderCornerRadius: Dp,
    val widgetHorizScrollBlocker: NestedScrollConnection,
    val draggedAppKey: String?,
    val draggedShortcutId: String?,
    val draggedContactLookupKey: String?,
    val hoverTarget: HoverTarget?,
    val filterMode: DrawerFilterMode,
    val sortMode: DrawerSortMode,
    val onSelectFilterMode: (DrawerFilterMode) -> Unit,
    val onSelectSortMode: (DrawerSortMode) -> Unit,
    val onSelectAzLetter: (String?) -> Unit,
    val onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    val onUnregisterDrawerBounds: (key: String) -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (CachedContact) -> Unit,
    val onMessageContact: (CachedContact) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder) -> Unit,
    val onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    val onClearRecentSearches: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onDragDelta: (Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    val onCancelDrag: () -> Unit
)

@Composable
internal fun AppDrawerGridViewport(
    state: LauncherState,
    chrome: AppDrawerChromeState,
    catalog: AppDrawerCatalogData,
    azData: AppDrawerAzData,
    palette: LauncherPalette,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    gridState: LazyGridState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    drawerCols: Int,
    isEmbeddedWidget: Boolean,
    isBottomSearch: Boolean,
    isTransparentDrawerSurface: Boolean,
    showSections: Boolean,
    filterMode: DrawerFilterMode,
    sortMode: DrawerSortMode,
    showContactsPermissionBanner: Boolean,
    isAnyDragActive: Boolean,
    azRailPosition: DrawerAzRailPosition,
    currentVisibleRailLabelState: State<String?>,
    swipeCloseTracker: DrawerSwipeCloseTracker,
    swipeUpTracker: EmbeddedSwipeUpTracker,
    swipeDownToCloseConnection: NestedScrollConnection,
    widgetHorizScrollBlocker: NestedScrollConnection,
    draggedAppKey: String?,
    draggedShortcutId: String?,
    draggedContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    clearSearchFocus: () -> Unit,
    onSelectFilterMode: (DrawerFilterMode) -> Unit,
    onSelectSortMode: (DrawerSortMode) -> Unit,
    onSelectAzLetter: (String?) -> Unit,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onDialContact: (CachedContact) -> Unit,
    onMessageContact: (CachedContact) -> Unit,
    onLongPressContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    onClearRecentSearches: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    val drawerTilePadding = state.settings.iconTilePaddingDp.dp
    val drawerLabelGap = (drawerTilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
    val drawerHorizontalSpacing = (drawerTilePadding + 4.dp).coerceIn(2.dp, 18.dp)
    val iconShape = state.settings.iconShape
    val scrubState = remember { DrawerAzScrubState() }
    val showAzRail = azData.showAzRail
    val azRailEntries = azData.azRailEntries
    val azFilterResult = azData.azFilterResult

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { scrubState.containerHeightPx = it.height }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showAzRail && azRailPosition == DrawerAzRailPosition.LEFT) {
                DrawerAzFastScrollRail(
                    entries = azRailEntries,
                    visibleRailLabelState = currentVisibleRailLabelState,
                    selectedAzLetter = azFilterResult?.letter,
                    scrubState = scrubState,
                    onScrubChange = { entry, yRatio ->
                        if (isEmbeddedWidget && chrome.isSearchFocused) clearSearchFocus()
                        scrubState.activeLabel = entry.label
                        scrubState.yRatio = yRatio
                        onSelectAzLetter(if (entry.label == "★") null else entry.label)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                    onScrubEnd = { scrubState.activeLabel = null },
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(end = 4.dp, top = 4.dp, bottom = 8.dp)
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val density = LocalDensity.current
                val drawerColWidth = ((maxWidth - drawerHorizontalSpacing * (drawerCols - 1)) / drawerCols)
                    .coerceAtLeast(36.dp)
                val maxSafeDrawerIconSize = (drawerColWidth - (drawerTilePadding * 2)).coerceAtLeast(28.dp)
                val baseDrawerIconSize = if (drawerCols >= 6) 42.dp else if (drawerCols == 5) 48.dp else 54.dp
                val drawerIconSize = (baseDrawerIconSize * (state.settings.iconSizePercent / 100f))
                    .coerceIn(28.dp, minOf(92.dp, maxSafeDrawerIconSize))
                val labelSizeSp = LocalIconLabelSizeSp.current.coerceIn(
                    IconAppearanceConfig.MIN_LABEL_SIZE_SP,
                    IconAppearanceConfig.MAX_LABEL_SIZE_SP
                )
                val showLabelBg = LocalShowIconLabelBackground.current
                val labelHeightDp = with(density) { (labelSizeSp + 3).sp.toDp() } + if (showLabelBg) 4.dp else 2.dp
                val isCompactChipsMode = state.settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS
                val drawerChipColumns = CompactChipConfig.sanitizeColumns(state.settings.drawerCompactChipColumns)
                val chipMetrics = remember(
                    state.settings.compactChipSizePercent,
                    state.settings.compactChipCornerRadiusDp
                ) {
                    CompactChipConfig.metrics(
                        sizePercent = state.settings.compactChipSizePercent,
                        cornerRadiusDp = state.settings.compactChipCornerRadiusDp
                    )
                }
                val sectionHeaderCornerRadius = (
                    state.settings.notificationCornerRadiusDp.coerceIn(
                        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
                    ) * 0.54f
                ).roundToInt().dp
                val chipTextMeasurer = rememberTextMeasurer()
                val chipTextStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = chipMetrics.textSizeSp.sp,
                    lineHeight = (chipMetrics.textSizeSp + 3f).sp
                )
                val notificationBadgesByPackage = LocalNotificationBadgesByPackage.current
                val badgeAppearance = LocalIconBadgeAppearance.current
                val drawerWidthPx = with(density) { maxWidth.toPx() }
                val exactTileHeightDp = if (isCompactChipsMode) {
                    chipMetrics.estimatedHeightDp.dp
                } else {
                    drawerIconSize + drawerLabelGap + labelHeightDp + (drawerTilePadding * 2)
                }
                val baseVerticalSpacing = if (isCompactChipsMode) {
                    chipMetrics.chipSpacingDp.dp
                } else {
                    (drawerTilePadding * 1.5f + 6.dp).coerceIn(4.dp, 26.dp)
                }
                val useWholeRowViewport = !catalog.isSearching && state.settings.drawerScrollMode != DrawerScrollMode.CONTINUOUS
                val gridTopPad = 4.dp
                val gridBottomPad = if (useWholeRowViewport) 4.dp else if (isEmbeddedWidget) 6.dp else if (isBottomSearch) 12.dp else 24.dp
                val availRowsHeightDp = (maxHeight - gridTopPad - gridBottomPad).coerceAtLeast(exactTileHeightDp)
                val rowsPerPage = ((availRowsHeightDp + baseVerticalSpacing) / (exactTileHeightDp + baseVerticalSpacing))
                    .toInt()
                    .coerceAtLeast(1)
                val leftoverHeightDp = (availRowsHeightDp - (exactTileHeightDp * rowsPerPage + baseVerticalSpacing * (rowsPerPage - 1)))
                    .coerceAtLeast(0.dp)
                val effectiveRowSpacing = if (useWholeRowViewport && rowsPerPage > 1) {
                    baseVerticalSpacing + minOf(leftoverHeightDp / (rowsPerPage - 1), 10.dp)
                } else {
                    baseVerticalSpacing
                }
                val exactViewportHeightDp = (
                    gridTopPad + exactTileHeightDp * rowsPerPage + effectiveRowSpacing * (rowsPerPage - 1) + gridBottomPad
                    ).coerceAtMost(maxHeight)
                val exactRowPitchPx = with(density) { (exactTileHeightDp + effectiveRowSpacing).toPx() }

                val renderEnv = DrawerGridRenderEnv(
                    palette = palette,
                    haptic = haptic,
                    keyboardController = keyboardController,
                    scope = scope,
                    gridState = gridState,
                    state = state,
                    appsByKey = appsByKey,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    drawerCols = drawerCols,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = exactTileHeightDp,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    isCompactChipsMode = isCompactChipsMode,
                    drawerChipColumns = drawerChipColumns,
                    chipMetrics = chipMetrics,
                    drawerWidthPx = drawerWidthPx,
                    drawerDensity = density.density,
                    chipTextMeasurer = chipTextMeasurer,
                    chipTextStyle = chipTextStyle,
                    notificationBadgesByPackage = notificationBadgesByPackage,
                    badgeAppearance = badgeAppearance,
                    iconShape = iconShape,
                    isEmbeddedWidget = isEmbeddedWidget,
                    isTransparentDrawerSurface = isTransparentDrawerSurface,
                    isSearching = catalog.isSearching,
                    showSections = showSections,
                    sectionHeaderCornerRadius = sectionHeaderCornerRadius,
                    widgetHorizScrollBlocker = widgetHorizScrollBlocker,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    filterMode = filterMode,
                    sortMode = sortMode,
                    onSelectFilterMode = onSelectFilterMode,
                    onSelectSortMode = onSelectSortMode,
                    onSelectAzLetter = onSelectAzLetter,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = onLaunchApp,
                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                    onLaunchAvailableShortcut = onLaunchAvailableShortcut,
                    onPinAvailableShortcut = onPinAvailableShortcut,
                    onOpenContact = onOpenContact,
                    onDialContact = onDialContact,
                    onMessageContact = onMessageContact,
                    onLongPressContact = onLongPressContact,
                    onFolderClick = onFolderClick,
                    onLongPressRecentSearchItem = onLongPressRecentSearchItem,
                    onClearRecentSearches = onClearRecentSearches,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )

                val drawerFlingBehavior = rememberDrawerGridFlingBehavior(
                    gridState = gridState,
                    scrollMode = state.settings.drawerScrollMode,
                    exactRowPitchPx = exactRowPitchPx,
                    rowsPerPage = rowsPerPage
                )

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(drawerCols),
                    flingBehavior = drawerFlingBehavior,
                    modifier = (
                        if (useWholeRowViewport) {
                            Modifier
                                .fillMaxWidth()
                                .height(exactViewportHeightDp)
                                .clipToBounds()
                        } else {
                            Modifier.fillMaxSize()
                        }
                        )
                        .pointerInput(gridState, swipeCloseTracker, swipeUpTracker) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                swipeCloseTracker.onTouchDown(
                                    isRestingAtTop = gridState.firstVisibleItemIndex == 0 &&
                                        gridState.firstVisibleItemScrollOffset == 0 &&
                                        !gridState.isScrollInProgress
                                )
                                swipeUpTracker.onTouchDown(
                                    isRestingAtBottom = !gridState.canScrollForward &&
                                        !gridState.isScrollInProgress
                                )
                            }
                        }
                        .nestedScroll(swipeDownToCloseConnection),
                    contentPadding = PaddingValues(top = gridTopPad, bottom = gridBottomPad),
                    verticalArrangement = Arrangement.spacedBy(effectiveRowSpacing),
                    horizontalArrangement = Arrangement.spacedBy(drawerHorizontalSpacing)
                ) {
                    when {
                        filterMode == DrawerFilterMode.HIDDEN -> {
                            drawerHiddenItemsSection(renderEnv, catalog)
                        }
                        filterMode == DrawerFilterMode.FOLDERS -> {
                            drawerFilteredFoldersSection(renderEnv, catalog)
                        }
                        filterMode == DrawerFilterMode.ADDED -> {
                            drawerFilteredAddedSection(renderEnv, catalog)
                        }
                        azFilterResult != null -> {
                            drawerAzFilterSection(renderEnv, azFilterResult)
                        }
                        !catalog.isSearching && sortMode != DrawerSortMode.SMART -> {
                            drawerSortedFlatSection(renderEnv, catalog)
                        }
                        else -> {
                            azData.activeOrderedSections.forEachIndexed { sectionIndex, section ->
                                val hasNextSection = sectionIndex < azData.activeOrderedSections.lastIndex
                                when (section) {
                                    DrawerSectionOption.PINNED -> drawerPinnedSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.FOLDERS -> drawerFoldersSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.NOTIFICATIONS -> drawerNotificationsSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.MOST_USED -> drawerMostUsedSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.RECENT_SEARCHES -> drawerRecentSearchesSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.OTHER_APPS -> drawerOtherAppsSection(renderEnv, catalog, hasNextSection)
                                }
                            }
                            drawerSearchExtraSections(renderEnv, catalog, showContactsPermissionBanner)
                        }
                    }
                }
                }
            }

            if (showAzRail && azRailPosition == DrawerAzRailPosition.RIGHT) {
                DrawerAzFastScrollRail(
                    entries = azRailEntries,
                    visibleRailLabelState = currentVisibleRailLabelState,
                    selectedAzLetter = azFilterResult?.letter,
                    scrubState = scrubState,
                    onScrubChange = { entry, yRatio ->
                        if (isEmbeddedWidget && chrome.isSearchFocused) clearSearchFocus()
                        scrubState.activeLabel = entry.label
                        scrubState.yRatio = yRatio
                        onSelectAzLetter(if (entry.label == "★") null else entry.label)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                    onScrubEnd = { scrubState.activeLabel = null },
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                )
            }
        }

        if (showAzRail) {
            DrawerAzScrubBubble(
                scrubState = scrubState,
                isLeftRail = azRailPosition == DrawerAzRailPosition.LEFT,
                modifier = Modifier.align(
                    if (azRailPosition == DrawerAzRailPosition.LEFT) Alignment.TopStart else Alignment.TopEnd
                )
            )
        }

        val scrollTopPosition = state.settings.drawerScrollTopPosition
        if (!isAnyDragActive && scrollTopPosition != DrawerScrollTopPosition.OFF) {
            val scrollTopAlign = when (scrollTopPosition) {
                DrawerScrollTopPosition.LEFT -> Alignment.BottomStart
                DrawerScrollTopPosition.CENTER -> Alignment.BottomCenter
                DrawerScrollTopPosition.RIGHT -> Alignment.BottomEnd
                DrawerScrollTopPosition.OFF -> Alignment.BottomEnd
            }
            val leftClearance = if (
                scrollTopPosition == DrawerScrollTopPosition.LEFT &&
                showAzRail &&
                azRailPosition == DrawerAzRailPosition.LEFT
            ) 28.dp else 8.dp
            val rightClearance = if (
                scrollTopPosition == DrawerScrollTopPosition.RIGHT &&
                showAzRail &&
                azRailPosition == DrawerAzRailPosition.RIGHT
            ) 28.dp else 8.dp
            DrawerScrollToTopButton(
                gridState = gridState,
                compact = isEmbeddedWidget,
                onClick = {
                    scope.launch { gridState.fastScrollToTop(drawerCols) }
                },
                modifier = Modifier
                    .align(scrollTopAlign)
                    .padding(
                        start = if (scrollTopPosition == DrawerScrollTopPosition.LEFT) leftClearance else 0.dp,
                        end = if (scrollTopPosition == DrawerScrollTopPosition.RIGHT) rightClearance else 0.dp,
                        bottom = 8.dp
                    )
            )
        }
    }
}

private fun LazyGridScope.drawerHiddenItemsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val filteredHiddenFolders = catalog.filteredHiddenFolders
    val filteredHiddenTiles = catalog.filteredHiddenTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "hidden_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val countShown = filteredHiddenFolders.size + filteredHiddenTiles.size
                    Text(
                        text = "Hidden items ($countShown)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show normal",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable(onClick = { onSelectFilterMode(DrawerFilterMode.ALL) })
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (filteredHiddenFolders.isEmpty() && filteredHiddenTiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "hidden_empty_state", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching hidden items" else "No hidden items",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Long-press any app, folder, shortcut, or contact in App Drawer to hide it",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else {
            if (isCompactChipsMode) {
                if (filteredHiddenFolders.isNotEmpty()) {
                    drawerFolderChipRows(
                        env = env,
                        folders = filteredHiddenFolders,
                        rowKeyPrefix = "hidden_folder_chip_row",
                        boundsPrefix = "hidden_folder:"
                    )
                }
                if (filteredHiddenTiles.isNotEmpty()) {
                    drawerUnifiedChipRows(
                        env = env,
                        tiles = filteredHiddenTiles,
                        rowKeyPrefix = "hidden_tile_chip_row"
                    )
                }
            } else {
            if (filteredHiddenFolders.isNotEmpty()) {
                items(
                    items = filteredHiddenFolders,
                    key = { "hidden_folder_${it.id}" },
                    contentType = { "folder" }
                ) { folder ->
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerFolder(folder.id),
                        isBeingDragged = false,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "hidden_folder:${folder.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("hidden_folder:${folder.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("hidden_folder:${folder.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onFolderClick(folder)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folder.id),
                            size = drawerIconSize,
                            iconShape = iconShape,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }

            items(
                items = filteredHiddenTiles,
                key = { "hidden_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }
    }
}

private fun LazyGridScope.drawerFilteredFoldersSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val folders = catalog.filteredAllFolders
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "folders_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All Folders (${folders.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable { onSelectFilterMode(DrawerFilterMode.ALL) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (folders.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "folders_filter_empty", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching folders" else "No folders created yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Create folders from the 3-dot menu or drag one app onto another",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else if (isCompactChipsMode) {
            drawerFolderChipRows(
                env = env,
                folders = folders,
                rowKeyPrefix = "filter_folder_chip_row",
                boundsPrefix = "folder:"
            )
        } else {
            items(
                items = folders,
                key = { "filter_folder_${it.id}" },
                contentType = { "folder" }
            ) { folder ->
                DraggableDrawerTile(
                    payload = DragPayload.DrawerFolder(folder.id),
                    isBeingDragged = false,
                    isMergeHighlighted = hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id,
                    tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                    boundsKey = "folder:${folder.id}",
                    onBoundsChanged = { rect ->
                        onRegisterDrawerBounds("folder:${folder.id}", rect)
                    },
                    onDisposeBounds = {
                        onUnregisterDrawerBounds("folder:${folder.id}")
                    },
                    onClick = {
                        keyboardController?.hide()
                        onFolderClick(folder)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                ) {
                    FolderPreviewIcon(
                        folder = folder,
                        appsByKey = appsByKey,
                        isLinked = state.isFolderLinked(folder.id),
                        size = drawerIconSize,
                        iconShape = iconShape,
                        pinnedShortcuts = state.pinnedShortcuts,
                        shortcutIcons = shortcutIcons,
                        cachedContacts = state.cachedContacts,
                        cachedContactPhotos = cachedContactPhotos,
                        showNotificationBadge = true
                    )
                    Spacer(modifier = Modifier.height(drawerLabelGap))
                    GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                }
            }
        }
    }
}

private fun LazyGridScope.drawerFilteredAddedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val tiles = catalog.filteredAddedTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "added_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Added Shortcuts & Contacts (${tiles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.dialogSurface)
                        .clickable { onSelectFilterMode(DrawerFilterMode.ALL) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (tiles.isEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "added_filter_empty", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = null,
                        tint = palette.textHint,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isSearching) "No matching added items" else "No shortcuts or contacts added",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add shortcuts or contacts from the 3-dot menu to see them here",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        } else if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = tiles,
                rowKeyPrefix = "added_chip_row"
            )
        } else {
            items(
                items = tiles,
                key = { "added_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
        }
    }
}

private fun LazyGridScope.drawerSortedFlatSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData
) {
    val tiles = catalog.sortedFlatTiles
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "sort_mode_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sort),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "Sorted by: ${sortMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Smart",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer)
                        .clickable { onSelectSortMode(DrawerSortMode.SMART) }
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = tiles,
                rowKeyPrefix = "sorted_chip_row"
            )
        } else {
        items(
            items = tiles,
            key = { "sorted_${it.stableKey}" },
            contentType = { drawerUnifiedContentType(it) }
        ) { tile ->
            DrawerUnifiedTileCell(
                tile = tile,
                onWallpaper = isTransparentDrawerSurface,
                appIconByPackage = appIconByPackage,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                draggedAppKey = draggedAppKey,
                draggedShortcutId = draggedShortcutId,
                draggedContactLookupKey = draggedContactLookupKey,
                hoverTarget = hoverTarget,
                drawerIconSize = drawerIconSize,
                drawerTileHeight = drawerTileHeight,
                drawerTilePadding = drawerTilePadding,
                drawerLabelGap = drawerLabelGap,
                iconShape = iconShape,
                onRegisterDrawerBounds = onRegisterDrawerBounds,
                onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                onLaunchApp = { app ->
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    keyboardController?.hide()
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    keyboardController?.hide()
                    onOpenContact(contact)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }
        }
    }
}

private fun LazyGridScope.drawerAzFilterSection(
    env: DrawerGridRenderEnv,
    azFilterResult: AzLetterFilterResult
) {
    with(env) {
        item(span = { GridItemSpan(drawerCols) }, key = "az_filter_banner", contentType = "az_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = azFilterResult.letter,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val summaryParts = buildList {
                        if (azFilterResult.startsWith.isNotEmpty()) {
                            add("${azFilterResult.startsWith.size} starting")
                        }
                        if (azFilterResult.contains.isNotEmpty()) {
                            add("${azFilterResult.contains.size} containing")
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" • ").ifEmpty { "No matches" },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.pillBackground)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                        .clickable {
                            onSelectAzLetter(null)
                            scope.launch { gridState.scrollToItem(0) }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (azFilterResult.startsWith.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_starts", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Starts with ${azFilterResult.letter}",
                    titleColor = palette.primary
                )
            }

            if (isCompactChipsMode) {
                drawerUnifiedChipRows(
                    env = env,
                    tiles = azFilterResult.startsWith,
                    rowKeyPrefix = "az_starts_chip_row"
                )
            } else {
            items(
                items = azFilterResult.startsWith,
                key = { "az_starts_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }

        if (azFilterResult.startsWith.isNotEmpty() && azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_divider", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        if (azFilterResult.contains.isNotEmpty()) {
            item(span = { GridItemSpan(drawerCols) }, key = "az_header_contains", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Contains ${azFilterResult.letter}",
                    titleColor = palette.textSecondary
                )
            }

            if (isCompactChipsMode) {
                drawerUnifiedChipRows(
                    env = env,
                    tiles = azFilterResult.contains,
                    rowKeyPrefix = "az_contains_chip_row"
                )
            } else {
            items(
                items = azFilterResult.contains,
                key = { "az_contains_${it.stableKey}" },
                contentType = { drawerUnifiedContentType(it) }
            ) { tile ->
                DrawerUnifiedTileCell(
                    tile = tile,
                    onWallpaper = isTransparentDrawerSurface,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    draggedAppKey = draggedAppKey,
                    draggedShortcutId = draggedShortcutId,
                    draggedContactLookupKey = draggedContactLookupKey,
                    hoverTarget = hoverTarget,
                    drawerIconSize = drawerIconSize,
                    drawerTileHeight = drawerTileHeight,
                    drawerTilePadding = drawerTilePadding,
                    drawerLabelGap = drawerLabelGap,
                    iconShape = iconShape,
                    onRegisterDrawerBounds = onRegisterDrawerBounds,
                    onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                    onLaunchApp = { app ->
                        keyboardController?.hide()
                        onLaunchApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        keyboardController?.hide()
                        onLaunchPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        keyboardController?.hide()
                        onOpenContact(contact)
                    },
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )
            }
            }
        }
    }
}

private fun LazyGridScope.drawerPinnedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_pinned_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Pinned",
                    titleColor = palette.primary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerPinnedChipRows(
                env = env,
                tiles = pinnedDrawerTiles,
                rowKeyPrefix = "pinned_chip_row"
            )
        } else {
        items(
            items = pinnedDrawerTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedPinnedDrawerTile.AppTile -> "app"
                    is ResolvedPinnedDrawerTile.ShortcutTile -> "shortcut"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "pinned_app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(
                            app = app,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            showNotificationBadge = true,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedPinnedDrawerTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "pinned_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("pinned_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("pinned_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape,
                            isPinnedBadge = true
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_pinned_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerFoldersSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_folders", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Folders",
                    titleColor = palette.primary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerFolderChipRows(
                env = env,
                folders = drawerFolders,
                rowKeyPrefix = "drawer_folder_chip_row",
                boundsPrefix = "folder:"
            )
        } else {
        items(
            items = drawerFolders,
            key = { "folder_${it.id}" },
            contentType = { "folder" }
        ) { folder ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
            DraggableDrawerTile(
                payload = DragPayload.DrawerFolder(folder.id),
                isBeingDragged = false,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "folder:${folder.id}",
                onBoundsChanged = { rect ->
                    onRegisterDrawerBounds("folder:${folder.id}", rect)
                },
                onDisposeBounds = {
                    onUnregisterDrawerBounds("folder:${folder.id}")
                },
                onClick = {
                    keyboardController?.hide()
                    onFolderClick(folder)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                FolderPreviewIcon(
                    folder = folder,
                    appsByKey = appsByKey,
                    isLinked = state.isFolderLinked(folder.id),
                    size = drawerIconSize,
                    iconShape = iconShape,
                    pinnedShortcuts = state.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = state.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
                    showNotificationBadge = true
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_folders", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerNotificationsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_notified_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Notifications",
                    titleColor = palette.danger
                )
            }
        }

        if (isCompactChipsMode) {
            drawerNotifiedAppChipRows(
                env = env,
                apps = notifiedDrawerApps,
                rowKeyPrefix = "notified_chip_row"
            )
        } else {
        items(
            items = notifiedDrawerApps,
            key = { "notified_app_${it.key}" },
            contentType = { "app" }
        ) { app ->
            val isHighlighted =
                hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
            DraggableDrawerTile(
                payload = DragPayload.DrawerApp(app.key),
                isBeingDragged = draggedAppKey == app.key,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "notified_app:${app.key}",
                onBoundsChanged = { rect ->
                    onRegisterDrawerBounds("notified_app:${app.key}", rect)
                },
                onDisposeBounds = {
                    onUnregisterDrawerBounds("notified_app:${app.key}")
                },
                onClick = {
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                AppIconImage(
                    app = app,
                    size = drawerIconSize,
                    iconShape = iconShape,
                    showNotificationBadge = true
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_notified_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerMostUsedSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val mostUsedTiles = catalog.mostUsedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_most_used", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Most Used",
                    titleColor = palette.tertiary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerMostUsedChipRows(
                env = env,
                tiles = mostUsedTiles,
                rowKeyPrefix = "most_used_chip_row"
            )
        } else {
        items(
            items = mostUsedTiles,
            key = { it.stableKey },
            contentType = { tile ->
                when (tile) {
                    is ResolvedMostUsedTile.AppTile -> "app"
                    is ResolvedMostUsedTile.ShortcutTile -> "shortcut"
                    is ResolvedMostUsedTile.ContactTile -> "contact"
                }
            }
        ) { tile ->
            when (tile) {
                is ResolvedMostUsedTile.AppTile -> {
                    val app = tile.app
                    val isHighlighted =
                        hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerApp(app.key),
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = isHighlighted,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "app:${app.key}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("app:${app.key}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("app:${app.key}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ShortcutTile -> {
                    val sc = tile.shortcut
                    val parentIcon = appIconByPackage[sc.packageName]
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerShortcut(sc.id),
                        isBeingDragged = draggedShortcutId == sc.id,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "most_used_sc:${sc.id}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_sc:${sc.id}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_sc:${sc.id}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchPinnedShortcut(sc)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = drawerIconSize,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                    }
                }

                is ResolvedMostUsedTile.ContactTile -> {
                    val contact = tile.contact
                    DraggableDrawerTile(
                        payload = DragPayload.DrawerContact(contact.lookupKey),
                        isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                        isMergeHighlighted = false,
                        tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                        boundsKey = "most_used_contact:${contact.lookupKey}",
                        onBoundsChanged = { rect ->
                            onRegisterDrawerBounds("most_used_contact:${contact.lookupKey}", rect)
                        },
                        onDisposeBounds = {
                            onUnregisterDrawerBounds("most_used_contact:${contact.lookupKey}")
                        },
                        onClick = {
                            keyboardController?.hide()
                            onOpenContact(contact)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = drawerIconSize,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.height(drawerLabelGap))
                        GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                    }
                }
            }
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_most_used", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.drawerRecentSearchesSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    with(env) {
        val recentChipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)

        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_recent_searches", contentType = "recent_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Recently Used",
                    titleColor = palette.primary,
                    trailing = {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier
                                .clip(recentChipShape)
                                .clickable(onClick = onClearRecentSearches)
                                .padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                )
            }
        }

        if (isCompactChipsMode && state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
            drawerRecentSearchChipRows(
                env = env,
                items = resolvedRecentSearches,
                chipShape = recentChipShape,
                rowKeyPrefix = "recent_wrap_chip_row"
            )
        } else if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
            items(
                items = resolvedRecentSearches,
                key = { "recent_grid_${it.itemId}" },
                contentType = { recent ->
                    when (recent) {
                        is ResolvedRecentSearch.AppItem -> "app"
                        is ResolvedRecentSearch.ShortcutItem -> "shortcut"
                        is ResolvedRecentSearch.FolderItem -> "folder"
                        is ResolvedRecentSearch.ContactItem -> "contact"
                    }
                }
            ) { recent ->
                when (recent) {
                    is ResolvedRecentSearch.AppItem -> {
                        val app = recent.app
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerApp(app.key),
                            isBeingDragged = draggedAppKey == app.key,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_app:${app.key}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_app:${app.key}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_app:${app.key}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchApp(app)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(app.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.ShortcutItem -> {
                        val sc = recent.shortcut
                        val parentIcon = appIconByPackage[sc.packageName]
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerShortcut(sc.id),
                            isBeingDragged = draggedShortcutId == sc.id,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_sc:${sc.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_sc:${sc.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_sc:${sc.id}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onLaunchPinnedShortcut(sc)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = drawerIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(sc.label, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.FolderItem -> {
                        val folder = recent.folder
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerFolder(folder.id),
                            isBeingDragged = false,
                            isMergeHighlighted = isHighlighted,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_folder:${folder.id}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_folder:${folder.id}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_folder:${folder.id}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onFolderClick(folder)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            FolderPreviewIcon(
                                folder = folder,
                                appsByKey = appsByKey,
                                isLinked = state.isFolderLinked(folder.id),
                                size = drawerIconSize,
                                iconShape = iconShape,
                                pinnedShortcuts = state.pinnedShortcuts,
                                shortcutIcons = shortcutIcons,
                                cachedContacts = state.cachedContacts,
                                cachedContactPhotos = cachedContactPhotos,
                                showNotificationBadge = true
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(folder.name, onWallpaper = isTransparentDrawerSurface)
                        }
                    }

                    is ResolvedRecentSearch.ContactItem -> {
                        val contact = recent.contact
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerContact(contact.lookupKey),
                            isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                            isMergeHighlighted = false,
                            tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                            boundsKey = "recent_contact:${contact.lookupKey}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("recent_contact:${contact.lookupKey}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("recent_contact:${contact.lookupKey}")
                            },
                            onClick = {
                                keyboardController?.hide()
                                onOpenContact(contact)
                            },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = drawerIconSize,
                                iconShape = iconShape
                            )
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(contact.displayName, onWallpaper = isTransparentDrawerSurface)
                        }
                    }
                }
            }
        } else {
            item(span = { GridItemSpan(drawerCols) }, key = "recent_searches_chips", contentType = "recent_chips") {
                LazyRow(
                    modifier = if (isEmbeddedWidget) Modifier.nestedScroll(widgetHorizScrollBlocker) else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    lazyRowItems(
                        items = resolvedRecentSearches,
                        key = { "recent_${it.itemId}" }
                    ) { recent ->
                        val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                        val recentBadge = drawerRecentSearchBadgeInfo(recent, state, appsByKey, notificationBadgesByPackage)
                        val recentLinked = (recent as? ResolvedRecentSearch.FolderItem)?.let { state.isFolderLinked(it.folder.id) } == true
                        val recentSc = (recent as? ResolvedRecentSearch.ShortcutItem)?.shortcut
                        val recentHasOwner = recentSc != null && !LauncherBuiltinShortcuts.isBuiltin(recentSc)
                        val recentOwnerIcon = if (recentHasOwner) appIconByPackage[recentSc!!.packageName] else null
                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                                .clip(recentChipShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, recentChipShape)
                                .combinedClickable(
                                    onClick = {
                                        keyboardController?.hide()
                                        when (recent) {
                                            is ResolvedRecentSearch.AppItem -> onLaunchApp(recent.app)
                                            is ResolvedRecentSearch.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                            is ResolvedRecentSearch.FolderItem -> onFolderClick(recent.folder)
                                            is ResolvedRecentSearch.ContactItem -> onOpenContact(recent.contact)
                                        }
                                    },
                                    onLongClick = {
                                        keyboardController?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressRecentSearchItem(recent.rawItem, rectHolder.rect)
                                    }
                                )
                                .padding(
                                    start = chipMetrics.hPadStartDp.dp,
                                    end = chipMetrics.hPadEndDp.dp,
                                    top = chipMetrics.vPadDp.dp,
                                    bottom = chipMetrics.vPadDp.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(
                                LocalNotificationBadgesByPackage provides emptyMap(),
                                LocalIconBadgeAppearance provides badgeAppearance.copy(suppressIconOverlayBadges = true)
                            ) {
                                when (recent) {
                                    is ResolvedRecentSearch.AppItem -> {
                                        AppIconImage(
                                            app = recent.app,
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            showNotificationBadge = false
                                        )
                                    }
                                    is ResolvedRecentSearch.ShortcutItem -> {
                                        val parentIcon = appIconByPackage[recent.shortcut.packageName]
                                        PinnedShortcutIcon(
                                            shortcut = recent.shortcut,
                                            icon = shortcutIcons[recent.shortcut.id],
                                            parentAppIcon = parentIcon,
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape
                                        )
                                    }
                                    is ResolvedRecentSearch.FolderItem -> {
                                        FolderPreviewIcon(
                                            folder = recent.folder,
                                            appsByKey = appsByKey,
                                            isLinked = state.isFolderLinked(recent.folder.id),
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            pinnedShortcuts = state.pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContacts = state.cachedContacts,
                                            cachedContactPhotos = cachedContactPhotos,
                                            showNotificationBadge = false
                                        )
                                    }
                                    is ResolvedRecentSearch.ContactItem -> {
                                        ContactAvatarIcon(
                                            displayName = recent.contact.displayName,
                                            photo = cachedContactPhotos[recent.contact.lookupKey],
                                            size = chipMetrics.iconSizeDp.dp,
                                            iconShape = iconShape,
                                            showBadge = false
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
                            Text(
                                text = recent.label,
                                style = chipTextStyle,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CompactChipTrailingBadges(
                                chipScale = chipMetrics.sizePercent / 100f,
                                notificationBadge = recentBadge,
                                isLinked = recentLinked,
                                showShortcutOwner = recentHasOwner,
                                shortcutOwnerIcon = recentOwnerIcon
                            )
                        }
                    }
                }
            }
        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_recent_searches", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerOtherAppsSection(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    hasNextSection: Boolean
) {
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    val restUnifiedTiles = catalog.restUnifiedTiles
    with(env) {
        if (showSections) {
            item(span = { GridItemSpan(drawerCols) }, key = "header_all_apps", contentType = "section_header") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = if (pinnedDrawerTiles.isNotEmpty() || notifiedDrawerApps.isNotEmpty() || mostUsedTiles.isNotEmpty() || resolvedRecentSearches.isNotEmpty()) "Other Apps" else "All Apps",
                    titleColor = palette.textSecondary
                )
            }
        }

        if (isCompactChipsMode) {
            drawerUnifiedChipRows(
                env = env,
                tiles = restUnifiedTiles,
                rowKeyPrefix = "other_apps_chip_row"
            )
        } else {
        items(
            items = restUnifiedTiles,
            key = { it.stableKey },
            contentType = { drawerUnifiedContentType(it) }
        ) { tile ->
            DrawerUnifiedTileCell(
                tile = tile,
                onWallpaper = isTransparentDrawerSurface,
                appIconByPackage = appIconByPackage,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                draggedAppKey = draggedAppKey,
                draggedShortcutId = draggedShortcutId,
                draggedContactLookupKey = draggedContactLookupKey,
                hoverTarget = hoverTarget,
                drawerIconSize = drawerIconSize,
                drawerTileHeight = drawerTileHeight,
                drawerTilePadding = drawerTilePadding,
                drawerLabelGap = drawerLabelGap,
                iconShape = iconShape,
                onRegisterDrawerBounds = onRegisterDrawerBounds,
                onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                onLaunchApp = { app ->
                    keyboardController?.hide()
                    onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    keyboardController?.hide()
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    keyboardController?.hide()
                    onOpenContact(contact)
                },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            )
        }

        }

        if (showSections && hasNextSection) {
            item(span = { GridItemSpan(drawerCols) }, key = "divider_all_apps", contentType = "divider") {
                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

private fun LazyGridScope.drawerSearchExtraSections(
    env: DrawerGridRenderEnv,
    catalog: AppDrawerCatalogData,
    showContactsPermissionBanner: Boolean
) {
    val drawerFolders = catalog.drawerFolders
    val unifiedTiles = catalog.unifiedTiles
    val visibleAppShortcuts = catalog.visibleAppShortcuts
    val visibleContacts = catalog.visibleContacts
    with(env) {
        // 3. Matching App Shortcuts when searching
        if (visibleAppShortcuts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_shortcuts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_shortcuts_search") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Shortcuts",
                    titleColor = palette.primary
                )
            }

            items(
                items = visibleAppShortcuts,
                key = { "app_shortcut_result_${it.packageName}_${it.shortcutInfo.id}" },
                span = { GridItemSpan(drawerCols) }
            ) { shortcutItem ->
                val parentAppIcon = appIconByPackage[shortcutItem.packageName]
                AppShortcutSearchResultRow(
                    shortcut = shortcutItem,
                    parentAppIcon = parentAppIcon,
                    iconShape = iconShape,
                    onLaunch = {
                        keyboardController?.hide()
                        onLaunchAvailableShortcut(shortcutItem)
                    },
                    onPin = {
                        keyboardController?.hide()
                        onPinAvailableShortcut(shortcutItem)
                    }
                )
            }
        }

        // 4. Matching Contacts when searching
        if (visibleContacts.isNotEmpty()) {
            if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) {
                item(span = { GridItemSpan(drawerCols) }, key = "divider_contacts_search") {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            item(span = { GridItemSpan(drawerCols) }, key = "header_contacts_search") {
                DrawerSectionHeader(
                    cornerRadius = sectionHeaderCornerRadius,
                    title = "Contacts",
                    titleColor = palette.secondary
                )
            }

            items(
                items = visibleContacts,
                key = { "contact_result_${it.lookupKey}" },
                span = { GridItemSpan(drawerCols) }
            ) { contact ->
                ContactSearchResultRow(
                    contact = contact,
                    iconShape = iconShape,
                    onOpen = {
                        keyboardController?.hide()
                        onOpenContact(contact.toCachedContact())
                    },
                    onDial = {
                        keyboardController?.hide()
                        onDialContact(contact.toCachedContact())
                    },
                    onMessage = {
                        keyboardController?.hide()
                        onMessageContact(contact.toCachedContact())
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressContact(contact.toCachedContact())
                    }
                )
            }
        } else if (showContactsPermissionBanner) {
            item(span = { GridItemSpan(drawerCols) }, key = "contacts_permission_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (drawerFolders.isNotEmpty() || unifiedTiles.isNotEmpty() || visibleAppShortcuts.isNotEmpty()) 8.dp else 0.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestContactsPermission)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Allow Contacts access to search people",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onRequestContactsPermission,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerUnifiedTileCell(
    tile: DrawerUnifiedTile,
    onWallpaper: Boolean = false,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    draggedAppKey: String?,
    draggedShortcutId: String?,
    draggedContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    drawerIconSize: Dp,
    drawerTileHeight: Dp,
    drawerTilePadding: Dp,
    drawerLabelGap: Dp,
    iconShape: IconShapeOption,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    when (tile) {
        is DrawerUnifiedTile.ShortcutTile -> {
            val sc = tile.shortcut
            val parentIcon = appIconByPackage[sc.packageName]
            DraggableDrawerTile(
                payload = DragPayload.DrawerShortcut(sc.id),
                isBeingDragged = draggedShortcutId == sc.id,
                isMergeHighlighted = false,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "shortcut:${sc.id}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("shortcut:${sc.id}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("shortcut:${sc.id}") },
                onClick = { onLaunchPinnedShortcut(sc) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                PinnedShortcutIcon(
                    shortcut = sc,
                    icon = shortcutIcons[sc.id],
                    parentAppIcon = parentIcon,
                    size = drawerIconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(sc.label, onWallpaper = onWallpaper)
            }
        }

        is DrawerUnifiedTile.ContactTile -> {
            val contact = tile.contact
            DraggableDrawerTile(
                payload = DragPayload.DrawerContact(contact.lookupKey),
                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                isMergeHighlighted = false,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "contact:${contact.lookupKey}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("contact:${contact.lookupKey}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("contact:${contact.lookupKey}") },
                onClick = { onOpenContact(contact) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                ContactAvatarIcon(
                    displayName = contact.displayName,
                    photo = cachedContactPhotos[contact.lookupKey],
                    size = drawerIconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(contact.displayName, onWallpaper = onWallpaper)
            }
        }

        is DrawerUnifiedTile.AppTile -> {
            val app = tile.app
            val isHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
            DraggableDrawerTile(
                payload = DragPayload.DrawerApp(app.key),
                isBeingDragged = draggedAppKey == app.key,
                isMergeHighlighted = isHighlighted,
                tilePadding = drawerTilePadding,
                tileHeight = drawerTileHeight,
                boundsKey = "app:${app.key}",
                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                onClick = { onLaunchApp(app) },
                onStartDrag = onStartDrag,
                onDragDelta = onDragDelta,
                onEndDrag = onEndDrag,
                onCancelDrag = onCancelDrag
            ) {
                AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape, showNotificationBadge = true)
                Spacer(modifier = Modifier.height(drawerLabelGap))
                GridTileLabel(app.label, onWallpaper = onWallpaper)
            }
        }
    }
}

@Composable
private fun rememberDrawerGridFlingBehavior(
    gridState: LazyGridState,
    scrollMode: DrawerScrollMode,
    exactRowPitchPx: Float,
    rowsPerPage: Int
): FlingBehavior {
    val defaultFling = ScrollableDefaults.flingBehavior()
    if (scrollMode == DrawerScrollMode.CONTINUOUS) {
        return defaultFling
    }
    val decaySpec = rememberSplineBasedDecay<Float>()
    return remember(gridState, scrollMode, decaySpec, exactRowPitchPx, rowsPerPage) {
        object : FlingBehavior {
            private suspend fun ScrollScope.animateScrollDelta(
                deltaPx: Float,
                initialVelocity: Float
            ): Float {
                if (abs(deltaPx) < 0.5f) return 0f
                var prev = 0f
                var lastVelocity = initialVelocity
                AnimationState(
                    initialValue = 0f,
                    initialVelocity = initialVelocity
                ).animateTo(
                    targetValue = deltaPx,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) {
                    val step = value - prev
                    prev = value
                    lastVelocity = velocity
                    val consumed = scrollBy(step)
                    if (abs(step) > 0.5f && abs(consumed) < 0.05f) {
                        cancelAnimation()
                    }
                }
                return lastVelocity
            }

            private fun distinctRowTops(): List<Pair<Int, Int>> {
                val visible = gridState.layoutInfo.visibleItemsInfo
                if (visible.isEmpty()) return emptyList()
                // Map each distinct row Y-offset to max item height in that row
                val byTop = LinkedHashMap<Int, Int>()
                visible.forEach { item ->
                    val y = item.offset.y
                    val prevH = byTop[y] ?: 0
                    if (item.size.height > prevH) {
                        byTop[y] = item.size.height
                    }
                }
                return byTop.entries
                    .sortedBy { it.key }
                    .map { it.key to it.value }
            }

            private fun nearestRowSnapDelta(directionHint: Float): Float {
                val rows = distinctRowTops()
                if (rows.isEmpty()) return 0f

                // In LazyGridLayoutInfo, item.offset.y == 0 aligns the row cleanly with beforeContentPadding
                val candidates = rows.map { (top, _) -> top.toFloat() }
                if (directionHint > 120f) {
                    val forward = candidates.firstOrNull { it > 2f }
                    if (forward != null) return forward
                } else if (directionHint < -120f) {
                    val backward = candidates.lastOrNull { it < -2f }
                    if (backward != null) return backward
                }
                return candidates.minByOrNull { abs(it) } ?: 0f
            }

            private fun estimateRowPitch(rows: List<Pair<Int, Int>>): Float {
                if (rows.size >= 2) {
                    val diffs = (1 until rows.size)
                        .map { (rows[it].first - rows[it - 1].first).toFloat() }
                        .filter { it > 16f }
                    if (diffs.isNotEmpty()) {
                        diffs.sorted().let { sorted ->
                            return sorted[sorted.size / 2]
                        }
                    }
                }
                return rows.firstOrNull()?.second?.toFloat()?.coerceAtLeast(48f) ?: 120f
            }

            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                if (atTop && initialVelocity <= 0f) return 0f
                if (!gridState.canScrollForward && initialVelocity >= 0f) return 0f

                return when (scrollMode) {
                    DrawerScrollMode.CONTINUOUS -> 0f

                    DrawerScrollMode.SNAP_ROW -> {
                        var handoffVelocity = initialVelocity
                        if (abs(initialVelocity) > 700f) {
                            var lastValue = 0f
                            var velocityAfterDecay = initialVelocity
                            AnimationState(
                                initialValue = 0f,
                                initialVelocity = initialVelocity
                            ).animateDecay(decaySpec) {
                                val delta = value - lastValue
                                lastValue = value
                                velocityAfterDecay = velocity
                                val consumed = scrollBy(delta)
                                if (abs(delta - consumed) > 1f || abs(velocity) <= 650f) {
                                    // Stop decay once slowed down or boundary hit, then snap cleanly to a row
                                    cancelAnimation()
                                }
                            }
                            handoffVelocity = velocityAfterDecay
                        }
                        if (
                            (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0 && handoffVelocity <= 0f) ||
                            (!gridState.canScrollForward && handoffVelocity >= 0f)
                        ) {
                            0f
                        } else {
                            val snapDelta = nearestRowSnapDelta(handoffVelocity)
                            animateScrollDelta(snapDelta, handoffVelocity.coerceIn(-1800f, 1800f))
                            0f
                        }
                    }

                    DrawerScrollMode.PAGED -> {
                        val rows = distinctRowTops()
                        if (rows.isEmpty()) return 0f

                        val rowPitch = if (exactRowPitchPx > 16f) exactRowPitchPx else estimateRowPitch(rows)
                        val strideRows = rowsPerPage.coerceAtLeast(1)
                        val pageStridePx = strideRows * rowPitch

                        val targetDelta = when {
                            initialVelocity > 150f -> {
                                val nextPageTop = rows.getOrNull(strideRows)?.first
                                if (nextPageTop != null && nextPageTop > 2) {
                                    nextPageTop.toFloat()
                                } else {
                                    val baseAlign = nearestRowSnapDelta(0f)
                                    baseAlign + pageStridePx
                                }
                            }
                            initialVelocity < -150f -> {
                                val baseAlign = nearestRowSnapDelta(0f)
                                baseAlign - pageStridePx
                            }
                            else -> {
                                // Gentle drag release: snap cleanly to the nearest whole row
                                nearestRowSnapDelta(initialVelocity)
                            }
                        }

                        animateScrollDelta(
                            deltaPx = targetDelta,
                            initialVelocity = initialVelocity.coerceIn(-2600f, 2600f)
                        )

                        if (
                            !(gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) &&
                            gridState.canScrollForward
                        ) {
                            val residual = nearestRowSnapDelta(0f)
                            if (abs(residual) > 1.5f) {
                                animateScrollDelta(residual, 0f)
                            }
                        }
                        0f
                    }
                }
            }
        }
    }
}

private class DrawerChipPositionHolder {
    var coords: LayoutCoordinates? = null
    var rootPos: Offset = Offset.Zero
}

private fun drawerFolderBadgeInfo(
    folder: LauncherFolder,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    val allAppKeys = if (SmartFolders.isSmartFolder(folder.id)) {
        folder.appKeys
    } else {
        state.collectFolderAppKeysRecursive(folder.id)
    }
    var total = 0
    var anyUnseen = false
    val seenPkgs = HashSet<String>()
    allAppKeys.forEach { ak ->
        val pkg = appsByKey[ak]?.packageName ?: return@forEach
        if (seenPkgs.add(pkg)) {
            badgesByPackage[pkg]?.let { info ->
                total += info.count
                if (info.hasUnseen) anyUnseen = true
            }
        }
    }
    return if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
}

private fun drawerShortcutBadgeInfo(
    shortcut: PinnedShortcut,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    if (!LauncherBuiltinShortcuts.isAllNotifications(shortcut)) return null
    var total = 0
    var anyUnseen = false
    badgesByPackage.values.forEach { info ->
        total += info.count
        if (info.hasUnseen) anyUnseen = true
    }
    return if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
}

private fun drawerRecentSearchBadgeInfo(
    recent: ResolvedRecentSearch,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (recent) {
    is ResolvedRecentSearch.AppItem -> badgesByPackage[recent.app.packageName]
    is ResolvedRecentSearch.ShortcutItem -> drawerShortcutBadgeInfo(recent.shortcut, badgesByPackage)
    is ResolvedRecentSearch.FolderItem -> drawerFolderBadgeInfo(recent.folder, state, appsByKey, badgesByPackage)
    is ResolvedRecentSearch.ContactItem -> null
}

private fun <T> packDrawerChipsIntoRows(
    items: List<T>,
    env: DrawerGridRenderEnv,
    labelOf: (T) -> String,
    extraWidthDpOf: (T) -> Float = { 0f }
): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    if (env.drawerChipColumns > CompactChipConfig.AUTO_COLUMNS) {
        return items.chunked(env.drawerChipColumns)
    }
    val density = env.drawerDensity.coerceAtLeast(1f)
    val maxWidthPx = env.drawerWidthPx.coerceAtLeast(180f * density)
    val spacingPx = env.chipMetrics.chipSpacingDp * density
    val fixedChromePx = (
        env.chipMetrics.hPadStartDp +
            env.chipMetrics.hPadEndDp +
            env.chipMetrics.iconSizeDp +
            env.chipMetrics.iconLabelGapDp +
            5f
        ) * density
    val maxChipWidthPx = (maxWidthPx * 0.96f).coerceAtLeast(120f * density)

    val rows = ArrayList<List<T>>()
    var currentRow = ArrayList<T>()
    var currentRowWidthPx = 0f

    items.forEach { item ->
        val measuredTextPx = env.chipTextMeasurer.measure(
            text = labelOf(item),
            style = env.chipTextStyle,
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
        val itemWidthPx = (fixedChromePx + measuredTextPx + (extraWidthDpOf(item) * density))
            .coerceAtMost(maxChipWidthPx)
        if (currentRow.isNotEmpty() && currentRowWidthPx + spacingPx + itemWidthPx > maxWidthPx) {
            rows.add(currentRow)
            currentRow = ArrayList()
            currentRowWidthPx = 0f
        }
        if (currentRow.isNotEmpty()) {
            currentRowWidthPx += spacingPx
        }
        currentRow.add(item)
        currentRowWidthPx += itemWidthPx
    }
    if (currentRow.isNotEmpty()) {
        rows.add(currentRow)
    }
    return rows
}

@Composable
private fun DraggableDrawerChip(
    payload: DragPayload,
    label: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    boundsKey: String,
    chipMetrics: CompactChipMetrics,
    textStyle: TextStyle,
    maxChipWidth: Dp,
    isTransparentSurface: Boolean,
    isPinnedBadge: Boolean = false,
    notificationBadge: NotificationBadgeInfo? = null,
    isLinkedBadge: Boolean = false,
    showShortcutOwnerBadge: Boolean = false,
    shortcutOwnerIcon: ImageBitmap? = null,
    fillLabelWeight: Boolean = false,
    modifier: Modifier = Modifier,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(boundsKey) { DrawerChipPositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)
    val latestOnDisposeBounds by rememberUpdatedState(onDisposeBounds)
    val chipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)

    DisposableEffect(boundsKey) {
        onDispose { latestOnDisposeBounds() }
    }

    Row(
        modifier = modifier
            .then(if (fillLabelWeight) Modifier else Modifier.widthIn(max = maxChipWidth))
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPos = coords.positionInRoot()
                onBoundsChanged(coords.boundsInRoot())
            }
            .clip(chipShape)
            .background(
                when {
                    isMergeHighlighted -> palette.primaryContainer.copy(alpha = 0.78f)
                    isTransparentSurface -> palette.cardSurfaceElevated.copy(alpha = 0.76f)
                    else -> palette.cardSurfaceElevated.copy(alpha = 0.94f)
                }
            )
            .border(
                width = if (isMergeHighlighted) 1.5.dp else 0.75.dp,
                color = if (isMergeHighlighted) palette.primary else palette.borderSubtle,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .pointerInput(boundsKey) {
                var movedDistance = 0f
                var lastRootPos = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = posHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (posHolder.rootPos + localOffset)
                        lastRootPos = startRoot
                        latestStartDrag(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val curRoot = posHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(change.position)
                        val rootDelta = if (curRoot != null) {
                            val d = curRoot - lastRootPos
                            lastRootPos = curRoot
                            d
                        } else {
                            dragAmount
                        }
                        movedDistance += rootDelta.getDistance()
                        latestDragDelta(rootDelta)
                    },
                    onDragEnd = {
                        latestEndDrag(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancelDrag()
                    }
                )
            }
            .padding(
                start = chipMetrics.hPadStartDp.dp,
                end = chipMetrics.hPadEndDp.dp,
                top = chipMetrics.vPadDp.dp,
                bottom = chipMetrics.vPadDp.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalNotificationBadgesByPackage provides emptyMap(),
            LocalIconBadgeAppearance provides badgeAppearance.copy(suppressIconOverlayBadges = true)
        ) {
            iconContent()
        }
        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
        Text(
            text = label,
            style = textStyle,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = fillLabelWeight)
        )
        CompactChipTrailingBadges(
            chipScale = chipMetrics.sizePercent / 100f,
            isPinned = isPinnedBadge,
            notificationBadge = notificationBadge,
            isLinked = isLinkedBadge,
            showShortcutOwner = showShortcutOwnerBadge,
            shortcutOwnerIcon = shortcutOwnerIcon
        )
    }
}

private fun LazyGridScope.drawerPinnedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<ResolvedPinnedDrawerTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> tile.app.label
                is ResolvedPinnedDrawerTile.ShortcutTile -> tile.shortcut.label
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is ResolvedPinnedDrawerTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
            }
            val showOwner = tile is ResolvedPinnedDrawerTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                isPinned = true,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is ResolvedPinnedDrawerTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "pinned_app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                isPinnedBadge = true,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("pinned_app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("pinned_app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false,
                                    isPinnedBadge = false
                                )
                            }
                        }

                        is ResolvedPinnedDrawerTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "pinned_sc:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                isPinnedBadge = true,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("pinned_sc:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("pinned_sc:${sc.id}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchPinnedShortcut(sc)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    isPinnedBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.drawerFolderChipRows(
    env: DrawerGridRenderEnv,
    folders: List<LauncherFolder>,
    rowKeyPrefix: String,
    boundsPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = folders,
        env = env,
        labelOf = { it.name },
        extraWidthDpOf = { folder ->
            val count = drawerFolderBadgeInfo(folder, env.state, env.appsByKey, env.notificationBadgesByPackage)?.count ?: 0
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                isLinked = env.state.isFolderLinked(folder.id)
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().id}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowFolders) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowFolders.forEach { folder ->
                    val bKey = "$boundsPrefix${folder.id}"
                    DraggableDrawerChip(
                        payload = DragPayload.DrawerFolder(folder.id),
                        label = folder.name,
                        isBeingDragged = false,
                        isMergeHighlighted = hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id,
                        boundsKey = bKey,
                        chipMetrics = chipMetrics,
                        textStyle = chipTextStyle,
                        maxChipWidth = maxChipWidth,
                        isTransparentSurface = isTransparentDrawerSurface,
                        notificationBadge = drawerFolderBadgeInfo(folder, state, appsByKey, notificationBadgesByPackage),
                        isLinkedBadge = state.isFolderLinked(folder.id),
                        fillLabelWeight = isFixedCols,
                        modifier = cellModifier,
                        onBoundsChanged = { rect -> onRegisterDrawerBounds(bKey, rect) },
                        onDisposeBounds = { onUnregisterDrawerBounds(bKey) },
                        onClick = {
                            keyboardController?.hide()
                            onFolderClick(folder)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        FolderPreviewIcon(
                            folder = folder,
                            appsByKey = appsByKey,
                            isLinked = state.isFolderLinked(folder.id),
                            size = chipMetrics.iconSizeDp.dp,
                            iconShape = iconShape,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = false
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowFolders.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.drawerNotifiedAppChipRows(
    env: DrawerGridRenderEnv,
    apps: List<AppInfo>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = apps,
        env = env,
        labelOf = { it.label },
        extraWidthDpOf = { app ->
            val count = env.notificationBadgesByPackage[app.packageName]?.count ?: 0
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().key}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowApps) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowApps.forEach { app ->
                    DraggableDrawerChip(
                        payload = DragPayload.DrawerApp(app.key),
                        label = app.label,
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                        boundsKey = "notified_app:${app.key}",
                        chipMetrics = chipMetrics,
                        textStyle = chipTextStyle,
                        maxChipWidth = maxChipWidth,
                        isTransparentSurface = isTransparentDrawerSurface,
                        notificationBadge = notificationBadgesByPackage[app.packageName],
                        fillLabelWeight = isFixedCols,
                        modifier = cellModifier,
                        onBoundsChanged = { rect -> onRegisterDrawerBounds("notified_app:${app.key}", rect) },
                        onDisposeBounds = { onUnregisterDrawerBounds("notified_app:${app.key}") },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(
                            app = app,
                            size = chipMetrics.iconSizeDp.dp,
                            iconShape = iconShape,
                            showNotificationBadge = false
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowApps.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.drawerMostUsedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<ResolvedMostUsedTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is ResolvedMostUsedTile.AppTile -> tile.app.label
                is ResolvedMostUsedTile.ShortcutTile -> tile.shortcut.label
                is ResolvedMostUsedTile.ContactTile -> tile.contact.displayName
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is ResolvedMostUsedTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is ResolvedMostUsedTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
                else -> 0
            }
            val showOwner = tile is ResolvedMostUsedTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is ResolvedMostUsedTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false
                                )
                            }
                        }

                        is ResolvedMostUsedTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "most_used_sc:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("most_used_sc:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("most_used_sc:${sc.id}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchPinnedShortcut(sc)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape
                                )
                            }
                        }

                        is ResolvedMostUsedTile.ContactTile -> {
                            val contact = tile.contact
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerContact(contact.lookupKey),
                                label = contact.displayName,
                                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                                isMergeHighlighted = false,
                                boundsKey = "most_used_contact:${contact.lookupKey}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("most_used_contact:${contact.lookupKey}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("most_used_contact:${contact.lookupKey}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.drawerRecentSearchChipRows(
    env: DrawerGridRenderEnv,
    items: List<ResolvedRecentSearch>,
    chipShape: RoundedCornerShape,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = items,
        env = env,
        labelOf = { it.label },
        extraWidthDpOf = { recent ->
            val count = drawerRecentSearchBadgeInfo(recent, env.state, env.appsByKey, env.notificationBadgesByPackage)?.count ?: 0
            val isLinked = (recent as? ResolvedRecentSearch.FolderItem)?.let { env.state.isFolderLinked(it.folder.id) } == true
            val showOwner = (recent as? ResolvedRecentSearch.ShortcutItem)?.let { !LauncherBuiltinShortcuts.isBuiltin(it.shortcut) } == true
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                isLinked = isLinked,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().itemId}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowItems) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowItems.forEach { recent ->
                    val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                    val recentBadge = drawerRecentSearchBadgeInfo(recent, state, appsByKey, notificationBadgesByPackage)
                    val recentLinked = (recent as? ResolvedRecentSearch.FolderItem)?.let { state.isFolderLinked(it.folder.id) } == true
                    val recentSc = (recent as? ResolvedRecentSearch.ShortcutItem)?.shortcut
                    val recentHasOwner = recentSc != null && !LauncherBuiltinShortcuts.isBuiltin(recentSc)
                    val recentOwnerIcon = if (recentHasOwner) appIconByPackage[recentSc!!.packageName] else null
                    Row(
                        modifier = (if (isFixedCols) Modifier.weight(1f) else Modifier.widthIn(max = maxChipWidth))
                            .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                            .clip(chipShape)
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, chipShape)
                            .combinedClickable(
                                onClick = {
                                    keyboardController?.hide()
                                    when (recent) {
                                        is ResolvedRecentSearch.AppItem -> onLaunchApp(recent.app)
                                        is ResolvedRecentSearch.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                        is ResolvedRecentSearch.FolderItem -> onFolderClick(recent.folder)
                                        is ResolvedRecentSearch.ContactItem -> onOpenContact(recent.contact)
                                    }
                                },
                                onLongClick = {
                                    keyboardController?.hide()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressRecentSearchItem(recent.rawItem, rectHolder.rect)
                                }
                            )
                            .padding(
                                start = chipMetrics.hPadStartDp.dp,
                                end = chipMetrics.hPadEndDp.dp,
                                top = chipMetrics.vPadDp.dp,
                                bottom = chipMetrics.vPadDp.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompositionLocalProvider(
                            LocalNotificationBadgesByPackage provides emptyMap(),
                            LocalIconBadgeAppearance provides badgeAppearance.copy(suppressIconOverlayBadges = true)
                        ) {
                            when (recent) {
                                is ResolvedRecentSearch.AppItem -> {
                                    AppIconImage(
                                        app = recent.app,
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        showNotificationBadge = false
                                    )
                                }
                                is ResolvedRecentSearch.ShortcutItem -> {
                                    PinnedShortcutIcon(
                                        shortcut = recent.shortcut,
                                        icon = shortcutIcons[recent.shortcut.id],
                                        parentAppIcon = appIconByPackage[recent.shortcut.packageName],
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape
                                    )
                                }
                                is ResolvedRecentSearch.FolderItem -> {
                                    FolderPreviewIcon(
                                        folder = recent.folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(recent.folder.id),
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        showNotificationBadge = false
                                    )
                                }
                                is ResolvedRecentSearch.ContactItem -> {
                                    ContactAvatarIcon(
                                        displayName = recent.contact.displayName,
                                        photo = cachedContactPhotos[recent.contact.lookupKey],
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        showBadge = false
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
                        Text(
                            text = recent.label,
                            style = chipTextStyle,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = isFixedCols)
                        )
                        CompactChipTrailingBadges(
                            chipScale = chipMetrics.sizePercent / 100f,
                            notificationBadge = recentBadge,
                            isLinked = recentLinked,
                            showShortcutOwner = recentHasOwner,
                            shortcutOwnerIcon = recentOwnerIcon
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.drawerUnifiedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<DrawerUnifiedTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is DrawerUnifiedTile.AppTile -> tile.app.label
                is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.label
                is DrawerUnifiedTile.ContactTile -> tile.contact.displayName
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is DrawerUnifiedTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is DrawerUnifiedTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
                else -> 0
            }
            val showOwner = tile is DrawerUnifiedTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is DrawerUnifiedTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false
                                )
                            }
                        }

                        is DrawerUnifiedTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "shortcut:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("shortcut:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("shortcut:${sc.id}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchPinnedShortcut(sc)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape
                                )
                            }
                        }

                        is DrawerUnifiedTile.ContactTile -> {
                            val contact = tile.contact
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerContact(contact.lookupKey),
                                label = contact.displayName,
                                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                                isMergeHighlighted = false,
                                boundsKey = "contact:${contact.lookupKey}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("contact:${contact.lookupKey}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("contact:${contact.lookupKey}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
