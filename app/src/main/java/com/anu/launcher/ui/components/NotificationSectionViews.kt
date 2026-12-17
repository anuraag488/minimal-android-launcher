package com.anu.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.Velocity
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
    onOpenSnoozedQueue: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    onOpenRules: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onClearAll: () -> Unit,
    onLongPress: () -> Unit,
    embeddedInContainer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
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
    val headerCardShape = RoundedCornerShape(cardCornerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = headerCardShape, enabled = drawHeaderCardSurface)
            .then(
                when {
                    drawHeaderCardSurface && palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = headerCardShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = if (highlightHeaderBorder) 1.25.dp else 0.75.dp,
                        elevatedSheen = false
                    ).then(
                        if (highlightHeaderBorder) {
                            Modifier.border(1.25.dp, palette.success.copy(alpha = 0.75f), headerCardShape)
                        } else {
                            Modifier
                        }
                    )
                    drawHeaderCardSurface -> Modifier
                        .clip(headerCardShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(
                            width = if (highlightHeaderBorder) 1.25.dp else 0.75.dp,
                            color = if (highlightHeaderBorder) palette.success.copy(alpha = 0.75f) else palette.borderSubtle,
                            shape = headerCardShape
                        )
                    else -> Modifier.clip(headerCardShape)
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
            Text(
                text = if (hasAccess && count > 0) {
                    "${stringResource(R.string.notifications_title)} ($count)"
                } else {
                    stringResource(R.string.notifications_title)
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
                        .clip(RoundedCornerShape(999.dp))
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
            if (snoozedCount > 0 && onOpenSnoozedQueue != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer.copy(alpha = 0.85f))
                        .clickable(onClick = onOpenSnoozedQueue)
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
            if (onOpenHistory != null) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_history),
                        contentDescription = "Notification history",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            if (onOpenRules != null) {
                IconButton(
                    onClick = onOpenRules,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_filter_list),
                        contentDescription = "Notification filters & rules",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            if (onOpenSettings != null) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Notification settings",
                        tint = headerMutedColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (hasAccess && expanded && clearableCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(badgeCornerRadius))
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
                        color = if (pendingClearConfirm) Color.White else palette.primary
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
    val promptShape = RoundedCornerShape(cardCornerRadius)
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
@Composable
private fun EmptyNotificationsRow(
    hiddenOngoingCount: Int,
    onLongPress: () -> Unit,
    cardCornerRadius: Dp = 10.dp,
    embeddedInContainer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val emptyCardShape = RoundedCornerShape(cardCornerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = emptyCardShape, enabled = !embeddedInContainer)
            .then(
                when {
                    embeddedInContainer -> Modifier
                    palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = emptyCardShape,
                        surfaceColor = palette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                    else -> Modifier
                        .clip(emptyCardShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, emptyCardShape)
                }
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
 * Preserves the exact framed surface opacity and tonal blend on standalone Smart Hub sub-cards
 * when the outer Smart Hub background frame is hidden, preventing translucent cards from washing
 * out against the wallpaper.
 */
internal fun resolveSmartHubContentPalette(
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
internal fun Modifier.unifiedNotifContainerSurface(
    palette: LauncherPalette,
    shape: Shape,
    highlightUnseen: Boolean
): Modifier = this
    .wallpaperBlurBackdrop(shape = shape)
    .then(
        if (palette.isTransparentTheme) {
            Modifier.frostedGlassSurface(
                palette = palette,
                shape = shape,
                surfaceColor = palette.cardSurfaceSubtle,
                borderWidth = if (highlightUnseen) 1.25.dp else 0.75.dp,
                elevatedSheen = false
            ).then(
                if (highlightUnseen) {
                    Modifier.border(1.25.dp, palette.success.copy(alpha = 0.75f), shape)
                } else {
                    Modifier
                }
            )
        } else {
            Modifier
                .clip(shape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (highlightUnseen) 1.25.dp else 0.75.dp,
                    color = if (highlightUnseen) palette.success.copy(alpha = 0.75f) else palette.borderSubtle,
                    shape = shape
                )
        }
    )

@Composable
internal fun NotificationSectionColumnContent(
    cardId: String,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: NotificationCardBehaviorConfig,
    quickHub: NotificationCardQuickHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    embeddedInContainer: Boolean = false,
    bodyScrollPastTopPx: (() -> Float)? = null
) {
    val columnCoordsHolder = remember { StickyCoordsHolder() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { columnCoordsHolder.coords = it },
        verticalArrangement = Arrangement.spacedBy(itemSpacingDp)
    ) {
        when {
            !hasNotificationAccess -> {
                NotificationAccessPromptRow(
                    compact = hasTopSections,
                    cardCornerRadius = innerRadius,
                    onRequestAccess = onRequestNotificationAccess,
                    onLongPress = onLongPressCard
                )
            }
            containerNotifications.isEmpty() -> {
                EmptyNotificationsRow(
                    hiddenOngoingCount = hiddenOngoingCount,
                    cardCornerRadius = innerRadius,
                    embeddedInContainer = embeddedInContainer,
                    onLongPress = onLongPressCard
                )
            }
            else -> {
                groupedSlots.forEach { slot ->
                    androidx.compose.runtime.key(slot.slotKey) {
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
                                    onTriggerAction = { action -> onTriggerAction(notif, action) },
                                    onSendDirectReply = { action, replyText, fromChoice ->
                                        onSendDirectReply(notif, action, replyText, fromChoice)
                                    },
                                    onDismiss = { onDismissNotification(notif.key) },
                                    onSnooze = { mins -> behavior.onSnoozeNotification(notif.key, mins) },
                                    onLongPress = { onSelectMenuNotification(notif) }
                                )
                            }
                            is NotificationDisplaySlot.AppGroup -> {
                                val groupExpanded = NotificationUiRuntimeStore.isAppGroupExpanded(cardId, slot.packageName)
                                val groupCoordsHolder = remember(slot.slotKey) { StickyCoordsHolder() }
                                GroupedAppNotificationCard(
                                    appName = slot.appName,
                                    items = slot.items,
                                    appIcon = quickHub.appIconByPackage[slot.packageName],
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
                                    onTriggerAction = onTriggerAction,
                                    onSendDirectReply = onSendDirectReply,
                                    onDismissNotification = onDismissNotification,
                                    onLongPressNotification = { onSelectMenuNotification(it) },
                                    onLongPressGroup = onLongPressCard,
                                    stickyScrollPastTopPx = bodyScrollPastTopPx?.let { parentScroll ->
                                        {
                                            childScrolledPastInParentPx(
                                                parentCoordsHolder = columnCoordsHolder,
                                                childCoordsHolder = groupCoordsHolder,
                                                parentScrollPastTopPx = parentScroll
                                            )
                                        }
                                    },
                                    modifier = Modifier.onGloballyPositioned { groupCoordsHolder.coords = it }
                                )
                            }
                        }
                    }
                }
                if (truncatedCount > 0 && behavior.onOpenAllNotifications != null) {
                    val palette = LocalLauncherPalette.current
                    val footerShape = RoundedCornerShape(innerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = footerShape)
                            .then(
                                if (palette.isTransparentTheme) {
                                    Modifier.frostedGlassSurface(
                                        palette = palette,
                                        shape = footerShape,
                                        surfaceColor = palette.cardSurfaceSubtle,
                                        borderWidth = 0.75.dp,
                                        elevatedSheen = false
                                    )
                                } else {
                                    Modifier
                                        .clip(footerShape)
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, footerShape)
                                }
                            )
                            .clickable { behavior.onOpenAllNotifications.invoke() }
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
            }
        }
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
    behavior: NotificationCardBehaviorConfig,
    quickHub: NotificationCardQuickHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressCard: () -> Unit,
    embeddedInContainer: Boolean = false,
    groupScrollPastTopPx: ((slotKey: String) -> Float)? = null
) {
    when {
        !hasNotificationAccess -> {
            item(key = "notif_permission_prompt") {
                NotificationAccessPromptRow(
                    compact = hasTopSections,
                    cardCornerRadius = innerRadius,
                    onRequestAccess = onRequestNotificationAccess,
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
                key = { it.slotKey }
            ) { slot ->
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
                            onTriggerAction = { action -> onTriggerAction(notif, action) },
                            onSendDirectReply = { action, replyText, fromChoice ->
                                onSendDirectReply(notif, action, replyText, fromChoice)
                            },
                            onDismiss = { onDismissNotification(notif.key) },
                            onSnooze = { mins -> behavior.onSnoozeNotification(notif.key, mins) },
                            onLongPress = { onSelectMenuNotification(notif) }
                        )
                    }
                    is NotificationDisplaySlot.AppGroup -> {
                        val groupExpanded = NotificationUiRuntimeStore.isAppGroupExpanded(cardId, slot.packageName)
                        GroupedAppNotificationCard(
                            appName = slot.appName,
                            items = slot.items,
                            appIcon = quickHub.appIconByPackage[slot.packageName],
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
                            onTriggerAction = onTriggerAction,
                            onSendDirectReply = onSendDirectReply,
                            onDismissNotification = onDismissNotification,
                            onLongPressNotification = onSelectMenuNotification,
                            onLongPressGroup = onLongPressCard,
                            stickyScrollPastTopPx = groupScrollPastTopPx?.let { provider ->
                                { provider(slot.slotKey) }
                            }
                        )
                    }
                }
            }
            if (truncatedCount > 0 && behavior.onOpenAllNotifications != null) {
                item(key = "notif_more_footer") {
                    val palette = LocalLauncherPalette.current
                    val footerShape = RoundedCornerShape(innerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = footerShape)
                            .then(
                                if (palette.isTransparentTheme) {
                                    Modifier.frostedGlassSurface(
                                        palette = palette,
                                        shape = footerShape,
                                        surfaceColor = palette.cardSurfaceSubtle,
                                        borderWidth = 0.75.dp,
                                        elevatedSheen = false
                                    )
                                } else {
                                    Modifier
                                        .clip(footerShape)
                                        .background(palette.cardSurfaceSubtle)
                                        .border(0.75.dp, palette.borderSubtle, footerShape)
                                }
                            )
                            .clickable { behavior.onOpenAllNotifications.invoke() }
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
            }
        }
    }
}

internal sealed interface NotificationDisplaySlot {
    val slotKey: String

    data class Single(val item: ActiveNotificationItem) : NotificationDisplaySlot {
        override val slotKey: String get() = item.key
    }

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
    behavior: NotificationCardBehaviorConfig,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp,
    itemSpacingDp: Dp,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onLongPressNotification: (ActiveNotificationItem) -> Unit,
    onLongPressGroup: () -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(isLauncherStarted, expanded, items) {
        if (isLauncherStarted && expanded && items.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(items)
        }
    }
    val shape = RoundedCornerShape(cardCornerRadius)
    val latest = items.first()
    val unseenCount = items.count { !NotificationUiRuntimeStore.isNotificationSeen(it) }
    val hasUnseen = unseenCount > 0
    val clearableKeys = remember(items) {
        items.filter { it.isClearable && !it.isMedia && !it.isOngoing }.map { it.key }
    }
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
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

    val groupSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = shape)
        .then(
            if (palette.isTransparentTheme) {
                Modifier.frostedGlassSurface(
                    palette = palette,
                    shape = shape,
                    surfaceColor = palette.cardSurfaceElevated,
                    borderWidth = if (hasUnseen && !expanded) 1.25.dp else 0.75.dp,
                    elevatedSheen = false
                ).then(
                    if (hasUnseen && !expanded) {
                        Modifier.border(1.25.dp, palette.success.copy(alpha = 0.75f), shape)
                    } else {
                        Modifier
                    }
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(palette.cardSurfaceElevated)
                    .border(
                        width = if (hasUnseen && !expanded) 1.25.dp else 0.75.dp,
                        color = if (hasUnseen && !expanded) palette.success.copy(alpha = 0.75f) else palette.borderSubtle,
                        shape = shape
                    )
            }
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
                    onClick = { clearableKeys.forEach(onDismissNotification) },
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
                        .clip(RoundedCornerShape(6.dp))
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
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.successContainer)
                                .clickable { NotificationUiRuntimeStore.markNotificationsSeen(items) }
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+$unseenCount new",
                                style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSuccessContainer,
                                maxLines = 1
                            )
                        }
                    }
                    if (relTime.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.scaledBy(groupHeaderTextScale),
                            color = palette.textHint,
                            maxLines = 1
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
                    onClick = { clearableKeys.forEach(onDismissNotification) },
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
                    onTriggerAction = { action -> onTriggerAction(child, action) },
                    onSendDirectReply = { action, replyText, fromChoice ->
                        onSendDirectReply(child, action, replyText, fromChoice)
                    },
                    onDismiss = { onDismissNotification(child.key) },
                    onSnooze = { mins -> behavior.onSnoozeNotification(child.key, mins) },
                    onLongPress = { onLongPressNotification(child) }
                )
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

internal class NotifHubBoundarySwipeTracker {
    var startedAtTop: Boolean = false
    var startedAtBottom: Boolean = false
    var consumedScroll: Boolean = false
    var movedUpDuringDown: Boolean = false
    var movedDownDuringUp: Boolean = false
    var accumulatedDownPx: Float = 0f
    var accumulatedUpPx: Float = 0f
    var triggered: Boolean = false

    fun onTouchDown(isRestingAtTop: Boolean, isRestingAtBottom: Boolean) {
        startedAtTop = isRestingAtTop
        startedAtBottom = isRestingAtBottom
        consumedScroll = false
        movedUpDuringDown = false
        movedDownDuringUp = false
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = false
    }

    fun canTriggerDown(): Boolean =
        startedAtTop && !consumedScroll && !movedUpDuringDown && !triggered

    fun canTriggerUp(): Boolean =
        startedAtBottom && !consumedScroll && !movedDownDuringUp && !triggered

    fun invalidate() {
        startedAtTop = false
        startedAtBottom = false
        consumedScroll = true
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = true
    }
}

@Composable
internal fun rememberNotifHubBoundarySwipeConnection(
    tracker: NotifHubBoundarySwipeTracker,
    enabled: Boolean,
    dragThresholdPx: Float,
    flingThresholdPx: Float,
    isAtTop: () -> Boolean,
    isAtBottom: () -> Boolean,
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit
): NestedScrollConnection {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestIsAtBottom by rememberUpdatedState(isAtBottom)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)

    return remember(tracker, dragThresholdPx, flingThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!latestEnabled) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < -2f) {
                        tracker.movedUpDuringDown = true
                        tracker.accumulatedDownPx = 0f
                    } else if (available.y > 2f) {
                        tracker.movedDownDuringUp = true
                        tracker.accumulatedUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!latestEnabled) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        tracker.consumedScroll = true
                        tracker.accumulatedDownPx = 0f
                        tracker.accumulatedUpPx = 0f
                    } else {
                        if (available.y > 0f && tracker.canTriggerDown() && latestIsAtTop()) {
                            tracker.accumulatedDownPx += available.y
                            if (tracker.accumulatedDownPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeDown()
                            }
                        } else if (available.y < 0f && tracker.canTriggerUp() && latestIsAtBottom()) {
                            tracker.accumulatedUpPx += -available.y
                            if (tracker.accumulatedUpPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeUp()
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y <= 0f) {
                    tracker.movedUpDuringDown = true
                    tracker.accumulatedDownPx = 0f
                }
                if (available.y >= 0f) {
                    tracker.movedDownDuringUp = true
                    tracker.accumulatedUpPx = 0f
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (latestEnabled && consumed.y == 0f) {
                    val triggerDown = tracker.canTriggerDown() &&
                        latestIsAtTop() &&
                        available.y > flingThresholdPx
                    val triggerUp = !triggerDown &&
                        tracker.canTriggerUp() &&
                        latestIsAtBottom() &&
                        available.y < -flingThresholdPx
                    tracker.invalidate()
                    if (triggerDown) {
                        latestOnSwipeDown()
                    } else if (triggerUp) {
                        latestOnSwipeUp()
                    }
                } else {
                    tracker.invalidate()
                }
                return Velocity.Zero
            }
        }
    }
}
