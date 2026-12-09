package com.example.minimallauncher.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.MostUsedConfig
import com.example.minimallauncher.model.MostUsedEntry
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.RecentSearchConfig
import com.example.minimallauncher.model.RecentSearchItem
import com.example.minimallauncher.model.RecentSearchStyleOption
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

private sealed interface DrawerWidgetRecentItem {
    val rawItem: RecentSearchItem
    val itemId: String
    val label: String

    data class AppItem(override val rawItem: RecentSearchItem.App, val app: AppInfo) : DrawerWidgetRecentItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = app.label
    }

    data class ShortcutItem(override val rawItem: RecentSearchItem.Shortcut, val shortcut: PinnedShortcut) : DrawerWidgetRecentItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = shortcut.label
    }

    data class FolderItem(override val rawItem: RecentSearchItem.Folder, val folder: LauncherFolder) : DrawerWidgetRecentItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = folder.name
    }

    data class ContactItem(override val rawItem: RecentSearchItem.Contact, val contact: CachedContact) : DrawerWidgetRecentItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = contact.displayName
    }
}

private sealed interface DrawerWidgetTile {
    val stableKey: String
    val sortName: String

    data class FolderTile(val folder: LauncherFolder) : DrawerWidgetTile {
        override val stableKey: String get() = "dw_folder_${folder.id}"
        override val sortName: String get() = folder.name
    }

    data class AppTile(val app: AppInfo) : DrawerWidgetTile {
        override val stableKey: String get() = "dw_app_${app.key}"
        override val sortName: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : DrawerWidgetTile {
        override val stableKey: String get() = "dw_sc_${shortcut.id}"
        override val sortName: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : DrawerWidgetTile {
        override val stableKey: String get() = "dw_contact_${contact.lookupKey}"
        override val sortName: String get() = contact.displayName
    }
}

/**
 * Built-in Home Screen App Drawer widget.
 * Can be placed on any Home page, resized with 8 handles / nudge pills, moved across pages,
 * and toggled between Fixed (internally scrollable) and Auto (full inline expansion on vertical pages).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInAppDrawerCard(
    item: HomeItem.AppDrawerCard,
    pageIndex: Int,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    refreshKey: Int,
    isResizing: Boolean,
    isOnVerticalPage: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    removeOuterPadding: Boolean = false,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressApp: (AppInfo, Rect?) -> Unit,
    onLongPressFolder: (LauncherFolder, Rect?) -> Unit,
    onLongPressShortcut: (PinnedShortcut, Rect?) -> Unit,
    onLongPressContact: (CachedContact, Rect?) -> Unit,
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenSearch: () -> Unit,
    onCreateDrawerFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onToggleExpandHeight: () -> Unit,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeAppDrawerCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var barRootPos by remember { mutableStateOf(Offset.Zero) }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    val useExpandedLayout = item.expandHeight && isOnVerticalPage && !isResizing

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val headerBarRadius = (safeRadiusDp * 0.6f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = RoundedCornerShape(outerRadius)

    val drawerCols = state.settings.drawerColumns.coerceIn(
        HomeGridConfig.MIN_DRAWER_COLUMNS,
        HomeGridConfig.MAX_DRAWER_COLUMNS
    )
    val iconShape = state.settings.iconShape
    val iconScale = state.settings.iconSizePercent / 100f
    val tilePadding = state.settings.iconTilePaddingDp.dp
    val labelGap = (tilePadding * 0.6f + 2.dp).coerceIn(2.dp, 8.dp)
    val horizontalGap = (tilePadding * 1.4f + 2.dp).coerceIn(2.dp, 18.dp)
    val verticalGap = (tilePadding * 1.4f + 6.dp).coerceIn(4.dp, 22.dp)

    val nowMillis = remember(state.appUsageStats, refreshKey) {
        System.currentTimeMillis()
    }

    val recentItems = remember(
        state.recentSearchItems,
        state.settings.showRecentSearchesInDrawer,
        state.settings.recentSearchLimit,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        appsByKey,
        nowMillis
    ) {
        if (!state.settings.showRecentSearchesInDrawer) {
            emptyList()
        } else {
            val limit = state.settings.recentSearchLimit.coerceIn(
                RecentSearchConfig.MIN_LIMIT,
                RecentSearchConfig.MAX_LIMIT
            )
            state.recentSearchItems.mapNotNull { rec ->
                when (rec) {
                    is RecentSearchItem.App -> appsByKey[rec.appKey]?.let { DrawerWidgetRecentItem.AppItem(rec, it) }
                    is RecentSearchItem.Shortcut -> state.pinnedShortcuts[rec.shortcutId]?.let { DrawerWidgetRecentItem.ShortcutItem(rec, it) }
                    is RecentSearchItem.Folder -> state.resolveFolder(rec.folderId, appsByKey.keys, nowMillis)?.let { DrawerWidgetRecentItem.FolderItem(rec, it) }
                    is RecentSearchItem.Contact -> state.cachedContacts[rec.lookupKey]?.let { DrawerWidgetRecentItem.ContactItem(rec, it) }
                }
            }.take(limit)
        }
    }

    val mostUsedTiles = remember(
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        state.settings.showMostUsedAppsInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        appsByKey,
        drawerCols,
        nowMillis
    ) {
        if (!state.settings.showMostUsedAppsInDrawer) {
            emptyList()
        } else {
            val maxItems = drawerCols * MostUsedConfig.DRAWER_MAX_ROWS
            state.topMostUsedEntries(
                limit = maxItems,
                availableAppKeys = appsByKey.keys,
                nowMillis = nowMillis
            ).mapNotNull { entry ->
                when (entry) {
                    is MostUsedEntry.App -> appsByKey[entry.appKey]?.let { DrawerWidgetTile.AppTile(it) }
                    is MostUsedEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let { DrawerWidgetTile.ShortcutTile(it) }
                    is MostUsedEntry.Contact -> DrawerWidgetTile.ContactTile(entry.contact)
                }
            }
        }
    }

    val hiddenInFolders = remember(state.drawerFolderIds, state.folders, state.settings.hideAppsInDrawerFolders) {
        state.appsHiddenInDrawer()
    }

    val drawerTiles = remember(
        allApps,
        appsByKey,
        hiddenInFolders,
        state.drawerFolderIds,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        state.settings.showMostUsedFolderInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedFolderLimit,
        state.appUsageStats,
        nowMillis
    ) {
        val folders = buildList<DrawerWidgetTile> {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    add(DrawerWidgetTile.FolderTile(smart))
                }
            }
            state.drawerFolderIds
                .mapNotNull { state.folders[it] }
                .forEach { add(DrawerWidgetTile.FolderTile(it)) }
        }
        val items = buildList<DrawerWidgetTile> {
            state.drawerShortcutIds
                .mapNotNull { state.pinnedShortcuts[it] }
                .forEach { add(DrawerWidgetTile.ShortcutTile(it)) }
            state.drawerContactLookupKeys
                .mapNotNull { state.cachedContacts[it] }
                .forEach { add(DrawerWidgetTile.ContactTile(it)) }
            allApps
                .filterNot { it.key in hiddenInFolders }
                .forEach { add(DrawerWidgetTile.AppTile(it)) }
        }.sortedBy { it.sortName.lowercase() }

        folders + items
    }

    val recentRadiusDp = state.settings.recentSearchCornerRadiusDp.coerceIn(
        RecentSearchConfig.MIN_CORNER_RADIUS_DP,
        RecentSearchConfig.MAX_CORNER_RADIUS_DP
    ).dp
    val recentShape = RoundedCornerShape(recentRadiusDp)

    Box(modifier = if (useExpandedLayout) modifier.fillMaxWidth() else modifier.fillMaxSize()) {
        Column(
            modifier = (if (useExpandedLayout) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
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
                    top = if (isResizing) 10.dp else 8.dp,
                    bottom = if (isResizing) 10.dp else 8.dp
                )
        ) {
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { barRootPos = it.positionInRoot() }
                        .clip(RoundedCornerShape(headerBarRadius))
                        .background(palette.cardSurfaceElevated)
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val cur = latestItem
                                    latestStartDrag(
                                        DragPayload.HomeAppDrawerCard(
                                            itemId = cur.id,
                                            colSpan = cur.colSpan,
                                            rowSpan = cur.rowSpan,
                                            sourcePageIndex = latestPage
                                        ),
                                        barRootPos + localOffset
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
                        if (isOnVerticalPage) {
                            SubGridNudgePill(
                                label = if (item.expandHeight) "Auto" else "Fixed",
                                highlighted = item.expandHeight,
                                onClick = onToggleExpandHeight
                            )
                        }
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
                // Compact header bar (long-press anywhere on header to resize / move / remove widget)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(headerBarRadius))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressCard()
                            }
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "App Drawer",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = "Search apps",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCreateDrawerFolder, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder_add),
                                contentDescription = "New folder",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = "Launcher settings",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            BoxWithConstraints(
                modifier = if (useExpandedLayout) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                }
            ) {
                val effectiveCols = when {
                    maxWidth < 210.dp -> minOf(drawerCols, 2)
                    maxWidth < 280.dp -> minOf(drawerCols, 3)
                    else -> drawerCols
                }.coerceAtLeast(2)
                val tileCellWidth = ((maxWidth - horizontalGap * (effectiveCols - 1)) / effectiveCols).coerceAtLeast(44.dp)
                val baseIcon = (tileCellWidth * 0.62f).coerceIn(32.dp, 54.dp)
                val maxSafeIcon = (tileCellWidth - (tilePadding * 2)).coerceAtLeast(24.dp)
                val iconSize = (baseIcon * iconScale).coerceIn(26.dp, minOf(96.dp, maxSafeIcon))

                if (useExpandedLayout) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(verticalGap)
                    ) {
                        if (recentItems.isNotEmpty()) {
                            DrawerWidgetRecentHeader(
                                recentShape = recentShape,
                                onClear = onClearRecentSearches,
                                onLongPress = onLongPressCard
                            )
                            if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                                recentItems.chunked(effectiveCols).forEach { rowRecents ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(horizontalGap)
                                    ) {
                                        rowRecents.forEach { recent ->
                                            key("dw_rec_g_${recent.itemId}") {
                                                DrawerWidgetRecentGridTile(
                                                    recent = recent,
                                                    recentShape = recentShape,
                                                    tilePadding = tilePadding,
                                                    iconSize = iconSize,
                                                    labelGap = labelGap,
                                                    state = state,
                                                    appsByKey = appsByKey,
                                                    shortcutIcons = shortcutIcons,
                                                    cachedContactPhotos = cachedContactPhotos,
                                                    onLaunchApp = onLaunchApp,
                                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                                    onOpenContact = onOpenContact,
                                                    onFolderClick = onFolderClick,
                                                    onLongPressRecent = onLongPressRecentSearchItem,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        repeat(effectiveCols - rowRecents.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                DrawerWidgetRecentChipsRow(
                                    recentItems = recentItems,
                                    recentShape = recentShape,
                                    state = state,
                                    appsByKey = appsByKey,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onFolderClick = onFolderClick,
                                    onLongPressRecent = onLongPressRecentSearchItem
                                )
                            }
                            HorizontalDivider(color = palette.divider)
                        }

                        if (mostUsedTiles.isNotEmpty()) {
                            Text(
                                text = "Most Used",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.tertiary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            mostUsedTiles.chunked(effectiveCols).forEach { rowTiles ->
                                DrawerWidgetTileRow(
                                    rowTiles = rowTiles,
                                    columns = effectiveCols,
                                    horizontalGap = horizontalGap,
                                    tilePadding = tilePadding,
                                    iconSize = iconSize,
                                    labelGap = labelGap,
                                    state = state,
                                    appsByKey = appsByKey,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    keyPrefix = "dw_exp_mu_",
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onFolderClick = onFolderClick,
                                    onLongPressApp = onLongPressApp,
                                    onLongPressFolder = onLongPressFolder,
                                    onLongPressShortcut = onLongPressShortcut,
                                    onLongPressContact = onLongPressContact
                                )
                            }
                            HorizontalDivider(color = palette.divider)
                        }

                        drawerTiles.chunked(effectiveCols).forEach { rowTiles ->
                            DrawerWidgetTileRow(
                                rowTiles = rowTiles,
                                columns = effectiveCols,
                                horizontalGap = horizontalGap,
                                tilePadding = tilePadding,
                                iconSize = iconSize,
                                labelGap = labelGap,
                                state = state,
                                appsByKey = appsByKey,
                                shortcutIcons = shortcutIcons,
                                cachedContactPhotos = cachedContactPhotos,
                                keyPrefix = "dw_exp_all_",
                                onLaunchApp = onLaunchApp,
                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                onOpenContact = onOpenContact,
                                onFolderClick = onFolderClick,
                                onLongPressApp = onLongPressApp,
                                onLongPressFolder = onLongPressFolder,
                                onLongPressShortcut = onLongPressShortcut,
                                onLongPressContact = onLongPressContact
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(effectiveCols),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(verticalGap),
                        horizontalArrangement = Arrangement.spacedBy(horizontalGap)
                    ) {
                        if (recentItems.isNotEmpty()) {
                            item(span = { GridItemSpan(effectiveCols) }, key = "dw_hdr_recent") {
                                DrawerWidgetRecentHeader(
                                    recentShape = recentShape,
                                    onClear = onClearRecentSearches,
                                    onLongPress = onLongPressCard
                                )
                            }
                            if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                                gridItems(
                                    items = recentItems,
                                    key = { "dw_rec_${it.itemId}" }
                                ) { recent ->
                                    DrawerWidgetRecentGridTile(
                                        recent = recent,
                                        recentShape = recentShape,
                                        tilePadding = tilePadding,
                                        iconSize = iconSize,
                                        labelGap = labelGap,
                                        state = state,
                                        appsByKey = appsByKey,
                                        shortcutIcons = shortcutIcons,
                                        cachedContactPhotos = cachedContactPhotos,
                                        onLaunchApp = onLaunchApp,
                                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                        onOpenContact = onOpenContact,
                                        onFolderClick = onFolderClick,
                                        onLongPressRecent = onLongPressRecentSearchItem
                                    )
                                }
                            } else {
                                item(span = { GridItemSpan(effectiveCols) }, key = "dw_rec_chips") {
                                    DrawerWidgetRecentChipsRow(
                                        recentItems = recentItems,
                                        recentShape = recentShape,
                                        state = state,
                                        appsByKey = appsByKey,
                                        shortcutIcons = shortcutIcons,
                                        cachedContactPhotos = cachedContactPhotos,
                                        onLaunchApp = onLaunchApp,
                                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                        onOpenContact = onOpenContact,
                                        onFolderClick = onFolderClick,
                                        onLongPressRecent = onLongPressRecentSearchItem
                                    )
                                }
                            }
                            item(span = { GridItemSpan(effectiveCols) }, key = "dw_div_recent") {
                                HorizontalDivider(color = palette.divider)
                            }
                        }

                        if (mostUsedTiles.isNotEmpty()) {
                            item(span = { GridItemSpan(effectiveCols) }, key = "dw_hdr_mu") {
                                Text(
                                    text = "Most Used",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.tertiary,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            gridItems(
                                items = mostUsedTiles,
                                key = { "dw_mu_${it.stableKey}" }
                            ) { tile ->
                                DrawerWidgetSingleTile(
                                    tile = tile,
                                    tilePadding = tilePadding,
                                    iconSize = iconSize,
                                    labelGap = labelGap,
                                    state = state,
                                    appsByKey = appsByKey,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onFolderClick = onFolderClick,
                                    onLongPressApp = onLongPressApp,
                                    onLongPressFolder = onLongPressFolder,
                                    onLongPressShortcut = onLongPressShortcut,
                                    onLongPressContact = onLongPressContact
                                )
                            }
                            item(span = { GridItemSpan(effectiveCols) }, key = "dw_div_mu") {
                                HorizontalDivider(color = palette.divider)
                            }
                        }

                        gridItems(
                            items = drawerTiles,
                            key = { "dw_all_${it.stableKey}" }
                        ) { tile ->
                            DrawerWidgetSingleTile(
                                tile = tile,
                                tilePadding = tilePadding,
                                iconSize = iconSize,
                                labelGap = labelGap,
                                state = state,
                                appsByKey = appsByKey,
                                shortcutIcons = shortcutIcons,
                                cachedContactPhotos = cachedContactPhotos,
                                onLaunchApp = onLaunchApp,
                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                onOpenContact = onOpenContact,
                                onFolderClick = onFolderClick,
                                onLongPressApp = onLongPressApp,
                                onLongPressFolder = onLongPressFolder,
                                onLongPressShortcut = onLongPressShortcut,
                                onLongPressContact = onLongPressContact
                            )
                        }
                    }
                }
            }
        }

        if (isResizing) {
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 4,
                minRowSpan = 4,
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
private fun DrawerWidgetRecentHeader(
    recentShape: RoundedCornerShape,
    onClear: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Recently Searched",
            style = MaterialTheme.typography.labelMedium,
            color = palette.primary
        )
        Text(
            text = "Clear",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier
                .clip(recentShape)
                .clickable(onClick = onClear)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerWidgetRecentGridTile(
    recent: DrawerWidgetRecentItem,
    recentShape: RoundedCornerShape,
    tilePadding: Dp,
    iconSize: Dp,
    labelGap: Dp,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressRecent: (RecentSearchItem, Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val iconShape = state.settings.iconShape
    var tileRect by remember(recent.itemId) { mutableStateOf<Rect?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { tileRect = it.boundsInRoot() }
            .clip(recentShape)
            .combinedClickable(
                onClick = {
                    when (recent) {
                        is DrawerWidgetRecentItem.AppItem -> onLaunchApp(recent.app)
                        is DrawerWidgetRecentItem.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                        is DrawerWidgetRecentItem.FolderItem -> onFolderClick(recent.folder, tileRect)
                        is DrawerWidgetRecentItem.ContactItem -> onOpenContact(recent.contact)
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPressRecent(recent.rawItem, tileRect)
                }
            )
            .padding(horizontal = 2.dp, vertical = tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (recent) {
            is DrawerWidgetRecentItem.AppItem -> AppIconImage(
                app = recent.app,
                size = iconSize,
                iconShape = iconShape
            )
            is DrawerWidgetRecentItem.ShortcutItem -> {
                val parentIcon = appsByKey.values.firstOrNull { it.packageName == recent.shortcut.packageName }?.icon
                PinnedShortcutIcon(
                    shortcut = recent.shortcut,
                    icon = shortcutIcons[recent.shortcut.id],
                    parentAppIcon = parentIcon,
                    size = iconSize,
                    iconShape = iconShape
                )
            }
            is DrawerWidgetRecentItem.FolderItem -> FolderPreviewIcon(
                folder = recent.folder,
                appsByKey = appsByKey,
                isLinked = state.isFolderLinked(recent.folder.id),
                size = iconSize,
                iconShape = iconShape,
                pinnedShortcuts = state.pinnedShortcuts,
                shortcutIcons = shortcutIcons,
                cachedContacts = state.cachedContacts,
                cachedContactPhotos = cachedContactPhotos
            )
            is DrawerWidgetRecentItem.ContactItem -> ContactAvatarIcon(
                displayName = recent.contact.displayName,
                photo = cachedContactPhotos[recent.contact.lookupKey],
                size = iconSize,
                iconShape = iconShape
            )
        }
        Spacer(modifier = Modifier.height(labelGap))
        GridTileLabel(recent.label)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerWidgetRecentChipsRow(
    recentItems: List<DrawerWidgetRecentItem>,
    recentShape: RoundedCornerShape,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressRecent: (RecentSearchItem, Rect?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val iconShape = state.settings.iconShape

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        lazyRowItems(
            items = recentItems,
            key = { "dw_chip_${it.itemId}" }
        ) { recent ->
            var chipRect by remember(recent.itemId) { mutableStateOf<Rect?>(null) }
            Row(
                modifier = Modifier
                    .onGloballyPositioned { chipRect = it.boundsInRoot() }
                    .clip(recentShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, recentShape)
                    .combinedClickable(
                        onClick = {
                            when (recent) {
                                is DrawerWidgetRecentItem.AppItem -> onLaunchApp(recent.app)
                                is DrawerWidgetRecentItem.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                is DrawerWidgetRecentItem.FolderItem -> onFolderClick(recent.folder, chipRect)
                                is DrawerWidgetRecentItem.ContactItem -> onOpenContact(recent.contact)
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressRecent(recent.rawItem, chipRect)
                        }
                    )
                    .padding(start = 7.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (recent) {
                    is DrawerWidgetRecentItem.AppItem -> AppIconImage(
                        app = recent.app,
                        size = 24.dp,
                        iconShape = iconShape
                    )
                    is DrawerWidgetRecentItem.ShortcutItem -> {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == recent.shortcut.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = recent.shortcut,
                            icon = shortcutIcons[recent.shortcut.id],
                            parentAppIcon = parentIcon,
                            size = 24.dp,
                            iconShape = iconShape
                        )
                    }
                    is DrawerWidgetRecentItem.FolderItem -> FolderPreviewIcon(
                        folder = recent.folder,
                        appsByKey = appsByKey,
                        isLinked = state.isFolderLinked(recent.folder.id),
                        size = 24.dp,
                        iconShape = iconShape,
                        pinnedShortcuts = state.pinnedShortcuts,
                        shortcutIcons = shortcutIcons,
                        cachedContacts = state.cachedContacts,
                        cachedContactPhotos = cachedContactPhotos
                    )
                    is DrawerWidgetRecentItem.ContactItem -> ContactAvatarIcon(
                        displayName = recent.contact.displayName,
                        photo = cachedContactPhotos[recent.contact.lookupKey],
                        size = 24.dp,
                        iconShape = iconShape,
                        showBadge = false
                    )
                }
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = recent.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DrawerWidgetTileRow(
    rowTiles: List<DrawerWidgetTile>,
    columns: Int,
    horizontalGap: Dp,
    tilePadding: Dp,
    iconSize: Dp,
    labelGap: Dp,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    keyPrefix: String,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressApp: (AppInfo, Rect?) -> Unit,
    onLongPressFolder: (LauncherFolder, Rect?) -> Unit,
    onLongPressShortcut: (PinnedShortcut, Rect?) -> Unit,
    onLongPressContact: (CachedContact, Rect?) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap)
    ) {
        rowTiles.forEach { tile ->
            key("$keyPrefix${tile.stableKey}") {
                DrawerWidgetSingleTile(
                    tile = tile,
                    tilePadding = tilePadding,
                    iconSize = iconSize,
                    labelGap = labelGap,
                    state = state,
                    appsByKey = appsByKey,
                    shortcutIcons = shortcutIcons,
                    cachedContactPhotos = cachedContactPhotos,
                    onLaunchApp = onLaunchApp,
                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                    onOpenContact = onOpenContact,
                    onFolderClick = onFolderClick,
                    onLongPressApp = onLongPressApp,
                    onLongPressFolder = onLongPressFolder,
                    onLongPressShortcut = onLongPressShortcut,
                    onLongPressContact = onLongPressContact,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        repeat(columns - rowTiles.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerWidgetSingleTile(
    tile: DrawerWidgetTile,
    tilePadding: Dp,
    iconSize: Dp,
    labelGap: Dp,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onFolderClick: (LauncherFolder, Rect?) -> Unit,
    onLongPressApp: (AppInfo, Rect?) -> Unit,
    onLongPressFolder: (LauncherFolder, Rect?) -> Unit,
    onLongPressShortcut: (PinnedShortcut, Rect?) -> Unit,
    onLongPressContact: (CachedContact, Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val iconShape = state.settings.iconShape
    var tileRect by remember(tile.stableKey) { mutableStateOf<Rect?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { tileRect = it.boundsInRoot() }
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {
                    when (tile) {
                        is DrawerWidgetTile.FolderTile -> onFolderClick(tile.folder, tileRect)
                        is DrawerWidgetTile.AppTile -> onLaunchApp(tile.app)
                        is DrawerWidgetTile.ShortcutTile -> onLaunchPinnedShortcut(tile.shortcut)
                        is DrawerWidgetTile.ContactTile -> onOpenContact(tile.contact)
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    when (tile) {
                        is DrawerWidgetTile.FolderTile -> onLongPressFolder(tile.folder, tileRect)
                        is DrawerWidgetTile.AppTile -> onLongPressApp(tile.app, tileRect)
                        is DrawerWidgetTile.ShortcutTile -> onLongPressShortcut(tile.shortcut, tileRect)
                        is DrawerWidgetTile.ContactTile -> onLongPressContact(tile.contact, tileRect)
                    }
                }
            )
            .padding(horizontal = 2.dp, vertical = tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (tile) {
            is DrawerWidgetTile.FolderTile -> {
                FolderPreviewIcon(
                    folder = tile.folder,
                    appsByKey = appsByKey,
                    isLinked = state.isFolderLinked(tile.folder.id),
                    size = iconSize,
                    iconShape = iconShape,
                    pinnedShortcuts = state.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = state.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos
                )
                Spacer(modifier = Modifier.height(labelGap))
                GridTileLabel(tile.folder.name)
            }
            is DrawerWidgetTile.AppTile -> {
                AppIconImage(
                    app = tile.app,
                    size = iconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(labelGap))
                GridTileLabel(tile.app.label)
            }
            is DrawerWidgetTile.ShortcutTile -> {
                val parentIcon = appsByKey.values.firstOrNull { it.packageName == tile.shortcut.packageName }?.icon
                PinnedShortcutIcon(
                    shortcut = tile.shortcut,
                    icon = shortcutIcons[tile.shortcut.id],
                    parentAppIcon = parentIcon,
                    size = iconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(labelGap))
                GridTileLabel(tile.shortcut.label)
            }
            is DrawerWidgetTile.ContactTile -> {
                ContactAvatarIcon(
                    displayName = tile.contact.displayName,
                    photo = cachedContactPhotos[tile.contact.lookupKey],
                    size = iconSize,
                    iconShape = iconShape
                )
                Spacer(modifier = Modifier.height(labelGap))
                GridTileLabel(tile.contact.displayName)
            }
        }
    }
}
