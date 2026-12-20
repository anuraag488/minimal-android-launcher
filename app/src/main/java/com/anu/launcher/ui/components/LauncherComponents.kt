package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.HoverTarget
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
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.ContactDefaultActionType

@Immutable
data class NotificationBadgeInfo(
    val count: Int,
    val hasUnseen: Boolean
)

@Immutable
data class IconBadgeAppearance(
    val badgeSizePercent: Int = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
    val badgeOrder: List<IconBadgeType> = IconBadgeType.DEFAULT_ORDER,
    val pinCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_PIN_CORNER,
    val countCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_COUNT_CORNER,
    val linkCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_LINK_CORNER,
    val shortcutCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_SHORTCUT_CORNER,
    val showShortcutOwnerBadge: Boolean = true,
    val suppressIconOverlayBadges: Boolean = false
)

val LocalNotificationBadgesByPackage = compositionLocalOf<Map<String, NotificationBadgeInfo>> { emptyMap() }
val LocalIconLabelSizeSp = compositionLocalOf { IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP }
val LocalShowIconLabelBackground = compositionLocalOf { false }
val LocalIconBadgeAppearance = compositionLocalOf { IconBadgeAppearance() }
val LocalLockedAppKeys = compositionLocalOf<Set<String>> { emptySet() }
val LocalContactDefaultActions = compositionLocalOf<Map<String, ContactDefaultAction>> { emptyMap() }

// Unseen notification badges read contrast-verified palette.success
private val WHITESPACE_REGEX = Regex("\\s+")

private fun BadgeCornerPosition.toAlignment(): Alignment = when (this) {
    BadgeCornerPosition.TOP_LEFT -> Alignment.TopStart
    BadgeCornerPosition.TOP_RIGHT -> Alignment.TopEnd
    BadgeCornerPosition.BOTTOM_LEFT -> Alignment.BottomStart
    BadgeCornerPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
}

@Composable
fun NotificationCountBadge(
    count: Int,
    hasUnseen: Boolean = false,
    scaleMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    if (count <= 0) return
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val scale = (IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f) * scaleMultiplier
    val minSizeDp = (18f * scale).coerceIn(11f, 32f).dp
    val borderDp = (1.25f * scale).coerceIn(0.75f, 2f).dp
    val hPadDp = (4f * scale).coerceIn(2f, 8f).dp
    val textSp = (10f * scale).coerceIn(6.5f, 17f)
    val badgeBg = if (hasUnseen) palette.success else palette.danger
    val badgeFg = if (hasUnseen) palette.onSuccess else palette.onDanger
    val badgeText = if (count > 99) "99+" else count.toString()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = minSizeDp, minHeight = minSizeDp)
            .clip(CircleShape)
            .background(badgeBg)
            .border(borderDp, Color.White, CircleShape)
            .padding(horizontal = if (badgeText.length > 1) hPadDp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = badgeText,
            color = badgeFg,
            fontSize = textSp.sp,
            lineHeight = (textSp + 1f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun IconPinBadgePill(
    scaleMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val scale = (IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f) * scaleMultiplier
    val pillDp = (17f * scale).coerceIn(10f, 30f).dp
    val iconDp = (10f * scale).coerceIn(6f, 18f).dp
    val borderDp = (1f * scale).coerceIn(0.6f, 1.8f).dp
    Box(
        modifier = modifier
            .size(pillDp)
            .clip(CircleShape)
            .background(palette.primary)
            .border(borderDp, palette.onPrimary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_pin),
            contentDescription = "Pinned",
            tint = palette.onPrimary,
            modifier = Modifier.size(iconDp)
        )
    }
}

@Composable
fun IconLinkBadgePill(
    scaleMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val scale = (IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f) * scaleMultiplier
    val pillDp = (18f * scale).coerceIn(10f, 30f).dp
    val iconDp = (11f * scale).coerceIn(6f, 19f).dp
    val borderDp = (1f * scale).coerceIn(0.6f, 1.8f).dp
    Box(
        modifier = modifier
            .size(pillDp)
            .clip(CircleShape)
            .background(palette.primary)
            .border(borderDp, palette.onPrimary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_link),
            contentDescription = "Linked folder",
            tint = palette.onPrimary,
            modifier = Modifier.size(iconDp)
        )
    }
}

@Composable
fun IconShortcutOwnerBadgePill(
    parentAppIcon: ImageBitmap?,
    baseSizeDp: Float = 17f,
    scaleMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    val scale = (IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f) * scaleMultiplier
    val pillDp = (baseSizeDp * scale).coerceIn(10f, 34f).dp
    val borderDp = (1f * scale).coerceIn(0.6f, 1.8f).dp
    val innerPadDp = (1.5f * scale).coerceIn(1f, 3f).dp
    val cornerBadgeBg = if (palette.isDark) Color(0xEE0F172A) else Color(0xF5FFFFFF)
    val cornerBadgeBorder = if (palette.isDark) Color(0xCCFFFFFF) else Color(0x380F172A)
    Box(
        modifier = modifier
            .size(pillDp)
            .clip(CircleShape)
            .background(cornerBadgeBg)
            .border(borderDp, cornerBadgeBorder, CircleShape)
            .padding(innerPadDp),
        contentAlignment = Alignment.Center
    ) {
        if (parentAppIcon != null) {
            Image(
                bitmap = parentAppIcon,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_shortcut),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.fillMaxSize(0.75f)
            )
        }
    }
}

@Composable
private fun BoxScope.IconTileCornerBadges(
    countBadge: NotificationBadgeInfo? = null,
    isPinned: Boolean = false,
    isLinked: Boolean = false,
    showShortcutOwner: Boolean = false,
    shortcutOwnerIcon: ImageBitmap? = null,
    shortcutOwnerBaseSizeDp: Float = 18f
) {
    val appearance = LocalIconBadgeAppearance.current
    if (appearance.suppressIconOverlayBadges) return

    val activeOrdered = remember(
        appearance.badgeOrder,
        appearance.showShortcutOwnerBadge,
        countBadge?.count,
        isPinned,
        isLinked,
        showShortcutOwner
    ) {
        IconBadgeType.sanitizeOrder(appearance.badgeOrder).filter { type ->
            when (type) {
                IconBadgeType.PIN -> isPinned
                IconBadgeType.COUNT -> countBadge != null && countBadge.count > 0
                IconBadgeType.LINK -> isLinked
                IconBadgeType.SHORTCUT -> showShortcutOwner && appearance.showShortcutOwnerBadge
            }
        }
    }
    if (activeOrdered.isEmpty()) return

    val cornerOf: (IconBadgeType) -> BadgeCornerPosition = { type ->
        when (type) {
            IconBadgeType.PIN -> appearance.pinCorner
            IconBadgeType.COUNT -> appearance.countCorner
            IconBadgeType.LINK -> appearance.linkCorner
            IconBadgeType.SHORTCUT -> appearance.shortcutCorner
        }
    }

    val groupedByCorner = LinkedHashMap<BadgeCornerPosition, MutableList<IconBadgeType>>()
    activeOrdered.forEach { type ->
        groupedByCorner.getOrPut(cornerOf(type)) { mutableListOf() }.add(type)
    }

    @Composable
    fun RenderSingleBadge(type: IconBadgeType, badgeModifier: Modifier = Modifier) {
        when (type) {
            IconBadgeType.PIN -> IconPinBadgePill(modifier = badgeModifier)
            IconBadgeType.COUNT -> {
                if (countBadge != null && countBadge.count > 0) {
                    NotificationCountBadge(
                        count = countBadge.count,
                        hasUnseen = countBadge.hasUnseen,
                        modifier = badgeModifier
                    )
                }
            }
            IconBadgeType.LINK -> IconLinkBadgePill(modifier = badgeModifier)
            IconBadgeType.SHORTCUT -> IconShortcutOwnerBadgePill(
                parentAppIcon = shortcutOwnerIcon,
                baseSizeDp = shortcutOwnerBaseSizeDp,
                modifier = badgeModifier
            )
        }
    }

    groupedByCorner.forEach { (corner, types) ->
        if (types.size == 1) {
            RenderSingleBadge(
                type = types.first(),
                badgeModifier = Modifier.align(corner.toAlignment())
            )
        } else {
            Row(
                modifier = Modifier.align(corner.toAlignment()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                types.forEach { type ->
                    RenderSingleBadge(type = type)
                }
            }
        }
    }
}

@Composable
fun CompactChipTrailingBadges(
    chipScale: Float = 1f,
    isPinned: Boolean = false,
    notificationBadge: NotificationBadgeInfo? = null,
    isLinked: Boolean = false,
    showShortcutOwner: Boolean = false,
    shortcutOwnerIcon: ImageBitmap? = null
) {
    val appearance = LocalIconBadgeAppearance.current
    val pillScale = chipScale.coerceIn(0.75f, 1.35f)
    val ordered = IconBadgeType.sanitizeOrder(appearance.badgeOrder)
    val gapDp = (4f * pillScale).coerceIn(3f, 6f).dp
    ordered.forEach { type ->
        when (type) {
            IconBadgeType.PIN -> if (isPinned) {
                Spacer(modifier = Modifier.width(gapDp))
                IconPinBadgePill(scaleMultiplier = pillScale)
            }
            IconBadgeType.LINK -> if (isLinked) {
                Spacer(modifier = Modifier.width(gapDp))
                IconLinkBadgePill(scaleMultiplier = pillScale)
            }
            IconBadgeType.SHORTCUT -> if (showShortcutOwner && appearance.showShortcutOwnerBadge) {
                Spacer(modifier = Modifier.width(gapDp))
                IconShortcutOwnerBadgePill(
                    parentAppIcon = shortcutOwnerIcon,
                    baseSizeDp = 17f,
                    scaleMultiplier = pillScale
                )
            }
            IconBadgeType.COUNT -> if (notificationBadge != null && notificationBadge.count > 0) {
                Spacer(modifier = Modifier.width(gapDp))
                NotificationCountBadge(
                    count = notificationBadge.count,
                    hasUnseen = notificationBadge.hasUnseen,
                    scaleMultiplier = pillScale
                )
            }
        }
    }
}

internal fun estimateCompactChipTrailingBadgesWidthDp(
    appearance: IconBadgeAppearance,
    chipScale: Float,
    isPinned: Boolean = false,
    notificationCount: Int = 0,
    isLinked: Boolean = false,
    showShortcutOwner: Boolean = false
): Float {
    val pillScale = chipScale.coerceIn(0.75f, 1.35f)
    val gap = (4f * pillScale).coerceIn(3f, 6f)
    var total = 0f
    if (isPinned) {
        val s = (IconBadgeConfig.sanitizeSizePercent(appearance.badgeSizePercent) / 100f) * pillScale
        total += gap + (17f * s).coerceIn(10f, 30f)
    }
    if (isLinked) {
        val s = (IconBadgeConfig.sanitizeSizePercent(appearance.badgeSizePercent) / 100f) * pillScale
        total += gap + (18f * s).coerceIn(10f, 30f)
    }
    if (showShortcutOwner && appearance.showShortcutOwnerBadge) {
        val s = (IconBadgeConfig.sanitizeSizePercent(appearance.badgeSizePercent) / 100f) * pillScale
        total += gap + (17f * s).coerceIn(10f, 34f)
    }
    if (notificationCount > 0) {
        val s = (IconBadgeConfig.sanitizeSizePercent(appearance.badgeSizePercent) / 100f) * pillScale
        val digitsExtra = if (notificationCount >= 10) 7f * s else 0f
        total += gap + (18f * s).coerceIn(11f, 32f) + digitsExtra
    }
    return total
}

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

val LocalLauncherFolders = compositionLocalOf<Map<String, LauncherFolder>> { emptyMap() }

internal fun aggregateAllNotificationsBadge(
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    if (badgesByPackage.isEmpty()) return null
    var totalCount = 0
    var anyUnseen = false
    badgesByPackage.values.forEach { info ->
        if (info.count > 0) {
            totalCount += info.count
            if (info.hasUnseen) anyUnseen = true
        }
    }
    return if (totalCount > 0) NotificationBadgeInfo(totalCount, anyUnseen) else null
}

internal fun aggregateFolderNotificationBadge(
    folder: LauncherFolder,
    allFolders: Map<String, LauncherFolder>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? {
    if (badgesByPackage.isEmpty()) return null
    val packages = HashSet<String>()
    val visited = HashSet<String>()
    val queue = ArrayDeque<LauncherFolder>()
    queue.add(folder)
    visited.add(folder.id)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        cur.appKeys.forEach { key ->
            val pkg = key.substringBefore('/')
            if (pkg.isNotBlank()) {
                val hashIdx = key.indexOf("#u")
                val badgeKey = if (hashIdx >= 0) "$pkg${key.substring(hashIdx)}" else pkg
                packages.add(badgeKey)
            }
        }
        cur.childFolderIds.forEach { cid ->
            if (visited.add(cid)) {
                allFolders[cid]?.let { queue.addLast(it) }
            }
        }
    }
    var totalCount = 0
    var anyUnseen = false
    packages.forEach { pkg ->
        val info = badgesByPackage[pkg]
        if (info != null && info.count > 0) {
            totalCount += info.count
            if (info.hasUnseen) anyUnseen = true
        }
    }
    return if (totalCount > 0) NotificationBadgeInfo(totalCount, anyUnseen) else null
}

private sealed interface MiniFolderPreviewItem {
    data class BitmapOrInitial(val bitmap: ImageBitmap?, val label: String) : MiniFolderPreviewItem
    data class NestedFolderBadge(val label: String) : MiniFolderPreviewItem
    data class BuiltinIconBadge(val iconRes: Int, val label: String) : MiniFolderPreviewItem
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
    val previewBitmaps = remember(
        folder.childFolderIds,
        folder.appKeys,
        folder.shortcutIds,
        folder.contactLookupKeys,
        allFolders,
        appsByKey,
        pinnedShortcuts,
        shortcutIcons,
        cachedContacts,
        cachedContactPhotos
    ) {
        buildList<MiniFolderPreviewItem> {
            folder.childFolderIds.forEach { childId ->
                val child = allFolders[childId]
                if (child != null) {
                    add(MiniFolderPreviewItem.NestedFolderBadge(child.name))
                }
            }
            folder.appKeys.mapNotNull { appsByKey[it] }.forEach { app ->
                add(MiniFolderPreviewItem.BitmapOrInitial(app.icon, app.label))
            }
            folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }.forEach { sc ->
                val action = LauncherBuiltinShortcuts.resolveAction(sc)
                when {
                    action != null ->
                        add(MiniFolderPreviewItem.BuiltinIconBadge(launcherActionIconRes(action), sc.label))
                    LauncherBuiltinShortcuts.isNotificationHistory(sc) ->
                        add(MiniFolderPreviewItem.BuiltinIconBadge(R.drawable.ic_history, sc.label))
                    LauncherBuiltinShortcuts.isPopupWidget(sc) && shortcutIcons[sc.id] == null ->
                        add(MiniFolderPreviewItem.BuiltinIconBadge(R.drawable.ic_widgets, sc.label))
                    else ->
                        add(MiniFolderPreviewItem.BitmapOrInitial(shortcutIcons[sc.id], sc.label))
                }
            }
            folder.contactLookupKeys.mapNotNull { cachedContacts[it] }.forEach { c ->
                add(MiniFolderPreviewItem.BitmapOrInitial(cachedContactPhotos[c.lookupKey], c.displayName))
            }
        }.take(4)
    }
    val palette = LocalLauncherPalette.current
    val hasWidgets = folder.widgets.isNotEmpty()
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotificationsSmart = SmartFolders.isNotificationsFolder(folder.id)
    val categoryIconRes = remember(folder.iconCategory) { folderCategoryDrawableResForKey(folder.iconCategory) }
    val customCategoryTint = remember(folder.iconColorArgb, palette.primary) {
        folder.iconColorArgb?.let { Color(it) } ?: palette.primary
    }
    val folderShape = remember(iconShape) { iconComposeShape(iconShape) }
    val innerPadding = (size * 0.13f).coerceIn(4.dp, 9.dp)
    val cellGap = (size * 0.055f).coerceIn(2.dp, 4.dp)
    val miniCellSize = ((size - innerPadding * 2 - cellGap) / 2f).coerceAtLeast(10.dp)
    val emptyIconSize = (size * 0.48f).coerceIn(18.dp, 32.dp)
    val categoryIconSize = (size * 0.54f).coerceIn(18.dp, 38.dp)

    Box(modifier = modifier.size(size)) {
        val hasCustomColorAccent = categoryIconRes != null && folder.iconColorArgb != null
        val hasAccentBorder = isNotificationsSmart || isSmart || isLinked || hasCustomColorAccent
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
                            .then(
                                if (hasCustomColorAccent) {
                                    Modifier.background(
                                        customCategoryTint.copy(alpha = if (palette.isDark) 0.18f else 0.12f)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    isNotificationsSmart -> palette.primary.copy(alpha = 0.85f)
                                    isSmart -> palette.tertiary.copy(alpha = 0.85f)
                                    hasCustomColorAccent -> customCategoryTint.copy(alpha = 0.82f)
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
            if (categoryIconRes != null) {
                Icon(
                    painter = painterResource(categoryIconRes),
                    contentDescription = folder.name,
                    tint = customCategoryTint,
                    modifier = Modifier.size(categoryIconSize)
                )
            } else if (previewBitmaps.isEmpty() && hasWidgets) {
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
                            isSmart -> R.drawable.ic_star
                            else -> R.drawable.ic_folder
                        }
                    ),
                    contentDescription = folder.name,
                    tint = when {
                        isNotificationsSmart -> palette.primary
                        isSmart -> palette.tertiary
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(emptyIconSize)
                )
            } else {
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

@Composable
private fun MiniFolderCell(
    item: MiniFolderPreviewItem?,
    cellSize: Dp,
    iconShape: IconShapeOption
) {
    val cellShape = remember(iconShape) { iconComposeShape(iconShape) }
    val palette = LocalLauncherPalette.current
    when (item) {
        is MiniFolderPreviewItem.BitmapOrInitial -> {
            if (item.bitmap != null) {
                Image(
                    bitmap = item.bitmap,
                    contentDescription = item.label,
                    modifier = Modifier.size(cellSize)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(cellSize)
                        .clip(cellShape)
                        .background(palette.cardSurfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.label.take(1).uppercase(),
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.labelSmall
                    )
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
                    tint = palette.primary,
                    modifier = Modifier.size((cellSize * 0.68f).coerceAtLeast(8.dp))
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
                    modifier = Modifier.size((cellSize * 0.62f).coerceAtLeast(8.dp))
                )
            }
        }
        null -> {
            Box(
                modifier = Modifier
                    .size(cellSize)
                    .clip(cellShape)
                    .background(palette.divider)
            )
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

@Composable
fun DragFloatingPreview(
    payload: DragPayload,
    hoverTarget: HoverTarget?,
    folders: Map<String, LauncherFolder>,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val subtitle = when (hoverTarget) {
        is HoverTarget.DrawerApp -> "Drop to create drawer folder"
        is HoverTarget.HomeApp -> when (payload) {
            is DragPayload.HomeFolder,
            is DragPayload.HomePinnedShortcut,
            is DragPayload.HomeContact -> "Drop to swap"
            else -> "Drop to create folder"
        }
        is HoverTarget.DrawerFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            "Drop to add to $name"
        }
        is HoverTarget.HomeFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            when (payload) {
                is DragPayload.HomeFolder -> "Drop to swap"
                is DragPayload.HomeWidget -> "Drop to place widget in $name"
                else -> "Drop to add to $name"
            }
        }
        is HoverTarget.HomeGridSlot -> {
            if (hoverTarget.canPlace) "Drop to place here" else "Space occupied"
        }
        HoverTarget.TopHomeDropZone -> "Release or move onto Home"
        HoverTarget.TopRemoveZone -> "Release to remove"
        HoverTarget.TopUninstallZone -> "Release to uninstall"
        HoverTarget.BottomCancelZone -> "Release to cancel"
        is HoverTarget.TopPageDropZone -> "Drop to move to Page ${hoverTarget.pageIndex + 1}"
        is HoverTarget.TopNewPageDropZone -> if (hoverTarget.atLeft) "Drop to place on new left page" else "Drop to place on new page"
        null -> when (payload) {
            is DragPayload.DrawerFolder -> if (SmartFolders.isSmartFolder(payload.folderId)) {
                "Drag up to link on Home"
            } else {
                "Drop on folder to nest, or drag up for Home"
            }
            is DragPayload.DrawerApp -> "Drop on app to fold, or drag up for Home"
            is DragPayload.DrawerShortcut -> "Drop on folder, or drag up for Home"
            is DragPayload.HomeApp -> "Drop anywhere on grid, on app to fold, or top to remove"
            is DragPayload.HomeFolder -> "Drop anywhere on grid, or top to remove"
            is DragPayload.HomeWidget -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.HomeNotificationCard -> "Drop on grid, or top to remove"
            is DragPayload.HomeWeatherCalendarWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomeNotificationsWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomeAppDrawerWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomePinnedShortcut -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.DrawerContact -> "Drop on folder, or drag up for Home"
            is DragPayload.HomeContact -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.FolderApp -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderShortcut -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderContact -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderSubfolder -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
        }
    }

    val palette = LocalLauncherPalette.current
    val accentColor = when (hoverTarget) {
        HoverTarget.TopRemoveZone, HoverTarget.TopUninstallZone, HoverTarget.BottomCancelZone -> palette.danger
        is HoverTarget.HomeGridSlot -> if (hoverTarget.canPlace) palette.primary else palette.danger
        is HoverTarget.TopPageDropZone, is HoverTarget.TopNewPageDropZone -> palette.primary
        is HoverTarget.DrawerApp, is HoverTarget.HomeApp, is HoverTarget.DrawerFolder, is HoverTarget.HomeFolder -> palette.secondary
        else -> palette.primary
    }

    val previewShape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier,
        shape = previewShape,
        color = palette.dialogSurface,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.5.dp, accentColor, previewShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (payload) {
                is DragPayload.DrawerFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = true, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = false, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Widget (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeNotificationCard -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Smart Hub (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeWeatherCalendarWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Weather & Calendar (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeNotificationsWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Notifications (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeAppDrawerWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x442563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("App Drawer (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.DrawerShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomePinnedShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderSubfolder -> {
                    val child = folders[payload.childFolderId]
                    if (child != null) {
                        FolderPreviewIcon(
                            folder = child,
                            appsByKey = appsByKey,
                            isLinked = false,
                            size = 40.dp,
                            iconShape = iconShape,
                            pinnedShortcuts = pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            allFolders = folders
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(child.name, subtitle, accentColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragPreviewLabels(title: String, subtitle: String, accentColor: Color) {
    val palette = LocalLauncherPalette.current
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
