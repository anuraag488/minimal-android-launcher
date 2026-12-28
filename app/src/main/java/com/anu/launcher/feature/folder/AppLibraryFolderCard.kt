package com.anu.launcher.feature.folder
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.IconTileCornerBadges
import com.anu.launcher.core.ui.LocalIconBadgeAppearance
import com.anu.launcher.core.ui.LocalNotificationBadgesByPackage
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.aggregateFolderNotificationBadge
import com.anu.launcher.core.ui.iconComposeShape
import androidx.compose.ui.graphics.RectangleShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback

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
    val basePalette = LocalLauncherPalette.current
    val folderOverride = LocalSurfaceColorOverrides.current.folder
    val palette = remember(basePalette, folderOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.FOLDER, folderOverride)
    }
    val badgeAppearance = LocalIconBadgeAppearance.current
    val sortContext = LocalFolderPreviewConfig.current.sortContext
    val iconSizePercent = LocalFolderPreviewConfig.current.iconSizePercent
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
    val effectiveSort = resolveEffectiveFolderPreviewSort(folder, sortContext.defaultSortMode)
    val needsUsageStats = effectiveSort == FolderSortMode.USAGE && !SmartFolders.isNotificationsFolder(folder.id)
    val usageStatsForSort = if (needsUsageStats) {
        sortContext.usageStatsProvider?.invoke() ?: sortContext.usageStats
    } else {
        emptyMap()
    }
    val previewNowMillis = remember(folder.id, usageStatsForSort) {
        if (needsUsageStats) System.currentTimeMillis() else 0L
    }
    val effectiveSortContext = remember(sortContext.defaultSortMode, usageStatsForSort) {
        FolderPreviewSortContext(
            defaultSortMode = sortContext.defaultSortMode,
            usageStats = usageStatsForSort
        )
    }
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
        effectiveSortContext,
        previewNowMillis,
        slotFetchLimit
    ) {
        resolveOrderedFolderPreviewSlots(
            folder = folder,
            allFolders = allFolders,
            appsByKey = appsByKey,
            pinnedShortcuts = pinnedShortcuts,
            cachedContacts = cachedContacts,
            sortContext = effectiveSortContext,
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
        val cardShape = remember(iconShape, isNearSquareCard, minCardDim, folderOverride.cornerRadiusDp) {
            folderOverride.cornerRadiusDp?.let { RoundedCornerShape(it.coerceIn(0, 32).dp) } ?: when {
                isNearSquareCard -> iconComposeShape(iconShape)
                iconShape == IconShapeOption.SQUARE -> RectangleShape
                iconShape == IconShapeOption.SOFT_SQUARE -> RoundedCornerShape((minCardDim * 0.08f).coerceIn(6.dp, 12.dp))
                else -> RoundedCornerShape((minCardDim * 0.22f).coerceIn(16.dp, 28.dp))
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

        val hasCustomFolderBorder = folderOverride.border != null || folderOverride.borderOpacityPercent != null
        val hideFolderBorder = folderOverride.borderOpacityPercent == 0
        val useAccentBorder = !hasCustomFolderBorder && hasAccentBorder
        val useGlassRim = !hideFolderBorder && palette.isTransparentTheme && !useAccentBorder

        Box(modifier = Modifier.size(width = cardWidth, height = cardHeight)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wallpaperBlurBackdrop(shape = cardShape, enabled = true)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = cardShape,
                        surfaceColor = palette.folderIconSurface,
                        borderWidth = if (useGlassRim) 1.dp else 0.dp,
                        elevatedSheen = true
                    )
                    .then(
                        if (hideFolderBorder || useGlassRim) {
                            Modifier
                        } else {
                            Modifier.border(
                                width = 1.dp,
                                color = when {
                                    useAccentBorder && isNotificationsSmart -> palette.primary.copy(alpha = 0.85f)
                                    useAccentBorder && isOtherSmart -> palette.secondary.copy(alpha = 0.85f)
                                    useAccentBorder && isSmart -> palette.tertiary.copy(alpha = 0.85f)
                                    useAccentBorder && isLinked -> palette.primary.copy(alpha = 0.8f)
                                    else -> palette.folderIconBorder
                                },
                                shape = cardShape
                            )
                        }
                    )
                    .then(folderSurfaceModifier)
            )
            ProvideSurfaceTextScale(LauncherSurfaceTarget.FOLDER) {
            com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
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
                            .background(palette.tertiary)
                            .border(1.dp, palette.onTertiary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star),
                            contentDescription = "Frequent folder",
                            tint = palette.onTertiary,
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
                            .background(palette.success)
                            .border(1.dp, palette.onSuccess, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = "Contains widgets",
                            tint = palette.onSuccess,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                }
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

