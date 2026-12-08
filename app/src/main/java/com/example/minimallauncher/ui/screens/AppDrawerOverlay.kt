package com.example.minimallauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.ui.components.AppIconImage
import com.example.minimallauncher.ui.components.FolderPreviewIcon
import com.example.minimallauncher.ui.components.GridTileLabel
import com.example.minimallauncher.ui.components.PinnedShortcutIcon
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay

@Composable
fun AppDrawerOverlay(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    searchQuery: String,
    autoFocusSearch: Boolean,
    refreshKey: Int = 0,
    isDraggingOverHome: Boolean,
    isDraggingDrawerAppInDrawer: Boolean,
    draggedAppKey: String?,
    draggedShortcutId: String? = null,
    hoverTarget: HoverTarget?,
    onSearchAutoFocusConsumed: () -> Unit,
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit,
    onUnregisterDrawerBounds: (key: String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onAddDrawerShortcut: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onFolderClick: (LauncherFolder) -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            delay(80)
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
            onSearchAutoFocusConsumed()
        }
    }

    val drawerCols = state.settings.drawerColumns

    val hiddenInFolders = remember(state.drawerFolderIds, state.folders, state.settings.hideAppsInDrawerFolders) {
        state.appsHiddenInDrawer()
    }

    val nowMillis = remember(state.appUsageStats, refreshKey, searchQuery) {
        System.currentTimeMillis()
    }

    val mostUsedApps = remember(
        state.appUsageStats,
        state.settings.showMostUsedAppsInDrawer,
        appsByKey,
        drawerCols,
        searchQuery,
        nowMillis
    ) {
        if (!state.settings.showMostUsedAppsInDrawer || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            state.topMostUsedAppKeys(
                limit = drawerCols,
                availableAppKeys = appsByKey.keys,
                nowMillis = nowMillis
            ).mapNotNull { appsByKey[it] }
        }
    }

    val drawerFolders = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.showMostUsedFolderInDrawer,
        state.appUsageStats,
        appsByKey,
        searchQuery,
        nowMillis
    ) {
        val q = searchQuery.trim()
        buildList {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    if (q.isEmpty() || smart.name.contains(q, ignoreCase = true)) {
                        add(smart)
                    }
                }
            }
            state.drawerFolderIds
                .mapNotNull { state.folders[it] }
                .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                .forEach { add(it) }
        }
    }

    val drawerShortcuts = remember(state.drawerShortcutIds, state.pinnedShortcuts, searchQuery) {
        val q = searchQuery.trim()
        state.drawerShortcutIds
            .mapNotNull { state.pinnedShortcuts[it] }
            .filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }
    }

    val visibleApps = remember(allApps, hiddenInFolders, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allApps.filterNot { it.key in hiddenInFolders }
        } else {
            val starts = allApps.filter { it.label.startsWith(q, ignoreCase = true) }
            val contains = allApps.filter {
                !it.label.startsWith(q, ignoreCase = true) && it.label.contains(q, ignoreCase = true)
            }
            starts + contains
        }
    }

    val isAnyDragActive = isDraggingOverHome ||
        isDraggingDrawerAppInDrawer ||
        draggedAppKey != null ||
        draggedShortcutId != null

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
                            keyboardController?.hide()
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
                    keyboardController?.hide()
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
            .background(palette.drawerBackground)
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
                                        keyboardController?.hide()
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
                        .padding(top = 8.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.borderStrong)
                    )
                }

                if (isDraggingDrawerAppInDrawer) {
                    val isHoveringHomeStrip = hoverTarget == HoverTarget.TopHomeDropZone
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(if (isHoveringHomeStrip) palette.primary else palette.cardSurfaceElevated)
                            .border(
                                width = 1.5.dp,
                                color = if (isHoveringHomeStrip) palette.onPrimary else palette.primary.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(25.dp)
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = null,
                            tint = if (isHoveringHomeStrip) palette.onPrimary else palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Drag here to place on Home Screen",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isHoveringHomeStrip) palette.onPrimary else palette.textPrimary
                        )
                    }
                } else {
                    // Sleek pill-shaped glass Search Bar + circular 3-dot overflow button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        color = palette.textHint
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            val firstApp = visibleApps.firstOrNull()
                                            val firstShortcut = drawerShortcuts.firstOrNull()
                                            val firstFolder = drawerFolders.firstOrNull()
                                            when {
                                                firstApp != null -> {
                                                    keyboardController?.hide()
                                                    onLaunchApp(firstApp)
                                                }
                                                firstShortcut != null -> {
                                                    keyboardController?.hide()
                                                    onLaunchPinnedShortcut(firstShortcut)
                                                }
                                                firstFolder != null -> {
                                                    keyboardController?.hide()
                                                    onFolderClick(firstFolder)
                                                }
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { isSearchFocused = it.isFocused }
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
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
                                            contentDescription = stringResource(R.string.cancel),
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { overflowMenuExpanded = true },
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
                                    text = { Text(stringResource(R.string.add_shortcut)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_shortcut),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onAddDrawerShortcut()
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

                val hintText = if (searchQuery.isNotBlank() && visibleApps.isNotEmpty()) {
                    "Tap Search on keyboard to open ${visibleApps.first().label}"
                } else {
                    "Swipe down to close • Drag apps together for folders • Drag folders to Home to link"
                }
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (searchQuery.isNotBlank() && visibleApps.isNotEmpty()) palette.primary else palette.textHint,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
            }

            if (drawerFolders.isEmpty() && drawerShortcuts.isEmpty() && visibleApps.isEmpty()) {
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
                                            keyboardController?.hide()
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
                        color = palette.textMuted
                    )
                }
            } else {
                val drawerTilePadding = state.settings.iconTilePaddingDp.dp
                val drawerLabelGap = (drawerTilePadding * 0.6f + 3.dp).coerceIn(2.dp, 8.dp)
                val drawerHorizontalSpacing = (drawerTilePadding + 4.dp).coerceIn(2.dp, 18.dp)
                val iconShape = state.settings.iconShape
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val drawerColWidth = ((maxWidth - drawerHorizontalSpacing * (drawerCols - 1)) / drawerCols)
                        .coerceAtLeast(36.dp)
                    val maxSafeDrawerIconSize = (drawerColWidth - (drawerTilePadding * 2)).coerceAtLeast(28.dp)
                    val baseDrawerIconSize = if (drawerCols >= 6) 42.dp else if (drawerCols == 5) 48.dp else 54.dp
                    val drawerIconSize = (baseDrawerIconSize * (state.settings.iconSizePercent / 100f))
                        .coerceIn(28.dp, minOf(92.dp, maxSafeDrawerIconSize))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(drawerCols),
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(swipeDownToCloseConnection),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy((drawerTilePadding * 1.5f + 6.dp).coerceIn(4.dp, 26.dp)),
                        horizontalArrangement = Arrangement.spacedBy(drawerHorizontalSpacing)
                    ) {
                    if (mostUsedApps.isNotEmpty()) {
                        item(span = { GridItemSpan(drawerCols) }) {
                            Text(
                                text = "Most Used",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.tertiary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                            )
                        }

                        items(
                            items = mostUsedApps,
                            key = { "most_used_${it.key}" }
                        ) { app ->
                            DraggableDrawerTile(
                                payload = DragPayload.DrawerApp(app.key),
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = false,
                                tilePadding = drawerTilePadding,
                                boundsKey = "most_used:${app.key}",
                                onBoundsChanged = { rect ->
                                    onRegisterDrawerBounds("most_used:${app.key}", rect)
                                },
                                onDisposeBounds = {
                                    onUnregisterDrawerBounds("most_used:${app.key}")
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
                                AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape)
                                Spacer(modifier = Modifier.height(drawerLabelGap))
                                GridTileLabel(app.label)
                            }
                        }

                        item(span = { GridItemSpan(drawerCols) }) {
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }

                    if (drawerFolders.isNotEmpty()) {
                        item(span = { GridItemSpan(drawerCols) }) {
                            Text(
                                text = "Folders",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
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
                                tilePadding = drawerTilePadding,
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
                                    shortcutIcons = shortcutIcons
                                )
                                Spacer(modifier = Modifier.height(drawerLabelGap))
                                GridTileLabel(folder.name)
                            }
                        }

                    }

                    if (drawerShortcuts.isNotEmpty()) {
                        item(span = { GridItemSpan(drawerCols) }) {
                            Text(
                                text = "Shortcuts",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondary,
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    top = if (drawerFolders.isNotEmpty()) 6.dp else 0.dp,
                                    bottom = 2.dp
                                )
                            )
                        }

                        items(
                            items = drawerShortcuts,
                            key = { "shortcut_${it.id}" }
                        ) { sc ->
                            val parentIcon = appsByKey.values
                                .firstOrNull { it.packageName == sc.packageName }?.icon
                            DraggableDrawerTile(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                tilePadding = drawerTilePadding,
                                boundsKey = "shortcut:${sc.id}",
                                onBoundsChanged = { rect ->
                                    onRegisterDrawerBounds("shortcut:${sc.id}", rect)
                                },
                                onDisposeBounds = {
                                    onUnregisterDrawerBounds("shortcut:${sc.id}")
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
                                GridTileLabel(sc.label)
                            }
                        }
                    }

                    if ((drawerFolders.isNotEmpty() || drawerShortcuts.isNotEmpty()) && visibleApps.isNotEmpty()) {
                        item(span = { GridItemSpan(drawerCols) }) {
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                            )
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
                            tilePadding = drawerTilePadding,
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
                            AppIconImage(app = app, size = drawerIconSize, iconShape = iconShape)
                            Spacer(modifier = Modifier.height(drawerLabelGap))
                            GridTileLabel(app.label)
                        }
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
            .padding(tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
