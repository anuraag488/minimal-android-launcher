package com.anu.launcher.ui.components

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.border

import androidx.compose.foundation.background

import com.anu.launcher.ui.theme.wallpaperBlurBackdrop

import com.anu.launcher.ui.theme.frostedGlassSurface

import com.anu.launcher.R

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.Alignment

import androidx.compose.material3.Text

import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Icon

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.ExperimentalFoundationApi


import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur

internal data class SmartHubResolvedNotifBuiltin(
    val widget: SmartHubBuiltinWidget,
    val sectionToken: String,
    val runtimeKey: String,
    val showHeader: Boolean,
    val autoCollapse: Boolean,
    val effectiveBehavior: SmartHubBehaviorConfig,
    val containerNotifications: List<ActiveNotificationItem>,
    val groupedSlots: List<NotificationDisplaySlot>,
    val truncatedCount: Int,
    val clearableCount: Int,
    val unseenCount: Int,
    val onClear: () -> Unit
)

internal fun resolveSmartHubNotifBuiltin(
    cardId: String,
    widget: SmartHubBuiltinWidget,
    baseBehavior: SmartHubBehaviorConfig,
    notifications: List<ActiveNotificationItem>,
    hasSiblingMediaPlayer: Boolean = false,
    onDismissNotification: (String) -> Unit,
    onClearAllClearable: () -> Unit
): SmartHubResolvedNotifBuiltin {
    val cfg = widget.config as? BuiltinWidgetConfig.Notifications ?: BuiltinWidgetConfig.Notifications()
    val showHeader = widget.showHeader
    val autoCollapse = widget.autoCollapse && showHeader
    val resolved = resolveNotificationWidgetState(
        notifications = notifications,
        baseBehavior = baseBehavior,
        showHeader = showHeader,
        pinAtTop = widget.pinnedAtTop,
        groupByApp = cfg.groupNotificationsOverride ?: baseBehavior.groupNotificationsByApp,
        maxVisibleCount = cfg.maxVisibleCountOverride ?: baseBehavior.maxVisibleCount,
        includePackages = cfg.includePackagesOverride ?: baseBehavior.includePackages,
        excludePackages = cfg.excludePackagesOverride ?: baseBehavior.excludePackages,
        mediaDisplayMode = cfg.mediaDisplayMode,
        hasSiblingMediaPlayer = hasSiblingMediaPlayer,
        onDismissNotification = onDismissNotification,
        onClearAllClearable = onClearAllClearable
    )
    return SmartHubResolvedNotifBuiltin(
        widget = widget,
        sectionToken = SmartHubSectionKeys.forBuiltin(widget.id),
        runtimeKey = "$cardId:${widget.id}",
        showHeader = showHeader,
        autoCollapse = autoCollapse,
        effectiveBehavior = resolved.effectiveBehavior,
        containerNotifications = resolved.containerNotifications,
        groupedSlots = resolved.groupedSlots,
        truncatedCount = resolved.truncatedCount,
        clearableCount = resolved.clearableCount,
        unseenCount = resolved.unseenCount,
        onClear = resolved.onClear
    )
}

@Composable
internal fun ColumnScope.SmartHubPinnedNotificationsBuiltinCard(
    hubId: String,
    resolved: SmartHubResolvedNotifBuiltin,
    isExpanded: Boolean,
    fillRemainingSpace: Boolean,
    hasLazyListItems: Boolean,
    maxBodyHeightDp: Dp,
    floatingBottomPad: Dp,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    notifCardShape: RoundedCornerShape,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    notifCardProvidesBlur: Boolean,
    hubPalette: LauncherPalette,
    hasNotificationAccess: Boolean,
    hasWeatherCalendarInHub: Boolean,
    hiddenOngoingCount: Int,
    behavior: SmartHubBehaviorConfig,
    smartHub: SmartHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    isResizing: Boolean,
    isEditingSmartHubCanvas: Boolean,
    hubGesturesEnabled: Boolean,
    hubSwipeDragThresholdPx: Float,
    hubSwipeFlingThresholdPx: Float,
    pinnedScrollStates: MutableMap<String, LazyListState>,
    onSwipeDownHome: () -> Unit,
    onSwipeUpHome: () -> Unit,
    onHeaderHeightChange: (Int) -> Unit,
    onToggleExpanded: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val pinnedListState = rememberLazyListState()
    DisposableEffect(resolved.widget.id, pinnedListState) {
        pinnedScrollStates[resolved.widget.id] = pinnedListState
        onDispose {
            pinnedScrollStates.remove(resolved.widget.id)
        }
    }
    val pinnedTracker = remember(resolved.widget.id) { BoundaryOverscrollTracker() }
    val pinnedBoundarySwipe = rememberBoundaryOverscrollConnection(
        tracker = pinnedTracker,
        enableDown = hubGesturesEnabled,
        dragThresholdPx = hubSwipeDragThresholdPx,
        flingThresholdPx = hubSwipeFlingThresholdPx,
        isAtTop = {
            pinnedListState.firstVisibleItemIndex == 0 &&
                pinnedListState.firstVisibleItemScrollOffset == 0
        },
        isAtBottom = { !hasLazyListItems && !pinnedListState.canScrollForward },
        onSwipeDown = onSwipeDownHome,
        onSwipeUp = { if (!hasLazyListItems) onSwipeUpHome() }
    )

    val highlightCollapsed = hasNotificationAccess && resolved.unseenCount > 0 && !isExpanded
    val cardMod = if (fillRemainingSpace && isExpanded) {
        Modifier
            .fillMaxWidth()
            .weight(1f, fill = true)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(
        modifier = cardMod
            .unifiedNotifContainerSurface(
                palette = hubPalette,
                shape = notifCardShape,
                highlightUnseen = highlightCollapsed
            )
            .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
    ) {
        CompositionLocalProvider(LocalParentHasWallpaperBlur provides notifCardProvidesBlur) {
            if (resolved.showHeader) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { sz -> onHeaderHeightChange(sz.height) }
                ) {
                    NotificationsSectionHeader(
                        count = resolved.containerNotifications.size,
                        unseenCount = resolved.unseenCount,
                        onMarkAllSeen = {
                            NotificationUiRuntimeStore.markNotificationsSeen(resolved.containerNotifications)
                        },
                        snoozedCount = behavior.snoozedCount,
                        clearableCount = resolved.clearableCount,
                        hasAccess = hasNotificationAccess,
                        expanded = isExpanded,
                        onToggleExpanded = onToggleExpanded,
                        cardCornerRadius = innerRadius,
                        badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                        onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                        onOpenHistory = behavior.onOpenNotificationHistory,
                        onOpenRules = behavior.onOpenNotificationRules,
                        onOpenSettings = { smartHub.onEditSmartHubBuiltin(hubId, resolved.widget.id) },
                        onClearAll = resolved.onClear,
                        onLongPress = { onLongPressSection(resolved.sectionToken) },
                        embeddedInContainer = true,
                        title = resolved.widget.title
                    )
                }
            }
            if (isExpanded) {
                if (resolved.showHeader) {
                    Spacer(modifier = Modifier.height(notifContainerGapDp))
                }
                val listMod = if (fillRemainingSpace) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxBodyHeightDp)
                }
                LazyColumn(
                    state = pinnedListState,
                    userScrollEnabled = !isResizing && !isEditingSmartHubCanvas,
                    modifier = listMod
                        .pointerInput(pinnedListState, hubGesturesEnabled, hasLazyListItems) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                pinnedTracker.onTouchDown(
                                    isRestingAtTop = pinnedListState.firstVisibleItemIndex == 0 &&
                                        pinnedListState.firstVisibleItemScrollOffset == 0 &&
                                        !pinnedListState.isScrollInProgress,
                                    isRestingAtBottom = !hasLazyListItems &&
                                        !pinnedListState.canScrollForward &&
                                        !pinnedListState.isScrollInProgress
                                )
                            }
                        }
                        .nestedScroll(pinnedBoundarySwipe),
                    verticalArrangement = Arrangement.spacedBy(itemSpacingDp),
                    contentPadding = PaddingValues(bottom = if (fillRemainingSpace) floatingBottomPad else 0.dp)
                ) {
                    notificationSectionItems(
                        cardId = resolved.runtimeKey,
                        hasNotificationAccess = hasNotificationAccess,
                        hasTopSections = hasWeatherCalendarInHub,
                        containerNotifications = resolved.containerNotifications,
                        hiddenOngoingCount = hiddenOngoingCount,
                        groupedSlots = resolved.groupedSlots,
                        truncatedCount = resolved.truncatedCount,
                        behavior = resolved.effectiveBehavior,
                        smartHub = smartHub,
                        showCloseButton = showCloseButton,
                        closeButtonOnLeft = closeButtonOnLeft,
                        innerRadius = innerRadius,
                        itemSpacingDp = itemSpacingDp,
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenNotification = onOpenNotification,
                        onTriggerAction = onTriggerAction,
                        onSendDirectReply = onSendDirectReply,
                        onDismissNotification = onDismissNotification,
                        onSelectMenuNotification = onSelectMenuNotification,
                        onLongPressCard = { onLongPressSection(resolved.sectionToken) },
                        embeddedInContainer = true,
                        groupScrollPastTopPx = if (behavior.stickyContainerHeaders) {
                            { slotKey -> lazyItemScrolledPastPx(pinnedListState, slotKey) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SmartHubScrollableNotificationsBuiltinCard(
    hubId: String,
    lazyItemKey: String,
    resolved: SmartHubResolvedNotifBuiltin,
    isExpanded: Boolean,
    notifListState: LazyListState,
    pageStickyIntoNotifListPx: () -> Float,
    notifCardShape: RoundedCornerShape,
    notifCardProvidesBlur: Boolean,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    notifPadVPx: Int,
    hasNotificationAccess: Boolean,
    hasWeatherCalendarInHub: Boolean,
    hiddenOngoingCount: Int,
    behavior: SmartHubBehaviorConfig,
    smartHub: SmartHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onToggleExpanded: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val activeNotifPalette = LocalLauncherPalette.current
    val highlightCollapsed = hasNotificationAccess && resolved.unseenCount > 0 && !isExpanded
    val notifSurfaceMod = Modifier.unifiedNotifContainerSurface(
        palette = activeNotifPalette,
        shape = notifCardShape,
        highlightUnseen = highlightCollapsed
    )
    val notifScrollPastPx: () -> Float = {
        lazyItemScrolledPastPx(
            listState = notifListState,
            itemKey = lazyItemKey,
            extraTopInsetPx = pageStickyIntoNotifListPx
        )
    }
    val renderNotifHeader: @Composable () -> Unit = {
        CompositionLocalProvider(LocalParentHasWallpaperBlur provides notifCardProvidesBlur) {
            NotificationsSectionHeader(
                count = resolved.containerNotifications.size,
                unseenCount = resolved.unseenCount,
                onMarkAllSeen = {
                    NotificationUiRuntimeStore.markNotificationsSeen(resolved.containerNotifications)
                },
                snoozedCount = behavior.snoozedCount,
                clearableCount = resolved.clearableCount,
                hasAccess = hasNotificationAccess,
                expanded = isExpanded,
                onToggleExpanded = onToggleExpanded,
                cardCornerRadius = innerRadius,
                badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                onOpenHistory = behavior.onOpenNotificationHistory,
                onOpenRules = behavior.onOpenNotificationRules,
                onOpenSettings = { smartHub.onEditSmartHubBuiltin(hubId, resolved.widget.id) },
                onClearAll = resolved.onClear,
                onLongPress = { onLongPressSection(resolved.sectionToken) },
                embeddedInContainer = true,
                title = resolved.widget.title
            )
        }
    }
    val renderNotifBody: @Composable ((() -> Float)?) -> Unit = { bodyScroll ->
        CompositionLocalProvider(LocalParentHasWallpaperBlur provides notifCardProvidesBlur) {
            NotificationSectionColumnContent(
                cardId = resolved.runtimeKey,
                hasNotificationAccess = hasNotificationAccess,
                hasTopSections = hasWeatherCalendarInHub,
                containerNotifications = resolved.containerNotifications,
                hiddenOngoingCount = hiddenOngoingCount,
                groupedSlots = resolved.groupedSlots,
                truncatedCount = resolved.truncatedCount,
                behavior = resolved.effectiveBehavior,
                smartHub = smartHub,
                showCloseButton = showCloseButton,
                closeButtonOnLeft = closeButtonOnLeft,
                innerRadius = innerRadius,
                itemSpacingDp = itemSpacingDp,
                onRequestNotificationAccess = onRequestNotificationAccess,
                onOpenNotification = onOpenNotification,
                onTriggerAction = onTriggerAction,
                onSendDirectReply = onSendDirectReply,
                onDismissNotification = onDismissNotification,
                onSelectMenuNotification = onSelectMenuNotification,
                onLongPressCard = { onLongPressSection(resolved.sectionToken) },
                embeddedInContainer = true,
                bodyScrollPastTopPx = bodyScroll
            )
        }
    }
    if (behavior.stickyContainerHeaders && resolved.showHeader && isExpanded) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = notifScrollPastPx,
            surfaceModifier = notifSurfaceMod,
            horizontalPadding = notifContainerPadH,
            verticalPadding = notifContainerPadV,
            headerGap = notifContainerGapDp,
            topBorderColor = if (highlightCollapsed) activeNotifPalette.success.copy(alpha = 0.75f) else activeNotifPalette.borderSubtle,
            topBorderWidth = if (highlightCollapsed) 1.25.dp else 0.75.dp,
            header = renderNotifHeader,
            body = { bodyScroll -> renderNotifBody(bodyScroll) }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(notifSurfaceMod)
                .padding(horizontal = notifContainerPadH, vertical = notifContainerPadV)
        ) {
            if (resolved.showHeader) {
                renderNotifHeader()
            }
            if (isExpanded) {
                if (resolved.showHeader) {
                    Spacer(modifier = Modifier.height(notifContainerGapDp))
                }
                renderNotifBody(
                    if (behavior.stickyContainerHeaders) {
                        { (notifScrollPastPx() - notifPadVPx.toFloat()).coerceAtLeast(0f) }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@Composable
internal fun SmartHubBuiltinNotifRuntimeEffects(
    hubId: String,
    resolvedNotifs: List<SmartHubResolvedNotifBuiltin>,
    isLauncherStarted: Boolean,
    hasNotificationAccess: Boolean,
    autoCollapseExpandedByBuiltinId: MutableMap<String, Boolean>,
    isNotifExpanded: (SmartHubResolvedNotifBuiltin) -> Boolean
) {
    LaunchedEffect(isLauncherStarted, resolvedNotifs) {
        if (!isLauncherStarted) {
            autoCollapseExpandedByBuiltinId.clear()
        } else {
            val activeIds = resolvedNotifs.mapTo(HashSet()) { it.widget.id }
            autoCollapseExpandedByBuiltinId.keys.toList().forEach { id ->
                if (id !in activeIds) autoCollapseExpandedByBuiltinId.remove(id)
            }
        }
    }

    val autoCollapseIds = remember(resolvedNotifs) {
        resolvedNotifs.filter { it.autoCollapse }.map { it.widget.id }
    }
    DisposableEffect(hubId, autoCollapseIds) {
        autoCollapseIds.forEach { bid ->
            val regKey = "$hubId:builtin_notif_$bid"
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { autoCollapseExpandedByBuiltinId[bid] == true },
                collapse = { autoCollapseExpandedByBuiltinId[bid] = false }
            )
        }
        onDispose {
            autoCollapseIds.forEach { bid ->
                NotificationUiRuntimeStore.unregisterAutoCollapseController("$hubId:builtin_notif_$bid")
            }
        }
    }

    val expandedStatesKey = resolvedNotifs.map { it.widget.id to isNotifExpanded(it) }
    LaunchedEffect(isLauncherStarted, hasNotificationAccess, resolvedNotifs, expandedStatesKey) {
        if (isLauncherStarted && hasNotificationAccess) {
            val visibleExpandedItems = buildList {
                resolvedNotifs.forEach { resolved ->
                    if (isNotifExpanded(resolved)) {
                        addAll(collectVisibleNotificationSlotItems(resolved.runtimeKey, resolved.groupedSlots))
                    }
                }
            }
            if (visibleExpandedItems.isNotEmpty()) {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleExpandedItems)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubMediaPlayerCard(
    title: String,
    showHeader: Boolean,
    mediaNotifications: List<ActiveNotificationItem>,
    cardCornerRadius: Dp,
    itemSpacingDp: Dp,
    behavior: SmartHubBehaviorConfig,
    hubPalette: LauncherPalette,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val innerRowRadius = remember(cardCornerRadius) {
        (cardCornerRadius * 0.85f).coerceAtLeast(4.dp)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = shape)
            .then(
                if (hubPalette.isTransparentTheme) {
                    Modifier.frostedGlassSurface(
                        palette = hubPalette,
                        shape = shape,
                        surfaceColor = hubPalette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(hubPalette.cardSurfaceSubtle)
                        .border(0.75.dp, hubPalette.borderSubtle, shape)
                }
            )
            .combinedClickable(onClick = {}, onLongClick = onLongPressSection)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(maxOf(itemSpacingDp, 4.dp))
    ) {
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_media_play),
                    contentDescription = null,
                    tint = hubPalette.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title.ifBlank { "Media Player" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = hubPalette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (mediaNotifications.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_media_play),
                    contentDescription = null,
                    tint = hubPalette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "No active media playback",
                    style = MaterialTheme.typography.bodySmall,
                    color = hubPalette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            mediaNotifications.forEach { mediaItem ->
                SwipeableNotificationRow(
                    notification = mediaItem,
                    swipeLeftAction = behavior.swipeLeftAction,
                    swipeRightAction = behavior.swipeRightAction,
                    defaultSnoozeMinutes = behavior.defaultSnoozeMinutes,
                    showCloseButton = showCloseButton,
                    closeButtonOnLeft = closeButtonOnLeft,
                    cardCornerRadius = innerRowRadius,
                    onOpen = { onOpenNotification(mediaItem) },
                    onTriggerAction = { act -> onTriggerAction(mediaItem, act) },
                    onSendDirectReply = { act, reply, fromChoice ->
                        onSendDirectReply(mediaItem, act, reply, fromChoice)
                    },
                    onDismiss = { onDismissNotification(mediaItem.key) },
                    onSnooze = { mins -> behavior.onSnoozeNotification(mediaItem.key, mins) },
                    onLongPress = { onSelectMenuNotification(mediaItem) }
                )
            }
        }
    }
}
