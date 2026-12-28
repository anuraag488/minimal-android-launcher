package com.anu.launcher.feature.notifications
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.core.ui.NotificationCountBadge
import com.anu.launcher.core.ui.StickyHeaderCard
import com.anu.launcher.core.ui.rememberLauncherIconShape
import com.anu.launcher.feature.home.BuiltinWidgetBridge


import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import com.anu.launcher.data.CalendarRepository
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Shape
import com.anu.launcher.ui.theme.LauncherPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NotificationsSectionHeader(
    count: Int,
    unseenCount: Int = 0,
    onMarkAllSeen: (() -> Unit)? = null,
    snoozedCount: Int = 0,
    clearableCount: Int,
    hasAccess: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    cardCornerRadius: Dp = 12.dp,
    badgeCornerRadius: Dp = 10.dp,
    onOpenSettings: (() -> Unit)? = null,
    onClearAll: () -> Unit,
    onLongPress: () -> Unit,
    embeddedInContainer: Boolean = false,
    title: String? = null
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    var pendingClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(pendingClearConfirm, expanded, clearableCount) {
        if (!expanded || clearableCount == 0) {
            pendingClearConfirm = false
        } else if (pendingClearConfirm) {
            delay(3_000L)
            pendingClearConfirm = false
        }
    }

    val headerTextColor = palette.textPrimary
    val headerMutedColor = palette.textMuted
    val headerTitleStyle = MaterialTheme.typography.labelMedium
    val hasUnseen = hasAccess && unseenCount > 0
    val highlightCollapsedUnseen = hasUnseen && !expanded
    val drawHeaderCardSurface = !embeddedInContainer
    val highlightHeaderBorder = !embeddedInContainer && highlightCollapsedUnseen
    val headerCardShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (drawHeaderCardSurface) {
                    Modifier.notificationCardSurface(
                        palette = palette,
                        shape = headerCardShape,
                        highlightUnseen = highlightHeaderBorder
                    )
                } else {
                    Modifier.clip(headerCardShape)
                }
            )
            .combinedClickable(
                onClick = {
                    pendingClearConfirm = false
                    onToggleExpanded()
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = if (drawHeaderCardSurface) 10.dp else 4.dp, vertical = if (drawHeaderCardSurface) 6.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_notifications),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val baseNotifTitle = title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.notifications_title)
            Text(
                text = if (hasAccess && count > 0) {
                    "$baseNotifTitle ($count)"
                } else {
                    baseNotifTitle
                },
                style = headerTitleStyle,
                color = headerTextColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (hasUnseen && !expanded) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(palette.successContainer)
                        .then(
                            if (onMarkAllSeen != null) {
                                Modifier.clickable(onClick = onMarkAllSeen)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "+$unseenCount new",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSuccessContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (snoozedCount > 0) {
                Row(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(palette.primaryContainer.copy(alpha = 0.85f))
                        .clickable { dispatch(LauncherCommand.OpenSnoozedQueue) }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_snooze),
                        contentDescription = "Snoozed notifications",
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "$snoozedCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            IconButton(
                onClick = { dispatch(LauncherCommand.OpenNotificationHistory) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = "Notification history",
                    tint = headerMutedColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(
                onClick = { dispatch(LauncherCommand.OpenNotificationRules) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_filter_list),
                    contentDescription = "Notification filters & rules",
                    tint = headerMutedColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(
                onClick = { onOpenSettings?.invoke() ?: dispatch(LauncherCommand.OpenNotificationsSectionSettings) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Notification settings",
                    tint = headerMutedColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            if (hasAccess && expanded && clearableCount > 0) {
                val clearBadgeShape = remember(badgeCornerRadius) { RoundedCornerShape(badgeCornerRadius) }
                Box(
                    modifier = Modifier
                        .clip(clearBadgeShape)
                        .background(if (pendingClearConfirm) palette.dangerContainer else Color.Transparent)
                        .clickable {
                            if (pendingClearConfirm) {
                                pendingClearConfirm = false
                                onClearAll()
                            } else {
                                pendingClearConfirm = true
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pendingClearConfirm) "Confirm?" else "Clear all",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (pendingClearConfirm) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (pendingClearConfirm) palette.onDangerContainer else palette.primary
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse notifications" else "Expand notifications",
                tint = headerMutedColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationAccessPromptRow(
    compact: Boolean,
    cardCornerRadius: Dp = 12.dp,
    onRequestAccess: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val promptShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(promptShape)
                .background(palette.cardSurfaceElevated)
                .border(0.75.dp, palette.borderSubtle, promptShape)
                .combinedClickable(onClick = onRequestAccess, onLongClick = onLongPress)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Enable Notification Access for live notifications",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onRequestAccess,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text("Enable", style = MaterialTheme.typography.labelSmall, color = palette.primary)
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .combinedClickable(onClick = onRequestAccess, onLongClick = onLongPress),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    text = "Grant Notification Access to show live notifications here",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRequestAccess,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Enable Access", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Immutable
data class NotificationRowDisplayConfig(
    val swipeLeftAction: NotificationSwipeAction,
    val swipeRightAction: NotificationSwipeAction,
    val defaultSnoozeMinutes: Int,
    val showCloseButton: Boolean,
    val closeButtonOnLeft: Boolean,
    val cornerRadiusDp: Int
) {
    val safeCornerRadiusDp: Int
        get() = cornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        )

    val rowCornerRadius: Dp
        get() = (safeCornerRadiusDp * 0.72f).toInt().coerceIn(0, safeCornerRadiusDp).dp

    companion object {
        fun fromSettings(settings: LauncherSettings): NotificationRowDisplayConfig =
            NotificationRowDisplayConfig(
                swipeLeftAction = settings.notificationSwipeLeftAction,
                swipeRightAction = settings.notificationSwipeRightAction,
                defaultSnoozeMinutes = settings.notificationSnoozeMinutes,
                showCloseButton = settings.showNotificationCloseButton,
                closeButtonOnLeft = settings.notificationCloseButtonOnLeft,
                cornerRadiusDp = settings.cardCornerRadiusDp
            )
    }
}

@Composable
internal fun NotificationSheetIconHeader(
    iconRes: Int,
    title: String,
    subtitle: String,
    subtitleColor: Color? = null,
    trailingActions: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(rememberLauncherIconShape())
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor ?: palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            trailingActions?.invoke()
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.done),
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun Modifier.notificationCardSurface(
    palette: LauncherPalette,
    shape: Shape,
    surfaceColor: Color = palette.cardSurfaceSubtle,
    highlightUnseen: Boolean = false,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    val borderWidth = if (highlightUnseen) 1.25.dp else 0.75.dp
    val borderColor = if (highlightUnseen) palette.success.copy(alpha = 0.75f) else palette.borderSubtle
    return this
        .wallpaperBlurBackdrop(shape = shape, enabled = true)
        .frostedGlassSurface(
            palette = palette,
            shape = shape,
            surfaceColor = surfaceColor,
            borderWidth = if (highlightUnseen) 0.dp else borderWidth,
            elevatedSheen = false
        )
        .then(
            if (highlightUnseen) Modifier.border(borderWidth, borderColor, shape) else Modifier
        )
}

@Composable
private fun EmptyNotificationsRow(
    hiddenOngoingCount: Int,
    onLongPress: () -> Unit,
    cardCornerRadius: Dp = 10.dp,
    embeddedInContainer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val emptyCardShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .notificationCardSurface(
                palette = palette,
                shape = emptyCardShape,
                enabled = !embeddedInContainer
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (hiddenOngoingCount > 0) {
                    "No clearable notifications ($hiddenOngoingCount ongoing hidden)"
                } else {
                    "No active notifications"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

internal fun resolveNotificationBorderColor(
    accentColorArgb: Int?,
    isDarkTheme: Boolean,
    isMedia: Boolean,
    fallbackColor: Color
): Color {
    if (accentColorArgb == null) return fallbackColor
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(accentColorArgb, hsv)
    if (isDarkTheme) {
        // Lift very dark brand colors slightly so they stay legible on dark cards
        if (hsv[2] < 0.56f) hsv[2] = 0.56f
        if (hsv[1] > 0.08f && hsv[1] < 0.35f) hsv[1] = 0.35f
    } else {
        // Deepen overly bright colors slightly so they stay crisp on light cards
        if (hsv[2] > 0.72f) hsv[2] = 0.72f
    }
    val adjustedArgb = AndroidColor.HSVToColor(hsv)
    val alpha = if (isMedia) 0.82f else 0.72f
    return Color(adjustedArgb).copy(alpha = alpha)
}

/**
 * Preserves the exact framed surface opacity and tonal blend on standalone built-in widgets sub-cards
 * when the outer built-in widgets background frame is hidden, preventing translucent cards from washing
 * out against the wallpaper.
 */
internal fun resolveBuiltinWidgetContentPalette(
    palette: LauncherPalette,
    hideOuterBackground: Boolean,
    showWidgetBorders: Boolean
): LauncherPalette {
    if (!hideOuterBackground) return palette
    val outerLayer: Color? = when {
        palette.isTransparentTheme && showWidgetBorders -> palette.cardSurfaceSubtle.copy(
            alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
        )
        !palette.isTransparentTheme && palette.cardSurface.alpha > 0.02f -> palette.cardSurface
        else -> null
    }
    if (outerLayer == null || outerLayer.alpha <= 0.001f) return palette
    return palette.copy(
        cardSurfaceSubtle = palette.cardSurfaceSubtle.compositeOver(outerLayer),
        cardSurfaceElevated = palette.cardSurfaceElevated.compositeOver(outerLayer)
    )
}

@Composable
private fun NotificationDisplaySlotItem(
    cardId: String,
    slot: NotificationDisplaySlot,
    behavior: NotificationWidgetBehavior,
    widgetBridge: BuiltinWidgetBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null,
    groupModifier: Modifier = Modifier
) {
    val dispatch = LocalLauncherDispatch.current
    when (slot) {
        is NotificationDisplaySlot.Single -> {
            val notif = slot.item
            SwipeableNotificationRow(
                notification = notif,
                swipeLeftAction = behavior.swipeLeftAction,
                swipeRightAction = behavior.swipeRightAction,
                defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                showCloseButton = showCloseButton,
                closeButtonOnLeft = closeButtonOnLeft,
                cardCornerRadius = innerRadius,
                onOpen = {
                    NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                    onOpenNotification(notif)
                },
                onTriggerAction = { action -> dispatch(LauncherCommand.TriggerNotificationAction(notif, action)) },
                onSendDirectReply = { action, replyText, fromChoice ->
                    dispatch(LauncherCommand.SendDirectReply(notif, action, replyText, fromChoice))
                },
                onDismiss = { dispatch(LauncherCommand.DismissNotification(notif.key)) },
                onSnooze = { mins -> behavior.onSnoozeNotification(notif.key, mins) },
                onLongPress = { onSelectMenuNotification(notif) }
            )
        }
        is NotificationDisplaySlot.AppGroup -> {
            val groupExpanded = NotificationUiRuntimeStore.isAppGroupExpanded(cardId, slot.packageName)
            GroupedAppNotificationCard(
                appName = slot.appName,
                items = slot.items,
                appIcon = widgetBridge.appIconByPackage[slot.packageName],
                expanded = groupExpanded,
                onToggleExpanded = {
                    val nextExpanded = !groupExpanded
                    if (nextExpanded) {
                        NotificationUiRuntimeStore.markNotificationsSeen(slot.items)
                    }
                    NotificationUiRuntimeStore.setAppGroupExpanded(cardId, slot.packageName, nextExpanded)
                },
                behavior = behavior,
                showCloseButton = showCloseButton,
                closeButtonOnLeft = closeButtonOnLeft,
                cardCornerRadius = innerRadius,
                itemSpacingDp = itemSpacingDp,
                onOpenNotification = onOpenNotification,
                onLongPressNotification = onSelectMenuNotification,
                onLongPressGroup = onLongPressCard,
                stickyScrollPastTopPx = stickyScrollPastTopPx,
                modifier = groupModifier
            )
        }
    }
}

@Composable
private fun NotificationsTruncatedFooter(
    truncatedCount: Int,
    innerRadius: Dp,
    onOpenAll: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val footerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .notificationCardSurface(palette = palette, shape = footerShape)
            .clickable(onClick = onOpenAll)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "+$truncatedCount more • View all",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.primary
        )
    }
}

internal fun LazyListScope.notificationSectionItems(
    cardId: String,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: NotificationWidgetBehavior,
    widgetBridge: BuiltinWidgetBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    embeddedInContainer: Boolean = false,
    groupScrollPastTopPx: ((slotKey: String) -> Float)? = null
) {
    when {
        !hasNotificationAccess -> {
            item(key = "notif_permission_prompt") {
                val dispatch = LocalLauncherDispatch.current
                NotificationAccessPromptRow(
                    compact = hasTopSections,
                    cardCornerRadius = innerRadius,
                    onRequestAccess = { dispatch(LauncherCommand.RequestNotificationAccess) },
                    onLongPress = onLongPressCard
                )
            }
        }
        containerNotifications.isEmpty() -> {
            item(key = "notif_empty") {
                EmptyNotificationsRow(
                    hiddenOngoingCount = hiddenOngoingCount,
                    cardCornerRadius = innerRadius,
                    embeddedInContainer = embeddedInContainer,
                    onLongPress = onLongPressCard
                )
            }
        }
        else -> {
            items(
                items = groupedSlots,
                key = { it.slotKey },
                contentType = { it::class }
            ) { slot ->
                NotificationDisplaySlotItem(
                    cardId = cardId,
                    slot = slot,
                    behavior = behavior,
                    widgetBridge = widgetBridge,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    innerRadius = innerRadius,
                    itemSpacingDp = itemSpacingDp,
                    onOpenNotification = onOpenNotification,
                    onSelectMenuNotification = onSelectMenuNotification,
                    onLongPressCard = onLongPressCard,
                    stickyScrollPastTopPx = if (slot is NotificationDisplaySlot.AppGroup) {
                        groupScrollPastTopPx?.let { provider -> { provider(slot.slotKey) } }
                    } else {
                        null
                    }
                )
            }
            if (truncatedCount > 0) {
                item(key = "notif_more_footer") {
                    val dispatch = LocalLauncherDispatch.current
                    NotificationsTruncatedFooter(
                        truncatedCount = truncatedCount,
                        innerRadius = innerRadius,
                        onOpenAll = { dispatch(LauncherCommand.OpenAllNotifications) }
                    )
                }
            }
        }
    }
}

internal sealed interface NotificationDisplaySlot {
    val slotKey: String

    @Immutable
    data class Single(val item: ActiveNotificationItem) : NotificationDisplaySlot {
        override val slotKey: String get() = item.key
    }

    @Immutable
    data class AppGroup(
        val packageName: String,
        val appName: String,
        val items: List<ActiveNotificationItem>
    ) : NotificationDisplaySlot {
        override val slotKey: String get() = "app_group_$packageName"
    }
}

internal fun buildNotificationDisplaySlots(items: List<ActiveNotificationItem>): List<NotificationDisplaySlot> {
    val result = mutableListOf<NotificationDisplaySlot>()
    val byPkg = LinkedHashMap<String, MutableList<ActiveNotificationItem>>()
    val insertionOrder = mutableListOf<Any>() // ActiveNotificationItem for media, or String packageName for first non-media

    items.forEach { n ->
        if (n.isMedia) {
            insertionOrder.add(n)
        } else {
            val bucket = byPkg[n.packageName]
            if (bucket == null) {
                byPkg[n.packageName] = mutableListOf(n)
                insertionOrder.add(n.packageName)
            } else {
                bucket.add(n)
            }
        }
    }

    insertionOrder.forEach { token ->
        when (token) {
            is ActiveNotificationItem -> result.add(NotificationDisplaySlot.Single(token))
            is String -> {
                val list = byPkg[token].orEmpty()
                if (list.size == 1) {
                    result.add(NotificationDisplaySlot.Single(list.first()))
                } else if (list.size >= 2) {
                    val name = list.first().appName.ifBlank { token }
                    result.add(NotificationDisplaySlot.AppGroup(token, name, list))
                }
            }
        }
    }
    return result
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupedAppNotificationCard(
    appName: String,
    items: List<ActiveNotificationItem>,
    appIcon: androidx.compose.ui.graphics.ImageBitmap?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    behavior: NotificationWidgetBehavior,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp,
    itemSpacingDp: Dp,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onLongPressNotification: (ActiveNotificationItem) -> Unit,
    onLongPressGroup: () -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(isLauncherStarted, expanded, items) {
        if (isLauncherStarted && expanded && items.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(items)
        }
    }
    val shape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val latest = items.firstOrNull() ?: return
    val unseenCount = items.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val hasUnseen = unseenCount > 0
    val clearableKeys = remember(items) {
        items.filter { it.isClearable && !it.isMedia && !it.isOngoing }.map { it.key }
    }
    val is24Hour = LocalIs24HourFormat.current
    val relTime = remember(latest.postTime, is24Hour) {
        if (latest.postTime > 0L) {
            CalendarRepository.formatLocalTime(latest.postTime, is24Hour)
        } else ""
    }
    val previewLine = remember(items) {
        items.take(2).mapNotNull { n ->
            val t = n.title.trim()
            val b = n.text.trim()
            when {
                t.isNotEmpty() && b.isNotEmpty() -> "$t: $b"
                t.isNotEmpty() -> t
                b.isNotEmpty() -> b
                else -> null
            }
        }.joinToString(" • ")
    }

    val groupSurfaceMod = Modifier.notificationCardSurface(
        palette = palette,
        shape = shape,
        surfaceColor = palette.cardSurfaceElevated,
        highlightUnseen = hasUnseen && !expanded
    )

    val renderGroupHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggleExpanded,
                    onLongClick = onLongPressGroup
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val groupIconScale = (
                (behavior.imageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f) *
                    (behavior.appIconScalePercent.coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT) / 100f)
                )
            val groupHeaderTextScale = behavior.headerTextScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
            ) / 100f
            val groupBodyTextScale = behavior.bodyTextScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
            ) / 100f
            val canShowGroupClose = showCloseButton && clearableKeys.isNotEmpty()
            val groupCloseScale = behavior.controlButtonScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
            ) / 100f
            if (canShowGroupClose && closeButtonOnLeft) {
                IconButton(
                    onClick = { clearableKeys.forEach { key -> dispatch(LauncherCommand.DismissNotification(key)) } },
                    modifier = Modifier.size((26f * groupCloseScale).coerceIn(18f, 38f).dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Clear $appName notifications",
                        tint = palette.textMuted,
                        modifier = Modifier.size((15f * groupCloseScale).coerceIn(11f, 22f).dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = appName,
                    modifier = Modifier
                        .size((22f * groupIconScale).coerceIn(14f, 38f).dp)
                        .clip(rememberLauncherIconShape())
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size((18f * groupIconScale).coerceIn(13f, 34f).dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.labelMedium.scaledBy(groupHeaderTextScale),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    NotificationCountBadge(
                        count = items.size,
                        hasUnseen = hasUnseen && !expanded
                    )
                    if (unseenCount > 0 && !expanded) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(palette.successContainer)
                                .clickable { NotificationUiRuntimeStore.markNotificationsSeen(items) }
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+$unseenCount new",
                                style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSuccessContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (relTime.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                            color = palette.textHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!expanded && previewLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = previewLine,
                        style = MaterialTheme.typography.bodySmall.scaledBy(groupBodyTextScale),
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (canShowGroupClose && !closeButtonOnLeft) {
                IconButton(
                    onClick = { clearableKeys.forEach { key -> dispatch(LauncherCommand.DismissNotification(key)) } },
                    modifier = Modifier.size((26f * groupCloseScale).coerceIn(18f, 38f).dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Clear $appName notifications",
                        tint = palette.textMuted,
                        modifier = Modifier.size((15f * groupCloseScale).coerceIn(11f, 22f).dp)
                    )
                }
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse group" else "Expand group",
                tint = palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    val renderGroupChildren: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp),
            verticalArrangement = Arrangement.spacedBy(itemSpacingDp)
        ) {
            items.forEach { child ->
                key(child.key) {
                SwipeableNotificationRow(
                    notification = child,
                    swipeLeftAction = behavior.swipeLeftAction,
                    swipeRightAction = behavior.swipeRightAction,
                    defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cardCornerRadius = (cardCornerRadius * 0.85f).coerceAtLeast(0.dp),
                    onOpen = {
                        NotificationUiRuntimeStore.markNotificationsSeen(listOf(child))
                        onOpenNotification(child)
                    },
                    onTriggerAction = { action -> dispatch(LauncherCommand.TriggerNotificationAction(child, action)) },
                    onSendDirectReply = { action, replyText, fromChoice ->
                        dispatch(LauncherCommand.SendDirectReply(child, action, replyText, fromChoice))
                    },
                    onDismiss = { dispatch(LauncherCommand.DismissNotification(child.key)) },
                    onSnooze = { mins -> behavior.onSnoozeNotification(child.key, mins) },
                    onLongPress = { onLongPressNotification(child) }
                )
                }
            }
        }
    }

    if (expanded && stickyScrollPastTopPx != null) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = stickyScrollPastTopPx,
            surfaceModifier = groupSurfaceMod,
            horizontalPadding = 8.dp,
            verticalPadding = 7.dp,
            headerGap = 6.dp,
            topBorderColor = palette.borderSubtle,
            header = renderGroupHeader,
            body = { renderGroupChildren() },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(groupSurfaceMod)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            renderGroupHeader()
            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                renderGroupChildren()
            }
        }
    }
}
