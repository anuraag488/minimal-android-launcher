package com.anu.launcher.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.model.IconAppearanceConfig
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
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
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.BoundaryOverscrollTracker
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.theme.LauncherPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.anu.launcher.ui.components.IconBadgeAppearance
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.model.NotificationWidgetConfig
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.model.FolderPreviewStyle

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
    val chipTextWidthCache: MutableMap<String, Float>,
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
    val onLongPressRecentlyUsedItem: (RecentlyUsedItem, Rect?) -> Unit,
    val onClearRecentlyUsed: () -> Unit,
    val onClearMostUsed: () -> Unit,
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
    privateProfile: DeviceProfileInfo? = null,
    privateApps: List<AppInfo> = emptyList(),
    onTogglePrivateSpaceLock: (Boolean) -> Unit = {},
    onOpenPrivateSpaceSettings: () -> Unit = {},
    onLongPressPrivateApp: ((AppInfo) -> Unit)? = null,
    isAnyDragActive: Boolean,
    azRailPosition: DrawerAzRailPosition,
    currentVisibleRailLabelState: State<String?>,
    boundaryTracker: BoundaryOverscrollTracker,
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
    onLongPressRecentlyUsedItem: (RecentlyUsedItem, Rect?) -> Unit,
    onClearRecentlyUsed: () -> Unit,
    onClearMostUsed: () -> Unit = {},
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
                    state.settings.cardCornerRadiusDp.coerceIn(
                        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
                    ) * 0.54f
                ).roundToInt().dp
                val chipTextMeasurer = rememberTextMeasurer()
                val chipTextStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = chipMetrics.textSizeSp.sp,
                    lineHeight = (chipMetrics.textSizeSp + 3f).sp
                )
                val chipTextWidthCache = remember(chipTextStyle, density.density, density.fontScale) {
                    HashMap<String, Float>(128)
                }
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
                val hasAppLibraryFolderRows = !isCompactChipsMode &&
                    state.settings.folderPreviewStyle == FolderPreviewStyle.APP_LIBRARY &&
                    catalog.drawerFolders.isNotEmpty() &&
                    (filterMode == DrawerFilterMode.FOLDERS || (filterMode == DrawerFilterMode.ALL && sortMode == DrawerSortMode.SMART))
                val useWholeRowViewport = !catalog.isSearching && !hasAppLibraryFolderRows && state.settings.drawerScrollMode != DrawerScrollMode.CONTINUOUS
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
                    chipTextWidthCache = chipTextWidthCache,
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
                    onLongPressRecentlyUsedItem = onLongPressRecentlyUsedItem,
                    onClearRecentlyUsed = onClearRecentlyUsed,
                    onClearMostUsed = onClearMostUsed,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onStartDrag = onStartDrag,
                    onDragDelta = onDragDelta,
                    onEndDrag = onEndDrag,
                    onCancelDrag = onCancelDrag
                )

                val drawerFlingBehavior = rememberDrawerGridFlingBehavior(
                    gridState = gridState,
                    scrollMode = if (catalog.isSearching || hasAppLibraryFolderRows) DrawerScrollMode.CONTINUOUS else state.settings.drawerScrollMode,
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
                        .pointerInput(gridState, boundaryTracker) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                boundaryTracker.onTouchDown(
                                    isRestingAtTop = gridState.firstVisibleItemIndex == 0 &&
                                        gridState.firstVisibleItemScrollOffset == 0 &&
                                        !gridState.isScrollInProgress,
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
                                    DrawerSectionOption.NEWLY_INSTALLED -> drawerNewlyInstalledSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.FOLDERS -> drawerFoldersSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.NOTIFICATIONS -> drawerNotificationsSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.MOST_USED -> drawerMostUsedSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.RECENTLY_USED -> drawerRecentlyUsedSection(renderEnv, catalog, hasNextSection)
                                    DrawerSectionOption.OTHER_APPS -> drawerOtherAppsSection(renderEnv, catalog, hasNextSection)
                                }
                            }
                            drawerSearchExtraSections(renderEnv, catalog, showContactsPermissionBanner)
                        }
                    }
                    if (privateProfile != null) {
                        item(
                            key = "private_space_container_${privateProfile.serialNumber}",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "private_space_card"
                        ) {
                            PrivateSpaceDrawerCard(
                                profile = privateProfile,
                                privateApps = privateApps,
                                columns = drawerCols,
                                iconShape = iconShape,
                                onToggleLock = onTogglePrivateSpaceLock,
                                onOpenSettings = onOpenPrivateSpaceSettings,
                                onLaunchApp = onLaunchApp,
                                onLongPressApp = onLongPressPrivateApp
                            )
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
@Composable
internal fun DrawerUnifiedTileCell(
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
                    iconShape = iconShape,
                    contactLookupKey = contact.lookupKey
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
                if (atTop && initialVelocity <= 0f) return initialVelocity
                if (!gridState.canScrollForward && initialVelocity >= 0f) return initialVelocity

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
