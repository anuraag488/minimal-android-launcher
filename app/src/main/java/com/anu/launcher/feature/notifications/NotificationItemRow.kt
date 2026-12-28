package com.anu.launcher.feature.notifications


import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

internal fun TextStyle.scaledBy(factor: Float): TextStyle {
    if (abs(factor - 1f) < 0.001f) return this
    return copy(
        fontSize = if (fontSize != TextUnit.Unspecified) fontSize * factor else fontSize,
        lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight * factor else lineHeight
    )
}

@Composable
internal fun SwipeableNotificationRow(
    notification: ActiveNotificationItem,
    swipeLeftAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    swipeRightAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    defaultSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp = 14.dp,
    onOpen: () -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit,
    onSendDirectReply: (NotificationActionItem, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSnooze: (durationMinutes: Int) -> Unit = { mins ->
        NotificationHub.snooze(notification.key, mins.toLong() * 60_000L)
    },
    onLongPress: () -> Unit
) {
    val alreadyScaled = LocalNotificationTextDensityApplied.current
    val behavior = LocalNotificationWidgetBehavior.current
    val baseDensity = LocalDensity.current
    val rowDensity = remember(baseDensity, alreadyScaled, behavior.textScalePercent) {
        if (alreadyScaled) {
            baseDensity
        } else {
            val factor = behavior.textScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
            ) / 100f
            Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
        }
    }
    CompositionLocalProvider(
        LocalDensity provides rowDensity,
        LocalNotificationTextDensityApplied provides true
    ) {
        SwipeableNotificationRowContent(
            notification = notification,
            swipeLeftAction = swipeLeftAction,
            swipeRightAction = swipeRightAction,
            defaultSnoozeMinutes = defaultSnoozeMinutes,
            showCloseButton = showCloseButton,
            closeButtonOnLeft = closeButtonOnLeft,
            cardCornerRadius = cardCornerRadius,
            onOpen = onOpen,
            onTriggerAction = onTriggerAction,
            onSendDirectReply = onSendDirectReply,
            onDismiss = onDismiss,
            onSnooze = onSnooze,
            onLongPress = onLongPress
        )
    }
}

@androidx.compose.runtime.Immutable
internal data class NotificationRowScaleMetrics(
    val appIconScale: Float,
    val thumbScale: Float,
    val bigPictureScale: Float,
    val controlBtnSizeDp: Dp,
    val controlBtnIconDp: Dp,
    val controlBtnGapDp: Dp,
    val showSnoozeIconButton: Boolean,
    val actionButtonScale: Float,
    val actionPadH: Dp,
    val actionPadV: Dp,
    val actionIconDp: Dp,
    val actionRowGap: Dp,
    val actionInnerGap: Dp,
    val actionMinHeightDp: Dp,
    val actionLabelStyle: TextStyle,
    val headerLabelStyle: TextStyle,
    val titleTextStyle: TextStyle,
    val bodyTextStyle: TextStyle
)

@Composable
private fun rememberNotificationRowScaleMetrics(
    behavior: NotificationWidgetBehavior
): NotificationRowScaleMetrics {
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    return remember(behavior, typography, density) {
        val headerTextScale = behavior.headerTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ) / 100f
        val titleTextScale = behavior.titleTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ) / 100f
        val bodyTextScale = behavior.bodyTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ) / 100f
        val masterImageScale = behavior.imageScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        ) / 100f
        val appIconScale = masterImageScale * (
            behavior.appIconScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT
            ) / 100f
            )
        val thumbScale = masterImageScale * (
            behavior.thumbScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
            ) / 100f
            )
        val bigPictureScale = masterImageScale * (
            behavior.bigPictureScalePercent.coerceIn(
                NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
            ) / 100f
            )
        val controlButtonScale = behavior.controlButtonScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
        ) / 100f
        val actionButtonScale = behavior.actionButtonScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
        ) / 100f
        val actionPadV = (5f * actionButtonScale).coerceIn(2.5f, 10f).dp
        val actionIconDp = (16f * actionButtonScale).coerceIn(11f, 24f).dp
        val actionLabelStyle = typography.labelSmall.scaledBy(actionButtonScale)
        val actionLabelLineHeightDp = with(density) {
            val lh = actionLabelStyle.lineHeight
            if (lh != TextUnit.Unspecified) lh.toDp() else (16f * actionButtonScale).dp
        }
        NotificationRowScaleMetrics(
            appIconScale = appIconScale,
            thumbScale = thumbScale,
            bigPictureScale = bigPictureScale,
            controlBtnSizeDp = (32f * controlButtonScale).coerceIn(20f, 44f).dp,
            controlBtnIconDp = (18f * controlButtonScale).coerceIn(11f, 25f).dp,
            controlBtnGapDp = (8f * controlButtonScale).coerceIn(5f, 10f).dp,
            showSnoozeIconButton = behavior.showSnoozeButton,
            actionButtonScale = actionButtonScale,
            actionPadH = (10f * actionButtonScale).coerceIn(6f, 16f).dp,
            actionPadV = actionPadV,
            actionIconDp = actionIconDp,
            actionRowGap = (6f * actionButtonScale).coerceIn(4f, 10f).dp,
            actionInnerGap = (5f * actionButtonScale).coerceIn(3f, 8f).dp,
            actionMinHeightDp = maxOf(actionIconDp, actionLabelLineHeightDp) + (actionPadV * 2),
            actionLabelStyle = actionLabelStyle,
            headerLabelStyle = typography.labelSmall.scaledBy(headerTextScale),
            titleTextStyle = typography.labelLarge.scaledBy(titleTextScale),
            bodyTextStyle = typography.bodySmall.scaledBy(bodyTextScale)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeableNotificationRowContent(
    notification: ActiveNotificationItem,
    swipeLeftAction: NotificationSwipeAction,
    swipeRightAction: NotificationSwipeAction,
    defaultSnoozeMinutes: Int,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp,
    onOpen: () -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit,
    onSendDirectReply: (NotificationActionItem, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSnooze: (durationMinutes: Int) -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val metrics = rememberNotificationRowScaleMetrics(LocalNotificationWidgetBehavior.current)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val transitions = LocalLauncherTransitions.current
    val swipeDismissSpec = remember(transitions) { transitions.effectsSpec<Float>(0.75f) }
    val swipeRecoilSpec = remember(transitions) { transitions.spatialSpec<Float>(0.85f) }
    val offsetX = remember(notification.key) { Animatable(0f) }
    val rowWidthPxRef = remember { floatArrayOf(300f) }
    val swipeAnimJobRef = remember(notification.key) { arrayOfNulls<Job>(1) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnSnooze by rememberUpdatedState(onSnooze)
    val latestDefaultSnooze by rememberUpdatedState(defaultSnoozeMinutes)

    var activeReplyActionIndex by remember(notification.key) { mutableStateOf<Int?>(null) }
    var replyDraft by remember(notification.key) { mutableStateOf("") }
    var snoozeMenuExpanded by remember(notification.key) { mutableStateOf(false) }

    val is24Hour = LocalIs24HourFormat.current
    val timeLabel = remember(notification.postTime, is24Hour) {
        CalendarRepository.formatLocalTime(notification.postTime, is24Hour)
    }

    val canSnooze = notification.isClearable && !notification.isOngoing
    val effectiveLeftAction = when (swipeLeftAction) {
        NotificationSwipeAction.DISMISS -> if (notification.isClearable) NotificationSwipeAction.DISMISS else NotificationSwipeAction.OFF
        NotificationSwipeAction.SNOOZE -> if (canSnooze) NotificationSwipeAction.SNOOZE else NotificationSwipeAction.OFF
        NotificationSwipeAction.OFF -> NotificationSwipeAction.OFF
    }
    val effectiveRightAction = when (swipeRightAction) {
        NotificationSwipeAction.DISMISS -> if (notification.isClearable) NotificationSwipeAction.DISMISS else NotificationSwipeAction.OFF
        NotificationSwipeAction.SNOOZE -> if (canSnooze) NotificationSwipeAction.SNOOZE else NotificationSwipeAction.OFF
        NotificationSwipeAction.OFF -> NotificationSwipeAction.OFF
    }
    val latestLeftAction by rememberUpdatedState(effectiveLeftAction)
    val latestRightAction by rememberUpdatedState(effectiveRightAction)

    val allowSwipe = effectiveLeftAction != NotificationSwipeAction.OFF || effectiveRightAction != NotificationSwipeAction.OFF
    val swipeBackdropState by remember(offsetX, allowSwipe, effectiveLeftAction, effectiveRightAction) {
        derivedStateOf {
            if (!allowSwipe) return@derivedStateOf null
            val x = offsetX.value
            if (abs(x) <= 12f) return@derivedStateOf null
            val action = if (x > 0f) effectiveRightAction else effectiveLeftAction
            if (action == NotificationSwipeAction.OFF) null else (action to (x > 0f))
        }
    }

    val cardShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val highlightArgb = notification.ruleHighlightColorArgb
    val effectiveAccentArgb = highlightArgb ?: notification.accentColorArgb
    val baseRowBackground = if (notification.isMedia) palette.mediaRowSurface else palette.cardSurfaceElevated
    val hasAccentColor = effectiveAccentArgb != null
    val rowBorder = remember(
        effectiveAccentArgb,
        highlightArgb,
        notification.isMedia,
        palette.isDark,
        palette.primary,
        palette.borderSubtle
    ) {
        if (highlightArgb != null) {
            Color(highlightArgb).copy(alpha = 0.92f)
        } else {
            resolveNotificationBorderColor(
                accentColorArgb = effectiveAccentArgb,
                isDarkTheme = palette.isDark,
                isMedia = notification.isMedia,
                fallbackColor = if (notification.isMedia) palette.primary.copy(alpha = 0.55f) else palette.borderSubtle
            )
        }
    }
    val hideRowBorder = highlightArgb == null && palette.borderSubtle.alpha <= 0.005f
    val rowBorderWidth = when {
        highlightArgb != null -> 1.6.dp
        hasAccentColor || notification.isMedia -> 1.25.dp
        else -> 0.75.dp
    }

    val snoozeSwipeColor = palette.warningContainer
    val dismissSwipeColor = palette.dangerContainer

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPxRef[0] = it.width.toFloat().coerceAtLeast(1f) }
            .clip(cardShape)
            .drawBehind {
                if (!allowSwipe) return@drawBehind
                val x = offsetX.value
                if (abs(x) <= 4f) return@drawBehind
                val action = if (x > 0f) effectiveRightAction else effectiveLeftAction
                val bgBase = when (action) {
                    NotificationSwipeAction.SNOOZE -> snoozeSwipeColor
                    NotificationSwipeAction.DISMISS -> dismissSwipeColor
                    NotificationSwipeAction.OFF -> Color.Transparent
                }
                if (bgBase != Color.Transparent) {
                    val progress = (abs(x) / (rowWidthPxRef[0] * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    drawRect(color = bgBase.copy(alpha = 0.25f + 0.65f * progress))
                }
            }
    ) {
        swipeBackdropState?.let { (action, isSwipeRight) ->
            NotificationSwipeBackground(
                activeSwipeAction = action,
                isSwipeRight = isSwipeRight,
                defaultSnoozeMinutes = defaultSnoozeMinutes,
                modifier = Modifier.matchParentSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val x = if (allowSwipe) offsetX.value else 0f
                    translationX = x
                    alpha = if (allowSwipe && abs(x) > 0.5f) {
                        val progress = (abs(x) / (rowWidthPxRef[0] * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        1f - 0.35f * progress
                    } else {
                        1f
                    }
                }
                .wallpaperBlurBackdrop(shape = cardShape)
                .clip(cardShape)
                .background(baseRowBackground)
                .then(
                    if (highlightArgb != null) {
                        Modifier.background(Color(highlightArgb).copy(alpha = if (palette.isDark) 0.16f else 0.12f))
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (hideRowBorder) Modifier else Modifier.border(rowBorderWidth, rowBorder, cardShape)
                )
                .then(
                    if (allowSwipe) {
                        Modifier.pointerInput(notification.key, effectiveLeftAction, effectiveRightAction) {
                            var dragX = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    swipeAnimJobRef[0]?.cancel()
                                    swipeAnimJobRef[0] = null
                                    dragX = offsetX.value
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    val minX = if (latestLeftAction != NotificationSwipeAction.OFF) -rowWidthPxRef[0] else 0f
                                    val maxX = if (latestRightAction != NotificationSwipeAction.OFF) rowWidthPxRef[0] else 0f
                                    val clamped = (dragX + dragAmount).coerceIn(minX, maxX)
                                    if (clamped != dragX || abs(dragX) > 1f) {
                                        dragX = clamped
                                        change.consume()
                                        swipeAnimJobRef[0]?.cancel()
                                        swipeAnimJobRef[0] = scope.launch {
                                            offsetX.snapTo(clamped)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val endX = dragX
                                    dragX = 0f
                                    val threshold = (rowWidthPxRef[0] * 0.32f).coerceAtLeast(90f)
                                    val triggeredAction = when {
                                        endX >= threshold -> latestRightAction
                                        endX <= -threshold -> latestLeftAction
                                        else -> NotificationSwipeAction.OFF
                                    }
                                    if (triggeredAction != NotificationSwipeAction.OFF) {
                                        swipeAnimJobRef[0]?.cancel()
                                        swipeAnimJobRef[0] = scope.launch {
                                            val target = if (endX > 0f) rowWidthPxRef[0] else -rowWidthPxRef[0]
                                            offsetX.animateTo(target, swipeDismissSpec)
                                            when (triggeredAction) {
                                                NotificationSwipeAction.DISMISS -> latestOnDismiss()
                                                NotificationSwipeAction.SNOOZE -> latestOnSnooze(latestDefaultSnooze)
                                                NotificationSwipeAction.OFF -> Unit
                                            }
                                            delay(700L)
                                            offsetX.snapTo(0f)
                                        }
                                    } else {
                                        swipeAnimJobRef[0]?.cancel()
                                        swipeAnimJobRef[0] = scope.launch {
                                            offsetX.animateTo(0f, swipeRecoilSpec)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    swipeAnimJobRef[0]?.cancel()
                                    swipeAnimJobRef[0] = scope.launch { offsetX.animateTo(0f, swipeRecoilSpec) }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            NotificationRowHeader(
                notification = notification,
                metrics = metrics,
                timeLabel = timeLabel,
                cardCornerRadius = cardCornerRadius,
                showCloseButton = showCloseButton,
                closeButtonOnLeft = closeButtonOnLeft,
                canSnooze = canSnooze,
                snoozeMenuExpanded = snoozeMenuExpanded,
                defaultSnoozeMinutes = defaultSnoozeMinutes,
                onSnoozeExpandedChange = { snoozeMenuExpanded = it },
                onDismiss = onDismiss,
                onSnooze = { mins ->
                    snoozeMenuExpanded = false
                    onSnooze(mins)
                }
            )

            Spacer(modifier = Modifier.height(3.dp))

            NotificationRowBody(
                notification = notification,
                metrics = metrics,
                effectiveAccentArgb = effectiveAccentArgb,
                cardCornerRadius = cardCornerRadius,
                onOpen = onOpen,
                onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )

            if (notification.isMedia && notification.mediaProgress != null && notification.mediaProgress.durationMs > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                MediaProgressSection(
                    notificationKey = notification.key,
                    progress = notification.mediaProgress,
                    onSeek = { posMs -> NotificationHub.seekMedia(notification.key, posMs) }
                )
            }

            val actionShape = remember(cardCornerRadius) {
                RoundedCornerShape((cardCornerRadius * 0.78f).coerceAtLeast(0.dp))
            }
            val mediaBtnShape = remember(cardCornerRadius) {
                if (cardCornerRadius >= 18.dp) {
                    CircleShape
                } else {
                    RoundedCornerShape((cardCornerRadius * 0.85f).coerceAtLeast(0.dp))
                }
            }
            val replyInputShape = remember(cardCornerRadius) {
                RoundedCornerShape((cardCornerRadius * 0.75f).coerceAtLeast(0.dp))
            }

            val callInfo = notification.callInfo
            if (
                callInfo != null &&
                (callInfo.answerIntent != null || callInfo.declineIntent != null || callInfo.hangUpIntent != null)
            ) {
                Spacer(modifier = Modifier.height(7.dp))
                CallStyleActionsRow(
                    callInfo = callInfo,
                    actionShape = actionShape,
                    actionScale = metrics.actionButtonScale,
                    onTriggerPendingIntent = { label, pi ->
                        onTriggerAction(
                            NotificationActionItem(
                                title = label,
                                actionIntent = pi,
                                icon = null,
                                remoteInputs = emptyList(),
                                replyPlaceholder = null,
                                replyChoices = emptyList()
                            )
                        )
                    }
                )
            }

            if (notification.actions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                NotificationRowActions(
                    notification = notification,
                    metrics = metrics,
                    actionShape = actionShape,
                    mediaBtnShape = mediaBtnShape,
                    activeReplyActionIndex = activeReplyActionIndex,
                    onToggleReplyAction = { idx ->
                        activeReplyActionIndex = if (activeReplyActionIndex == idx) null else idx
                    },
                    onTriggerAction = onTriggerAction
                )
            }

            val replyAction = activeReplyActionIndex?.let { notification.actions.getOrNull(it) }
            if (replyAction != null && replyAction.hasRemoteInput) {
                Spacer(modifier = Modifier.height(8.dp))
                NotificationInlineDirectReply(
                    replyAction = replyAction,
                    replyDraft = replyDraft,
                    metrics = metrics,
                    actionShape = actionShape,
                    mediaBtnShape = mediaBtnShape,
                    replyInputShape = replyInputShape,
                    onReplyDraftChange = { replyDraft = it },
                    onSendReply = { text, fromChoice ->
                        activeReplyActionIndex = null
                        replyDraft = ""
                        onSendDirectReply(replyAction, text, fromChoice)
                    },
                    onCancelReply = {
                        activeReplyActionIndex = null
                        replyDraft = ""
                    }
                )
            }
        }
    }
}

@Composable
private fun NotificationSwipeBackground(
    activeSwipeAction: NotificationSwipeAction,
    isSwipeRight: Boolean,
    defaultSnoozeMinutes: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fgColor = if (activeSwipeAction == NotificationSwipeAction.SNOOZE) {
        palette.onWarningContainer
    } else {
        palette.onDangerContainer
    }
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isSwipeRight) Arrangement.Start else Arrangement.End
    ) {
        Icon(
            painter = painterResource(
                if (activeSwipeAction == NotificationSwipeAction.SNOOZE) R.drawable.ic_snooze else R.drawable.ic_delete
            ),
            contentDescription = activeSwipeAction.label,
            tint = fgColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (activeSwipeAction == NotificationSwipeAction.SNOOZE) {
                "Snooze ${NotificationWidgetConfig.formatSnoozeLabel(defaultSnoozeMinutes)}"
            } else {
                "Dismiss"
            },
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
