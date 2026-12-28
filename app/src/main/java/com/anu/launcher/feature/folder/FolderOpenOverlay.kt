package com.anu.launcher.feature.folder
import com.anu.launcher.core.ui.AnchoredOverlayBox
import com.anu.launcher.core.ui.LauncherPopupMenu
import com.anu.launcher.core.ui.LauncherPopupMenuDivider
import com.anu.launcher.core.ui.LauncherPopupMenuItem
import com.anu.launcher.core.ui.LocalIconLabelStyle
import com.anu.launcher.feature.home.FolderWidgetCard

import com.anu.launcher.ui.theme.PillShape
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.FrequentEntry
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState

private class FolderPopupBoundsHolder {
    var rect: Rect? = null
}

/**
 * In-window Folder overlay displaying live hosted widgets (if any), nested subfolders, and
 * apps/shortcuts/contacts sorted by Name, Usage, or User-defined order with configurable grid columns.
 */
@Stable
class FolderOverlayDragCallbacks(
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit
)

@Stable
class FolderOverlayWidgetCallbacks(
    val onAddWidget: () -> Unit,
    val onResizeWidget: (folderWidgetId: String, deltaDp: Int) -> Unit,
    val onOpenWidgetSettings: (appWidgetId: Int) -> Unit,
    val onToggleWidgetPadding: (folderWidgetId: String) -> Unit,
    val onMoveWidgetToHome: (folderWidgetId: String) -> Unit,
    val onRebindWidget: (FolderWidget) -> Unit,
    val onRemoveWidget: (folderWidgetId: String) -> Unit
)

@Stable
class FolderOverlayMenuCallbacks(
    val onRename: () -> Unit,
    val onManageItems: () -> Unit,
    val onCreateSubfolder: (() -> Unit)? = null,
    val onFolderSettings: () -> Unit = {},
    val onUpdateCustomOrder: (List<String>) -> Unit = {},
    val onLinkToggle: () -> Unit,
    val onDeleteOrUnlink: () -> Unit,
    val onDeleteEverywhere: (() -> Unit)? = null,
    val onResetFrequent: (() -> Unit)? = null,
    val onPreviewAllNotifications: (() -> Unit)? = null,
    val onClearAllNotifications: (() -> Unit)? = null,
    val onRequestNotificationAccess: (() -> Unit)? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderOpenOverlay(
    folder: LauncherFolder,
    launcherState: LauncherState,
    isLinked: Boolean,
    location: FolderLocation,
    parentFolderName: String? = null,
    onNavigateBackToParent: (() -> Unit)? = null,
    isDraggingOutOfFolder: Boolean,
    heldFolderTileKey: String? = null,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    smartFrequentEntries: List<FrequentEntry> = emptyList(),
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    initialReorderMode: Boolean = false,
    onReorderModeConsumed: () -> Unit = {},
    hasNotificationAccess: Boolean = true,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit = {},
    dragCallbacks: FolderOverlayDragCallbacks,
    widgetCallbacks: FolderOverlayWidgetCallbacks,
    menuCallbacks: FolderOverlayMenuCallbacks
) {
    val settings = launcherState.settings
    val showFolderSections = settings.showFolderSections
    val showSmartFolderSections = settings.showFrequentFolderSections
    val defaultFolderColumns = settings.folderColumns
    val defaultFolderRows = settings.folderRows
    val defaultFolderSortMode = settings.folderSortMode
    val iconSizePercent = settings.iconSizePercent
    val iconShape = settings.iconShape
    val defaultWidgetPaddingDp = settings.widgetPaddingDp
    val pinnedShortcuts = launcherState.pinnedShortcuts
    val cachedContacts = launcherState.cachedContacts

    val onStartFolderDrag = dragCallbacks.onStartDrag
    val onEndFolderDrag = dragCallbacks.onEndDrag

    val onAddWidgetClick = widgetCallbacks.onAddWidget
    val onResizeFolderWidget = widgetCallbacks.onResizeWidget
    val onOpenFolderWidgetSettings = widgetCallbacks.onOpenWidgetSettings
    val onToggleFolderWidgetPadding = widgetCallbacks.onToggleWidgetPadding
    val onMoveFolderWidgetToHome = widgetCallbacks.onMoveWidgetToHome
    val onRebindFolderWidget = widgetCallbacks.onRebindWidget
    val onRemoveFolderWidget = widgetCallbacks.onRemoveWidget

    val onRenameClick = menuCallbacks.onRename
    val onManageAppsClick = menuCallbacks.onManageItems
    val onCreateSubfolderClick = menuCallbacks.onCreateSubfolder
    val onFolderSettingsClick = menuCallbacks.onFolderSettings
    val onUpdateCustomOrder = menuCallbacks.onUpdateCustomOrder
    val onLinkToggle = menuCallbacks.onLinkToggle
    val onDeleteOrUnlinkClick = menuCallbacks.onDeleteOrUnlink
    val onDeleteEverywhereClick = menuCallbacks.onDeleteEverywhere
    val onResetFrequentClick = menuCallbacks.onResetFrequent
    val onPreviewAllNotificationsClick = menuCallbacks.onPreviewAllNotifications
    val onClearAllNotificationsClick = menuCallbacks.onClearAllNotifications
    val onRequestNotificationAccessClick = menuCallbacks.onRequestNotificationAccess

    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isOtherSmart = SmartFolders.isOtherAppsFolder(folder.id)
    val isEditLocked = launcherState.settings.lockLayoutEditing
    val rawColumns = FolderGridConfig.sanitizeColumns(folder.gridColumns ?: defaultFolderColumns)
    val effectiveColumns = if (rawColumns == FolderGridConfig.AUTO_COLUMNS) {
        launcherState.settings.drawerColumns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    } else {
        rawColumns
    }
    val effectiveRows = FolderGridConfig.sanitizeRows(folder.gridRows ?: defaultFolderRows)
    val effectiveSortMode = when {
        isOtherSmart -> when (folder.sortMode ?: defaultFolderSortMode) {
            FolderSortMode.USAGE -> FolderSortMode.USAGE
            else -> FolderSortMode.NAME
        }
        isSmart -> when (folder.sortMode ?: defaultFolderSortMode) {
            FolderSortMode.NAME -> FolderSortMode.NAME
            else -> FolderSortMode.USAGE
        }
        else -> folder.sortMode ?: defaultFolderSortMode
    }
    val nowMillis = remember(folder.id, launcherState.usageStats) { System.currentTimeMillis() }
    val orderedSmartEntries = remember(
        isSmart,
        isNotifSmart,
        isOtherSmart,
        folder.appKeys,
        smartFrequentEntries,
        effectiveSortMode,
        appsByKey,
        pinnedShortcuts,
        launcherState.folders,
        launcherState.usageStats,
        nowMillis
    ) {
        if (!isSmart) {
            emptyList()
        } else if (isNotifSmart) {
            val baseApps = folder.appKeys.mapNotNull { appsByKey[it] }
            val ordered = if (effectiveSortMode == FolderSortMode.NAME) {
                baseApps.sortedBy { it.label.lowercase() }
            } else {
                baseApps
            }
            ordered.map { FrequentEntry.App(it.key) }
        } else if (isOtherSmart) {
            val baseApps = folder.appKeys.mapNotNull { appsByKey[it] }
            val ordered = if (effectiveSortMode == FolderSortMode.USAGE) {
                baseApps.sortedWith(
                    compareByDescending<AppInfo> { launcherState.usageStats[it.key]?.frecencyScore(nowMillis) ?: 0.0 }
                        .thenBy { it.label.lowercase() }
                )
            } else {
                baseApps.sortedBy { it.label.lowercase() }
            }
            ordered.map { FrequentEntry.App(it.key) }
        } else if (effectiveSortMode != FolderSortMode.NAME) {
            smartFrequentEntries
        } else {
            smartFrequentEntries.sortedBy { entry ->
                when (entry) {
                    is FrequentEntry.App -> appsByKey[entry.appKey]?.label.orEmpty().lowercase()
                    is FrequentEntry.Shortcut -> pinnedShortcuts[entry.shortcutId]?.label.orEmpty().lowercase()
                    is FrequentEntry.Contact -> entry.contact.displayName.lowercase()
                    is FrequentEntry.Folder -> launcherState.folders[entry.folderId]?.name.orEmpty().lowercase()
                }
            }
        }
    }
    val effectiveShowSections = when {
        isNotifSmart || isOtherSmart -> false
        isSmart -> showSmartFolderSections
        else -> folder.showSections ?: showFolderSections
    }

    val resolvedAppIconByPackage = remember(appIconByPackage, appsByKey) {
        appIconByPackage.ifEmpty { appsByKey.values.associate { it.packageName to it.icon } }
    }
    val childFolders = remember(folder.childFolderIds, launcherState.folders) {
        folder.childFolderIds.mapNotNull { launcherState.folders[it] }
    }
    val folderApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }
    }
    val folderShortcuts = remember(folder.shortcutIds, pinnedShortcuts) {
        folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }
    }
    val folderContacts = remember(folder.contactLookupKeys, cachedContacts) {
        folder.contactLookupKeys.mapNotNull { cachedContacts[it] }
    }
    val uninstalledRememberedCount = remember(folder.appKeys, appsByKey) {
        if (isSmart) 0 else folder.appKeys.count { it !in appsByKey }
    }

    val baseIconDp = when {
        effectiveColumns >= 6 -> 36.dp
        effectiveColumns == 5 -> 40.dp
        effectiveColumns == 3 -> 52.dp
        else -> 46.dp
    }
    val maxIconDp = when {
        effectiveColumns >= 6 -> 52.dp
        effectiveColumns == 5 -> 60.dp
        else -> 76.dp
    }
    val folderIconSize = (baseIconDp * (iconSizePercent / 100f)).coerceIn(28.dp, maxIconDp)

    var editingWidgetId by remember(folder.id) { mutableStateOf<String?>(null) }
    var overflowMenuExpanded by remember(folder.id) { mutableStateOf(false) }
    var isReordering by remember(folder.id) { mutableStateOf(initialReorderMode && !isSmart && !isEditLocked) }
    var selectedReorderToken by remember(folder.id) { mutableStateOf<String?>(null) }
    var inFolderDragToken by remember(folder.id) { mutableStateOf<String?>(null) }
    val folderPopupBoundsHolder = remember(folder.id) { FolderPopupBoundsHolder() }
    val canDirectDragReorder = !isSmart && !isEditLocked && !isReordering && effectiveSortMode == FolderSortMode.USER_DEFINED
    LaunchedEffect(isEditLocked) {
        if (isEditLocked) {
            isReordering = false
            selectedReorderToken = null
        }
    }
    LaunchedEffect(folder.id, initialReorderMode, isEditLocked) {
        if (initialReorderMode) {
            if (!isSmart && !isEditLocked) {
                isReordering = true
            }
            onReorderModeConsumed()
        }
    }

    val sortedUnifiedTiles = remember(
        childFolders,
        folderApps,
        folderShortcuts,
        folderContacts,
        effectiveSortMode,
        folder.customItemOrder,
        launcherState.usageStats,
        nowMillis
    ) {
        val raw = buildList<RegularFolderTile> {
            childFolders.forEach { add(RegularFolderTile.SubfolderTile(it)) }
            folderApps.forEach { add(RegularFolderTile.AppTile(it)) }
            folderShortcuts.forEach { add(RegularFolderTile.ShortcutTile(it)) }
            folderContacts.forEach { add(RegularFolderTile.ContactTile(it)) }
        }
        sortFolderTiles(
            tiles = raw,
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }

    val needsSectionedLists = !isSmart && effectiveShowSections && !isReordering
    val sortedSubfolders = remember(needsSectionedLists, childFolders, effectiveSortMode, folder.customItemOrder, launcherState.usageStats, nowMillis) {
        if (!needsSectionedLists) emptyList()
        else sortFolderTiles(
            tiles = childFolders.map { RegularFolderTile.SubfolderTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedApps = remember(needsSectionedLists, folderApps, effectiveSortMode, folder.customItemOrder, launcherState.usageStats, nowMillis) {
        if (!needsSectionedLists) emptyList()
        else sortFolderTiles(
            tiles = folderApps.map { RegularFolderTile.AppTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedShortcuts = remember(needsSectionedLists, folderShortcuts, effectiveSortMode, folder.customItemOrder, launcherState.usageStats, nowMillis) {
        if (!needsSectionedLists) emptyList()
        else sortFolderTiles(
            tiles = folderShortcuts.map { RegularFolderTile.ShortcutTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedContacts = remember(needsSectionedLists, folderContacts, effectiveSortMode, folder.customItemOrder, launcherState.usageStats, nowMillis) {
        if (!needsSectionedLists) emptyList()
        else sortFolderTiles(
            tiles = folderContacts.map { RegularFolderTile.ContactTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }

    val moveOrderToken: (String, Int) -> Unit = { token, delta ->
        val currentTokens = sortedUnifiedTiles.map { it.orderToken }.toMutableList()
        val idx = currentTokens.indexOf(token)
        val target = (idx + delta).coerceIn(0, (currentTokens.size - 1).coerceAtLeast(0))
        if (idx >= 0 && idx != target) {
            val moved = currentTokens.removeAt(idx)
            currentTokens.add(target, moved)
            onUpdateCustomOrder(currentTokens)
        }
    }

    val swapOrMoveTokens: (String, String) -> Unit = { fromToken, toToken ->
        val currentTokens = sortedUnifiedTiles.map { it.orderToken }.toMutableList()
        val fromIdx = currentTokens.indexOf(fromToken)
        val toIdx = currentTokens.indexOf(toToken)
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            val moved = currentTokens.removeAt(fromIdx)
            currentTokens.add(toIdx, moved)
            onUpdateCustomOrder(currentTokens)
        }
    }

    val hasAnyContent = if (isSmart) {
        orderedSmartEntries.isNotEmpty()
    } else {
        folder.widgets.isNotEmpty() || sortedUnifiedTiles.isNotEmpty()
    }

    // Keep modifier node structure constant across drag states so active pointerInput is never cancelled
    val baseOverlayPalette = LocalLauncherPalette.current
    val folderSurfaceOverride = LocalSurfaceColorOverrides.current.folder
    val overlayPalette = remember(baseOverlayPalette, folderSurfaceOverride) {
        baseOverlayPalette.withSurfaceOverride(LauncherSurfaceTarget.FOLDER, folderSurfaceOverride)
    }
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val labelSizeSp = LocalIconLabelStyle.current.sizeSp.coerceIn(
        IconAppearanceConfig.MIN_LABEL_SIZE_SP,
        IconAppearanceConfig.MAX_LABEL_SIZE_SP
    )
    val showLabelBg = LocalIconLabelStyle.current.showBackground
    var measuredTileRowHeightPx by remember(
        folder.id,
        effectiveColumns,
        folderIconSize,
        labelSizeSp,
        showLabelBg
    ) { mutableIntStateOf(0) }
    val labelLineHeightDp = with(density) { (labelSizeSp + 3).sp.toDp() } + if (showLabelBg) 2.dp else 0.dp
    val exactRowHeightDp = if (measuredTileRowHeightPx > 0) {
        with(density) { measuredTileRowHeightPx.toDp() }
    } else {
        // Exact tile height: 6.dp top + folderIconSize + 5.dp spacer + 1-line label + 6.dp bottom
        folderIconSize + 17.dp + labelLineHeightDp
    }
    val folderContentMaxHeightDp = if (effectiveRows in FolderGridConfig.MIN_ROWS..FolderGridConfig.MAX_ROWS) {
        (exactRowHeightDp * effectiveRows + 10.dp * (effectiveRows - 1)).coerceIn(72.dp, 620.dp)
    } else {
        500.dp
    }
    val folderPopupMaxHeightDp = if (effectiveRows in FolderGridConfig.MIN_ROWS..FolderGridConfig.MAX_ROWS) {
        (folderContentMaxHeightDp + 132.dp).coerceIn(200.dp, 740.dp)
    } else {
        620.dp
    }
    val onFirstRowMeasured: (Int) -> Unit = { h ->
        if (h > 0 && h != measuredTileRowHeightPx) {
            measuredTileRowHeightPx = h
        }
    }
    val folderPopupHeightFraction = if (effectiveRows >= 6) 0.84f else 0.74f

    val folderPopupShape = folderSurfaceOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = heldFolderTileKey != null || inFolderDragToken != null,
        touchPosition = touchPosition,
        isHiddenForDrag = isDraggingOutOfFolder,
        maxPopupWidth = 396.dp,
        maxPopupHeightFraction = folderPopupHeightFraction,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .heightIn(max = folderPopupMaxHeightDp)
                .onGloballyPositioned { folderPopupBoundsHolder.rect = it.boundsInRoot() },
            shape = folderPopupShape,
            color = Color.Transparent,
            shadowElevation = if (overlayPalette.isTransparentTheme) 0.dp else 16.dp
        ) {
            val folderHasWallpaperBlur = LocalWallpaperBlurRenderState.current.isEnabled
            ProvideSurfaceTextScale(LauncherSurfaceTarget.FOLDER) {
            com.anu.launcher.ui.theme.ProvideSurfacePalette(overlayPalette) {
            CompositionLocalProvider(
                LocalParentHasWallpaperBlur provides folderHasWallpaperBlur
            ) {
            Column(
                modifier = Modifier
                    .wallpaperBlurBackdrop(
                        shape = folderPopupShape,
                        enabled = true,
                        ignoreParentBlur = true
                    )
                    .frostedGlassSurface(
                        palette = overlayPalette,
                        shape = folderPopupShape,
                        surfaceColor = overlayPalette.dialogSurface,
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (parentFolderName != null && onNavigateBackToParent != null) {
                        IconButton(
                            onClick = {
                                isReordering = false
                                selectedReorderToken = null
                                onNavigateBackToParent()
                            },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(overlayPalette.cardSurfaceSubtle)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_up),
                                contentDescription = "Back to $parentFolderName",
                                tint = overlayPalette.textPrimary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (isRtl) 90f else -90f)
                            )
                        }
                    }

                    if (!isSmart) {
                        Box(modifier = Modifier.padding(end = 10.dp)) {
                            FolderPreviewIcon(
                                folder = folder,
                                appsByKey = appsByKey,
                                isLinked = isLinked,
                                size = 36.dp,
                                iconShape = iconShape,
                                pinnedShortcuts = pinnedShortcuts,
                                shortcutIcons = shortcutIcons,
                                cachedContacts = cachedContacts,
                                cachedContactPhotos = cachedContactPhotos
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (parentFolderName != null) {
                            Text(
                                text = parentFolderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = overlayPalette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (inFolderDragToken != null && !isDraggingOutOfFolder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Drag to reorder • Drag outside to move",
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (heldFolderTileKey != null && !isDraggingOutOfFolder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Drag out to move • Release for options",
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (isNotifSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(overlayPalette.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_notifications),
                                    contentDescription = null,
                                    tint = overlayPalette.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Live active notifications",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.onPrimaryContainer
                                )
                            }
                        } else if (isOtherSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(overlayPalette.secondaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_apps),
                                    contentDescription = null,
                                    tint = overlayPalette.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Uncategorized apps • Not in any folder",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.onSecondaryContainer
                                )
                            }
                        } else if (isSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(overlayPalette.tertiaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = overlayPalette.onTertiaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Frecency • Frequency & recency blend",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.onTertiaryContainer
                                )
                            }
                        } else if (isLinked) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(overlayPalette.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_link),
                                    contentDescription = null,
                                    tint = overlayPalette.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Linked in Home & Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.onPrimaryContainer
                                )
                            }
                        } else if (uninstalledRememberedCount > 0) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "$uninstalledRememberedCount uninstalled app${if (uninstalledRememberedCount == 1) "" else "s"} remembered",
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.textMuted
                            )
                        }
                    }

                    if (isNotifSmart && onPreviewAllNotificationsClick != null) {
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(PillShape)
                                .background(overlayPalette.primaryContainer)
                                .clickable {
                                    onDismiss()
                                    onPreviewAllNotificationsClick()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Preview all",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = overlayPalette.onPrimaryContainer
                            )
                        }
                    }

                    Box {
                        val palette = LocalLauncherPalette.current
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                tint = palette.textSecondary
                            )
                        }

                        LauncherPopupMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                            alignment = Alignment.TopEnd
                        ) {
                            if (isNotifSmart && onPreviewAllNotificationsClick != null) {
                                LauncherPopupMenuItem(
                                    text = "Preview all notifications",
                                    iconRes = R.drawable.ic_notifications,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDismiss()
                                        onPreviewAllNotificationsClick()
                                    }
                                )
                            }
                            LauncherPopupMenuItem(
                                text = "Folder settings",
                                iconRes = R.drawable.ic_settings,
                                onClick = {
                                    overflowMenuExpanded = false
                                    isReordering = false
                                    selectedReorderToken = null
                                    onFolderSettingsClick()
                                }
                            )

                            if (!isSmart && !isEditLocked) {
                                if (sortedUnifiedTiles.size >= 2) {
                                    LauncherPopupMenuItem(
                                        text = if (isReordering) "Finish reordering" else "Reorder items",
                                        iconRes = if (isReordering) R.drawable.ic_check else R.drawable.ic_drag_handle,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            isReordering = !isReordering
                                            selectedReorderToken = null
                                        }
                                    )
                                }
                                LauncherPopupMenuDivider()
                                LauncherPopupMenuItem(
                                    text = "Add / manage items",
                                    iconRes = R.drawable.ic_add,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onManageAppsClick()
                                    }
                                )
                                if (onCreateSubfolderClick != null) {
                                    LauncherPopupMenuItem(
                                        text = "Create subfolder",
                                        iconRes = R.drawable.ic_folder,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onCreateSubfolderClick()
                                        }
                                    )
                                }
                                LauncherPopupMenuItem(
                                    text = stringResource(R.string.add_widget_to_folder),
                                    iconRes = R.drawable.ic_widgets,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onAddWidgetClick()
                                    }
                                )
                                LauncherPopupMenuItem(
                                    text = "Rename folder",
                                    iconRes = R.drawable.ic_edit,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onRenameClick()
                                    }
                                )
                                LauncherPopupMenuDivider()
                            }

                            if (!isEditLocked && !isLinked) {
                                val linkLabel = if (location == FolderLocation.DRAWER) {
                                    if (isSmart) "Pin to Home" else "Link to Home"
                                } else {
                                    if (isSmart) "Show in Drawer" else "Link to Drawer"
                                }
                                val linkIcon = when {
                                    !isSmart -> R.drawable.ic_link
                                    location == FolderLocation.DRAWER -> R.drawable.ic_home
                                    else -> R.drawable.ic_apps
                                }
                                LauncherPopupMenuItem(
                                    text = linkLabel,
                                    iconRes = linkIcon,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onLinkToggle()
                                    }
                                )
                            }

                            if (!isEditLocked && (isLinked || isSmart)) {
                                val unlinkLabel = if (location == FolderLocation.HOME) {
                                    "Remove"
                                } else {
                                    if (isSmart) "Hide in Drawer" else "Remove"
                                }
                                LauncherPopupMenuItem(
                                    text = unlinkLabel,
                                    iconRes = R.drawable.ic_close,
                                    tint = palette.warning,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDeleteOrUnlinkClick()
                                    }
                                )
                            }

                            if (isNotifSmart && onClearAllNotificationsClick != null && hasAnyContent) {
                                LauncherPopupMenuItem(
                                    text = "Clear all notifications",
                                    iconRes = R.drawable.ic_delete,
                                    tint = palette.danger,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onClearAllNotificationsClick()
                                    }
                                )
                            } else if (isSmart && !isNotifSmart && !isOtherSmart && onResetFrequentClick != null && hasAnyContent) {
                                LauncherPopupMenuItem(
                                    text = "Reset frequent history",
                                    iconRes = R.drawable.ic_delete,
                                    tint = palette.danger,
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onResetFrequentClick()
                                    }
                                )
                            } else if (!isSmart && !isEditLocked) {
                                val deleteAction = if (!isLinked) onDeleteOrUnlinkClick else onDeleteEverywhereClick
                                if (deleteAction != null) {
                                    LauncherPopupMenuItem(
                                        text = "Delete",
                                        iconRes = R.drawable.ic_delete,
                                        tint = palette.danger,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            deleteAction()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isReordering && !isSmart) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(overlayPalette.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selectedReorderToken == null) {
                                "Tap an item, then tap target or ◀ ▶"
                            } else {
                                "Move item with ◀ ▶ or tap destination"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = overlayPalette.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedReorderToken != null) {
                                IconButton(
                                    onClick = { selectedReorderToken?.let { moveOrderToken(it, -1) } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move earlier",
                                        tint = overlayPalette.onPrimaryContainer,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(if (isRtl) 90f else -90f)
                                    )
                                }
                                IconButton(
                                    onClick = { selectedReorderToken?.let { moveOrderToken(it, +1) } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move later",
                                        tint = overlayPalette.onPrimaryContainer,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(if (isRtl) -90f else 90f)
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    isReordering = false
                                    selectedReorderToken = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = overlayPalette.onPrimaryContainer)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasAnyContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isNotifSmart) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (!hasNotificationAccess) {
                                        "Enable Notification Access to see apps with active notifications here."
                                    } else {
                                        "No active notifications right now."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = overlayPalette.textMuted
                                )
                                if (!hasNotificationAccess && onRequestNotificationAccessClick != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onRequestNotificationAccessClick()
                                        }
                                    ) {
                                        Text("Enable Notification Access", color = overlayPalette.primary)
                                    }
                                }
                            }
                        } else if (isOtherSmart) {
                            Text(
                                text = "All your apps are already organized into folders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = overlayPalette.textMuted
                            )
                        } else if (isSmart) {
                            Text(
                                text = "Launch apps, shortcuts, or contacts and your most-used ones will appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = overlayPalette.textMuted
                            )
                        } else {
                            if (!isEditLocked) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    TextButton(onClick = onManageAppsClick) {
                                        Text("Add items to folder", color = overlayPalette.primary)
                                    }
                                    if (onCreateSubfolderClick != null) {
                                        TextButton(onClick = onCreateSubfolderClick) {
                                            Text("Create subfolder", color = overlayPalette.primary)
                                        }
                                    }
                                    TextButton(onClick = onAddWidgetClick) {
                                        Text("Add widget to folder", color = overlayPalette.primary)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        val rowSpacingDp = 10.dp
                        val canSnapWholeRows = !effectiveShowSections && (isSmart || folder.widgets.isEmpty())
                        val rawMaxContentDp = minOf(maxHeight, folderContentMaxHeightDp)
                        val resolvedContentMaxHeightDp = if (canSnapWholeRows && exactRowHeightDp > 0.dp) {
                            val maxFitRows = ((rawMaxContentDp + rowSpacingDp) / (exactRowHeightDp + rowSpacingDp))
                                .toInt()
                                .coerceAtLeast(1)
                            val targetRows = if (effectiveRows in FolderGridConfig.MIN_ROWS..FolderGridConfig.MAX_ROWS) {
                                minOf(effectiveRows, maxFitRows)
                            } else {
                                maxFitRows
                            }
                            (exactRowHeightDp * targetRows + rowSpacingDp * (targetRows - 1))
                                .coerceAtMost(maxHeight)
                        } else {
                            rawMaxContentDp
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = resolvedContentMaxHeightDp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        if (isSmart) {
                            if (effectiveShowSections) {
                                val smartFolders = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<FrequentEntry.Folder>()
                                }
                                val smartApps = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<FrequentEntry.App>()
                                }
                                val smartShortcuts = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<FrequentEntry.Shortcut>()
                                }
                                val smartContacts = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<FrequentEntry.Contact>()
                                }
                                val sections = buildList<Triple<String, Color, List<FrequentEntry>>> {
                                    if (smartFolders.isNotEmpty()) add(Triple("Folders", overlayPalette.secondary, smartFolders))
                                    if (smartApps.isNotEmpty()) add(Triple("Apps", overlayPalette.primary, smartApps))
                                    if (smartShortcuts.isNotEmpty()) add(Triple("Shortcuts", overlayPalette.tertiary, smartShortcuts))
                                    if (smartContacts.isNotEmpty()) add(Triple("Contacts", overlayPalette.secondary, smartContacts))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    sections.forEachIndexed { idx, (sectionTitle, accentColor, sectionEntries) ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = overlayPalette.divider)
                                        }
                                        Text(
                                            text = sectionTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                        SmartFolderEntriesGrid(
                                            entries = sectionEntries,
                                            columns = effectiveColumns,
                                            folderId = folder.id,
                                            location = location,
                                            heldFolderTileKey = heldFolderTileKey,
                                            folderIconSize = folderIconSize,
                                            iconShape = iconShape,
                                            appsByKey = appsByKey,
                                            appIconByPackage = resolvedAppIconByPackage,
                                            pinnedShortcuts = pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContacts = cachedContacts,
                                            cachedContactPhotos = cachedContactPhotos,
                                            onDismiss = onDismiss,
                                            onLaunchApp = onLaunchApp,
                                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                            onOpenContact = onOpenContact,
                                            allFolders = launcherState.folders,
                                            onOpenSubfolder = onOpenSubfolder,
                                            onStartFolderDrag = onStartFolderDrag,
                                            onEndFolderDrag = onEndFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
                                        )
                                    }
                                }
                            } else {
                                SmartFolderEntriesGrid(
                                    entries = orderedSmartEntries,
                                    columns = effectiveColumns,
                                    folderId = folder.id,
                                    location = location,
                                    heldFolderTileKey = heldFolderTileKey,
                                    folderIconSize = folderIconSize,
                                    iconShape = iconShape,
                                    appsByKey = appsByKey,
                                    appIconByPackage = resolvedAppIconByPackage,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContacts = cachedContacts,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onDismiss = onDismiss,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    allFolders = launcherState.folders,
                                    onOpenSubfolder = onOpenSubfolder,
                                    onStartFolderDrag = onStartFolderDrag,
                                    onEndFolderDrag = onEndFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
                                )
                            }
                        } else {
                            // Live widgets inside this folder
                            if (folder.widgets.isNotEmpty()) {
                                if (effectiveShowSections) {
                                    Text(
                                        text = "Widgets",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = overlayPalette.primary,
                                        modifier = Modifier.padding(start = 2.dp)
                                    )
                                }
                                folder.widgets.forEach { fw ->
                                    key(fw.id) {
                                        FolderWidgetCard(
                                            folderWidget = fw,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            isEditing = !isEditLocked && editingWidgetId == fw.id,
                                            paddingDp = when (fw.removePadding) {
                                                true -> 0
                                                false -> defaultWidgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                                                null -> defaultWidgetPaddingDp
                                            },
                                            onLongPress = { if (!isEditLocked) editingWidgetId = fw.id },
                                            onFinishEdit = { editingWidgetId = null },
                                            onResizeDeltaDp = { delta ->
                                                onResizeFolderWidget(fw.id, delta)
                                            },
                                            onWidgetSettingsClick = {
                                                editingWidgetId = null
                                                onOpenFolderWidgetSettings(fw.appWidgetId)
                                            },
                                            onToggleRemovePadding = {
                                                onToggleFolderWidgetPadding(fw.id)
                                            },
                                            onMoveToHome = {
                                                editingWidgetId = null
                                                onMoveFolderWidgetToHome(fw.id)
                                            },
                                            onRebindWidgetClick = { onRebindFolderWidget(fw) },
                                            onRemove = {
                                                if (editingWidgetId == fw.id) editingWidgetId = null
                                                onRemoveFolderWidget(fw.id)
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Long-press a folder widget to resize, move to Home, or remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.textHint
                                )
                                if (effectiveShowSections && sortedUnifiedTiles.isNotEmpty()) {
                                    HorizontalDivider(color = overlayPalette.divider)
                                }
                            }

                            if (sortedUnifiedTiles.isNotEmpty()) {
                                val handleTileTapInReorder: (String) -> Unit = { tappedToken ->
                                    val prev = selectedReorderToken
                                    when {
                                        prev == null -> selectedReorderToken = tappedToken
                                        prev == tappedToken -> selectedReorderToken = null
                                        else -> {
                                            swapOrMoveTokens(prev, tappedToken)
                                            selectedReorderToken = null
                                        }
                                    }
                                }

                                if (effectiveShowSections && !isReordering) {
                                    val tileSections = buildList<Triple<String, Color, List<RegularFolderTile>>> {
                                        if (sortedSubfolders.isNotEmpty()) {
                                            add(Triple("Folders", overlayPalette.primary, sortedSubfolders))
                                        }
                                        if (sortedApps.isNotEmpty()) {
                                            add(Triple("Apps", overlayPalette.primary, sortedApps))
                                        }
                                        if (sortedShortcuts.isNotEmpty()) {
                                            add(Triple("Shortcuts", overlayPalette.tertiary, sortedShortcuts))
                                        }
                                        if (sortedContacts.isNotEmpty()) {
                                            add(Triple("Contacts", overlayPalette.secondary, sortedContacts))
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        tileSections.forEachIndexed { idx, (sectionTitle, accentColor, sectionTiles) ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = overlayPalette.divider)
                                            }
                                            Text(
                                                text = sectionTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accentColor,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                            RegularFolderTilesGrid(
                                                tiles = sectionTiles,
                                                columns = effectiveColumns,
                                                folderId = folder.id,
                                                launcherState = launcherState,
                                                location = location,
                                                heldFolderTileKey = heldFolderTileKey,
                                                isReordering = false,
                                                selectedReorderToken = null,
                                                onReorderTileTap = {},
                                                canDirectDragReorder = canDirectDragReorder,
                                                folderPopupBoundsProvider = { folderPopupBoundsHolder.rect },
                                                activeInFolderDragToken = inFolderDragToken,
                                                onInFolderDragTokenChange = { inFolderDragToken = it },
                                                onDirectReorderSwap = swapOrMoveTokens,
                                                folderIconSize = folderIconSize,
                                                iconShape = iconShape,
                                                appsByKey = appsByKey,
                                                appIconByPackage = resolvedAppIconByPackage,
                                                pinnedShortcuts = pinnedShortcuts,
                                                shortcutIcons = shortcutIcons,
                                                cachedContacts = cachedContacts,
                                                cachedContactPhotos = cachedContactPhotos,
                                                onDismiss = onDismiss,
                                                onLaunchApp = onLaunchApp,
                                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                                onOpenContact = onOpenContact,
                                                onOpenSubfolder = onOpenSubfolder,
                                                onStartFolderDrag = onStartFolderDrag,
                                                onEndFolderDrag = onEndFolderDrag,
                                                onMeasureFirstRowHeight = onFirstRowMeasured
                                            )
                                        }
                                    }
                                } else {
                                    RegularFolderTilesGrid(
                                        tiles = sortedUnifiedTiles,
                                        columns = effectiveColumns,
                                        folderId = folder.id,
                                        launcherState = launcherState,
                                        location = location,
                                        heldFolderTileKey = heldFolderTileKey,
                                        isReordering = isReordering,
                                        selectedReorderToken = selectedReorderToken,
                                        onReorderTileTap = handleTileTapInReorder,
                                        canDirectDragReorder = canDirectDragReorder,
                                        folderPopupBoundsProvider = { folderPopupBoundsHolder.rect },
                                        activeInFolderDragToken = inFolderDragToken,
                                        onInFolderDragTokenChange = { inFolderDragToken = it },
                                        onDirectReorderSwap = swapOrMoveTokens,
                                        folderIconSize = folderIconSize,
                                        iconShape = iconShape,
                                        appsByKey = appsByKey,
                                        appIconByPackage = resolvedAppIconByPackage,
                                        pinnedShortcuts = pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        onDismiss = onDismiss,
                                        onLaunchApp = onLaunchApp,
                                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                        onOpenContact = onOpenContact,
                                        onOpenSubfolder = onOpenSubfolder,
                                        onStartFolderDrag = onStartFolderDrag,
                                        onEndFolderDrag = onEndFolderDrag,
                                        onMeasureFirstRowHeight = onFirstRowMeasured
                                    )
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
    }
}
