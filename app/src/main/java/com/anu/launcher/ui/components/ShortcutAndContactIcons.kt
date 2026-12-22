package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.draw.alpha
import com.anu.launcher.model.ContactDefaultActionType

private val WHITESPACE_REGEX = Regex("\\s+")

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

