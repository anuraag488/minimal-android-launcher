package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.CompactChipTrailingBadges
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.GridTileLabel
import com.anu.launcher.core.ui.LocalIconBadgeAppearance
import com.anu.launcher.core.ui.LocalIconLabelStyle
import com.anu.launcher.core.ui.LocalNotificationBadgesByPackage
import com.anu.launcher.core.ui.NotificationBadgeInfo
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.launcherLongPressDrag
import com.anu.launcher.feature.folder.AppLibraryFolderCard
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.feature.folder.LocalFolderPreviewConfig
import com.anu.launcher.core.ui.LocalIsCurrentHomePage
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.core.ui.guardHomeGesturesForScrollableWidget
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore


import com.anu.launcher.model.HomeScreenPlacedItems


import androidx.compose.runtime.Stable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.ItemsWidgetDefaults
import com.anu.launcher.model.ItemsWidgetHorizontalAlignment
import com.anu.launcher.model.ItemsWidgetSortMode
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.ItemsWidgetStyle
import com.anu.launcher.model.ItemsWidgetVerticalAlignment
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import com.anu.launcher.model.CompactChipMetrics
import com.anu.launcher.model.LauncherBuiltinShortcuts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderPreviewStyle
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import com.anu.launcher.model.DragPayload
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Stable
class BuiltinWidgetBridge(
    val launcherState: LauncherState = LauncherState(),
    val liveStateProvider: () -> LauncherState = { launcherState },
    val allApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    val shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    val cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    val notifiedAppKeys: List<String> = emptyList(),
    val homeScreenPlacedItems: HomeScreenPlacedItems = HomeScreenPlacedItems(),
    val onLaunchApp: (AppInfo) -> Unit = {},
    val onLaunchShortcut: (PinnedShortcut) -> Unit = {},
    val onOpenContact: (CachedContact) -> Unit = {},
    val onOpenFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onLongPressTile: (
        tile: ItemsWidgetTile,
        anchorRect: Rect?,
        folderId: String?
    ) -> Unit = { _, _, _ -> },
    val getHoveredFolderId: () -> String? = { null },
    val onRegisterFolderBounds: (key: String, folderId: String, rect: Rect) -> Unit = { _, _, _ -> },
    val onUnregisterFolderBounds: (key: String) -> Unit = {},
    val onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    val onEndDrag: ((wasShortLongPress: Boolean) -> Unit)? = null
) {
    fun longPressTile(
        tile: ItemsWidgetTile,
        anchorRect: Rect?,
        folderId: String? = null
    ) = onLongPressTile(tile, anchorRect, folderId)

    fun withLauncherState(nextState: LauncherState): BuiltinWidgetBridge = BuiltinWidgetBridge(
        launcherState = nextState,
        liveStateProvider = liveStateProvider,
        allApps = allApps,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        shortcutIcons = shortcutIcons,
        cachedContactPhotos = cachedContactPhotos,
        notifiedAppKeys = notifiedAppKeys,
        homeScreenPlacedItems = homeScreenPlacedItems,
        onLaunchApp = onLaunchApp,
        onLaunchShortcut = onLaunchShortcut,
        onOpenContact = onOpenContact,
        onOpenFolder = onOpenFolder,
        onLongPressTile = onLongPressTile,
        getHoveredFolderId = getHoveredFolderId,
        onRegisterFolderBounds = onRegisterFolderBounds,
        onUnregisterFolderBounds = onUnregisterFolderBounds,
        onStartDrag = onStartDrag,
        onEndDrag = onEndDrag
    )
}

val LocalBuiltinWidgetBridge = compositionLocalOf { BuiltinWidgetBridge() }

sealed interface ItemsWidgetTile {
    val uniqueKey: String
    val label: String

    data class AppTile(val app: AppInfo, val isPinned: Boolean) : ItemsWidgetTile {
        override val uniqueKey: String get() = "app:${app.key}"
        override val label: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut, val isPinned: Boolean) : ItemsWidgetTile {
        override val uniqueKey: String get() = "shortcut:${shortcut.id}"
        override val label: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact, val isPinned: Boolean = false) : ItemsWidgetTile {
        override val uniqueKey: String get() = "contact:${contact.lookupKey}"
        override val label: String get() = contact.displayName
    }

    data class FolderTile(val folder: LauncherFolder, val isLinked: Boolean) : ItemsWidgetTile {
        override val uniqueKey: String get() = "folder:${folder.id}"
        override val label: String get() = folder.name
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ItemsWidgetCard(
    container: ItemsWidgetConfig,
    bridge: BuiltinWidgetBridge,
    cardCornerRadius: Dp,
    cardId: String = "",
    onLongPressCard: () -> Unit,
    preResolvedItems: List<ItemsWidgetTile>? = null,
    fillContainerHeight: Boolean = false,
    hideWhenEmpty: Boolean = true,
    showBorder: Boolean = true
) {
    val palette = LocalLauncherPalette.current
    val baseState = bridge.launcherState
    val isLauncherStarted = LocalIsLauncherStarted.current
    val usesFrecency = container.sortMode == ItemsWidgetSortMode.FRECENCY ||
        (container.sortMode == ItemsWidgetSortMode.SOURCE_ORDER &&
            container.sourceSortModes.values.any { it == ItemsWidgetSortMode.FRECENCY })
    val hasManualUsageSmartFolder = ItemsWidgetSource.MANUAL in container.sources &&
        container.manualItemTokens.any { token ->
            val fid = token.removePrefix("folder:")
            token.startsWith("folder:") && (fid == SmartFolders.FREQUENT_ID || fid == SmartFolders.OTHER_APPS_ID)
        }
    val hasManualNotifSmartFolder = ItemsWidgetSource.MANUAL in container.sources &&
        container.manualItemTokens.any { token -> token == "folder:${SmartFolders.NOTIFICATIONS_ID}" }
    val excludedContainerConfigs = remember(container.excludedContainerIds, baseState.pages) {
        if (container.excludedContainerIds.isEmpty()) {
            emptyList()
        } else {
            val targetIds = container.excludedContainerIds.toSet()
            buildList {
                baseState.pages.forEach { page ->
                    page.items.forEach { item ->
                        val cfg = (item as? HomeItem.BuiltinWidget)
                            ?.takeIf { it.type == BuiltinWidgetType.ITEMS }
                            ?.itemsConfig
                        if (cfg != null && cfg.id in targetIds) {
                            add(cfg)
                        }
                    }
                }
            }
        }
    }
    val usesUsageStats = usesFrecency ||
        ItemsWidgetSource.FREQUENT in container.sources ||
        ItemsWidgetSource.FREQUENT in container.excludedSources ||
        ItemsWidgetSource.NEWLY_INSTALLED in container.sources ||
        (ItemsWidgetSource.FOLDERS in container.sources && container.includeSmartFolders &&
            (baseState.settings.showFrequentFolderInDrawer || baseState.settings.showOtherAppsFolderInDrawer)) ||
        (ItemsWidgetSource.FOLDERS in container.excludedSources &&
            (baseState.settings.showFrequentFolderInDrawer || baseState.settings.showOtherAppsFolderInDrawer)) ||
        ItemsWidgetSource.FOLDER_CONTENTS in container.sources ||
        hasManualUsageSmartFolder ||
        container.excludedContainerIds.isNotEmpty() ||
        container.sortMode == ItemsWidgetSortMode.MOST_RECENT ||
        container.sortMode == ItemsWidgetSortMode.MOST_USED ||
        container.sourceSortModes.values.any {
            it == ItemsWidgetSortMode.MOST_RECENT || it == ItemsWidgetSortMode.MOST_USED
        }
    val state = if (usesUsageStats) bridge.liveStateProvider() else baseState
    val resolveBridge = remember(bridge, state) {
        if (state === bridge.launcherState) bridge else bridge.withLauncherState(state)
    }
    val usesNotifications = usesFrecency ||
        ItemsWidgetSource.NOTIFICATIONS in container.sources ||
        ItemsWidgetSource.NOTIFICATIONS in container.excludedSources ||
        (ItemsWidgetSource.FOLDERS in container.sources && container.includeSmartFolders &&
            baseState.settings.showNotificationsFolderInDrawer) ||
        ItemsWidgetSource.FOLDERS in container.excludedSources ||
        (ItemsWidgetSource.FOLDER_CONTENTS in container.sources &&
            SmartFolders.NOTIFICATIONS_ID in container.sourceFolderIds) ||
        hasManualNotifSmartFolder ||
        excludedContainerConfigs.any { other ->
            ItemsWidgetSource.NOTIFICATIONS in other.sources ||
                ItemsWidgetSource.NOTIFICATIONS in other.excludedSources ||
                ItemsWidgetSource.FOLDERS in other.sources ||
                ItemsWidgetSource.FOLDERS in other.excludedSources ||
                (ItemsWidgetSource.FOLDER_CONTENTS in other.sources &&
                    SmartFolders.NOTIFICATIONS_ID in other.sourceFolderIds) ||
                (ItemsWidgetSource.MANUAL in other.sources &&
                    other.manualItemTokens.any { it == "folder:${SmartFolders.NOTIFICATIONS_ID}" })
        }
    val usesPages = container.excludedContainerIds.isNotEmpty()
    val usesHomePlaced = container.excludeHomeApps || excludedContainerConfigs.any { it.excludeHomeApps }
    val frecencyRefreshKey = if (usesFrecency) isLauncherStarted else false
    val usageKey = if (usesUsageStats) state.usageStats else null
    val notifiedKey = if (usesNotifications) bridge.notifiedAppKeys else null
    val pagesKey = if (usesPages) state.pages else null
    val homePlacedKey = if (usesHomePlaced) bridge.homeScreenPlacedItems else null
    val items = preResolvedItems ?: remember(
        container,
        state.folders,
        pagesKey,
        state.pinnedShortcuts,
        state.cachedContacts,
        usageKey,
        state.pinnedDrawerItemOrder,
        state.drawerFolderIds,
        state.drawerShortcutIds,
        state.drawerContactLookupKeys,
        state.hiddenDrawerItemKeys,
        state.settings.folderSortMode,
        state.settings.frequentFolderSortMode,
        state.settings.notificationsFolderSortMode,
        state.settings.otherAppsFolderSortMode,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        state.settings.frequentIncludeApps,
        state.settings.frequentIncludeShortcuts,
        state.settings.frequentIncludeContacts,
        state.settings.frequentIncludeFolders,
        state.settings.frequentFolderLimit,
        bridge.allApps,
        notifiedKey,
        homePlacedKey,
        frecencyRefreshKey
    ) {
        resolveItemsWidgetTiles(container, resolveBridge)
    }
    if (items.isEmpty() && hideWhenEmpty) return
    var expanded by remember(container.id, container.autoCollapse, container.showHeader) {
        mutableStateOf(!(container.autoCollapse && container.showHeader))
    }
    LaunchedEffect(isLauncherStarted, container.autoCollapse, container.showHeader) {
        if (!isLauncherStarted && container.autoCollapse && container.showHeader) {
            expanded = false
        }
    }
    DisposableEffect(cardId, container.id, container.autoCollapse, container.showHeader) {
        val regKey = "$cardId:container:${container.id}"
        if (cardId.isNotEmpty() && container.autoCollapse && container.showHeader) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { expanded },
                collapse = { expanded = false }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
    }
    val onTileActivated: () -> Unit = {
        if (container.autoCollapse && container.showHeader) {
            expanded = false
        }
    }
    val shape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val iconShape = state.settings.iconShape

    val cardSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = shape)
        .frostedGlassSurface(
            palette = palette,
            shape = shape,
            surfaceColor = palette.cardSurfaceSubtle,
            borderWidth = if (showBorder) 0.75.dp else 0.dp,
            elevatedSheen = false
        )
        .combinedClickable(onClick = {}, onLongClick = onLongPressCard)

    val renderHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .combinedClickable(
                    onClick = { expanded = !expanded },
                    onLongClick = onLongPressCard
                )
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${container.title} (${items.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    val folderPreviewStyle = LocalFolderPreviewConfig.current.previewStyle
    val isAppLibraryFoldersContainer = remember(folderPreviewStyle, items) {
        folderPreviewStyle == FolderPreviewStyle.APP_LIBRARY &&
            items.isNotEmpty() &&
            items.all { it is ItemsWidgetTile.FolderTile }
    }
    val fitGridToHeight = fillContainerHeight &&
        container.fitToHeight &&
        container.style == ItemsWidgetStyle.GRID

    val hAlign: Alignment.Horizontal = when (container.horizontalAlignment) {
        ItemsWidgetHorizontalAlignment.START -> Alignment.Start
        ItemsWidgetHorizontalAlignment.CENTER -> Alignment.CenterHorizontally
        ItemsWidgetHorizontalAlignment.END -> Alignment.End
    }
    val vAlign: Alignment.Vertical = when (container.verticalAlignment) {
        ItemsWidgetVerticalAlignment.TOP -> Alignment.Top
        ItemsWidgetVerticalAlignment.CENTER -> Alignment.CenterVertically
        ItemsWidgetVerticalAlignment.BOTTOM -> Alignment.Bottom
    }
    val bodyBoxAlignment: Alignment = when (container.verticalAlignment) {
        ItemsWidgetVerticalAlignment.TOP -> when (container.horizontalAlignment) {
            ItemsWidgetHorizontalAlignment.START -> Alignment.TopStart
            ItemsWidgetHorizontalAlignment.CENTER -> Alignment.TopCenter
            ItemsWidgetHorizontalAlignment.END -> Alignment.TopEnd
        }
        ItemsWidgetVerticalAlignment.CENTER -> when (container.horizontalAlignment) {
            ItemsWidgetHorizontalAlignment.START -> Alignment.CenterStart
            ItemsWidgetHorizontalAlignment.CENTER -> Alignment.Center
            ItemsWidgetHorizontalAlignment.END -> Alignment.CenterEnd
        }
        ItemsWidgetVerticalAlignment.BOTTOM -> when (container.horizontalAlignment) {
            ItemsWidgetHorizontalAlignment.START -> Alignment.BottomStart
            ItemsWidgetHorizontalAlignment.CENTER -> Alignment.BottomCenter
            ItemsWidgetHorizontalAlignment.END -> Alignment.BottomEnd
        }
    }

    val renderBody: @Composable () -> Unit = {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No items in '${container.title}' • Hold to configure",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (container.style == ItemsWidgetStyle.HORIZONTAL_ROW && isAppLibraryFoldersContainer) {
                val stripRowCount = container.stripRows.coerceIn(
                    ItemsWidgetDefaults.MIN_STRIP_ROWS,
                    ItemsWidgetDefaults.MAX_STRIP_ROWS
                )
                val stripCols = remember(items, stripRowCount) { items.chunked(stripRowCount) }
                val appLibIconSize = (42.dp * (state.settings.iconSizePercent / 100f)).coerceIn(26.dp, 72.dp)
                val appLibGap = (appLibIconSize * 0.16f).coerceIn(5.dp, 12.dp)
                val appLibPad = (appLibIconSize * 0.28f).coerceIn(8.dp, 18.dp)
                val stripCardWidth = (appLibIconSize * 2 + appLibGap + appLibPad * 2 + 6.dp).coerceIn(88.dp, 196.dp)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, hAlign),
                    verticalAlignment = vAlign
                ) {
                    lazyRowItems(
                        stripCols,
                        key = { col -> "${container.id}_applib_col_${col.first().uniqueKey}" }
                    ) { colItems ->
                        Column(
                            modifier = Modifier.width(stripCardWidth),
                            verticalArrangement = Arrangement.spacedBy(10.dp, vAlign)
                        ) {
                            colItems.forEach { tile ->
                                key(tile.uniqueKey) {
                                ItemsWidgetAppLibraryFolderTile(
                                    folderTile = tile as ItemsWidgetTile.FolderTile,
                                    boundsKeyPrefix = "$cardId:${container.id}",
                                    bridge = bridge,
                                    iconShape = iconShape,
                                    targetIconSize = appLibIconSize,
                                    onTileActivated = onTileActivated,
                                    modifier = Modifier.width(stripCardWidth)
                                )
                                }
                            }
                        }
                    }
                }
            } else if (container.style == ItemsWidgetStyle.HORIZONTAL_ROW) {
                val stripRowCount = container.stripRows.coerceIn(
                    ItemsWidgetDefaults.MIN_STRIP_ROWS,
                    ItemsWidgetDefaults.MAX_STRIP_ROWS
                )
                val stripCols = remember(items, stripRowCount) { items.chunked(stripRowCount) }
                val iconSize = (42.dp * (state.settings.iconSizePercent / 100f)).coerceIn(28.dp, 54.dp)
                val tileWidth = (iconSize + 18.dp).coerceIn(52.dp, 74.dp)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, hAlign),
                    verticalAlignment = vAlign
                ) {
                    lazyRowItems(
                        stripCols,
                        key = { col -> "${container.id}_col_${col.first().uniqueKey}" }
                    ) { colItems ->
                        Column(
                            modifier = Modifier.width(tileWidth),
                            verticalArrangement = Arrangement.spacedBy(8.dp, vAlign)
                        ) {
                            colItems.forEach { tile ->
                                key(tile.uniqueKey) {
                                    val tileBoundsHolder = remember(tile.uniqueKey) { ItemsWidgetBoundsHolder() }
                                    val (isDropHighlighted, onPositionedTile) = rememberItemsWidgetFolderDropTracking(
                                        tile = tile,
                                        boundsKeyPrefix = "$cardId:${container.id}",
                                        bridge = bridge,
                                        boundsHolder = tileBoundsHolder
                                    )
                                    Column(
                                        modifier = Modifier
                                            .width(tileWidth)
                                            .onGloballyPositioned { coords ->
                                                tileBoundsHolder.coords = coords
                                                tileBoundsHolder.rootPosition = coords.positionInRoot()
                                                onPositionedTile(coords.boundsInRoot())
                                            }
                                            .clip(MaterialTheme.shapes.medium)
                                            .then(
                                                if (isDropHighlighted) {
                                                    Modifier
                                                        .background(palette.primaryContainer.copy(alpha = 0.72f))
                                                        .border(1.5.dp, palette.primary, MaterialTheme.shapes.medium)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .itemsWidgetTileClickAndDrag(
                                                tileKey = "${container.id}_row_${tile.uniqueKey}",
                                                tile = tile,
                                                bridge = bridge,
                                                boundsHolder = tileBoundsHolder,
                                                onClick = {
                                                    onTileActivated()
                                                    triggerItemsWidgetTileClick(tile, tileBoundsHolder.rect, bridge)
                                                },
                                                onFallbackLongPress = {
                                                    triggerItemsWidgetTileLongPress(tile, tileBoundsHolder.rect, bridge)
                                                }
                                            )
                                            .padding(vertical = 2.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        ItemsWidgetTileIcon(
                                            tile = tile,
                                            size = iconSize,
                                            bridge = bridge,
                                            iconShape = iconShape,
                                            showBadges = true
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        GridTileLabel(tile.label)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (container.style == ItemsWidgetStyle.CHIPS) {
                val chipMetrics = remember(
                    container.chipSizePercent,
                    state.settings.compactChipSizePercent,
                    state.settings.compactChipCornerRadiusDp
                ) {
                    CompactChipConfig.metrics(
                        sizePercent = container.chipSizePercent ?: state.settings.compactChipSizePercent,
                        cornerRadiusDp = state.settings.compactChipCornerRadiusDp
                    )
                }
                val chipCols = CompactChipConfig.sanitizeColumns(container.chipColumns)
                val chipShape = remember(chipMetrics.cornerRadiusDp) { RoundedCornerShape(chipMetrics.cornerRadiusDp.dp) }
                val badgesByPackage = LocalNotificationBadgesByPackage.current
                val chipBg = palette.cardSurfaceElevated.copy(alpha = if (palette.isTransparentTheme) 0.78f else 0.95f)
                val chipLabelStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = chipMetrics.textSizeSp.sp,
                    lineHeight = (chipMetrics.textSizeSp + 3f).sp
                )
                if (chipCols > CompactChipConfig.AUTO_COLUMNS) {
                    val chipRows = remember(items, chipCols) { items.chunked(chipCols) }
                    val chipGap = chipMetrics.chipSpacingDp.dp
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val chipColW = ((maxWidth - chipGap * (chipCols - 1)) / chipCols).coerceAtLeast(48.dp)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(chipGap)
                        ) {
                            chipRows.forEach { rowTiles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(chipGap, hAlign),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowTiles.forEach { tile ->
                                        key(tile.uniqueKey) {
                                            ItemsWidgetCompactChipItem(
                                                tile = tile,
                                                bridge = bridge,
                                                iconShape = iconShape,
                                                chipMetrics = chipMetrics,
                                                chipShape = chipShape,
                                                chipBg = chipBg,
                                                chipLabelStyle = chipLabelStyle,
                                                badgesByPackage = badgesByPackage,
                                                fillLabelWeight = true,
                                                boundsKeyPrefix = "$cardId:${container.id}",
                                                onAfterClick = onTileActivated,
                                                modifier = Modifier.width(chipColW)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp, hAlign),
                        verticalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp)
                    ) {
                        items.forEach { tile ->
                            key(tile.uniqueKey) {
                                ItemsWidgetCompactChipItem(
                                    tile = tile,
                                    bridge = bridge,
                                    iconShape = iconShape,
                                    chipMetrics = chipMetrics,
                                    chipShape = chipShape,
                                    chipBg = chipBg,
                                    chipLabelStyle = chipLabelStyle,
                                    badgesByPackage = badgesByPackage,
                                    fillLabelWeight = false,
                                    boundsKeyPrefix = "$cardId:${container.id}",
                                    onAfterClick = onTileActivated
                                )
                            }
                        }
                    }
                }
            } else if (isAppLibraryFoldersContainer) {
                val appLibCols = state.settings.appLibraryFolderColumns.coerceIn(2, 3)
                val appLibGap = if (appLibCols >= 3) 8.dp else 10.dp
                val appLibRows = remember(items, appLibCols) { items.chunked(appLibCols) }
                val baseAppLibIcon = ((if (appLibCols >= 3) 40.dp else 46.dp) * (state.settings.iconSizePercent / 100f)).coerceIn(24.dp, 80.dp)
                BoxWithConstraints(
                    modifier = if (fitGridToHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                ) {
                    val colW = ((maxWidth - appLibGap * (appLibCols - 1)) / appLibCols).coerceAtLeast(64.dp)
                    val labelReserve = (LocalIconLabelStyle.current.sizeSp + 12).dp
                    val appLibIconSize = if (fitGridToHeight && appLibRows.isNotEmpty()) {
                        val rowCount = appLibRows.size
                        val rowH = ((maxHeight - appLibGap * (rowCount - 1)) / rowCount).coerceAtLeast(48.dp)
                        val maxCardH = (rowH - labelReserve).coerceAtLeast(36.dp)
                        val maxMiniIcon = ((maxCardH - 20.dp) / 2.3f).coerceAtLeast(18.dp)
                        minOf(baseAppLibIcon, maxMiniIcon)
                    } else {
                        baseAppLibIcon
                    }
                    Column(
                        modifier = if (fitGridToHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                        verticalArrangement = if (fitGridToHeight) Arrangement.SpaceEvenly else Arrangement.spacedBy(appLibGap)
                    ) {
                        appLibRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (fitGridToHeight) Modifier.weight(1f) else Modifier),
                                horizontalArrangement = Arrangement.spacedBy(appLibGap, hAlign),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowItems.forEach { tile ->
                                    key(tile.uniqueKey) {
                                    ItemsWidgetAppLibraryFolderTile(
                                        folderTile = tile as ItemsWidgetTile.FolderTile,
                                        boundsKeyPrefix = "$cardId:${container.id}",
                                        bridge = bridge,
                                        iconShape = iconShape,
                                        targetIconSize = appLibIconSize,
                                        onTileActivated = onTileActivated,
                                        modifier = Modifier.width(colW)
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val cols = container.columns.coerceIn(
                    ItemsWidgetDefaults.MIN_COLUMNS,
                    ItemsWidgetDefaults.MAX_COLUMNS
                )
                val rows = remember(items, cols) { items.chunked(cols) }
                val labelReserveDp = (LocalIconLabelStyle.current.sizeSp + 11).dp
                BoxWithConstraints(
                    modifier = if (fitGridToHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                ) {
                    val hGap = 4.dp
                    val colW = ((maxWidth - hGap * (cols - 1)) / cols).coerceAtLeast(36.dp)
                    val baseIcon = if (cols >= 6) 36.dp else if (cols == 5) 42.dp else 46.dp
                    val widthIconSize = (baseIcon * (state.settings.iconSizePercent / 100f))
                        .coerceIn(26.dp, (colW - 6.dp).coerceAtLeast(26.dp))
                    val iconSize = if (fitGridToHeight && rows.isNotEmpty()) {
                        val rowCount = rows.size
                        val rowGap = if (rowCount <= 1) 0.dp else 4.dp
                        val availRowH = ((maxHeight - rowGap * (rowCount - 1)) / rowCount).coerceAtLeast(34.dp)
                        val heightCappedIcon = (availRowH - labelReserveDp).coerceAtLeast(20.dp)
                        minOf(widthIconSize, heightCappedIcon).coerceAtLeast(20.dp)
                    } else {
                        widthIconSize
                    }

                    Column(
                        modifier = if (fitGridToHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                        verticalArrangement = if (fitGridToHeight) Arrangement.SpaceEvenly else Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (fitGridToHeight) Modifier.weight(1f) else Modifier),
                                horizontalArrangement = Arrangement.spacedBy(hGap, hAlign),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowItems.forEach { tile ->
                                    key(tile.uniqueKey) {
                                        val tileBoundsHolder = remember(tile.uniqueKey) { ItemsWidgetBoundsHolder() }
                                        val (isDropHighlighted, onPositionedTile) = rememberItemsWidgetFolderDropTracking(
                                            tile = tile,
                                            boundsKeyPrefix = "$cardId:${container.id}",
                                            bridge = bridge,
                                            boundsHolder = tileBoundsHolder
                                        )
                                        Column(
                                            modifier = Modifier
                                                .width(colW)
                                                .onGloballyPositioned { coords ->
                                                    tileBoundsHolder.coords = coords
                                                    tileBoundsHolder.rootPosition = coords.positionInRoot()
                                                    onPositionedTile(coords.boundsInRoot())
                                                }
                                                .clip(shape)
                                                .then(
                                                    if (isDropHighlighted) {
                                                        Modifier
                                                            .background(palette.primaryContainer.copy(alpha = 0.72f))
                                                            .border(1.5.dp, palette.primary, shape)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .itemsWidgetTileClickAndDrag(
                                                    tileKey = "${container.id}_grid_${tile.uniqueKey}",
                                                    tile = tile,
                                                    bridge = bridge,
                                                    boundsHolder = tileBoundsHolder,
                                                    onClick = {
                                                        onTileActivated()
                                                        triggerItemsWidgetTileClick(tile, tileBoundsHolder.rect, bridge)
                                                    },
                                                    onFallbackLongPress = {
                                                        triggerItemsWidgetTileLongPress(tile, tileBoundsHolder.rect, bridge)
                                                    }
                                                )
                                                .padding(vertical = 2.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            ItemsWidgetTileIcon(
                                                tile = tile,
                                                size = iconSize,
                                                bridge = bridge,
                                                iconShape = iconShape,
                                                showBadges = true
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            GridTileLabel(tile.label)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }

    val transitions = LocalLauncherTransitions.current
    val outerSizeMod = if (fillContainerHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    Column(
        modifier = outerSizeMod
            .then(cardSurfaceMod)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (container.showHeader) {
            renderHeader()
        }
        AnimatedVisibility(
            visible = expanded || !container.showHeader,
            enter = transitions.expandEnter(),
            exit = transitions.shrinkExit(),
            modifier = if (fillContainerHeight && (expanded || !container.showHeader)) {
                Modifier.fillMaxWidth().weight(1f)
            } else {
                Modifier.fillMaxWidth()
            }
        ) {
            Column(modifier = if (fillContainerHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                if (container.showHeader) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                if (fillContainerHeight) {
                    val effectiveBoxAlign = if (items.isEmpty()) Alignment.Center else bodyBoxAlignment
                    if (container.style == ItemsWidgetStyle.HORIZONTAL_ROW || fitGridToHeight) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = effectiveBoxAlign
                        ) {
                            renderBody()
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            val viewportH = maxHeight
                            val itemsScrollState = rememberScrollState()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .guardHomeGesturesForScrollableWidget(
                                        canScrollBackward = { itemsScrollState.canScrollBackward },
                                        canScrollForward = { itemsScrollState.canScrollForward }
                                    )
                                    .verticalScroll(itemsScrollState)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = viewportH),
                                    contentAlignment = effectiveBoxAlign
                                ) {
                                    renderBody()
                                }
                            }
                        }
                    }
                } else {
                    renderBody()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemsWidgetAppLibraryFolderTile(
    folderTile: ItemsWidgetTile.FolderTile,
    boundsKeyPrefix: String,
    bridge: BuiltinWidgetBridge,
    iconShape: IconShapeOption,
    targetIconSize: Dp,
    onTileActivated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val tileBoundsHolder = remember(folderTile.uniqueKey) { ItemsWidgetBoundsHolder() }
    val (isDropHighlighted, onPositionedTile) = rememberItemsWidgetFolderDropTracking(
        tile = folderTile,
        boundsKeyPrefix = boundsKeyPrefix,
        bridge = bridge,
        boundsHolder = tileBoundsHolder
    )
    val onOpenThisFolder: () -> Unit = {
        onTileActivated()
        bridge.onOpenFolder(folderTile.folder, tileBoundsHolder.rect)
    }
    val onLongPressThisFolder: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        bridge.longPressTile(folderTile, tileBoundsHolder.rect)
    }
    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                tileBoundsHolder.coords = coords
                tileBoundsHolder.rootPosition = coords.positionInRoot()
                onPositionedTile(coords.boundsInRoot())
            }
            .then(
                if (isDropHighlighted) {
                    Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .background(palette.primaryContainer.copy(alpha = 0.72f))
                        .border(1.5.dp, palette.primary, MaterialTheme.shapes.medium)
                } else {
                    Modifier
                }
            )
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppLibraryFolderCard(
            folder = folderTile.folder,
            appsByKey = bridge.appsByKey,
            isLinked = folderTile.isLinked,
            iconShape = iconShape,
            targetIconSize = targetIconSize,
            pinnedShortcuts = bridge.launcherState.pinnedShortcuts,
            shortcutIcons = bridge.shortcutIcons,
            appIconByPackage = bridge.appIconByPackage,
            cachedContacts = bridge.launcherState.cachedContacts,
            cachedContactPhotos = bridge.cachedContactPhotos,
            showNotificationBadge = true,
            onOpenFolder = onOpenThisFolder,
            onLaunchApp = { app ->
                onTileActivated()
                bridge.onLaunchApp(app)
            },
            onLaunchShortcut = { sc ->
                onTileActivated()
                bridge.onLaunchShortcut(sc)
            },
            onOpenContact = { c ->
                onTileActivated()
                bridge.onOpenContact(c)
            },
            onOpenSubfolder = { child ->
                onTileActivated()
                bridge.onOpenFolder(child, tileBoundsHolder.rect)
            },
            onLongPressApp = { app, anchor ->
                bridge.longPressTile(ItemsWidgetTile.AppTile(app, false), anchor, folderId = folderTile.folder.id)
            },
            onLongPressShortcut = { sc, anchor ->
                bridge.longPressTile(ItemsWidgetTile.ShortcutTile(sc, false), anchor, folderId = folderTile.folder.id)
            },
            onLongPressContact = { c, anchor ->
                bridge.longPressTile(ItemsWidgetTile.ContactTile(c, false), anchor, folderId = folderTile.folder.id)
            },
            onLongPressSubfolder = { child, anchor ->
                bridge.longPressTile(
                    ItemsWidgetTile.FolderTile(child, bridge.launcherState.isFolderLinked(child.id)),
                    anchor,
                    folderId = folderTile.folder.id
                )
            },
            onLongPressFolder = onLongPressThisFolder,
            folderSurfaceModifier = Modifier.itemsWidgetTileClickAndDrag(
                tileKey = "${boundsKeyPrefix}_applib_card_${folderTile.uniqueKey}",
                tile = folderTile,
                bridge = bridge,
                boundsHolder = tileBoundsHolder,
                onClick = onOpenThisFolder,
                onFallbackLongPress = onLongPressThisFolder
            )
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .itemsWidgetTileClickAndDrag(
                    tileKey = "${boundsKeyPrefix}_applib_label_${folderTile.uniqueKey}",
                    tile = folderTile,
                    bridge = bridge,
                    boundsHolder = tileBoundsHolder,
                    onClick = onOpenThisFolder,
                    onFallbackLongPress = onLongPressThisFolder
                ),
            contentAlignment = Alignment.Center
        ) {
            GridTileLabel(folderTile.label)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemsWidgetCompactChipItem(
    tile: ItemsWidgetTile,
    bridge: BuiltinWidgetBridge,
    iconShape: IconShapeOption,
    chipMetrics: CompactChipMetrics,
    chipShape: RoundedCornerShape,
    chipBg: Color,
    chipLabelStyle: TextStyle,
    badgesByPackage: Map<String, NotificationBadgeInfo>,
    fillLabelWeight: Boolean,
    boundsKeyPrefix: String = "",
    onAfterClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val tileBoundsHolder = remember(tile.uniqueKey) { ItemsWidgetBoundsHolder() }
    val (isDropHighlighted, onPositionedTile) = rememberItemsWidgetFolderDropTracking(
        tile = tile,
        boundsKeyPrefix = boundsKeyPrefix,
        bridge = bridge,
        boundsHolder = tileBoundsHolder
    )
    val tileBadge = itemsWidgetChipBadgeInfo(tile, bridge.launcherState, badgesByPackage)
    val isTilePinned = when (tile) {
        is ItemsWidgetTile.AppTile -> tile.isPinned
        is ItemsWidgetTile.ShortcutTile -> tile.isPinned
        is ItemsWidgetTile.ContactTile -> tile.isPinned
        else -> false
    }
    val isTileLinked = (tile as? ItemsWidgetTile.FolderTile)?.isLinked == true
    val shortcutTile = tile as? ItemsWidgetTile.ShortcutTile
    val hasShortcutOwner = shortcutTile != null && !LauncherBuiltinShortcuts.isBuiltin(shortcutTile.shortcut)
    val shortcutOwnerIcon = if (hasShortcutOwner) {
        bridge.appIconByPackage[shortcutTile.shortcut.packageName]
    } else {
        null
    }
    Row(
        modifier = modifier
            .onGloballyPositioned { coords ->
                tileBoundsHolder.coords = coords
                tileBoundsHolder.rootPosition = coords.positionInRoot()
                onPositionedTile(coords.boundsInRoot())
            }
            .clip(chipShape)
            .background(if (isDropHighlighted) palette.primaryContainer.copy(alpha = 0.78f) else chipBg)
            .border(
                width = if (isDropHighlighted) 1.5.dp else 0.75.dp,
                color = if (isDropHighlighted) palette.primary else palette.borderSubtle,
                shape = chipShape
            )
            .itemsWidgetTileClickAndDrag(
                tileKey = "${boundsKeyPrefix}_chip_${tile.uniqueKey}",
                tile = tile,
                bridge = bridge,
                boundsHolder = tileBoundsHolder,
                onClick = {
                    onAfterClick()
                    triggerItemsWidgetTileClick(tile, tileBoundsHolder.rect, bridge)
                },
                onFallbackLongPress = {
                    triggerItemsWidgetTileLongPress(tile, tileBoundsHolder.rect, bridge)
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
            ItemsWidgetTileIcon(
                tile = tile,
                size = chipMetrics.iconSizeDp.dp,
                bridge = bridge,
                iconShape = iconShape,
                showBadges = false
            )
        }
        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
        Text(
            text = tile.label,
            style = chipLabelStyle,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = fillLabelWeight)
        )
        CompactChipTrailingBadges(
            chipScale = chipMetrics.sizePercent / 100f,
            isPinned = isTilePinned,
            notificationBadge = tileBadge,
            isLinked = isTileLinked,
            showShortcutOwner = hasShortcutOwner,
            shortcutOwnerIcon = shortcutOwnerIcon
        )
    }
}

@Composable
internal fun ItemsWidgetTileIcon(
    tile: ItemsWidgetTile,
    size: Dp,
    bridge: BuiltinWidgetBridge,
    iconShape: IconShapeOption,
    showBadges: Boolean
) {
    when (tile) {
        is ItemsWidgetTile.AppTile -> AppIconImage(
            app = tile.app,
            size = size,
            iconShape = iconShape,
            showNotificationBadge = showBadges,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is ItemsWidgetTile.ShortcutTile -> PinnedShortcutIcon(
            shortcut = tile.shortcut,
            icon = bridge.shortcutIcons[tile.shortcut.id],
            parentAppIcon = bridge.appIconByPackage[tile.shortcut.packageName],
            size = size,
            iconShape = iconShape,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is ItemsWidgetTile.ContactTile -> ContactAvatarIcon(
            displayName = tile.contact.displayName,
            photo = bridge.cachedContactPhotos[tile.contact.lookupKey],
            size = size,
            iconShape = iconShape,
            showBadge = showBadges,
            contactLookupKey = tile.contact.lookupKey,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is ItemsWidgetTile.FolderTile -> FolderPreviewIcon(
            folder = tile.folder,
            appsByKey = bridge.appsByKey,
            isLinked = tile.isLinked,
            size = size,
            iconShape = iconShape,
            pinnedShortcuts = bridge.launcherState.pinnedShortcuts,
            shortcutIcons = bridge.shortcutIcons,
            cachedContacts = bridge.launcherState.cachedContacts,
            cachedContactPhotos = bridge.cachedContactPhotos,
            showNotificationBadge = showBadges
        )
    }
}

internal class ItemsWidgetBoundsHolder {
    var rect: Rect? = null
    var coords: LayoutCoordinates? = null
    var rootPosition: Offset = Offset.Zero
}

internal fun itemsWidgetTileToDragPayload(tile: ItemsWidgetTile): DragPayload = when (tile) {
    is ItemsWidgetTile.AppTile -> DragPayload.DrawerApp(tile.app.key)
    is ItemsWidgetTile.ShortcutTile -> DragPayload.DrawerShortcut(tile.shortcut.id)
    is ItemsWidgetTile.ContactTile -> DragPayload.DrawerContact(tile.contact.lookupKey)
    is ItemsWidgetTile.FolderTile -> DragPayload.DrawerFolder(tile.folder.id)
}

@Composable
internal fun Modifier.itemsWidgetTileClickAndDrag(
    tileKey: String,
    tile: ItemsWidgetTile,
    bridge: BuiltinWidgetBridge,
    boundsHolder: ItemsWidgetBoundsHolder,
    onClick: () -> Unit,
    onFallbackLongPress: () -> Unit,
    overrideShortLongPress: (() -> Unit)? = null
): Modifier {
    return this
        .clickable(onClick = onClick)
        .launcherLongPressDrag(
            dragKey = tileKey,
            resolveStartRoot = { localOffset ->
                boundsHolder.coords
                    ?.takeIf { it.isAttached }
                    ?.localToRoot(localOffset)
                    ?: (boundsHolder.rootPosition + localOffset)
            },
            onDragStart = { startRoot ->
                val startCb = bridge.onStartDrag
                if (startCb != null) {
                    startCb(itemsWidgetTileToDragPayload(tile), startRoot)
                    overrideShortLongPress?.invoke()
                } else {
                    onFallbackLongPress()
                }
            },
            onDragEnd = { wasShort ->
                if (bridge.onStartDrag != null) {
                    bridge.onEndDrag?.invoke(wasShort)
                }
            }
        )
}

@Composable
private fun rememberItemsWidgetFolderDropTracking(
    tile: ItemsWidgetTile,
    boundsKeyPrefix: String,
    bridge: BuiltinWidgetBridge,
    boundsHolder: ItemsWidgetBoundsHolder
): Pair<Boolean, (Rect) -> Unit> {
    val isCurrentHomePage = LocalIsCurrentHomePage.current
    val dropFolderId = (tile as? ItemsWidgetTile.FolderTile)
        ?.folder?.id
        ?.takeIf { !SmartFolders.isSmartFolder(it) }
    val folderBoundsKey = dropFolderId?.let { "$boundsKeyPrefix:$it" }
    if (folderBoundsKey != null) {
        DisposableEffect(folderBoundsKey, isCurrentHomePage) {
            if (!isCurrentHomePage) {
                bridge.onUnregisterFolderBounds(folderBoundsKey)
            }
            onDispose { bridge.onUnregisterFolderBounds(folderBoundsKey) }
        }
    }
    val isDropHighlighted = isCurrentHomePage && dropFolderId != null && bridge.getHoveredFolderId() == dropFolderId
    val onPositioned: (Rect) -> Unit = { r ->
        boundsHolder.rect = r
        if (folderBoundsKey != null) {
            if (isCurrentHomePage && r.width > 4f && r.height > 4f) {
                bridge.onRegisterFolderBounds(folderBoundsKey, dropFolderId, r)
            } else {
                bridge.onUnregisterFolderBounds(folderBoundsKey)
            }
        }
    }
    return isDropHighlighted to onPositioned
}

internal fun triggerItemsWidgetTileClick(
    tile: ItemsWidgetTile,
    bounds: Rect?,
    bridge: BuiltinWidgetBridge
) {
    when (tile) {
        is ItemsWidgetTile.AppTile -> bridge.onLaunchApp(tile.app)
        is ItemsWidgetTile.ShortcutTile -> bridge.onLaunchShortcut(tile.shortcut)
        is ItemsWidgetTile.ContactTile -> bridge.onOpenContact(tile.contact)
        is ItemsWidgetTile.FolderTile -> bridge.onOpenFolder(tile.folder, bounds)
    }
}

internal fun triggerItemsWidgetTileLongPress(
    tile: ItemsWidgetTile,
    bounds: Rect?,
    bridge: BuiltinWidgetBridge
) {
    bridge.longPressTile(tile, bounds)
}


