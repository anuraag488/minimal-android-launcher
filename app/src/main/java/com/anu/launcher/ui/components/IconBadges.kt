package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.ContactDefaultAction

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
internal fun BoxScope.IconTileCornerBadges(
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
