package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

private class AppDrawerWidgetBarOffsetHolder {
    var rootPos: Offset = Offset.Zero
}

private class AppDrawerWidgetRectHolder {
    var rect: Rect? = null
}

/**
 * Resizable built-in Home Screen App Drawer widget (like the built-in Notification widget).
 * Displays a compact live search bar + scrollable Folders, Notified apps, Most Used, and Apps grid
 * directly on any Home page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInAppDrawerCard(
    item: HomeItem.AppDrawerWidget,
    pageIndex: Int,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifications: List<ActiveNotificationItem>,
    isResizing: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    removeOuterPadding: Boolean = false,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo, Rect?) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressFolder: (LauncherFolder, Rect?) -> Unit,
    onOpenFullDrawer: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeAppDrawerWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val barPosHolder = remember(item.id) { AppDrawerWidgetBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    var query by remember(item.id) { mutableStateOf("") }
    val isSearching = query.isNotBlank()

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerShape = RoundedCornerShape(safeRadiusDp.dp)
    val headerBarRadius = (safeRadiusDp * 0.6f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val searchBarShape = RoundedCornerShape((safeRadiusDp * 0.65f).roundToInt().coerceIn(8, 20).dp)

    val hiddenApps = remember(
        state.drawerFolderIds,
        state.folders,
        state.pages,
        state.settings.hideFolderAppsMode,
        state.settings.hideHomeAppsInDrawer
    ) {
        state.appsHiddenInDrawer()
    }
    val hideHiddenInHighlights = state.settings.hideFolderAppsInDrawerHighlights && hiddenApps.isNotEmpty()
    val nowMillis = remember(state.appUsageStats, notifications) { System.currentTimeMillis() }

    val drawerFolders = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.showMostUsedFolderInDrawer,
        state.appUsageStats,
        appsByKey,
        query,
        nowMillis
    ) {
        val q = query.trim()
        buildList {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    if (q.isEmpty() || smart.name.contains(q, ignoreCase = true)) add(smart)
                }
            }
            state.drawerFolderIds
                .mapNotNull { state.folders[it] }
                .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                .sortedBy { it.name.lowercase() }
                .forEach { add(it) }
        }
    }

    val notifiedApps = remember(
        state.settings.showNotificationBadges,
        notifications,
        allApps,
        isSearching
    ) {
        if (!state.settings.showNotificationBadges || isSearching || notifications.isEmpty()) {
            emptyList()
        } else {
            val latestByPkg = HashMap<String, Long>()
            notifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
        }
    }
    val notifiedKeys = remember(notifiedApps) { notifiedApps.mapTo(HashSet()) { it.key } }

    val mostUsedApps = remember(
        state.appUsageStats,
        state.settings.showMostUsedAppsInDrawer,
        state.settings.drawerColumns,
        hideHiddenInHighlights,
        hiddenApps,
        notifiedKeys,
        appsByKey,
        isSearching,
        nowMillis
    ) {
        if (!state.settings.showMostUsedAppsInDrawer || isSearching) {
            emptyList()
        } else {
            val maxItems = state.settings.drawerColumns * MostUsedConfig.DRAWER_MAX_ROWS
            val eligible = (if (hideHiddenInHighlights) appsByKey.keys - hiddenApps else appsByKey.keys) - notifiedKeys
            state.topMostUsedEntries(
                limit = maxItems,
                availableAppKeys = eligible,
                nowMillis = nowMillis,
                includeApps = true,
                includeShortcuts = false,
                includeContacts = false
            ).filterIsInstance<MostUsedEntry.App>()
                .mapNotNull { appsByKey[it.appKey] }
        }
    }
    val mostUsedKeys = remember(mostUsedApps) { mostUsedApps.mapTo(HashSet()) { it.key } }

    val gridApps = remember(allApps, hiddenApps, notifiedKeys, mostUsedKeys, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allApps
                .filterNot { it.key in hiddenApps || it.key in notifiedKeys || it.key in mostUsedKeys }
                .sortedBy { it.label.lowercase() }
        } else {
            allApps
                .mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }
                .sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    val iconShape = state.settings.iconShape
    val showSections = !isSearching && state.settings.showDrawerSections

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isResizing) 9.dp else if (removeOuterPadding) 0.dp else 4.dp)
                .clip(outerShape)
                .background(if (isResizing) palette.dialogSurface else palette.cardSurface)
                .border(
                    width = if (isResizing) 2.dp else 1.dp,
                    color = if (isResizing) palette.primary else palette.borderSubtle,
                    shape = outerShape
                )
                .padding(
                    start = if (isResizing) 10.dp else 8.dp,
                    end = if (isResizing) 10.dp else 8.dp,
                    top = if (isResizing) 11.dp else 8.dp,
                    bottom = if (isResizing) 10.dp else 8.dp
                )
        ) {
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { barPosHolder.rootPos = it.positionInRoot() }
                        .clip(RoundedCornerShape(headerBarRadius))
                        .background(palette.cardSurfaceElevated)
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val cur = latestItem
                                    latestStartDrag(
                                        DragPayload.HomeAppDrawerWidget(
                                            itemId = cur.id,
                                            colSpan = cur.colSpan,
                                            rowSpan = cur.rowSpan,
                                            sourcePageIndex = latestPage
                                        ),
                                        barPosHolder.rootPos + localOffset
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestDragDelta(dragAmount)
                                },
                                onDragEnd = { latestEndDrag() },
                                onDragCancel = { latestCancelDrag() }
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(item.colSpan - 1, item.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(item.colSpan + 1, item.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(item.colSpan, item.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(item.colSpan, item.rowSpan + 1) }
                        IconButton(onClick = onRemoveCard, modifier = Modifier.size(26.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove App Drawer widget",
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onFinishResize, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                // Compact inline search + expand-to-full-drawer header (long-press to resize/move)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(searchBarShape)
                        .background(palette.cardSurfaceElevated)
                        .border(0.75.dp, palette.borderSubtle, searchBarShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressCard()
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_apps),
                        contentDescription = "Open App Drawer",
                        tint = palette.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onOpenFullDrawer)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search apps…",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textHint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(palette.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val firstApp = gridApps.firstOrNull()
                                    val firstFolder = drawerFolders.firstOrNull()
                                    keyboardController?.hide()
                                    if (firstApp != null) {
                                        query = ""
                                        onLaunchApp(firstApp)
                                    } else if (firstFolder != null) {
                                        query = ""
                                        onFolderClick(firstFolder, null)
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search",
                                tint = palette.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onLongPressCard,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = "Resize or move widget",
                                tint = palette.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val maxFitCols = (maxWidth / 62.dp).toInt().coerceAtLeast(2)
                val cols = state.settings.drawerColumns.coerceIn(2, maxFitCols)
                val colWidth = (maxWidth - (6.dp * (cols - 1))) / cols
                val maxSafeIcon = (colWidth - 8.dp).coerceAtLeast(28.dp)
                val baseIcon = if (cols >= 5) 40.dp else 46.dp
                val iconSize = (baseIcon * (state.settings.iconSizePercent / 100f))
                    .coerceIn(28.dp, minOf(68.dp, maxSafeIcon))

                if (drawerFolders.isEmpty() && notifiedApps.isEmpty() && mostUsedApps.isEmpty() && gridApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(onClick = {}, onLongClick = onLongPressCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (drawerFolders.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(cols) }, key = "w_hdr_folders") {
                                    Text(
                                        text = "Folders",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primary
                                    )
                                }
                            }
                            items(drawerFolders, key = { "w_folder_${it.id}" }) { folder ->
                                val rectHolder = remember(folder.id) { AppDrawerWidgetRectHolder() }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                keyboardController?.hide()
                                                onFolderClick(folder, rectHolder.rect)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLongPressFolder(folder, rectHolder.rect)
                                            }
                                        )
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    FolderPreviewIcon(
                                        folder = folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(folder.id),
                                        size = iconSize,
                                        iconShape = iconShape,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        allFolders = state.folders,
                                        showNotificationBadge = true
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    GridTileLabel(folder.name)
                                }
                            }
                            if (showSections && (notifiedApps.isNotEmpty() || mostUsedApps.isNotEmpty() || gridApps.isNotEmpty())) {
                                item(span = { GridItemSpan(cols) }, key = "w_div_folders") {
                                    HorizontalDivider(color = palette.divider)
                                }
                            }
                        }

                        if (notifiedApps.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(cols) }, key = "w_hdr_notified") {
                                    Text(
                                        text = "Notifications",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.danger
                                    )
                                }
                            }
                            items(notifiedApps, key = { "w_notified_${it.key}" }) { app ->
                                AppDrawerWidgetAppTile(
                                    app = app,
                                    iconSize = iconSize,
                                    iconShape = iconShape,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { rect ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressApp(app, rect)
                                    }
                                )
                            }
                            if (showSections && (mostUsedApps.isNotEmpty() || gridApps.isNotEmpty())) {
                                item(span = { GridItemSpan(cols) }, key = "w_div_notified") {
                                    HorizontalDivider(color = palette.divider)
                                }
                            }
                        }

                        if (mostUsedApps.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(cols) }, key = "w_hdr_most_used") {
                                    Text(
                                        text = "Most Used",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.tertiary
                                    )
                                }
                            }
                            items(mostUsedApps, key = { "w_mu_${it.key}" }) { app ->
                                AppDrawerWidgetAppTile(
                                    app = app,
                                    iconSize = iconSize,
                                    iconShape = iconShape,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { rect ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressApp(app, rect)
                                    }
                                )
                            }
                            if (showSections && gridApps.isNotEmpty()) {
                                item(span = { GridItemSpan(cols) }, key = "w_div_most_used") {
                                    HorizontalDivider(color = palette.divider)
                                }
                            }
                        }

                        if (gridApps.isNotEmpty()) {
                            if (showSections) {
                                item(span = { GridItemSpan(cols) }, key = "w_hdr_all") {
                                    Text(
                                        text = if (mostUsedApps.isNotEmpty() || notifiedApps.isNotEmpty()) "Other Apps" else "All Apps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            items(gridApps, key = { "w_app_${it.key}" }) { app ->
                                AppDrawerWidgetAppTile(
                                    app = app,
                                    iconSize = iconSize,
                                    iconShape = iconShape,
                                    onClick = {
                                        keyboardController?.hide()
                                        query = ""
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { rect ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressApp(app, rect)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isResizing) {
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppDrawerWidgetAppTile(
    app: AppInfo,
    iconSize: androidx.compose.ui.unit.Dp,
    iconShape: com.anu.launcher.model.IconShapeOption,
    onClick: () -> Unit,
    onLongClick: (Rect?) -> Unit
) {
    val rectHolder = remember(app.key) { AppDrawerWidgetRectHolder() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onLongClick(rectHolder.rect) }
            )
            .padding(vertical = 3.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIconImage(
            app = app,
            size = iconSize,
            iconShape = iconShape,
            showNotificationBadge = true
        )
        Spacer(modifier = Modifier.height(3.dp))
        GridTileLabel(app.label)
    }
}
