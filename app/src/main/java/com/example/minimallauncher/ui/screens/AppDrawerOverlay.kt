package com.example.minimallauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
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
    isDraggingToHome: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    val drawerFolders = remember(state.drawerFolderIds, state.folders, searchQuery) {
        val q = searchQuery.trim()
        state.drawerFolderIds
            .mapNotNull { state.folders[it] }
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
    }

    val filteredApps = remember(allApps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps.filter { it.label.contains(q, ignoreCase = true) }
        }
    }

    // While actively dragging a folder/app to Home, fade the drawer away so the live Home Screen
    // appears directly beneath the user's finger for drop placement.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isDraggingToHome) 0f else 1f)
            .background(Color(0xEB0B1120))
            .systemBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Top bar: Search + Create Folder + Close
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

                IconButton(
                    onClick = onCreateDrawerFolder,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x661F2937))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder_add),
                        contentDescription = "New drawer folder",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x441F2937))
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close drawer",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Long-press & drag a folder or app to place on Home (folders stay linked)",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x99FFFFFF),
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (drawerFolders.isEmpty() && filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_apps_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xB3FFFFFF)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (drawerFolders.isNotEmpty()) {
                        item(span = { GridItemSpan(4) }) {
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
                            DraggableDrawerTile(
                                payload = DragPayload.DrawerFolder(folder.id),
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
                                    size = 54.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                GridTileLabel(folder.name)
                            }
                        }

                        item(span = { GridItemSpan(4) }) {
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xB3FFFFFF),
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                            )
                        }
                    }

                    items(
                        items = filteredApps,
                        key = { "app_${it.key}" }
                    ) { app ->
                        DraggableDrawerTile(
                            payload = DragPayload.DrawerApp(app.key),
                            onClick = { onLaunchApp(app) },
                            onStartDrag = onStartDrag,
                            onDragDelta = onDragDelta,
                            onEndDrag = onEndDrag,
                            onCancelDrag = onCancelDrag
                        ) {
                            AppIconImage(app = app, size = 50.dp)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                rootPosition = coords.positionInRoot()
            }
            .clip(RoundedCornerShape(16.dp))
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
                        latestEnd(movedDistance < 32f)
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
