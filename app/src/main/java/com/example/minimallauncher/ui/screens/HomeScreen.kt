package com.example.minimallauncher.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.ClockHeader
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel
import com.example.minimallauncher.ui.components.WidgetHostCard
import com.example.minimallauncher.widget.LauncherAppWidgetHost

@Composable
fun HomeScreen(
    state: LauncherState,
    pagerState: PagerState,
    appsByKey: Map<String, AppInfo>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    resizingWidgetId: String?,
    draggedHomeItemId: String?,
    hoverTarget: HoverTarget?,
    isDropTargetActive: Boolean,
    isDragActive: Boolean,
    onRegisterTileBounds: (pageIndex: Int, itemId: String, rect: Rect) -> Unit,
    onUnregisterTileBounds: (pageIndex: Int, itemId: String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onLongPressClock: () -> Unit,
    onOpenDrawer: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartHomeDrag: (DragPayload, Offset) -> Unit,
    onHomeDragDelta: (Offset) -> Unit,
    onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelHomeDrag: () -> Unit,
    onLongPressWidget: (String) -> Unit,
    onFinishResizeWidget: () -> Unit,
    onSetWidgetHeight: (String, Int) -> Unit,
    onResizeWidgetDelta: (String, Int) -> Unit,
    onMoveWidgetOrder: (String, Int) -> Unit,
    onRequestMoveWidgetPage: (String) -> Unit,
    onRemoveHomeItem: (String) -> Unit
) {
    // Open app drawer when user swipes up past the bottom of a Home page
    val swipeUpConnection = remember(onOpenDrawer, isDragActive, resizingWidgetId) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!isDragActive && resizingWidgetId == null && source == NestedScrollSource.UserInput && available.y < -48f) {
                    onOpenDrawer()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!isDragActive && resizingWidgetId == null && available.y < -700f) {
                    onOpenDrawer()
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x46000000))
            .then(
                if (isDropTargetActive) {
                    Modifier.border(
                        width = 3.dp,
                        color = Color(0xBB93C5FD),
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
        Column(modifier = Modifier.fillMaxSize()) {
            // Multi-page HorizontalPager for Home Screen
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isDragActive && resizingWidgetId == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = state.pages.getOrNull(pageIndex) ?: return@HorizontalPager
                val widgets = remember(page.items) {
                    page.items.filterIsInstance<HomeItem.Widget>()
                }
                val gridItems = remember(page.items) {
                    page.items.filterNot { it is HomeItem.Widget }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .nestedScroll(swipeUpConnection)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Optional Clock & Date header on page 1 (long-press to hide, or toggle in Settings)
                    if (pageIndex == 0 && state.settings.showClockAndDate) {
                        ClockHeader(onLongClick = onLongPressClock)
                    }

                    // Widgets hosted on this page
                    widgets.forEach { widgetItem ->
                        key(widgetItem.id) {
                            WidgetHostCard(
                                widgetItem = widgetItem,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                isResizing = resizingWidgetId == widgetItem.id,
                                pageCount = state.pages.size,
                                onLongPressWidget = { onLongPressWidget(widgetItem.id) },
                                onFinishResize = onFinishResizeWidget,
                                onSetHeightDp = { h -> onSetWidgetHeight(widgetItem.id, h) },
                                onResizeDeltaDp = { d -> onResizeWidgetDelta(widgetItem.id, d) },
                                onMoveUp = { onMoveWidgetOrder(widgetItem.id, -1) },
                                onMoveDown = { onMoveWidgetOrder(widgetItem.id, +1) },
                                onMovePageClick = { onRequestMoveWidgetPage(widgetItem.id) },
                                onRemove = { onRemoveHomeItem(widgetItem.id) }
                            )
                        }
                    }

                    // 4-column grid of pinned apps and folders on this page
                    if (gridItems.isNotEmpty()) {
                        val rows = remember(gridItems) { gridItems.chunked(4) }
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            when (item) {
                                                is HomeItem.AppShortcut -> {
                                                    val app = appsByKey[item.appKey]
                                                    if (app != null) {
                                                        val isHighlighted =
                                                            hoverTarget is HoverTarget.HomeApp && hoverTarget.itemId == item.id
                                                        DraggableHomeTile(
                                                            payload = DragPayload.HomeApp(
                                                                itemId = item.id,
                                                                appKey = item.appKey,
                                                                sourcePageIndex = pageIndex
                                                            ),
                                                            isBeingDragged = draggedHomeItemId == item.id,
                                                            isMergeHighlighted = isHighlighted,
                                                            boundsKey = "$pageIndex:${item.id}",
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
                                                            AppIconImage(app = app, size = 54.dp)
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            GridTileLabel(app.label)
                                                        }
                                                    }
                                                }
                                                is HomeItem.FolderRef -> {
                                                    val folder = state.folders[item.folderId]
                                                    if (folder != null) {
                                                        val isHighlighted =
                                                            hoverTarget is HoverTarget.HomeFolder && hoverTarget.itemId == item.id
                                                        DraggableHomeTile(
                                                            payload = DragPayload.HomeFolder(
                                                                itemId = item.id,
                                                                folderId = folder.id,
                                                                sourcePageIndex = pageIndex
                                                            ),
                                                            isBeingDragged = draggedHomeItemId == item.id,
                                                            isMergeHighlighted = isHighlighted,
                                                            boundsKey = "$pageIndex:${item.id}",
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
                                                                size = 54.dp
                                                            )
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            GridTileLabel(folder.name)
                                                        }
                                                    }
                                                }
                                                is HomeItem.Widget -> Unit
                                            }
                                        }
                                    }
                                    repeat(4 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else if (widgets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 80.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (pageIndex == 0) {
                                        "Long-press wallpaper for widgets, folders & settings"
                                    } else {
                                        "Page ${pageIndex + 1} is empty"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xDDFFFFFF),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Swipe up for App Drawer • Drag apps together to form folders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0x99FFFFFF),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Multi-page indicator dots
            if (state.pages.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(state.pages.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (active) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color(0x55FFFFFF))
                        )
                    }
                }
            }

            // Bottom App Drawer Dock Pill (tap or swipe up)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .pointerInput(onOpenDrawer) {
                        var accumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accumulated = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                accumulated += dragAmount
                                if (accumulated < -40f) {
                                    accumulated = 0f
                                    onOpenDrawer()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x88111827))
                        .border(1.dp, Color(0x3DFFFFFF), RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDrawer)
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_apps),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.apps_drawer_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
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
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    content: @Composable () -> Unit
) {
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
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
                rootPosition = coords.positionInRoot()
                onBoundsChanged(coords.boundsInRoot())
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(Color(0x446EE7B7))
                        .border(2.dp, Color(0xFF6EE7B7), RoundedCornerShape(16.dp))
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
                        latestStart(latestPayload, rootPosition + localOffset)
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
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
