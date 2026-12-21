package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.anu.launcher.model.ContactDefaultActionType
import com.anu.launcher.model.FolderPreviewStyle
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.MostUsedKeys

private val WHITESPACE_REGEX = Regex("\\s+")

@Composable
fun AppIconImage(
    app: AppInfo,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    showNotificationBadge: Boolean = false,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fallbackShape = remember(iconShape) { iconComposeShape(iconShape) }
    val badgeInfo = if (showNotificationBadge) {
        LocalNotificationBadgesByPackage.current[app.notificationBadgeKey]
    } else {
        null
    }
    val pausedColorFilter = remember(app.isProfilePaused) {
        if (app.isProfilePaused) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else {
            null
        }
    }
    Box(modifier = modifier.size(size)) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                colorFilter = pausedColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (app.isProfilePaused) 0.55f else 1f)
            )
        } else {
            val palette = LocalLauncherPalette.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(fallbackShape)
                    .background(palette.cardSurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        IconTileCornerBadges(
            countBadge = badgeInfo,
            isPinned = isPinnedBadge
        )
        val badgeAppearance = LocalIconBadgeAppearance.current
        if (!badgeAppearance.suppressIconOverlayBadges && app.key in LocalLockedAppKeys.current) {
            val palette = LocalLauncherPalette.current
            val lockScale = IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f
            val lockPillSize = (15f * lockScale).coerceIn(10f, 24f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(lockPillSize)
                    .clip(CircleShape)
                    .background(if (palette.isDark) Color(0xE80F172A) else Color(0xF5FFFFFF))
                    .border(1.dp, palette.primary.copy(alpha = 0.85f), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = "Locked app",
                    tint = palette.primary,
                    modifier = Modifier.fillMaxSize(0.82f)
                )
            }
        }
    }
}

@Immutable
data class FolderPreviewSortContext(
    val defaultSortMode: FolderSortMode = FolderSortMode.NAME,
    val usageStats: Map<String, ItemUsageStats> = emptyMap()
)

val LocalLauncherFolders = compositionLocalOf<Map<String, LauncherFolder>> { emptyMap() }
val LocalFolderPreviewStyle = compositionLocalOf { FolderPreviewStyle.GRID_2X2 }
val LocalIconSizePercent = compositionLocalOf { IconAppearanceConfig.DEFAULT_SIZE_PERCENT }
val LocalFolderPreviewSortContext = compositionLocalOf { FolderPreviewSortContext() }

private sealed interface MiniFolderPreviewItem {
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

private fun resolveOrderedFolderPreviewSlots(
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

private fun AppLibraryFolderSlotItem.toMiniPreviewItem(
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

private sealed interface AppLibraryFolderSlotItem {
    data class SubfolderSlot(val folder: LauncherFolder) : AppLibraryFolderSlotItem
    data class AppSlot(val app: AppInfo) : AppLibraryFolderSlotItem
    data class ShortcutSlot(val shortcut: PinnedShortcut) : AppLibraryFolderSlotItem
    data class ContactSlot(val contact: CachedContact) : AppLibraryFolderSlotItem
}

private class AppLibrarySlotBoundsHolder {
    var rect: Rect? = null
}

/**
 * Large App Library-style interactive folder card following the active theme surface and [iconShape].
 * Scales its 3 (or 4) full-size icons to match the global icon size, stays live-sorted by folder
 * sort mode (including usage), and opens each icon's own long-click menu on long press.
 */
@Composable
fun AppLibraryFolderCard(
    folder: LauncherFolder,
    appsByKey: Map<String, AppInfo>,
    isLinked: Boolean,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    targetIconSize: Dp? = null,
    fillContainer: Boolean = false,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    allFolders: Map<String, LauncherFolder> = LocalLauncherFolders.current,
    showNotificationBadge: Boolean = true,
    onOpenFolder: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit = { onOpenFolder() },
    onLongPressApp: ((AppInfo, Rect?) -> Unit)? = null,
    onLongPressShortcut: ((PinnedShortcut, Rect?) -> Unit)? = null,
    onLongPressContact: ((CachedContact, Rect?) -> Unit)? = null,
    onLongPressSubfolder: ((LauncherFolder, Rect?) -> Unit)? = null,
    onLongPressFolder: (() -> Unit)? = null,
    folderSurfaceModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val sortContext = LocalFolderPreviewSortContext.current
    val iconSizePercent = LocalIconSizePercent.current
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

    val slotFetchLimit = if (fillContainer) 36 else 7
    val previewNowMillis = remember(folder.id, sortContext.usageStats) { System.currentTimeMillis() }
    val resolvedSlots = remember(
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
        cachedContacts,
        sortContext,
        previewNowMillis,
        slotFetchLimit
    ) {
        resolveOrderedFolderPreviewSlots(
            folder = folder,
            allFolders = allFolders,
            appsByKey = appsByKey,
            pinnedShortcuts = pinnedShortcuts,
            cachedContacts = cachedContacts,
            sortContext = sortContext,
            nowMillis = previewNowMillis,
            limit = slotFetchLimit
        )
    }

    val hasWidgets = folder.widgets.isNotEmpty()
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotificationsSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isOtherSmart = SmartFolders.isOtherAppsFolder(folder.id)
    val hasAccentBorder = isNotificationsSmart || isOtherSmart || isSmart || isLinked
    val iconCellShape = remember(iconShape) { iconComposeShape(iconShape) }

    BoxWithConstraints(
        modifier = if (fillContainer) modifier.fillMaxSize() else modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val safeMaxWidth = maxWidth.coerceAtLeast(64.dp)
        val safeMaxHeight = if (fillContainer) maxHeight.coerceAtLeast(64.dp) else safeMaxWidth
        val iconScale = iconSizePercent.coerceIn(
            IconAppearanceConfig.MIN_SIZE_PERCENT,
            IconAppearanceConfig.MAX_SIZE_PERCENT
        ) / 100f
        val desiredIconSize = (targetIconSize ?: (46.dp * iconScale)).coerceIn(24.dp, 88.dp)
        val desiredGap = (desiredIconSize * 0.16f).coerceIn(5.dp, 12.dp)
        val desiredPad = (desiredIconSize * 0.28f).coerceIn(8.dp, 18.dp)

        val cardWidth: Dp
        val cardHeight: Dp
        val gridCols: Int
        val gridRows: Int
        val innerPad: Dp
        val quadGap: Dp
        val quadSize: Dp

        if (fillContainer) {
            cardWidth = safeMaxWidth
            cardHeight = safeMaxHeight
            val minDim = minOf(cardWidth, cardHeight)
            val isNearSquare = (maxOf(cardWidth, cardHeight) / minDim) <= 1.25f
            innerPad = (minDim * if (isNearSquare) 0.11f else 0.09f).coerceIn(6.dp, 16.dp)
            quadGap = (minDim * 0.06f).coerceIn(4.dp, 10.dp)
            val availW = (cardWidth - innerPad * 2).coerceAtLeast(24.dp)
            val availH = (cardHeight - innerPad * 2).coerceAtLeast(24.dp)
            val stepPitch = (desiredIconSize + quadGap).coerceAtLeast(32.dp)
            val rawCols = ((availW + quadGap) / stepPitch).toInt().coerceIn(1, 6)
            val rawRows = ((availH + quadGap) / stepPitch).toInt().coerceIn(1, 6)
            // Keep at least 2 slots along the longer axis so enlarged cards always feel like a folder card
            gridCols = if (cardWidth >= cardHeight && rawCols < 2 && availW >= 56.dp) 2 else rawCols
            gridRows = if (cardHeight >= cardWidth && rawRows < 2 && availH >= 56.dp) 2 else rawRows
            val cellW = (availW - quadGap * (gridCols - 1)) / gridCols.toFloat()
            val cellH = (availH - quadGap * (gridRows - 1)) / gridRows.toFloat()
            quadSize = minOf(cellW, cellH, desiredIconSize * 1.15f).coerceAtLeast(22.dp)
        } else {
            val desiredCardSize = desiredIconSize * 2 + desiredGap + desiredPad * 2
            val squareSize = desiredCardSize.coerceIn(64.dp, safeMaxWidth)
            cardWidth = squareSize
            cardHeight = squareSize
            gridCols = 2
            gridRows = 2
            innerPad = (squareSize * 0.125f).coerceIn(5.dp, 18.dp)
            quadGap = (squareSize * 0.065f).coerceIn(4.dp, 12.dp)
            quadSize = ((squareSize - innerPad * 2 - quadGap) / 2f).coerceAtLeast(22.dp)
        }

        val minCardDim = minOf(cardWidth, cardHeight)
        val isNearSquareCard = (maxOf(cardWidth, cardHeight) / minCardDim) <= 1.22f
        val cardShape = remember(iconShape, isNearSquareCard, minCardDim) {
            if (isNearSquareCard) {
                iconComposeShape(iconShape)
            } else {
                RoundedCornerShape((minCardDim * 0.22f).coerceIn(16.dp, 28.dp))
            }
        }
        val totalSlots = (gridCols * gridRows).coerceAtLeast(1)
        val showMiniCluster = resolvedSlots.size > totalSlots && totalSlots >= 2
        val bigSlotCount = if (showMiniCluster) totalSlots - 1 else totalSlots
        val miniItemsForLastQuad = remember(
            resolvedSlots,
            showMiniCluster,
            bigSlotCount,
            shortcutIcons,
            cachedContactPhotos
        ) {
            if (!showMiniCluster) {
                emptyList()
            } else {
                resolvedSlots.drop(bigSlotCount).take(4).map { it.toMiniPreviewItem(shortcutIcons, cachedContactPhotos) }
            }
        }

        val emptyIconSize = (minCardDim * 0.36f).coerceIn(26.dp, 48.dp)
        val smartBadgeSize = (minCardDim * 0.145f).coerceIn(17.dp, 22.dp)

        Box(modifier = Modifier.size(width = cardWidth, height = cardHeight)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wallpaperBlurBackdrop(shape = cardShape, enabled = true)
                    .then(
                        if (palette.isTransparentTheme && !hasAccentBorder) {
                            Modifier.frostedGlassSurface(
                                palette = palette,
                                shape = cardShape,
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
                                            shape = cardShape,
                                            surfaceColor = palette.folderIconSurface,
                                            borderWidth = 0.dp,
                                            elevatedSheen = true
                                        )
                                    } else {
                                        Modifier
                                            .clip(cardShape)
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
                                    shape = cardShape
                                )
                        }
                    )
                    .then(folderSurfaceModifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPad),
                contentAlignment = Alignment.Center
            ) {
                if (resolvedSlots.isEmpty() && hasWidgets) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widgets),
                        contentDescription = folder.name,
                        tint = palette.secondary,
                        modifier = Modifier.size(emptyIconSize)
                    )
                } else if (resolvedSlots.isEmpty()) {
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(quadGap),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        for (rowIndex in 0 until gridRows) {
                            Row(horizontalArrangement = Arrangement.spacedBy(quadGap)) {
                                for (colIndex in 0 until gridCols) {
                                    val flatIndex = rowIndex * gridCols + colIndex
                                    val isMiniClusterCell = showMiniCluster && flatIndex == totalSlots - 1
                                    if (isMiniClusterCell) {
                                        val subPad = (quadSize * 0.08f).coerceIn(2.dp, 5.dp)
                                        val subGap = (quadSize * 0.08f).coerceIn(2.dp, 5.dp)
                                        val subCell = ((quadSize - subPad * 2 - subGap) / 2f).coerceAtLeast(8.dp)
                                        val clusterBg = if (palette.isTransparentTheme) {
                                            palette.cardSurfaceSubtle.copy(alpha = 0.45f)
                                        } else {
                                            palette.cardSurfaceSubtle
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(quadSize)
                                                .clip(iconCellShape)
                                                .background(clusterBg)
                                                .padding(subPad),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(subGap),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(subGap)) {
                                                    MiniFolderCell(miniItemsForLastQuad.getOrNull(0), subCell, iconShape, showPlaceholderWhenNull = false)
                                                    MiniFolderCell(miniItemsForLastQuad.getOrNull(1), subCell, iconShape, showPlaceholderWhenNull = false)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(subGap)) {
                                                    MiniFolderCell(miniItemsForLastQuad.getOrNull(2), subCell, iconShape, showPlaceholderWhenNull = false)
                                                    MiniFolderCell(miniItemsForLastQuad.getOrNull(3), subCell, iconShape, showPlaceholderWhenNull = false)
                                                }
                                            }
                                        }
                                    } else {
                                        AppLibraryBigIconSlot(
                                            slot = resolvedSlots.getOrNull(flatIndex),
                                            slotSize = quadSize,
                                            iconShape = iconShape,
                                            shortcutIcons = shortcutIcons,
                                            appIconByPackage = appIconByPackage,
                                            cachedContactPhotos = cachedContactPhotos,
                                            showNotificationBadge = showNotificationBadge,
                                            onLaunchApp = onLaunchApp,
                                            onLaunchShortcut = onLaunchShortcut,
                                            onOpenContact = onOpenContact,
                                            onOpenSubfolder = onOpenSubfolder,
                                            onLongPressApp = onLongPressApp,
                                            onLongPressShortcut = onLongPressShortcut,
                                            onLongPressContact = onLongPressContact,
                                            onLongPressSubfolder = onLongPressSubfolder,
                                            onLongPressFallback = onLongPressFolder
                                        )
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
                val badgeIconSize = (smartBadgeSize * 0.56f).coerceIn(10.dp, 13.dp)
                if (isNotificationsSmart) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(smartBadgeSize)
                            .clip(CircleShape)
                            .background(palette.primary)
                            .border(1.dp, palette.onPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = "Notifications folder",
                            tint = palette.onPrimary,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                } else if (isOtherSmart) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(smartBadgeSize)
                            .clip(CircleShape)
                            .background(palette.secondary)
                            .border(1.dp, palette.onSecondary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = "Other apps folder",
                            tint = palette.onSecondary,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                } else if (isSmart) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(smartBadgeSize)
                            .clip(CircleShape)
                            .background(Color(0xFFD97706))
                            .border(1.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star),
                            contentDescription = "Most used folder",
                            tint = Color.White,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                } else if (hasWidgets) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(smartBadgeSize)
                            .clip(CircleShape)
                            .background(Color(0xFF059669))
                            .border(1.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = "Contains widgets",
                            tint = Color.White,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLibraryBigIconSlot(
    slot: AppLibraryFolderSlotItem?,
    slotSize: Dp,
    iconShape: IconShapeOption,
    shortcutIcons: Map<String, ImageBitmap?>,
    appIconByPackage: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    showNotificationBadge: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit,
    onLongPressApp: ((AppInfo, Rect?) -> Unit)?,
    onLongPressShortcut: ((PinnedShortcut, Rect?) -> Unit)?,
    onLongPressContact: ((CachedContact, Rect?) -> Unit)?,
    onLongPressSubfolder: ((LauncherFolder, Rect?) -> Unit)?,
    onLongPressFallback: (() -> Unit)?
) {
    if (slot == null) {
        Box(modifier = Modifier.size(slotSize))
        return
    }
    val cellShape = remember(iconShape) { iconComposeShape(iconShape) }
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val boundsHolder = remember(slot) { AppLibrarySlotBoundsHolder() }
    val onTap: () -> Unit = {
        when (slot) {
            is AppLibraryFolderSlotItem.AppSlot -> onLaunchApp(slot.app)
            is AppLibraryFolderSlotItem.ShortcutSlot -> onLaunchShortcut(slot.shortcut)
            is AppLibraryFolderSlotItem.ContactSlot -> onOpenContact(slot.contact)
            is AppLibraryFolderSlotItem.SubfolderSlot -> onOpenSubfolder(slot.folder)
        }
    }
    val onItemLongPress: (() -> Unit)? = when (slot) {
        is AppLibraryFolderSlotItem.AppSlot -> onLongPressApp?.let { cb ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                cb(slot.app, boundsHolder.rect)
            }
        }
        is AppLibraryFolderSlotItem.ShortcutSlot -> onLongPressShortcut?.let { cb ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                cb(slot.shortcut, boundsHolder.rect)
            }
        }
        is AppLibraryFolderSlotItem.ContactSlot -> onLongPressContact?.let { cb ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                cb(slot.contact, boundsHolder.rect)
            }
        }
        is AppLibraryFolderSlotItem.SubfolderSlot -> onLongPressSubfolder?.let { cb ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                cb(slot.folder, boundsHolder.rect)
            }
        }
    } ?: onLongPressFallback
    val clickMod = if (onItemLongPress != null) {
        Modifier.combinedClickable(
            onClick = onTap,
            onLongClick = onItemLongPress
        )
    } else {
        Modifier.clickable(onClick = onTap)
    }
    Box(
        modifier = Modifier
            .size(slotSize)
            .onGloballyPositioned { boundsHolder.rect = it.boundsInRoot() }
            .clip(cellShape)
            .then(clickMod),
        contentAlignment = Alignment.Center
    ) {
        when (slot) {
            is AppLibraryFolderSlotItem.AppSlot -> AppIconImage(
                app = slot.app,
                size = slotSize,
                iconShape = iconShape,
                showNotificationBadge = showNotificationBadge
            )
            is AppLibraryFolderSlotItem.ShortcutSlot -> PinnedShortcutIcon(
                shortcut = slot.shortcut,
                icon = shortcutIcons[slot.shortcut.id],
                parentAppIcon = appIconByPackage[slot.shortcut.packageName],
                size = slotSize,
                iconShape = iconShape
            )
            is AppLibraryFolderSlotItem.ContactSlot -> ContactAvatarIcon(
                displayName = slot.contact.displayName,
                photo = cachedContactPhotos[slot.contact.lookupKey],
                size = slotSize,
                iconShape = iconShape,
                showBadge = true,
                contactLookupKey = slot.contact.lookupKey
            )
            is AppLibraryFolderSlotItem.SubfolderSlot -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cellShape)
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = slot.folder.name,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size((slotSize * 0.56f).coerceAtLeast(14.dp))
                )
            }
        }
    }
}

@Composable
private fun MiniFolderCell(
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

@Composable
fun PinnedShortcutIcon(
    shortcut: PinnedShortcut,
    icon: ImageBitmap?,
    parentAppIcon: ImageBitmap? = null,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val builtinAction = LauncherBuiltinShortcuts.resolveAction(shortcut)
    if (builtinAction == LauncherActionType.NOTIFICATIONS) {
        AllNotificationsShortcutIcon(
            size = size,
            iconShape = iconShape,
            isPinnedBadge = isPinnedBadge,
            modifier = modifier
        )
        return
    }
    if (builtinAction != null) {
        LauncherActionShortcutIcon(
            action = builtinAction,
            size = size,
            iconShape = iconShape,
            isPinnedBadge = isPinnedBadge,
            modifier = modifier
        )
        return
    }
    if (LauncherBuiltinShortcuts.isNotificationHistory(shortcut)) {
        NotificationHistoryShortcutIcon(
            size = size,
            iconShape = iconShape,
            isPinnedBadge = isPinnedBadge,
            modifier = modifier
        )
        return
    }
    if (LauncherBuiltinShortcuts.isPopupWidget(shortcut)) {
        PopupWidgetShortcutIcon(
            label = shortcut.label,
            icon = icon,
            size = size,
            iconShape = iconShape,
            isPinnedBadge = isPinnedBadge,
            modifier = modifier
        )
        return
    }
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val ownerBadgeBaseDp = (size.value * 0.36f).coerceIn(14f, 22f)
    val fallbackPlateBg = if (palette.isDark) {
        lerp(Color(0xFF151C28), palette.primaryContainer, 0.25f)
    } else {
        lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.35f)
    }

    Box(modifier = modifier.size(size)) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = shortcut.label,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
                    .background(fallbackPlateBg)
                    .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shortcut),
                    contentDescription = shortcut.label,
                    tint = palette.primary,
                    modifier = Modifier.size(size * 0.48f)
                )
            }
        }

        IconTileCornerBadges(
            isPinned = isPinnedBadge,
            showShortcutOwner = true,
            shortcutOwnerIcon = parentAppIcon,
            shortcutOwnerBaseSizeDp = ownerBadgeBaseDp
        )
    }
}

private val ContactAvatarPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFF059669),
    Color(0xFFD97706),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFF0891B2),
    Color(0xFFEA580C),
    Color(0xFF4F46E5)
)

@Composable
fun ContactAvatarIcon(
    displayName: String,
    photo: ImageBitmap?,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    showBadge: Boolean = true,
    contactLookupKey: String? = null,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val initials = remember(displayName) {
        val parts = displayName.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts.first().take(1)}${parts.last().take(1)}".uppercase()
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "?"
        }
    }
    val accentBg = remember(displayName) {
        val idx = (displayName.lowercase().hashCode() and 0x7fffffff) % ContactAvatarPalette.size
        ContactAvatarPalette[idx]
    }
    val badgeSize = (size * 0.34f).coerceIn(13.dp, 20.dp)

    Box(modifier = modifier.size(size)) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = displayName,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    style = if (size >= 44.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        if (showBadge && !LocalIconBadgeAppearance.current.suppressIconOverlayBadges) {
            val palette = LocalLauncherPalette.current
            val savedDefault = contactLookupKey?.let { LocalContactDefaultActions.current[it] }
            val badgeIconRes = when (savedDefault?.type) {
                ContactDefaultActionType.CALL -> R.drawable.ic_call
                ContactDefaultActionType.SMS -> R.drawable.ic_message
                ContactDefaultActionType.EMAIL -> R.drawable.ic_send
                ContactDefaultActionType.DYNAMIC_APP -> R.drawable.ic_star
                ContactDefaultActionType.OPEN_CARD, null -> R.drawable.ic_person
            }
            val hasDefault = savedDefault != null
            val badgeBg = when {
                hasDefault && savedDefault.type == ContactDefaultActionType.CALL -> palette.secondaryContainer
                hasDefault -> palette.primaryContainer
                palette.isDark -> Color(0xEE0F172A)
                else -> Color(0xF5FFFFFF)
            }
            val badgeBorder = when {
                hasDefault && savedDefault.type == ContactDefaultActionType.CALL -> palette.secondary
                hasDefault -> palette.primary
                palette.isDark -> Color(0xCCFFFFFF)
                else -> Color(0x380F172A)
            }
            val badgeTint = when {
                hasDefault && savedDefault.type == ContactDefaultActionType.CALL -> palette.onSecondaryContainer
                hasDefault -> palette.onPrimaryContainer
                else -> palette.secondary
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .border(1.dp, badgeBorder, CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(badgeIconRes),
                    contentDescription = savedDefault?.displaySummary(),
                    tint = badgeTint,
                    modifier = Modifier.fillMaxSize(0.85f)
                )
            }
        }

        if (isPinnedBadge) {
            IconTileCornerBadges(isPinned = true)
        }
    }
}

internal fun launcherActionIconRes(action: LauncherActionType): Int = when (action) {
    LauncherActionType.LOCK_SCREEN -> R.drawable.ic_lock
    LauncherActionType.PULL_NOTIFICATIONS -> R.drawable.ic_arrow_down
    LauncherActionType.PULL_STATUS_BAR -> R.drawable.ic_settings
    LauncherActionType.RECENTS -> R.drawable.ic_apps
    LauncherActionType.APP_DRAWER -> R.drawable.ic_apps
    LauncherActionType.SEARCH -> R.drawable.ic_search
    LauncherActionType.NOTIFICATIONS -> R.drawable.ic_notifications
    LauncherActionType.SETTINGS -> R.drawable.ic_settings
    LauncherActionType.LOCK_ALL_APPS -> R.drawable.ic_cat_shield
}

@Composable
private fun LauncherActionShortcutIcon(
    action: LauncherActionType,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val plateBg = if (palette.isDark) {
        lerp(Color(0xFF151C28), palette.primaryContainer, 0.25f)
    } else {
        lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.35f)
    }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(containerShape)
                .background(plateBg)
                .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(launcherActionIconRes(action)),
                contentDescription = action.label,
                tint = palette.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        IconTileCornerBadges(isPinned = isPinnedBadge)
    }
}

@Composable
private fun PopupWidgetShortcutIcon(
    label: String,
    icon: ImageBitmap?,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val plateBg = if (palette.isDark) {
        lerp(Color(0xFF151C28), palette.primaryContainer, 0.28f)
    } else {
        lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.38f)
    }
    val badgeSize = (size * 0.36f).coerceIn(13.dp, 20.dp)
    Box(modifier = modifier.size(size)) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = label,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
            )
            if (!LocalIconBadgeAppearance.current.suppressIconOverlayBadges) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xEE0F172A) else Color(0xF5FFFFFF))
                        .border(1.dp, palette.primary.copy(alpha = 0.7f), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widgets),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.fillMaxSize(0.85f)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(containerShape)
                    .background(plateBg)
                    .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widgets),
                    contentDescription = label,
                    tint = palette.primary,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
        IconTileCornerBadges(isPinned = isPinnedBadge)
    }
}

@Composable
private fun AllNotificationsShortcutIcon(
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val plateBg = if (palette.isDark) {
        lerp(Color(0xFF151C28), palette.primaryContainer, 0.25f)
    } else {
        lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.35f)
    }
    val allBadges = LocalNotificationBadgesByPackage.current
    val allCountBadge = remember(allBadges) { aggregateAllNotificationsBadge(allBadges) }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(containerShape)
                .background(plateBg)
                .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_notifications),
                contentDescription = "All notifications",
                tint = palette.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        IconTileCornerBadges(
            countBadge = allCountBadge,
            isPinned = isPinnedBadge
        )
    }
}

@Composable
private fun NotificationHistoryShortcutIcon(
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val plateBg = if (palette.isDark) {
        lerp(Color(0xFF151C28), palette.primaryContainer, 0.25f)
    } else {
        lerp(Color(0xFFF8FAFC), palette.primaryContainer, 0.35f)
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(containerShape)
                .background(plateBg)
                .border(1.dp, palette.primary.copy(alpha = 0.65f), containerShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = "Notification history",
                tint = palette.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        IconTileCornerBadges(isPinned = isPinnedBadge)
    }
}

@Composable
fun GridTileLabel(
    text: String,
    onWallpaper: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val showLabelBg = LocalShowIconLabelBackground.current
    val labelSizeSp = LocalIconLabelSizeSp.current.coerceIn(
        IconAppearanceConfig.MIN_LABEL_SIZE_SP,
        IconAppearanceConfig.MAX_LABEL_SIZE_SP
    )
    val baseStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = labelSizeSp.sp,
        lineHeight = (labelSizeSp + 3).sp
    )
    val labelStyle = if (onWallpaper && !showLabelBg) {
        baseStyle.copy(
            shadow = Shadow(
                color = palette.homeTextShadow,
                offset = Offset(0f, 1.4f),
                blurRadius = 5.0f
            )
        )
    } else if (palette.isTransparentTheme && !showLabelBg) {
        baseStyle.copy(
            shadow = Shadow(
                color = if (palette.isDark) Color(0x88000000) else Color(0x66FFFFFF),
                offset = Offset(0f, 1.0f),
                blurRadius = 3.5f
            )
        )
    } else {
        baseStyle
    }
    val textColor = when {
        showLabelBg -> palette.textPrimary
        onWallpaper -> palette.homeTextPrimary
        else -> palette.textPrimary
    }
    if (showLabelBg) {
        val bgColor = palette.cardSurfaceElevated.copy(alpha = 0.78f)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .wrapContentWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(bgColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = labelStyle,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Text(
            text = text,
            style = labelStyle,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
