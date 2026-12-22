package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.ui.draw.alpha
import com.anu.launcher.model.FolderPreviewStyle
import androidx.compose.runtime.Immutable
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.MostUsedKeys

@Immutable
data class FolderPreviewSortContext(
    val defaultSortMode: FolderSortMode = FolderSortMode.NAME,
    val usageStats: Map<String, ItemUsageStats> = emptyMap()
)

val LocalLauncherFolders = compositionLocalOf<Map<String, LauncherFolder>> { emptyMap() }
val LocalFolderPreviewStyle = compositionLocalOf { FolderPreviewStyle.GRID_2X2 }
val LocalIconSizePercent = compositionLocalOf { IconAppearanceConfig.DEFAULT_SIZE_PERCENT }
val LocalFolderPreviewSortContext = compositionLocalOf { FolderPreviewSortContext() }

internal sealed interface MiniFolderPreviewItem {
    data class BitmapOrInitial(val bitmap: ImageBitmap?, val label: String) : MiniFolderPreviewItem
    data class NestedFolderBadge(val label: String) : MiniFolderPreviewItem
    data class BuiltinIconBadge(val iconRes: Int, val label: String) : MiniFolderPreviewItem
}

private fun folderUsageScoreForPreview(
    folderId: String,
    allFolders: Map<String, LauncherFolder>,
    usageStats: Map<String, ItemUsageStats>,
    nowMillis: Long
): Double {
    var best = 0.0
    val visited = HashSet<String>()
    val queue = ArrayDeque<String>()
    queue.add(folderId)
    visited.add(folderId)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        val f = allFolders[cur] ?: continue
        f.appKeys.forEach { key ->
            val s = usageStats[key]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        f.shortcutIds.forEach { sid ->
            val s = usageStats[MostUsedKeys.forShortcut(sid)]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        f.contactLookupKeys.forEach { lk ->
            val s = usageStats[MostUsedKeys.forContact(lk)]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        for (childId in f.childFolderIds) {
            if (visited.add(childId)) queue.addLast(childId)
        }
    }
    return best
}

internal fun resolveOrderedFolderPreviewSlots(
    folder: LauncherFolder,
    allFolders: Map<String, LauncherFolder>,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut>,
    cachedContacts: Map<String, CachedContact>,
    sortContext: FolderPreviewSortContext,
    nowMillis: Long,
    limit: Int
): List<AppLibraryFolderSlotItem> {
    val raw = buildList<AppLibraryFolderSlotItem> {
        folder.childFolderIds.forEach { childId ->
            allFolders[childId]?.let { add(AppLibraryFolderSlotItem.SubfolderSlot(it)) }
        }
        folder.appKeys.forEach { key ->
            appsByKey[key]?.let { add(AppLibraryFolderSlotItem.AppSlot(it)) }
        }
        folder.shortcutIds.forEach { scId ->
            pinnedShortcuts[scId]?.let { add(AppLibraryFolderSlotItem.ShortcutSlot(it)) }
        }
        folder.contactLookupKeys.forEach { lk ->
            cachedContacts[lk]?.let { add(AppLibraryFolderSlotItem.ContactSlot(it)) }
        }
    }
    if (raw.size <= 1) return raw

    fun slotLabel(slot: AppLibraryFolderSlotItem): String = when (slot) {
        is AppLibraryFolderSlotItem.SubfolderSlot -> slot.folder.name.lowercase()
        is AppLibraryFolderSlotItem.AppSlot -> slot.app.label.lowercase()
        is AppLibraryFolderSlotItem.ShortcutSlot -> slot.shortcut.label.lowercase()
        is AppLibraryFolderSlotItem.ContactSlot -> slot.contact.displayName.lowercase()
    }

    fun slotOrderToken(slot: AppLibraryFolderSlotItem): String = when (slot) {
        is AppLibraryFolderSlotItem.SubfolderSlot -> FolderItemOrderKeys.forFolder(slot.folder.id)
        is AppLibraryFolderSlotItem.AppSlot -> FolderItemOrderKeys.forApp(slot.app.key)
        is AppLibraryFolderSlotItem.ShortcutSlot -> FolderItemOrderKeys.forShortcut(slot.shortcut.id)
        is AppLibraryFolderSlotItem.ContactSlot -> FolderItemOrderKeys.forContact(slot.contact.lookupKey)
    }

    fun slotUsageScore(slot: AppLibraryFolderSlotItem): Double = when (slot) {
        is AppLibraryFolderSlotItem.SubfolderSlot ->
            folderUsageScoreForPreview(slot.folder.id, allFolders, sortContext.usageStats, nowMillis)
        is AppLibraryFolderSlotItem.AppSlot ->
            sortContext.usageStats[slot.app.key]?.effectiveScore(nowMillis) ?: 0.0
        is AppLibraryFolderSlotItem.ShortcutSlot ->
            sortContext.usageStats[MostUsedKeys.forShortcut(slot.shortcut.id)]?.effectiveScore(nowMillis) ?: 0.0
        is AppLibraryFolderSlotItem.ContactSlot ->
            sortContext.usageStats[MostUsedKeys.forContact(slot.contact.lookupKey)]?.effectiveScore(nowMillis) ?: 0.0
    }

    val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isOtherSmart = SmartFolders.isOtherAppsFolder(folder.id)
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val effectiveSort = when {
        isOtherSmart -> when (folder.sortMode ?: sortContext.defaultSortMode) {
            FolderSortMode.USAGE -> FolderSortMode.USAGE
            else -> FolderSortMode.NAME
        }
        isSmart -> when (folder.sortMode ?: sortContext.defaultSortMode) {
            FolderSortMode.NAME -> FolderSortMode.NAME
            else -> FolderSortMode.USAGE
        }
        else -> folder.sortMode ?: sortContext.defaultSortMode
    }

    val ordered = when {
        isNotifSmart -> if (effectiveSort == FolderSortMode.NAME) {
            raw.sortedBy(::slotLabel)
        } else {
            raw
        }
        effectiveSort == FolderSortMode.NAME -> raw.sortedBy(::slotLabel)
        effectiveSort == FolderSortMode.USAGE -> raw.sortedWith(
            compareByDescending<AppLibraryFolderSlotItem>(::slotUsageScore)
                .thenBy(::slotLabel)
        )
        folder.customItemOrder.isNotEmpty() -> {
            val indexMap = folder.customItemOrder.withIndex().associate { (i, tok) -> tok to i }
            raw.withIndex()
                .sortedWith(
                    compareBy<IndexedValue<AppLibraryFolderSlotItem>> { indexMap[slotOrderToken(it.value)] ?: Int.MAX_VALUE }
                        .thenBy { it.index }
                )
                .map { it.value }
        }
        else -> raw
    }
    return if (ordered.size > limit) ordered.take(limit) else ordered
}

internal fun AppLibraryFolderSlotItem.toMiniPreviewItem(
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>
): MiniFolderPreviewItem = when (this) {
    is AppLibraryFolderSlotItem.SubfolderSlot ->
        MiniFolderPreviewItem.NestedFolderBadge(folder.name)
    is AppLibraryFolderSlotItem.AppSlot ->
        MiniFolderPreviewItem.BitmapOrInitial(app.icon, app.label)
    is AppLibraryFolderSlotItem.ShortcutSlot -> {
        val action = LauncherBuiltinShortcuts.resolveAction(shortcut)
        when {
            action != null ->
                MiniFolderPreviewItem.BuiltinIconBadge(launcherActionIconRes(action), shortcut.label)
            LauncherBuiltinShortcuts.isNotificationHistory(shortcut) ->
                MiniFolderPreviewItem.BuiltinIconBadge(R.drawable.ic_history, shortcut.label)
            LauncherBuiltinShortcuts.isPopupWidget(shortcut) && shortcutIcons[shortcut.id] == null ->
                MiniFolderPreviewItem.BuiltinIconBadge(R.drawable.ic_widgets, shortcut.label)
            else ->
                MiniFolderPreviewItem.BitmapOrInitial(shortcutIcons[shortcut.id], shortcut.label)
        }
    }
    is AppLibraryFolderSlotItem.ContactSlot ->
        MiniFolderPreviewItem.BitmapOrInitial(cachedContactPhotos[contact.lookupKey], contact.displayName)
}

@Composable
fun FolderPreviewIcon(
    folder: LauncherFolder,
    appsByKey: Map<String, AppInfo>,
    isLinked: Boolean,
    size: Dp = 54.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    allFolders: Map<String, LauncherFolder> = LocalLauncherFolders.current,
    showNotificationBadge: Boolean = false,
    previewStyle: FolderPreviewStyle = LocalFolderPreviewStyle.current,
    modifier: Modifier = Modifier
) {
    val badgeAppearance = LocalIconBadgeAppearance.current
    val notificationBadges = if (showNotificationBadge) LocalNotificationBadgesByPackage.current else emptyMap()
    val folderBadgeInfo = remember(
        showNotificationBadge,
        notificationBadges,
        folder.id,
        folder.appKeys,
        folder.childFolderIds,
        allFolders
    ) {
        if (!showNotificationBadge) null
        else aggregateFolderNotificationBadge(folder, allFolders, notificationBadges)
    }
    val previewLimit = when (previewStyle) {
        FolderPreviewStyle.GRID_3X3 -> 9
        FolderPreviewStyle.APP_LIBRARY -> 7
        FolderPreviewStyle.GRID_2X2 -> 4
    }
    val sortContext = LocalFolderPreviewSortContext.current
    val previewNowMillis = remember(folder.id, sortContext.usageStats) { System.currentTimeMillis() }
    val previewBitmaps = remember(
        folder.id,
        folder.childFolderIds,
        folder.appKeys,
        folder.shortcutIds,
        folder.contactLookupKeys,
        folder.sortMode,
        folder.customItemOrder,
        allFolders,
        appsByKey,
        pinnedShortcuts,
        shortcutIcons,
        cachedContacts,
        cachedContactPhotos,
        sortContext,
        previewNowMillis,
        previewLimit
    ) {
        resolveOrderedFolderPreviewSlots(
            folder = folder,
            allFolders = allFolders,
            appsByKey = appsByKey,
            pinnedShortcuts = pinnedShortcuts,
            cachedContacts = cachedContacts,
            sortContext = sortContext,
            nowMillis = previewNowMillis,
            limit = previewLimit
        ).map { it.toMiniPreviewItem(shortcutIcons, cachedContactPhotos) }
    }
    val palette = LocalLauncherPalette.current
    val hasWidgets = folder.widgets.isNotEmpty()
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotificationsSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isOtherSmart = SmartFolders.isOtherAppsFolder(folder.id)
    val folderShape = remember(iconShape) { iconComposeShape(iconShape) }
    val innerPadding = when (previewStyle) {
        FolderPreviewStyle.GRID_3X3 -> (size * 0.105f).coerceIn(3.dp, 7.dp)
        else -> (size * 0.13f).coerceIn(4.dp, 9.dp)
    }
    val cellGap = (size * 0.055f).coerceIn(2.dp, 4.dp)
    val miniCellSize = ((size - innerPadding * 2 - cellGap) / 2f).coerceAtLeast(10.dp)
    val emptyIconSize = (size * 0.48f).coerceIn(18.dp, 32.dp)

    Box(modifier = modifier.size(size)) {
        val hasAccentBorder = isNotificationsSmart || isOtherSmart || isSmart || isLinked
        Box(
            modifier = Modifier
                .fillMaxSize()
                .wallpaperBlurBackdrop(shape = folderShape, enabled = size >= 30.dp)
                .then(
                    if (palette.isTransparentTheme && !hasAccentBorder) {
                        Modifier.frostedGlassSurface(
                            palette = palette,
                            shape = folderShape,
                            surfaceColor = palette.folderIconSurface,
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                    } else {
                        Modifier
                            .then(
                                if (palette.isTransparentTheme) {
                                    Modifier.frostedGlassSurface(
                                        palette = palette,
                                        shape = folderShape,
                                        surfaceColor = palette.folderIconSurface,
                                        borderWidth = 0.dp,
                                        elevatedSheen = true
                                    )
                                } else {
                                    Modifier
                                        .clip(folderShape)
                                        .background(palette.folderIconSurface)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    isNotificationsSmart -> palette.primary.copy(alpha = 0.85f)
                                    isOtherSmart -> palette.secondary.copy(alpha = 0.85f)
                                    isSmart -> palette.tertiary.copy(alpha = 0.85f)
                                    isLinked -> palette.primary.copy(alpha = 0.8f)
                                    else -> palette.folderIconBorder
                                },
                                shape = folderShape
                            )
                    }
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmaps.isEmpty() && hasWidgets) {
                Icon(
                    painter = painterResource(R.drawable.ic_widgets),
                    contentDescription = folder.name,
                    tint = palette.secondary,
                    modifier = Modifier.size(emptyIconSize)
                )
            } else if (previewBitmaps.isEmpty()) {
                Icon(
                    painter = painterResource(
                        when {
                            isNotificationsSmart -> R.drawable.ic_notifications
                            isOtherSmart -> R.drawable.ic_apps
                            isSmart -> R.drawable.ic_star
                            else -> R.drawable.ic_folder
                        }
                    ),
                    contentDescription = folder.name,
                    tint = when {
                        isNotificationsSmart -> palette.primary
                        isOtherSmart -> palette.secondary
                        isSmart -> palette.tertiary
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(emptyIconSize)
                )
            } else {
                when (previewStyle) {
                    FolderPreviewStyle.GRID_2X2 -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(cellGap),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                MiniFolderCell(previewBitmaps.getOrNull(0), miniCellSize, iconShape)
                                MiniFolderCell(previewBitmaps.getOrNull(1), miniCellSize, iconShape)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                MiniFolderCell(previewBitmaps.getOrNull(2), miniCellSize, iconShape)
                                MiniFolderCell(previewBitmaps.getOrNull(3), miniCellSize, iconShape)
                            }
                        }
                    }

                    FolderPreviewStyle.GRID_3X3 -> {
                        val gap3 = (size * 0.038f).coerceIn(1.5.dp, 3.dp)
                        val cell3 = ((size - innerPadding * 2 - gap3 * 2) / 3f).coerceAtLeast(6.dp)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(gap3),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            for (rowIdx in 0 until 3) {
                                Row(horizontalArrangement = Arrangement.spacedBy(gap3)) {
                                    for (colIdx in 0 until 3) {
                                        MiniFolderCell(
                                            item = previewBitmaps.getOrNull(rowIdx * 3 + colIdx),
                                            cellSize = cell3,
                                            iconShape = iconShape,
                                            showPlaceholderWhenNull = rowIdx == 0 && colIdx == 0
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FolderPreviewStyle.APP_LIBRARY -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(cellGap),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                MiniFolderCell(previewBitmaps.getOrNull(0), miniCellSize, iconShape)
                                MiniFolderCell(previewBitmaps.getOrNull(1), miniCellSize, iconShape)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                MiniFolderCell(previewBitmaps.getOrNull(2), miniCellSize, iconShape)
                                if (previewBitmaps.size <= 4) {
                                    MiniFolderCell(previewBitmaps.getOrNull(3), miniCellSize, iconShape)
                                } else {
                                    val subGap = (miniCellSize * 0.11f).coerceIn(1.dp, 2.dp)
                                    val subCell = ((miniCellSize - subGap) / 2f).coerceAtLeast(4.dp)
                                    Box(
                                        modifier = Modifier.size(miniCellSize),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(subGap),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(subGap)) {
                                                MiniFolderCell(previewBitmaps.getOrNull(3), subCell, iconShape, showPlaceholderWhenNull = false)
                                                MiniFolderCell(previewBitmaps.getOrNull(4), subCell, iconShape, showPlaceholderWhenNull = false)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(subGap)) {
                                                MiniFolderCell(previewBitmaps.getOrNull(5), subCell, iconShape, showPlaceholderWhenNull = false)
                                                MiniFolderCell(previewBitmaps.getOrNull(6), subCell, iconShape, showPlaceholderWhenNull = false)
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

        IconTileCornerBadges(
            countBadge = folderBadgeInfo,
            isLinked = isLinked
        )

        if (!badgeAppearance.suppressIconOverlayBadges) {
            if (isNotificationsSmart) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(palette.primary)
                        .border(1.dp, palette.onPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = "Notifications folder",
                        tint = palette.onPrimary,
                        modifier = Modifier.size(10.dp)
                    )
                }
            } else if (isOtherSmart) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(palette.secondary)
                        .border(1.dp, palette.onSecondary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_apps),
                        contentDescription = "Other apps folder",
                        tint = palette.onSecondary,
                        modifier = Modifier.size(10.dp)
                    )
                }
            } else if (isSmart) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD97706))
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = "Most used folder",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            } else if (hasWidgets) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF059669))
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widgets),
                        contentDescription = "Contains widgets",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}


internal sealed interface AppLibraryFolderSlotItem {
    data class SubfolderSlot(val folder: LauncherFolder) : AppLibraryFolderSlotItem
    data class AppSlot(val app: AppInfo) : AppLibraryFolderSlotItem
    data class ShortcutSlot(val shortcut: PinnedShortcut) : AppLibraryFolderSlotItem
    data class ContactSlot(val contact: CachedContact) : AppLibraryFolderSlotItem
}


@Composable
internal fun MiniFolderCell(
    item: MiniFolderPreviewItem?,
    cellSize: Dp,
    iconShape: IconShapeOption,
    showPlaceholderWhenNull: Boolean = true
) {
    val cellShape = remember(iconShape) { iconComposeShape(iconShape) }
    val palette = LocalLauncherPalette.current
    when (item) {
        is MiniFolderPreviewItem.BitmapOrInitial -> {
            if (item.bitmap != null) {
                Image(
                    bitmap = item.bitmap,
                    contentDescription = item.label,
                    modifier = Modifier
                        .size(cellSize)
                        .clip(cellShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(cellSize)
                        .clip(cellShape)
                        .background(palette.cardSurfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    if (cellSize >= 10.dp) {
                        Text(
                            text = item.label.take(1).uppercase(),
                            color = palette.textPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        is MiniFolderPreviewItem.NestedFolderBadge -> {
            Box(
                modifier = Modifier
                    .size(cellSize)
                    .clip(cellShape)
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = item.label,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size((cellSize * 0.68f).coerceAtLeast(4.dp))
                )
            }
        }
        is MiniFolderPreviewItem.BuiltinIconBadge -> {
            val plateBg = if (palette.isDark) {
                lerp(Color(0xFF151C28), palette.primaryContainer, 0.25f)
            } else {
                lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.35f)
            }
            Box(
                modifier = Modifier
                    .size(cellSize)
                    .clip(cellShape)
                    .background(plateBg)
                    .border(0.5.dp, palette.primary.copy(alpha = 0.6f), cellShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(item.iconRes),
                    contentDescription = item.label,
                    tint = palette.primary,
                    modifier = Modifier.size((cellSize * 0.62f).coerceAtLeast(4.dp))
                )
            }
        }
        null -> {
            if (showPlaceholderWhenNull) {
                Box(
                    modifier = Modifier
                        .size(cellSize)
                        .clip(cellShape)
                        .background(palette.divider)
                )
            } else {
                Box(modifier = Modifier.size(cellSize))
            }
        }
    }
}

