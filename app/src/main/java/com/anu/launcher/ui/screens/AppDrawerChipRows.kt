package com.anu.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.CompactChipMetrics
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.runtime.CompositionLocalProvider
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.components.CompactChipTrailingBadges
import com.anu.launcher.ui.components.LocalIconBadgeAppearance
import com.anu.launcher.ui.components.estimateCompactChipTrailingBadgesWidthDp

private class DrawerChipPositionHolder {
    var coords: LayoutCoordinates? = null
    var rootPos: Offset = Offset.Zero
}

private fun drawerFolderBadgeInfo(
    folder: LauncherFolder,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    val allAppKeys = if (SmartFolders.isSmartFolder(folder.id)) {
        folder.appKeys
    } else {
        state.collectFolderAppKeysRecursive(folder.id)
    }
    var total = 0
    var anyUnseen = false
    val seenPkgs = HashSet<String>()
    allAppKeys.forEach { ak ->
        val pkg = appsByKey[ak]?.packageName ?: return@forEach
        if (seenPkgs.add(pkg)) {
            badgesByPackage[pkg]?.let { info ->
                total += info.count
                if (info.hasUnseen) anyUnseen = true
            }
        }
    }
    return if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
}

private fun drawerShortcutBadgeInfo(
    shortcut: PinnedShortcut,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    if (!LauncherBuiltinShortcuts.isAllNotifications(shortcut)) return null
    var total = 0
    var anyUnseen = false
    badgesByPackage.values.forEach { info ->
        total += info.count
        if (info.hasUnseen) anyUnseen = true
    }
    return if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
}

internal fun drawerRecentSearchBadgeInfo(
    recent: ResolvedRecentSearch,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (recent) {
    is ResolvedRecentSearch.AppItem -> badgesByPackage[recent.app.packageName]
    is ResolvedRecentSearch.ShortcutItem -> drawerShortcutBadgeInfo(recent.shortcut, badgesByPackage)
    is ResolvedRecentSearch.FolderItem -> drawerFolderBadgeInfo(recent.folder, state, appsByKey, badgesByPackage)
    is ResolvedRecentSearch.ContactItem -> null
}

private fun <T> packDrawerChipsIntoRows(
    items: List<T>,
    env: DrawerGridRenderEnv,
    labelOf: (T) -> String,
    extraWidthDpOf: (T) -> Float = { 0f }
): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    if (env.drawerChipColumns > CompactChipConfig.AUTO_COLUMNS) {
        return items.chunked(env.drawerChipColumns)
    }
    val density = env.drawerDensity.coerceAtLeast(1f)
    val maxWidthPx = env.drawerWidthPx.coerceAtLeast(180f * density)
    val spacingPx = env.chipMetrics.chipSpacingDp * density
    val fixedChromePx = (
        env.chipMetrics.hPadStartDp +
            env.chipMetrics.hPadEndDp +
            env.chipMetrics.iconSizeDp +
            env.chipMetrics.iconLabelGapDp +
            5f
        ) * density
    val maxChipWidthPx = (maxWidthPx * 0.96f).coerceAtLeast(120f * density)

    val rows = ArrayList<List<T>>()
    var currentRow = ArrayList<T>()
    var currentRowWidthPx = 0f

    items.forEach { item ->
        val measuredTextPx = env.chipTextMeasurer.measure(
            text = labelOf(item),
            style = env.chipTextStyle,
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
        val itemWidthPx = (fixedChromePx + measuredTextPx + (extraWidthDpOf(item) * density))
            .coerceAtMost(maxChipWidthPx)
        if (currentRow.isNotEmpty() && currentRowWidthPx + spacingPx + itemWidthPx > maxWidthPx) {
            rows.add(currentRow)
            currentRow = ArrayList()
            currentRowWidthPx = 0f
        }
        if (currentRow.isNotEmpty()) {
            currentRowWidthPx += spacingPx
        }
        currentRow.add(item)
        currentRowWidthPx += itemWidthPx
    }
    if (currentRow.isNotEmpty()) {
        rows.add(currentRow)
    }
    return rows
}

@Composable
private fun DraggableDrawerChip(
    payload: DragPayload,
    label: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    boundsKey: String,
    chipMetrics: CompactChipMetrics,
    textStyle: TextStyle,
    maxChipWidth: Dp,
    isTransparentSurface: Boolean,
    isPinnedBadge: Boolean = false,
    notificationBadge: NotificationBadgeInfo? = null,
    isLinkedBadge: Boolean = false,
    showShortcutOwnerBadge: Boolean = false,
    shortcutOwnerIcon: ImageBitmap? = null,
    fillLabelWeight: Boolean = false,
    modifier: Modifier = Modifier,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(boundsKey) { DrawerChipPositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)
    val latestOnDisposeBounds by rememberUpdatedState(onDisposeBounds)
    val chipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)

    DisposableEffect(boundsKey) {
        onDispose { latestOnDisposeBounds() }
    }

    Row(
        modifier = modifier
            .then(if (fillLabelWeight) Modifier else Modifier.widthIn(max = maxChipWidth))
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPos = coords.positionInRoot()
                onBoundsChanged(coords.boundsInRoot())
            }
            .clip(chipShape)
            .background(
                when {
                    isMergeHighlighted -> palette.primaryContainer.copy(alpha = 0.78f)
                    isTransparentSurface -> palette.cardSurfaceElevated.copy(alpha = 0.76f)
                    else -> palette.cardSurfaceElevated.copy(alpha = 0.94f)
                }
            )
            .border(
                width = if (isMergeHighlighted) 1.5.dp else 0.75.dp,
                color = if (isMergeHighlighted) palette.primary else palette.borderSubtle,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .pointerInput(boundsKey) {
                var movedDistance = 0f
                var lastRootPos = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = posHolder.coords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (posHolder.rootPos + localOffset)
                        lastRootPos = startRoot
                        latestStartDrag(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val curRoot = posHolder.coords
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
                        latestDragDelta(rootDelta)
                    },
                    onDragEnd = {
                        latestEndDrag(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancelDrag()
                    }
                )
            }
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
            iconContent()
        }
        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
        Text(
            text = label,
            style = textStyle,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = fillLabelWeight)
        )
        CompactChipTrailingBadges(
            chipScale = chipMetrics.sizePercent / 100f,
            isPinned = isPinnedBadge,
            notificationBadge = notificationBadge,
            isLinked = isLinkedBadge,
            showShortcutOwner = showShortcutOwnerBadge,
            shortcutOwnerIcon = shortcutOwnerIcon
        )
    }
}

internal fun LazyGridScope.drawerPinnedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<ResolvedPinnedDrawerTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> tile.app.label
                is ResolvedPinnedDrawerTile.ShortcutTile -> tile.shortcut.label
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is ResolvedPinnedDrawerTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is ResolvedPinnedDrawerTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
            }
            val showOwner = tile is ResolvedPinnedDrawerTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                isPinned = true,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is ResolvedPinnedDrawerTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "pinned_app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                isPinnedBadge = true,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("pinned_app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("pinned_app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false,
                                    isPinnedBadge = false
                                )
                            }
                        }

                        is ResolvedPinnedDrawerTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "pinned_sc:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                isPinnedBadge = true,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("pinned_sc:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("pinned_sc:${sc.id}") },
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
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    isPinnedBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerFolderChipRows(
    env: DrawerGridRenderEnv,
    folders: List<LauncherFolder>,
    rowKeyPrefix: String,
    boundsPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = folders,
        env = env,
        labelOf = { it.name },
        extraWidthDpOf = { folder ->
            val count = drawerFolderBadgeInfo(folder, env.state, env.appsByKey, env.notificationBadgesByPackage)?.count ?: 0
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                isLinked = env.state.isFolderLinked(folder.id)
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().id}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowFolders) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowFolders.forEach { folder ->
                    val bKey = "$boundsPrefix${folder.id}"
                    DraggableDrawerChip(
                        payload = DragPayload.DrawerFolder(folder.id),
                        label = folder.name,
                        isBeingDragged = false,
                        isMergeHighlighted = hoverTarget is HoverTarget.DrawerFolder && hoverTarget.folderId == folder.id,
                        boundsKey = bKey,
                        chipMetrics = chipMetrics,
                        textStyle = chipTextStyle,
                        maxChipWidth = maxChipWidth,
                        isTransparentSurface = isTransparentDrawerSurface,
                        notificationBadge = drawerFolderBadgeInfo(folder, state, appsByKey, notificationBadgesByPackage),
                        isLinkedBadge = state.isFolderLinked(folder.id),
                        fillLabelWeight = isFixedCols,
                        modifier = cellModifier,
                        onBoundsChanged = { rect -> onRegisterDrawerBounds(bKey, rect) },
                        onDisposeBounds = { onUnregisterDrawerBounds(bKey) },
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
                            size = chipMetrics.iconSizeDp.dp,
                            iconShape = iconShape,
                            pinnedShortcuts = state.pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = state.cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            showNotificationBadge = false
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowFolders.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerNotifiedAppChipRows(
    env: DrawerGridRenderEnv,
    apps: List<AppInfo>,
    rowKeyPrefix: String,
    boundsPrefix: String = "notified_app:"
) {
    val rows = packDrawerChipsIntoRows(
        items = apps,
        env = env,
        labelOf = { it.label },
        extraWidthDpOf = { app ->
            val count = env.notificationBadgesByPackage[app.packageName]?.count ?: 0
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().key}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowApps) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowApps.forEach { app ->
                    DraggableDrawerChip(
                        payload = DragPayload.DrawerApp(app.key),
                        label = app.label,
                        isBeingDragged = draggedAppKey == app.key,
                        isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                        boundsKey = "$boundsPrefix${app.key}",
                        chipMetrics = chipMetrics,
                        textStyle = chipTextStyle,
                        maxChipWidth = maxChipWidth,
                        isTransparentSurface = isTransparentDrawerSurface,
                        notificationBadge = notificationBadgesByPackage[app.packageName],
                        fillLabelWeight = isFixedCols,
                        modifier = cellModifier,
                        onBoundsChanged = { rect -> onRegisterDrawerBounds("$boundsPrefix${app.key}", rect) },
                        onDisposeBounds = { onUnregisterDrawerBounds("$boundsPrefix${app.key}") },
                        onClick = {
                            keyboardController?.hide()
                            onLaunchApp(app)
                        },
                        onStartDrag = onStartDrag,
                        onDragDelta = onDragDelta,
                        onEndDrag = onEndDrag,
                        onCancelDrag = onCancelDrag
                    ) {
                        AppIconImage(
                            app = app,
                            size = chipMetrics.iconSizeDp.dp,
                            iconShape = iconShape,
                            showNotificationBadge = false
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowApps.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerMostUsedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<ResolvedMostUsedTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is ResolvedMostUsedTile.AppTile -> tile.app.label
                is ResolvedMostUsedTile.ShortcutTile -> tile.shortcut.label
                is ResolvedMostUsedTile.ContactTile -> tile.contact.displayName
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is ResolvedMostUsedTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is ResolvedMostUsedTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
                else -> 0
            }
            val showOwner = tile is ResolvedMostUsedTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is ResolvedMostUsedTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false
                                )
                            }
                        }

                        is ResolvedMostUsedTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "most_used_sc:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("most_used_sc:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("most_used_sc:${sc.id}") },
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
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape
                                )
                            }
                        }

                        is ResolvedMostUsedTile.ContactTile -> {
                            val contact = tile.contact
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerContact(contact.lookupKey),
                                label = contact.displayName,
                                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                                isMergeHighlighted = false,
                                boundsKey = "most_used_contact:${contact.lookupKey}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("most_used_contact:${contact.lookupKey}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("most_used_contact:${contact.lookupKey}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyGridScope.drawerRecentSearchChipRows(
    env: DrawerGridRenderEnv,
    items: List<ResolvedRecentSearch>,
    chipShape: RoundedCornerShape,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = items,
        env = env,
        labelOf = { it.label },
        extraWidthDpOf = { recent ->
            val count = drawerRecentSearchBadgeInfo(recent, env.state, env.appsByKey, env.notificationBadgesByPackage)?.count ?: 0
            val isLinked = (recent as? ResolvedRecentSearch.FolderItem)?.let { env.state.isFolderLinked(it.folder.id) } == true
            val showOwner = (recent as? ResolvedRecentSearch.ShortcutItem)?.let { !LauncherBuiltinShortcuts.isBuiltin(it.shortcut) } == true
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                isLinked = isLinked,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().itemId}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowItems) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowItems.forEach { recent ->
                    val rectHolder = remember(recent.itemId) { DrawerRectHolder() }
                    val recentBadge = drawerRecentSearchBadgeInfo(recent, state, appsByKey, notificationBadgesByPackage)
                    val recentLinked = (recent as? ResolvedRecentSearch.FolderItem)?.let { state.isFolderLinked(it.folder.id) } == true
                    val recentSc = (recent as? ResolvedRecentSearch.ShortcutItem)?.shortcut
                    val recentHasOwner = recentSc != null && !LauncherBuiltinShortcuts.isBuiltin(recentSc)
                    val recentOwnerIcon = if (recentHasOwner) recentSc?.let { appIconByPackage[it.packageName] } else null
                    Row(
                        modifier = (if (isFixedCols) Modifier.weight(1f) else Modifier.widthIn(max = maxChipWidth))
                            .onGloballyPositioned { rectHolder.rect = it.boundsInRoot() }
                            .clip(chipShape)
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, chipShape)
                            .combinedClickable(
                                onClick = {
                                    keyboardController?.hide()
                                    when (recent) {
                                        is ResolvedRecentSearch.AppItem -> onLaunchApp(recent.app)
                                        is ResolvedRecentSearch.ShortcutItem -> onLaunchPinnedShortcut(recent.shortcut)
                                        is ResolvedRecentSearch.FolderItem -> onFolderClick(recent.folder)
                                        is ResolvedRecentSearch.ContactItem -> onOpenContact(recent.contact)
                                    }
                                },
                                onLongClick = {
                                    keyboardController?.hide()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressRecentSearchItem(recent.rawItem, rectHolder.rect)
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
                            when (recent) {
                                is ResolvedRecentSearch.AppItem -> {
                                    AppIconImage(
                                        app = recent.app,
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        showNotificationBadge = false
                                    )
                                }
                                is ResolvedRecentSearch.ShortcutItem -> {
                                    PinnedShortcutIcon(
                                        shortcut = recent.shortcut,
                                        icon = shortcutIcons[recent.shortcut.id],
                                        parentAppIcon = appIconByPackage[recent.shortcut.packageName],
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape
                                    )
                                }
                                is ResolvedRecentSearch.FolderItem -> {
                                    FolderPreviewIcon(
                                        folder = recent.folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(recent.folder.id),
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        showNotificationBadge = false
                                    )
                                }
                                is ResolvedRecentSearch.ContactItem -> {
                                    ContactAvatarIcon(
                                        displayName = recent.contact.displayName,
                                        photo = cachedContactPhotos[recent.contact.lookupKey],
                                        size = chipMetrics.iconSizeDp.dp,
                                        iconShape = iconShape,
                                        showBadge = false
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
                        Text(
                            text = recent.label,
                            style = chipTextStyle,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = isFixedCols)
                        )
                        CompactChipTrailingBadges(
                            chipScale = chipMetrics.sizePercent / 100f,
                            notificationBadge = recentBadge,
                            isLinked = recentLinked,
                            showShortcutOwner = recentHasOwner,
                            shortcutOwnerIcon = recentOwnerIcon
                        )
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun LazyGridScope.drawerUnifiedChipRows(
    env: DrawerGridRenderEnv,
    tiles: List<DrawerUnifiedTile>,
    rowKeyPrefix: String
) {
    val rows = packDrawerChipsIntoRows(
        items = tiles,
        env = env,
        labelOf = { tile ->
            when (tile) {
                is DrawerUnifiedTile.AppTile -> tile.app.label
                is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.label
                is DrawerUnifiedTile.ContactTile -> tile.contact.displayName
            }
        },
        extraWidthDpOf = { tile ->
            val count = when (tile) {
                is DrawerUnifiedTile.AppTile -> env.notificationBadgesByPackage[tile.app.packageName]?.count ?: 0
                is DrawerUnifiedTile.ShortcutTile -> drawerShortcutBadgeInfo(tile.shortcut, env.notificationBadgesByPackage)?.count ?: 0
                else -> 0
            }
            val showOwner = tile is DrawerUnifiedTile.ShortcutTile && !LauncherBuiltinShortcuts.isBuiltin(tile.shortcut)
            estimateCompactChipTrailingBadgesWidthDp(
                appearance = env.badgeAppearance,
                chipScale = env.chipMetrics.sizePercent / 100f,
                notificationCount = count,
                showShortcutOwner = showOwner
            )
        }
    )
    with(env) {
        val isFixedCols = drawerChipColumns > CompactChipConfig.AUTO_COLUMNS
        val maxChipWidth = ((drawerWidthPx / drawerDensity) * 0.96f).coerceAtLeast(120f).dp
        items(
            items = rows.withIndex().toList(),
            key = { (idx, row) -> "${rowKeyPrefix}_${idx}_${row.first().stableKey}" },
            span = { GridItemSpan(drawerCols) },
            contentType = { "chip_row" }
        ) { (_, rowTiles) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cellModifier = if (isFixedCols) Modifier.weight(1f) else Modifier
                rowTiles.forEach { tile ->
                    when (tile) {
                        is DrawerUnifiedTile.AppTile -> {
                            val app = tile.app
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerApp(app.key),
                                label = app.label,
                                isBeingDragged = draggedAppKey == app.key,
                                isMergeHighlighted = hoverTarget is HoverTarget.DrawerApp && hoverTarget.appKey == app.key,
                                boundsKey = "app:${app.key}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = notificationBadgesByPackage[app.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("app:${app.key}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("app:${app.key}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showNotificationBadge = false
                                )
                            }
                        }

                        is DrawerUnifiedTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerShortcut(sc.id),
                                label = sc.label,
                                isBeingDragged = draggedShortcutId == sc.id,
                                isMergeHighlighted = false,
                                boundsKey = "shortcut:${sc.id}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                notificationBadge = drawerShortcutBadgeInfo(sc, notificationBadgesByPackage),
                                showShortcutOwnerBadge = !LauncherBuiltinShortcuts.isBuiltin(sc),
                                shortcutOwnerIcon = appIconByPackage[sc.packageName],
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("shortcut:${sc.id}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("shortcut:${sc.id}") },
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
                                    parentAppIcon = appIconByPackage[sc.packageName],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape
                                )
                            }
                        }

                        is DrawerUnifiedTile.ContactTile -> {
                            val contact = tile.contact
                            DraggableDrawerChip(
                                payload = DragPayload.DrawerContact(contact.lookupKey),
                                label = contact.displayName,
                                isBeingDragged = draggedContactLookupKey == contact.lookupKey,
                                isMergeHighlighted = false,
                                boundsKey = "contact:${contact.lookupKey}",
                                chipMetrics = chipMetrics,
                                textStyle = chipTextStyle,
                                maxChipWidth = maxChipWidth,
                                isTransparentSurface = isTransparentDrawerSurface,
                                fillLabelWeight = isFixedCols,
                                modifier = cellModifier,
                                onBoundsChanged = { rect -> onRegisterDrawerBounds("contact:${contact.lookupKey}", rect) },
                                onDisposeBounds = { onUnregisterDrawerBounds("contact:${contact.lookupKey}") },
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onEndDrag = onEndDrag,
                                onCancelDrag = onCancelDrag
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = chipMetrics.iconSizeDp.dp,
                                    iconShape = iconShape,
                                    showBadge = false
                                )
                            }
                        }
                    }
                }
                if (isFixedCols) {
                    repeat(drawerChipColumns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
