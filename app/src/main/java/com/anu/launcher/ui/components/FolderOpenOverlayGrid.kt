package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface RegularFolderTile {
    val orderToken: String
    val sortLabel: String

    data class SubfolderTile(val subfolder: LauncherFolder) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forFolder(subfolder.id)
        override val sortLabel: String get() = subfolder.name
    }

    data class AppTile(val app: AppInfo) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forApp(app.key)
        override val sortLabel: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forShortcut(shortcut.id)
        override val sortLabel: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forContact(contact.lookupKey)
        override val sortLabel: String get() = contact.displayName
    }
}

internal fun sortFolderTiles(
    tiles: List<RegularFolderTile>,
    sortMode: FolderSortMode,
    customOrder: List<String>,
    launcherState: LauncherState,
    nowMillis: Long
): List<RegularFolderTile> {
    if (tiles.size <= 1) return tiles
    return when (sortMode) {
        FolderSortMode.NAME -> tiles.sortedBy { it.sortLabel.lowercase() }
        FolderSortMode.USAGE -> {
            val stats: Map<String, ItemUsageStats> = launcherState.usageStats
            tiles.sortedWith(
                compareByDescending<RegularFolderTile> { tile ->
                    when (tile) {
                        is RegularFolderTile.SubfolderTile -> launcherState.folderUsageScoreRecursive(tile.subfolder.id, nowMillis)
                        is RegularFolderTile.AppTile -> stats[tile.app.key]?.effectiveScore(nowMillis) ?: 0.0
                        is RegularFolderTile.ShortcutTile -> stats[MostUsedKeys.forShortcut(tile.shortcut.id)]?.effectiveScore(nowMillis) ?: 0.0
                        is RegularFolderTile.ContactTile -> stats[MostUsedKeys.forContact(tile.contact.lookupKey)]?.effectiveScore(nowMillis) ?: 0.0
                    }
                }.thenBy { it.sortLabel.lowercase() }
            )
        }
        FolderSortMode.USER_DEFINED -> {
            if (customOrder.isEmpty()) {
                tiles
            } else {
                val indexMap = customOrder.withIndex().associate { (i, tok) -> tok to i }
                tiles.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<RegularFolderTile>> { indexMap[it.value.orderToken] ?: Int.MAX_VALUE }
                            .thenBy { it.index }
                    )
                    .map { it.value }
            }
        }
    }
}

private fun regularFolderTilePayload(
    tile: RegularFolderTile,
    folderId: String,
    location: FolderLocation
): DragPayload = when (tile) {
    is RegularFolderTile.SubfolderTile -> DragPayload.FolderSubfolder(
        parentFolderId = folderId,
        childFolderId = tile.subfolder.id,
        fromLocation = location
    )
    is RegularFolderTile.AppTile -> DragPayload.FolderApp(
        folderId = folderId,
        appKey = tile.app.key,
        fromLocation = location,
        isSmartFolder = false
    )
    is RegularFolderTile.ShortcutTile -> DragPayload.FolderShortcut(
        folderId = folderId,
        shortcutId = tile.shortcut.id,
        fromLocation = location,
        isSmartFolder = false
    )
    is RegularFolderTile.ContactTile -> DragPayload.FolderContact(
        folderId = folderId,
        lookupKey = tile.contact.lookupKey,
        fromLocation = location,
        isSmartFolder = false
    )
}

private fun regularFolderTileKey(
    tile: RegularFolderTile,
    folderId: String
): String = when (tile) {
    is RegularFolderTile.SubfolderTile -> "folder_sub:$folderId:${tile.subfolder.id}"
    is RegularFolderTile.AppTile -> "folder_app:$folderId:${tile.app.key}"
    is RegularFolderTile.ShortcutTile -> "folder_sc:$folderId:${tile.shortcut.id}"
    is RegularFolderTile.ContactTile -> "folder_contact:$folderId:${tile.contact.lookupKey}"
}

@Composable
internal fun RegularFolderTilesGrid(
    tiles: List<RegularFolderTile>,
    columns: Int,
    folderId: String,
    launcherState: LauncherState,
    location: FolderLocation,
    heldFolderTileKey: String?,
    isReordering: Boolean,
    selectedReorderToken: String?,
    onReorderTileTap: (String) -> Unit,
    canDirectDragReorder: Boolean = false,
    folderPopupBounds: Rect? = null,
    activeInFolderDragToken: String? = null,
    onInFolderDragTokenChange: (String?) -> Unit = {},
    onDirectReorderSwap: (fromToken: String, toToken: String) -> Unit = { _, _ -> },
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onMeasureFirstRowHeight: ((Int) -> Unit)? = null
) {
    val safeCols = columns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    val rows = remember(tiles, safeCols) { tiles.chunked(safeCols) }
    val rowGap = if (safeCols >= 5) 4.dp else 8.dp
    val directReorderActive = canDirectDragReorder && !isReordering && tiles.size >= 2

    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val dragSlopPx = with(density) { 7.dp.toPx() }
    val exitMarginPx = with(density) { 18.dp.toPx() }

    val tileBounds = remember(folderId) { HashMap<String, Rect>() }
    var gridCoords by remember(folderId) { mutableStateOf<LayoutCoordinates?>(null) }
    var activeDragRootPos by remember(folderId) { mutableStateOf<Offset?>(null) }
    var activeDragGrabOffset by remember(folderId) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(tiles) {
        val valid = tiles.mapTo(HashSet()) { it.orderToken }
        tileBounds.keys.retainAll(valid)
    }

    val latestTiles by rememberUpdatedState(tiles)
    val latestPopupBounds by rememberUpdatedState(folderPopupBounds)
    val latestOnTokenChange by rememberUpdatedState(onInFolderDragTokenChange)
    val latestOnSwap by rememberUpdatedState(onDirectReorderSwap)
    val latestStart by rememberUpdatedState(onStartFolderDrag)
    val latestDelta by rememberUpdatedState(onFolderDragDelta)
    val latestEnd by rememberUpdatedState(onEndFolderDrag)
    val latestCancel by rememberUpdatedState(onCancelFolderDrag)
    val latestOnTileClick by rememberUpdatedState<((RegularFolderTile) -> Unit)> { tile ->
        when (tile) {
            is RegularFolderTile.SubfolderTile -> onOpenSubfolder(tile.subfolder)
            is RegularFolderTile.AppTile -> {
                onDismiss()
                onLaunchApp(tile.app)
            }
            is RegularFolderTile.ShortcutTile -> {
                onDismiss()
                onLaunchPinnedShortcut(tile.shortcut)
            }
            is RegularFolderTile.ContactTile -> {
                onDismiss()
                onOpenContact(tile.contact)
            }
        }
    }

    val gridPointerMod = if (directReorderActive) {
        Modifier
            .onGloballyPositioned { gridCoords = it }
            .pointerInput(folderId, true) {
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val gCoords = gridCoords?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val downRoot = gCoords.localToRoot(down.position)
                    val hitTile = latestTiles.firstOrNull { tile ->
                        tileBounds[tile.orderToken]?.contains(downRoot) == true
                    } ?: return@awaitEachGesture

                    val preLongPressOutcome = withTimeoutOrNull(longPressTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: return@withTimeoutOrNull "cancel"
                            if (!change.pressed) {
                                return@withTimeoutOrNull if (
                                    !change.isConsumed &&
                                    (change.position - down.position).getDistance() <= touchSlop
                                ) {
                                    change.consume()
                                    "tap"
                                } else {
                                    "cancel"
                                }
                            }
                            if (change.isConsumed || (change.position - down.position).getDistance() > touchSlop) {
                                return@withTimeoutOrNull "scroll"
                            }
                        }
                    }

                    when (preLongPressOutcome) {
                        "tap" -> {
                            latestOnTileClick(hitTile)
                            return@awaitEachGesture
                        }
                        "scroll", "cancel" -> return@awaitEachGesture
                        else -> Unit // Long-press activated
                    }

                    val activeToken = hitTile.orderToken
                    val hitPayload = regularFolderTilePayload(hitTile, folderId, location)
                    val initialRect = tileBounds[activeToken]
                    val grabOffset = if (initialRect != null) downRoot - initialRect.center else Offset.Zero
                    var lastRootPos = downRoot
                    var movedDistance = 0f
                    var hasReordered = false
                    var handedOffToExternal = false
                    var finishedNormally = false
                    var lastSwapUptimeMs = 0L

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    activeDragGrabOffset = grabOffset
                    activeDragRootPos = downRoot
                    latestOnTokenChange(activeToken)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val liveCoords = gridCoords?.takeIf { it.isAttached }
                            val curRoot = liveCoords?.localToRoot(change.position)
                                ?: (lastRootPos + (change.position - change.previousPosition))
                            if (!change.pressed) {
                                change.consume()
                                finishedNormally = true
                                if (handedOffToExternal) {
                                    latestEnd(false)
                                } else if (!hasReordered && movedDistance < dragSlopPx) {
                                    latestStart(hitPayload, downRoot)
                                    latestEnd(true)
                                }
                                break
                            }
                            change.consume()
                            val rootDelta = curRoot - lastRootPos
                            lastRootPos = curRoot
                            movedDistance += rootDelta.getDistance()

                            if (handedOffToExternal) {
                                latestDelta(rootDelta)
                            } else {
                                activeDragRootPos = curRoot
                                val popupBounds = latestPopupBounds
                                val isOutsidePopup = popupBounds != null &&
                                    !popupBounds.inflate(exitMarginPx).contains(curRoot)
                                if (isOutsidePopup) {
                                    handedOffToExternal = true
                                    activeDragRootPos = null
                                    latestOnTokenChange(null)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestStart(hitPayload, downRoot)
                                    latestDelta(curRoot - downRoot)
                                } else if (movedDistance >= dragSlopPx) {
                                    val nowUptime = SystemClock.uptimeMillis()
                                    if (nowUptime - lastSwapUptimeMs >= 70L) {
                                        val liveTiles = latestTiles
                                        val targetTile = liveTiles.firstOrNull { candidate ->
                                            candidate.orderToken != activeToken &&
                                                tileBounds[candidate.orderToken]?.contains(curRoot) == true
                                        }
                                        if (targetTile != null) {
                                            val targetToken = targetTile.orderToken
                                            val orderedTokens = liveTiles.map { it.orderToken }
                                            val fromIdx = orderedTokens.indexOf(activeToken)
                                            val toIdx = orderedTokens.indexOf(targetToken)
                                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                                val slotRects = orderedTokens.map { tileBounds[it] }
                                                val reordered = orderedTokens.toMutableList().apply {
                                                    add(toIdx, removeAt(fromIdx))
                                                }
                                                reordered.forEachIndexed { idx, tok ->
                                                    slotRects[idx]?.let { tileBounds[tok] = it }
                                                }
                                                lastSwapUptimeMs = nowUptime
                                                hasReordered = true
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                latestOnSwap(activeToken, targetToken)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (err: CancellationException) {
                        if (handedOffToExternal && !finishedNormally) {
                            latestCancel()
                        }
                        throw err
                    } finally {
                        if (!finishedNormally && handedOffToExternal) {
                            latestCancel()
                        }
                        activeDragRootPos = null
                        latestOnTokenChange(null)
                    }
                }
            }
    } else {
        Modifier
    }

    Column(
        modifier = gridPointerMod,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEachIndexed { rowIndex, rowTiles ->
            val rowHasDragged = directReorderActive &&
                activeInFolderDragToken != null &&
                rowTiles.any { it.orderToken == activeInFolderDragToken }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (rowHasDragged) 4f else 0f)
                    .then(
                        if (rowIndex == 0 && onMeasureFirstRowHeight != null) {
                            Modifier.onSizeChanged { onMeasureFirstRowHeight(it.height) }
                        } else {
                            Modifier
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                rowTiles.forEach { tile ->
                    val isReorderSelected = isReordering && selectedReorderToken == tile.orderToken
                    val tileKey = regularFolderTileKey(tile, folderId)
                    val tileContent: @Composable () -> Unit = {
                        when (tile) {
                            is RegularFolderTile.SubfolderTile -> {
                                val sub = tile.subfolder
                                FolderPreviewIcon(
                                    folder = sub,
                                    appsByKey = appsByKey,
                                    isLinked = launcherState.isFolderLinked(sub.id),
                                    size = folderIconSize,
                                    iconShape = iconShape,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContacts = cachedContacts,
                                    cachedContactPhotos = cachedContactPhotos,
                                    allFolders = launcherState.folders,
                                    showNotificationBadge = true
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(sub.name)
                            }
                            is RegularFolderTile.AppTile -> {
                                AppIconImage(
                                    app = tile.app,
                                    size = folderIconSize,
                                    iconShape = iconShape,
                                    showNotificationBadge = true
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(tile.app.label)
                            }
                            is RegularFolderTile.ShortcutTile -> {
                                val sc = tile.shortcut
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(sc.label)
                            }
                            is RegularFolderTile.ContactTile -> {
                                val contact = tile.contact
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape,
                                    contactLookupKey = contact.lookupKey
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }

                    if (directReorderActive) {
                        val isDraggedTile = activeInFolderDragToken == tile.orderToken
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .zIndex(if (isDraggedTile) 4f else 0f)
                                .onGloballyPositioned { coords ->
                                    tileBounds[tile.orderToken] = coords.boundsInRoot()
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        if (isDraggedTile) {
                                            val curRoot = activeDragRootPos
                                            val slotRect = tileBounds[tile.orderToken]
                                            if (curRoot != null && slotRect != null) {
                                                val delta = curRoot - slotRect.center - activeDragGrabOffset
                                                translationX = delta.x
                                                translationY = delta.y
                                            }
                                            scaleX = 1.07f
                                            scaleY = 1.07f
                                        }
                                    }
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (isDraggedTile || heldFolderTileKey == tileKey) {
                                            palette.primaryContainer.copy(alpha = 0.72f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isDraggedTile || heldFolderTileKey == tileKey) 1.5.dp else 0.dp,
                                        color = if (isDraggedTile || heldFolderTileKey == tileKey) palette.primary else Color.Transparent,
                                        shape = MaterialTheme.shapes.medium
                                    )
                                    .padding(vertical = 6.dp, horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                tileContent()
                            }
                        }
                    } else {
                        DraggableFolderTile(
                            tileKey = tileKey,
                            payload = regularFolderTilePayload(tile, folderId, location),
                            isHeld = heldFolderTileKey == tileKey || isReorderSelected,
                            enableDrag = !isReordering,
                            onClick = {
                                if (isReordering) {
                                    onReorderTileTap(tile.orderToken)
                                } else {
                                    latestOnTileClick(tile)
                                }
                            },
                            onStartDrag = onStartFolderDrag,
                            onDragDelta = onFolderDragDelta,
                            onEndDrag = onEndFolderDrag,
                            onCancelDrag = onCancelFolderDrag,
                            modifier = Modifier.weight(1f)
                        ) {
                            tileContent()
                        }
                    }
                }
                repeat(safeCols - rowTiles.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun SmartFolderEntriesGrid(
    entries: List<MostUsedEntry>,
    columns: Int,
    folderId: String,
    location: FolderLocation,
    heldFolderTileKey: String?,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onMeasureFirstRowHeight: ((Int) -> Unit)? = null
) {
    val safeCols = columns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    val rankedRows = remember(entries, safeCols) { entries.chunked(safeCols) }
    val rowGap = if (safeCols >= 5) 4.dp else 8.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rankedRows.forEachIndexed { rowIndex, rowEntries ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (rowIndex == 0 && onMeasureFirstRowHeight != null) {
                            Modifier.onSizeChanged { onMeasureFirstRowHeight(it.height) }
                        } else {
                            Modifier
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                rowEntries.forEach { entry ->
                    when (entry) {
                        is MostUsedEntry.App -> {
                            val app = appsByKey[entry.appKey]
                            if (app != null) {
                                val tileKey = "folder_app:$folderId:${app.key}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderApp(
                                        folderId = folderId,
                                        appKey = app.key,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconImage(app = app, size = folderIconSize, iconShape = iconShape, showNotificationBadge = true)
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(app.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Shortcut -> {
                            val sc = pinnedShortcuts[entry.shortcutId]
                            if (sc != null) {
                                val parentIcon = appIconByPackage[sc.packageName]
                                val tileKey = "folder_sc:$folderId:${sc.id}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderShortcut(
                                        folderId = folderId,
                                        shortcutId = sc.id,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchPinnedShortcut(sc)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    PinnedShortcutIcon(
                                        shortcut = sc,
                                        icon = shortcutIcons[sc.id],
                                        parentAppIcon = parentIcon,
                                        size = folderIconSize,
                                        iconShape = iconShape
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(sc.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Contact -> {
                            val contact = entry.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = true
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape,
                                    contactLookupKey = contact.lookupKey
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(safeCols - rowEntries.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private class FolderTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var tileCoords: LayoutCoordinates? = null
}

@Composable
private fun DraggableFolderTile(
    tileKey: String,
    payload: DragPayload,
    isHeld: Boolean,
    enableDrag: Boolean = true,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(tileKey) { FolderTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                posHolder.tileCoords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(MaterialTheme.shapes.medium)
            .background(if (isHeld) palette.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
            .border(
                width = if (isHeld) 1.5.dp else 0.dp,
                color = if (isHeld) palette.primary else Color.Transparent,
                shape = MaterialTheme.shapes.medium
            )
            .clickable(onClick = onClick)
            .then(
                if (enableDrag) {
                    Modifier.pointerInput(tileKey) {
                        var movedDistance = 0f
                        var lastRootPos = Offset.Zero
                        detectDragGesturesAfterLongPress(
                            onDragStart = { localOffset ->
                                movedDistance = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val startRoot = posHolder.tileCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (posHolder.rootPosition + localOffset)
                                lastRootPos = startRoot
                                latestStart(latestPayload, startRoot)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val curRoot = posHolder.tileCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                val rootDelta = if (curRoot != null) {
                                    val d = curRoot - lastRootPos
                                    lastRootPos = curRoot
                                    d
                                } else {
                                    dragAmount
                                }
                                movedDistance += rootDelta.getDistance()
                                latestDelta(rootDelta)
                            },
                            onDragEnd = {
                                latestEnd(movedDistance < dragSlopPx)
                            },
                            onDragCancel = {
                                latestCancel()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
