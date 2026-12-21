package com.anu.launcher.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import com.anu.launcher.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalParentHasWallpaperBlur
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.appwidget.AppWidgetManager
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LauncherPalette
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.layout.onSizeChanged

@Composable
internal fun BoxScope.SmartHubOuterFrameBox(
    palette: LauncherPalette,
    outerShape: RoundedCornerShape,
    isResizing: Boolean,
    isOnScrollableHomePage: Boolean,
    outerPaddingDp: Int,
    outerCardHasFrame: Boolean,
    showFrostedFrame: Boolean,
    showWidgetBorder: Boolean,
    hubGesturesEnabled: Boolean,
    hubSwipeDragThresholdPx: Float,
    stickyFrameVpPx: Float,
    stickyFrameOuterPadPx: Float,
    baseDensity: Density,
    pageScrollOffsetFromCardTopPx: () -> Float,
    onSwipeUpHome: (() -> Unit)?,
    onSwipeDownHome: (() -> Unit)?
) {
    val latestPageScrollOffsetFromCardTopPx by rememberUpdatedState(pageScrollOffsetFromCardTopPx)
    val latestSwipeUpHome by rememberUpdatedState(onSwipeUpHome)
    val latestSwipeDownHome by rememberUpdatedState(onSwipeDownHome)
    val vpPxInt = stickyFrameVpPx.roundToInt()
    val minFrameHeightPx = (stickyFrameOuterPadPx * 2f + with(baseDensity) { 2.dp.toPx() }).roundToInt()
    Box(
        modifier = Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
                val totalH = constraints.maxHeight
                if (!isOnScrollableHomePage || isResizing || totalH <= vpPxInt) {
                    val placeable = measurable.measure(constraints)
                    layout(constraints.maxWidth, totalH) {
                        placeable.placeRelative(0, 0)
                    }
                } else {
                    val scrollPast = latestPageScrollOffsetFromCardTopPx()
                    val visTop = scrollPast.roundToInt().coerceIn(0, totalH)
                    val visBottom = (scrollPast + vpPxInt).roundToInt().coerceIn(visTop, totalH)
                    val visH = (visBottom - visTop).coerceAtLeast(0)
                    if (visH <= minFrameHeightPx) {
                        layout(constraints.maxWidth, totalH) {}
                    } else {
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = visH, maxHeight = visH)
                        )
                        layout(constraints.maxWidth, totalH) {
                            placeable.placeRelative(0, visTop)
                        }
                    }
                }
            }
            .padding(if (isResizing) 9.dp else outerPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP).dp)
            .wallpaperBlurBackdrop(
                shape = outerShape,
                enabled = outerCardHasFrame,
                ignoreParentBlur = true
            )
            .then(
                when {
                    isResizing -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                        .border(2.dp, palette.primary, outerShape)
                    showFrostedFrame -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = outerShape,
                        surfaceColor = palette.cardSurfaceSubtle.copy(
                            alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
                        ),
                        borderWidth = 1.dp,
                        elevatedSheen = false
                    )
                    showWidgetBorder -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                        .border(1.dp, palette.borderSubtle, outerShape)
                    palette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = palette,
                        shape = outerShape,
                        surfaceColor = palette.cardSurfaceSubtle.copy(
                            alpha = (palette.cardSurfaceSubtle.alpha * 0.62f).coerceIn(0.08f, 0.36f)
                        ),
                        borderWidth = 0.dp,
                        elevatedSheen = false
                    )
                    else -> Modifier
                        .clip(outerShape)
                        .background(palette.cardSurface)
                }
            )
            .then(
                if (hubGesturesEnabled) {
                    Modifier.pointerInput(hubGesturesEnabled, hubSwipeDragThresholdPx) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var triggered = false
                            var lockedHorizontal = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                if (change.isConsumed) break
                                if (triggered || lockedHorizontal) continue
                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                val absX = abs(dx)
                                val absY = abs(dy)
                                if (absX > touchSlop && absX >= absY) {
                                    lockedHorizontal = true
                                    continue
                                }
                                if (absY >= hubSwipeDragThresholdPx && absY > absX * 1.2f) {
                                    if (dy < 0f) {
                                        val action = latestSwipeUpHome
                                        if (action != null) {
                                            change.consume()
                                            triggered = true
                                            action()
                                        }
                                    } else {
                                        val action = latestSwipeDownHome
                                        if (action != null) {
                                            change.consume()
                                            triggered = true
                                            action()
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    )
}

@Composable
internal fun SmartHubCanvasSectionItem(
    hubWidget: SmartHubWidget,
    cardId: String,
    smartHub: SmartHubBridge,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    cardCornerRadius: Dp,
    onLongPressSection: (String) -> Unit,
    stickyScrollPastTopPx: (() -> Float)? = null
) {
    SmartHubCanvasCard(
        hubWidget = hubWidget,
        bridge = smartHub,
        appWidgetHost = appWidgetHost,
        appWidgetManager = appWidgetManager,
        cardCornerRadius = cardCornerRadius,
        cardId = cardId,
        editingSlotToken = smartHub.editingSmartHubWidgetId,
        onSetEditingSlotToken = { tok -> smartHub.onSetEditingSmartHubWidgetId(tok) },
        defaultPaddingDp = smartHub.launcherState.settings.widgetPaddingDp,
        onLongPressCard = { onLongPressSection(SmartHubSectionKeys.forWidget(hubWidget.id)) },
        onAddWidgetToContainer = {
            smartHub.onAddWidgetToSmartHubContainer(hubWidget.id)
        },
        onAddIconsToCanvas = {
            smartHub.onAddIconsToSmartHubCanvas(hubWidget.id)
        },
        onMoveOrResizeCanvasWidget = { slotId, newRect ->
            smartHub.onMoveOrResizeSmartHubCanvasWidget(hubWidget.id, slotId, newRect)
        },
        onMoveCanvasIcon = { iconId, targetCol, targetRow ->
            smartHub.onMoveSmartHubCanvasIcon(hubWidget.id, iconId, targetCol, targetRow)
        },
        onDeleteCanvasIcon = { iconId ->
            smartHub.onDeleteSmartHubCanvasIcon(hubWidget.id, iconId)
        },
        onUpdateCanvasGridSize = { cols, rows ->
            smartHub.onUpdateSmartHubCanvasGridSize(hubWidget.id, cols, rows)
        },
        onSetDynamicHeight = { dynamic ->
            smartHub.onSetSmartHubCanvasDynamicHeight(hubWidget.id, dynamic)
        },
        onLongPressIcon = { iconId, tile, anchor ->
            smartHub.onLongPressCanvasIcon(hubWidget.id, iconId, tile, anchor)
        },
        onLongPressWidget = { slotId, anchor ->
            smartHub.onLongPressCanvasWidget(hubWidget.id, slotId, anchor)
        },
        onWidgetSettingsClick = { appWidgetId ->
            smartHub.onOpenSmartHubWidgetSettings(appWidgetId)
        },
        onToggleSlotRemovePadding = { slotId ->
            smartHub.onToggleSmartHubWidgetSlotPadding(hubWidget.id, slotId)
        },
        onRebindSlotClick = { slot ->
            smartHub.onRebindSmartHubWidgetSlot(hubWidget.id, slot)
        },
        onRemoveSlot = { slotId ->
            smartHub.onDeleteSmartHubWidgetSlot(hubWidget.id, slotId)
        },
        stickyScrollPastTopPx = stickyScrollPastTopPx
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubScrolledCollapsedHeadersTray(
    scrolledCollapsedHeaders: List<SmartHubScrolledCollapsedHeader>,
    innerRadius: Dp,
    cardSpacingDp: Dp,
    rowHeightDp: Dp,
    trayMaxHeightDp: Dp,
    hubPalette: LauncherPalette,
    notificationsExpanded: Boolean,
    notifListState: LazyListState,
    notifListScope: CoroutineScope,
    computeCollapsedTrayStickyOffsetPx: () -> Int,
    computeJumpTopInsetPx: (headersAboveCount: Int) -> Int,
    onTrayHeightChange: (Int) -> Unit = {},
    onToggleNotificationsExpanded: () -> Unit,
    onLongPressSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val collapsedCardShape = RoundedCornerShape(innerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(3.5f)
            .offset { IntOffset(0, computeCollapsedTrayStickyOffsetPx()) }
            .onSizeChanged { sz -> onTrayHeightChange(sz.height) }
            .heightIn(max = trayMaxHeightDp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(cardSpacingDp)
    ) {
        scrolledCollapsedHeaders.forEachIndexed { specIdx, headerSpec ->
            val showUnseen = headerSpec.sectionToken == SmartHubSectionKeys.NOTIFICATIONS &&
                headerSpec.unseenCount > 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeightDp)
                    .wallpaperBlurBackdrop(shape = collapsedCardShape)
                    .then(
                        if (hubPalette.isTransparentTheme) {
                            Modifier.frostedGlassSurface(
                                palette = hubPalette,
                                shape = collapsedCardShape,
                                surfaceColor = hubPalette.cardSurfaceSubtle,
                                borderWidth = if (showUnseen) 1.25.dp else 0.75.dp,
                                elevatedSheen = false
                            ).then(
                                if (showUnseen) {
                                    Modifier.border(
                                        1.25.dp,
                                        hubPalette.success.copy(alpha = 0.75f),
                                        collapsedCardShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                        } else {
                            Modifier
                                .clip(collapsedCardShape)
                                .background(hubPalette.cardSurfaceSubtle)
                                .border(
                                    width = if (showUnseen) 1.25.dp else 0.75.dp,
                                    color = if (showUnseen) {
                                        hubPalette.success.copy(alpha = 0.75f)
                                    } else {
                                        hubPalette.borderSubtle
                                    },
                                    shape = collapsedCardShape
                                )
                        }
                    )
                    .combinedClickable(
                        onClick = {
                            if (headerSpec.sectionToken == SmartHubSectionKeys.NOTIFICATIONS && !notificationsExpanded) {
                                onToggleNotificationsExpanded()
                            }
                            val targetTopInsetPx = computeJumpTopInsetPx(specIdx)
                            notifListScope.launch {
                                notifListState.animateScrollToItem(
                                    index = headerSpec.lazyIndex,
                                    scrollOffset = -targetTopInsetPx
                                )
                            }
                        },
                        onLongClick = { onLongPressSection(headerSpec.sectionToken) }
                    )
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (headerSpec.iconRes != null) {
                        Icon(
                            painter = painterResource(headerSpec.iconRes),
                            contentDescription = null,
                            tint = hubPalette.primary,
                            modifier = Modifier.size(headerSpec.iconSizeDp.dp)
                        )
                        Spacer(modifier = Modifier.width(if (headerSpec.useSecondarySmallStyle) 5.dp else 6.dp))
                    }
                    Text(
                        text = headerSpec.title,
                        style = if (headerSpec.useSecondarySmallStyle) {
                            MaterialTheme.typography.labelSmall
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = if (headerSpec.useSecondarySmallStyle) {
                            hubPalette.textSecondary
                        } else {
                            hubPalette.textPrimary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showUnseen) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(hubPalette.successContainer)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+${headerSpec.unseenCount} new",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = hubPalette.onSuccessContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down),
                    contentDescription = "Jump to ${headerSpec.title}",
                    tint = hubPalette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun SmartHubScrollableNotificationsCard(
    item: HomeItem.SmartHub,
    notifListState: LazyListState,
    pageStickyIntoNotifListPx: () -> Float,
    notifCardShape: RoundedCornerShape,
    highlightCollapsedNotifCard: Boolean,
    notifCardProvidesBlur: Boolean,
    notifContainerPadH: Dp,
    notifContainerPadV: Dp,
    notifContainerGapDp: Dp,
    notifPadVPx: Int,
    showHeaderRow: Boolean,
    effectiveExpanded: Boolean,
    hasNotificationAccess: Boolean,
    hasTopSections: Boolean,
    containerNotifications: List<ActiveNotificationItem>,
    unseenContainerCount: Int,
    clearableCount: Int,
    hiddenOngoingCount: Int,
    groupedSlots: List<NotificationDisplaySlot>,
    truncatedCount: Int,
    behavior: SmartHubBehaviorConfig,
    effectiveBehavior: SmartHubBehaviorConfig,
    smartHub: SmartHubBridge,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    innerRadius: Dp,
    itemSpacingDp: Dp,
    onToggleNotificationsExpanded: () -> Unit,
    onClearContainerNotifications: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenNotificationWithAutoCollapse: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onSelectMenuNotification: (ActiveNotificationItem) -> Unit,
    onLongPressSection: (String) -> Unit
) {
    val activeNotifPalette = LocalLauncherPalette.current
    val notifSurfaceMod = Modifier.unifiedNotifContainerSurface(
        palette = activeNotifPalette,
        shape = notifCardShape,
        highlightUnseen = highlightCollapsedNotifCard
    )
    val notifScrollPastPx: () -> Float = {
        lazyItemScrolledPastPx(
            listState = notifListState,
            itemKey = "notifications_container_card",
            extraTopInsetPx = pageStickyIntoNotifListPx
        )
    }
    val renderNotifHeader: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
        ) {
                NotificationsSectionHeader(
                    count = containerNotifications.size,
                    unseenCount = unseenContainerCount,
                    onMarkAllSeen = { NotificationUiRuntimeStore.markNotificationsSeen(containerNotifications) },
                    snoozedCount = behavior.snoozedCount,
                    clearableCount = clearableCount,
                    hasAccess = hasNotificationAccess,
                    expanded = effectiveExpanded,
                    onToggleExpanded = onToggleNotificationsExpanded,
                    cardCornerRadius = innerRadius,
                    badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                    onOpenSnoozedQueue = behavior.onOpenSnoozedQueue,
                    onOpenHistory = behavior.onOpenNotificationHistory,
                    onOpenRules = behavior.onOpenNotificationRules,
                    onOpenSettings = behavior.onOpenSettings,
                    onClearAll = onClearContainerNotifications,
                    onLongPress = { onLongPressSection(SmartHubSectionKeys.NOTIFICATIONS) },
                    embeddedInContainer = true
                )
        }
    }
    val renderNotifBody: @Composable ((() -> Float)?) -> Unit = { bodyScroll ->
        CompositionLocalProvider(
            LocalParentHasWallpaperBlur provides notifCardProvidesBlur
        ) {
            NotificationSectionColumnContent(
                cardId = item.id,
                hasNotificationAccess = hasNotificationAccess,
                hasTopSections = hasTopSections,
                containerNotifications = containerNotifications,
                hiddenOngoingCount = hiddenOngoingCount,
                groupedSlots = groupedSlots,
                truncatedCount = truncatedCount,
                behavior = effectiveBehavior,
                smartHub = smartHub,
                showCloseButton = showCloseButton,
                closeButtonOnLeft = closeButtonOnLeft,
                innerRadius = innerRadius,
                itemSpacingDp = itemSpacingDp,
                onRequestNotificationAccess = onRequestNotificationAccess,
                onOpenNotification = onOpenNotificationWithAutoCollapse,
                onTriggerAction = onTriggerAction,
                onSendDirectReply = onSendDirectReply,
                onDismissNotification = onDismissNotification,
                onSelectMenuNotification = onSelectMenuNotification,
                onLongPressCard = { onLongPressSection(SmartHubSectionKeys.NOTIFICATIONS) },
                embeddedInContainer = true,
                bodyScrollPastTopPx = bodyScroll
            )
        }
    }
    if (behavior.stickyContainerHeaders && showHeaderRow && effectiveExpanded) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = notifScrollPastPx,
            surfaceModifier = notifSurfaceMod,
            horizontalPadding = notifContainerPadH,
            verticalPadding = notifContainerPadV,
            headerGap = notifContainerGapDp,
            topBorderColor = if (highlightCollapsedNotifCard) activeNotifPalette.success.copy(alpha = 0.75f) else activeNotifPalette.borderSubtle,
            topBorderWidth = if (highlightCollapsedNotifCard) 1.25.dp else 0.75.dp,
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
            if (showHeaderRow) {
                renderNotifHeader()
            }
            if (effectiveExpanded) {
                if (showHeaderRow) {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SmartHubEmptyPlaceholderCard(
    innerRadius: Dp,
    hideOuterBackground: Boolean,
    hasFloatingSearch: Boolean,
    palette: LauncherPalette,
    hubPalette: LauncherPalette,
    onLongPressCard: () -> Unit
) {
    val emptyHubShape = RoundedCornerShape(innerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = emptyHubShape, enabled = hideOuterBackground)
            .then(
                when {
                    hideOuterBackground && hubPalette.isTransparentTheme -> Modifier.frostedGlassSurface(
                        palette = hubPalette,
                        shape = emptyHubShape,
                        surfaceColor = hubPalette.cardSurfaceSubtle,
                        borderWidth = 0.75.dp,
                        elevatedSheen = false
                    )
                    hideOuterBackground -> Modifier
                        .clip(emptyHubShape)
                        .background(hubPalette.cardSurfaceSubtle)
                        .border(0.75.dp, hubPalette.borderSubtle, emptyHubShape)
                    else -> Modifier
                }
            )
            .combinedClickable(onClick = onLongPressCard, onLongClick = onLongPressCard)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .padding(bottom = if (hasFloatingSearch) 40.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Empty Smart Hub • Tap or hold to customize & add sections",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
    }
}

internal data class SmartHubScrolledCollapsedHeader(
    val lazyIndex: Int,
    val sectionToken: String,
    val title: String,
    val iconRes: Int? = null,
    val iconSizeDp: Int = 14,
    val useSecondarySmallStyle: Boolean = false,
    val unseenCount: Int = 0
)

internal data class DynamicClippedRoundedRectShape(
    val topPx: Float,
    val bottomPx: Float,
    val cornerRadiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val clampedTop = topPx.coerceIn(0f, size.height)
        val clampedBottom = bottomPx.coerceIn(clampedTop, size.height)
        if (clampedBottom <= clampedTop + 0.5f) {
            return Outline.Rectangle(Rect.Zero)
        }
        val r = cornerRadiusPx.coerceAtLeast(0f)
        return if (r > 0.5f) {
            Outline.Rounded(
                RoundRect(
                    left = 0f,
                    top = clampedTop,
                    right = size.width,
                    bottom = clampedBottom,
                    cornerRadius = CornerRadius(r, r)
                )
            )
        } else {
            Outline.Rectangle(Rect(0f, clampedTop, size.width, clampedBottom))
        }
    }
}
