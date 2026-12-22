package com.anu.launcher.ui.components

import com.anu.launcher.model.SmartHubContainerSource

import com.anu.launcher.model.HomeScreenPlacedItems


import androidx.compose.runtime.Stable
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
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartHubContainerConfig
import com.anu.launcher.model.SmartHubContainerStyle
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import com.anu.launcher.model.CompactChipMetrics
import com.anu.launcher.model.LauncherBuiltinShortcuts
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubWidget
import androidx.compose.runtime.DisposableEffect
import com.anu.launcher.model.SmartHubWidgetSlot
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderPreviewStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import com.anu.launcher.model.DragPayload
import androidx.compose.foundation.layout.Box

@Stable
class SmartHubBridge(
    val launcherState: LauncherState = LauncherState(),
    val allApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    val shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    val cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    val notifiedAppKeys: List<String> = emptyList(),
    val homeScreenPlacedItems: HomeScreenPlacedItems = HomeScreenPlacedItems(),
    val containers: List<SmartHubItemContainer> = emptyList(),
    val smartHubWidgets: List<SmartHubWidget> = emptyList(),
    val smartHubBuiltins: List<SmartHubBuiltinWidget> = emptyList(),
    val editingSmartHubWidgetId: String? = null,
    val azPadRows: List<List<DrawerAzPadCell>> = emptyList(),
    val foldersCount: Int = 0,
    val addedItemsCount: Int = 0,
    val hiddenItemsCount: Int = 0,
    val hasReorderablePinnedItems: Boolean = false,
    val onLaunchApp: (AppInfo) -> Unit = {},
    val onLongPressApp: (AppInfo, Rect?) -> Unit = { _, _ -> },
    val onLaunchShortcut: (PinnedShortcut) -> Unit = {},
    val onLongPressShortcut: (PinnedShortcut, Rect?) -> Unit = { _, _ -> },
    val onOpenContact: (CachedContact) -> Unit = {},
    val onLongPressContact: (CachedContact, Rect?) -> Unit = { _, _ -> },
    val onOpenFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onLongPressFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onLongPressFolderItem: ((folderId: String, tile: SmartHubTileItem, anchorRect: Rect?) -> Unit)? = null,
    val onOpenDrawer: () -> Unit = {},
    val onOpenDrawerSearch: () -> Unit = {},
    val onOpenDrawerWithAzLetter: (String) -> Unit = {},
    val onLockScreen: () -> Unit = {},
    val onUpdateAzPadOverlay: (ActiveAzPadOverlayState?) -> Unit = {},
    val onSelectSortModeAndOpenDrawer: (DrawerSortMode) -> Unit = {},
    val onSelectFilterModeAndOpenDrawer: (DrawerFilterMode) -> Unit = {},
    val onCreateDrawerFolder: () -> Unit = {},
    val onReorderPinnedItems: () -> Unit = {},
    val onAddDrawerShortcut: () -> Unit = {},
    val onAddDrawerContact: () -> Unit = {},
    val onCreateContact: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenFloatingSearchSettings: () -> Unit = {},
    val onEnterMoveFloatingSearch: () -> Unit = {},
    val onBackupLayout: () -> Unit = {},
    val onRestoreLayout: () -> Unit = {},
    val onSetEditingSmartHubWidgetId: (String?) -> Unit = {},
    val onAddWidgetToSmartHubContainer: (String) -> Unit = {},
    val onToggleSmartHubWidgetSlotPadding: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    val onOpenSmartHubWidgetSettings: (Int) -> Unit = {},
    val onRebindSmartHubWidgetSlot: (containerId: String, slot: SmartHubWidgetSlot) -> Unit = { _, _ -> },
    val onDeleteSmartHubWidgetSlot: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    val onAddIconsToSmartHubCanvas: (containerId: String) -> Unit = {},
    val onMoveOrResizeSmartHubCanvasWidget: (containerId: String, slotId: String, newRect: GridRect) -> Boolean = { _, _, _ -> false },
    val onMoveSmartHubCanvasIcon: (containerId: String, iconId: String, targetCol: Int, targetRow: Int) -> Boolean = { _, _, _, _ -> false },
    val onDeleteSmartHubCanvasIcon: (containerId: String, iconId: String) -> Unit = { _, _ -> },
    val onUpdateSmartHubCanvasGridSize: (containerId: String, gridColumns: Int?, gridRows: Int?) -> Boolean = { _, _, _ -> false },
    val onSetSmartHubCanvasDynamicHeight: (containerId: String, dynamicHeight: Boolean) -> Unit = { _, _ -> },
    val onLongPressCanvasIcon: (containerId: String, iconId: String, tile: SmartHubTileItem, anchorRect: Rect?) -> Unit = { _, _, _, _ -> },
    val onLongPressCanvasWidget: (containerId: String, slotId: String, anchorRect: Rect?) -> Unit = { _, _, _ -> },
    val onLongPressSmartHubContainer: (cardId: String, sectionToken: String) -> Unit = { _, _ -> },
    val onEditSmartHubBuiltin: (cardId: String, builtinId: String) -> Unit = { _, _ -> },
    val getHoveredFolderId: () -> String? = { null },
    val onRegisterFolderBounds: (key: String, folderId: String, rect: Rect) -> Unit = { _, _, _ -> },
    val onUnregisterFolderBounds: (key: String) -> Unit = {},
    val getHoveredSmartHubContainerKey: () -> String? = { null },
    val onRegisterContainerBounds: (key: String, cardId: String, containerId: String, rect: Rect) -> Unit = { _, _, _, _ -> },
    val onUnregisterContainerBounds: (key: String) -> Unit = {},
    val onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    val onDragDelta: ((Offset) -> Unit)? = null,
    val onEndDrag: ((wasShortLongPress: Boolean) -> Unit)? = null,
    val onCancelDrag: (() -> Unit)? = null
)

val LocalSmartHubBridge = compositionLocalOf { SmartHubBridge() }

sealed interface SmartHubTileItem {
    val uniqueKey: String
    val label: String

    data class AppTile(val app: AppInfo, val isPinned: Boolean) : SmartHubTileItem {
        override val uniqueKey: String get() = "app:${app.key}"
        override val label: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut, val isPinned: Boolean) : SmartHubTileItem {
        override val uniqueKey: String get() = "shortcut:${shortcut.id}"
        override val label: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact, val isPinned: Boolean = false) : SmartHubTileItem {
        override val uniqueKey: String get() = "contact:${contact.lookupKey}"
        override val label: String get() = contact.displayName
    }

    data class FolderTile(val folder: LauncherFolder, val isLinked: Boolean) : SmartHubTileItem {
        override val uniqueKey: String get() = "folder:${folder.id}"
        override val label: String get() = folder.name
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubContainerCard(
    container: SmartHubItemContainer,
    bridge: SmartHubBridge,
    cardCornerRadius: Dp,
    cardId: String = "",
    onLongPressCard: () -> Unit,
    preResolvedItems: List<SmartHubTileItem>? = null,
    stickyScrollPastTopPx: (() -> Float)? = null
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val items = preResolvedItems ?: remember(
        container,
        bridge.launcherState,
        bridge.allApps,
        bridge.notifiedAppKeys
    ) {
        resolveSmartHubItems(container, bridge)
    }
    if (items.isEmpty()) return

    val isLauncherStarted = LocalIsLauncherStarted.current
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
    val shape = RoundedCornerShape(cardCornerRadius)
    val iconShape = bridge.launcherState.settings.iconShape
    val state = bridge.launcherState

    val containerDropKey = "$cardId:${container.id}"
    val isDropTargetContainer = cardId.isNotEmpty() && (
        SmartHubContainerSource.MANUAL in container.sources ||
            SmartHubContainerSource.PINNED in container.sources ||
            (SmartHubContainerSource.FOLDER_CONTENTS in container.sources &&
                container.sourceFolderIds.size == 1 &&
                !SmartFolders.isSmartFolder(container.sourceFolderIds.first()))
        )
    DisposableEffect(containerDropKey, isDropTargetContainer) {
        if (!isDropTargetContainer) {
            bridge.onUnregisterContainerBounds(containerDropKey)
        }
        onDispose {
            bridge.onUnregisterContainerBounds(containerDropKey)
        }
    }
    val isContainerDropHighlighted = isDropTargetContainer &&
        bridge.getHoveredSmartHubContainerKey() == containerDropKey

    val cardSurfaceMod = Modifier
        .then(
            if (isDropTargetContainer) {
                Modifier.onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        bridge.onRegisterContainerBounds(
                            containerDropKey,
                            cardId,
                            container.id,
                            coords.boundsInRoot()
                        )
                    }
                }
            } else {
                Modifier
            }
        )
        .wallpaperBlurBackdrop(shape = shape)
        .then(
            if (palette.isTransparentTheme) {
                Modifier.frostedGlassSurface(
                    palette = palette,
                    shape = shape,
                    surfaceColor = if (isContainerDropHighlighted) {
                        palette.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        palette.cardSurfaceSubtle
                    },
                    borderWidth = if (isContainerDropHighlighted) 2.dp else 0.75.dp,
                    elevatedSheen = false
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(
                        if (isContainerDropHighlighted) {
                            palette.primaryContainer.copy(alpha = 0.40f)
                        } else {
                            palette.cardSurfaceSubtle
                        }
                    )
                    .border(
                        width = if (isContainerDropHighlighted) 2.dp else 0.75.dp,
                        color = if (isContainerDropHighlighted) palette.primary else palette.borderSubtle,
                        shape = shape
                    )
            }
        )
        .then(
            if (isContainerDropHighlighted && palette.isTransparentTheme) {
                Modifier.border(2.dp, palette.primary, shape)
            } else {
                Modifier
            }
        )
        .combinedClickable(onClick = {}, onLongClick = onLongPressCard)

    val renderHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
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

    val folderPreviewStyle = LocalFolderPreviewStyle.current
    val isAppLibraryFoldersContainer = remember(folderPreviewStyle, items) {
        folderPreviewStyle == FolderPreviewStyle.APP_LIBRARY &&
            items.isNotEmpty() &&
            items.all { it is SmartHubTileItem.FolderTile }
    }

    val renderBody: @Composable () -> Unit = {
            if (container.style == SmartHubContainerStyle.HORIZONTAL_ROW && isAppLibraryFoldersContainer) {
                val stripRowCount = container.stripRows.coerceIn(
                    SmartHubContainerConfig.MIN_STRIP_ROWS,
                    SmartHubContainerConfig.MAX_STRIP_ROWS
                )
                val stripCols = remember(items, stripRowCount) { items.chunked(stripRowCount) }
                val appLibIconSize = (42.dp * (state.settings.iconSizePercent / 100f)).coerceIn(26.dp, 72.dp)
                val appLibGap = (appLibIconSize * 0.16f).coerceIn(5.dp, 12.dp)
                val appLibPad = (appLibIconSize * 0.28f).coerceIn(8.dp, 18.dp)
                val stripCardWidth = (appLibIconSize * 2 + appLibGap + appLibPad * 2 + 6.dp).coerceIn(88.dp, 196.dp)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    lazyRowItems(
                        stripCols,
                        key = { col -> "${container.id}_applib_col_${col.first().uniqueKey}" }
                    ) { colItems ->
                        Column(
                            modifier = Modifier.width(stripCardWidth),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            colItems.forEach { tile ->
                                SmartHubAppLibraryFolderTile(
                                    folderTile = tile as SmartHubTileItem.FolderTile,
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
            } else if (container.style == SmartHubContainerStyle.HORIZONTAL_ROW) {
                val stripRowCount = container.stripRows.coerceIn(
                    SmartHubContainerConfig.MIN_STRIP_ROWS,
                    SmartHubContainerConfig.MAX_STRIP_ROWS
                )
                val stripCols = remember(items, stripRowCount) { items.chunked(stripRowCount) }
                val iconSize = (42.dp * (state.settings.iconSizePercent / 100f)).coerceIn(28.dp, 54.dp)
                val tileWidth = (iconSize + 18.dp).coerceIn(52.dp, 74.dp)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lazyRowItems(
                        stripCols,
                        key = { col -> "${container.id}_col_${col.first().uniqueKey}" }
                    ) { colItems ->
                        Column(
                            modifier = Modifier.width(tileWidth),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            colItems.forEach { tile ->
                                val tileBoundsHolder = remember(tile.uniqueKey) { SmartHubBoundsHolder() }
                                val (isDropHighlighted, onPositionedTile) = rememberSmartHubFolderDropTracking(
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
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(
                                            if (isDropHighlighted) {
                                                Modifier
                                                    .background(palette.primaryContainer.copy(alpha = 0.72f))
                                                    .border(1.5.dp, palette.primary, RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .smartHubTileClickAndDrag(
                                            tileKey = "${container.id}_row_${tile.uniqueKey}",
                                            tile = tile,
                                            bridge = bridge,
                                            boundsHolder = tileBoundsHolder,
                                            onClick = {
                                                onTileActivated()
                                                triggerSmartHubTileClick(tile, tileBoundsHolder.rect, bridge)
                                            },
                                            onFallbackLongPress = {
                                                triggerSmartHubTileLongPress(tile, tileBoundsHolder.rect, bridge)
                                            }
                                        )
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SmartHubTileIcon(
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
            } else if (container.style == SmartHubContainerStyle.CHIPS) {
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
                val chipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)
                val badgesByPackage = LocalNotificationBadgesByPackage.current
                val chipBg = palette.cardSurfaceElevated.copy(alpha = if (palette.isTransparentTheme) 0.78f else 0.95f)
                val chipLabelStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = chipMetrics.textSizeSp.sp,
                    lineHeight = (chipMetrics.textSizeSp + 3f).sp
                )
                if (chipCols > CompactChipConfig.AUTO_COLUMNS) {
                    val chipRows = remember(items, chipCols) { items.chunked(chipCols) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp)
                    ) {
                        chipRows.forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowTiles.forEach { tile ->
                                    SmartHubCompactChipItem(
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
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(chipCols - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp)
                    ) {
                        items.forEach { tile ->
                            SmartHubCompactChipItem(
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
            } else if (isAppLibraryFoldersContainer) {
                val appLibCols = state.settings.appLibraryFolderColumns.coerceIn(2, 3)
                val appLibGap = if (appLibCols >= 3) 8.dp else 10.dp
                val appLibIconSize = ((if (appLibCols >= 3) 40.dp else 46.dp) * (state.settings.iconSizePercent / 100f)).coerceIn(24.dp, 80.dp)
                val appLibRows = remember(items, appLibCols) { items.chunked(appLibCols) }
                Column(verticalArrangement = Arrangement.spacedBy(appLibGap)) {
                    appLibRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(appLibGap)
                        ) {
                            rowItems.forEach { tile ->
                                SmartHubAppLibraryFolderTile(
                                    folderTile = tile as SmartHubTileItem.FolderTile,
                                    boundsKeyPrefix = "$cardId:${container.id}",
                                    bridge = bridge,
                                    iconShape = iconShape,
                                    targetIconSize = appLibIconSize,
                                    onTileActivated = onTileActivated,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(appLibCols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                val cols = container.columns.coerceIn(
                    SmartHubContainerConfig.MIN_COLUMNS,
                    SmartHubContainerConfig.MAX_COLUMNS
                )
                val rows = remember(items, cols) { items.chunked(cols) }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val hGap = 4.dp
                    val colW = ((maxWidth - hGap * (cols - 1)) / cols).coerceAtLeast(36.dp)
                    val baseIcon = if (cols >= 6) 36.dp else if (cols == 5) 42.dp else 46.dp
                    val iconSize = (baseIcon * (state.settings.iconSizePercent / 100f))
                        .coerceIn(26.dp, (colW - 6.dp).coerceAtLeast(26.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(hGap)
                            ) {
                                rowItems.forEach { tile ->
                                    val tileBoundsHolder = remember(tile.uniqueKey) { SmartHubBoundsHolder() }
                                    val (isDropHighlighted, onPositionedTile) = rememberSmartHubFolderDropTracking(
                                        tile = tile,
                                        boundsKeyPrefix = "$cardId:${container.id}",
                                        bridge = bridge,
                                        boundsHolder = tileBoundsHolder
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .onGloballyPositioned { coords ->
                                                tileBoundsHolder.coords = coords
                                                tileBoundsHolder.rootPosition = coords.positionInRoot()
                                                onPositionedTile(coords.boundsInRoot())
                                            }
                                            .clip(RoundedCornerShape(12.dp))
                                            .then(
                                                if (isDropHighlighted) {
                                                    Modifier
                                                        .background(palette.primaryContainer.copy(alpha = 0.72f))
                                                        .border(1.5.dp, palette.primary, RoundedCornerShape(12.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .smartHubTileClickAndDrag(
                                                tileKey = "${container.id}_grid_${tile.uniqueKey}",
                                                tile = tile,
                                                bridge = bridge,
                                                boundsHolder = tileBoundsHolder,
                                                onClick = {
                                                    onTileActivated()
                                                    triggerSmartHubTileClick(tile, tileBoundsHolder.rect, bridge)
                                                },
                                                onFallbackLongPress = {
                                                    triggerSmartHubTileLongPress(tile, tileBoundsHolder.rect, bridge)
                                                }
                                            )
                                            .padding(vertical = 2.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        SmartHubTileIcon(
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
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
    }

    if (container.showHeader && expanded && stickyScrollPastTopPx != null) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = stickyScrollPastTopPx,
            surfaceModifier = cardSurfaceMod,
            horizontalPadding = 8.dp,
            verticalPadding = 6.dp,
            headerGap = 6.dp,
            topBorderColor = palette.borderSubtle,
            header = renderHeader,
            body = { renderBody() }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardSurfaceMod)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (container.showHeader) {
                renderHeader()
                if (expanded) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            if (expanded || !container.showHeader) {
                renderBody()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartHubAppLibraryFolderTile(
    folderTile: SmartHubTileItem.FolderTile,
    boundsKeyPrefix: String,
    bridge: SmartHubBridge,
    iconShape: IconShapeOption,
    targetIconSize: Dp,
    onTileActivated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val tileBoundsHolder = remember(folderTile.uniqueKey) { SmartHubBoundsHolder() }
    val (isDropHighlighted, onPositionedTile) = rememberSmartHubFolderDropTracking(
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
        bridge.onLongPressFolder(folderTile.folder, tileBoundsHolder.rect)
    }
    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                tileBoundsHolder.coords = coords
                tileBoundsHolder.rootPosition = coords.positionInRoot()
                onPositionedTile(coords.boundsInRoot())
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isDropHighlighted) {
                    Modifier
                        .background(palette.primaryContainer.copy(alpha = 0.72f))
                        .border(1.5.dp, palette.primary, RoundedCornerShape(16.dp))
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
                val handler = bridge.onLongPressFolderItem
                if (handler != null) {
                    handler(folderTile.folder.id, SmartHubTileItem.AppTile(app, false), anchor)
                } else {
                    bridge.onLongPressApp(app, anchor)
                }
            },
            onLongPressShortcut = { sc, anchor ->
                val handler = bridge.onLongPressFolderItem
                if (handler != null) {
                    handler(folderTile.folder.id, SmartHubTileItem.ShortcutTile(sc, false), anchor)
                } else {
                    bridge.onLongPressShortcut(sc, anchor)
                }
            },
            onLongPressContact = { c, anchor ->
                val handler = bridge.onLongPressFolderItem
                if (handler != null) {
                    handler(folderTile.folder.id, SmartHubTileItem.ContactTile(c, false), anchor)
                } else {
                    bridge.onLongPressContact(c, anchor)
                }
            },
            onLongPressSubfolder = { child, anchor ->
                val handler = bridge.onLongPressFolderItem
                if (handler != null) {
                    handler(folderTile.folder.id, SmartHubTileItem.FolderTile(child, bridge.launcherState.isFolderLinked(child.id)), anchor)
                } else {
                    bridge.onLongPressFolder(child, anchor)
                }
            },
            onLongPressFolder = onLongPressThisFolder,
            folderSurfaceModifier = Modifier.smartHubTileClickAndDrag(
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
                .clip(RoundedCornerShape(8.dp))
                .smartHubTileClickAndDrag(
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
private fun SmartHubCompactChipItem(
    tile: SmartHubTileItem,
    bridge: SmartHubBridge,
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
    val haptic = LocalHapticFeedback.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val tileBoundsHolder = remember(tile.uniqueKey) { SmartHubBoundsHolder() }
    val (isDropHighlighted, onPositionedTile) = rememberSmartHubFolderDropTracking(
        tile = tile,
        boundsKeyPrefix = boundsKeyPrefix,
        bridge = bridge,
        boundsHolder = tileBoundsHolder
    )
    val tileBadge = smartHubChipBadgeInfo(tile, bridge.launcherState, badgesByPackage)
    val isTilePinned = when (tile) {
        is SmartHubTileItem.AppTile -> tile.isPinned
        is SmartHubTileItem.ShortcutTile -> tile.isPinned
        is SmartHubTileItem.ContactTile -> tile.isPinned
        else -> false
    }
    val isTileLinked = (tile as? SmartHubTileItem.FolderTile)?.isLinked == true
    val shortcutTile = tile as? SmartHubTileItem.ShortcutTile
    val hasShortcutOwner = shortcutTile != null && !LauncherBuiltinShortcuts.isBuiltin(shortcutTile.shortcut)
    val shortcutOwnerIcon = if (hasShortcutOwner) {
        shortcutTile?.let { bridge.appIconByPackage[it.shortcut.packageName] }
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
            .smartHubTileClickAndDrag(
                tileKey = "${boundsKeyPrefix}_chip_${tile.uniqueKey}",
                tile = tile,
                bridge = bridge,
                boundsHolder = tileBoundsHolder,
                onClick = {
                    onAfterClick()
                    triggerSmartHubTileClick(tile, tileBoundsHolder.rect, bridge)
                },
                onFallbackLongPress = {
                    triggerSmartHubTileLongPress(tile, tileBoundsHolder.rect, bridge)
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
            SmartHubTileIcon(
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
internal fun SmartHubTileIcon(
    tile: SmartHubTileItem,
    size: Dp,
    bridge: SmartHubBridge,
    iconShape: IconShapeOption,
    showBadges: Boolean
) {
    when (tile) {
        is SmartHubTileItem.AppTile -> AppIconImage(
            app = tile.app,
            size = size,
            iconShape = iconShape,
            showNotificationBadge = showBadges,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is SmartHubTileItem.ShortcutTile -> PinnedShortcutIcon(
            shortcut = tile.shortcut,
            icon = bridge.shortcutIcons[tile.shortcut.id],
            parentAppIcon = bridge.appIconByPackage[tile.shortcut.packageName],
            size = size,
            iconShape = iconShape,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is SmartHubTileItem.ContactTile -> ContactAvatarIcon(
            displayName = tile.contact.displayName,
            photo = bridge.cachedContactPhotos[tile.contact.lookupKey],
            size = size,
            iconShape = iconShape,
            showBadge = showBadges,
            contactLookupKey = tile.contact.lookupKey,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is SmartHubTileItem.FolderTile -> FolderPreviewIcon(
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

internal class SmartHubBoundsHolder {
    var rect: Rect? = null
    var coords: LayoutCoordinates? = null
    var rootPosition: Offset = Offset.Zero
}

internal fun smartHubTileToDragPayload(tile: SmartHubTileItem): DragPayload = when (tile) {
    is SmartHubTileItem.AppTile -> DragPayload.DrawerApp(tile.app.key)
    is SmartHubTileItem.ShortcutTile -> DragPayload.DrawerShortcut(tile.shortcut.id)
    is SmartHubTileItem.ContactTile -> DragPayload.DrawerContact(tile.contact.lookupKey)
    is SmartHubTileItem.FolderTile -> DragPayload.DrawerFolder(tile.folder.id)
}

@Composable
internal fun Modifier.smartHubTileClickAndDrag(
    tileKey: String,
    tile: SmartHubTileItem,
    bridge: SmartHubBridge,
    boundsHolder: SmartHubBoundsHolder,
    onClick: () -> Unit,
    onFallbackLongPress: () -> Unit,
    overrideShortLongPress: (() -> Unit)? = null
): Modifier {
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val latestTile by rememberUpdatedState(tile)
    val latestBridge by rememberUpdatedState(bridge)
    val latestFallback by rememberUpdatedState(onFallbackLongPress)
    val latestOverrideShort by rememberUpdatedState(overrideShortLongPress)
    val surfaceBounds = remember(tileKey) { SmartHubBoundsHolder() }

    return this
        .onGloballyPositioned { coords ->
            surfaceBounds.coords = coords
            surfaceBounds.rootPosition = coords.positionInRoot()
        }
        .clickable(onClick = onClick)
        .pointerInput(tileKey) {
            var movedDistance = 0f
            var lastRootPos = Offset.Zero
            detectDragGesturesAfterLongPress(
                onDragStart = { localOffset ->
                    movedDistance = 0f
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val startCb = latestBridge.onStartDrag
                    if (startCb != null) {
                        val activeCoords = surfaceBounds.coords?.takeIf { it.isAttached }
                            ?: boundsHolder.coords?.takeIf { it.isAttached }
                        val startRoot = activeCoords?.localToRoot(localOffset)
                            ?: (surfaceBounds.rootPosition + localOffset)
                        lastRootPos = startRoot
                        startCb(smartHubTileToDragPayload(latestTile), startRoot)
                        latestOverrideShort?.invoke()
                    } else {
                        latestFallback()
                    }
                },
                onDrag = { change, dragAmount ->
                    if (latestBridge.onStartDrag != null) {
                        change.consume()
                        val activeCoords = surfaceBounds.coords?.takeIf { it.isAttached }
                            ?: boundsHolder.coords?.takeIf { it.isAttached }
                        val curRoot = activeCoords?.localToRoot(change.position)
                        val rootDelta = if (curRoot != null) {
                            val d = curRoot - lastRootPos
                            lastRootPos = curRoot
                            d
                        } else {
                            dragAmount
                        }
                        movedDistance += rootDelta.getDistance()
                        latestBridge.onDragDelta?.invoke(rootDelta)
                    }
                },
                onDragEnd = {
                    if (latestBridge.onStartDrag != null) {
                        latestBridge.onEndDrag?.invoke(movedDistance < dragSlopPx)
                    }
                },
                onDragCancel = {
                    if (latestBridge.onStartDrag != null) {
                        latestBridge.onCancelDrag?.invoke()
                    }
                }
            )
        }
}

@Composable
private fun rememberSmartHubFolderDropTracking(
    tile: SmartHubTileItem,
    boundsKeyPrefix: String,
    bridge: SmartHubBridge,
    boundsHolder: SmartHubBoundsHolder
): Pair<Boolean, (Rect) -> Unit> {
    val isCurrentHomePage = LocalIsCurrentHomePage.current
    val dropFolderId = (tile as? SmartHubTileItem.FolderTile)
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
        if (folderBoundsKey != null && dropFolderId != null) {
            if (isCurrentHomePage && r.width > 4f && r.height > 4f) {
                bridge.onRegisterFolderBounds(folderBoundsKey, dropFolderId, r)
            } else {
                bridge.onUnregisterFolderBounds(folderBoundsKey)
            }
        }
    }
    return isDropHighlighted to onPositioned
}

internal fun triggerSmartHubTileClick(
    tile: SmartHubTileItem,
    bounds: Rect?,
    bridge: SmartHubBridge
) {
    when (tile) {
        is SmartHubTileItem.AppTile -> bridge.onLaunchApp(tile.app)
        is SmartHubTileItem.ShortcutTile -> bridge.onLaunchShortcut(tile.shortcut)
        is SmartHubTileItem.ContactTile -> bridge.onOpenContact(tile.contact)
        is SmartHubTileItem.FolderTile -> bridge.onOpenFolder(tile.folder, bounds)
    }
}

internal fun triggerSmartHubTileLongPress(
    tile: SmartHubTileItem,
    bounds: Rect?,
    bridge: SmartHubBridge
) {
    when (tile) {
        is SmartHubTileItem.AppTile -> bridge.onLongPressApp(tile.app, bounds)
        is SmartHubTileItem.ShortcutTile -> bridge.onLongPressShortcut(tile.shortcut, bounds)
        is SmartHubTileItem.ContactTile -> bridge.onLongPressContact(tile.contact, bounds)
        is SmartHubTileItem.FolderTile -> bridge.onLongPressFolder(tile.folder, bounds)
    }
}
