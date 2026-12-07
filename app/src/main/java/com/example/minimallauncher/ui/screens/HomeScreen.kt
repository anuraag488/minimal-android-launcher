package com.example.minimallauncher.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.ClockHeader
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel
import com.example.minimallauncher.ui.components.WidgetHostCard
import com.example.minimallauncher.widget.LauncherAppWidgetHost

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    isEditMode: Boolean,
    isDropTargetActive: Boolean,
    onToggleEditMode: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onAddHomeFolderClick: () -> Unit,
    onOpenDrawer: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onAppLongClick: (HomeItem.AppShortcut, AppInfo) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onFolderLongClick: (LauncherFolder) -> Unit,
    onRemoveHomeItem: (String) -> Unit,
    onMoveWidget: (String, Int) -> Unit,
    onResizeWidget: (String, Int) -> Unit
) {
    val widgets = remember(state.homeItems) {
        state.homeItems.filterIsInstance<HomeItem.Widget>()
    }
    val gridItems = remember(state.homeItems) {
        state.homeItems.filterNot { it is HomeItem.Widget }
    }

    // Open app drawer when user swipes up past the bottom of the Home Screen
    val swipeUpConnection = remember(onOpenDrawer) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y < -48f) {
                    onOpenDrawer()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y < -700f) {
                    onOpenDrawer()
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x52000000))
            .then(
                if (isDropTargetActive) {
                    Modifier.border(
                        width = 3.dp,
                        color = Color(0xCC93C5FD),
                        shape = RoundedCornerShape(24.dp)
                    )
                } else {
                    Modifier
                }
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Header: Clock + quick actions (Add Widget, Add Folder, Edit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ClockHeader()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeActionChip(
                        iconRes = R.drawable.ic_widgets,
                        label = stringResource(R.string.add_widget),
                        highlighted = false,
                        onClick = onAddWidgetClick
                    )
                    HomeActionChip(
                        iconRes = R.drawable.ic_folder_add,
                        label = stringResource(R.string.add_folder),
                        highlighted = false,
                        onClick = onAddHomeFolderClick
                    )
                    HomeActionChip(
                        iconRes = if (isEditMode) R.drawable.ic_check else R.drawable.ic_edit,
                        label = if (isEditMode) {
                            stringResource(R.string.done)
                        } else {
                            stringResource(R.string.edit)
                        },
                        highlighted = isEditMode,
                        onClick = onToggleEditMode
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Home Canvas (Widgets + Pinned Apps & Linked/Home Folders)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(swipeUpConnection)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                widgets.forEach { widgetItem ->
                    key(widgetItem.id) {
                        WidgetHostCard(
                            widgetItem = widgetItem,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            isEditMode = isEditMode,
                            onMoveUp = { onMoveWidget(widgetItem.id, -1) },
                            onMoveDown = { onMoveWidget(widgetItem.id, +1) },
                            onDecreaseHeight = { onResizeWidget(widgetItem.id, -36) },
                            onIncreaseHeight = { onResizeWidget(widgetItem.id, +36) },
                            onRemove = { onRemoveHomeItem(widgetItem.id) }
                        )
                    }
                }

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
                                                    HomeAppTile(
                                                        app = app,
                                                        isEditMode = isEditMode,
                                                        onClick = { onLaunchApp(app) },
                                                        onLongClick = { onAppLongClick(item, app) },
                                                        onRemove = { onRemoveHomeItem(item.id) }
                                                    )
                                                }
                                            }
                                            is HomeItem.FolderRef -> {
                                                val folder = state.folders[item.folderId]
                                                if (folder != null) {
                                                    HomeFolderTile(
                                                        folder = folder,
                                                        appsByKey = appsByKey,
                                                        isLinked = state.isFolderLinked(folder.id),
                                                        isEditMode = isEditMode,
                                                        onClick = { onFolderClick(folder) },
                                                        onLongClick = { onFolderLongClick(folder) },
                                                        onRemove = { onRemoveHomeItem(item.id) }
                                                    )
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
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Swipe up for App Drawer",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xDDFFFFFF)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Drag any folder from the Drawer onto Home to keep them linked, or add widgets above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xAAFFFFFF),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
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
                        .background(Color(0x99111827))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDrawer)
                        .padding(horizontal = 22.dp, vertical = 11.dp),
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
private fun HomeActionChip(
    iconRes: Int,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) Color(0xCC2563EB) else Color(0x77111827))
            .border(
                width = 1.dp,
                color = if (highlighted) Color(0xFF93C5FD) else Color(0x33FFFFFF),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAppTile(
    app: AppInfo,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIconImage(app = app, size = 54.dp)
            Spacer(modifier = Modifier.height(6.dp))
            GridTileLabel(app.label)
        }

        if (isEditMode) {
            RemoveBadge(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeFolderTile(
    folder: LauncherFolder,
    appsByKey: Map<String, AppInfo>,
    isLinked: Boolean,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FolderPreviewIcon(
                folder = folder,
                appsByKey = appsByKey,
                isLinked = isLinked,
                size = 54.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            GridTileLabel(folder.name)
        }

        if (isEditMode) {
            RemoveBadge(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun RemoveBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xFFDC2626))
            .border(1.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = "Remove",
            tint = Color.White,
            modifier = Modifier.size(13.dp)
        )
    }
}
