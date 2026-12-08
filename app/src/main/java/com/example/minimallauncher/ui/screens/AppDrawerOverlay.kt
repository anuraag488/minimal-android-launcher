package com.example.minimallauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel

@Composable
fun AppDrawerOverlay(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    searchQuery: String,
    isDraggingOverHome: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    draggedAppKey: String?,
    hoverTarget: HoverTarget?,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    var overflowMenuExpanded by remember { mutableStateOf(false) }

    val hiddenInFolders = remember(state.drawerFolderIds, state.folders, state.settings.hideAppsInDrawerFolders) {
        state.appsHiddenInDrawer()
    }

    val drawerFolders = remember(state.drawerFolderIds, state.folders, searchQuery) {
        val q = searchQuery.trim()
        state.drawerFolderIds
            .mapNotNull { state.folders[it] }
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
    }

    val visibleApps = remember(allApps, hiddenInFolders, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allApps.filterNot { it.key in hiddenInFolders }
        } else {
            allApps.filter { it.label.contains(q, ignoreCase = true) }
        }
    }

    val isAnyDragActive = isDraggingOverHome || isDraggingDrawerAppInDrawer || draggedAppKey != null

    // Swipe down at the top of the app grid to close the drawer
    val swipeDownToCloseConnection = remember(onClose, isAnyDragActive) {
        var accumulatedDown = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isAnyDragActive) {
                    accumulatedDown = 0f
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f && consumed.y == 0f) {
                        accumulatedDown += available.y
                        if (accumulatedDown >= 120f) {
                            accumulatedDown = 0f
                            onClose()
                        }
                    } else if (available.y < 0f || consumed.y != 0f) {
                        accumulatedDown = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedDown = 0f
                if (!isAnyDragActive && available.y > 700f) {
                    onClose()
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isDraggingOverHome) 0f else 1f)
            .background(Color(0xEB0B1120))
            .systemBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Top handle & header (swiping down here also closes the drawer)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(onClose, isAnyDragActive) {
                        var pullDown = 0f
                        detectVerticalDragGestures(
                            onDragStart = { pullDown = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (isAnyDragActive) return@detectVerticalDragGestures
                                if (dragAmount > 0f) {
                                    pullDown += dragAmount
                                    if (pullDown >= 72f) {
                                        pullDown = 0f
                                        onClose()
                                    }
                                } else {
                                    pullDown = 0f
                                }
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x55FFFFFF))
                    )
                }

                if (isDraggingDrawerAppInDrawer) {
                    val isHoveringHomeStrip = hoverTarget == HoverTarget.TopHomeDropZone
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isHoveringHomeStrip) Color(0xCC2563EB) else Color(0x771F2937))
                            .border(
                                width = 1.5.dp,
                                color = if (isHoveringHomeStrip) Color.White else Color(0x8893C5FD),
                                shape = RoundedCornerShape(16.dp)
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Drag here to place on Home Screen",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                } else {
                    // Clean top bar: Search + single 3-dot overflow menu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_apps_placeholder),
                                    color = Color(0x99FFFFFF)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_search),
                                    contentDescription = null,
                                    tint = Color(0xCCFFFFFF)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close),
                                            contentDescription = stringResource(R.string.cancel),
                                            tint = Color(0xCCFFFFFF)
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0x661F2937),
                                unfocusedContainerColor = Color(0x441F2937),
                                focusedBorderColor = Color(0x9993C5FD),
                                unfocusedBorderColor = Color(0x33FFFFFF),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = Color.White
                            )
                        )

                        Box {
                            IconButton(
                                onClick = { overflowMenuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x551F2937))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_more_vert),
                                    contentDescription = stringResource(R.string.more_options),
                                    tint = Color.White
                                )
                            }

                            DropdownMenu(
                                expanded = overflowMenuExpanded,
                                onDismissRequest = { overflowMenuExpanded = false }
                            ) {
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
                                        overflowMenuExpanded = false
                                        onCreateDrawerFolder()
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
                                        overflowMenuExpanded = false
                                        onOpenSettings()
                                    }
                                )
                                HorizontalDivider(color = Color(0x22FFFFFF))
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
                                        overflowMenuExpanded = false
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
                                        overflowMenuExpanded = false
                                        onRestoreLayout()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Swipe down to close • Drag apps together for folders • Drag folders to Home to link",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0x99FFFFFF),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
            }

            if (drawerFolders.isEmpty() && visibleApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(onClose) {
                            var pullDown = 0f
                            detectVerticalDragGestures(
                                onDragStart = { pullDown = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0f) {
                                        pullDown += dragAmount
                                        if (pullDown >= 80f) {
                                            pullDown = 0f
                                            onClose()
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
                        color = Color(0xB3FFFFFF)
                    )
                }
            } else {
                val drawerCols = state.settings.drawerColumns
                val drawerIconSize = if (drawerCols >= 6) 40.dp else if (drawerCols == 5) 44.dp else 50.dp
                LazyVerticalGrid(
                    columns = GridCells.Fixed(drawerCols),
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(swipeDownToCloseConnection),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (drawerFolders.isNotEmpty()) {
                        item(span = { GridItemSpan(drawerCols) }) {
                            Text(
                                text = "Folders",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                            )
                        }

                        items(
                            items = drawerFolders,
                            key = { "folder_${it.id}" }
                        ) { folder ->
                            val isHighlighted =
                                hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id
                            DraggableDrawerTile(
                                payload = DragPayload.DrawerFolder(folder.id),
                                isBeingDragged = false,
                                isMergeHighlighted = isHighlighted,
                                boundsKey = "folder:${folder.id}",
                                onBoundsChanged = { rect ->
                                    onRegisterDrawerBounds("folder:${folder.id}", rect)
                                },
                                onDisposeBounds = {
                                    onUnregisterDrawerBounds("folder:${folder.id}")
                                },
                                onClick = { onFolderClick(folder) },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                FolderPreviewIcon(
                                    folder = folder,
                                    appsByKey = appsByKey,
                                    isLinked = state.isFolderLinked(folder.id),
                                    size = drawerIconSize
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                GridTileLabel(folder.name)
                            }
                        }

                        if (visibleApps.isNotEmpty()) {
                            item(span = { GridItemSpan(drawerCols) }) {
                                Text(
                                    text = "Apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xB3FFFFFF),
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }

                    items(
                        items = visibleApps,
                        key = { "app_${it.key}" }
                    ) { app ->
                        val isHighlighted =
                            hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerApp(app.key),
                            isBeingDragged = draggedAppKey == app.key,
                            isMergeHighlighted = isHighlighted,
                            boundsKey = "app:${app.key}",
                            onBoundsChanged = { rect ->
                                onRegisterDrawerBounds("app:${app.key}", rect)
                            },
                            onDisposeBounds = {
                                onUnregisterDrawerBounds("app:${app.key}")
                            },
                            onClick = { onLaunchApp(app) },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            AppIconImage(app = app, size = drawerIconSize)
                            Spacer(modifier = Modifier.height(6.dp))
                            GridTileLabel(app.label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableDrawerTile(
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
