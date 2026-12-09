package com.example.minimallauncher.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.minimallauncher.data.UpcomingCalendarEvent
import com.example.minimallauncher.data.WeatherUiState
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.FloatingSearchButtonPosition
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.RecentSearchItem
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.minimallauncher.R
import com.example.minimallauncher.service.ActiveNotificationItem
import com.example.minimallauncher.service.NotificationActionItem
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.BuiltInAppDrawerCard
import com.example.minimallauncher.ui.components.BuiltInNotificationCard
import com.example.minimallauncher.ui.components.LockScreenShortcutIcon
import com.example.minimallauncher.ui.components.PinnedShortcutIcon
import com.example.minimallauncher.ui.components.ClockHeader
import com.example.minimallauncher.ui.components.ContactAvatarIcon
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel
import com.example.minimallauncher.ui.components.GridWidgetCard
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: LauncherState,
    pagerState: PagerState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    refreshKey: Int = 0,
    getPageScrollState: (pageId: String) -> ScrollState = { ScrollState(0) },
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    weatherState: WeatherUiState,
    hasCalendarPermission: Boolean,
    upcomingCalendarEvents: List<UpcomingCalendarEvent>,
    resizingWidgetId: String?,
    draggedHomeItemId: String?,
    hoverTarget: HoverTarget?,
    isDropTargetActive: Boolean,
    isDragActive: Boolean,
    onRegisterGridBounds: (pageIndex: Int, rect: Rect, renderedSubRows: Int, subCellHeightPx: Float) -> Unit,
    onRegisterTileBounds: (pageIndex: Int, itemId: String, rect: Rect) -> Unit,
    onUnregisterTileBounds: (pageIndex: Int, itemId: String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onLongPressClock: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onInlineFolderClick: (LauncherFolder, Rect?) -> Unit = { folder, _ -> onFolderClick(folder) },
    onStartHomeDrag: (DragPayload, Offset) -> Unit,
    onHomeDragDelta: (Offset) -> Unit,
    onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelHomeDrag: () -> Unit,
    onLongPressWidget: (String) -> Unit,
    onFinishResizeWidget: () -> Unit,
    onResizeWidgetSpan: (itemId: String, newSubColSpan: Int, newSubRowSpan: Int) -> Unit,
    onResizeWidgetRect: (itemId: String, newRect: GridRect) -> Boolean,
    onOpenWidgetSettings: (appWidgetId: Int) -> Unit,
    onToggleHomeWidgetPadding: (itemId: String) -> Unit,
    onToggleAppDrawerCardExpandHeight: (itemId: String) -> Unit = {},
    onMoveWidgetToFolderClick: (itemId: String) -> Unit,
    onRebindHomeWidgetClick: (HomeItem.Widget) -> Unit,
    onRemoveHomeItem: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearableNotifications: () -> Unit,
    onLockScreenClick: () -> Unit,
    onLongPressInlineApp: (AppInfo, Rect?) -> Unit = { _, _ -> },
    onLongPressInlineFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    onLongPressInlineShortcut: (PinnedShortcut, Rect?) -> Unit = { _, _ -> },
    onLongPressInlineContact: (CachedContact, Rect?) -> Unit = { _, _ -> },
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit = { _, _ -> },
    onClearRecentSearches: () -> Unit = {},
    onCreateDrawerFolder: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val density = LocalDensity.current
    val palette = LocalLauncherPalette.current
    val hasFolders = state.folders.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to palette.homeScrimTop,
                        0.28f to palette.homeScrimCenter,
                        0.76f to palette.homeScrimCenter,
                        1.0f to palette.homeScrimBottom
                    )
                )
            )
            .then(
                if (isDropTargetActive) {
                    Modifier.border(
                        width = 3.dp,
                        color = palette.primary.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(24.dp)
                    )
                } else {
                    Modifier
                }
            )
            .pointerInput(resizingWidgetId) {
                detectTapGestures(
                    onTap = {
                        if (resizingWidgetId != null) {
                            onFinishResizeWidget()
                        }
                    },
                    onLongPress = {
                        if (resizingWidgetId != null) {
                            onFinishResizeWidget()
                        } else {
                            onLongPressEmptySpace()
                        }
                    }
                )
            }

            .systemBarsPadding()
    ) {
        val activePageId = state.pages.getOrNull(pagerState.currentPage)?.id
        val isActivePageVerticallyScrolling = activePageId != null &&
            state.isPageVerticallyScrollable(pagerState.currentPage) &&
            getPageScrollState(activePageId).isScrollInProgress

        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = state.pages.size > 1 &&
                    !isDragActive &&
                    resizingWidgetId == null &&
                    !isActivePageVerticallyScrolling,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = state.pages.getOrNull(pageIndex) ?: return@HorizontalPager

                val homeHorizontalMargin = state.settings.homeHorizontalMarginDp.dp
                val homeVerticalMargin = state.settings.homeVerticalMarginDp.dp
                val tilePadding = state.settings.iconTilePaddingDp.dp
                val tileLabelGap = (tilePadding * 0.6f + 2.dp).coerceIn(2.dp, 7.dp)
                val showIndicatorRow = state.settings.showPageIndicator && state.pages.size > 1

                val isVerticalPage = page.verticalScrollEnabled
                val pageMaxSubRows = state.pageSubRows(pageIndex)
                val pageScrollState = remember(page.id) { getPageScrollState(page.id) }
                val dynamicCardBottomsPx = remember(page.id) { mutableStateMapOf<String, Int>() }
                val activeDynamicIds = remember(page.items) { page.items.map { it.id }.toSet() }
                val maxDynamicBottomPx = dynamicCardBottomsPx.entries
                    .filter { it.key in activeDynamicIds }
                    .maxOfOrNull { it.value } ?: 0

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        // Directional swipe guard: runs in Main pass AFTER children (verticalScroll,
                        // swipe-up Drawer, notification swipe-to-dismiss, widgets) and BEFORE HorizontalPager.
                        // Blocks accidental sideways page flips on diagonal thumb scrolls.
                        .pointerInput(isDragActive, resizingWidgetId, state.pages.size) {
                            if (state.pages.size <= 1 || isDragActive || resizingWidgetId != null) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalDx = 0f
                                var totalDy = 0f
                                var lockState = 0 // 0 = undecided, 1 = vertical/diagonal, 2 = horizontal
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    val absDx = abs(totalDx)
                                    val absDy = abs(totalDy)
                                    if (lockState == 0 && (absDx >= 14f || absDy >= 14f)) {
                                        lockState = if (absDx > absDy * 1.75f) 2 else 1
                                    }
                                    if (lockState == 1 && !change.isConsumed && (delta.x != 0f || delta.y != 0f)) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                ) {
                    val viewportHeightDp = maxHeight
                    val showClockOnThisPage = pageIndex == state.safePrimaryPageIndex && state.settings.showClockAndDate
                    val reservedVerticalDp = (if (showClockOnThisPage) 82.dp else 0.dp) +
                        homeVerticalMargin +
                        (if (showIndicatorRow) 0.dp else homeVerticalMargin)
                    val baseGridHeightDp = (viewportHeightDp - reservedVerticalDp).coerceAtLeast(360.dp)
                    val viewportSubRows = state.settings.viewportSubRows
                    val fixedSubCellHeightDp = baseGridHeightDp / viewportSubRows
                    val fixedSubCellHeightPx = with(density) { fixedSubCellHeightDp.toPx() }

                    val maxUsedSubRow = page.items.maxOfOrNull { it.row + it.rowSpan } ?: 0
                    val renderedSubRows = if (isVerticalPage) {
                        // Zero extra blank rows at rest; add at most 1 drop row while actively dragging.
                        val target = if (isDragActive) {
                            maxOf(viewportSubRows, maxUsedSubRow + HomeGridConfig.SUBGRID_SCALE)
                        } else {
                            maxOf(viewportSubRows, maxUsedSubRow)
                        }
                        target.coerceIn(viewportSubRows, pageMaxSubRows)
                    } else {
                        viewportSubRows
                    }
                    val maxDynamicBottomDp = with(density) { maxDynamicBottomPx.toDp() }
                    val verticalGridHeightDp = maxOf(fixedSubCellHeightDp * renderedSubRows, maxDynamicBottomDp)
                    val pageOverflowsViewport = isVerticalPage && (verticalGridHeightDp > baseGridHeightDp + 2.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isVerticalPage) {
                                    Modifier.verticalScroll(
                                        state = pageScrollState,
                                        enabled = !isDragActive && resizingWidgetId == null
                                    )
                                } else {
                                    Modifier.pointerInput(onOpenDrawer, onOpenSearch, isDragActive, resizingWidgetId) {
                                        var accumulatedUp = 0f
                                        var accumulatedDown = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                accumulatedUp = 0f
                                                accumulatedDown = 0f
                                            },
                                            onVerticalDrag = { _, dragAmount ->
                                                if (isDragActive || resizingWidgetId != null) return@detectVerticalDragGestures
                                                if (dragAmount < 0f) {
                                                    accumulatedDown = 0f
                                                    accumulatedUp += -dragAmount
                                                    if (accumulatedUp >= 64f) {
                                                        accumulatedUp = 0f
                                                        onOpenDrawer()
                                                    }
                                                } else if (dragAmount > 0f) {
                                                    accumulatedUp = 0f
                                                    accumulatedDown += dragAmount
                                                    if (accumulatedDown >= 64f) {
                                                        accumulatedDown = 0f
                                                        onOpenSearch()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            )
                            .padding(
                                start = homeHorizontalMargin,
                                end = homeHorizontalMargin,
                                top = homeVerticalMargin,
                                bottom = when {
                                    pageOverflowsViewport && state.settings.floatingSearchButtonPosition != FloatingSearchButtonPosition.OFF -> 76.dp
                                    pageOverflowsViewport -> 16.dp
                                    showIndicatorRow -> 0.dp
                                    else -> homeVerticalMargin
                                }
                            )
                    ) {

                    // Optional Clock & Date header on Primary Page (long-press to hide, or toggle in Settings)
                    if (showClockOnThisPage) {
                        ClockHeader(
                            onLongClick = onLongPressClock,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Free-placement configurable grid with 0.5-cell sub-grid precision
                    BoxWithConstraints(
                        modifier = (if (isVerticalPage) {
                            Modifier
                                .fillMaxWidth()
                                .height(verticalGridHeightDp)
                        } else {
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        }).onGloballyPositioned { coords ->
                            val cellHPx = if (isVerticalPage) {
                                fixedSubCellHeightPx
                            } else {
                                (coords.size.height.toFloat() / viewportSubRows.coerceAtLeast(1)).coerceAtLeast(1f)
                            }
                            onRegisterGridBounds(pageIndex, coords.boundsInRoot(), renderedSubRows, cellHPx)
                        }
                    ) {
                        val fullCols = state.settings.homeColumns
                        val fullRows = state.settings.homeRows
                        val cellWidthDp = maxWidth / fullCols
                        val cellHeightDp = if (isVerticalPage) fixedSubCellHeightDp * HomeGridConfig.SUBGRID_SCALE else maxHeight / fullRows
                        val subCellWidthDp = maxWidth / state.subColumns
                        val subCellHeightDp = if (isVerticalPage) fixedSubCellHeightDp else maxHeight / state.subRows
                        val subCellWidthPx = with(density) { subCellWidthDp.toPx() }
                        val subCellHeightPx = with(density) { subCellHeightDp.toPx() }
                        val baseIconSize = (minOf(cellWidthDp, cellHeightDp) * 0.64f).coerceIn(32.dp, 60.dp)
                        val maxSafeIconSize = minOf(
                            cellWidthDp - (tilePadding * 2),
                            cellHeightDp - (tilePadding * 2 + tileLabelGap + 16.dp)
                        ).coerceAtLeast(24.dp)
                        val adaptiveIconSize = (baseIconSize * (state.settings.iconSizePercent / 100f))
                            .coerceIn(24.dp, minOf(96.dp, maxSafeIconSize))
                        val iconShape = state.settings.iconShape

                        // Subtle grid cell guides while dragging over this page
                        if (isDropTargetActive && pagerState.currentPage == pageIndex) {
                            for (r in 0 until fullRows) {
                                for (c in 0 until fullCols) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = cellWidthDp * c, y = cellHeightDp * r)
                                            .width(cellWidthDp)
                                            .height(cellHeightDp)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(0.5.dp, palette.homeTextPrimary.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (state.settings.subGridPositioning) {
                                            Box(
                                                modifier = Modifier
                                                    .size(3.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.homeTextPrimary.copy(alpha = 0.24f))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlighted target drop ghost snapped to sub-grid / grid cells
                        if (pagerState.currentPage == pageIndex && hoverTarget is HoverTarget.HomeGridSlot) {
                            val slot = hoverTarget.rect
                            val ghostColor = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.28f) else Color(0x44EF4444)
                            val ghostBorder = if (hoverTarget.canPlace) palette.primary.copy(alpha = 0.85f) else palette.danger
                            Box(
                                modifier = Modifier
                                    .offset(x = subCellWidthDp * slot.col, y = subCellHeightDp * slot.row)
                                    .width(subCellWidthDp * slot.colSpan)
                                    .height(subCellHeightDp * slot.rowSpan)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(ghostColor)
                                    .border(2.dp, ghostBorder, RoundedCornerShape(18.dp))
                            )
                        }

                        // Empty page hint
                        if (page.items.isEmpty() && !isDragActive) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (pageIndex == state.safePrimaryPageIndex) {
                                            "Long-press wallpaper for widgets, folders & settings"
                                        } else {
                                            "Page ${pageIndex + 1} is empty"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.homeTextPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Swipe up for App Drawer • Swipe down to search • Long-press icons for options",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.homeTextMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }

                        // Render all placed items at their exact (col, row, colSpan, rowSpan)
                        page.items.forEach { item ->
                            key(item.id) {
                                val itemModifier = Modifier
                                    .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row)
                                    .width(subCellWidthDp * item.colSpan)
                                    .height(subCellHeightDp * item.rowSpan)

                                when (item) {
                                    is HomeItem.Widget -> {
                                        val isWidgetResizing = resizingWidgetId == item.id
                                        Box(
                                            modifier = itemModifier
                                                .zIndex(if (isWidgetResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                        ) {
                                            GridWidgetCard(
                                                widgetItem = item,
                                                pageIndex = pageIndex,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                isResizing = isWidgetResizing,
                                                removePadding = item.removePadding ?: state.settings.removeWidgetPadding,
                                                hasFolders = hasFolders,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = pageMaxSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onLongPressWidget = { onLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeSpan = { newC, newR ->
                                                    onResizeWidgetSpan(item.id, newC, newR)
                                                },
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onWidgetSettingsClick = { onOpenWidgetSettings(item.appWidgetId) },
                                                onToggleRemovePadding = { onToggleHomeWidgetPadding(item.id) },
                                                onMoveToFolderClick = { onMoveWidgetToFolderClick(item.id) },
                                                onRebindWidgetClick = { onRebindHomeWidgetClick(item) },
                                                onRemove = { onRemoveHomeItem(item.id) },
                                                onStartWidgetDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onWidgetDragDelta = onHomeDragDelta,
                                                onEndWidgetDrag = { onEndHomeDrag(false) },
                                                onCancelWidgetDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.AppShortcut -> {
                                        val app = appsByKey[item.appKey]
                                        if (app != null) {
                                            val isHighlighted =
                                                hoverTarget is HoverTarget.HomeApp && hoverTarget.itemId == item.id
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeApp(
                                                        itemId = item.id,
                                                        appKey = item.appKey,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = isHighlighted,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onLaunchApp(app)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    AppIconImage(app = app, size = adaptiveIconSize, iconShape = iconShape)
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(app.label, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.FolderRef -> {
                                        val folder = state.resolveFolder(item.folderId, appsByKey.keys)
                                        if (folder != null) {
                                            val isHighlighted =
                                                hoverTarget is HoverTarget.HomeFolder && hoverTarget.itemId == item.id
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeFolder(
                                                        itemId = item.id,
                                                        folderId = folder.id,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = isHighlighted,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onFolderClick(folder)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    FolderPreviewIcon(
                                                        folder = folder,
                                                        appsByKey = appsByKey,
                                                        isLinked = state.isFolderLinked(folder.id),
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape,
                                                        pinnedShortcuts = state.pinnedShortcuts,
                                                        shortcutIcons = shortcutIcons,
                                                        cachedContacts = state.cachedContacts,
                                                        cachedContactPhotos = cachedContactPhotos
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(folder.name, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.NotificationCard -> {
                                        val isCardResizing = resizingWidgetId == item.id
                                        val useDynamic = state.settings.notificationDynamicHeight && !isCardResizing
                                        val availableBelowDp = if (isVerticalPage) {
                                            state.settings.notificationMaxHeightDp.dp
                                        } else {
                                            (maxHeight - (subCellHeightDp * item.row)).coerceAtLeast(120.dp)
                                        }
                                        val effectiveMaxHeightDp = minOf(
                                            state.settings.notificationMaxHeightDp.dp,
                                            availableBelowDp
                                        )
                                        val cardTopPx = with(density) { (subCellHeightDp * item.row).toPx() }.toInt()
                                        val cardContainerModifier = if (useDynamic) {
                                            Modifier
                                                .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row)
                                                .width(subCellWidthDp * item.colSpan)
                                                .wrapContentHeight()
                                                .onSizeChanged { sz ->
                                                    if (isVerticalPage) {
                                                        val bottom = cardTopPx + sz.height
                                                        if (dynamicCardBottomsPx[item.id] != bottom) {
                                                            dynamicCardBottomsPx[item.id] = bottom
                                                        }
                                                    }
                                                }
                                        } else {
                                            itemModifier
                                        }
                                        Box(
                                            modifier = cardContainerModifier
                                                .zIndex(if (isCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                        ) {
                                            BuiltInNotificationCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                notifications = notifications,
                                                hiddenOngoingCount = hiddenOngoingCount,
                                                hasNotificationAccess = hasNotificationAccess,
                                                isResizing = isCardResizing,
                                                dynamicHeight = state.settings.notificationDynamicHeight,
                                                maxHeightDp = effectiveMaxHeightDp,
                                                swipeToCancelEnabled = state.settings.notificationSwipeToCancel,
                                                showCloseButton = state.settings.showNotificationCloseButton,
                                                closeButtonOnLeft = state.settings.notificationCloseButtonOnLeft,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                removeOuterPadding = state.settings.removeWidgetPadding,
                                                showWeather = state.settings.showWeatherInNotificationCard,
                                                weatherState = weatherState,
                                                showCalendar = state.settings.showCalendarInNotificationCard,
                                                hasCalendarPermission = hasCalendarPermission,
                                                upcomingEvents = upcomingCalendarEvents,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = pageMaxSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onRefreshWeather = onRefreshWeather,
                                                onConfigureWeather = onConfigureWeather,
                                                onRequestLocationPermission = onRequestLocationPermission,
                                                onOpenWeatherDetails = onOpenWeatherDetails,
                                                onRequestCalendarPermission = onRequestCalendarPermission,
                                                onOpenCalendarEvent = onOpenCalendarEvent,
                                                onOpenCalendarApp = onOpenCalendarApp,
                                                onRequestNotificationAccess = onRequestNotificationAccess,
                                                onOpenNotification = onOpenNotification,
                                                onTriggerAction = onTriggerNotificationAction,
                                                onSendDirectReply = onSendDirectReply,
                                                onDismissNotification = onDismissNotification,
                                                onCreateRuleFromNotification = onCreateRuleFromNotification,
                                                onClearAllClearable = onClearAllClearableNotifications,
                                                onLongPressCard = { onLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeSpan = { newC, newR ->
                                                    onResizeWidgetSpan(item.id, newC, newR)
                                                },
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onRemoveCard = { onRemoveHomeItem(item.id) },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.AppDrawerCard -> {
                                        val isDrawerCardResizing = resizingWidgetId == item.id
                                        val useExpanded = item.expandHeight && isVerticalPage && !isDrawerCardResizing
                                        val cardTopPx = with(density) { (subCellHeightDp * item.row).toPx() }.toInt()
                                        val drawerCardModifier = if (useExpanded) {
                                            Modifier
                                                .offset(x = subCellWidthDp * item.col, y = subCellHeightDp * item.row)
                                                .width(subCellWidthDp * item.colSpan)
                                                .wrapContentHeight()
                                                .onSizeChanged { sz ->
                                                    val bottom = cardTopPx + sz.height
                                                    if (dynamicCardBottomsPx[item.id] != bottom) {
                                                        dynamicCardBottomsPx[item.id] = bottom
                                                    }
                                                }
                                        } else {
                                            itemModifier
                                        }
                                        Box(
                                            modifier = drawerCardModifier
                                                .zIndex(if (isDrawerCardResizing) 10f else 0f)
                                                .alpha(if (draggedHomeItemId == item.id) 0.28f else 1f)
                                        ) {
                                            BuiltInAppDrawerCard(
                                                item = item,
                                                pageIndex = pageIndex,
                                                state = state,
                                                allApps = allApps,
                                                appsByKey = appsByKey,
                                                shortcutIcons = shortcutIcons,
                                                cachedContactPhotos = cachedContactPhotos,
                                                refreshKey = refreshKey,
                                                isResizing = isDrawerCardResizing,
                                                isOnVerticalPage = isVerticalPage,
                                                cornerRadiusDp = state.settings.notificationCornerRadiusDp,
                                                removeOuterPadding = state.settings.removeWidgetPadding,
                                                maxSubColumns = state.subColumns,
                                                maxSubRows = pageMaxSubRows,
                                                subCellWidthPx = subCellWidthPx,
                                                subCellHeightPx = subCellHeightPx,
                                                onLaunchApp = onLaunchApp,
                                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                                onOpenContact = onOpenContact,
                                                onFolderClick = onInlineFolderClick,
                                                onLongPressApp = onLongPressInlineApp,
                                                onLongPressFolder = onLongPressInlineFolder,
                                                onLongPressShortcut = onLongPressInlineShortcut,
                                                onLongPressContact = onLongPressInlineContact,
                                                onLongPressRecentSearchItem = onLongPressRecentSearchItem,
                                                onClearRecentSearches = onClearRecentSearches,
                                                onOpenSearch = onOpenSearch,
                                                onCreateDrawerFolder = onCreateDrawerFolder,
                                                onOpenSettings = onOpenSettings,
                                                onLongPressCard = { onLongPressWidget(item.id) },
                                                onFinishResize = onFinishResizeWidget,
                                                onResizeSpan = { newC, newR ->
                                                    onResizeWidgetSpan(item.id, newC, newR)
                                                },
                                                onResizeRect = { newRect ->
                                                    onResizeWidgetRect(item.id, newRect)
                                                },
                                                onToggleExpandHeight = {
                                                    onToggleAppDrawerCardExpandHeight(item.id)
                                                },
                                                onRemoveCard = { onRemoveHomeItem(item.id) },
                                                onStartDrag = { payload, startPos ->
                                                    onStartHomeDrag(payload, startPos)
                                                },
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = { onEndHomeDrag(false) },
                                                onCancelDrag = onCancelHomeDrag
                                            )
                                        }
                                    }

                                    is HomeItem.LockScreenShortcut -> {
                                        Box(
                                            modifier = itemModifier,
                                            contentAlignment = Alignment.Center
                                        ) {
                                            DraggableHomeTile(
                                                payload = DragPayload.HomeLockShortcut(
                                                    itemId = item.id,
                                                    sourcePageIndex = pageIndex
                                                ),
                                                boundsKey = "$pageIndex:${item.id}",
                                                isBeingDragged = draggedHomeItemId == item.id,
                                                isMergeHighlighted = false,
                                                tilePadding = tilePadding,
                                                onBoundsChanged = { rect ->
                                                    onRegisterTileBounds(pageIndex, item.id, rect)
                                                },
                                                onDisposeBounds = {
                                                    onUnregisterTileBounds(pageIndex, item.id)
                                                },
                                                onClick = {
                                                    if (resizingWidgetId != null) {
                                                        onFinishResizeWidget()
                                                    } else {
                                                        onLockScreenClick()
                                                    }
                                                },
                                                onStartDrag = onStartHomeDrag,
                                                onDragDelta = onHomeDragDelta,
                                                onEndDrag = onEndHomeDrag,
                                                onCancelDrag = onCancelHomeDrag
                                            ) {
                                                LockScreenShortcutIcon(size = adaptiveIconSize, iconShape = iconShape)
                                                Spacer(modifier = Modifier.height(tileLabelGap))
                                                GridTileLabel(stringResource(R.string.lock_screen_label), onWallpaper = true)
                                            }
                                        }
                                    }

                                    is HomeItem.PinnedShortcutRef -> {
                                        val sc = state.pinnedShortcuts[item.shortcutId]
                                        if (sc != null) {
                                            val parentIcon = appsByKey.values
                                                .firstOrNull { it.packageName == sc.packageName }?.icon
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomePinnedShortcut(
                                                        itemId = item.id,
                                                        shortcutId = sc.id,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = false,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onLaunchPinnedShortcut(sc)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    PinnedShortcutIcon(
                                                        shortcut = sc,
                                                        icon = shortcutIcons[sc.id],
                                                        parentAppIcon = parentIcon,
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(sc.label, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }

                                    is HomeItem.ContactRef -> {
                                        val contact = state.cachedContacts[item.lookupKey]
                                        if (contact != null) {
                                            Box(
                                                modifier = itemModifier,
                                                contentAlignment = Alignment.Center
                                            ) {
                                                DraggableHomeTile(
                                                    payload = DragPayload.HomeContact(
                                                        itemId = item.id,
                                                        lookupKey = contact.lookupKey,
                                                        sourcePageIndex = pageIndex
                                                    ),
                                                    boundsKey = "$pageIndex:${item.id}",
                                                    isBeingDragged = draggedHomeItemId == item.id,
                                                    isMergeHighlighted = false,
                                                    tilePadding = tilePadding,
                                                    onBoundsChanged = { rect ->
                                                        onRegisterTileBounds(pageIndex, item.id, rect)
                                                    },
                                                    onDisposeBounds = {
                                                        onUnregisterTileBounds(pageIndex, item.id)
                                                    },
                                                    onClick = {
                                                        if (resizingWidgetId != null) {
                                                            onFinishResizeWidget()
                                                        } else {
                                                            onOpenContact(contact)
                                                        }
                                                    },
                                                    onStartDrag = onStartHomeDrag,
                                                    onDragDelta = onHomeDragDelta,
                                                    onEndDrag = onEndHomeDrag,
                                                    onCancelDrag = onCancelHomeDrag
                                                ) {
                                                    ContactAvatarIcon(
                                                        displayName = contact.displayName,
                                                        photo = cachedContactPhotos[contact.lookupKey],
                                                        size = adaptiveIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(tileLabelGap))
                                                    GridTileLabel(contact.displayName, onWallpaper = true)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    }
                }
            }

            // Optional multi-page dot indicator (completely hidden & reclaimed when toggled off)
            if (state.settings.showPageIndicator && state.pages.size > 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(state.pages.size) { index ->
                            val active = pagerState.currentPage == index
                            val isPrimary = index == state.safePrimaryPageIndex
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(
                                        width = if (isPrimary) (if (active) 14.dp else 10.dp) else (if (active) 8.dp else 6.dp),
                                        height = if (active) 8.dp else 6.dp
                                    )
                                    .clip(CircleShape)
                                    .background(if (active) palette.homeDotActive else palette.homeDotInactive)
                            )
                        }
                    }
                }
            }
        }

        val fabPosition = state.settings.floatingSearchButtonPosition
        if (
            fabPosition != FloatingSearchButtonPosition.OFF &&
            !isDragActive &&
            resizingWidgetId == null
        ) {
            val fabAlign = if (fabPosition == FloatingSearchButtonPosition.BOTTOM_LEFT) {
                Alignment.BottomStart
            } else {
                Alignment.BottomEnd
            }
            val fabBottomPad = if (state.settings.showPageIndicator && state.pages.size > 1) 34.dp else 18.dp
            Surface(
                modifier = Modifier
                    .align(fabAlign)
                    .padding(horizontal = 18.dp, vertical = fabBottomPad)
                    .size(54.dp),
                shape = CircleShape,
                color = palette.primaryContainer,
                shadowElevation = 10.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(1.25.dp, palette.primary.copy(alpha = 0.78f), CircleShape)
                        .clickable(onClick = onOpenSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = stringResource(R.string.search_apps_placeholder),
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}


@Composable
private fun DraggableHomeTile(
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
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var tileCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)
    val latestDispose by rememberUpdatedState(onDisposeBounds)

    DisposableEffect(boundsKey) {
        onDispose { latestDispose() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                tileCoords = coords
                rootPosition = coords.positionInRoot()
                onBoundsChanged(coords.boundsInRoot())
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
            .pointerInput(payload) {
                var movedDistance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = tileCoords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (rootPosition + localOffset)
                        latestStart(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        movedDistance += dragAmount.getDistance()
                        latestDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < 28f)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
    }
}
